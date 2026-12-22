package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Luftschiffwrack (seit 2.0): Ein Luftschiff aus Schwarzeichenholz ist auf einer Insel des End zerschellt – der Bug hat
 * sich in den Endstein gebohrt, das Heck ragt in die Höhe, mittschiffs ist der Rumpf geborsten. Ein Mast steht noch mit
 * seinem Krähennest, der andere liegt quer über der Insel; daneben die Hülle des Ballons. Am Heck die Kajüte des Kapitäns mit Karte,
 * Laterne und Truhe, der Propeller zerbrochen; ringsum verstreute Fracht. Leerwandler streifen um das Wrack, im Rumpf nisten
 * Leermilben.
 *
 * <p>Seit 1.0 Beta 18 ist die Hülle kein Teppich mehr, sondern ein haushohes, halb eingesunkenes Gerippe aus Ringen, über das sich rot-weiße
 * Bahnen spannen – zerrissen, sodass man hineinsieht und hineingehen kann: Drinnen haben Überlebende gelagert. Der Rumpf hat Planken in
 * mehreren Hölzern, ein Band aus Kupfer und Scheuerleisten, die Kajüte ein Giebeldach und Laternen, am Heck hängt der Propeller in
 * seinem Ring aus Kupfer.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden der Insel (Fußboden y = -1); der Rumpf liegt entlang z, der Bug vorn (+z).
 */
final class AirshipWreck {
    static final int LEN = 12;
    static final BlockPos CHEST = new BlockPos(0, 0, -10);
    static final double PAD = 12.5;

    private AirshipWreck() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.AIRSHIP_WRECK, "luftschiffwrack", "Airship Wreck", "Luftschiffwrack", 3, Wonders.Ground.LAND, false,
                AirshipWreck::plan, AirshipWreck::build, origin -> piece(origin, Rotation.NONE, 0xA15DL),
                new double[][] {Wonders.view(16, 10, 14, 0, 3, 0), Wonders.view(-19, 12, 14, -4, 3, 0), Wonders.view(1.4, 10.2, -7.2, -0.5, 9.2, -10),
                        Wonders.view(7, 3, 19, 0, 2, 6), Wonders.view(-10, 2, 3, -10, 1.5, -6)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 12, 7);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        return new SitePiece(SiteKind.AIRSHIP_WRECK, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, -8, -r, r, 20, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Wreck(b).build();
    }

    private static final class Wreck {
        private static final Block BAND = Blocks.CUT_COPPER.waxed().exposed();

        private final VillageBuilder b;

        Wreck(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.pad(this.b, PAD, Kit.s(Blocks.END_STONE), Kit.s(Blocks.END_STONE), 14);
            this.crater();
            this.envelope();
            this.hull();
            this.cabin();
            this.masts();
            this.cargo();
        }

        /** Wie hoch der Kiel bei z liegt: das Heck (hinten) ragt auf, der Bug (vorn) steckt im Boden. */
        private int keel(int z) {
            if (z < 0) {
                return 1 + (int) Math.round(-z * 0.3);
            }
            return z <= 4 ? 1 : 1 - (int) Math.round((z - 4) * 0.7);
        }

        private double halfWidth(int z) {
            double t = z / (LEN + 1.0);
            return Math.max(0.9, 3.7 * Math.sqrt(Math.max(0.0, 1.0 - t * t)));
        }

        /** Mittschiffs geborsten: hier fehlt der Rumpf, die Ränder sind ausgefranst. */
        private boolean breach(int x, int y, int z) {
            return z >= 1 && z <= 2 || z == 0 && this.b.chance(x, y + 5, z, 0.5f) || z == 3 && this.b.chance(x, y + 7, z, 0.4f);
        }

        /**
         * Der Krater um den Bug: aufgewühlter Endstein, ein Graben, in dem der Bug steckt. Vor der Spitze des Bugs bleibt ein
         * Wall aus Endstein stehen, den er vor sich her geschoben hat (seit 2.1): über ihn geht man ebenen Fußes an Bord – vorher
         * lag die Spitze zwei Blöcke über dem Grund des Kraters, und an Bord kam man nur, wo zufällig Geröll lag.
         */
        private void crater() {
            for (int x = -6; x <= 6; x++) {
                for (int z = 4; z <= LEN + 3; z++) {
                    double d = Math.sqrt(x * x * 0.8 + (z - 9) * (z - 9) * 0.35);
                    if (d > 5.0 || Math.abs(x) <= 1 && z > LEN) {
                        continue;
                    }
                    int depth = (int) Math.round(3.5 - d * 0.6);
                    for (int y = -1; y > -1 - depth; y--) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                    if (d > 3.6 && this.b.chance(x, 3, z, 0.5f)) {
                        this.b.set(x, 0, z, Kit.s(Blocks.END_STONE));
                    }
                }
            }
            // aufgeworfene Schollen am Rand (seit 1.0 Beta 18)
            Zier.Stoff scholle = Zier.mischung(93, Blocks.END_STONE, Zier.teil(Blocks.END_STONE_BRICKS, 0.12f));
            for (int[] s : new int[][] {{-6, 12, 2}, {7, 9, 3}, {5, 14, 2}, {-5, 15, 1}, {8, 13, 1}}) {
                Zier.geroell(this.b, s[0], s[1], 2.3, s[2] + 0.6, scholle, Blocks.END_STONE_BRICK_STAIRS, Blocks.END_STONE_BRICK_SLAB);
            }
        }

        /** Eine Planke der Bordwand: {@code rel} Lagen über dem Kiel – Schwarzeiche, dazwischen ein Gang aus Fichte und unter dem Deck ein Band aus Kupfer. */
        private BlockState planke(int x, int y, int z, int rel) {
            if (rel == 3) {
                return Kit.s(BAND);
            }
            if (rel == 1 && this.b.noise(x, y, Math.floorDiv(z, 2)) < 0.8f) {
                return Kit.s(Blocks.SPRUCE_PLANKS);
            }
            return Kit.s(Zier.fleck(this.b, x, y, z, 2.6, 97) < 0.2f ? Blocks.STRIPPED_DARK_OAK_WOOD : Blocks.DARK_OAK_PLANKS);
        }

        /** Der Rumpf: Spanten und Planken, ein Deck aus Fichte mit Löchern, eine Reling, außen Scheuerleisten. */
        private void hull() {
            for (int z = -LEN; z <= LEN; z++) {
                int keel = this.keel(z);
                double w = this.halfWidth(z);
                int rand = (int) Math.floor(w + 0.4);
                int deck = keel + 4;
                for (int x = -4; x <= 4; x++) {
                    if (Math.abs(x) > w + 0.4) {
                        continue;
                    }
                    int bottom = keel + (int) Math.floor(Math.abs(x) * 0.7);
                    boolean side = Math.abs(x) >= w - 0.6;
                    for (int y = bottom; y <= deck; y++) {
                        if (this.breach(x, y, z)) {
                            continue;
                        }
                        BlockState state;
                        if (y == deck) {
                            // das Deck steigt zum Heck hin an: wo es eine Stufe höher liegt als vorn, eine Treppenstufe
                            // (so geht man vom Bug, der im Boden steckt, zu Fuß hinauf)
                            boolean rise = z < LEN && deck > this.keel(z + 1) + 4;
                            state = !rise && this.b.chance(x, y, z, 0.12f) ? Kit.s(Blocks.AIR) : rise
                                    ? VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH, Half.BOTTOM)
                                    : Kit.s(Blocks.SPRUCE_PLANKS);
                        } else if (y == bottom || side) {
                            state = this.b.chance(x, y + 40, z, 0.07f) ? Kit.s(Blocks.AIR) : this.planke(x, y, z, y - keel);
                        } else {
                            // die Spanten: alle drei Blöcke ein Ring aus Holz, sonst hohl
                            state = Math.floorMod(z, 3) == 0 && y < deck - 1 ? Kit.s(Blocks.STRIPPED_DARK_OAK_LOG) : Kit.s(Blocks.AIR);
                        }
                        this.b.set(x, y, z, state);
                    }
                    for (int y = deck + 1; y <= deck + 4; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                    // die Reling (am Bug, wo das Deck im Boden steckt, ist sie weggebrochen: dort steigt man an Bord)
                    if (side && z < LEN - 2 && !this.breach(x, deck + 1, z) && this.b.chance(x, 9, z, 0.85f)) {
                        this.b.set(x, deck + 1, z, Kit.s(Blocks.DARK_OAK_FENCE));
                    }
                }
                // die Scheuerleiste: eine Lage vorgekragter Treppen unter dem Deck; alle vier Blöcke hängt ein Tau herab
                for (int s = -1; s <= 1; s += 2) {
                    int x = s * (rand + 1);
                    if (z > LEN - 4 || this.breach(x, deck, z) || !this.b.get(x, deck, z).isAir()) {
                        continue;
                    }
                    this.b.set(x, deck, z, VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, s < 0 ? Direction.EAST : Direction.WEST, Half.TOP));
                    if (Math.floorMod(z, 4) == 1) {
                        int lang = 2 + (int) (this.b.noise(x, 313, z) * 3);
                        for (int k = 1; k <= lang && deck - k >= 1; k++) {
                            this.b.set(x, deck - k, z, Kit.s(Blocks.IRON_CHAIN));
                        }
                    }
                }
                // der Kiel unten in der Mitte
                if (!this.breach(0, keel - 1, z)) {
                    this.b.set(0, keel - 1, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                }
            }
            // über den Riss mittschiffs haben Überlebende zwei Bohlen gelegt: so kommt man vom Bug aufs Heck
            int mid = this.keel(0) + 4;
            for (int z = 0; z <= 3; z++) {
                for (int x = 0; x <= 1; x++) {
                    this.b.set(x, mid, z, Kit.s(Blocks.STRIPPED_SPRUCE_LOG).setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                    for (int y = mid + 1; y <= mid + 3; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                }
            }
            this.propeller();
            // Gebeine der Mannschaft auf dem Deck
            this.b.set(-1, this.keel(-3) + 5, -3, Kit.s(Blocks.SKELETON_SKULL).setValue(SkullBlock.ROTATION, 3));
            this.b.set(2, this.keel(6) + 5, 6, Kit.s(Blocks.SKELETON_SKULL).setValue(SkullBlock.ROTATION, 11));
            Kit.mob(this.b, ModEntities.ENDERMITE.get(), 0, this.keel(-5) + 1, -5, Direction.SOUTH);
            Kit.mob(this.b, ModEntities.ENDERMITE.get(), 1, this.keel(-8) + 1, -8, Direction.NORTH);
        }

        /** Der Propeller am Heck: ein Ring aus Kupfer an Streben, darin die Achse mit einem heilen, schräg stehenden Blatt; das andere ist abgebrochen. */
        private void propeller() {
            int z = -LEN - 2;
            int hub = this.keel(-LEN) + 2;
            for (int dx = -4; dx <= 4; dx++) {
                for (int dy = -4; dy <= 4; dy++) {
                    double r = Math.sqrt(dx * dx + dy * dy);
                    if (r >= 2.9 && r < 3.9 && !(dx > 1 && dy > 0 && this.b.chance(dx, 5, dy, 0.6f))) {
                        this.b.set(dx, hub + dy, z, Kit.s(BAND));
                    }
                }
            }
            for (int x = -3; x <= 3; x++) {
                this.b.set(x, hub, z + 1, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()
                        .setValue(RotatedPillarBlock.AXIS, x == 0 ? Direction.Axis.Z : Direction.Axis.X));
            }
            this.b.set(0, hub, z, Kit.s(Blocks.COPPER_BLOCK.waxed().exposed()));
            this.b.set(0, hub, z - 1, Kit.s(Blocks.LIGHTNING_ROD.waxed().exposed()).setValue(net.minecraft.world.level.block.LightningRodBlock.FACING, Direction.NORTH));
            this.b.set(-1, hub - 1, z, Kit.s(Blocks.STRIPPED_DARK_OAK_WOOD));
            this.b.set(-1, hub, z, Kit.s(Blocks.STRIPPED_DARK_OAK_WOOD));
            this.b.set(-2, hub - 1, z, Kit.s(Blocks.STRIPPED_DARK_OAK_WOOD));
            this.b.set(-2, hub - 2, z, Kit.s(Blocks.STRIPPED_DARK_OAK_WOOD));
            this.b.set(1, hub, z, VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.WEST, Half.TOP));
            // das abgebrochene Blatt liegt darunter
            this.b.set(3, 0, z, VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.WEST, Half.BOTTOM));
            this.b.set(2, 0, z, Kit.s(Blocks.STRIPPED_DARK_OAK_WOOD));
            this.b.set(1, 0, z, VillageBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
        }

        /** Die Kajüte des Kapitäns auf dem Heck: Holzwände, Fenster (zum Teil zersprungen), Tisch mit Karte, Laterne, Truhe; ein Giebeldach mit Überstand. */
        private void cabin() {
            int z0 = -LEN + 1;
            int z1 = -6;
            int floor = this.keel(z0) + 4;
            for (int x = -2; x <= 2; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean wall = Math.abs(x) == 2 || z == z0 || z == z1;
                    int base = this.keel(z) + 4;
                    // der Boden steigt wie das Deck zum Heck hin an: an der Stufe eine Treppenstufe
                    this.b.set(x, base, z, base > this.keel(z + 1) + 4 && !wall
                            ? VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH, Half.BOTTOM)
                            : Kit.s(Blocks.SPRUCE_PLANKS));
                    for (int y = base + 1; y <= floor + 4; y++) {
                        boolean ecke = Math.abs(x) == 2 && (z == z0 || z == z1);
                        boolean giebel = z == z0 || z == z1;
                        if (y == floor + 4) {
                            this.b.set(x, y, z, giebel ? Kit.s(Blocks.DARK_OAK_PLANKS) : Kit.s(Blocks.AIR));
                            continue;
                        }
                        this.b.set(x, y, z, !wall ? Kit.s(Blocks.AIR) : ecke ? Kit.s(Blocks.STRIPPED_DARK_OAK_LOG)
                                : y == base + 1 ? Kit.s(Blocks.DARK_OAK_PLANKS) : Kit.s(Blocks.SPRUCE_PLANKS));
                    }
                }
            }
            Zier.Dach dach = Zier.Dach.holz(Kit.darkOak(), Kit.spruce(), 0.16f, Kit.spruce());
            int first = Zier.sattel(this.b, true, -2, 2, z0, z1, floor + 4, dach, 1, Zier.rein(Blocks.SPRUCE_PLANKS));
            this.b.set(0, first + 1, z1 + 1, Kit.s(Blocks.LIGHTNING_ROD.waxed().exposed()));
            // Tür nach vorn, Fenster seitlich und ein breites Heckfenster
            int doorBase = this.keel(z1) + 4;
            this.b.door(0, doorBase + 1, z1, Blocks.DARK_OAK_DOOR, Direction.NORTH);
            for (int z = z0 + 1; z <= z1 - 1; z += 2) {
                int base = this.keel(z) + 4;
                this.b.set(-2, base + 2, z, this.b.chance(-2, 1, z, 0.4f) ? Kit.s(Blocks.AIR) : Kit.s(Blocks.GLASS_PANE));
                this.b.set(2, base + 2, z, this.b.chance(2, 1, z, 0.4f) ? Kit.s(Blocks.AIR) : Kit.s(Blocks.GLASS_PANE));
            }
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, floor + 2, z0, Kit.s(Blocks.STAINED_GLASS_PANE.pick(x == 0 ? DyeColor.YELLOW : DyeColor.ORANGE)));
                this.b.set(x, floor + 3, z0, x == 0 ? Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.ORANGE)) : Kit.s(Blocks.SPRUCE_PLANKS));
            }
            for (int s = -1; s <= 1; s += 2) {
                this.b.set(s * 2, doorBase + 3, z1 + 1, Blocks.DARK_OAK_FENCE.defaultBlockState());
                this.b.set(s * 2, doorBase + 2, z1 + 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
            // drinnen: der Kartentisch, die Truhe (hinten auf dem höheren Boden, nicht auf der Stufe), eine Laterne, eine Kiste
            int y = this.keel(CHEST.getZ()) + 5;
            Kit.chest(this.b, CHEST.getX(), y, CHEST.getZ(), Direction.SOUTH, Kit.loot("airship_wreck"));
            this.b.set(-1, this.keel(-8) + 5, -8, Kit.s(Blocks.CARTOGRAPHY_TABLE));
            this.b.set(1, this.keel(-7) + 5, -7, Kit.s(Blocks.BARREL));
            this.b.set(1, this.keel(-10) + 5, -10, Kit.s(Blocks.BOOKSHELF));
            this.b.set(0, floor + 4, -8, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            this.b.set(-1, floor + 4, -8, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            this.b.set(1, floor + 4, -8, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            this.b.hangingLantern(0, floor + 3, -8, Blocks.LANTERN);
        }

        /** Ein Mast steht noch mit seinem Krähennest, der andere ist geknickt und liegt schräg vom Deck hinab über der Insel. */
        private void masts() {
            int deck = this.keel(-2) + 4;
            for (int y = deck + 1; y <= deck + 11; y++) {
                this.b.set(0, y, -2, Kit.s(Blocks.STRIPPED_DARK_OAK_LOG));
            }
            for (int x = -1; x <= 1; x++) {
                for (int z = -3; z <= -1; z++) {
                    if (x != 0 || z != -2) {
                        this.b.set(x, deck + 9, z, VillageBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
                        this.b.set(x, deck + 10, z, Kit.s(Blocks.DARK_OAK_FENCE));
                    }
                }
            }
            this.b.set(0, deck + 12, -2, Kit.s(Blocks.DARK_OAK_FENCE));
            this.b.set(0, deck + 13, -2, Blocks.BANNER.pick(DyeColor.RED).defaultBlockState().setValue(net.minecraft.world.level.block.BannerBlock.ROTATION, 6));
            // eine Rah mit zerrissenem Segel, das der Wind nach vorn drückt
            for (int x = -5; x <= 5; x++) {
                if (x != 0) {
                    this.b.set(x, deck + 7, -2, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                }
                int fetzen = Math.abs(x) == 5 ? 0 : 1 + (int) (this.b.noise(x, 315, 0) * 4.4f);
                for (int k = 0; k < fetzen; k++) {
                    int z = -1 + (k >= 1 && k <= 2 && Math.abs(x) <= 3 ? 1 : 0);
                    this.b.set(x, deck + 6 - k, z, Kit.s(Blocks.WOOL.pick(Zier.fleck(this.b, x, k, 0, 2.0, 99) < 0.3f ? DyeColor.LIGHT_GRAY : DyeColor.WHITE)));
                    if (z == 0 && k == 1) {
                        this.b.set(x, deck + 6, 0, Kit.s(Blocks.WOOL.pick(DyeColor.WHITE)));
                    }
                }
            }
            // der geknickte Mast
            int stumpf = this.keel(6) + 4;
            this.b.set(0, stumpf + 1, 6, Kit.s(Blocks.STRIPPED_DARK_OAK_LOG));
            this.b.set(0, stumpf + 2, 6, Kit.s(Blocks.STRIPPED_DARK_OAK_LOG));
            Zier.ast(this.b, 1, stumpf + 2, 6, 14, 0, 9, 0.5, 0.5, Zier.rein(Blocks.STRIPPED_DARK_OAK_WOOD));
            for (int z = 6; z <= 12; z++) {
                this.b.set(13, 0, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                for (int x = 10; x <= 12; x++) {
                    if (this.b.noise(x, 317, z) < 0.62f && this.b.get(x, 0, z).isAir()) {
                        this.b.set(x, 0, z, Kit.s(Blocks.CARPET.pick(this.b.noise(x, 319, z) < 0.25f ? DyeColor.LIGHT_GRAY : DyeColor.WHITE)));
                    }
                }
            }
        }

        // =====================================================================================
        // Die Hülle des Ballons
        // =====================================================================================

        /** Ob (x, y, z) im Leib der Hülle liegt: ein langes Ellipsoid, halb im Boden, in der Mitte eingesackt. */
        private static boolean leib(int x, int y, int z) {
            double sack = 1.0 - 0.3 * Math.exp(-(z - 2.0) * (z - 2.0) / 10.0);
            double dx = (x + 10.7) / 5.6;
            double dy = (y + 0.5) / (8.8 * sack);
            double dz = (z + 1.0) / 13.2;
            return dx * dx + dy * dy + dz * dz <= 1.0;
        }

        /**
         * Die Hülle: Ringe aus Holz alle fünf Blöcke, darüber die Bahnen aus rotem und weißem Tuch, die Enden gelb; große Risse, durch die man
         * hineinsieht. Zum Schiff hin klafft sie offen. Drinnen das Lager der Überlebenden.
         */
        private void envelope() {
            for (int x = -17; x <= -4; x++) {
                for (int z = -15; z <= 13; z++) {
                    if (!this.b.here(x, 0, z)) {
                        continue;
                    }
                    for (int y = 0; y <= 9; y++) {
                        if (!leib(x, y, z)) {
                            continue;
                        }
                        boolean haut = !leib(x - 1, y, z) || !leib(x + 1, y, z) || !leib(x, y + 1, z) || !leib(x, y, z - 1) || !leib(x, y, z + 1);
                        boolean offen = x > -8 && y <= 2 && z >= 0 && z <= 2;
                        if (!haut || offen) {
                            continue;
                        }
                        boolean ring = Math.floorMod(z + 1, 5) == 0;
                        double riss = 0.22 + Math.max(0, z - 5) * 0.06 + (y >= 6 ? 0.06 : 0.0);
                        if (ring) {
                            this.b.set(x, y, z, Kit.s(Blocks.STRIPPED_DARK_OAK_WOOD));
                        } else if (Zier.fleck(this.b, x, y, z, 3.3, 101) >= riss) {
                            int bahn = (int) Math.floor(Math.atan2(y + 0.5, (x + 10.7) * 1.4) / Math.PI * 7.0);
                            boolean kappe = z <= -12 || z >= 10;
                            this.b.set(x, y, z, Kit.s(Blocks.WOOL.pick(kappe ? DyeColor.YELLOW : bahn % 2 == 0 ? DyeColor.RED : DyeColor.WHITE)));
                        }
                    }
                    // abgerissene Bahnen am Boden ringsum
                    if (!leib(x, 0, z) && (leib(x - 2, 0, z) || leib(x + 2, 0, z) || leib(x, 0, z - 2) || leib(x, 0, z + 2))
                            && Zier.fleck(this.b, x, 0, z, 2.2, 103) < 0.3f && this.b.get(x, 0, z).isAir() && !this.b.get(x, -1, z).isAir()) {
                        this.b.set(x, 0, z, Kit.s(Blocks.CARPET.pick(this.b.noise(x / 2, 321, z / 2) < 0.5f ? DyeColor.RED : DyeColor.WHITE)));
                    }
                }
            }
            // das Lager darunter: Feuerstelle, zwei Schlafplätze, Kisten, eine Laterne an der Kette
            Kit.campfire(this.b, -10, 0, -2, Blocks.SOUL_CAMPFIRE, true);
            for (int[] s : new int[][] {{-13, -4}, {-13, -3}, {-12, 0}, {-13, 0}}) {
                this.b.set(s[0], 0, s[1], Kit.s(Blocks.CARPET.pick(DyeColor.BROWN)));
            }
            Kit.barrel(this.b, -11, 0, -7, Direction.UP);
            Kit.barrel(this.b, -10, 0, -7, Direction.SOUTH);
            this.b.set(-11, 1, -7, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            this.b.set(-9, 0, -5, Blocks.CRAFTING_TABLE);
        }

        /** Verstreute Fracht: Fässer, eine Kiste, Laternen; ein Leerwandler am Wrack. */
        private void cargo() {
            for (int[] c : new int[][] {{5, 11}, {-5, 12}, {6, -4}, {4, -7}, {-3, 13}}) {
                Kit.barrel(this.b, c[0], 0, c[1], c[0] > 0 ? Direction.EAST : Direction.WEST);
            }
            Kit.lootBarrel(this.b, 5, 0, 10, Kit.loot("airship_wreck_cargo"));
            Kit.barrel(this.b, 5, 1, 11, Direction.UP);
            // Ballen, eine geborstene Kiste mit Kupfer, ein Stapel Bretter (seit 1.0 Beta 18)
            this.b.set(7, 0, -4, Kit.s(Blocks.WOOL.pick(DyeColor.CYAN)));
            this.b.set(7, 0, -5, Kit.s(Blocks.WOOL.pick(DyeColor.ORANGE)));
            this.b.set(7, 1, -4, Kit.s(Blocks.WOOL.pick(DyeColor.PURPLE)));
            for (int z = -10; z <= -8; z++) {
                this.b.set(6, 0, z, Kit.s(Blocks.SPRUCE_PLANKS));
                this.b.set(6, 1, z, VillageBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
                this.b.set(5, 0, z, VillageBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
            }
            this.b.set(9, 0, 4, Kit.s(Blocks.COPPER_BLOCK.waxed().exposed()));
            this.b.set(9, 0, 3, Blocks.DARK_OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.NORTH).setValue(TrapDoorBlock.OPEN, true));
            this.b.set(10, 0, 4, Blocks.DARK_OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.EAST).setValue(TrapDoorBlock.OPEN, true));
            this.b.set(4, 0, -13, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            this.b.set(7, 0, 2, Kit.s(Blocks.CARPET.pick(DyeColor.WHITE)));
            Kit.mob(this.b, ModEntities.ENDERMAN.get(), 8, 0, -2, Direction.WEST);
            Kit.mob(this.b, ModEntities.ENDERMAN.get(), -9, 0, 7, Direction.EAST);
        }
    }
}
