package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.abyss.AbyssTerrain;
import io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Zerrissene Brücke (seit 2.0): eine steinerne Brücke zwischen zwei treibenden Felsen mit Torhäusern, vom Chaos
 * zerrissen – ihre Abschnitte schweben auseinander, jeder ein wenig höher oder tiefer, als wären sie im Augenblick des
 * Bruchs erstarrt, in der Mitte klafft eine Lücke, um die Trümmer kreisen. Unter den Bögen hängen Ketten und Ranken, auf
 * den Brüstungen brennen noch Laternen. Skelette bewachen die Tore.
 *
 * <p>Seit 1.0 Beta 17 hat sie ein Wahrzeichen: In der Lücke steht ein gewaltiger steinerner Ring, innen mit grünem Kupfer beschlagen und in sechs
 * Stücke zersprungen, an den Bruchkanten glüht die Weltnaht. Die Tore sind hohe Türme mit steilen Hauben aus grünem Kupfer – dem östlichen hat das Chaos den Kopf
 * abgerissen, er schwebt samt Dach über seinem Stumpf. Im westlichen Turm führt eine Leiter in die Stube des Zöllners.
 *
 * <p>Eigene Koordinaten: y = 0 ist die Fahrbahn an den Toren (Fußboden y = -1); die Brücke läuft längs x.
 */
final class TornBridge {
    /** Wo die Felsen der Tore liegen (x), wie lang ein Abschnitt ist und wie weit jeder Abschnitt versetzt schwebt. */
    static final int PYLON = 22;
    static final int SEG = 5;
    static final int[] DY = {0, 1, 3, 99, -2, -1};
    static final int[] DZ = {0, 0, 1, 0, -1, 0};
    static final BlockPos CHEST = new BlockPos(-PYLON - 1, 0, -2);
    /** Die Mitte der Lücke (dort steht der Ring) und die Höhe seiner Mitte. */
    private static final int GAP = -PYLON + 7 + 3 * SEG;
    private static final int RING_Y = 2;
    /** Die sechs Stücke des Rings: von, bis (Grad, 0 = oben), wie weit nach außen gerissen, wie weit längs der Brücke versetzt. */
    private static final double[][] STUECKE = {{-33, 33, 1.6, 0}, {42, 94, 0.9, 0}, {103, 145, 1.5, 1}, {154, 206, 0.8, 0}, {215, 264, 1.6, -1},
            {271, 318, 0.7, 0}};

    private TornBridge() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.TORN_BRIDGE, "zerrissene_bruecke", "Torn Bridge", "Zerrissene Brücke", 3, Wonders.Ground.AIR, false,
                TornBridge::plan, TornBridge::build, origin -> piece(origin, Rotation.NONE, 0x7B51L),
                new double[][] {Wonders.view(-14, 16, 40, 0, 3, 0), Wonders.view(34, -4, -22, 0, 1, 0), Wonders.view(-13, 1.6, 0.5, 0, 2, 0),
                        Wonders.view(-PYLON + 1.5, 1.6, 1.5, -PYLON - 1, 0.5, -1), Wonders.view(10, -9, 12, 0, -4, 0),
                        Wonders.view(8, 14, 20, 22, 14, 0)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.sky(context, terrain, seed, AbyssTerrain.BOTTOM + 40, AbyssTerrain.TOP - 30, 14, 4);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        // seit 1.0 Beta 17 höher und breiter (vorher ±31, -20 bis 16, ±10)
        return new SitePiece(SiteKind.TORN_BRIDGE, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -PYLON - 10, -26, -14,
                PYLON + 10, 31, 14));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Bridge(b).build();
    }

    private static final class Bridge {
        private static final Block TREPPE = AbyssBlocks.CHAOS_STONE_BRICKS.stairs().get();
        private static final Block PLATTE = AbyssBlocks.CHAOS_STONE_BRICKS.slab().get();
        private final VillageBuilder b;
        /** Das Mauerwerk: Ziegel, in Flecken gerissen, dazwischen roher Stein und Schwarzstein. */
        private final Zier.Stoff stein = Zier.mischung(371, AbyssBlocks.CHAOS_STONE_BRICKS.base().get(), Zier.teil(AbyssBlocks.CRACKED_CHAOS_STONE_BRICKS.get(), 0.2f),
                Zier.teil(AbyssBlocks.CHAOS_STONE.base().get(), 0.09f), Zier.teil(Blocks.POLISHED_BLACKSTONE_BRICKS, 0.12f));
        private final Zier.Stoff glatt = Zier.rein(AbyssBlocks.POLISHED_CHAOS_STONE.base().get());

        Bridge(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.clear();
            for (int side = -1; side <= 1; side += 2) {
                this.rock(side);
                this.tower(side);
                this.approach(side);
            }
            this.ring();
            for (int k = 0; k < DY.length; k++) {
                if (DY[k] != 99) {
                    this.segment(k);
                }
            }
            this.debris();
            Kit.mob(this.b, ModEntities.SKELETON.get(), -PYLON + 1, 0, 1, Direction.EAST);
            Kit.mob(this.b, ModEntities.SKELETON.get(), PYLON - 1, 0, -1, Direction.WEST);
            Kit.mob(this.b, ModEntities.PHANTOM.get(), -6, 11, 6, Direction.SOUTH);
        }

        /** Luft ringsum (im Abgrund treiben überall Brocken). */
        private void clear() {
            for (int x = -PYLON - 9; x <= PYLON + 9; x++) {
                for (int z = -12; z <= 12; z++) {
                    if (!this.b.here(x, 0, z)) {
                        continue;
                    }
                    for (int y = -20; y <= 28; y++) {
                        if (!this.b.get(x, y, z).isAir()) {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
        }

        private void stein(int x, int y, int z) {
            Zier.set(this.b, x, y, z, this.stein);
        }

        /** Der Fels unter einem Tor: oben roher Stein mit Resten von Pflaster, unten ein zerklüfteter Zapfen, an dem Ketten hängen. */
        private void rock(int side) {
            int cx = side * PYLON;
            Kit.floatingRock(this.b, cx, 0, 8.7, 17, Kit.s(AbyssBlocks.CHAOS_STONE.base().get()), Kit.s(AbyssBlocks.CHAOS_STONE.base().get()),
                    Kit.s(AbyssBlocks.CHAOS_STONE.base().get()), Kit.s(AbyssBlocks.WORLD_SEAM.get()), 0.06f);
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    double d = Math.sqrt(x * x + z * z) + (this.b.noise(cx + x, 373, z) - 0.5) * 3.0;
                    if (d < 6.2 && !this.b.get(cx + x, -1, z).isAir()) {
                        this.b.set(cx + x, -1, z, this.b.chance(cx + x, 375, z, 0.4f) ? this.glatt.at(this.b, cx + x, -1, z) : this.stein.at(this.b, cx + x, -1, z));
                    }
                }
            }
            VillageBuilder unten = this.b.shifted(cx, 0, 0);
            Zier.unterseite(unten, 8.0, -20, 0.06f, 0.0f, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), side < 0 ? 377 : 379);
            Zier.totbaum(this.b, cx + side * 4, 0, side * 5, 6, Zier.rein(Blocks.CRIMSON_HYPHAE), side < 0 ? 381 : 383);
            Zier.geroell(this.b, cx + side * 3, -side * 6, 2.0, 1.6, this.stein, TREPPE, PLATTE);
        }

        /**
         * Ein Torturm: sieben mal sieben, unten der Durchgang der Brücke, darüber eine Stube. Im Westen steht er ganz, im Osten ist er in halber Höhe
         * abgerissen – sein Kopf schwebt darüber, dazwischen treiben einzelne Steine.
         */
        private void tower(int side) {
            int cx = side * PYLON;
            boolean ganz = side < 0;
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    boolean rand = Math.abs(x) == 3 || Math.abs(z) == 3;
                    boolean ecke = Math.abs(x) == 3 && Math.abs(z) == 3;
                    double bruch = 7.4 - x * 0.55 + z * 0.5 + (this.b.noise(cx + x, 385, z) - 0.5) * 2.6;
                    int oben = ganz ? 8 : (int) Math.round(bruch);
                    Zier.set(this.b, cx + x, -1, z, this.glatt);
                    for (int y = 0; y <= oben; y++) {
                        this.b.set(cx + x, y, z, rand ? (ecke && y % 3 == 0 ? this.glatt : this.stein).at(this.b, cx + x, y, z)
                                : y == 4 ? this.glatt.at(this.b, cx + x, y, z) : Kit.s(Blocks.AIR));
                    }
                }
            }
            // die Durchgänge längs der Brücke, drei breit und drei hoch, darüber ein gemeißelter Schlussstein
            for (int s = -1; s <= 1; s += 2) {
                for (int z = -1; z <= 1; z++) {
                    for (int y = 0; y <= 2; y++) {
                        this.b.set(cx + s * 3, y, z, Kit.s(Blocks.AIR));
                    }
                    this.b.set(cx + s * 3, 3, z, z == 0 ? Kit.s(AbyssBlocks.CHISELED_CHAOS_STONE.get())
                            : VillageBuilder.stairs(TREPPE, z < 0 ? Direction.NORTH : Direction.SOUTH, Half.TOP));
                }
                // ein Vordach aus zwei Kragsteinen über dem Tor und Strebepfeiler an den Ecken
                for (int z = -2; z <= 2; z++) {
                    this.b.set(cx + s * 4, 4, z, VillageBuilder.stairs(TREPPE, s > 0 ? Direction.WEST : Direction.EAST, Half.TOP));
                }
                for (int z = -3; z <= 3; z += 6) {
                    Zier.strebe(this.b, cx + s * 3, z, s > 0 ? Direction.EAST : Direction.WEST, 0, 3, this.stein, TREPPE);
                }
                for (int x = -2; x <= 2; x += 4) {
                    Zier.strebe(this.b, cx + x, s * 3, s > 0 ? Direction.SOUTH : Direction.NORTH, 0, 5, this.stein, TREPPE);
                }
                // die Fenster der Stube
                if (ganz) {
                    for (int y = 6; y <= 7; y++) {
                        this.b.set(cx + s * 3, y, 0, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.CYAN)));
                        this.b.set(cx, y, s * 3, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.CYAN)));
                    }
                }
            }
            this.b.hangingLantern(cx, 3, 0, Blocks.SOUL_LANTERN);
            if (ganz) {
                this.tollRoom(cx);
                this.head(this.b.shifted(cx, 9, 0), false);
            } else {
                this.head(this.b.shifted(cx + 2, 15, -2), true);
                // Steine zwischen Stumpf und Kopf
                int[][] lose = {{-2, 10, 1}, {2, 9, -2}, {3, 12, 1}, {0, 11, -3}, {-3, 13, -1}, {4, 10, -4}, {1, 13, 2}, {-1, 9, -3}};
                for (int i = 0; i < lose.length; i++) {
                    int[] l = lose[i];
                    this.stein(cx + l[0], l[1], l[2]);
                    if (i % 3 != 0) {
                        this.b.set(cx + l[0] + (i % 2 == 0 ? 1 : 0), l[1], l[2] + (i % 2 == 0 ? 0 : 1), i % 3 == 1 ? VillageBuilder.slab(PLATTE, SlabType.TOP)
                                : VillageBuilder.stairs(TREPPE, i % 2 == 0 ? Direction.WEST : Direction.NORTH, Half.BOTTOM));
                    }
                }
            }
        }

        /** Die Stube des Zöllners über dem westlichen Tor: eine Leiter hinauf, Bett, Pult, Fass; unten die Truhe und das Fass mit dem Zoll. */
        private void tollRoom(int cx) {
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("torn_bridge"));
            Kit.lootBarrel(this.b, cx + 1, 0, -2, Kit.loot("torn_bridge_toll"));
            this.b.ladder(cx + 2, 0, 4, 2, Direction.NORTH);
            this.b.bed(cx - 2, 5, 1, Blocks.BED.pick(DyeColor.CYAN), Direction.NORTH);
            this.b.set(cx - 2, 5, 2, Kit.s(Blocks.BOOKSHELF));
            this.b.set(cx, 5, -2, Kit.s(Blocks.LECTERN));
            Kit.barrel(this.b, cx + 2, 5, -2, Direction.UP);
            Kit.candles(this.b, cx + 2, 6, -2, Blocks.CANDLE, 2, true);
            this.b.hangingLantern(cx, 8, 0, Blocks.SOUL_LANTERN);
            Kit.cobwebs(this.b, cx - 2, 7, -2, cx + 2, 8, 2, 0.07f);
        }

        /**
         * Der Kopf eines Torturms (y = 0: die Kragsteine): ein Umgang auf Kragsteinen mit leuchtenden Scharten, darüber die steile Haube aus grünem
         * Kupfer. {@code gerissen}: Unter ihm hängen noch Stücke des Schafts.
         */
        private void head(VillageBuilder k, boolean gerissen) {
            Zier.ring(k, -4, -4, 4, 4, 0, TREPPE, Half.TOP, null);
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    boolean rand = Math.abs(x) == 4 || Math.abs(z) == 4;
                    if (!rand) {
                        Zier.set(k, x, 0, z, this.glatt);
                        if (gerissen && Math.max(Math.abs(x), Math.abs(z)) == 3) {
                            int hang = (int) (k.noise(x, 387, z) * 4.2f);
                            for (int y = 1; y <= hang; y++) {
                                Zier.set(k, x, -y, z, k.noise(x, 389, z) < 0.12f && y == hang ? Zier.rein(AbyssBlocks.WORLD_SEAM.get()) : this.stein);
                            }
                        }
                        continue;
                    }
                    Zier.set(k, x, 1, z, this.stein);
                    boolean ecke = Math.abs(x) == 4 && Math.abs(z) == 4;
                    boolean scharte = !ecke && (Math.abs(x) == 4 ? z : x) % 2 == 0;
                    if (scharte) {
                        k.set(x, 2, z, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.CYAN)));
                    } else {
                        Zier.set(k, x, 2, z, ecke ? this.glatt : this.stein);
                    }
                }
            }
            for (int[] l : new int[][] {{0, 0}, {3, 3}, {-3, 3}, {3, -3}, {-3, -3}}) {
                k.set(l[0], 1, l[1], Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            }
            Zier.ring(k, -5, -5, 5, 5, 3, Blocks.CUT_COPPER_STAIRS.waxed().oxidized(), Half.BOTTOM, null);
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == 4) {
                        k.set(x, 3, z, Kit.s(Blocks.CUT_COPPER.waxed().oxidized()));
                    }
                }
            }
            int spitze = k.spire(-4, -4, 4, 4, 4, Kit.s(Blocks.CUT_COPPER.waxed().oxidized()), Blocks.CUT_COPPER_STAIRS.waxed().oxidized());
            k.set(0, spitze + 1, 0, Kit.s(Blocks.LIGHTNING_ROD.waxed().oxidized()));
        }

        /** Vom Tor zur Brücke: das erste Stück Fahrbahn auf dem Fels, Brüstungen, zwei Laternenpfeiler; nach außen ein kurzer Weg. */
        private void approach(int side) {
            int cx = side * PYLON;
            for (int x = 4; x <= 6; x++) {
                int bx = cx - side * x;
                for (int z = -2; z <= 2; z++) {
                    this.b.set(bx, -1, z, z == 0 ? this.glatt.at(this.b, bx, -1, z) : this.stein.at(this.b, bx, -1, z));
                    this.b.set(bx, -2, z, this.stein.at(this.b, bx, -2, z));
                }
                for (int z = -2; z <= 2; z += 4) {
                    if (x == 5) {
                        this.stein(bx, 0, z);
                        this.b.set(bx, 1, z, AbyssBlocks.CHAOS_STONE_BRICKS.wall().get());
                        this.b.set(bx, 2, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
                    } else {
                        this.b.set(bx, 0, z, AbyssBlocks.CHAOS_STONE_BRICKS.wall().get());
                    }
                }
            }
        }

        /**
         * Ein Abschnitt der Brücke: Fahrbahn mit hellerem Mittelstreifen, Brüstungen auf Kragsteinen, an beiden Enden ausgefranst; darunter ein Bogen
         * zwischen den abgebrochenen Hälften zweier Pfeiler, Ketten und Ranken.
         */
        private void segment(int k) {
            int x0 = -PYLON + 7 + k * SEG;
            int dy = DY[k];
            int dz = DZ[k];
            BlockState mauer = Kit.s(AbyssBlocks.CHAOS_STONE_BRICKS.wall().get());
            for (int i = 0; i < SEG; i++) {
                int x = x0 + i;
                boolean ende = i == 0 || i == SEG - 1;
                for (int z = -1; z <= 1; z++) {
                    this.b.set(x, dy - 1, z + dz, z == 0 ? this.glatt.at(this.b, x, dy - 1, z) : this.stein.at(this.b, x, dy - 1, z));
                    this.stein(x, dy - 2, z + dz);
                }
                for (int s = -1; s <= 1; s += 2) {
                    int z = 2 * s + dz;
                    if (ende && this.b.chance(x, 391 + k, s, 0.4f)) {
                        continue;                                       // hier brach der Rand mit ab
                    }
                    this.stein(x, dy - 1, z);
                    this.b.set(x, dy - 2, z, VillageBuilder.stairs(TREPPE, s < 0 ? Direction.SOUTH : Direction.NORTH, Half.TOP));
                    if (i == 2) {
                        this.stein(x, dy, z);
                        this.b.set(x, dy + 1, z, s == (k % 2 == 0 ? 1 : -1) ? Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false)
                                : VillageBuilder.slab(PLATTE, SlabType.BOTTOM));
                    } else {
                        this.b.set(x, dy, z, mauer);
                    }
                }
            }
            // die Pfeilerhälften an beiden Enden: ein Gesims, darunter brechen sie verschieden tief ab
            for (int e = 0; e < SEG; e += SEG - 1) {
                int x = x0 + e;
                for (int z = -1; z <= 1; z++) {
                    int unten = dy - 6 - (z == 0 ? 2 : 0) - (int) (this.b.noise(x, 393, z) * 4.5f);
                    for (int y = dy - 3; y >= unten; y--) {
                        this.b.set(x, y, z + dz, y == dy - 4 ? this.glatt.at(this.b, x, y, z) : y == unten && this.b.chance(x, y, z, 0.25f)
                                ? Kit.s(AbyssBlocks.WORLD_SEAM.get()) : this.stein.at(this.b, x, y, z));
                    }
                    // eine Ranke an einer Ecke jeder Hälfte
                    if (z == (e == 0 ? -1 : 1)) {
                        int lang = 2 + (k + e) % 3;
                        for (int j = 1; j <= lang; j++) {
                            this.b.set(x, unten - j, z + dz, (j == lang ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState()
                                    .setValue(CaveVines.BERRIES, (k + j & 1) == 0));
                        }
                    }
                }
                for (int s = -1; s <= 1; s += 2) {
                    this.b.set(x, dy - 4, 2 * s + dz, VillageBuilder.stairs(TREPPE, s < 0 ? Direction.SOUTH : Direction.NORTH, Half.TOP));
                }
            }
            for (int z = -1; z <= 1; z++) {
                this.b.set(x0 + 1, dy - 3, z + dz, VillageBuilder.stairs(TREPPE, Direction.WEST, Half.TOP));
                this.b.set(x0 + SEG - 2, dy - 3, z + dz, VillageBuilder.stairs(TREPPE, Direction.EAST, Half.TOP));
            }
            // der Schlussstein, daran eine Kette mit einer Laterne
            this.b.set(x0 + 2, dy - 3, dz, Kit.s(AbyssBlocks.CHISELED_CHAOS_STONE.get()));
            int len = 4 + k % 3 * 2;
            for (int y = dy - 4; y > dy - 4 - len; y--) {
                this.b.set(x0 + 2, y, dz, Kit.s(Blocks.IRON_CHAIN));
            }
            this.b.set(x0 + 2, dy - 4 - len, dz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            if (k == 1) {
                // zum nächsten Abschnitt geht es zwei Blöcke hinauf: ein herabgefallener Stein dient als Stufe
                this.stein(x0 + SEG - 1, dy, 1);
            }
        }

        /**
         * Der zersprungene Ring: Er steht quer zur Brücke, sie lief einst hindurch. Sechs Stücke, jedes ein Stück hinausgerissen und verschoben; innen
         * eine Leibung aus glattem Stein, alle fünfzehn Grad ein gemeißelter Keil, an den Bruchkanten glüht die Weltnaht.
         */
        private void ring() {
            int cx = GAP + 2;
            for (int z = -13; z <= 13; z++) {
                for (int dx = -2; dx <= 2; dx++) {
                    if (!this.b.here(cx + dx, 0, z)) {
                        continue;
                    }
                    for (int y = -13; y <= 14; y++) {
                        for (int i = 0; i < STUECKE.length; i++) {
                            double[] t = STUECKE[i];
                            double mitte = Math.toRadians((t[0] + t[1]) / 2.0);
                            double ry = y - Math.round(Math.cos(mitte) * t[2]);
                            double rz = z - Math.round(Math.sin(mitte) * t[2]);
                            int rx = dx - (int) t[3];
                            double r = Math.sqrt(ry * ry + rz * rz);
                            if (Math.abs(rx) > 1 || r < 7.0 || r > 9.9 || rx != 0 && (r < 7.6 || r > 9.3)) {
                                continue;
                            }
                            double grad = Math.toDegrees(Math.atan2(rz, ry));
                            if (grad < t[0]) {
                                grad += 360.0;
                            }
                            double rand = Math.min(grad - t[0], t[1] - grad) + (this.b.noise(rx, (int) (ry * 3), (int) (rz * 5) + i * 31) - 0.5) * 7.0;
                            if (grad > t[1] || rand < 0.0) {
                                continue;
                            }
                            BlockState state;
                            if (rand < 6.0 && this.b.chance(cx + dx, y + 395, z, 0.5f)) {
                                state = Kit.s(AbyssBlocks.WORLD_SEAM.get());
                            } else if (r < 8.2) {
                                // die Leibung ist mit grünem Kupfer beschlagen: So liest man die Stücke noch als einen Ring
                                state = Kit.s(this.b.chance(cx + dx, y + 397, z, 0.2f) ? Blocks.CUT_COPPER.waxed().weathered() : Blocks.CUT_COPPER.waxed().oxidized());
                            } else if (r > 9.3) {
                                state = this.glatt.at(this.b, cx + dx, y, z);
                            } else if (rx != 0 && Math.floorMod((int) Math.round(grad), 15) <= 2 && r > 8.0 && r < 9.0) {
                                state = Kit.s(AbyssBlocks.CHISELED_CHAOS_STONE.get());
                            } else {
                                state = this.stein.at(this.b, cx + dx, y, z);
                            }
                            this.b.set(cx + dx, y + RING_Y, z, state);
                        }
                    }
                }
            }
        }

        /** Trümmer in der Lücke: einzelne Brocken der Brücke treiben im Kreis um den Ring, der Weg für den Sprung bleibt frei. */
        private void debris() {
            int[][] chunks = {{GAP, 4, 3}, {GAP + 2, -2, -3}, {GAP + 4, 2, 1}, {GAP + 1, 6, -1}, {GAP + 3, -4, 2}};
            for (int[] c : chunks) {
                this.stein(c[0], c[1], c[2]);
                if (this.b.chance(c[0], c[1], c[2], 0.5f)) {
                    this.b.set(c[0] + 1, c[1], c[2], VillageBuilder.slab(PLATTE, SlabType.BOTTOM));
                }
            }
            double[][] scherben = {{-3, 9, 9, 1.6}, {6, 12, -7, 1.9}, {8, 7, -10, 1.2}, {9, 13, -3, 1.4}, {11, 9, 6, 1.7}, {13, 15, 2, 1.2}, {7, -6, 8, 1.5},
                    {-5, -5, -9, 1.8}, {-7, 5, -8, 1.2}, {-9, 10, -5, 1.5}, {-6, 14, 1, 1.1}, {5, -10, -5, 1.4}, {-3, -11, 5, 1.6}, {10, -3, -7, 1.0},
                    {15, 12, -7, 1.6}, {-11, 8, 7, 1.0}};
            for (double[] s : scherben) {
                this.shard((int) s[0], (int) s[1], (int) s[2], s[3]);
            }
        }

        /** Ein Brocken Mauerwerk vom Halbmesser r, eckig gebrochen. */
        private void shard(int cx, int cy, int cz, double r) {
            int R = (int) Math.ceil(r);
            for (int x = -R; x <= R; x++) {
                for (int y = -R; y <= R; y++) {
                    for (int z = -R; z <= R; z++) {
                        double d = Math.sqrt(x * x + y * y * 1.5 + z * z) + (this.b.noise(cx + x, cy + y + 397, cz + z) - 0.5) * 1.1;
                        if (d <= r) {
                            this.b.set(cx + x, cy + y, cz + z, this.b.chance(cx + x, cy + y + 399, cz + z, 0.1f) ? Kit.s(AbyssBlocks.WORLD_SEAM.get())
                                    : this.stein.at(this.b, cx + x, cy + y, cz + z));
                        }
                    }
                }
            }
        }
    }
}
