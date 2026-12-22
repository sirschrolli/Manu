package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Imkerei (seit 2.0): Auf einer Blumenwiese summt es. Vor dem Haus des Imkers stehen Bienenstöcke auf Pfählen
 * in einer Reihe, daneben das Bienenhaus; davor Beete voller Blumen, ein kleiner Teich mit Seerosen. Im Haus die Honigküche – Waben,
 * Honig, Wachskerzen, ein Kessel –, unter dem Vordach die Metfässer.
 *
 * <p>Seit 1.0 Beta 17 wohnt der Imker in einem riesigen Bienenkorb aus Stroh (das Wahrzeichen; vorher ein schlichtes Fachwerkhaus): Wulst über
 * Wulst gewickelt, mit runden Fenstern, die honiggelb leuchten, und einer Biene aus Kupfer auf der Spitze. Das Bienenhaus hat bemalte
 * Kästen unter einem Ziegeldach, und über der Wiese blühen zwei alte Kirschbäume.
 *
 * <p>Eigene Koordinaten: Mitte des Hauses bei (0, 0, 0), y = 0 ist der Fußboden; vorn (+z) Tür, Stöcke und Beete.
 */
final class Apiary {
    static final BlockPos CHEST = new BlockPos(-2, 0, -2);
    /** Der Halbmesser des Bienenkorbs in jeder Höhe (um die Mitte (0, −0,5)). */
    private static final double[] KORB = {5.3, 5.4, 5.4, 5.2, 4.8, 4.2, 3.4, 2.4, 1.2};

    private Apiary() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.APIARY, "imkerei", "Apiary", "Imkerei", 3, Wonders.Ground.LAND, false,
                Apiary::plan, Apiary::build, origin -> piece(origin, Rotation.NONE, 0xB33L),
                new double[][] {Wonders.view(-12, 7, 17, 0, 3, 2), Wonders.view(12, 4, 13, -4, 2, 3), Wonders.view(-15, 3, 4, -9, 2, -4),
                        Wonders.view(2, 1.6, 1, -2, 1, -2)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 11, 4);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.APIARY, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -18, -6, -18, 18, 14, 18));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Yard(b).build();
    }

    private static final class Yard {
        private final VillageBuilder b;
        private final Kit.Wood oak = Kit.oak();

        Yard(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.pad(this.b, 12.5, Kit.s(Blocks.GRASS_BLOCK), Kit.s(Blocks.DIRT), 14);
            this.house();
            this.inside();
            this.hives();
            this.beeHouse();
            this.pond();
            this.beds();
        }

        private static double weg(int x, int z) {
            return Math.sqrt(x * x + (z + 0.5) * (z + 0.5));
        }

        /** Der Bienenkorb: außen Stroh, dessen Halme rings um den Korb laufen, alle drei Lagen ein dunklerer Wulst; innen hohl. */
        private void house() {
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 6; z++) {
                    double d = weg(x, z);
                    if (!this.b.here(x, 0, z) || d > 6.6) {
                        continue;
                    }
                    if (d <= KORB[0]) {
                        Zier.fuss(this.b, x, -2, z, 6, Zier.rein(Blocks.COBBLESTONE));
                        this.b.set(x, -1, z, d > KORB[0] - 1.1 ? Blocks.COBBLESTONE : (x & 1) == 0 ? Blocks.OAK_PLANKS : Blocks.SPRUCE_PLANKS);
                    }
                    Direction.Axis halm = Math.abs(x) > Math.abs(z + 0.5) ? Direction.Axis.Z : Direction.Axis.X;
                    for (int y = 0; y < KORB.length; y++) {
                        double r = KORB[y];
                        double darauf = y + 1 < KORB.length ? KORB[y + 1] : -1.0;
                        if (d <= r) {
                            boolean schale = d > r - 1.05 || d > darauf;
                            this.b.set(x, y, z, schale ? Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, halm) : Kit.s(Blocks.AIR));
                        } else if (d <= r + 0.95 && (y == 2 || y == 5)) {
                            // die Wülste: Seile aus geflochtenem Bambus
                            this.b.set(x, y, z, VillageBuilder.slab(Blocks.BAMBOO_MOSAIC_SLAB, y == 2 ? SlabType.TOP : SlabType.BOTTOM));
                        } else if (d <= r + 0.95 && y == 0) {
                            Zier.fuss(this.b, x, -1, z, 6, Zier.rein(Blocks.COBBLESTONE));
                            this.b.set(x, 0, z, VillageBuilder.slab(Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM));
                        }
                    }
                }
            }
            // oben der Knauf mit der Biene (eine Wetterfahne aus Kupfer)
            this.b.set(0, 9, 0, Kit.s(Blocks.STRIPPED_OAK_WOOD));
            this.b.set(0, 9, -1, Kit.s(Blocks.STRIPPED_OAK_WOOD));
            this.b.set(0, 10, 0, Kit.s(Blocks.LIGHTNING_ROD.waxed().unaffected()));
            this.b.set(0, 11, 0, Kit.s(Blocks.LIGHTNING_ROD.waxed().unaffected()));
            // die Tür nach vorn in einem Rahmen aus Eiche unter einem kleinen Vordach
            for (int x = -1; x <= 1; x++) {
                for (int z = 3; z <= 5; z++) {
                    this.b.set(x, -1, z, Kit.s(Blocks.COBBLESTONE));
                    Zier.fuss(this.b, x, -2, z, 6, Zier.rein(Blocks.COBBLESTONE));
                    for (int y = 0; y <= 2; y++) {
                        this.b.set(x, y, z, x == 0 && y < 2 || z == 3 || z == 5 ? Kit.s(Blocks.AIR) : x == 0 ? this.oak.log(Direction.Axis.X) : this.oak.logY());
                    }
                }
            }
            this.b.door(0, 0, 4, Blocks.OAK_DOOR, Direction.NORTH);
            for (int x = -2; x <= 2; x++) {
                this.b.set(x, 3, 5, x == 0 ? Kit.s(Blocks.HAY_BLOCK) : VillageBuilder.stairs(Blocks.BAMBOO_MOSAIC_STAIRS, x < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM));
                this.b.set(x, 3, 6, x == 0 ? this.oak.slab(SlabType.TOP) : VillageBuilder.stairs(this.oak.stairs(), x < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM));
            }
            for (int x : new int[] {-2, 2}) {
                for (int y = 0; y <= 2; y++) {
                    this.b.set(x, y, 6, this.oak.fence());
                }
                this.b.set(x, 0, 5, Kit.s(x < 0 ? Blocks.POTTED_ALLIUM : Blocks.POTTED_CORNFLOWER));
            }
            this.b.set(0, 2, 6, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
            // runde Fenster wie Waben: gelbes und oranges Glas, davor ein Ring aus Eiche
            for (int s = -1; s <= 1; s += 2) {
                this.wabe(s * 5, 2, -1, s < 0 ? Direction.WEST : Direction.EAST);
            }
            this.wabe(0, 2, -6, Direction.NORTH);
            for (int x : new int[] {-3, 3}) {
                this.b.set(x, 5, 3, Kit.s(Blocks.STAINED_GLASS.pick(DyeColor.YELLOW)));
                this.b.set(x, 4, 3, Kit.s(Blocks.STAINED_GLASS.pick(DyeColor.ORANGE)));
                this.b.set(x, 4, 4, Kit.s(Blocks.AIR));
            }
            // das Vordach im Osten mit den Metfässern
            for (int z = -3; z <= 2; z++) {
                for (int x = 6; x <= 8; x++) {
                    this.b.set(x, 3, z, x == 8 ? VillageBuilder.stairs(this.oak.stairs(), Direction.WEST, Half.BOTTOM) : this.oak.slab(SlabType.TOP));
                }
            }
            for (int z : new int[] {-3, 2}) {
                for (int y = 0; y <= 2; y++) {
                    this.b.set(8, y, z, this.oak.fence());
                }
            }
            Kit.barrel(this.b, 7, 0, -2, Direction.EAST);
            Kit.barrel(this.b, 7, 0, -1, Direction.EAST);
            Kit.barrel(this.b, 7, 0, 0, Direction.EAST);
            Kit.barrel(this.b, 7, 1, -1, Direction.UP);
            Kit.candles(this.b, 7, 2, -1, Blocks.DYED_CANDLE.pick(DyeColor.YELLOW), 2, false);
            this.b.set(7, 1, 0, Kit.s(Blocks.HONEYCOMB_BLOCK));
        }

        /** Ein Fenster wie eine Wabe: drei mal drei, die Ecken aus Eiche, das Glas honiggelb. */
        private void wabe(int x, int y, int z, Direction aus) {
            Direction quer = aus.getClockWise();
            for (int k = -1; k <= 1; k++) {
                for (int h = -1; h <= 1; h++) {
                    boolean ecke = k != 0 && h != 0;
                    this.b.set(x + quer.getStepX() * k, y + h, z + quer.getStepZ() * k, ecke ? Kit.s(Blocks.STRIPPED_OAK_WOOD)
                            : Kit.s(Blocks.STAINED_GLASS.pick(h == 0 ? DyeColor.YELLOW : DyeColor.ORANGE)));
                }
            }
        }

        /** Die Honigküche: Waben, Honig, Kessel, Wachskerzen, ein Bett unter dem Fenster, die Truhe. */
        private void inside() {
            this.b.set(-3, 0, 1, Kit.s(Blocks.HONEYCOMB_BLOCK));
            this.b.set(-2, 0, 2, this.oak.slab(SlabType.TOP));
            this.b.set(-2, 1, 2, Kit.s(Blocks.HONEY_BLOCK));
            this.b.set(-3, 1, 1, Kit.s(Blocks.HONEYCOMB_BLOCK));
            this.b.set(2, 0, -3, Kit.s(Blocks.WATER_CAULDRON));
            this.b.set(1, 0, -4, Kit.s(Blocks.OAK_SHELF));
            this.b.set(0, 0, -4, Kit.s(Blocks.CRAFTING_TABLE));
            this.b.set(-1, 0, -4, Kit.s(Blocks.BOOKSHELF));
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.EAST, Kit.loot("apiary"));
            this.b.bed(3, 0, 0, Blocks.BED.pick(DyeColor.YELLOW), Direction.NORTH);
            Kit.table(this.b, 0, 0, -1, this.oak);
            Kit.chair(this.b, -1, 0, -1, this.oak, Direction.EAST);
            Kit.candles(this.b, -3, 2, 1, Blocks.DYED_CANDLE.pick(DyeColor.YELLOW), 3, true);
            // eine Balkenlage trägt den Leuchter und die Waben, die über dem Kessel trocknen
            for (int x = -4; x <= 4; x++) {
                this.b.set(x, 4, -1, this.oak.log(Direction.Axis.X));
            }
            this.b.hangingLantern(0, 3, -1, Blocks.LANTERN);
            this.b.set(2, 3, -1, Kit.s(Blocks.HONEYCOMB_BLOCK));
            this.b.set(-2, 3, -1, Kit.s(Blocks.HONEYCOMB_BLOCK));
            for (int[] t : new int[][] {{0, 1}, {1, 1}, {0, 0}, {1, 0}}) {
                this.b.set(t[0], 0, t[1], Kit.s(Blocks.CARPET.pick((t[0] + t[1] & 1) == 0 ? DyeColor.YELLOW : DyeColor.ORANGE)));
            }
        }

        /** Sechs Bienenstöcke auf Pfählen in einer Reihe, das Flugloch nach vorn; ein paar Bienen. */
        private void hives() {
            for (int i = 0; i < 6; i++) {
                int x = i < 3 ? -9 + i * 3 : -6 + i * 3;
                int z = 7 + (i % 2);
                this.b.set(x, 0, z, this.oak.fence());
                this.b.set(x, 1, z, Blocks.BEEHIVE.defaultBlockState().setValue(BeehiveBlock.FACING, Direction.SOUTH));
                this.b.set(x, 2, z, i % 2 == 0 ? VillageBuilder.slab(Blocks.BAMBOO_MOSAIC_SLAB, SlabType.BOTTOM) : this.oak.slab(SlabType.BOTTOM));
            }
            for (int i = 0; i < 4; i++) {
                Kit.mob(this.b, ModEntities.BEE.get(), -7 + i * 4, 2, 10, Direction.SOUTH);
            }
        }

        /** Das Bienenhaus: zwei Reihen Kästen, bemalt in bunten Farben, unter einem Satteldach aus braunen Ziegeln. */
        private void beeHouse() {
            int x0 = -14;
            int x1 = -8;
            int z0 = -7;
            int z1 = -5;
            DyeColor[] farben = {DyeColor.YELLOW, DyeColor.LIGHT_BLUE, DyeColor.RED, DyeColor.LIME, DyeColor.ORANGE, DyeColor.PINK};
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    Zier.fuss(this.b, x, -1, z, 8, Zier.rein(Blocks.COBBLESTONE));
                    boolean pfosten = (x == x0 || x == x1) && (z == z0 || z == z1);
                    for (int y = 0; y <= 3; y++) {
                        BlockState state;
                        if (pfosten) {
                            state = this.oak.logY();
                        } else if (z == z1) {
                            state = y == 0 ? Kit.s(Blocks.COBBLESTONE) : y == 3 ? this.oak.log(Direction.Axis.X)
                                    : (x + y & 1) == 0 ? Blocks.BEEHIVE.defaultBlockState().setValue(BeehiveBlock.FACING, Direction.SOUTH)
                                            : Kit.s(Blocks.CONCRETE.pick(farben[Math.floorMod(x * 2 + y, farben.length)]));
                        } else {
                            state = z == z0 || x == x0 || x == x1 ? Kit.s(Blocks.OAK_PLANKS) : Kit.s(Blocks.HAY_BLOCK);
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            Zier.Dach dach = Zier.Dach.ziegel("brown_roof_tile", this.oak, Kit.spruce());
            Zier.sattel(this.b, false, z0, z1, x0, x1, 4, dach, 1, Zier.rein(Blocks.OAK_PLANKS));
            for (int x = x0 + 1; x < x1; x += 2) {
                this.b.set(x, 0, z1 + 1, Kit.s(Blocks.POTTED_DANDELION));
            }
        }

        /** Beete voller Blumen vor den Stöcken, ein Weg; ringsum die Wiese und zwei blühende Kirschbäume. */
        private void beds() {
            Zier.weg(this.b, 2.2, Zier.trampelpfad(), 0, 6, 0, 12, 1, 18);
            Zier.weg(this.b, 1.6, Zier.trampelpfad(), 0, 9, -7, 5, -11, -3);
            Block[] rows = {Blocks.CORNFLOWER, Blocks.ALLIUM, Blocks.OXEYE_DAISY, Blocks.POPPY, Blocks.AZURE_BLUET, Blocks.LILY_OF_THE_VALLEY};
            for (int row = 0; row < 4; row++) {
                int z = 11 + row;
                for (int x = -11; x <= 11; x++) {
                    if (Math.abs(x) <= 1 || x % 5 == 0) {
                        continue;
                    }
                    int y = Kit.groundAt(this.b, x, z, 6);
                    if (y != Integer.MIN_VALUE && this.b.get(x, y - 1, z).is(Blocks.GRASS_BLOCK) && this.b.noise(x, 281, z) < 0.86f) {
                        this.b.set(x, y, z, Kit.s(rows[Math.floorMod(Math.floorDiv(x, 5) + row / 2 * 2, rows.length)]));
                    }
                }
            }
            Zier.Stoff holz = Zier.rein(Blocks.CHERRY_WOOD);
            Zier.Stoff bluete = Zier.rein(Zier.laub(Blocks.CHERRY_LEAVES));
            Zier.altbaum(this.b, -13, 0, 3, 5, 3.8, holz, bluete, null, 283);
            Zier.altbaum(this.b, 12, 0, 4, 6, 4.0, holz, bluete, null, 285);
            BiPredicate<Integer, Integer> frei = (x, z) -> z > 0 && Math.abs(x) <= 1 || weg(x, z) < 7.5 || x >= 5 && x <= 9 && z >= -4 && z <= 3
                    || x >= -15 && x <= -7 && z >= -9 && z <= -3;
            Zier.kraut(this.b, 6.0, 17.5, 0.34f, 287, frei, Blocks.SHORT_GRASS, Blocks.DANDELION, Blocks.OXEYE_DAISY, Blocks.WILDFLOWERS, Blocks.CORNFLOWER,
                    Blocks.PINK_PETALS, Blocks.POPPY);
        }

        /** Ein kleiner Teich mit Seerosen und Schilf hinter dem Haus. */
        private void pond() {
            for (int x = 3; x <= 11; x++) {
                for (int z = -13; z <= -6; z++) {
                    double d = Math.sqrt((x - 7) * (x - 7) / 11.0 + (z + 9.5) * (z + 9.5) / 7.0) + (this.b.noise(x, 289, z) - 0.5) * 0.3;
                    if (d > 1.35 || !this.b.here(x, 0, z)) {
                        continue;
                    }
                    if (d <= 1.0) {
                        this.b.set(x, -1, z, Kit.s(Blocks.WATER));
                        this.b.set(x, -2, z, Kit.s(d < 0.6 ? Blocks.CLAY : Blocks.SAND));
                        this.b.set(x, 0, z, this.b.noise(x, 291, z) < 0.2f ? Kit.s(Blocks.LILY_PAD) : Kit.s(Blocks.AIR));
                    } else if (this.b.noise(x, 293, z) < 0.5f) {
                        this.b.set(x, -1, z, Kit.s(Blocks.SAND));
                        for (int y = 0; y <= 1 && this.b.noise(x, 295, z) < 0.45f; y++) {
                            this.b.set(x, y, z, Kit.s(Blocks.SUGAR_CANE));
                        }
                    }
                }
            }
        }
    }
}
