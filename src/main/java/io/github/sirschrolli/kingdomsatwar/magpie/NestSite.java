package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.arena.StagePlan;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.war.RealmMap;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.HangingMossBlock;
import net.minecraft.world.level.block.HangingRootsBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.Tags;
import org.jspecify.annotations.Nullable;

/**
 * Wo das Nest der Elstern steht und wie es entsteht (seit 2.0): irgendwo in der Wildnis, ein Stück von der Siedlung, auf ebenem Land, fern von Dörfern, Burgen und allem Gebauten. Gesucht wird
 * nach dem, was der Weltgenerator weiß; gebaut wird erst, wenn das Land geladen ist, wirklich unberührt ist und niemand in der Nähe ist. So kommt es auch in Welten, die es längst gibt.
 */
final class NestSite {
    /** So weit liegt es von der Siedlung. */
    private static final int NEAR = 130;
    private static final int FAR = 300;
    /** So weit reicht der Plan um den Baum, hinab und hinauf. */
    static final int WIDE = 30;
    static final int LOW = -14;
    static final int HIGH = 46;
    /** So weit (Blöcke) darf der Baum noch rücken, wenn der Boden an seinem Platz nicht passt. */
    private static final int SHIFT = 16;
    static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private NestSite() {}

    // =====================================================================================
    // Suchen
    // =====================================================================================

    /** Ein Platz in der Nähe (der oberste Erdblock unter dem Baum), nach den Höhen des Weltgenerators. {@code null}: Hier ist nirgends Platz. */
    static @Nullable BlockPos find(ServerLevel level, BlockPos around, RandomSource random) {
        List<Town> towns = Towns.of(level.getServer()).all().stream().filter(town -> town.dimension().equals(level.dimension()) && town.hasBanner()).toList();
        List<BlockPos> villages = VillageLocator.candidates(level, around, 2 * FAR);
        var state = level.getChunkSource().getGeneratorState();
        for (int attempt = 0; attempt < 90; attempt++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double far = NEAR + random.nextDouble() * (FAR - NEAR) + Math.max(0, attempt - 30) * 5.0;
            int x = around.getX() + (int) Math.round(Math.cos(a) * far);
            int z = around.getZ() + (int) Math.round(Math.sin(a) * far);
            BlockPos at = new BlockPos(x, 0, z);
            if (towns.stream().anyMatch(town -> flat(town.banner(), at) < town.radius() + 64.0) || villages.stream().anyMatch(village -> flat(village, at) < 110.0)
                    || RealmMap.nearSeat(state, x, z, 150)) {
                continue;
            }
            BlockPos root = level(level, x, z, attempt > 40 ? 2 : 1);
            if (root != null) {
                return root;
            }
        }
        return null;
    }

    private static double flat(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    /** Trockenes, ebenes Land ({@code rough}: wie uneben es sein darf)? Dann der oberste Erdblock. */
    private static @Nullable BlockPos level(ServerLevel level, int x, int z, int rough) {
        try {
            int y = height(level, x, z);
            if (y <= level.getSeaLevel() + 1 || y > level.getSeaLevel() + 90) {
                return null;
            }
            Holder<Biome> biome = level.getUncachedNoiseBiome(x >> 2, y >> 2, z >> 2);
            if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_JUNGLE) || biome.is(Biomes.FROZEN_PEAKS) || biome.is(Biomes.JAGGED_PEAKS)
                    || biome.is(Biomes.STONY_PEAKS) || biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP) || biome.is(Biomes.MUSHROOM_FIELDS) || biome.is(Biomes.DARK_FOREST)) {
                return null;
            }
            for (int ring = 7; ring <= 21; ring += 14) {
                for (int i = 0; i < 8; i++) {
                    int h = height(level, x + (int) Math.round(Math.cos(i * Math.PI / 4.0) * ring), z + (int) Math.round(Math.sin(i * Math.PI / 4.0) * ring));
                    if (Math.abs(h - y) > (ring < 10 ? 1 : 3) * rough) {
                        return null;
                    }
                }
            }
            return new BlockPos(x, y - 1, z);
        } catch (RuntimeException error) {
            return null;                                                                       // (ein Generator, der keine Höhen kennt)
        }
    }

    private static int height(ServerLevel level, int x, int z) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        return generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
    }

    // =====================================================================================
    // Passt es wirklich?
    // =====================================================================================

    static boolean loaded(ServerLevel level, BlockPos root) {
        int r = WIDE + SHIFT;
        return level.hasChunksAt(root.getX() - r, root.getZ() - r, root.getX() + r, root.getZ() + r);
    }

    /** Der beste Platz hier herum, jetzt, da man das Land sieht ({@code null}: Es geht hier nicht). */
    static @Nullable BlockPos settle(ServerLevel level, BlockPos planned) {
        for (int ring = 0; ring <= SHIFT; ring += 4) {
            for (int dx = -ring; dx <= ring; dx += 4) {
                for (int dz = -ring; dz <= ring; dz += 4) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == ring) {
                        BlockPos root = fits(level, planned.getX() + dx, planned.getZ() + dz);
                        if (root != null) {
                            return root;
                        }
                    }
                }
            }
        }
        return null;
    }

    /** Der oberste gewachsene Block (unter Bäumen, Gras und Schnee); {@code null}: Dort steht etwas Gebautes oder Wasser. */
    private static @Nullable Integer top(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        for (int i = 0; i < 48; i++) {
            BlockState state = level.getBlockState(p);
            if (!state.getFluidState().isEmpty()) {
                return null;
            }
            if (ground(state)) {
                return p.getY();
            }
            if (!state.isAir() && !wild(state)) {
                return null;
            }
            p.move(0, -1, 0);
        }
        return null;
    }

    private static @Nullable BlockPos fits(ServerLevel level, int x, int z) {
        Integer y = top(level, x, z);
        if (y == null) {
            return null;
        }
        // vor dem Tor und unter dem Stamm eben, unter den Wurzeln ungefähr, und über Halle und Kammern genug Erde
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6.0;
            if (off(level, x + 5.0 * Math.cos(a), z + 5.0 * Math.sin(a), y, -1, 1) || off(level, x + 11.0 * Math.cos(a), z + 11.0 * Math.sin(a), y, -3, 3)
                    || off(level, x + 11.5 * Math.cos(a), z - 15.0 + 11.5 * Math.sin(a), y, -3, 6)) {
                return null;
            }
        }
        for (int[] d : new int[][] {{0, 8, -1, 1}, {0, 11, -2, 2}, {0, -15, -2, 7}, {6, -15, -2, 7}, {-6, -15, -2, 7}, {-15, -14, -5, 7}, {15, -14, -5, 7}, {-20, -14, -7, 8}, {20, -14, -7, 8}, {0, -26, -5, 8}}) {
            if (off(level, x + d[0], z + d[1], y, d[2], d[3])) {
                return null;
            }
        }
        // alles, was dort ist, wo gebaut wird, muss gewachsen sein
        StagePlan plan = StagePlan.of(Nest.PLAN);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dy = LOW; dy <= HIGH; dy += dy < 2 ? 1 : 2) {
            for (int dx = -WIDE; dx <= WIDE; dx++) {
                for (int dz = -WIDE; dz <= WIDE; dz++) {
                    if ((dx + dz & 1) == 0 && !plan.at(dx, dy, dz).is(Blocks.AIR)) {
                        BlockState state = level.getBlockState(p.set(x + dx, y + dy, z + dz));
                        if (!state.isAir() && !ground(state) && !wild(state) && state.getFluidState().isEmpty() || state.hasBlockEntity()) {
                            return null;
                        }
                    }
                }
            }
        }
        return new BlockPos(x, y, z);
    }

    private static boolean off(ServerLevel level, double x, double z, int y, int low, int high) {
        Integer top = top(level, Mth.floor(x + 0.5), Mth.floor(z + 0.5));
        return top == null || top < y + low || top > y + high;
    }

    /** Gewachsener Boden: Erde, Sand, Stein, Erz, Eis … */
    private static boolean ground(BlockState state) {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.TERRACOTTA)
                || state.is(BlockTags.MOSS_BLOCKS) || state.is(Tags.Blocks.ORES) || state.is(Tags.Blocks.SANDSTONE_BLOCKS) || state.is(Blocks.RAW_IRON_BLOCK) || state.is(Blocks.AMETHYST_BLOCK)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.SNOW_BLOCK) || state.is(BlockTags.ICE) || state.is(Blocks.CALCITE) || state.is(Blocks.DRIPSTONE_BLOCK);
    }

    /** Was von selbst darauf wächst oder liegt. */
    private static boolean wild(BlockState state) {
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.is(Blocks.SNOW) || state.getBlock() instanceof VegetationBlock && !state.is(BlockTags.CROPS)
                || state.canBeReplaced() && state.getFluidState().isEmpty() || state.is(Blocks.CACTUS) || state.is(Blocks.BEE_NEST) || state.is(Blocks.BROWN_MUSHROOM_BLOCK) || state.is(Blocks.RED_MUSHROOM_BLOCK)
                || state.is(Blocks.MUSHROOM_STEM) || state.is(Blocks.POINTED_DRIPSTONE);
    }

    /** Reißt alles wieder ab (nur für Prüfungen): oben Luft, unten Erde. */
    static void raze(ServerLevel level, BlockPos root) {
        StagePlan plan = StagePlan.of(Nest.PLAN);
        for (int dy = HIGH; dy >= LOW; dy--) {
            for (int dx = -WIDE; dx <= WIDE; dx++) {
                for (int dz = -WIDE; dz <= WIDE; dz++) {
                    if (!plan.at(dx, dy, dz).is(Blocks.AIR)) {
                        level.setBlock(root.offset(dx, dy, dz), (dy > 0 ? Blocks.AIR : dy == 0 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), QUIET);
                    }
                }
            }
        }
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    /** Der Bau, Schicht für Schicht, damit der Server dabei nicht stockt. */
    static final class Work {
        private final ServerLevel level;
        final BlockPos root;
        private final List<BlockPos> hangs = new ArrayList<>();
        private final List<BlockPos> joined = new ArrayList<>();
        private int y = LOW - 1;

        Work(ServerLevel level, BlockPos root) {
            this.level = level;
            this.root = root;
        }

        /** Ein paar Schichten weiter. {@code true}: fertig. */
        boolean step(int layers) {
            for (int i = 0; i < layers; i++) {
                if (this.y < LOW) {
                    this.clear();
                } else if (this.y <= HIGH) {
                    this.layer(this.y);
                } else {
                    this.finish();
                    return true;
                }
                this.y++;
            }
            return false;
        }

        /** Bäume, die im Weg stehen: gefällt, mit allem, was zusammenhängt. */
        private void clear() {
            Deque<BlockPos> logs = new ArrayDeque<>();
            int reach = 12;
            for (BlockPos p : BlockPos.betweenClosed(this.root.offset(-reach, 1, -reach), this.root.offset(reach, 34, reach))) {
                if (p.distToCenterSqr(this.root.getX() + 0.5, p.getY() + 0.5, this.root.getZ() + 0.5) <= reach * reach) {
                    BlockState state = this.level.getBlockState(p);
                    if (state.is(BlockTags.LOGS)) {
                        logs.add(p.immutable());
                    } else if (state.is(BlockTags.LEAVES) || wild(state) && !state.isAir()) {
                        this.level.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
                    }
                }
            }
            for (int felled = 0; !logs.isEmpty() && felled < 900; felled++) {
                BlockPos log = logs.poll();
                if (!this.level.getBlockState(log).is(BlockTags.LOGS)) {
                    continue;
                }
                this.level.setBlock(log, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                for (BlockPos near : BlockPos.betweenClosed(log.offset(-1, 0, -1), log.offset(1, 1, 1))) {
                    if (this.level.getBlockState(near).is(BlockTags.LOGS)) {
                        logs.add(near.immutable());
                    }
                }
            }
        }

        private void layer(int dy) {
            StagePlan plan = StagePlan.of(Nest.PLAN);
            for (int dx = -WIDE; dx <= WIDE; dx++) {
                for (int dz = -WIDE; dz <= WIDE; dz++) {
                    BlockState want = plan.at(dx, dy, dz);
                    if (want.is(Blocks.AIR)) {
                        continue;                                                              // (dazu sagt der Plan nichts)
                    }
                    BlockPos p = this.root.offset(dx, dy, dz);
                    if (want.is(Blocks.CAVE_AIR)) {
                        want = Blocks.AIR.defaultBlockState();
                    } else if (want.getBlock() instanceof TrinketBlock || want.getBlock() instanceof HangingRootsBlock || want.getBlock() instanceof LanternBlock
                            || want.getBlock() instanceof HangingMossBlock) {
                        this.hangs.add(p);
                        continue;
                    } else if (want.getBlock() instanceof FenceBlock || want.getBlock() instanceof IronBarsBlock) {
                        this.joined.add(p);
                    }
                    if (this.level.getBlockState(p) != want) {
                        this.level.setBlock(p, want, QUIET);
                    }
                }
            }
        }

        private void finish() {
            StagePlan plan = StagePlan.of(Nest.PLAN);
            for (BlockPos p : this.hangs) {
                BlockPos d = p.subtract(this.root);
                this.level.setBlock(p, plan.at(d.getX(), d.getY(), d.getZ()), QUIET);
            }
            for (BlockPos p : this.joined) {
                this.level.setBlock(p, Block.updateFromNeighbourShapes(this.level.getBlockState(p), this.level, p), QUIET);
            }
            // ihr eigener Schatz
            if (this.level.getBlockEntity(this.root.offset(18, -11, -14)) instanceof RandomizableContainerBlockEntity chest) {
                chest.setLootTable(ModLootTables.MAGPIE_HOARD, this.level.getRandom().nextLong());
            }
            // vor dem Tor ein freier Weg
            for (BlockPos p : BlockPos.betweenClosed(this.root.offset(-1, 1, 6), this.root.offset(1, 4, 12))) {
                BlockState state = this.level.getBlockState(p);
                if (!state.isAir() && (ground(state) || wild(state)) && !state.is(Blocks.PALE_OAK_WOOD) && !state.is(Blocks.STRIPPED_PALE_OAK_WOOD)) {
                    this.level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
            KingdomsAtWar.LOGGER.info("[Elstern] Ihr Nest steht bei {}", this.root.toShortString());
        }
    }
}
