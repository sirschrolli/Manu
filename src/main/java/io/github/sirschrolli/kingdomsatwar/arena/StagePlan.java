package io.github.sirschrolli.kingdomsatwar.arena;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.jspecify.annotations.Nullable;

/**
 * Der fertige Bauplan einer Bühne der Schöpfung (seit 2.0), wie er in {@code assets/kingdomsatwar/creator/<name>.stage} liegt: gebaut, angesehen und ausgegeben in
 * tools/schoepfung. Gesetzt wird nur, was anders ist als das, was schon dasteht; ein {@link Job} tut das Stück für Stück, von der Mitte nach außen, damit der Server beim
 * Wechsel der Bühne nicht stockt.
 */
public final class StagePlan {
    private static final int MAGIC = 0x4B535431;
    private static final Map<String, StagePlan> PLANS = new ConcurrentHashMap<>();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private final String name;
    /** Die Ecke des Plans, von der Mitte des Bodens aus. */
    private final int x0;
    private final int y0;
    private final int z0;
    private final BlockState[] palette;
    private final byte[][] cubes = new byte[32 * 16 * 32][];

    private StagePlan(String name, DataInputStream in) throws IOException {
        this.name = name;
        if (in.readInt() != MAGIC) {
            throw new IOException("kein Bauplan: " + name);
        }
        this.x0 = in.readShort();
        this.y0 = in.readShort();
        this.z0 = in.readShort();
        this.palette = new BlockState[in.readUnsignedShort()];
        for (int i = 0; i < this.palette.length; i++) {
            byte[] text = new byte[in.readUnsignedShort()];
            in.readFully(text);
            try {
                this.palette[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, new String(text, java.nio.charset.StandardCharsets.UTF_8), false).blockState();
            } catch (CommandSyntaxException error) {
                throw new IOException("unbekannter Block in " + name + ": " + new String(text, java.nio.charset.StandardCharsets.UTF_8), error);
            }
        }
        int count = in.readUnsignedShort();
        for (int i = 0; i < count; i++) {
            int key = key(in.readUnsignedByte(), in.readUnsignedByte(), in.readUnsignedByte());
            byte[] cube = new byte[4096];
            in.readFully(cube);
            this.cubes[key] = cube;
        }
    }

    private static int key(int cx, int cy, int cz) {
        return cx << 9 | cy << 5 | cz;
    }

    /** Der Plan mit diesem Namen (beim ersten Mal wird er gelesen). */
    public static StagePlan of(String name) {
        return PLANS.computeIfAbsent(name, key -> {
            String path = "/assets/kingdomsatwar/creator/" + key + ".stage";
            try (InputStream raw = StagePlan.class.getResourceAsStream(path)) {
                if (raw == null) {
                    throw new IOException("fehlt: " + path);
                }
                return new StagePlan(key, new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw), 1 << 16)));
            } catch (IOException error) {
                throw new UncheckedIOException(error);
            }
        });
    }

    /** Liest ihn schon einmal im Hintergrund (bevor er gebraucht wird). */
    public static void prepare(String name) {
        if (!PLANS.containsKey(name)) {
            Util.backgroundExecutor().execute(() -> of(name));
        }
    }

    /** Was der Plan an dieser Stelle vorsieht, von der Mitte des Bodens aus. */
    public BlockState at(int x, int y, int z) {
        int i = x - this.x0;
        int j = y - this.y0;
        int k = z - this.z0;
        if ((i | j | k) < 0 || i >= 512 || j >= 256 || k >= 512) {
            return AIR;
        }
        byte[] cube = this.cubes[key(i >> 4, j >> 4, k >> 4)];
        return cube == null ? AIR : this.palette[cube[(j & 15) << 8 | (k & 15) << 4 | i & 15] & 255];
    }

    /** Baut ihn um {@code floor} (der mittlere Block des Bodens); der Block bei {@code keep} bleibt, wie er ist. */
    Job job(ServerLevel level, BlockPos floor, int reach, @Nullable BlockPos keep) {
        return new Job(level, this, floor, reach, keep);
    }

    /** Das Setzen, Stück für Stück. */
    public static final class Job {
        private final ServerLevel level;
        private final StagePlan plan;
        private final BlockPos floor;
        private final @Nullable BlockPos keep;
        private final List<long[]> chunks = new ArrayList<>();
        private int next;
        private int set;
        private long nanos;
        /** Noch ist niemand dort: Die Blöcke kommen geradewegs in die Abschnitte, ohne dass jeder einzelne seinen Nachbarn und den Zuschauern Bescheid sagt (zehnmal so schnell). */
        private boolean bare;

        private Job(ServerLevel level, StagePlan plan, BlockPos floor, int reach, @Nullable BlockPos keep) {
            this.level = level;
            this.plan = plan;
            this.floor = floor;
            this.keep = keep;
            for (long[] chunk : BossArenas.chunks(floor, reach)) {
                double dx = chunk[0] * 16.0 + 8.0 - floor.getX();
                double dz = chunk[1] * 16.0 + 8.0 - floor.getZ();
                this.chunks.add(new long[] {chunk[0], chunk[1], Math.round(Math.sqrt(dx * dx + dz * dz))});
            }
            this.chunks.sort(Comparator.comparingLong(c -> c[2]));
        }

        /** Für eine Arena, in der noch niemand steht. */
        public Job bare() {
            this.bare = true;
            return this;
        }

        public boolean done() {
            return this.next >= this.chunks.size();
        }

        /** Setzt weiter: bis {@code blocks} Blöcke gesetzt sind (oder alles fertig ist). */
        public void step(int blocks) {
            long started = System.nanoTime();
            int until = this.set + blocks;
            while (!this.done() && this.set < until) {
                this.chunk(this.chunks.get(this.next++));
            }
            this.end(started);
        }

        /** Setzt so viele Chunks weiter. */
        public void stepChunks(int count) {
            long started = System.nanoTime();
            for (int i = 0; i < count && !this.done(); i++) {
                this.chunk(this.chunks.get(this.next++));
            }
            this.end(started);
        }

        /** Setzt alles, was näher als {@code radius} an der Mitte liegt. */
        public void stepWithin(double radius) {
            long started = System.nanoTime();
            while (!this.done() && this.chunks.get(this.next)[2] <= radius + 12.0) {
                this.chunk(this.chunks.get(this.next++));
            }
            this.end(started);
        }

        public void finish() {
            this.step(Integer.MAX_VALUE - this.set);
        }

        private void end(long started) {
            this.nanos += System.nanoTime() - started;
            if (this.done() && this.nanos > 0L) {
                KingdomsAtWar.LOGGER.info("Schöpfung: Bühne {} bei {} gebaut ({} Blöcke, {} ms)", this.plan.name, this.floor, this.set, this.nanos / 1_000_000L);
                this.nanos = 0L;
            }
        }

        private void chunk(long[] at) {
            LevelChunk chunk = this.level.getChunk((int) at[0], (int) at[1]);
            int left = (int) at[0] << 4;
            int back = (int) at[1] << 4;
            int bottom = Math.max(this.level.getMinY(), this.floor.getY() + this.plan.y0);
            int top = Math.min(this.level.getMaxY(), this.floor.getY() + this.plan.y0 + 16 * 10 - 1);
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            int before = this.set;
            for (int s = this.level.getSectionIndex(bottom); s <= this.level.getSectionIndex(top); s++) {
                LevelChunkSection section = chunk.getSection(s);
                int base = this.level.getSectionYFromSectionIndex(s) << 4;
                if (section.hasOnlyAir() && !this.planned(left, base, back)) {
                    continue;
                }
                if (this.bare) {
                    this.fill(section, left, base, back, bottom, top);
                    continue;
                }
                for (int y = Math.max(bottom, base); y <= Math.min(top, base + 15); y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            BlockState want = this.plan.at(left + x - this.floor.getX(), y - this.floor.getY(), back + z - this.floor.getZ());
                            if (section.getBlockState(x, y & 15, z) == want) {
                                continue;
                            }
                            p.set(left + x, y, back + z);
                            if (!p.equals(this.keep)) {
                                this.level.setBlock(p, want, ArenaIsland.QUIET);
                                this.set++;
                            }
                        }
                    }
                }
            }
            if (this.bare && this.set > before) {
                net.minecraft.world.level.levelgen.Heightmap.primeHeightmaps(chunk, java.util.EnumSet.of(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                        net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR,
                        net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE));
                chunk.markUnsaved();
            }
        }

        /** Ein Abschnitt, geradewegs (siehe {@link #bare}); was leuchtet, meldet sich beim Licht. */
        private void fill(LevelChunkSection section, int left, int base, int back, int bottom, int top) {
            boolean empty = section.hasOnlyAir();
            List<BlockPos> lights = new ArrayList<>();
            for (int y = Math.max(bottom, base); y <= Math.min(top, base + 15); y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState want = this.plan.at(left + x - this.floor.getX(), y - this.floor.getY(), back + z - this.floor.getZ());
                        BlockState have = section.getBlockState(x, y & 15, z);
                        if (have == want) {
                            continue;
                        }
                        section.setBlockState(x, y & 15, z, want, false);
                        this.set++;
                        if (want.getLightEmission() > 0 || have.getLightEmission() > 0) {
                            lights.add(new BlockPos(left + x, y, back + z));
                        }
                    }
                }
            }
            var light = this.level.getChunkSource().getLightEngine();
            if (section.hasOnlyAir() != empty) {
                light.updateSectionStatus(net.minecraft.core.SectionPos.of(new BlockPos(left, base, back)), section.hasOnlyAir());
            }
            lights.forEach(light::checkBlock);
        }

        /** Sieht der Plan in diesem Würfel der Welt überhaupt etwas vor? */
        private boolean planned(int left, int base, int back) {
            for (int dx = 0; dx <= 15; dx += 15) {
                for (int dy = 0; dy <= 15; dy += 15) {
                    for (int dz = 0; dz <= 15; dz += 15) {
                        int i = left + dx - this.floor.getX() - this.plan.x0;
                        int j = base + dy - this.floor.getY() - this.plan.y0;
                        int k = back + dz - this.floor.getZ() - this.plan.z0;
                        if ((i | j | k) >= 0 && i < 512 && j < 256 && k < 512 && this.plan.cubes[key(i >> 4, j >> 4, k >> 4)] != null) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }
    }
}
