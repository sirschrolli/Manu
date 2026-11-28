package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Gezeitensäulen (seit 2.0): ein Kreis aus acht mächtigen Säulen aus Gezeitenziegeln auf einem Riff des Urmeers, so
 * hoch, dass sie aus dem Wasser ragen – auf zweien brennt oben ein Licht, zwei Paare tragen einen Sturz. Zwei Säulen sind
 * geborsten, ihre Trümmer liegen im Sand. Bänder aus gemeißeltem Gezeitenstein leuchten im Wasser. In der Mitte ein runder
 * Stufensockel mit dem Altar des Meervolks, davor eine Truhe mit Opfergaben. Eine Meerjungfrau und ein Triton wachen.
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste Wasserblock über dem Grund (Sand y = -1).
 */
final class TidePillars {
    /** Radius des Säulenkreises. */
    static final int RING = 9;
    /** Höchstens so hoch werden die Säulen (in tiefem Wasser bleiben sie unter dem Spiegel). */
    static final int MAX_TOP = 26;
    static final BlockPos CHEST = new BlockPos(0, 1, 2);

    private TidePillars() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.TIDE_PILLARS, "gezeitensaeulen", "Tide Pillars", "Gezeitensäulen", 3, Wonders.Ground.SEABED, false,
                TidePillars::plan, TidePillars::build, origin -> piece(origin, Rotation.NONE, 0x8A51L),
                new double[][] {Wonders.view(-17, 9, 17, 0, 6, 0), Wonders.view(0.5, 3.2, 6.5, 0, 1.5, 0), Wonders.view(15, 4, -7, 0, 8, 0),
                        Wonders.view(-7, 2.5, -13, 0, 5, 0), Wonders.view(11, 15, 12, 0, 10, 0)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.seabed(context, terrain, 12, 4, 5);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.TIDE_PILLARS, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -16, -6, -16, 16, MAX_TOP + 4, 16));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Circle(b).build();
    }

    private static final class Circle {
        private final VillageBuilder b;
        private int top;

        Circle(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.clearSea(this.b, 16, -1, MAX_TOP + 3);
            int surface = 0;
            while (surface < MAX_TOP && this.b.get(0, surface, 0).getFluidState().is(FluidTags.WATER)) {
                surface++;
            }
            this.top = Math.min(MAX_TOP, Math.max(12, surface + 3));
            int[][] pillars = new int[8][];
            for (int i = 0; i < 8; i++) {
                double a = Math.PI / 4 * i + Math.PI / 8;
                pillars[i] = new int[] {(int) Math.round(Math.cos(a) * RING), (int) Math.round(Math.sin(a) * RING)};
            }
            for (int i = 0; i < 8; i++) {
                boolean broken = i == 2 || i == 6;
                this.pillar(pillars[i][0], pillars[i][1], broken ? this.top * 3 / 5 : this.top, broken);
                if (broken) {
                    this.rubble(pillars[i][0], pillars[i][1], i);
                } else if (i == 3 || i == 7) {
                    this.light(pillars[i][0], pillars[i][1]);
                }
            }
            this.lintel(pillars[0], pillars[1]);
            this.lintel(pillars[4], pillars[5]);
            this.dais();
            this.growth();
            Kit.mob(this.b, ModEntities.MERMAID.get(), 3, 2, -4, Direction.SOUTH);
            Kit.mob(this.b, ModEntities.TRITON.get(), -4, 1, 3, Direction.EAST);
            Kit.mob(this.b, ModEntities.GLOW_JELLYFISH.get(), 6, 8, 2, Direction.WEST);
        }

        private BlockState bricks(int x, int y, int z) {
            return Kit.wet(this.b.chance(x, y + 80, z, 0.15f) ? Kit.s(SeaBlocks.TIDE_STONE.base().get()) : Kit.s(SeaBlocks.TIDE_STONE_BRICKS.base().get()));
        }

        private boolean wet(int x, int y, int z) {
            return this.b.get(x, y, z).getFluidState().is(FluidTags.WATER);
        }

        /** Der erste Block über dem Grund bei (x, z). */
        private int ground(int x, int z) {
            for (int y = 5; y >= -6; y--) {
                if (VillageBuilder.isSolidGround(this.b.get(x, y - 1, z)) && !this.b.get(x, y - 1, z).is(SeaBlocks.TIDE_STONE_BRICKS.base().get())) {
                    return y;
                }
            }
            return 0;
        }

        /** Eine Säule aus 2×2 Ziegeln vom Grund bis {@code height}, Bänder aus gemeißeltem Stein, oben ein Kapitell. */
        private void pillar(int cx, int cz, int height, boolean broken) {
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 1; dz++) {
                    int x = cx + dx, z = cz + dz;
                    int g = this.ground(x, z);
                    for (int y = g - 1; y < height; y++) {
                        boolean band = y > 0 && y % 6 == 3;
                        this.b.set(x, y, z, band ? Kit.s(SeaBlocks.CHISELED_TIDE_STONE.get()) : this.bricks(x, y, z));
                    }
                    if (broken) {
                        if ((dx + dz) % 2 == 0) {
                            this.b.set(x, height, z, this.bricks(x, height, z));
                        }
                    } else {
                        // das Kapitell: Treppen nach außen
                        Direction out = dx == 0 ? Direction.WEST : Direction.EAST;
                        Direction out2 = dz == 0 ? Direction.NORTH : Direction.SOUTH;
                        this.cornice(x + out.getStepX(), height - 1, z, out.getOpposite());
                        this.cornice(x, height - 1, z + out2.getStepZ(), out2.getOpposite());
                        this.b.set(x, height, z, this.bricks(x, height, z));
                    }
                }
            }
        }

        private void cornice(int x, int y, int z, Direction toward) {
            BlockState stair = VillageBuilder.stairs(SeaBlocks.TIDE_STONE_BRICKS.stairs().get(), toward, Half.TOP);
            this.b.set(x, y, z, this.wet(x, y, z) ? Kit.wet(stair) : stair);
        }

        /** Ein Licht oben auf der Säule: Laterne über dem Wasser, Tiefseelaterne darunter. */
        private void light(int cx, int cz) {
            BlockState lantern = this.wet(cx, this.top + 1, cz) ? Kit.wet(SeaBlocks.DEEP_SEA_LANTERN.get().defaultBlockState())
                    : Blocks.LANTERN.defaultBlockState();
            this.b.set(cx, this.top + 1, cz, lantern.setValue(LanternBlock.HANGING, false));
        }

        /** Ein Sturz von Säule zu Säule auf deren Kapitellen. */
        private void lintel(int[] a, int[] c) {
            int steps = Math.max(Math.abs(c[0] - a[0]), Math.abs(c[1] - a[1]));
            for (int i = 0; i <= steps; i++) {
                int x = (int) Math.round(a[0] + 0.5 + (c[0] - a[0]) * (double) i / steps - 0.5);
                int z = (int) Math.round(a[1] + 0.5 + (c[1] - a[1]) * (double) i / steps - 0.5);
                for (int dx = 0; dx <= 1; dx++) {
                    for (int dz = 0; dz <= 1; dz++) {
                        this.b.set(x + dx, this.top + 1, z + dz, this.bricks(x + dx, this.top + 1, z + dz));
                    }
                }
            }
        }

        /** Trümmer einer geborstenen Säule: ein umgestürztes Stück liegt nach außen im Sand. */
        private void rubble(int cx, int cz, int i) {
            double a = Math.PI / 4 * i + Math.PI / 8;
            int dx = (int) Math.round(Math.cos(a) * 1.0);
            int dz = (int) Math.round(Math.sin(a) * 1.0);
            for (int k = 3; k <= 7; k++) {
                int x = cx + dx * k, z = cz + dz * k;
                int g = this.ground(x, z);
                this.b.set(x, g, z, k % 3 == 0 ? Kit.s(SeaBlocks.CHISELED_TIDE_STONE.get()) : this.bricks(x, g, z));
                if (k < 6) {
                    this.b.set(x + Math.abs(dz), g, z + Math.abs(dx), this.bricks(x + 1, g, z));
                }
            }
            this.b.set(cx - dx * 2, this.ground(cx - dx * 2, cz - dz * 2), cz - dz * 2, Kit.wet(SeaBlocks.TIDE_STONE_BRICKS.slab().get().defaultBlockState()));
        }

        /** Der Stufensockel in der Mitte mit dem Altar, Seegurken und der Truhe mit den Opfergaben. */
        private void dais() {
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > 5.2) {
                        continue;
                    }
                    for (int y = -2; y <= 0; y++) {
                        this.b.set(x, y, z, this.bricks(x, y, z));
                    }
                    if (d > 4.2) {
                        Direction out = Math.abs(x) >= Math.abs(z) ? (x > 0 ? Direction.EAST : Direction.WEST) : (z > 0 ? Direction.SOUTH : Direction.NORTH);
                        this.b.set(x, 0, z, Kit.wet(VillageBuilder.stairs(SeaBlocks.TIDE_STONE_BRICKS.stairs().get(), out.getOpposite(), Half.BOTTOM)));
                    } else if (d > 3.2 && (x == 0 || z == 0)) {
                        this.b.set(x, 0, z, Kit.s(SeaBlocks.CHISELED_TIDE_STONE.get()));
                    }
                }
            }
            this.b.set(0, 1, 0, Kit.s(SeaBlocks.CHISELED_TIDE_STONE.get()));
            this.b.set(0, 2, 0, Kit.wet(VillageBuilder.slab(SeaBlocks.TIDE_STONE_BRICKS.slab().get(),
                    net.minecraft.world.level.block.state.properties.SlabType.BOTTOM)));
            for (int[] p : new int[][] {{1, 0}, {-1, 0}, {0, -1}}) {
                this.b.set(p[0], 1, p[1], Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 2 + Math.floorMod(p[0] - p[1], 3)));
            }
            this.b.chest(CHEST.getX(), CHEST.getY(), CHEST.getZ(), Kit.wet(Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH)),
                    Kit.loot("tide_pillars"));
        }

        /** Seegras, Korallen und Anemonen im Kreis, Riesentang außen. */
        private void growth() {
            for (int x = -14; x <= 14; x++) {
                for (int z = -14; z <= 14; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d < 5.5 || !this.b.chance(x, 90, z, 0.14f)) {
                        continue;
                    }
                    int g = this.ground(x, z);
                    if (!this.b.get(x, g, z).is(Blocks.WATER)) {
                        continue;
                    }
                    float n = this.b.noise(x, 91, z);
                    BlockState plant = n < 0.4f ? Kit.s(Blocks.SEAGRASS) : n < 0.55f ? Kit.s(Blocks.BRAIN_CORAL) : n < 0.7f ? Kit.s(Blocks.BUBBLE_CORAL_FAN)
                            : n < 0.85f ? Kit.wet(SeaBlocks.anemones().get(Math.floorMod(x * 3 + z, 4)).get().defaultBlockState()) : Kit.s(Blocks.TALL_SEAGRASS);
                    if (plant.is(Blocks.TALL_SEAGRASS)) {
                        if (!this.b.get(x, g + 1, z).is(Blocks.WATER)) {
                            continue;
                        }
                        this.b.set(x, g, z, plant.setValue(net.minecraft.world.level.block.TallSeagrassBlock.HALF,
                                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
                        this.b.set(x, g + 1, z, plant.setValue(net.minecraft.world.level.block.TallSeagrassBlock.HALF,
                                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
                    } else {
                        this.b.set(x, g, z, plant);
                    }
                }
            }
            for (int[] k : new int[][] {{-13, 4}, {12, -9}, {6, 13}}) {
                int g = this.ground(k[0], k[1]);
                int h = 0;
                while (h < 10 + Math.floorMod(k[0] * 7 + k[1], 6) && this.b.get(k[0], g + h + 1, k[1]).is(Blocks.WATER)) {
                    h++;
                }
                for (int y = g; y < g + h; y++) {
                    this.b.set(k[0], y, k[1], y == g + h - 1 ? Kit.s(SeaBlocks.GIANT_KELP.get()) : Kit.s(SeaBlocks.GIANT_KELP_PLANT.get()));
                }
            }
        }
    }
}
