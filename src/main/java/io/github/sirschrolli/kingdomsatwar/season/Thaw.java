package io.github.sirschrolli.kingdomsatwar.season;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Tauwetter (seit 2.4.1 nur hier und da um die Spieler, seit 1.1 überall): Ist der Winter vorbei, verschwinden Schnee und Eis, wo die
 * Landschaft die Jahreszeiten spürt und es gerade warm genug zum Regnen ist.
 *
 * <ul>
 *   <li>Was schon geladen ist, wenn es warm wird, taut nach und nach: Jeder Chunk kommt alle {@value #ROUND} Ticks an die Reihe, und jedes
 *       Mal schmilzt hier und da eine Schicht Schnee oder ein Stück Eis. Nach etwa zehn Minuten ist alles fort.</li>
 *   <li>Ein Chunk, der erst geladen wird, wenn es schon warm ist, ist gleich ganz frei – auch dort ist die Zeit ja vergangen. So
 *       verschwinden auch die Reste alter Winter in bestehenden Welten.</li>
 * </ul>
 *
 * Geschmolzen wird nur, was obenauf liegt (auch unter Laub): Schneeschichten und gewöhnliches Eis, nie Schneeblöcke, Packeis oder Blaueis.
 * Auf den Bergen und in kalten Ländern bleibt es zu kalt, dort rührt sich nichts. Eis, das frei steht oder ein Dach ist, ist gebaut und
 * nicht gefroren: Es bleibt (sonst liefe dort Wasser aus).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Thaw {
    /** Alle so viele Ticks kommt jeder geladene Chunk einmal an die Reihe. */
    static final int ROUND = 200;
    /** Eine einzelne Schicht (oder ein Stück Eis) schmilzt dabei im Schnitt jedes soundsovielte Mal, hoher Schnee entsprechend öfter. */
    static final int PATIENCE = 10;
    /** So lange (in Nanosekunden) arbeitet ein Tick höchstens daran. */
    private static final long BUDGET = 3_000_000L;
    /** Ohne die Nachbarn zu wecken und ohne Wasser anzustoßen: Nur die Spieler sehen es. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE;

    /** Eben geladene Chunks der Oberwelt (geladen wird mitten in der Arbeit des Servers, getaut erst danach). */
    private static final Queue<Long> ARRIVED = new ConcurrentLinkedQueue<>();
    /** Davon die, die noch auf einen Schlag frei werden … */
    private static final LongLinkedOpenHashSet FRESH = new LongLinkedOpenHashSet();
    /** … und alle, die reihum tauen. */
    private static final LongLinkedOpenHashSet LOADED = new LongLinkedOpenHashSet();
    /** Wie viele Chunks in diesem Tick an der Reihe sind (der Bruchteil bleibt für den nächsten). */
    private static float due;
    /** Fürs Protokoll: in wie vielen eben geladenen Chunks es an wie vielen Stellen geschmolzen ist, und seit wie vielen Ticks keiner mehr kam. */
    private static int freedChunks;
    private static int freedSpots;
    private static int quiet;

    private Thaw() {}

    @SubscribeEvent
    static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && !(level.getServer() instanceof GameTestServer)) {
            ARRIVED.add(event.getChunk().getPos().pack());
        }
    }

    /**
     * Erst jetzt ist ein Chunk wirklich fort. Geht nur der Spieler ein Stück weg, ruht er bloß und kommt später wieder, ohne sich neu zu
     * melden – dann muss er noch an die Reihe kommen (sonst bliebe dort mitten im Sommer ein weißes Quadrat).
     */
    @SubscribeEvent
    static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            LOADED.remove(event.getChunk().getPos().pack());
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        // auf dem Testserver nicht (dort lassen es die Tests selbst tauen)
        if (!(event.getServer() instanceof GameTestServer)) {
            tick(event.getServer().overworld());
        }
    }

    private static void tick(ServerLevel level) {
        for (Long key = ARRIVED.poll(); key != null; key = ARRIVED.poll()) {
            FRESH.add(key.longValue());
            LOADED.add(key.longValue());
        }
        if (Seasons.current(level) == Season.WINTER) {
            FRESH.clear();      // was im Winter geladen wird, taut im Frühling nach und nach
            return;
        }
        long until = System.nanoTime() + BUDGET;
        quiet = FRESH.isEmpty() ? quiet + 1 : 0;
        while (!FRESH.isEmpty() && System.nanoTime() < until) {
            LevelChunk chunk = chunk(level, FRESH.removeFirstLong());
            int melted = chunk == null ? 0 : melt(level, chunk, true);
            if (melted > 0) {
                freedChunks++;
                freedSpots += melted;
            }
        }
        if (freedSpots > 0 && quiet == 40) {        // (eine Zeile für alles, was auf einmal kam)
            KingdomsAtWar.LOGGER.info("[Tauwetter] Alter Schnee und altes Eis: {} Stellen in {} eben geladenen Chunks sind frei", freedSpots, freedChunks);
            freedChunks = 0;
            freedSpots = 0;
        }
        due += LOADED.size() / (float) ROUND;
        for (; due >= 1.0f && !LOADED.isEmpty(); due--) {
            long key = LOADED.removeFirstLong();
            LOADED.add(key);
            LevelChunk chunk = chunk(level, key);
            if (chunk != null && System.nanoTime() < until) {       // (sonst ruht er gerade, siehe onChunkUnload)
                melt(level, chunk, false);
            }
        }
    }

    private static @Nullable LevelChunk chunk(ServerLevel level, long key) {
        return level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
    }

    /** Taut einen Chunk: {@code all} ganz und auf einmal, sonst hier und da eine Schicht. Gibt zurück, an wie vielen Säulen etwas geschmolzen ist. */
    static int melt(ServerLevel level, LevelChunk chunk, boolean all) {
        boolean wintry = false;
        for (LevelChunkSection section : chunk.getSections()) {
            wintry |= !section.hasOnlyAir() && section.maybeHas(state -> state.is(Blocks.SNOW) || state.is(Blocks.ICE));
        }
        int melted = 0;
        for (int i = 0; wintry && i < 256; i++) {
            if (column(level, chunk, chunk.getPos().getBlockX(i & 15), chunk.getPos().getBlockZ(i >> 4), all, null)) {
                melted++;
            }
        }
        return melted;
    }

    /** Taut eine Säule: was obenauf liegt, und ist das Laub, auch den Boden darunter. {@code biome}: diese Landschaft statt der wirklichen (für Tests). */
    public static boolean column(ServerLevel level, LevelChunk chunk, int x, int z, boolean all, @Nullable Biome biome) {
        int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 1;
        int ground = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1;
        boolean melted = spot(level, chunk, new BlockPos(x, top, z), all, biome);
        if (ground < top) {
            melted |= spot(level, chunk, new BlockPos(x, ground, z), all, biome);
        }
        return melted;
    }

    /** Taut an dieser Stelle (gleich über dem Boden) den Schnee und, wenn keiner mehr liegt, das Eis darunter. Gibt zurück, ob etwas geschmolzen ist. */
    public static boolean spot(ServerLevel level, LevelChunk chunk, BlockPos top, boolean all, @Nullable Biome biome) {
        BlockPos below = top.below();
        BlockState state = chunk.getBlockState(top);
        BlockState ground = chunk.getBlockState(below);
        boolean snow = state.is(Blocks.SNOW);
        if (!snow && !ground.is(Blocks.ICE)) {
            return false;
        }
        Biome land = biome != null ? biome : level.getBiome(top).value();
        if (!Seasons.seasonal(land) || !land.warmEnoughToRain(top, level.getSeaLevel())) {
            return false;
        }
        RandomSource random = level.getRandom();
        boolean melted = false;
        if (snow) {
            int layers = state.getValue(SnowLayerBlock.LAYERS);
            if (!all && random.nextInt(PATIENCE) >= layers) {
                return false;
            }
            melted = true;
            if (!all && layers > 1) {
                level.setBlock(top, state.setValue(SnowLayerBlock.LAYERS, layers - 1), QUIET);
                return true;
            }
            level.setBlock(top, Blocks.AIR.defaultBlockState(), QUIET);
            if (ground.hasProperty(BlockStateProperties.SNOWY) && ground.getValue(BlockStateProperties.SNOWY)) {
                level.setBlock(below, ground.setValue(BlockStateProperties.SNOWY, false), QUIET);
            }
        }
        if (ground.is(Blocks.ICE) && (all || random.nextInt(PATIENCE) == 0) && frozen(level, chunk, below)) {
            level.setBlock(below, IceBlock.meltsInto(), QUIET);
            melted = true;
        }
        return melted;
    }

    /** Ist dieses Eis gefrorenes Wasser? Dann liegt es auf Wasser oder in einer Mulde: Grund darunter und ringsum eingefasst. */
    private static boolean frozen(ServerLevel level, LevelChunk chunk, BlockPos ice) {
        BlockState under = chunk.getBlockState(ice.below());
        if (!under.getFluidState().isEmpty()) {
            return true;
        }
        if (under.isAir()) {
            return false;       // ein Dach aus Eis
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos next = ice.relative(side);
            long key = ChunkPos.pack(next);
            // (nie einen Nachbarn dafür laden)
            LevelChunk there = key == chunk.getPos().pack() ? chunk : chunk(level, key);
            if (there != null && there.getBlockState(next).isAir()) {
                return false;
            }
        }
        return true;
    }
}
