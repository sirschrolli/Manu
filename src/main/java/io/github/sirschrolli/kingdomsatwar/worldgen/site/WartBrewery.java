package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Warzenbrauerei (seit 2.0): Ein Brauhaus aus Netherziegeln mit Pfeilern aus roten Ziegeln und einem Walmdach. Unten das
 * Sudhaus – drei Kessel über glühendem Magma, Braustände auf der Theke, Regale voller Fässer –, oben die Stube des
 * Braumeisters mit seiner Truhe; darunter der Gärkeller mit langen Fassreihen. Ringsum Felder mit Netherwarzen auf
 * Seelensand, unter dem Vordach eine Schänke. Borstlinge brauen hier.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden des Sudhauses (Fußboden y = -1); vorn (+z) die Tür und die Schänke.
 */
final class WartBrewery {
    static final int X0 = -6, X1 = 4, Z0 = -6, Z1 = 2;
    static final int CELLAR = -5;
    static final BlockPos CHEST = new BlockPos(3, 5, -5);
    static final BlockPos CELLAR_CHEST = new BlockPos(-5, CELLAR, -5);
    static final double PAD = 12.5;

    private WartBrewery() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.WART_BREWERY, "warzenbrauerei", "Wart Brewery", "Warzenbrauerei", 3, Wonders.Ground.LAND, false,
                WartBrewery::plan, WartBrewery::build, origin -> piece(origin, Rotation.NONE, 0x3AB7L),
                new double[][] {Wonders.view(-15, 10, 17, -1, 3, -2), Wonders.view(16, 7, 10, 8, 0, 0), Wonders.view(-4, 1.6, 1, 2, 1, -4),
                        Wonders.view(-2, 6.6, 1, 2, 5.5, -5), Wonders.view(0, CELLAR + 1.6, 0, -4, CELLAR + 1, -5), Wonders.view(2, 1.6, 7, -2, 1, 3)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.cavern(context, terrain, seed, 11, 4, 12);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        return new SitePiece(SiteKind.WART_BREWERY, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, CELLAR - 2, -r, r, 17, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Brewery(b).build();
    }

    private static final class Brewery {
        private final VillageBuilder b;
        private final Kit.Wood crimson = Kit.Wood.vanilla("crimson", true);

        Brewery(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.pad(this.b, PAD, Kit.s(Blocks.NETHERRACK), Kit.s(Blocks.NETHERRACK), 12);
            this.cellar();
            this.house();
            this.brewhouse();
            this.upstairs();
            this.fields();
            this.tavern();
            this.still();
            this.surroundings();
        }

        private BlockState brick(int x, int y, int z) {
            return this.b.chance(x, y, z, 0.18f) ? Kit.s(Blocks.CRACKED_NETHER_BRICKS) : Kit.s(Blocks.NETHER_BRICKS);
        }

        /** Der Gärkeller unter dem Sudhaus: lange Reihen liegender Fässer, die Truhe, eine Seelenlaterne. */
        private void cellar() {
            for (int x = X0; x <= X1; x++) {
                for (int z = Z0; z <= Z1; z++) {
                    for (int y = CELLAR - 1; y <= -1; y++) {
                        boolean shell = x == X0 || x == X1 || z == Z0 || z == Z1 || y == CELLAR - 1 || y == -1;
                        this.b.set(x, y, z, shell ? this.brick(x, y, z) : Kit.s(Blocks.AIR));
                    }
                }
            }
            for (int z = Z0 + 1; z <= Z1 - 1; z++) {
                for (int y = CELLAR; y <= CELLAR + 1; y++) {
                    if (z != -2) {
                        // über der Truhe am Ende der Reihe bleibt frei (sonst ließe sie sich nicht öffnen)
                        if (z != CELLAR_CHEST.getZ()) {
                            Kit.barrel(this.b, X0 + 1, y, z, Direction.EAST);
                        }
                        Kit.barrel(this.b, X1 - 1, y, z, Direction.WEST);
                    }
                }
            }
            Kit.chest(this.b, CELLAR_CHEST.getX(), CELLAR_CHEST.getY(), CELLAR_CHEST.getZ(), Direction.SOUTH, Kit.loot("wart_brewery_cellar"));
            Kit.lootBarrel(this.b, X1 - 1, CELLAR, -2, Kit.loot("wart_brewery_cellar"));
            this.b.hangingLantern(-1, -2, -2, Blocks.SOUL_LANTERN);
            this.b.ladder(0, CELLAR, -1, Z1 - 1, Direction.NORTH);
        }

        /**
         * Das Haus: unten Netherziegel mit Pfeilern aus roten Ziegeln, oben (seit 1.0 Beta 17) Fachwerk aus Karmesinholz unter einem Satteldach mit
         * zwei Gauben; Tür und Fenster mit Gittern.
         */
        private void house() {
            Zier.Stoff mauer = Zier.mischung(115, Blocks.NETHER_BRICKS, Zier.teil(Blocks.CRACKED_NETHER_BRICKS, 0.2f), Zier.teil(Blocks.BLACKSTONE, 0.1f),
                    Zier.teil(Blocks.POLISHED_BLACKSTONE_BRICKS, 0.1f));
            for (int x = X0; x <= X1; x++) {
                for (int z = Z0; z <= Z1; z++) {
                    boolean edgeX = x == X0 || x == X1;
                    boolean edgeZ = z == Z0 || z == Z1;
                    boolean pillar = (edgeX && edgeZ) || (edgeZ && (x - X0) % 5 == 0) || (edgeX && (z - Z0) % 4 == 0);
                    Direction.Axis lang = edgeZ ? Direction.Axis.X : Direction.Axis.Z;
                    for (int y = 0; y <= 8; y++) {
                        BlockState state = Kit.s(Blocks.AIR);
                        if ((edgeX || edgeZ) && y <= 4) {
                            state = pillar ? Kit.s(Blocks.RED_NETHER_BRICKS) : y == 4 ? Kit.s(Blocks.CHISELED_NETHER_BRICKS) : mauer.at(this.b, x, y, z);
                        } else if (edgeX || edgeZ) {
                            // das Fachwerk: Ständer an den Pfeilern und dazwischen, oben und unten ein Rähm, die Felder aus Brettern
                            boolean staender = pillar || (edgeZ ? (x - X0) % 5 == 2 : (z - Z0) % 4 == 2) && y != 6 && y != 7;
                            state = pillar ? this.crimson.logY() : y == 8 || y == 5 ? this.crimson.log(lang) : staender ? this.crimson.logY()
                                    : Kit.s(Zier.fleck(this.b, x, y, z, 2.2, 117) < 0.25f ? Blocks.STRIPPED_CRIMSON_HYPHAE : Blocks.CRIMSON_PLANKS);
                        } else if (y == 4) {
                            state = Kit.s(Blocks.CRIMSON_PLANKS);
                        }
                        this.b.set(x, y, z, state);
                    }
                    if (!edgeX && !edgeZ && !(x == 0 && z == Z1 - 1)) {
                        this.b.set(x, -1, z, Kit.s(Blocks.CRIMSON_PLANKS));
                    }
                }
            }
            for (int x = X0; x <= X1; x++) {
                for (int z = Z0; z <= Z1; z++) {
                    this.b.set(x, 9, z, Kit.s(Blocks.NETHER_BRICKS));
                }
            }
            Zier.Dach dach = new Zier.Dach(Blocks.RED_NETHER_BRICK_STAIRS, Blocks.RED_NETHER_BRICK_SLAB, Blocks.RED_NETHER_BRICKS, Blocks.NETHER_BRICK_STAIRS,
                    Blocks.NETHER_BRICK_SLAB, Blocks.NETHER_BRICKS, 0.24f, this.crimson.stairs(), this.crimson.slab(), this.crimson.planks());
            Zier.sattel(this.b, false, Z0, Z1, X0, X1, 9, dach, 1, Zier.rein(Blocks.CRIMSON_PLANKS));
            BlockState glut = Kit.s(Blocks.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.ORANGE));
            for (int x : new int[] {-4, 2}) {
                Zier.gaube(this.b, x, 11, Z1 - 1, Direction.SOUTH, 3, Zier.rein(Blocks.CRIMSON_PLANKS), glut, dach);
                this.b.set(x, 11, Z1 - 2, Kit.s(Blocks.SHROOMLIGHT));
            }
            for (int x : new int[] {X0, X1}) {
                Kit.window(this.b, x, 10, -2, 2, glut);
            }
            // Strebepfeiler vor den Ecken und Pfeilern (nicht vor der Schänke), Gesims zwischen den Geschossen
            Zier.Stoff rot = Zier.rein(Blocks.RED_NETHER_BRICKS);
            for (int z = Z0; z <= Z1; z += 4) {
                Zier.strebe(this.b, X1, z, Direction.EAST, 0, 3, rot, Blocks.RED_NETHER_BRICK_STAIRS);
                Zier.strebe(this.b, X0, z, Direction.WEST, 0, 3, rot, Blocks.RED_NETHER_BRICK_STAIRS);
            }
            for (int x = X0; x <= X1; x += 5) {
                Zier.strebe(this.b, x, Z0, Direction.NORTH, 0, 3, rot, Blocks.RED_NETHER_BRICK_STAIRS);
            }
            Zier.ring(this.b, X0 - 1, Z0 - 1, X1 + 1, Z1 + 1, 4, Blocks.NETHER_BRICK_STAIRS, Half.TOP, (x, z) -> z == Z1 + 1);
            // Tür vorn, Fenster mit Gittern (unten) und Scheiben (oben)
            this.b.door(-1, 0, Z1, Blocks.CRIMSON_DOOR, Direction.NORTH);
            for (int x : new int[] {-4, 2}) {
                Kit.window(this.b, x, 1, Z1, 2, Kit.s(Blocks.IRON_BARS));
                Kit.window(this.b, x, 6, Z1, 1, Kit.s(Blocks.GLASS_PANE));
            }
            for (int z : new int[] {-4, 0}) {
                Kit.window(this.b, X0, 1, z, 2, Kit.s(Blocks.IRON_BARS));
                Kit.window(this.b, X1, 6, z, 1, Kit.s(Blocks.GLASS_PANE));
            }
            // der Schornstein an der Westwand (vorher ein Rohr mitten in der Rückwand): unten breit, über dem First raucht es
            for (int z = -5; z <= -3; z++) {
                Zier.fuss(this.b, X0 - 1, -1, z, 8, mauer);
                for (int y = 0; y <= (z == -4 ? 15 : 4); y++) {
                    this.b.set(X0 - 1, y, z, y >= 14 ? Kit.s(Blocks.RED_NETHER_BRICKS) : mauer.at(this.b, X0 - 1, y, z));
                }
                if (z != -4) {
                    this.b.set(X0 - 1, 5, z, VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, z < -4 ? Direction.SOUTH : Direction.NORTH, Half.BOTTOM));
                }
            }
            Kit.campfire(this.b, X0 - 1, 16, -4, Blocks.CAMPFIRE, true);
            // Leiter nach oben (bis in die Öffnung im Boden der Stube: so steigt man oben aus)
            this.b.ladder(X1 - 1, 0, 4, Z1 - 1, Direction.NORTH);
        }

        /** Halbmesser der kupfernen Brennblase je Höhe (ab y = 2 über dem Ofen): Bauch, Schulter, Hals, Helm. */
        private static final double[] BLASE = {2.4, 3.0, 3.1, 2.8, 2.1, 1.2, 1.0, 1.5, 1.4, 0.6};

        /**
         * Die Brennblase vor dem Haus (seit 1.0 Beta 17, das Wahrzeichen): ein bauchiger Kessel aus Kupfer auf einem gemauerten Ofen, in dem Glut
         * liegt; von seinem Helm führt ein Rohr wie ein Schwanenhals hinüber in die Stube des Braumeisters.
         */
        private void still() {
            int cx = 9;
            int cz = 9;
            Block voll = Blocks.COPPER_BLOCK.waxed().unaffected();
            Block matt = Blocks.COPPER_BLOCK.waxed().exposed();
            Block band = Blocks.CUT_COPPER.waxed().unaffected();
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    int x = cx + dx;
                    int z = cz + dz;
                    if (!this.b.here(x, 0, z)) {
                        continue;
                    }
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d <= 3.4) {
                        Zier.fuss(this.b, x, -1, z, 9, Zier.rein(Blocks.NETHER_BRICKS));
                        boolean maul = Math.abs(dx) <= 1 && dz >= 2 || Math.abs(dz) <= 1 && dx <= -2;
                        for (int y = 0; y <= 1; y++) {
                            this.b.set(x, y, z, maul && y == 0 ? Kit.s(d > 2.9 ? Blocks.AIR : Blocks.SHROOMLIGHT) : d <= 2.4 ? Kit.s(Blocks.MAGMA_BLOCK)
                                    : Kit.s(this.b.chance(x, y, z, 0.25f) ? Blocks.CRACKED_NETHER_BRICKS : Blocks.RED_NETHER_BRICKS));
                        }
                        if (d > 2.4) {
                            this.b.set(x, 2, z, VillageBuilder.ringStair(Blocks.NETHER_BRICK_STAIRS, Half.BOTTOM, dx, dz, 3.4));
                        }
                    }
                    for (int k = 0; k < BLASE.length; k++) {
                        double r = BLASE[k];
                        double innen = Math.min(r - 1.0, Math.min(k > 0 ? BLASE[k - 1] : 9.0, k + 1 < BLASE.length ? BLASE[k + 1] : 0.0) - 0.4);
                        if (d > r + 0.2) {
                            continue;
                        }
                        boolean leer = d < innen && k > 0;
                        this.b.set(x, 2 + k, z, leer ? Kit.s(Blocks.AIR) : Kit.s(k == 1 || k == 4 || k == 7 ? band
                                : Zier.fleck(this.b, x, k, z, 2.4, 119) < 0.4f ? matt : voll));
                    }
                }
            }
            Zier.Stoff rohr = (bb, x, y, z) -> Kit.s(Math.floorMod(x + z, 4) == 0 ? band : voll);
            Zier.ast(this.b, cx, 11, cz, cx, 13, cz - 1, 0.5, 0.5, rohr);
            Zier.ast(this.b, cx, 13, cz - 1, 6, 11, 4, 0.5, 0.5, rohr);
            Zier.ast(this.b, 6, 11, 4, 5, 7, 0, 0.5, 0.5, rohr);
            this.b.set(4, 7, 0, Kit.s(band));
            // Fässer und Eimer am Ofen
            Kit.barrel(this.b, 5, 0, 10, Direction.UP);
            Kit.barrel(this.b, 5, 0, 11, Direction.WEST);
            Kit.barrel(this.b, 5, 1, 10, Direction.WEST);
        }

        /** Ringsum: der Weg von Süden, ein Karren mit Fässern, Nylium in Flecken, Wurzeln und Pilze, Ranken an der Schänke. */
        private void surroundings() {
            BiPredicate<Integer, Integer> frei = (x, z) -> x >= -12 && x <= 11 && z >= -8 && z <= 6;
            Zier.weg(this.b, 2.6, Zier.mischung(121, Blocks.BLACKSTONE, Zier.teil(Blocks.GRAVEL, 0.3f), Zier.teil(Blocks.POLISHED_BLACKSTONE_BRICKS, 0.2f)),
                    -1, 7, -1, 11, 1, 16);
            Zier.flecken(this.b, 7.0, 17.0, 0.4f, 123, frei, Zier.rein(Blocks.CRIMSON_NYLIUM));
            Lager.karren(this.b, -9, 0, 7, Direction.SOUTH, this.crimson);
            for (int z = 8; z <= 9; z++) {
                Kit.barrel(this.b, -9, 1, z, Direction.UP);
            }
            Kit.barrel(this.b, -5, 0, 9, Direction.UP);
            Kit.barrel(this.b, -6, 0, 9, Direction.WEST);
            Zier.kraut(this.b, 7.0, 17.0, 0.34f, 125, frei, Blocks.CRIMSON_ROOTS, Blocks.CRIMSON_FUNGUS, Blocks.CRIMSON_ROOTS);
            for (int x = X0; x <= X1; x++) {
                if (this.b.chance(x, 45, 0, 0.45f) && x != X0 && x != X1) {
                    Zier.bart(this.b, x, 3, Z1 + 4, 1, Blocks.WEEPING_VINES);
                }
            }
        }

        /** Das Sudhaus: drei Kessel über Magma, die Theke mit Brauständen, Regale, Werkbänke, eine Hängelaterne. */
        private void brewhouse() {
            for (int x : new int[] {-5, -3}) {
                this.b.set(x, -1, -5, Kit.s(Blocks.MAGMA_BLOCK));
                this.b.set(x, 0, -5, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            }
            this.b.set(-1, -1, -5, Kit.s(Blocks.MAGMA_BLOCK));
            this.b.set(-1, 0, -5, Kit.s(Blocks.LAVA_CAULDRON));
            for (int x = -5; x <= -1; x += 2) {
                for (int y = 1; y <= 3; y++) {
                    this.b.set(x, y, -5, Kit.s(Blocks.IRON_CHAIN));
                }
            }
            // die Theke mit den Brauständen
            for (int z = -3; z <= 0; z++) {
                this.b.set(3, 0, z, VillageBuilder.slab(Blocks.POLISHED_BLACKSTONE_SLAB, SlabType.TOP));
            }
            this.b.set(3, 1, -3, Kit.s(Blocks.BREWING_STAND));
            this.b.set(3, 1, -1, Kit.s(Blocks.BREWING_STAND));
            this.b.set(3, 1, 0, Kit.s(Blocks.POTTED_CRIMSON_FUNGUS));
            // Regale voller Fässer an der Westwand, die Werkbank, ein Fass mit Beute
            for (int z = -2; z <= 0; z++) {
                Kit.barrel(this.b, -5, 0, z, Direction.EAST);
                Kit.barrel(this.b, -5, 1, z, Direction.EAST);
                this.b.set(-5, 2, z, VillageBuilder.slab(Blocks.CRIMSON_SLAB, SlabType.BOTTOM));
            }
            Kit.lootBarrel(this.b, -5, 2, -1, Kit.loot("wart_brewery_cellar"));
            this.b.set(1, 0, -5, Kit.s(Blocks.CRAFTING_TABLE));
            this.b.set(2, 0, -5, Kit.s(Blocks.CRIMSON_SHELF));
            this.b.hangingLantern(-1, 3, -2, Blocks.LANTERN);
            Kit.mob(this.b, ModEntities.PIGLIN.get(), 1, 0, -2, Direction.EAST);
        }

        /** Oben: die Stube des Braumeisters – Bett, Truhe, Schreibpult, Regale mit Büchern über das Brauen, Fässer. */
        private void upstairs() {
            this.b.bed(-5, 5, -4, Blocks.BED.pick(net.minecraft.world.item.DyeColor.RED), Direction.NORTH);
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.WEST, Kit.loot("wart_brewery"));
            this.b.set(-2, 5, -5, Kit.s(Blocks.BOOKSHELF));
            this.b.set(-1, 5, -5, Kit.s(Blocks.BOOKSHELF));
            this.b.set(0, 5, -5, Kit.s(Blocks.LECTERN));
            Kit.chair(this.b, 0, 5, -4, this.crimson, Direction.NORTH);
            Kit.barrel(this.b, 0, 5, 1, Direction.UP);
            Kit.barrel(this.b, -1, 5, 1, Direction.UP);
            Kit.candles(this.b, -2, 6, -5, Blocks.CANDLE, 3, true);
            this.b.hangingLantern(-1, 8, -1, Blocks.LANTERN);
        }

        /** Zwei Warzenfelder auf Seelensand (eingefasst, Seelenfackeln an den Ecken) und ein drittes, abgeerntetes. */
        private void fields() {
            int[][] fields = {{6, -6, 10, -2}, {6, 0, 10, 4}, {-11, -6, -8, 1}};
            for (int f = 0; f < fields.length; f++) {
                int[] r = fields[f];
                for (int x = r[0]; x <= r[2]; x++) {
                    for (int z = r[1]; z <= r[3]; z++) {
                        boolean rim = x == r[0] || x == r[2] || z == r[1] || z == r[3];
                        if (rim) {
                            this.b.set(x, -1, z, Kit.s(Blocks.NETHER_BRICKS));
                            this.b.set(x, 0, z, VillageBuilder.slab(Blocks.NETHER_BRICK_SLAB, SlabType.BOTTOM));
                        } else {
                            this.b.set(x, -1, z, Kit.s(Blocks.SOUL_SAND));
                            int age = f == 2 ? Math.floorMod(x + z, 2) : Math.floorMod(x * 7 + z * 3, 5) == 0 ? 2 : 3;
                            this.b.set(x, 0, z, Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, age));
                        }
                    }
                }
                for (int[] c : new int[][] {{r[0], r[1]}, {r[2], r[1]}, {r[0], r[3]}, {r[2], r[3]}}) {
                    this.b.set(c[0], 0, c[1], Kit.s(Blocks.NETHER_BRICK_FENCE));
                    this.b.set(c[0], 1, c[1], Kit.s(Blocks.SOUL_TORCH));
                }
            }
        }

        /** Die Schänke unter dem Vordach: Pfosten, Tische mit Stühlen, ein Fass als Ausschank, Laternen. */
        private void tavern() {
            for (int x = X0; x <= X1; x++) {
                for (int z = Z1 + 1; z <= Z1 + 4; z++) {
                    this.b.set(x, -1, z, Kit.s(this.b.chance(x, 3, z, 0.3f) ? Blocks.POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS));
                }
                this.b.set(x, 4, Z1 + 4, VillageBuilder.stairs(Blocks.RED_NETHER_BRICK_STAIRS, Direction.NORTH, Half.BOTTOM));
                for (int z = Z1 + 1; z <= Z1 + 3; z++) {
                    this.b.set(x, 4, z, VillageBuilder.slab(Blocks.RED_NETHER_BRICK_SLAB, SlabType.TOP));
                }
            }
            for (int x : new int[] {X0, X1}) {
                for (int y = 0; y <= 3; y++) {
                    this.b.set(x, y, Z1 + 4, this.crimson.fence().defaultBlockState());
                }
            }
            for (int[] t : new int[][] {{-4, Z1 + 2}, {2, Z1 + 2}}) {
                Kit.table(this.b, t[0], 0, t[1], this.crimson);
                Kit.chair(this.b, t[0] - 1, 0, t[1], this.crimson, Direction.EAST);
                Kit.chair(this.b, t[0] + 1, 0, t[1], this.crimson, Direction.WEST);
            }
            Kit.barrel(this.b, -1, 0, Z1 + 3, Direction.SOUTH);
            this.b.set(-1, 1, Z1 + 3, Kit.s(Blocks.POTTED_WARPED_FUNGUS));
            this.b.hangingLantern(-4, 3, Z1 + 2, Blocks.LANTERN);
            this.b.hangingLantern(2, 3, Z1 + 2, Blocks.LANTERN);
            Kit.mob(this.b, ModEntities.PIGLIN.get(), 0, 0, Z1 + 2, Direction.SOUTH);
            // vor der Schänke Laternen auf Pfosten
            for (int x : new int[] {X0 - 2, X1 + 2}) {
                this.b.set(x, 0, Z1 + 5, Kit.s(Blocks.NETHER_BRICK_FENCE));
                this.b.set(x, 1, Z1 + 5, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            }
        }
    }
}
