package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Kleine Landschaften für die Filme der Spinnen: je Art ein Stück ihrer Heimat, vorn eine ebene Fläche, dahinter steigt das Gelände an. */
final class SpiderStage {
    /** So weit reicht eine Landschaft zu beiden Seiten. */
    static final int HALF = 10;

    private SpiderStage() {}

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(OX + x, y, OZ + z), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static void set(ServerLevel level, int x, int y, int z, Block block) {
        set(level, x, y, z, block.defaultBlockState());
    }

    private static double wave(int x, int z) {
        return 0.5 * Math.sin(x * 0.9 + z * 0.45) + 0.5 * Math.sin(z * 1.25 - x * 0.38 + 1.7) + 0.35 * Math.sin(x * 2.1 + z * 1.6);
    }

    /** Wie hoch der Boden hier über der Fläche liegt. */
    private static int rise(int x, int z, double steep) {
        double back = Math.max(0.0, -3.4 - z);
        double side = Math.max(0.0, Math.abs(x) - 6.6);
        double h = back * steep + side * 0.6;
        return h <= 0.0 ? 0 : Mth.clamp((int) Math.round(h + wave(x, z) * 0.9), 0, 7);
    }

    /** Baut die Heimat dieser Art um {@code cx}; {@code y} ist die Höhe der Füße. */
    static void dress(ServerLevel level, int y, String kind, int cx) {
        RandomSource random = RandomSource.create(kind.hashCode() * 31L + 7);
        boolean cave = kind.equals("tiefe") || kind.equals("hoehle") || kind.equals("witwe");
        double steep = cave ? 0.95 : kind.equals("wueste") ? 0.45 : kind.equals("schnee") ? 0.6 : 0.5;
        for (int x = -HALF; x < HALF; x++) {
            for (int z = -10; z <= 8; z++) {
                int h = rise(x, z, steep);
                for (int dy = -3; dy <= 11; dy++) {
                    BlockState state = Blocks.AIR.defaultBlockState();
                    if (dy < h) {
                        state = dy == h - 1 ? top(kind, random, x, z) : under(kind, random);
                    } else if (cave && z <= 3 && dy >= 6 - (random.nextInt(5) == 0 ? 1 : 0) && dy <= 8) {
                        state = under(kind, random);
                    }
                    set(level, cx + x, y + dy, z, state);
                }
            }
        }
        for (int x = -HALF; x < HALF; x++) {
            for (int z = -9; z <= 6; z++) {
                int h = rise(x, z, steep);
                boolean arena = z > -3 && z < 3 && Math.abs(x) < 6;
                if (h < 6 && random.nextInt(100) < (arena ? 9 : 42)) {
                    BlockState plant = plant(kind, random, arena);
                    if (plant != null && plant.canSurvive(level, new BlockPos(OX + cx + x, y + h, OZ + z))) {
                        set(level, cx + x, y + h, z, plant);
                    }
                }
            }
        }
        if (cave) {
            caves(level, y, kind, cx, random, steep);
        } else {
            trees(level, y, kind, cx, random, steep);
        }
    }

    private static BlockState top(String kind, RandomSource random, int x, int z) {
        return switch (kind) {
            case "wueste" -> (random.nextInt(14) == 0 && z < -3 ? Blocks.SANDSTONE : Blocks.SAND).defaultBlockState();
            case "schnee" -> (random.nextInt(18) == 0 && z < -3 ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK).defaultBlockState();
            case "sumpf" -> (random.nextInt(4) == 0 ? Blocks.GRASS_BLOCK : random.nextInt(5) == 0 ? Blocks.MOSS_BLOCK : Blocks.MUD).defaultBlockState();
            case "dunkel" -> (random.nextInt(5) == 0 ? Blocks.COARSE_DIRT : Blocks.PODZOL).defaultBlockState();
            case "witwe" -> (random.nextInt(4) == 0 ? Blocks.MOSSY_COBBLESTONE : random.nextInt(6) == 0 ? Blocks.GRAVEL : Blocks.COBBLESTONE).defaultBlockState();
            case "tiefe" -> (random.nextInt(7) == 0 && z < -1 ? Blocks.SCULK : random.nextInt(5) == 0 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE).defaultBlockState();
            case "hoehle" -> (random.nextInt(4) == 0 ? Blocks.MOSS_BLOCK : random.nextInt(6) == 0 ? Blocks.ANDESITE : Blocks.STONE).defaultBlockState();
            default -> (kind.equals("wald") && random.nextInt(6) == 0 ? Blocks.PODZOL : kind.equals("dschungel") && random.nextInt(7) == 0 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK).defaultBlockState();
        };
    }

    private static BlockState under(String kind, RandomSource random) {
        return switch (kind) {
            case "wueste" -> Blocks.SANDSTONE.defaultBlockState();
            case "schnee" -> (random.nextInt(4) == 0 ? Blocks.PACKED_ICE : Blocks.SNOW_BLOCK).defaultBlockState();
            case "sumpf" -> (random.nextInt(3) == 0 ? Blocks.MUDDY_MANGROVE_ROOTS : Blocks.MUD).defaultBlockState();
            case "witwe" -> (random.nextInt(4) == 0 ? Blocks.MOSSY_STONE_BRICKS : random.nextInt(4) == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
            case "tiefe" -> (random.nextInt(4) == 0 ? Blocks.COBBLED_DEEPSLATE : random.nextInt(12) == 0 ? Blocks.SCULK : Blocks.DEEPSLATE).defaultBlockState();
            case "hoehle" -> (random.nextInt(6) == 0 ? Blocks.MOSSY_COBBLESTONE : random.nextInt(7) == 0 ? Blocks.ANDESITE : Blocks.STONE).defaultBlockState();
            default -> Blocks.DIRT.defaultBlockState();
        };
    }

    private static BlockState plant(String kind, RandomSource random, boolean arena) {
        int n = random.nextInt(100);
        Block block = switch (kind) {
            case "wald" -> n < 55 ? Blocks.SHORT_GRASS : n < 80 ? Blocks.FERN : n < 90 ? Blocks.BROWN_MUSHROOM : Blocks.LEAF_LITTER;
            case "wueste" -> n < 60 ? Blocks.SHORT_DRY_GRASS : n < 78 ? Blocks.DEAD_BUSH : null;
            case "dschungel" -> n < 45 ? Blocks.FERN : n < 85 ? Blocks.SHORT_GRASS : arena ? null : Blocks.MELON;
            case "schnee" -> n < 70 ? Blocks.SNOW : null;
            case "sumpf" -> n < 40 ? Blocks.SHORT_GRASS : n < 60 ? Blocks.BLUE_ORCHID : n < 72 ? Blocks.BROWN_MUSHROOM : null;
            case "wiese" -> n < 52 ? Blocks.SHORT_GRASS : n < 60 ? Blocks.DANDELION : n < 68 ? Blocks.POPPY : n < 78 ? Blocks.CORNFLOWER : n < 88 ? Blocks.OXEYE_DAISY : Blocks.AZURE_BLUET;
            case "bluete" -> n < 62 ? Blocks.PINK_PETALS : n < 84 ? Blocks.SHORT_GRASS : Blocks.PINK_TULIP;
            case "dunkel" -> n < 34 ? Blocks.FERN : n < 52 ? Blocks.BROWN_MUSHROOM : n < 66 ? Blocks.RED_MUSHROOM : n < 88 ? Blocks.LEAF_LITTER : null;
            case "hoehle" -> n < 45 ? Blocks.MOSS_CARPET : n < 60 ? Blocks.SHORT_GRASS : null;
            default -> null;
        };
        if (block == null) {
            return null;
        }
        return block == Blocks.SNOW ? block.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + random.nextInt(arena ? 1 : 3)) : block.defaultBlockState();
    }

    private static void tree(ServerLevel level, int y, int x, int z, Block log, Block leaves, int high, int wide, RandomSource random, boolean vines, boolean snow, double steep, int cx) {
        int ground = y + rise(x - cx, z, steep);
        for (int dy = -1; dy < high; dy++) {
            set(level, x, ground + dy, z, log);
        }
        for (int dx = -wide; dx <= wide; dx++) {
            for (int dz = -wide; dz <= wide; dz++) {
                for (int dy = -wide; dy <= wide; dy++) {
                    double d = Math.sqrt(dx * dx + dz * dz + dy * dy * 1.7) + random.nextFloat() * 0.6;
                    BlockPos at = new BlockPos(OX + x + dx, ground + high + dy, OZ + z + dz);
                    if (d < wide + 0.45 && level.getBlockState(at).isAir()) {
                        level.setBlock(at, leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                        if (snow && level.getBlockState(at.above()).isAir()) {
                            level.setBlock(at.above(), Blocks.SNOW.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                        }
                    }
                }
            }
        }
        if (vines) {
            for (int dy = 1; dy < high; dy++) {
                BlockPos at = new BlockPos(OX + x, ground + dy, OZ + z + 1);
                if (level.getBlockState(at).isAir() && random.nextInt(3) != 0) {
                    level.setBlock(at, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(Direction.NORTH), true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
    }

    private static void trees(ServerLevel level, int y, String kind, int cx, RandomSource random, double steep) {
        int[][] spots = {{-8, -6}, {-4, -7}, {1, -8}, {5, -6}, {8, -8}, {-9, -1}, {9, -2}};
        for (int[] spot : spots) {
            int x = cx + spot[0];
            int z = spot[1];
            int high = 4 + random.nextInt(3);
            switch (kind) {
                case "wald" -> tree(level, y, x, z, Blocks.OAK_LOG, Blocks.OAK_LEAVES, high, 2, random, false, false, steep, cx);
                case "dschungel" -> tree(level, y, x, z, Blocks.JUNGLE_LOG, Blocks.JUNGLE_LEAVES, high + 1, 3, random, true, false, steep, cx);
                case "schnee" -> tree(level, y, x, z, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES, high, 2, random, false, true, steep, cx);
                case "sumpf" -> tree(level, y, x, z, Blocks.MANGROVE_LOG, Blocks.MANGROVE_LEAVES, high, 2, random, true, false, steep, cx);
                case "bluete" -> tree(level, y, x, z, Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES, high, 3, random, false, false, steep, cx);
                case "dunkel" -> tree(level, y, x, z, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_LEAVES, high, 3, random, false, false, steep, cx);
                case "wiese" -> {
                    if (spot[0] == 5 || spot[0] == -8) {
                        tree(level, y, x, z, Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES, high, 2, random, false, false, steep, cx);
                    }
                }
                case "wueste" -> {
                    int ground = y + rise(spot[0], z, steep);
                    if (spot[0] % 2 == 0) {
                        for (int dy = 0; dy < 2 + random.nextInt(2); dy++) {
                            set(level, x, ground + dy, z, Blocks.CACTUS);
                        }
                    } else {
                        for (int k = 0; k < 9; k++) {
                            set(level, x + random.nextInt(3) - 1, ground + random.nextInt(3), z + random.nextInt(2), Blocks.SANDSTONE);
                        }
                    }
                }
                default -> { }
            }
        }
    }

    /** Höhle, Tiefe und Ruine: Tropfsteine, Flechten, Laternen – und so viel Licht, dass man etwas sieht. */
    private static void caves(ServerLevel level, int y, String kind, int cx, RandomSource random, double steep) {
        for (int x = -HALF + 1; x < HALF - 1; x++) {
            for (int z = -7; z <= 2; z++) {
                BlockPos up = new BlockPos(OX + cx + x, y + 5, OZ + z);
                if (!level.getBlockState(up).isAir() || level.getBlockState(up.above()).isAir()) {
                    continue;
                }
                int n = random.nextInt(100);
                if (kind.equals("hoehle") && n < 16) {
                    level.setBlock(up, Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                } else if (kind.equals("witwe") && n < 9) {
                    set(level, cx + x, y + 5, z, Blocks.COBWEB);
                } else if (!kind.equals("witwe") && n < 26) {
                    level.setBlock(up, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(Direction.UP), true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
        Block lamp = kind.equals("tiefe") ? Blocks.SOUL_LANTERN : Blocks.LANTERN;
        for (int[] at : new int[][] {{-5, -2}, {5, -2}, {0, -4}}) {
            set(level, cx + at[0], y + 6, at[1], under(kind, random));
            level.setBlock(new BlockPos(OX + cx + at[0], y + 5, OZ + at[1]), lamp.defaultBlockState().setValue(LanternBlock.HANGING, true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        light(level, y + 3, cx);
        if (kind.equals("witwe")) {
            // geborstene Säulen
            for (int[] at : new int[][] {{-6, -3, 6}, {-2, -4, 2}, {3, -4, 6}, {7, -3, 3}}) {
                for (int dy = 0; dy < at[2]; dy++) {
                    set(level, cx + at[0], y + dy, at[1], dy == 0 || dy == 5 ? Blocks.CHISELED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS);
                }
            }
        }
    }

    /** Unsichtbares Licht über der Fläche. */
    static void light(ServerLevel level, int y, int cx) {
        for (int x = -6; x <= 6; x += 3) {
            for (int z = -2; z <= 4; z += 3) {
                BlockPos at = new BlockPos(OX + cx + x, y, OZ + z);
                if (level.getBlockState(at).isAir()) {
                    level.setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /**
     * Eine Höhle zum Klettern, nach vorn offen: Boden bei 0, Decke bei {@code high}, Wände bei −{@code wide} und {@code wide}, hinten bei z = −5; die Flächen sind glatt genug,
     * dass man jeden Schritt sieht, aber gemischt aus Fels und Moos.
     */
    static void cavern(ServerLevel level, int y, int wide, int high, boolean ruin) {
        cavern(level, y, wide, high, n -> ruin ? n < 22 ? Blocks.MOSSY_STONE_BRICKS : n < 38 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS
                : n < 16 ? Blocks.MOSS_BLOCK : n < 34 ? Blocks.MOSSY_COBBLESTONE : n < 46 ? Blocks.ANDESITE : n < 56 ? Blocks.TUFF : Blocks.STONE);
        RandomSource random = RandomSource.create(78);
        for (int x = -wide + 1; x < wide; x++) {
            if (random.nextInt(3) == 0) {
                set(level, x, y, -4, random.nextBoolean() ? Blocks.FERN : Blocks.MOSS_CARPET);
            }
        }
    }

    /** Dieselbe Höhle aus anderem Gestein ({@code stone}: aus 0 bis 99 wird ein Block). */
    static void cavern(ServerLevel level, int y, int wide, int high, java.util.function.IntFunction<Block> stone) {
        RandomSource random = RandomSource.create(77);
        for (int x = -wide - 4; x <= wide + 4; x++) {
            for (int z = -8; z <= 2; z++) {
                for (int dy = -2; dy <= high + 3; dy++) {
                    boolean solid = dy < 0 || dy >= high || Math.abs(x) >= wide || z <= -5;
                    BlockState state = Blocks.AIR.defaultBlockState();
                    if (solid) {
                        state = stone.apply(random.nextInt(100)).defaultBlockState();
                    }
                    set(level, x, y + dy, z, state);
                }
            }
        }
        for (int x = -wide + 1; x < wide; x += 2) {
            for (int z = -4; z <= 4; z += 2) {
                for (int dy = 1; dy < high; dy += 2) {
                    BlockPos at = new BlockPos(OX + x, y + dy, OZ + z);
                    level.setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), Block.UPDATE_CLIENTS);
                }
            }
        }
        set(level, -wide + 1, y, -4, Blocks.LANTERN);
        set(level, wide - 1, y, -4, Blocks.LANTERN);
    }

    /** Die Heimat der großen Spinnen: ein Nest voller Weben, eine Eishöhle oder der Sternenhimmel der Leere; {@code wide} und {@code high} wie bei der Höhle. */
    static void nest(ServerLevel level, int y, String kind, int wide, int high) {
        RandomSource random = RandomSource.create(kind.hashCode());
        switch (kind) {
            case "eis" -> cavern(level, y, wide, high, n -> n < 50 ? Blocks.DEEPSLATE : n < 68 ? Blocks.COBBLED_DEEPSLATE : n < 80 ? Blocks.PACKED_ICE : n < 86 ? Blocks.BLUE_ICE : Blocks.TUFF);
            case "stern" -> cavern(level, y, wide, high, n -> n < 7 ? Blocks.CRYING_OBSIDIAN : n < 40 ? Blocks.BLACKSTONE : n < 52 ? Blocks.POLISHED_BLACKSTONE_BRICKS : n < 60 ? Blocks.AMETHYST_BLOCK : Blocks.OBSIDIAN);
            default -> cavern(level, y, wide, high, n -> n < 24 ? Blocks.COBBLED_DEEPSLATE : n < 40 ? Blocks.MOSSY_COBBLESTONE : n < 54 ? Blocks.TUFF : n < 60 ? Blocks.BONE_BLOCK : Blocks.DEEPSLATE);
        }
        for (int x = -wide + 1; x < wide; x++) {
            for (int z = -4; z <= 1; z++) {
                boolean edge = z <= -3 || Math.abs(x) >= wide - 2;
                if (kind.equals("nest")) {
                    if (edge && random.nextInt(4) == 0) {
                        set(level, x, y + high - 1, z, Blocks.COBWEB);
                    }
                    if (edge && random.nextInt(6) == 0) {
                        set(level, x, y, z, random.nextInt(3) == 0 ? Blocks.BONE_BLOCK : Blocks.COBWEB);
                    }
                } else if (edge && random.nextInt(5) == 0) {
                    set(level, x, y, z, kind.equals("eis") ? Blocks.PACKED_ICE : Blocks.AMETHYST_CLUSTER);
                }
            }
        }
    }
}
