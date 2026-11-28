package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Kürbiskutsche (seit 2.0): am Rand eines Feldwegs steht eine Kutsche aus einem riesigen Kürbis – um Mitternacht ist
 * der Zauber verflogen, ein Rad ist abgesprungen und liegt im Gras, die Kutsche ruht hinten links auf einem Fass. Innen
 * Sitze aus rotem Samt und die Truhe der Reisenden, außen der Bock des Kutschers mit Laterne, hinten der Koffer. Zwei
 * Hasen – die Pferde von vorhin – hoppeln herum, die gute Fee wacht. Daneben wächst ein Kürbisbeet.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden (Fußboden y = -1); die Kutsche steht längs der x-Achse, die Tür liegt im Süden.
 */
final class PumpkinCarriage {
    /** Mitte und Halbachsen des Kürbisses. */
    static final int CY = 5;
    static final double RX = 4.6, RY = 3.6, RZ = 3.6;
    static final int FLOOR = 3;
    static final BlockPos CHEST = new BlockPos(0, FLOOR + 1, -2);
    static final double PAD = 12.5;

    private PumpkinCarriage() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.PUMPKIN_CARRIAGE, "kuerbiskutsche", "Pumpkin Carriage", "Kürbiskutsche", 3, Wonders.Ground.LAND, false,
                PumpkinCarriage::plan, PumpkinCarriage::build, origin -> piece(origin, Rotation.NONE, 0x9A51L),
                new double[][] {Wonders.view(-11, 6, 12, 0, 4, 0), Wonders.view(12, 4, -9, 0, 4, 0), Wonders.view(1.5, FLOOR + 2.4, 1.6, -1, FLOOR + 1.2, -1.5),
                        Wonders.view(0.5, 2.5, 10, 0, 3.5, 2), Wonders.view(-14, 3, -3, -5, 0.5, -5)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 10, 3);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        return new SitePiece(SiteKind.PUMPKIN_CARRIAGE, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, -6, -r, r, 16, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Carriage(b).build();
    }

    private static final class Carriage {
        private final VillageBuilder b;
        private final Kit.Wood glimmer = Kit.Wood.mod("glimmerwood", Kit.oak());

        Carriage(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.pad(this.b, PAD, Kit.s(FaeBlocks.FAE_GRASS.get()), Kit.s(FaeBlocks.FAE_SOIL.get()), 12);
            this.road();
            this.body();
            this.wheels();
            this.inside();
            this.box();
            this.patch();
            Kit.mob(this.b, ModEntities.HARE.get(), 8, 0, 2, Direction.WEST);
            Kit.mob(this.b, ModEntities.HARE.get(), 9, 0, -2, Direction.WEST);
            Kit.mob(this.b, ModEntities.FAIRY.get(), -6, 2, 5, Direction.EAST);
        }

        private static double shape(double x, double y, double z) {
            return x * x / (RX * RX) + y * y / (RY * RY) + z * z / (RZ * RZ);
        }

        /** Der Feldweg: festgetretene Erde längs der Kutsche, an den Rändern Gras. */
        private void road() {
            for (int x = -16; x <= 16; x++) {
                for (int z = 5; z <= 8; z++) {
                    if (Math.sqrt(x * x + z * z) > PAD + 2) {
                        continue;
                    }
                    this.b.set(x, -1, z, (z == 5 || z == 8) && this.b.chance(x, 3, z, 0.5f) ? Kit.s(FaeBlocks.FAE_GRASS.get()) : Kit.s(Blocks.DIRT_PATH));
                }
            }
        }

        /** Der Kürbis: eine Schale aus Kürbissen (innen hohl), oben ein Stiel mit Blättern; Fenster und Tür. */
        private void body() {
            int R = (int) Math.ceil(RX);
            for (int x = -R; x <= R; x++) {
                for (int y = -4; y <= 4; y++) {
                    for (int z = -4; z <= 4; z++) {
                        double s = shape(x, y, z);
                        if (s > 1.0) {
                            continue;
                        }
                        boolean inner = shape(x * RX / (RX - 1.1), y * RY / (RY - 1.1), z * RZ / (RZ - 1.1)) <= 1.0;
                        this.b.set(x, CY + y, z, inner ? Kit.s(Blocks.AIR) : Kit.s(Blocks.PUMPKIN));
                    }
                }
            }
            // der Stiel mit Blättern
            for (int y = CY + 4; y <= CY + 5; y++) {
                this.b.set(0, y, 0, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
            }
            this.b.set(1, CY + 5, 0, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            BlockState leaf = Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            for (int[] p : new int[][] {{-1, 0}, {0, 1}, {0, -1}, {-1, 1}}) {
                this.b.set(p[0], CY + 4, p[1], leaf);
            }
            // Fenster: vorn, hinten und an der Rückseite
            for (int y = CY; y <= CY + 1; y++) {
                this.b.set(4, y, 0, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.YELLOW)));
                this.b.set(-4, y, 0, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.YELLOW)));
                this.b.set(0, y, -3, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.YELLOW)));
                this.b.set(-1, y, -3, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.YELLOW)));
            }
            // die Tür im Süden mit einem Tritt davor (Treppe hinab bis auf den Weg)
            this.b.set(0, FLOOR, 3, this.glimmer.planks().defaultBlockState());
            this.b.door(0, FLOOR + 1, 3, this.glimmer.door(), Direction.NORTH);
            this.b.set(0, FLOOR + 3, 3, Kit.s(Blocks.PUMPKIN));
            for (int i = 0; i <= FLOOR; i++) {
                int z = 4 + i;
                int y = FLOOR - i;
                this.b.set(0, y, z, VillageBuilder.stairs(this.glimmer.stairs(), Direction.NORTH, Half.BOTTOM));
                for (int yy = 0; yy < y; yy++) {
                    this.b.set(0, yy, z, this.glimmer.planks().defaultBlockState());
                }
            }
        }

        /** Die Räder: drei stehen, das vierte (vorn links) ist abgesprungen und liegt im Gras; dort stützt ein Fass. */
        private void wheels() {
            for (int[] w : new int[][] {{3, 3}, {-3, 3}, {3, -3}}) {
                int cx = w[0];
                int z = w[1] > 0 ? 4 : -4;
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dy = -2; dy <= 2; dy++) {
                        double d = Math.sqrt(dx * dx + dy * dy);
                        if (d > 2.4) {
                            continue;
                        }
                        BlockState state;
                        if (dx == 0 && dy == 0) {
                            state = Kit.s(Blocks.GLAZED_TERRACOTTA.pick(DyeColor.YELLOW));
                        } else if (d > 1.5) {
                            state = Kit.s(Blocks.DYED_TERRACOTTA.pick(DyeColor.YELLOW));
                        } else if (dx == 0 || dy == 0) {
                            state = Blocks.STRIPPED_BIRCH_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, dx == 0 ? Direction.Axis.Y : Direction.Axis.X);
                        } else {
                            continue;
                        }
                        this.b.set(cx + dx, 2 + dy, z, state);
                    }
                }
            }
            // das abgesprungene Rad liegt flach im Gras
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > 2.4) {
                        continue;
                    }
                    BlockState state = dx == 0 && dz == 0 ? Kit.s(Blocks.GLAZED_TERRACOTTA.pick(DyeColor.YELLOW))
                            : d > 1.5 ? Kit.s(Blocks.DYED_TERRACOTTA.pick(DyeColor.YELLOW))
                            : dx == 0 || dz == 0 ? Blocks.STRIPPED_BIRCH_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, dx == 0 ? Direction.Axis.Z : Direction.Axis.X)
                            : null;
                    if (state != null) {
                        this.b.set(-7 + dx, 0, -7 + dz, state);
                    }
                }
            }
            // Achsen und die Stütze unter der Ecke ohne Rad
            for (int x : new int[] {3, -3}) {
                for (int z = -3; z <= 3; z++) {
                    if (this.b.get(x, 2, z).isAir()) {
                        this.b.set(x, 2, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                    }
                }
            }
            this.b.set(-3, 0, -3, Kit.s(Blocks.BARREL));
            this.b.set(-3, 1, -3, this.glimmer.planks().defaultBlockState());
        }

        /** Drinnen: ein Boden, Sitze aus rotem Samt einander gegenüber, die Truhe, ein Teppich und eine Laterne. */
        private void inside() {
            for (int x = -3; x <= 3; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (shape(x, FLOOR - CY, z) <= 1.0 && this.b.get(x, FLOOR, z).isAir()) {
                        this.b.set(x, FLOOR, z, this.glimmer.planks().defaultBlockState());
                    }
                }
            }
            for (int z = -1; z <= 1; z++) {
                this.b.set(-2, FLOOR + 1, z, VillageBuilder.stairs(Blocks.WOOL_STAIRS.pick(DyeColor.RED), Direction.WEST, Half.BOTTOM));
                this.b.set(2, FLOOR + 1, z, VillageBuilder.stairs(Blocks.WOOL_STAIRS.pick(DyeColor.RED), Direction.EAST, Half.BOTTOM));
            }
            for (int z = -1; z <= 2; z++) {
                this.b.set(0, FLOOR + 1, z, Kit.s(Blocks.CARPET.pick(DyeColor.RED)));
                this.b.set(-1, FLOOR + 1, z, Kit.s(Blocks.CARPET.pick(DyeColor.RED)));
                this.b.set(1, FLOOR + 1, z, Kit.s(Blocks.CARPET.pick(DyeColor.RED)));
            }
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("pumpkin_carriage"));
            this.b.hangingLantern(0, CY + 2, 0, Blocks.LANTERN);
        }

        /** Vorn der Bock des Kutschers mit Laterne, hinten der Koffer der Reisenden. */
        private void box() {
            for (int z = -1; z <= 1; z++) {
                this.b.set(5, 3, z, this.glimmer.planks().defaultBlockState());
                this.b.set(6, 3, z, this.glimmer.planks().defaultBlockState());
            }
            this.b.set(5, 4, 0, VillageBuilder.stairs(this.glimmer.stairs(), Direction.WEST, Half.BOTTOM));
            this.b.set(5, 4, 1, VillageBuilder.stairs(this.glimmer.stairs(), Direction.WEST, Half.BOTTOM));
            this.b.set(6, 4, -1, this.glimmer.fence().defaultBlockState());
            this.b.set(6, 5, -1, Kit.s(Blocks.LANTERN));
            for (int y = 0; y <= 2; y++) {
                this.b.set(6, y, 0, this.glimmer.fence().defaultBlockState());
            }
            this.b.set(-6, 3, 0, this.glimmer.planks().defaultBlockState());
            this.b.set(-5, 3, 0, this.glimmer.planks().defaultBlockState());
            Kit.lootBarrel(this.b, -6, 4, 0, Kit.loot("pumpkin_carriage_trunk"));
            for (int y = 0; y <= 2; y++) {
                this.b.set(-6, y, 0, this.glimmer.fence().defaultBlockState());
            }
        }

        /** Ein Kürbisbeet mit Ranken und reifen Kürbissen nördlich der Kutsche; zwei Kürbisse leuchten. */
        private void patch() {
            for (int x = 1; x <= 7; x++) {
                for (int z = -9; z <= -7; z++) {
                    this.b.set(x, -1, z, z == -8 ? Kit.s(Blocks.WATER) : Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
                }
            }
            for (int x = 1; x <= 7; x += 2) {
                this.b.set(x, 0, -7, Blocks.ATTACHED_PUMPKIN_STEM.defaultBlockState().setValue(AttachedStemBlock.FACING, Direction.SOUTH));
                this.b.set(x, 0, -6, Kit.s(Blocks.PUMPKIN));
                if (x < 7) {
                    this.b.set(x + 1, 0, -9, Blocks.ATTACHED_PUMPKIN_STEM.defaultBlockState().setValue(AttachedStemBlock.FACING, Direction.NORTH));
                    this.b.set(x + 1, 0, -10, Kit.s(Blocks.PUMPKIN));
                }
            }
            this.b.set(9, 0, -7, Blocks.JACK_O_LANTERN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, Direction.WEST));
            this.b.set(-9, 0, 3, Blocks.JACK_O_LANTERN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, Direction.EAST));
        }
    }
}
