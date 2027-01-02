package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Pilzteestube (seit 2.0): ein riesiger Pilz im Pilzhain, in dessen Stiel zwei Pilzlinge eine Teestube führen. Unten
 * der Gastraum mit runden Tischen, einer Theke voller Kuchen und Kerzen und kleinen Fenstern; über eine Leiter geht es in
 * die Kammer der Wirte unter dem Hut. Der rosa Hut mit weißen Tupfen reicht weit über die Terrasse vor der Tür, auf der
 * Tische unter freiem Himmel stehen. Daneben wachsen zwei kleinere Riesenpilze, überall leuchten Laternenpilze.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden (Fußboden y = -1); die Tür liegt im Norden.
 */
final class MushroomTeaHouse {
    /** Halbmesser des Stiels, Höhe des oberen Bodens und Unterkante des Huts. */
    static final double STEM = 4.5;
    static final int UPPER = 5;
    static final int CAP = 9;
    static final BlockPos CHEST = new BlockPos(-2, UPPER + 1, 2);
    static final double PAD = 12.5;

    private MushroomTeaHouse() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.MUSHROOM_TEA_HOUSE, "pilzteestube", "Mushroom Tea House", "Pilzteestube", 3, Wonders.Ground.LAND, false,
                MushroomTeaHouse::plan, MushroomTeaHouse::build, origin -> piece(origin, Rotation.NONE, 0x9A11L),
                new double[][] {Wonders.view(-14, 9, -16, 0, 5, 0), Wonders.view(12, 4, -12, 0, 3, -5), Wonders.view(1.5, 1.6, -3, -1, 0.8, 2.5),
                        Wonders.view(-1.5, UPPER + 2.6, -1.5, 1, UPPER + 1.2, 2), Wonders.view(14, 12, 12, 0, 7, 0)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 10, 3);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        return new SitePiece(SiteKind.MUSHROOM_TEA_HOUSE, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, -6, -r, r, 18, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new House(b).build();
    }

    private static final class House {
        private final VillageBuilder b;
        private final Kit.Wood glimmer = Kit.Wood.mod("glimmerwood", Kit.oak());

        House(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.pad(this.b, PAD, Kit.s(FaeBlocks.FAE_MOSS.get()), Kit.s(FaeBlocks.FAE_SOIL.get()), 18);
            this.stem();
            this.groundFloor();
            this.upperFloor();
            this.cap();
            this.terrace();
            this.smallMushroom(9, 6, 5, FaeBlocks.AZURE_MUSHROOM_CAP.get(), 2.6);
            this.smallMushroom(-9, 5, 4, FaeBlocks.VIOLET_MUSHROOM_CAP.get(), 2.2);
            this.smallMushroom(7, -10, 3, FaeBlocks.ROSE_MUSHROOM_CAP.get(), 1.6);
            this.glow();
            Kit.mob(this.b, ModEntities.MUSHROOMLING.get(), 1, 0, 1, Direction.NORTH);
            Kit.mob(this.b, ModEntities.MUSHROOMLING.get(), -2, 0, -8, Direction.EAST);
            Kit.mob(this.b, ModEntities.FAIRY.get(), 3, 1, -9, Direction.WEST);
        }

        private BlockState stemBlock() {
            return Kit.s(FaeBlocks.FAE_MUSHROOM_STEM.get());
        }

        /** Der Stiel: eine runde Wand, unten etwas breiter (Wurzelansatz), mit Fenstern und einer Tür im Norden. */
        private void stem() {
            Kit.disc(this.b, 0, 0, STEM - 0.5, -1, this.glimmer.planks().defaultBlockState());
            Kit.roundWall(this.b, 0, 0, STEM, 0, CAP - 1, this.stemBlock());
            Kit.roundWall(this.b, 0, 0, STEM + 1, 0, 0, this.stemBlock());
            // der Türrahmen und die Tür
            for (int y = 0; y <= 2; y++) {
                this.b.set(-1, y, -5, this.stemBlock());
                this.b.set(1, y, -5, this.stemBlock());
            }
            this.b.set(0, 2, -5, this.stemBlock());
            this.b.door(0, 0, -5, this.glimmer.door(), Direction.SOUTH);
            this.b.set(0, -1, -5, this.glimmer.planks().defaultBlockState());
            this.b.set(0, 0, -6, Kit.s(Blocks.AIR));
            this.b.set(0, 3, -6, VillageBuilder.stairs(this.glimmer.stairs(), Direction.SOUTH, Half.TOP));
            this.b.set(-1, 3, -6, VillageBuilder.stairs(this.glimmer.stairs(), Direction.SOUTH, Half.TOP));
            this.b.set(1, 3, -6, VillageBuilder.stairs(this.glimmer.stairs(), Direction.SOUTH, Half.TOP));
            // Fenster: unten rund um, oben zwei
            for (int[] w : new int[][] {{5, 0}, {-5, 0}, {0, 5}, {4, 3}, {-4, 3}}) {
                Kit.window(this.b, w[0], 1, w[1], 2, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.PINK)));
            }
            for (int[] w : new int[][] {{5, 0}, {-5, 0}, {0, 5}}) {
                Kit.window(this.b, w[0], UPPER + 1, w[1], 2, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.PINK)));
            }
        }

        /** Der Gastraum: zwei runde Tische mit Stühlen, die Theke mit Kuchen, Kerzen und Teekanne, Laternen. */
        private void groundFloor() {
            for (int[] t : new int[][] {{-2, -1}, {2, -1}}) {
                Kit.table(this.b, t[0], 0, t[1], this.glimmer);
                Kit.chair(this.b, t[0] - 1, 0, t[1], this.glimmer, Direction.EAST);
                Kit.chair(this.b, t[0] + 1, 0, t[1], this.glimmer, Direction.WEST);
            }
            for (int x = -2; x <= 2; x++) {
                this.b.set(x, 0, 3, this.glimmer.log(Direction.Axis.X));
            }
            this.b.set(-2, 1, 3, Kit.s(Blocks.CAKE));
            this.b.set(-1, 1, 3, Kit.s(Blocks.DECORATED_POT));
            this.b.set(0, 1, 3, Blocks.DYED_CANDLE.pick(DyeColor.PINK).defaultBlockState().setValue(CandleBlock.CANDLES, 3)
                    .setValue(CandleBlock.LIT, true));
            this.b.set(1, 1, 3, Kit.s(Blocks.CAKE));
            this.b.set(2, 1, 3, Kit.s(Blocks.BREWING_STAND));
            Kit.lootBarrel(this.b, -3, 0, 2, Kit.loot("mushroom_tea_house_pantry"));
            this.b.set(3, 0, 2, Kit.s(Blocks.BARREL));
            this.b.ladder(3, 0, UPPER, -2, Direction.WEST);
            this.b.hangingLantern(0, 3, 0, Blocks.LANTERN);
        }

        /** Die Kammer der Wirte unter dem Hut: Bett, Truhe, ein Teppich, eine Lampe. */
        private void upperFloor() {
            Kit.disc(this.b, 0, 0, STEM - 0.5, UPPER, this.glimmer.planks().defaultBlockState());
            this.b.set(3, UPPER, -2, Kit.s(Blocks.AIR));
            this.b.ladder(3, UPPER, UPPER + 1, -2, Direction.WEST);
            this.b.bed(-1, UPPER + 1, 3, Blocks.BED.pick(DyeColor.MAGENTA), Direction.WEST);
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.NORTH, Kit.loot("mushroom_tea_house"));
            for (int x = -1; x <= 1; x++) {
                for (int z = -2; z <= 0; z++) {
                    this.b.set(x, UPPER + 1, z, Kit.s(Blocks.CARPET.pick(DyeColor.PINK)));
                }
            }
            Kit.facing(this.b, 2, UPPER + 1, 2, Blocks.CARTOGRAPHY_TABLE, Direction.WEST);
            this.b.hangingLantern(0, UPPER + 3, 0, Blocks.LANTERN);
        }

        /** Der Hut: ein flacher Dom, rosa mit weißen Tupfen; unten am Rand die Lamellen. */
        private void cap() {
            double[] radius = {8.6, 8.8, 8.4, 7.6, 6.2, 3.8};
            for (int i = 0; i < radius.length; i++) {
                int y = CAP + i;
                double r = radius[i];
                int R = (int) Math.ceil(r);
                for (int x = -R; x <= R; x++) {
                    for (int z = -R; z <= R; z++) {
                        double d = Math.sqrt(x * x + z * z);
                        if (d > r) {
                            continue;
                        }
                        boolean top = i == radius.length - 1 || d > radius[i + 1] - 0.6;
                        BlockState state;
                        if (i == 0 && d < r - 1.0) {
                            // Lamellen an der Unterseite
                            state = d <= STEM + 0.5 ? this.stemBlock() : Kit.s(Blocks.MUSHROOM_STEM);
                        } else if (top && this.b.chance((int) Math.floor(x / 2.0), y, (int) Math.floor(z / 2.0), 0.16f)) {
                            state = Kit.s(Blocks.MUSHROOM_STEM);
                        } else {
                            state = Kit.s(FaeBlocks.ROSE_MUSHROOM_CAP.get());
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            // der Rand hängt etwas herab
            for (int x = -9; x <= 9; x++) {
                for (int z = -9; z <= 9; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > 7.8 && d <= 8.6 && this.b.chance(x, 30, z, 0.55f)) {
                        this.b.set(x, CAP - 1, z, Kit.s(FaeBlocks.ROSE_MUSHROOM_CAP.get()));
                    }
                }
            }
        }

        /** Die Terrasse vor der Tür: Pflaster, zwei Tische mit Stühlen, ein Zaun mit Laternen, ein Weg nach Norden. */
        private void terrace() {
            for (int x = -5; x <= 5; x++) {
                for (int z = -10; z <= -6; z++) {
                    this.b.set(x, -1, z, (x + z & 1) == 0 ? Kit.s(FaeBlocks.FAESTONE_BRICKS.base().get()) : Kit.s(FaeBlocks.MOSSY_FAESTONE_BRICKS.get()));
                }
            }
            for (int z = -14; z <= -11; z++) {
                for (int x = -1; x <= 1; x++) {
                    this.b.set(x, -1, z, this.b.chance(x, 31, z, 0.3f) ? Kit.s(FaeBlocks.MOSSY_FAESTONE_BRICKS.get()) : Kit.s(FaeBlocks.FAESTONE_BRICKS.base().get()));
                }
            }
            for (int[] t : new int[][] {{-3, -8}, {3, -8}}) {
                Kit.table(this.b, t[0], 0, t[1], this.glimmer);
                Kit.chair(this.b, t[0], 0, t[1] - 1, this.glimmer, Direction.SOUTH);
                Kit.chair(this.b, t[0], 0, t[1] + 1, this.glimmer, Direction.NORTH);
            }
            for (int x = -5; x <= 5; x++) {
                if (Math.abs(x) > 1) {
                    this.b.set(x, 0, -10, this.glimmer.fence().defaultBlockState());
                }
            }
            for (int z = -10; z <= -6; z++) {
                this.b.set(-5, 0, z, this.glimmer.fence().defaultBlockState());
                this.b.set(5, 0, z, this.glimmer.fence().defaultBlockState());
            }
            for (int[] p : new int[][] {{-2, -10}, {2, -10}, {-5, -6}, {5, -6}}) {
                this.b.set(p[0], 1, p[1], this.glimmer.fence().defaultBlockState());
                this.b.set(p[0], 2, p[1], Kit.s(Blocks.LANTERN));
            }
        }

        /** Ein kleinerer Riesenpilz: Stiel, Hut in zwei Lagen. */
        private void smallMushroom(int cx, int cz, int height, Block cap, double r) {
            int g = Kit.groundAt(this.b, cx, cz, 8);
            if (g == Integer.MIN_VALUE) {
                g = 0;
            }
            for (int y = g; y < g + height; y++) {
                this.b.set(cx, y, cz, this.stemBlock());
            }
            Kit.disc(this.b, cx, cz, r, g + height, Kit.s(cap));
            Kit.disc(this.b, cx, cz, Math.max(0.8, r - 1.3), g + height + 1, Kit.s(cap));
            for (int x = -(int) Math.ceil(r); x <= Math.ceil(r); x++) {
                for (int z = -(int) Math.ceil(r); z <= Math.ceil(r); z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > r - 0.8 && d <= r + 0.2 && this.b.chance(cx + x, 40, cz + z, 0.5f)) {
                        this.b.set(cx + x, g + height - 1, cz + z, Kit.s(cap));
                    }
                }
            }
        }

        /** Laternenpilze, Feensprossen und Mondglocken auf dem Moos ringsum. */
        private void glow() {
            for (int x = -16; x <= 16; x++) {
                for (int z = -16; z <= 16; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d < 6 || x >= -5 && x <= 5 && z >= -14 && z <= -6 || !this.b.chance(x, 50, z, 0.12f)) {
                        continue;
                    }
                    int g = Kit.groundAt(this.b, x, z, 6);
                    if (g == Integer.MIN_VALUE || !this.b.get(x, g, z).isAir()) {
                        continue;
                    }
                    float n = this.b.noise(x, 51, z);
                    Block plant = n < 0.4f ? FaeBlocks.LANTERN_MUSHROOM.get() : n < 0.8f ? FaeBlocks.FAE_SPROUTS.get() : FaeBlocks.MOONBELL.get();
                    Kit.plant(this.b, x, g, z, Kit.s(plant));
                }
            }
        }
    }
}
