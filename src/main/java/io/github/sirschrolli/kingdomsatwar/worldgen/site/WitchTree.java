package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Hexenbaum: Im Sumpf steht ein riesiger, knorriger Baum mit Wurzeln, die ins Wasser greifen, und einem Gesicht in der Rinde: zwei
 * glühende Augen, die Tür ist der Mund, zwei kahle Äste greifen wie Arme nach vorn. Sein Stamm ist hohl – darin wohnt eine Hexe: Kessel und
 * Braustand, Regale mit Fläschchen, Kräuter und leuchtende Beeren an Ranken von der Decke, Kerzen, Pilze, eine Truhe mit allerlei Zutaten.
 * Eine Leiter führt hinauf in die Krone: Zwischen Laubwolken mit langen Moosbärten sitzt eine Warte unter einem riesigen, geknickten
 * Hexenhut. Hier tauchen Hexen auf, und eine schwarze Katze streicht umher.
 *
 * <p>Eigene Koordinaten: Mitte des Stamms bei (0, 0, 0), y = 0 ist der Boden, die Tür im Süden.
 */
final class WitchTree {
    private WitchTree() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        int[] span = terrain.span(x, z, 4, 4);
        if (span[1] - span[0] > 3 || terrain.waterDepth(x, z) > 2) {
            return Optional.empty();
        }
        int y = Math.max(terrain.ground(x, z), terrain.seaLevel() - 1) + 1;
        Rotation rotation = Rotation.values()[Math.floorMod((int) (seed >>> 7), 4)];
        BlockPos origin = new BlockPos(x, y, z);
        BoundingBox box = new BoundingBox(x - 12, y - 4, z - 12, x + 12, y + 28, z + 12);
        return Optional.of(new Structure.GenerationStub(origin,
                builder -> builder.addPiece(new SitePiece(SiteKind.WITCH_TREE, 0, origin, rotation, seed, new int[0], box))));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Tree(b).build();
    }

    private static final class Tree {
        /**
         * Die Äste: Winkel in Grad (90 = vorn), Höhe am Stamm, Länge, Anstieg, Halbmesser der Laubwolke (0: kahl, endet in Krallen mit einer
         * Laterne).
         */
        private static final double[][] AESTE = {{28, 9.5, 8.4, 2.5, 0}, {152, 10.0, 8.4, 2.0, 0}, {62, 13.5, 6.4, 2.6, 3.7}, {118, 13.0, 7.0, 2.2, 4.1},
                {186, 12.0, 7.4, 3.0, 4.2}, {228, 13.5, 7.2, 2.0, 4.0}, {270, 11.5, 7.6, 3.2, 4.2}, {312, 13.0, 7.0, 3.0, 4.1}, {354, 12.5, 7.4, 2.4, 4.2}};
        private static final double[] WURZELN = {8, 52, 128, 172, 212, 250, 290, 330};
        private final VillageBuilder b;
        private final Zier.Stoff rinde = (bb, x, y, z) -> {
            // senkrechte Streifen in der Rinde, unten Moos
            if (y < 3 && Zier.fleck(bb, x, y, z, 2.2, 31) < 0.34f - y * 0.1f) {
                return Blocks.MOSS_BLOCK.defaultBlockState();
            }
            float n = Zier.fleck(bb, x, Math.floorDiv(y, 4), z, 1.5, 33);
            return (n < 0.62f ? Blocks.DARK_OAK_WOOD : n < 0.9f ? Blocks.SPRUCE_WOOD : Blocks.STRIPPED_DARK_OAK_WOOD).defaultBlockState();
        };
        private final Zier.Stoff wurzel = (bb, x, y, z) -> y < 1 && bb.noise(x, y, z) < 0.4f ? Blocks.MANGROVE_ROOTS.defaultBlockState()
                : this.rinde.at(bb, x, y, z);
        private final Zier.Stoff laub = Zier.mischung(35, Blocks.DARK_OAK_LEAVES, Zier.teil(Blocks.MANGROVE_LEAVES, 0.3f));
        private final Block schindel = Kit.mod("dark_slate_shingles", Blocks.DEEPSLATE_TILES);
        private final Block schindelTreppe = Kit.mod("dark_slate_shingle_stairs", Blocks.DEEPSLATE_TILE_STAIRS);
        private final Block schindelStufe = Kit.mod("dark_slate_shingle_slab", Blocks.DEEPSLATE_TILE_SLAB);

        Tree(VillageBuilder b) {
            this.b = b;
        }

        /** Innen: Halbmesser des Hohlraums auf Höhe y. */
        double hollow(int y) {
            return (y < 3 ? 3.4 - y * 0.15 : 3.0 - (y - 3) * 0.15) - 1.0;
        }

        /** Außen: unten breit, oben schmaler. */
        double radius(int y) {
            return y < 0 ? 4.4 : y < 6 ? 4.3 - y * 0.18 : Math.max(2.35, 3.3 - (y - 6) * 0.12);
        }

        /** Der Stamm neigt sich oben etwas nach hinten (die Leiter bleibt mitten darin). */
        double lean(int y) {
            return y < 6 ? 0.0 : Math.max(-1.0, -(y - 5) * 0.2);
        }

        void build() {
            this.roots();
            this.trunk();
            this.face();
            this.crown();
            this.lair();
            this.lookout();
            this.surroundings();
        }

        /** Der Stamm: unten hohl (die Hütte), oben massiv, bis 16 hoch. */
        void trunk() {
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    if (!this.b.here(x, 0, z)) {
                        continue;
                    }
                    for (int y = -1; y <= 16; y++) {
                        double wobble = this.b.noise(x, y / 3, z) * 0.5;
                        double dz = z - this.lean(y);
                        double d = Math.sqrt(x * x + dz * dz) + Zier.fleck(this.b, x, y / 5, z, 1.3, 37) * 0.6;
                        boolean inside = y >= 0 && y <= 5 && Math.sqrt(x * x + z * z) + wobble < this.hollow(y);
                        if (inside) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        } else if (d <= this.radius(y)) {
                            if (y == -1) {
                                Zier.fuss(this.b, x, y, z, 7, this.wurzel);
                            }
                            Zier.set(this.b, x, y, z, this.rinde);
                        }
                    }
                }
            }
            // Boden der Hütte aus Brettern, Tür im Süden
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.sqrt(x * x + z * z) < 2.6) {
                        this.b.set(x, -1, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
                    }
                }
            }
            for (int z = 2; z <= 5; z++) {
                for (int y = 0; y <= 2; y++) {
                    this.b.set(0, y, z, Blocks.AIR.defaultBlockState());
                }
                this.b.set(0, -1, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
            }
            // zwei kleine Fenster in tiefen Astlöchern
            for (int s = -1; s <= 1; s += 2) {
                this.b.set(s * 2, 2, 0, Blocks.AIR.defaultBlockState());
                this.b.set(s * 3, 2, 0, Blocks.STAINED_GLASS_PANE.pick(DyeColor.ORANGE).defaultBlockState());
                this.b.set(s * 4, 2, 0, Blocks.AIR.defaultBlockState());
                this.b.set(s * 5, 2, 0, Blocks.AIR.defaultBlockState());
            }
            // Baumpilze am Stamm
            for (int[] p : new int[][] {{1, 5, 1}, {2, 8, 1}, {1, 11, 1}, {3, 6, 1}, {0, 9, 1}, {3, 10, 1}, {2, 4, 2}}) {
                Direction d = Direction.from2DDataValue(p[0]);
                int r = (int) Math.ceil(this.radius(p[1]));
                int off = d.getAxis() == Direction.Axis.Z ? 0 : (int) Math.round(this.lean(p[1]));
                int along = d == Direction.NORTH ? (int) Math.round(this.lean(p[1])) : 0;
                Zier.baumpilz(this.b, d.getStepX() * r, p[1], d.getStepZ() * r + off + along, d, p[2], this.b.chance(p[0], p[1], 9, 0.6f)
                        ? Blocks.BROWN_MUSHROOM_BLOCK : Blocks.RED_MUSHROOM_BLOCK);
            }
        }

        /** Knorrige Wurzeln: hoch am Stamm angesetzt, in Bögen hinab in Wasser und Schlamm; zwei davon rahmen die Tür. */
        void roots() {
            for (int i = 0; i < WURZELN.length; i++) {
                double a = Math.toRadians(WURZELN[i] + (this.b.noise(i, 0, 3) - 0.5) * 12);
                double bend = (this.b.noise(i, 1, 3) - 0.5) * 0.5;
                double weit = 8.2 + this.b.noise(i, 2, 3) * 2.2;
                double hoch = 3.4 + this.b.noise(i, 3, 3) * 1.4;
                double mx = Math.cos(a) * 5.4;
                double mz = Math.sin(a) * 5.4;
                double ex = Math.cos(a + bend) * weit;
                double ez = Math.sin(a + bend) * weit;
                Zier.ast(this.b, Math.cos(a) * 3.0, hoch, Math.sin(a) * 3.0, mx, 1.0, mz, 1.35, 1.15, this.wurzel);
                Zier.ast(this.b, mx, 1.0, mz, ex, -0.6, ez, 1.1, 0.7, this.wurzel);
                // die Spitzen und die Mitte reichen immer bis in den Grund
                for (int k = 0; k <= 4; k++) {
                    double t = k / 4.0;
                    Zier.fuss(this.b, (int) Math.round(mx + (ex - mx) * t), k == 0 ? 0 : -1, (int) Math.round(mz + (ez - mz) * t), 7, this.wurzel);
                }
            }
            // ein Wurzelbogen über der Tür
            Zier.ast(this.b, -2.6, 2.0, 4.0, 0.0, 4.2, 5.0, 0.9, 0.8, this.rinde);
            Zier.ast(this.b, 0.0, 4.2, 5.0, 2.6, 2.0, 4.0, 0.8, 0.9, this.rinde);
        }

        /** Das Gesicht in der Rinde über der Tür. */
        void face() {
            for (int s = -1; s <= 1; s += 2) {
                for (int z = 2; z <= 4; z++) {
                    this.b.set(s, 8, z, Blocks.AIR.defaultBlockState());
                }
                this.b.set(s, 8, 1, Blocks.OCHRE_FROGLIGHT.defaultBlockState());
                Zier.set(this.b, s, 7, 2, this.rinde);
                Zier.set(this.b, s, 7, 3, this.rinde);
                // Brauen, nach innen gesenkt
                Zier.set(this.b, s, 9, 3, this.rinde);
                Zier.set(this.b, s * 2, 9, 2, this.rinde);
                Zier.set(this.b, s * 2, 10, 2, this.rinde);
                Zier.set(this.b, s * 2, 10, 3, this.rinde);
                Zier.set(this.b, s, 9, 2, this.rinde);
            }
            // die Nase: ein Aststumpf
            Zier.ast(this.b, 0, 8, 2, 0, 6, 4, 0.5, 0.5, this.rinde);
            this.b.set(0, 6, 5, VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH, Half.TOP));
        }

        /** Die Hütte der Hexe im hohlen Stamm. */
        void lair() {
            this.b.set(0, 0, 0, Blocks.CAULDRON);
            this.b.set(0, -1, 0, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
            this.b.set(-2, 0, 0, Blocks.BREWING_STAND);
            this.b.set(2, 0, -1, Blocks.CHISELED_BOOKSHELF);
            this.b.set(2, 1, -1, Blocks.FLOWER_POT.defaultBlockState());
            this.b.set(-2, 0, -1, Blocks.BARREL);
            this.b.set(-1, 0, -2, Blocks.DYED_CANDLE.pick(DyeColor.PURPLE).defaultBlockState().setValue(CandleBlock.CANDLES, 3)
                    .setValue(CandleBlock.LIT, true));
            this.b.set(1, 0, -2, Blocks.DYED_CANDLE.pick(DyeColor.BLACK).defaultBlockState().setValue(CandleBlock.CANDLES, 2)
                    .setValue(CandleBlock.LIT, true));
            this.b.chest(1, 0, 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), ModLootTables.SITE_WITCH_TREE);
            this.b.set(-2, 0, 1, Blocks.POTTED_RED_MUSHROOM);
            this.b.set(-1, 0, 1, Blocks.CARPET.pick(DyeColor.PURPLE));
            // Kräuter und leuchtende Beeren an Ranken von der Decke
            for (int[] c : new int[][] {{-1, -1}, {1, 1}, {-1, 1}, {1, -1}}) {
                for (int y = 5; y >= 3; y--) {
                    boolean tip = y == 3;
                    this.b.set(c[0], y, c[1], (tip ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState()
                            .setValue(CaveVines.BERRIES, this.b.chance(c[0], y, c[1], 0.6f)));
                }
                Zier.set(this.b, c[0], 6, c[1], this.rinde);
            }
            // Leiter an der Nordwand hinauf in die Krone (durch einen Schacht im massiven Stamm)
            for (int y = 0; y <= 16; y++) {
                if (y > 5) {
                    this.b.set(0, y, -1, Blocks.AIR.defaultBlockState());
                }
                Zier.set(this.b, 0, y, -3, this.rinde);
                this.b.set(0, y, -2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
            }
        }

        /** Die Krone: dicke, geknickte Äste mit Laubwolken und Moosbärten; die beiden vorderen sind kahl und enden in Krallen. */
        void crown() {
            for (int i = 0; i < AESTE.length; i++) {
                double[] ast = AESTE[i];
                double a = Math.toRadians(ast[0]);
                double knick = (this.b.noise(i, 5, 0) - 0.5) * 0.7;
                double lang = ast[2];
                double y = ast[1];
                double mx = Math.cos(a + knick) * lang * 0.58;
                double mz = Math.sin(a + knick) * lang * 0.58 + this.lean((int) y) * 0.5;
                double my = y + ast[3] * (ast[4] == 0 ? 1.1 : 0.4);
                double ex = Math.cos(a) * lang;
                double ez = Math.sin(a) * lang;
                double ey = y + ast[3];
                Zier.ast(this.b, Math.cos(a) * 1.2, y, Math.sin(a) * 1.2 + this.lean((int) y), mx, my, mz, 1.35, 1.0, this.rinde);
                Zier.ast(this.b, mx, my, mz, ex, ey, ez, 0.95, 0.6, this.rinde);
                if (ast[4] == 0) {
                    this.claw(ex, ey, ez, a);
                    continue;
                }
                // ein Seitenzweig, dann die Laubwolken
                double sx = mx + Math.cos(a + 1.1 - knick * 2) * 3.0;
                double sz = mz + Math.sin(a + 1.1 - knick * 2) * 3.0;
                Zier.ast(this.b, mx, my, mz, sx, my + 2.2, sz, 0.6, 0.5, this.rinde);
                double r = Math.min(ast[4], 11.8 - Math.max(Math.abs(ex), Math.abs(ez)));
                Zier.laubwolke(this.b, ex, ey + 1.0, ez, r, 2.4, this.laub, Blocks.PALE_HANGING_MOSS, 0.3f);
                Zier.laubwolke(this.b, sx, my + 3.4, sz, 2.9, 1.9, this.laub, Blocks.PALE_HANGING_MOSS, 0.22f);
                if (i % 2 == 0) {
                    int lx = (int) Math.round(mx);
                    int lz = (int) Math.round(mz);
                    int ly = (int) Math.round(my);
                    this.lantern(lx, ly - 2, lz, 2);
                }
            }
        }

        /** Drei Finger am Ende eines kahlen Astes, daran eine Seelenlaterne. */
        void claw(double x, double y, double z, double a) {
            for (int f = -1; f <= 1; f++) {
                double fa = a + f * 0.75;
                double kx = x + Math.cos(fa) * 1.6;
                double kz = z + Math.sin(fa) * 1.6;
                Zier.ast(this.b, x, y, z, kx, y + 0.8, kz, 0.5, 0.5, this.rinde);
                Zier.ast(this.b, kx, y + 0.8, kz, kx + Math.cos(a) * 0.8, y - 1.4, kz + Math.sin(a) * 0.8, 0.5, 0.5, this.rinde);
            }
            this.lantern((int) Math.round(x), (int) Math.round(y) - 1, (int) Math.round(z), 2);
        }

        /** Eine Seelenlaterne an {@code kette} Gliedern unter dem Ast (das oberste Glied bei y). */
        void lantern(int x, int y, int z, int kette) {
            for (int k = 0; k < kette; k++) {
                Kit.plant(this.b, x, y - k, z, Blocks.IRON_CHAIN.defaultBlockState());
            }
            Kit.plant(this.b, x, y - kette, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }

        /** Die Warte in der Krone unter einem riesigen, geknickten Hexenhut. */
        void lookout() {
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > 5.3 || !this.b.here(x, 0, z)) {
                        continue;
                    }
                    if (d <= 3.7) {
                        for (int y = 17; y <= 19; y++) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                        this.b.set(x, 16, z, Zier.wahl(this.b, x, 16, z, 39, 0.35f, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS).defaultBlockState());
                        if (d > 2.7) {
                            this.b.set(x, 15, z, VillageBuilder.ringStair(Blocks.DARK_OAK_STAIRS, Half.TOP, x, z, 3.7));
                            this.b.set(x, 17, z, Blocks.DARK_OAK_FENCE.defaultBlockState());
                        }
                    }
                    // die Krempe hängt außen herab; in der Mitte ist der Hut von unten offen
                    if (d > 4.3) {
                        this.b.set(x, 19, z, VillageBuilder.slab(this.schindelStufe, SlabType.BOTTOM));
                    } else if (d > 2.4) {
                        this.b.set(x, 19, z, VillageBuilder.slab(this.schindelStufe, SlabType.TOP));
                    }
                }
            }
            for (int[] p : new int[][] {{3, 0}, {-3, 0}, {0, 3}, {0, -3}, {2, 2}, {-2, 2}, {2, -2}, {-2, -2}}) {
                for (int y = 17; y <= 18; y++) {
                    this.b.set(p[0], y, p[1], Blocks.DARK_OAK_FENCE.defaultBlockState());
                }
            }
            // der Hut: ein lila Band mit Schnalle, darüber der Kegel, die Spitze geknickt
            double[][] hut = {{0, 0, 3.4}, {0, 0, 2.9}, {0, 0, 2.5}, {0, 0, 2.1}, {0.4, 0, 1.6}, {0.9, 0, 1.2}};
            for (int i = 0; i < hut.length; i++) {
                int y = 20 + i;
                double r = hut[i][2];
                for (int x = -4; x <= 4; x++) {
                    for (int z = -4; z <= 4; z++) {
                        double d = Math.sqrt((x - hut[i][0]) * (x - hut[i][0]) + (z - hut[i][1]) * (z - hut[i][1]));
                        if (d > r) {
                            continue;
                        }
                        boolean rand = d > r - 1.0;
                        if (i == 0 && !rand) {
                            continue;       // innen hohl: hier hängt die Laterne
                        }
                        this.b.set(x, y, z, i == 0 ? Blocks.WOOL.pick(DyeColor.PURPLE).defaultBlockState()
                                : rand && i < 5 && hut[i][0] == 0 ? VillageBuilder.ringStair(this.schindelTreppe, Half.BOTTOM, x, z, r)
                                : this.schindel.defaultBlockState());
                    }
                }
            }
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, 20, 3, x == 0 ? Blocks.WOOL.pick(DyeColor.PURPLE).defaultBlockState() : Blocks.HONEYCOMB_BLOCK.defaultBlockState());
            }
            this.b.set(2, 26, 0, this.schindel.defaultBlockState());
            this.b.set(1, 26, 0, this.schindel.defaultBlockState());
            this.b.set(3, 26, 0, VillageBuilder.stairs(this.schindelTreppe, Direction.WEST, Half.BOTTOM));
            this.b.set(3, 25, 0, this.schindel.defaultBlockState());
            this.b.set(4, 25, 0, VillageBuilder.stairs(this.schindelTreppe, Direction.WEST, Half.BOTTOM));
            this.b.set(4, 24, 0, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            this.b.set(0, 20, 0, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            // Einrichtung: Schemel, Tisch mit Kerzen, Strohsack
            this.b.set(-2, 17, 0, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
            Kit.candles(this.b, -2, 18, 0, Blocks.DYED_CANDLE.pick(DyeColor.PURPLE), 3, true);
            this.b.set(2, 17, 0, Blocks.BOOKSHELF);
            this.b.set(2, 18, 0, Blocks.POTTED_BROWN_MUSHROOM);
            this.b.set(0, 17, 2, Blocks.HAY_BLOCK);
            this.b.set(1, 17, 1, Blocks.CARPET.pick(DyeColor.PURPLE));
            this.b.set(0, 17, 1, Blocks.CARPET.pick(DyeColor.PURPLE));
            this.b.set(-1, 17, 1, Blocks.CARPET.pick(DyeColor.PURPLE));
            Kit.plant(this.b, 2, 18, -2, Blocks.COBWEB.defaultBlockState());
            // der Ausstieg der Leiter
            this.b.set(0, 16, -1, Blocks.AIR.defaultBlockState());
            this.b.set(0, 16, -2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
            Zier.set(this.b, 0, 16, -3, this.rinde);
            Zier.set(this.b, 0, 15, -3, this.rinde);
            this.b.set(0, 17, -2, Blocks.AIR.defaultBlockState());
            this.b.set(0, 17, -1, Blocks.AIR.defaultBlockState());
        }

        /** Ringsum: Steg oder Pfad zur Tür, Riesenpilze, Farne, Glühwürmchenbüsche, Pfosten mit Laternen. */
        void surroundings() {
            Zier.zugang(this.b, 0, 6, Direction.SOUTH, 1, 6, Zier.trampelpfad(), Kit.spruce(), Blocks.SPRUCE_STAIRS);
            Zier.riesenpilz(this.b, -8, 0, 6, 4, 2.6, Direction.WEST, Blocks.RED_MUSHROOM_BLOCK, Blocks.SHROOMLIGHT);
            Zier.fuss(this.b, -8, -1, 6, 8, Zier.rein(Blocks.MUSHROOM_STEM));
            Zier.riesenpilz(this.b, -5, 0, 8, 2, 1.6, Direction.WEST, Blocks.BROWN_MUSHROOM_BLOCK, null);
            Zier.fuss(this.b, -5, -1, 8, 8, Zier.rein(Blocks.MUSHROOM_STEM));
            Zier.riesenpilz(this.b, 7, 0, 8, 3, 2.2, Direction.EAST, Blocks.BROWN_MUSHROOM_BLOCK, Blocks.SHROOMLIGHT);
            Zier.fuss(this.b, 7, -1, 8, 8, Zier.rein(Blocks.MUSHROOM_STEM));
            Zier.laternenpfahl(this.b, 2, 8, Kit.darkOak(), Direction.WEST, Blocks.SOUL_LANTERN);
            Zier.efeu(this.b, -5, 3, -5, 5, 13, 3, 0.3f, 41);
            Zier.kraut(this.b, 4.5, 12.0, 0.34f, 43, (x, z) -> Math.abs(x) <= 1 && z > 0, Blocks.FERN, Blocks.RED_MUSHROOM, Blocks.SHORT_GRASS,
                    Blocks.BROWN_MUSHROOM, Blocks.FIREFLY_BUSH, Blocks.BLUE_ORCHID, Blocks.DEAD_BUSH);
        }
    }
}
