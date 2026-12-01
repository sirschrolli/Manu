package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.abyss.AbyssTerrain;
import io.github.sirschrolli.kingdomsatwar.block.crop.BerryBushBlock;
import io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Schwebegarten (seit 2.0): mitten im Chaos ein stiller Garten auf treibenden Inseln. Auf der großen Insel ein Teich
 * mit Seerosen, ein Kirschbaum, eine Laube, Beete voller Früchte aus allen Welten – Chaosbohnen, Schwebebeeren,
 * Feenbeeren, Sternfrüchte – und ein Hubkristall, der Besucher sanft hinauf zur kleinen Insel trägt, wo zwischen Blumen die
 * Truhe des Gärtners steht. Zwei weitere Inselchen treiben daneben: eine mit einem Bienenbaum, eine mit einer Bank.
 *
 * <p>Eigene Koordinaten: y = 0 ist die Oberfläche der großen Insel (Fußboden y = -1).
 */
final class FloatingGarden {
    /** Die kleine Insel über dem Hubkristall. */
    static final int UPPER = 11;
    static final int LX = 0;
    static final int LZ = -5;
    static final BlockPos CHEST = new BlockPos(LX + 1, UPPER, LZ - 2);

    private FloatingGarden() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.FLOATING_GARDEN, "schwebegarten", "Floating Garden", "Schwebegarten", 3, Wonders.Ground.AIR, false,
                FloatingGarden::plan, FloatingGarden::build, origin -> piece(origin, Rotation.NONE, 0x7B61L),
                new double[][] {Wonders.view(-15, 11, 15, 0, 4, -1), Wonders.view(14, -8, -12, 0, 0, 0), Wonders.view(4.5, 1.6, 5.5, -2, 0.5, 0),
                        Wonders.view(LX + 3.5, UPPER + 1.7, LZ + 2.5, LX, UPPER + 0.5, LZ - 2), Wonders.view(-13, 0.8, -10.5, 0, 3, -2)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.sky(context, terrain, seed, AbyssTerrain.BOTTOM + 40, AbyssTerrain.TOP - 40, 12, 3);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.FLOATING_GARDEN, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -18, -18, -18, 18, 22, 18));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Garden(b).build();
    }

    private static final class Garden {
        private final VillageBuilder b;

        Garden(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            for (int x = -17; x <= 17; x++) {
                for (int z = -17; z <= 17; z++) {
                    for (int y = -16; y <= 20; y++) {
                        if (!this.b.get(x, y, z).isAir()) {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
            Kit.floatingRock(this.b, 0, 0, 10.5, 12, Kit.s(Blocks.GRASS_BLOCK), Kit.s(Blocks.DIRT), Kit.s(AbyssBlocks.CHAOS_STONE.base().get()),
                    Kit.s(Blocks.MOSSY_COBBLESTONE), 0.06f);
            this.pond();
            this.tree(5, 3);
            this.arbor();
            this.beds();
            this.lift();
            this.isles();
            this.flowers();
        }

        /** Der Teich: zwei tief, mit Seerosen und einem Rand aus moosigem Stein. */
        private void pond() {
            for (int x = -8; x <= -2; x++) {
                for (int z = 0; z <= 6; z++) {
                    double d = Math.sqrt((x + 5) * (x + 5) + (z - 3) * (z - 3) * 1.2) + (this.b.noise(x, 21, z) - 0.5) * 0.8;
                    if (d > 3.2) {
                        continue;
                    }
                    int depth = d < 2.0 ? 2 : 1;
                    for (int y = -1; y >= -depth; y--) {
                        this.b.set(x, y, z, Kit.s(Blocks.WATER));
                    }
                    this.b.set(x, -depth - 1, z, Kit.s(Blocks.CLAY));
                    if (depth == 2 && this.b.chance(x, 22, z, 0.2f)) {
                        this.b.set(x, 0, z, Kit.s(Blocks.LILY_PAD));
                    }
                }
            }
            for (int[] r : new int[][] {{-2, 4}, {-8, 2}, {-5, 7}, {-6, -1}}) {
                if (!this.b.get(r[0], -1, r[1]).is(Blocks.WATER)) {
                    this.b.set(r[0], -1, r[1], Kit.s(Blocks.MOSSY_COBBLESTONE));
                }
            }
        }

        /** Ein Kirschbaum: ein kurzer Stamm, eine runde Krone aus Blüten, ein paar Blütenblätter am Boden. */
        private void tree(int cx, int cz) {
            for (int y = 0; y <= 4; y++) {
                this.b.set(cx, y, cz, Kit.s(Blocks.CHERRY_LOG));
            }
            this.b.set(cx + 1, 4, cz, Blocks.CHERRY_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X));
            for (int x = -3; x <= 3; x++) {
                for (int y = 4; y <= 7; y++) {
                    for (int z = -3; z <= 3; z++) {
                        double d = Math.sqrt(x * x + (y - 5.5) * (y - 5.5) * 1.8 + z * z) + (this.b.noise(cx + x, y, cz + z) - 0.5) * 0.9;
                        if (d <= 3.1 && this.b.get(cx + x, y, cz + z).isAir()) {
                            this.b.set(cx + x, y, cz + z, Blocks.CHERRY_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                        }
                    }
                }
            }
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    if (this.b.get(cx + x, 0, cz + z).isAir() && this.b.get(cx + x, -1, cz + z).is(Blocks.GRASS_BLOCK) && this.b.chance(cx + x, 23, cz + z, 0.3f)) {
                        this.b.set(cx + x, 0, cz + z, Blocks.PINK_PETALS.defaultBlockState()
                                .setValue(net.minecraft.world.level.block.FlowerBedBlock.AMOUNT, 1 + Math.floorMod(x + z, 4)));
                    }
                }
            }
        }

        /** Die Laube: vier Zaunpfosten, ein Dach aus Stufen, darunter eine Bank und eine Laterne. */
        private void arbor() {
            int cx = -6, cz = -5;
            for (int[] p : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
                for (int y = 0; y <= 2; y++) {
                    this.b.set(cx + p[0], y, cz + p[1], Kit.s(Blocks.CHERRY_FENCE));
                }
            }
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    int m = Math.max(Math.abs(x), Math.abs(z));
                    this.b.set(cx + x, m == 2 ? 3 : 4, cz + z, m == 2 ? VillageBuilder.slab(Blocks.CHERRY_SLAB, SlabType.BOTTOM)
                            : m == 1 ? Blocks.CHERRY_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true) : Kit.s(Blocks.CHERRY_PLANKS));
                }
            }
            this.b.set(cx, 3, cz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            this.b.set(cx - 1, 0, cz, VillageBuilder.stairs(Blocks.CHERRY_STAIRS, Direction.WEST, net.minecraft.world.level.block.state.properties.Half.BOTTOM));
            this.b.set(cx + 1, 0, cz, VillageBuilder.stairs(Blocks.CHERRY_STAIRS, Direction.EAST, net.minecraft.world.level.block.state.properties.Half.BOTTOM));
        }

        /** Beete mit Früchten aus allen Welten, eingefasst von Stufen. */
        private void beds() {
            Block[] bushes = {Cuisine.CHAOS_BEAN_BUSH.get(), Cuisine.FLOAT_BERRY_BUSH.get(), Cuisine.FAE_BERRY_BUSH.get(), Cuisine.STARFRUIT_BUSH.get()};
            // jeder Strauch in der Erde seiner Welt (sonst fiele er beim nächsten Anstoß ab)
            Block[] soils = {Blocks.ROOTED_DIRT, Blocks.END_STONE, io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_SOIL.get(),
                    io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_MOSS.get()};
            int[][] beds = {{6, -4}, {8, -4}, {1, 6}, {4, 6}};
            for (int i = 0; i < beds.length; i++) {
                int bx = beds[i][0];
                int bz = beds[i][1];
                for (int x = bx; x <= bx + 1; x++) {
                    for (int z = bz; z <= bz + 2; z++) {
                        this.b.set(x, -1, z, soils[i].defaultBlockState());
                        BlockState bush = bushes[i].defaultBlockState();
                        if (bush.hasProperty(BerryBushBlock.AGE)) {
                            bush = bush.setValue(BerryBushBlock.AGE, 2 + Math.floorMod(x + z, 2));
                        }
                        this.b.set(x, 0, z, bush);
                    }
                }
            }
        }

        /** Der Hubkristall: in einem Ring aus moosigem Stein, darüber die Öffnung in der kleinen Insel. */
        private void lift() {
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}) {
                this.b.set(LX + d[0], -1, LZ + d[1], Kit.s(Blocks.MOSSY_COBBLESTONE));
                this.b.set(LX + d[0], 0, LZ + d[1], Math.abs(d[0]) + Math.abs(d[1]) == 2 ? Kit.s(Blocks.MOSSY_COBBLESTONE_WALL) : Kit.s(Blocks.AIR));
            }
            this.b.set(LX, -1, LZ, Kit.s(Blocks.MOSSY_COBBLESTONE));
            this.b.set(LX, 0, LZ, AbyssBlocks.LIFT_CRYSTAL.get().defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
        }

        /** Die kleinen Inseln: oben die mit der Truhe (ein Loch über dem Kristall), daneben eine mit Bienenbaum und eine mit Bank. */
        private void isles() {
            this.isle(LX, UPPER, LZ, 4.2);
            // das Loch über dem Hubkristall
            for (int y = UPPER - 1; y >= UPPER - 8; y--) {
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        this.b.set(LX + x, y, LZ + z, Kit.s(Blocks.AIR));
                    }
                }
            }
            // ein Kranz aus Zaun um das Loch, mit einer Lücke zum Aussteigen
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == 2 && !(z == 2 && x == 0) && (Math.abs(x) + Math.abs(z)) < 4) {
                        this.b.set(LX + x, UPPER, LZ + z, Kit.s(Blocks.CHERRY_FENCE));
                    }
                }
            }
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("floating_garden"));
            for (int[] f : new int[][] {{-3, 1}, {3, 1}, {-1, -3}, {3, -1}, {-3, -1}}) {
                Kit.plant(this.b, LX + f[0], UPPER, LZ + f[1], (f[0] + f[1] & 1) == 0 ? Kit.s(Blocks.ALLIUM) : Kit.s(Blocks.AZURE_BLUET));
            }
            this.b.set(LX - 2, UPPER, LZ + 3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            // die Insel mit dem Bienenbaum
            this.isle(13, 4, 8, 3.3);
            for (int y = 4; y <= 7; y++) {
                this.b.set(13, y, 8, Kit.s(Blocks.OAK_LOG));
            }
            for (int x = -2; x <= 2; x++) {
                for (int y = 7; y <= 9; y++) {
                    for (int z = -2; z <= 2; z++) {
                        if (Math.abs(x) + Math.abs(z) + Math.abs(y - 8) <= 3 && this.b.get(13 + x, y, 8 + z).isAir()) {
                            this.b.set(13 + x, y, 8 + z, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                        }
                    }
                }
            }
            this.b.set(13, 6, 9, Blocks.BEE_NEST.defaultBlockState().setValue(net.minecraft.world.level.block.BeehiveBlock.FACING, Direction.SOUTH));
            // die Insel mit der Bank
            this.isle(-12, -3, -9, 3.0);
            Kit.chair(this.b, -12, -3, -9, Kit.Wood.vanilla("cherry", false), Direction.WEST);
            Kit.chair(this.b, -12, -3, -8, Kit.Wood.vanilla("cherry", false), Direction.WEST);
            this.b.set(-12, -3, -10, Kit.s(Blocks.CHERRY_FENCE));
            this.b.set(-12, -2, -10, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        }

        /** Eine kleine Insel bei (cx, cy, cz): Gras oben, ein spitzer Fels darunter, Wurzeln und Ranken. */
        private void isle(int cx, int cy, int cz, double r) {
            int R = (int) Math.ceil(r) + 1;
            for (int x = -R; x <= R; x++) {
                for (int z = -R; z <= R; z++) {
                    double d = Math.sqrt(x * x + z * z) + (this.b.noise(cx + x, cy, cz + z) - 0.5) * 1.2;
                    if (d > r) {
                        continue;
                    }
                    int depth = 1 + (int) Math.round((1.0 - d / r) * 6);
                    for (int k = 1; k <= depth; k++) {
                        this.b.set(cx + x, cy - k, cz + z, k == 1 ? Kit.s(Blocks.GRASS_BLOCK) : k <= 2 ? Kit.s(Blocks.DIRT)
                                : Kit.s(AbyssBlocks.CHAOS_STONE.base().get()));
                    }
                    if (this.b.chance(cx + x, cy + 3, cz + z, 0.12f)) {
                        this.b.set(cx + x, cy - depth - 1, cz + z, Kit.s(Blocks.HANGING_ROOTS));
                    }
                }
            }
        }

        /** Blumen und Gras auf der großen Insel. */
        private void flowers() {
            Block[] kinds = {Blocks.POPPY, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.LILY_OF_THE_VALLEY};
            for (int x = -10; x <= 10; x++) {
                for (int z = -10; z <= 10; z++) {
                    if (this.b.get(x, -1, z).is(Blocks.GRASS_BLOCK) && this.b.get(x, 0, z).isAir() && this.b.chance(x, 25, z, 0.22f)) {
                        this.b.set(x, 0, z, kinds[Math.floorMod(x * 5 + z * 3, kinds.length)].defaultBlockState());
                    }
                }
            }
        }
    }
}
