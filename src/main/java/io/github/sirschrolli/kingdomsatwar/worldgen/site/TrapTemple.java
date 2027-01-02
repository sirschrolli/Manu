package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.TempleGear;
import io.github.sirschrolli.kingdomsatwar.temple.BoulderTrapBlock;
import io.github.sirschrolli.kingdomsatwar.temple.DartWallBlock;
import io.github.sirschrolli.kingdomsatwar.temple.Glyph;
import io.github.sirschrolli.kingdomsatwar.temple.IdolBlock;
import io.github.sirschrolli.kingdomsatwar.temple.PendulumBlock;
import io.github.sirschrolli.kingdomsatwar.temple.TempleDoorBlock;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SpeleothemBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.SpeleothemThickness;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Fallentempel (seit 3.3.0): In der Wüste steht, halb im Sand, eine Stufenpyramide aus Sandstein – vier Stufen, obenauf ein kleiner
 * Schrein mit ewigem Feuer und goldener Spitze. Vor ihrer Nordseite ein Torbau mit geflügelter Sonne, davor eine Allee aus zwei Paar
 * Sphingen und zwei Obelisken. Durch das Tor führt eine Treppe hinab:
 * <ol>
 *   <li>die <b>Vorhalle</b> mit Feuerschalen und Säulen; über dem Treppenbogen stehen drei Zeichen – die Lösung des Rätsels (wer
 *       zurückblickt, sieht sie);</li>
 *   <li>der <b>Pfeilgang</b>: im Boden Fallenplatten, in den Wänden Pfeilwände;</li>
 *   <li>der <b>Grubengang</b>: Bröckelplatten über einer Grube voller Tropfsteinspitzen, dazwischen ein schmaler sicherer Pfad aus
 *       glatten Platten;</li>
 *   <li>die <b>Pendelhalle</b>: ein Steg über zwei Abgründen, quer darüber schwingen vier Pendelbeile;</li>
 *   <li>der <b>Vorraum</b> mit der <b>Rätseltür</b> und drei drehbaren Symbolsteinen;</li>
 *   <li>die <b>Schatzkammer</b>: Säulen, Truhen, Krüge, Gold – auf dem Altar das goldene Idol. Wer es nimmt, hinter dem schließt sich die
 *       Rätseltür, in der Südwand öffnet sich eine Nische, und ein Felsen rollt heran – durch den <b>Fluchtgang</b> nach Norden, dessen
 *       Tor sich nun öffnet, und eine Treppe hinauf ins Freie.</li>
 * </ol>
 *
 * <p>Eigene Koordinaten: die Mitte der Pyramide bei (0, 0, 0), y = 0 ist der erste freie Block über dem Sand, das Tor blickt nach
 * Norden (−z). Unter der Erde liegt der Boden der Gänge bei y = {@link #W} − 1.
 */
public final class TrapTemple {
    /** Die Gänge unter der Erde: hier steht man. */
    public static final int W = -8;
    /** Wo das Idol steht, wo die Tore ihr Mittelstück unten haben, wo die Felsenfalle sitzt (eigene Koordinaten). */
    public static final BlockPos IDOL = new BlockPos(20, W + 1, 23);
    public static final BlockPos PUZZLE_DOOR = new BlockPos(13, W, 24);
    public static final BlockPos EXIT_DOOR = new BlockPos(15, W, -13);
    public static final BlockPos NICHE_DOOR = new BlockPos(15, W, 31);
    public static final BlockPos BOULDER_TRAP = new BlockPos(15, W + 4, 33);
    /** Die drehbaren Symbolsteine (von links nach rechts) und die Zeichen über dem Treppenbogen. */
    public static final BlockPos[] STONES = {new BlockPos(9, W + 1, 19), new BlockPos(10, W + 1, 19), new BlockPos(11, W + 1, 19)};
    public static final BlockPos[] HINTS = {new BlockPos(-1, W + 4, -7), new BlockPos(0, W + 4, -7), new BlockPos(1, W + 4, -7)};
    /** Die Pendelbeile (x; alle bei z = 24 an der Decke). */
    public static final int[] PENDULUMS = {-5, -2, 1, 4};
    /** Seit 3.3.3: Die Treibsandverwehung am Anfang des Pfeilgangs reicht von z = QUICKSAND_FROM bis QUICKSAND_TO (x −12 … −10). */
    public static final int QUICKSAND_FROM = -5;
    public static final int QUICKSAND_TO = -3;
    /** Seit 3.3.3: so viele Blöcke Treibsand liegen im Tempel (die Verwehung und die Böden der beiden Abgründe, je zwei tief). */
    public static final int QUICKSAND_BLOCKS = 3 * 3 * 2 + 15 * 6 * 2;
    /** Der sichere Pfad durch den Grubengang (x, z). */
    static final int[][] SAFE_PATH = {{-11, 11}, {-11, 12}, {-12, 12}, {-12, 13}, {-12, 14}, {-11, 14}, {-10, 14}, {-10, 15}, {-10, 16},
            {-11, 16}, {-11, 17}, {-11, 18}, {-12, 18}, {-12, 19}, {-12, 20}, {-11, 20}, {-11, 21}};

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState SAND = Blocks.SAND.defaultBlockState();
    private static final BlockState STONE = Blocks.SANDSTONE.defaultBlockState();
    private static final BlockState CUT = Blocks.CUT_SANDSTONE.defaultBlockState();
    private static final BlockState SMOOTH = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
    private static final BlockState CHISELED = Blocks.CHISELED_SANDSTONE.defaultBlockState();
    private static final BlockState RED = Blocks.CUT_RED_SANDSTONE.defaultBlockState();
    private static final BlockState RED_CHISELED = Blocks.CHISELED_RED_SANDSTONE.defaultBlockState();
    private static final BlockState ORANGE = Blocks.DYED_TERRACOTTA.pick(DyeColor.ORANGE).defaultBlockState();
    /** Das Blau der Malereien: Lapis (gefärbte Keramik sah violett und fleckig aus). */
    private static final BlockState BLUE = Blocks.LAPIS_BLOCK.defaultBlockState();
    private static final BlockState DEEP_BLUE = Blocks.LAPIS_BLOCK.defaultBlockState();
    private static final BlockState YELLOW = Blocks.DYED_TERRACOTTA.pick(DyeColor.YELLOW).defaultBlockState();
    /** Seit 1.0 Beta 17: das Türkis der bemalten Bänder und Säulen (draußen; Lapis bleibt den Malereien drinnen). */
    private static final BlockState TURQUOISE = Blocks.CONCRETE.pick(DyeColor.CYAN).defaultBlockState();
    private static final BlockState GOLD = Blocks.GOLD_BLOCK.defaultBlockState();

    private TrapTemple() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 18, 7);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.TRAP_TEMPLE, 0, origin, rotation, seed, new int[0], box(origin, rotation));
    }

    static BoundingBox box(BlockPos origin, Rotation rotation) {
        return SitePiece.box(origin, rotation, -30, -17, -38, 31, 24, 41);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Temple(b).build();
    }

    /** Die Lösung des Rätsels: drei verschiedene Zeichen, für jeden Tempel andere (aus seinem Ursprung). */
    public static Glyph[] solution(BlockPos origin) {
        long h = origin.asLong() * 0x9E3779B97F4A7C15L;
        Glyph[] all = Glyph.values();
        int a = (int) Math.floorMod(h >>> 13, all.length);
        int c = (int) Math.floorMod(h >>> 29, all.length - 1);
        int e = (int) Math.floorMod(h >>> 41, all.length - 2);
        java.util.List<Glyph> left = new java.util.ArrayList<>(java.util.List.of(all));
        Glyph g0 = left.remove(a);
        Glyph g1 = left.remove(c);
        Glyph g2 = left.remove(e);
        return new Glyph[] {g0, g1, g2};
    }

    private static final class Temple {
        private final VillageBuilder b;
        private final Glyph[] solution;

        Temple(VillageBuilder b) {
            this.b = b;
            this.solution = solution(b.origin);
        }

        void build() {
            this.ground();
            this.pyramid();
            this.portal();
            this.avenue();
            this.entrance();
            this.vestibule();
            this.dartGallery();
            this.pitCorridor();
            this.pendulumHall();
            this.antechamber();
            this.treasury();
            this.escape();
            this.quicksand();
            this.dunes();
        }

        /**
         * Seit 3.3.3: Treibsand – am Anfang des Pfeilgangs eine Verwehung quer über den Gang (wer hindurch will, muss waten), und unten in
         * den beiden Abgründen der Pendelhalle (wen ein Beil vom Steg stößt, der fällt weich – und sinkt).
         */
        private void quicksand() {
            BlockState sand = TempleGear.QUICKSAND.get().defaultBlockState();
            for (int x = -12; x <= -10; x++) {
                for (int z = QUICKSAND_FROM; z <= QUICKSAND_TO; z++) {
                    this.b.set(x, W - 1, z, sand);
                    this.b.set(x, W - 2, z, sand);
                }
            }
            for (int x = -8; x <= 6; x++) {
                for (int z = 20; z <= 28; z++) {
                    if (z < 23 || z > 25) {
                        this.b.set(x, W - 7, z, sand);
                        this.b.set(x, W - 8, z, sand);
                    }
                }
            }
        }

        // =================================================================================
        // Grund
        // =================================================================================

        /** Der Platz wird eben; unter dem ganzen Tempel eine feste Schale aus Sandstein (keine Höhle bricht in die Gänge). */
        private void ground() {
            Kit.pad(this.b, 22, SAND, STONE, 22);
            Kit.rect(this.b, -9, -34, 9, -19, SAND, STONE, 14);
            for (int x = -15; x <= 27; x++) {
                for (int z = -22; z <= 36; z++) {
                    Kit.column(this.b, x, z, SAND, SAND, 0);
                }
            }
            this.b.fill(-15, -16, -22, 27, -2, 36, STONE);
        }

        // =================================================================================
        // Die Pyramide
        // =================================================================================

        private final Zier.Stoff stein = Zier.mischung(13, Blocks.CUT_SANDSTONE, Zier.teil(Blocks.SANDSTONE, 0.26f), Zier.teil(Blocks.SMOOTH_SANDSTONE, 0.14f),
                Zier.teil(io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.HEWN_SANDSTONE.base().get(), 0.16f));
        private final Zier.Stoff boden = Zier.mischung(14, Blocks.SMOOTH_SANDSTONE, Zier.teil(Blocks.SANDSTONE, 0.24f), Zier.teil(Blocks.CUT_SANDSTONE, 0.14f));

        /** Das bemalte Band in der Mitte jeder Stufe: Schriftzeichen, rote und türkise Felder; wo der Wind nagte, nur noch Stein. */
        private BlockState band(int t, int x, int y, int z) {
            if (Zier.fleck(this.b, x, y, z, 3.4, 19) < 0.24f) {
                return STONE;
            }
            return switch (Math.floorMod(t, 8)) {
                case 0 -> CHISELED;
                case 2, 6 -> RED;
                case 4 -> TURQUOISE;
                default -> CUT;
            };
        }

        private void pyramid() {
            for (int t = 0; t < 4; t++) {
                int h = 15 - 3 * t;
                int y0 = 3 * t;
                for (int y = y0; y <= y0 + 2; y++) {
                    for (int x = -h; x <= h; x++) {
                        for (int z = -h; z <= h; z++) {
                            boolean edge = Math.abs(x) == h || Math.abs(z) == h;
                            BlockState state;
                            if (y == y0 + 2) {
                                state = edge ? SMOOTH : this.boden.at(this.b, x, y, z);
                            } else if (!edge) {
                                state = STONE;
                            } else if (y == y0 + 1) {
                                state = this.band(Math.abs(x) == h ? z : x, x, y, z);
                            } else {
                                state = this.stein.at(this.b, x, y, z);
                            }
                            this.b.set(x, y, z, state);
                        }
                    }
                }
            }
            // Sockel und vorkragende Gesimse geben jeder Stufe einen Schatten (wo die Treppen liegen, bleibt frei)
            for (int t = 0; t < 4; t++) {
                int r = 16 - 3 * t;
                java.util.function.BiPredicate<Integer, Integer> free = (x, z) -> Math.abs(x) <= 3 && z < 0 || Math.abs(z) <= 3 && x < 0
                        || this.b.chance(x, 61, z, 0.07f);
                Zier.ring(this.b, -r, -r, r, r, 3 * t, Blocks.SANDSTONE_STAIRS, Half.BOTTOM, free);
                Zier.ring(this.b, -r, -r, r, r, 3 * t + 2, Blocks.SMOOTH_SANDSTONE_STAIRS, Half.TOP, free);
            }
            this.stairway(Direction.NORTH, 15);
            this.stairway(Direction.WEST, 18);
            // die Plattform und der Schrein: vier Pfeiler, ein Gebälk mit Gesims, darauf eine kleine Pyramide mit goldener Spitze
            this.b.fill(-3, 12, -3, 3, 12, 3, SMOOTH);
            for (int[] c : new int[][] {{-3, -3}, {-3, 3}, {3, -3}, {3, 3}}) {
                this.b.set(c[0], 13, c[1], CHISELED);
                this.b.set(c[0], 14, c[1], CUT);
                this.b.set(c[0], 15, c[1], RED_CHISELED);
            }
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    boolean edge = Math.abs(x) == 3 || Math.abs(z) == 3;
                    this.b.set(x, 16, z, edge ? (x + z) % 2 == 0 ? RED : CUT : SMOOTH);
                    this.b.set(x, 17, z, SMOOTH);
                }
            }
            Zier.ring(this.b, -4, -4, 4, 4, 17, Blocks.SMOOTH_SANDSTONE_STAIRS, Half.TOP, null);
            this.b.hipRoof(-2, -2, 2, 2, 18, Blocks.RED_SANDSTONE_STAIRS, GOLD);
            this.b.set(0, 13, 0, RED_CHISELED);
            Kit.campfire(this.b, 0, 14, 0, Blocks.CAMPFIRE, true);
        }

        /** Eine Freitreppe die Stufen hinauf (vom Abstand {@code from} bis zur Plattform), zu beiden Seiten Wangen aus rotem Sandstein. */
        private void stairway(Direction side, int from) {
            Direction across = side.getClockWise();
            for (int d = from; d >= 7; d--) {
                int y = 18 - d;
                for (int t = -3; t <= 3; t++) {
                    int x = side.getStepX() * d + across.getStepX() * t;
                    int z = side.getStepZ() * d + across.getStepZ() * t;
                    for (int k = Math.max(0, y - 3); k < y; k++) {
                        this.b.set(x, k, z, STONE);
                    }
                    if (Math.abs(t) == 3) {
                        this.b.set(x, y, z, d % 3 == 0 ? RED_CHISELED : RED);
                        this.b.set(x, y + 1, z, VillageBuilder.stairs(Blocks.SMOOTH_RED_SANDSTONE_STAIRS, side.getOpposite(), Half.BOTTOM));
                    } else {
                        this.b.set(x, y, z, VillageBuilder.stairs(Zier.wahl(this.b, x, y, z, 17, 0.3f, Blocks.SMOOTH_SANDSTONE_STAIRS,
                                Blocks.SANDSTONE_STAIRS), side.getOpposite(), Half.BOTTOM));
                        this.b.set(x, y + 1, z, AIR);
                        this.b.set(x, y + 2, z, AIR);
                    }
                }
            }
        }

        /**
         * Der Torbau vor der Nordseite (seit 1.0 Beta 17 doppelt so groß): zwei wuchtige Türme mit geneigter Front, bemalt mit Lotosblüten,
         * oben ein weit ausladendes Gesims, davor Masten mit Fahnen; dazwischen das Tor, darüber die geflügelte Sonne.
         */
        private void portal() {
            for (int s : new int[] {-1, 1}) {
                for (int a = 2; a <= 10; a++) {
                    for (int z = -20; z <= -16; z++) {
                        boolean foot = a == 10 || z == -20;
                        for (int y = 0; y <= (foot ? 4 : 11); y++) {
                            boolean band = !foot && (y == 5 || y == 10) || foot && y == 0;
                            this.b.set(s * a, y, z, band ? SMOOTH : this.stein.at(this.b, s * a, y, z));
                        }
                    }
                    if (a < 10) {
                        this.b.set(s * a, 5, -20, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.SOUTH, Half.BOTTOM));
                    }
                }
                for (int z = -20; z <= -16; z++) {
                    this.b.set(s * 10, 5, z, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, s < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM));
                }
                int x0 = s < 0 ? -9 : 2;
                int x1 = s < 0 ? -2 : 9;
                Zier.ring(this.b, x0 - 1, -20, x1 + 1, -15, 11, Blocks.SMOOTH_SANDSTONE_STAIRS, Half.TOP, null);
                for (int x = x0 - 1; x <= x1 + 1; x++) {
                    for (int z = -20; z <= -15; z++) {
                        this.b.set(x, 12, z, (x + z) % 2 == 0 && (x == x0 - 1 || x == x1 + 1 || z == -20 || z == -15) ? RED : SMOOTH);
                    }
                }
                // die Malerei: eine Lotosblüte in Türkis und Orange
                String[] lotus = {"O.T.O", ".OTO.", "..O..", "..T.."};
                for (int row = 0; row < lotus.length; row++) {
                    for (int i = 0; i < 5; i++) {
                        char c = lotus[row].charAt(i);
                        if (c != '.') {
                            this.b.set(s * (4 + i), 9 - row, -19, c == 'O' ? ORANGE : TURQUOISE);
                        }
                    }
                }
                // die Fahnenmasten
                for (int a : new int[] {4, 8}) {
                    for (int y = 0; y <= 14; y++) {
                        this.b.set(s * a, y, -21, y == 0 ? CHISELED : Kit.s(Blocks.ACACIA_FENCE));
                    }
                    this.b.set(s * a, 15, -21, Blocks.BANNER.pick(a == 4 ? DyeColor.ORANGE : DyeColor.CYAN).defaultBlockState());
                }
            }
            for (int x = -1; x <= 1; x++) {
                for (int z = -19; z <= -16; z++) {
                    for (int y = 4; y <= 8; y++) {
                        this.b.set(x, y, z, y == 8 ? SMOOTH : z == -19 && y == 7 ? CHISELED : CUT);
                    }
                }
                this.b.set(x, 8, -20, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.SOUTH, Half.TOP));
            }
            // das Tor
            this.b.air(-1, 0, -19, 1, 3, -15);
            for (int y = 0; y <= 3; y++) {
                this.b.set(-2, y, -19, CHISELED);
                this.b.set(2, y, -19, CHISELED);
            }
            this.b.fill(-2, 4, -19, 2, 4, -19, CHISELED);
            // die geflügelte Sonne
            BlockState[] wing = {DEEP_BLUE, BLUE, ORANGE, GOLD, ORANGE, BLUE, DEEP_BLUE};
            for (int i = 0; i < wing.length; i++) {
                this.b.set(i - 3, 6, -20, wing[i]);
            }
            this.b.set(-2, 5, -20, BLUE);
            this.b.set(2, 5, -20, BLUE);
            // zwei Feuerschalen vor dem Tor
            for (int x : new int[] {-3, 3}) {
                this.b.set(x, 0, -21, CHISELED);
                Kit.campfire(this.b, x, 1, -21, Blocks.CAMPFIRE, true);
            }
        }

        /** Die Allee: ein Weg aus Platten, zwei Paar Sphingen, die einander ansehen, ganz vorn zwei Obelisken. */
        private void avenue() {
            for (int z = -33; z <= -20; z++) {
                for (int x = -2; x <= 2; x++) {
                    this.b.set(x, -1, z, Math.abs(x) == 2 ? CUT : SMOOTH);
                }
            }
            for (int z : new int[] {-24, -29}) {
                this.sphinx(-6, z, 1);
                this.sphinx(6, z, -1);
            }
            // die Obelisken: ein gestufter Sockel, ein hoher Schaft mit Schriftzeichen, eine goldene Spitze
            for (int x : new int[] {-5, 5}) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        Zier.fuss(this.b, x + dx, -1, -32 + dz, 6, this.stein);
                        this.b.set(x + dx, 0, -32 + dz, SMOOTH);
                    }
                }
                Zier.ring(this.b, x - 1, -33, x + 1, -31, 1, Blocks.SMOOTH_SANDSTONE_STAIRS, Half.BOTTOM, null);
                for (int y = 1; y <= 9; y++) {
                    this.b.set(x, y, -32, y % 3 == 0 ? RED_CHISELED : y % 3 == 1 ? CHISELED : CUT);
                }
                this.b.set(x, 10, -32, GOLD);
            }
            // Palmen säumen den Weg
            Kit.palm(this.b, -10, 0, -27, Direction.WEST, 6);
            Kit.palm(this.b, 10, 0, -28, Direction.EAST, 7);
            Kit.palm(this.b, 9, 0, -33, Direction.SOUTH, 5);
            Kit.palm(this.b, -9, 0, -34, Direction.WEST, 7);
        }

        /** Eine Sphinx auf ihrem Sockel bei (cx, cz), den Kopf nach +x ({@code dir} 1) oder −x (−1). */
        private void sphinx(int cx, int cz, int dir) {
            for (int u = -3; u <= 3; u++) {
                for (int v = -1; v <= 1; v++) {
                    this.b.set(cx + u * dir, 0, cz + v, SMOOTH);
                }
            }
            for (int v = -1; v <= 1; v++) {
                for (int u = -3; u <= 0; u++) {
                    this.b.set(cx + u * dir, 1, cz + v, STONE);
                    if (u >= -2) {
                        this.b.set(cx + u * dir, 2, cz + v, STONE);
                    }
                }
            }
            // die Pranken
            for (int v : new int[] {-1, 1}) {
                this.b.set(cx + dir, 1, cz + v, SMOOTH);
                this.b.set(cx + 2 * dir, 1, cz + v, VillageBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
                this.b.set(cx + 3 * dir, 1, cz + v, VillageBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
            }
            this.b.set(cx + dir, 1, cz, STONE);
            this.b.set(cx + dir, 2, cz, STONE);
            // der Kopf mit dem Kopftuch
            for (int v = -1; v <= 1; v++) {
                for (int u = 0; u <= 1; u++) {
                    this.b.set(cx + u * dir, 3, cz + v, v == 0 ? CUT : DEEP_BLUE);
                    this.b.set(cx + u * dir, 4, cz + v, v == 0 ? CUT : SMOOTH);
                }
            }
            this.b.set(cx + dir, 3, cz, CHISELED);
            this.b.set(cx, 5, cz, VillageBuilder.slab(Blocks.CUT_SANDSTONE_SLAB, SlabType.BOTTOM));
            // der Schwanz liegt eingerollt am Sockel
            this.b.set(cx - 3 * dir, 1, cz + 1, VillageBuilder.slab(Blocks.SANDSTONE_SLAB, SlabType.BOTTOM));
        }

        // =================================================================================
        // Unter der Erde
        // =================================================================================

        /** Ein Raum: innen frei (x0..x1, z0..z1, von W bis {@code top}), der Boden aus {@code floor}. */
        private void room(int x0, int z0, int x1, int z1, int top, BlockState floor) {
            this.b.air(x0, W, z0, x1, top, z1);
            this.b.fill(x0, W - 1, z0, x1, W - 1, z1, floor);
        }

        /** Die Wände eines Raums (ein Ring außen herum) aus geschnittenem Sandstein, mit einem Fries aus Meißelsandstein. */
        private void walls(int x0, int z0, int x1, int z1, int top) {
            for (int y = W; y <= top; y++) {
                for (int x = x0 - 1; x <= x1 + 1; x++) {
                    this.wall(x, y, z0 - 1, x + y);
                    this.wall(x, y, z1 + 1, x + y);
                }
                for (int z = z0; z <= z1; z++) {
                    this.wall(x0 - 1, y, z, z + y);
                    this.wall(x1 + 1, y, z, z + y);
                }
            }
        }

        /** Nur die rohe Schale wird zur Wand (Tore, Pfeilwände, Gold und Durchgänge bleiben, wie sie sind). */
        private void wall(int x, int y, int z, int salt) {
            BlockState old = this.b.get(x, y, z);
            if (old.is(Blocks.SANDSTONE) || old.is(Blocks.SAND)) {
                BlockState state = y == W ? SMOOTH : y == W + 3 && Math.floorMod(salt, 3) == 0 ? CHISELED : CUT;
                this.b.set(x, y, z, state);
            }
        }

        /** Eine Feuerschale: ein Sockel aus Meißelsandstein, darauf ein Lagerfeuer. */
        private void brazier(int x, int z) {
            this.b.set(x, W, z, CHISELED);
            Kit.campfire(this.b, x, W + 1, z, Blocks.CAMPFIRE, true);
        }

        private BlockState torch(Direction facing) {
            return Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, facing);
        }

        /** Die Treppe vom Tor hinab (sieben Stufen nach Süden), unten der Bogen in die Vorhalle. */
        private void entrance() {
            for (int x = -1; x <= 1; x++) {
                for (int z = -19; z <= -15; z++) {
                    this.b.set(x, -1, z, SMOOTH);
                }
            }
            for (int i = 0; i < 7; i++) {
                int z = -14 + i;
                int walk = -1 - i;
                int top = Math.min(walk + 3, 1);
                for (int x = -1; x <= 1; x++) {
                    this.b.set(x, walk - 1, z, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, Direction.NORTH, Half.BOTTOM));
                    for (int y = walk; y <= top; y++) {
                        this.b.set(x, y, z, AIR);
                    }
                }
                for (int x : new int[] {-2, 2}) {
                    for (int y = walk - 1; y <= top + 1; y++) {
                        this.b.set(x, y, z, CUT);
                    }
                }
            }
            this.b.set(-1, -2, -11, this.torch(Direction.EAST));
            this.b.set(1, -2, -11, this.torch(Direction.WEST));
            // der Bogen in die Vorhalle
            this.b.air(-1, W, -7, 1, W + 3, -7);
            this.b.fill(-1, W - 1, -7, 1, W - 1, -7, SMOOTH);
        }

        /** Die Vorhalle: Säulen, Feuerschalen, Wandbilder; über dem Treppenbogen die drei Zeichen der Lösung. */
        private void vestibule() {
            int top = W + 5;
            this.room(-8, -6, 8, 2, top, SMOOTH);
            this.walls(-8, -6, 8, 2, top);
            // der Boden: ein Rand aus rotem Sandstein, in der Mitte eine Raute
            for (int x = -8; x <= 8; x++) {
                for (int z = -6; z <= 2; z++) {
                    if (Math.abs(x) == 7 && z >= -5 && z <= 1 || (z == -5 || z == 1) && Math.abs(x) <= 7 || Math.abs(x) + Math.abs(z + 2) == 2) {
                        this.b.set(x, W - 1, z, RED);
                    }
                }
            }
            this.b.set(0, W - 1, -2, RED_CHISELED);
            // die Decke mit Balken
            for (int x = -8; x <= 8; x++) {
                for (int z = -6; z <= 2; z++) {
                    this.b.set(x, top + 1, z, Math.floorMod(x, 4) == 0 || z == -2 ? CUT : SMOOTH);
                }
            }
            // vier Säulen
            for (int x : new int[] {-4, 4}) {
                for (int z : new int[] {-4, 0}) {
                    for (int y = W; y <= top; y++) {
                        this.b.set(x, y, z, y == W || y == top ? CHISELED : y == W + 3 ? ORANGE : CUT);
                    }
                }
            }
            // die Lösung über dem Treppenbogen, in Gold gefasst, darüber ein Fries
            for (int i = 0; i < 3; i++) {
                BlockPos p = HINTS[i];
                this.b.set(p.getX(), p.getY(), p.getZ(), TempleGear.SYMBOL_STONE.get().with(Direction.SOUTH, this.solution[i], this.solution[i], true));
            }
            this.b.set(-2, W + 4, -7, GOLD);
            this.b.set(2, W + 4, -7, GOLD);
            for (int x = -3; x <= 3; x++) {
                this.b.set(x, W + 5, -7, Math.abs(x) % 2 == 0 ? ORANGE : DEEP_BLUE);
            }
            // Wandbilder an der Südwand: Bänder aus Orange und Blau um Meißelsteine
            for (int x = -7; x <= 7; x++) {
                if (Math.abs(x) <= 1) {
                    continue;
                }
                this.b.set(x, W + 2, 3, Math.floorMod(x, 2) == 0 ? CHISELED : CUT);
                this.b.set(x, W + 3, 3, Math.floorMod(x, 3) == 0 ? BLUE : ORANGE);
            }
            this.b.set(0, W + 2, 3, RED_CHISELED);
            this.b.set(0, W + 3, 3, GOLD);
            // Feuerschalen in den Ecken
            this.brazier(-7, -5);
            this.brazier(7, -5);
            this.brazier(-7, 1);
            this.brazier(7, 1);
            // was ein Glückloser zurückließ, Sand in den Ecken, Spinnweben
            this.b.set(-7, W, -2, Blocks.SKELETON_SKULL.defaultBlockState());
            this.b.set(-6, W, -1, Blocks.BONE_BLOCK.defaultBlockState());
            this.b.set(8, W, -6, SAND);
            this.b.set(8, W, 2, SAND);
            this.b.set(7, W, 2, SAND);
            this.b.set(-8, top, -6, Blocks.COBWEB.defaultBlockState());
            this.b.set(8, top, 2, Blocks.COBWEB.defaultBlockState());
            // in den Gang nach Westen
            this.b.air(-9, W, -5, -9, W + 3, -3);
            this.b.fill(-9, W - 1, -5, -9, W - 1, -3, SMOOTH);
        }

        /**
         * Der lange Gang im Westen (drei breit, vier hoch: Pfeilgang, Grubengang, Absatz), zuerst der Pfeilgang: im Boden vier
         * Fallenplatten, in den Wänden acht Pfeilwände auf Brusthöhe.
         */
        private void dartGallery() {
            int top = W + 3;
            this.room(-12, -5, -10, 26, top, SMOOTH);
            this.walls(-12, -5, -10, 26, top);
            this.b.fill(-12, top + 1, -5, -10, top + 1, 26, CUT);
            for (int z = -1; z <= 9; z += 3) {
                this.b.set(-13, W + 1, z, TempleGear.DART_WALL.get().defaultBlockState().setValue(DartWallBlock.FACING, Direction.EAST));
            }
            for (int z = 0; z <= 9; z += 3) {
                this.b.set(-9, W + 1, z, TempleGear.DART_WALL.get().defaultBlockState().setValue(DartWallBlock.FACING, Direction.WEST));
            }
            // Meißelsteine zwischen den Pfeilwänden: so fallen sie nicht auf
            for (int z = -2; z <= 9; z++) {
                for (int x : new int[] {-13, -9}) {
                    if (!(this.b.get(x, W + 1, z).getBlock() instanceof DartWallBlock) && !this.b.get(x, W + 1, z).isAir()) {
                        this.b.set(x, W + 1, z, Math.floorMod(z, 2) == 0 ? CHISELED : CUT);
                    }
                }
            }
            for (int[] p : new int[][] {{-11, 1}, {-10, 4}, {-12, 6}, {-11, 9}}) {
                this.b.set(p[0], W - 1, p[1], TempleGear.TRAP_PLATE.get().defaultBlockState());
            }
            this.b.hangingLantern(-11, top, -3, Blocks.LANTERN);
            this.b.hangingLantern(-11, top, 6, Blocks.LANTERN);
            // der Bogen zum Grubengang
            for (int x : new int[] {-13, -9}) {
                for (int y = W; y <= top; y++) {
                    this.b.set(x, y, 10, CHISELED);
                }
            }
            this.b.fill(-12, top + 1, 10, -10, top + 1, 10, CHISELED);
        }

        /** Der Grubengang: Bröckelplatten über der Grube, ein Pfad aus glatten Platten, unten Tropfsteinspitzen und Gebeine. */
        private void pitCorridor() {
            int top = W + 3;
            for (int x = -12; x <= -10; x++) {
                for (int z = 11; z <= 21; z++) {
                    for (int y = W - 5; y <= W - 2; y++) {
                        this.b.set(x, y, z, AIR);
                    }
                    this.b.set(x, W - 6, z, STONE);
                    float n = this.b.noise(x, 7, z);
                    if (n < 0.62f) {
                        this.b.set(x, W - 5, z, Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(SpeleothemBlock.TIP_DIRECTION, Direction.UP)
                                .setValue(SpeleothemBlock.THICKNESS, SpeleothemThickness.TIP));
                    } else if (n < 0.72f) {
                        this.b.set(x, W - 5, z, Blocks.BONE_BLOCK.defaultBlockState());
                    } else if (n < 0.78f) {
                        this.b.set(x, W - 5, z, Blocks.SKELETON_SKULL.defaultBlockState());
                    }
                    this.b.set(x, W - 1, z, TempleGear.BRITTLE_TILE.get().defaultBlockState());
                }
            }
            for (int[] p : SAFE_PATH) {
                this.b.set(p[0], W - 1, p[1], SMOOTH);
            }
            // vorn rechts fehlt eine Platte: dort führt eine Leiter aus der Grube
            this.b.set(-10, W - 1, 11, AIR);
            this.b.ladder(-10, W - 5, W - 1, 11, Direction.SOUTH);
            this.b.hangingLantern(-11, top, 16, Blocks.LANTERN);
            // der Absatz am Ende
            this.brazier(-12, 26);
        }

        /** Die Pendelhalle: ein Steg über zwei Abgründen, quer darüber vier Pendelbeile; Leitern führen aus der Tiefe. */
        private void pendulumHall() {
            int top = W + 5;
            this.room(-8, 20, 6, 28, top, SMOOTH);
            this.walls(-8, 20, 6, 28, top);
            for (int x = -8; x <= 6; x++) {
                for (int z = 20; z <= 28; z++) {
                    this.b.set(x, top + 1, z, (z == 21 || z == 27) && Math.floorMod(x, 3) == 0 ? CHISELED : CUT);
                }
            }
            for (int x = -8; x <= 6; x++) {
                for (int z = 20; z <= 28; z++) {
                    boolean walk = z >= 23 && z <= 25;
                    if (!walk) {
                        for (int y = W - 6; y <= W - 1; y++) {
                            this.b.set(x, y, z, AIR);
                        }
                        this.b.set(x, W - 7, z, SAND);
                    } else {
                        this.b.set(x, W - 1, z, z == 24 ? SMOOTH : CUT);
                    }
                }
            }
            // der Durchgang vom Gang im Westen
            this.b.air(-9, W, 23, -9, W + 3, 25);
            this.b.fill(-9, W - 1, 23, -9, W - 1, 25, SMOOTH);
            for (int x : PENDULUMS) {
                this.b.set(x, top + 1, 24, TempleGear.PENDULUM.get().defaultBlockState().setValue(PendulumBlock.AXIS, Direction.Axis.Z)
                        .setValue(PendulumBlock.LENGTH, 5));
            }
            this.b.ladder(-8, W - 6, W - 1, 22, Direction.EAST);
            this.b.ladder(-8, W - 6, W - 1, 26, Direction.EAST);
            this.b.hangingLantern(-6, top, 21, Blocks.LANTERN);
            this.b.hangingLantern(2, top, 27, Blocks.LANTERN);
            this.b.hangingLantern(-1, top, 21, Blocks.LANTERN);
            // der Durchgang nach Osten in den Vorraum
            this.b.air(7, W, 23, 7, W + 3, 25);
            this.b.fill(7, W - 1, 23, 7, W - 1, 25, SMOOTH);
        }

        /** Der Vorraum: die Rätseltür im Osten, an der Nordwand die drei drehbaren Symbolsteine unter einer goldenen Sonne. */
        private void antechamber() {
            int top = W + 4;
            this.room(8, 20, 12, 28, top, SMOOTH);
            this.walls(8, 20, 12, 28, top);
            this.b.fill(8, top + 1, 20, 12, top + 1, 28, CUT);
            this.b.fill(10, W - 1, 21, 10, W - 1, 27, RED);
            Glyph[] start = {this.solution[2], this.solution[0], this.solution[1]};
            for (int i = 0; i < 3; i++) {
                BlockPos p = STONES[i];
                Glyph shown = start[i] == this.solution[i] ? start[i].next() : start[i];
                this.b.set(p.getX(), p.getY(), p.getZ(), TempleGear.SYMBOL_STONE.get().with(Direction.SOUTH, shown, this.solution[i], false));
            }
            this.b.set(8, W + 1, 19, GOLD);
            this.b.set(12, W + 1, 19, GOLD);
            this.b.set(10, W + 3, 19, GOLD);
            this.b.set(9, W + 3, 19, ORANGE);
            this.b.set(11, W + 3, 19, ORANGE);
            this.door(13, 24, Direction.WEST, TempleDoorBlock.Lock.PUZZLE);
            this.brazier(8, 28);
            this.brazier(12, 28);
        }

        /** Ein Tempeltor (drei breit, vier hoch), das Mittelstück unten bei (x, W, z), die Vorderseite nach {@code facing}. */
        private void door(int x, int z, Direction facing, TempleDoorBlock.Lock lock) {
            Direction left = facing.getClockWise();
            for (int column = 0; column < TempleDoorBlock.COLUMNS; column++) {
                int dx = left.getStepX() * (1 - column);
                int dz = left.getStepZ() * (1 - column);
                for (int row = 0; row < TempleDoorBlock.ROWS; row++) {
                    this.b.set(x + dx, W + row, z + dz, TempleGear.TEMPLE_DOOR.get().piece(facing, column, row, lock));
                }
            }
        }

        /**
         * Die Schatzkammer: im Westen eine freie Bahn (dort rollt der Felsen), im Osten der Altar mit dem Idol zwischen vier Säulen, Truhen,
         * Krüge, Gold und ein Wandbild der Sonne; in der Südwand die Nische mit der Felsenfalle, in der Nordwand der Fluchtgang.
         */
        private void treasury() {
            int top = W + 5;
            this.room(14, 16, 24, 30, top, SMOOTH);
            this.walls(14, 16, 24, 30, top);
            for (int x = 14; x <= 24; x++) {
                for (int z = 16; z <= 30; z++) {
                    this.b.set(x, top + 1, z, Math.floorMod(x - 14, 5) == 0 || Math.floorMod(z - 16, 5) == 0 ? CUT : SMOOTH);
                    if (x >= 18 && (x == 18 || x == 24 || z == 16 || z == 30)) {
                        this.b.set(x, W - 1, z, RED);
                    }
                }
            }
            // die Bahn des Felsens: ein Streifen aus geschnittenem Sandstein
            for (int z = 16; z <= 30; z++) {
                this.b.set(15, W - 1, z, CUT);
            }
            // der Altar
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    this.b.set(IDOL.getX() + dx, W, IDOL.getZ() + dz, VillageBuilder.slab(Blocks.CUT_RED_SANDSTONE_SLAB, SlabType.BOTTOM));
                }
            }
            this.b.set(IDOL.getX(), W, IDOL.getZ(), RED_CHISELED);
            this.b.set(IDOL.getX(), W + 1, IDOL.getZ(), TempleGear.GOLDEN_IDOL.get().defaultBlockState().setValue(IdolBlock.FACING, Direction.WEST)
                    .setValue(IdolBlock.ARMED, true));
            // vier Säulen
            for (int x : new int[] {18, 23}) {
                for (int z : new int[] {18, 28}) {
                    for (int y = W; y <= top; y++) {
                        this.b.set(x, y, z, y == W || y == top ? CHISELED : y == W + 3 ? ORANGE : CUT);
                    }
                }
            }
            // das Wandbild: die Sonne über dem Altar – eine goldene Scheibe, ringsum acht Strahlen
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -2; dy <= 2; dy++) {
                    boolean disk = Math.abs(dz) <= 1 && Math.abs(dy) <= 1;
                    boolean ray = (Math.abs(dz) == 2 || Math.abs(dy) == 2) && (dz == 0 || dy == 0 || Math.abs(dz) == Math.abs(dy));
                    if (disk || ray) {
                        this.b.set(25, W + 3 + dy, 23 + dz, disk ? GOLD : ORANGE);
                    }
                }
            }
            // Truhen, Krüge, Gold
            Kit.chest(this.b, 24, W, 17, Direction.WEST, ModLootTables.SITE_TRAP_TEMPLE);
            Kit.chest(this.b, 24, W, 29, Direction.WEST, ModLootTables.SITE_TRAP_TEMPLE);
            Kit.chest(this.b, 21, W, 30, Direction.NORTH, ModLootTables.SITE_TRAP_TEMPLE);
            this.b.set(24, W, 22, GOLD);
            this.b.set(24, W, 24, GOLD);
            for (int[] p : new int[][] {{24, 19}, {24, 20}, {24, 26}, {24, 27}, {19, 30}, {18, 16}, {21, 16}}) {
                this.b.set(p[0], W, p[1], Kit.s(Blocks.DECORATED_POT));
            }
            this.brazier(22, 16);
            this.brazier(23, 30);
            this.b.hangingLantern(20, top, 20, Blocks.LANTERN);
            this.b.hangingLantern(20, top, 26, Blocks.LANTERN);
            // die Rätseltür in der Westwand (vom Vorraum aus gesetzt) – hier nur der Boden davor
            // die Nische in der Südwand: hinter einem Tor die Felsenfalle
            this.b.air(14, W, 32, 16, W + 3, 34);
            this.b.fill(14, W - 1, 32, 16, W - 1, 34, CUT);
            this.door(NICHE_DOOR.getX(), NICHE_DOOR.getZ(), Direction.NORTH, TempleDoorBlock.Lock.EXIT);
            this.b.set(BOULDER_TRAP.getX(), BOULDER_TRAP.getY(), BOULDER_TRAP.getZ(),
                    TempleGear.BOULDER_TRAP.get().defaultBlockState().setValue(BoulderTrapBlock.FACING, Direction.NORTH));
            // die Öffnung des Fluchtgangs in der Nordwand
            this.b.air(14, W, 15, 16, W + 3, 15);
            this.b.fill(14, W - 1, 15, 16, W - 1, 15, SMOOTH);
        }

        /** Der Fluchtgang nach Norden, an seinem Ende das Fluchttor und die Treppe hinauf ins Freie. */
        private void escape() {
            int top = W + 3;
            this.room(14, -12, 16, 14, top, SMOOTH);
            this.walls(14, -12, 16, 14, top);
            for (int z = -12; z <= 14; z++) {
                this.b.set(15, W - 1, z, CUT);
                // Fackeln hoch an der Wand, über dem Felsen (er rollt unter ihnen hindurch)
                if (Math.floorMod(z, 7) == 0) {
                    this.b.set(13, W + 3, z, CHISELED);
                    this.b.set(14, W + 3, z, this.torch(Direction.EAST));
                }
            }
            this.door(EXIT_DOOR.getX(), EXIT_DOOR.getZ(), Direction.SOUTH, TempleDoorBlock.Lock.EXIT);
            // die Treppe hinauf (sieben Stufen nach Norden), oben offen
            for (int i = 0; i < 7; i++) {
                int z = -14 - i;
                int walk = W + 1 + i;
                // unten ein Gang unter der Erde, oben (wo die Decke über den Sand ragte) offen
                int head = walk >= -3 ? 3 : walk + 3;
                for (int x = 14; x <= 16; x++) {
                    this.b.set(x, walk - 1, z, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, Direction.NORTH, Half.BOTTOM));
                    for (int y = walk; y <= head; y++) {
                        this.b.set(x, y, z, AIR);
                    }
                }
                for (int x : new int[] {13, 17}) {
                    for (int y = walk - 1; y <= Math.min(walk + 4, 0); y++) {
                        this.b.set(x, y, z, CUT);
                    }
                }
            }
            for (int x = 14; x <= 16; x++) {
                this.b.set(x, -1, -21, SMOOTH);
                this.b.set(x, -1, -22, SMOOTH);
                for (int y = 0; y <= 3; y++) {
                    this.b.set(x, y, -21, AIR);
                    this.b.set(x, y, -22, AIR);
                }
            }
            // ein Sturz über dem Abgang und eine niedrige Mauer ringsum
            for (int x = 13; x <= 17; x++) {
                this.b.set(x, 0, -17, CHISELED);
            }
            for (int z = -22; z <= -17; z++) {
                this.b.set(13, 0, z, CUT);
                this.b.set(17, 0, z, CUT);
            }
        }

        /** Sanddünen an der Ost- und Südseite, bis auf die zweite Stufe; Sand auch auf den Stufen. */
        private void dunes() {
            for (int x = -24; x <= 28; x++) {
                for (int z = -16; z <= 30; z++) {
                    if (x >= 11 && x <= 19 && z <= -14) {
                        continue;
                    }
                    double east = x - 15.5;
                    double south = z - 15.5;
                    double d = Math.max(east, south);
                    if (d < 0.0 || d > 12.0) {
                        continue;
                    }
                    // sanfte Rücken statt einzelner Säulen: das Rauschen ändert sich nur langsam
                    int h = (int) Math.round(5.0 - d * 0.44 + (Kit.smooth(this.b, x, z, 6.0, 33) - 0.5) * 4.6);
                    for (int y = 0; y < h; y++) {
                        if (this.b.get(x, y, z).isAir()) {
                            this.b.set(x, y, z, SAND);
                        }
                    }
                }
            }
            // ein wenig Sand auf den Stufen (nur auf festem Grund)
            for (int t = 0; t < 3; t++) {
                int h = 15 - 3 * t;
                int y = 3 * t + 3;
                for (int x = -h; x <= h; x++) {
                    for (int z = -h; z <= h; z++) {
                        boolean terrace = Math.max(Math.abs(x), Math.abs(z)) > h - 3;
                        if (terrace && (x > 4 || z > 4) && this.b.chance(x, y, z, 0.35f) && this.b.get(x, y, z).isAir()
                                && !this.b.get(x, y - 1, z).isAir()) {
                            this.b.set(x, y, z, SAND);
                        }
                    }
                }
            }
        }
    }
}
