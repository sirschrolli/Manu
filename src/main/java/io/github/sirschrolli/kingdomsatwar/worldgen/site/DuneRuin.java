package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.TempleGear;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Dünenruine (seit 3.3.8): was die alten Königreiche in der Wüste zurückließen – eine von vier Bauweisen auf einem ebenen
 * Platz im Sand:
 *
 * <ul>
 *   <li><b>Säulenhalle:</b> ein Sockel mit Stufen, zwei Reihen schlanker Säulen (manche gestürzt, ihre Trommeln liegen daneben,
 *       über zweien noch der Balken), hinten der Altar mit Kerzen und eine Stele mit farbigen Bändern;</li>
 *   <li><b>Gehöft:</b> eine bröckelnde Hofmauer mit Tor, hinten zwei Kammern (eine noch halb gedeckt, in der anderen die kalte
 *       Feuerstelle), im Hof eine Palme und ein Brunnen unter einem Gitter, tief unten Wasser;</li>
 *   <li><b>Obelisk:</b> ein Pylontor mit der geflügelten Sonne, halb eingestürzt, davor zwei Sphingen am Prozessionsweg, dahinter
 *       der Obelisk mit goldener Spitze und ein kleiner Schrein;</li>
 *   <li><b>Zisterne:</b> ein Ring aus Mauerresten und Säulen um ein überdachtes Brunnengitter; eine Treppe führt hinab in die
 *       gewölbte, trockene Zisterne.</li>
 * </ul>
 *
 * Mal liegt die Ruine frei, mal deckt sie eine Düne aus {@link TempleGear#DRIFT_SAND Flugsand} zu, aus der nur die höchsten Steine
 * ragen – die Spitze des Obelisken, die Wedel der Palme, ein Säulenkopf. Nach jedem Sandsturm wandern die Dünen
 * ({@link io.github.sirschrolli.kingdomsatwar.world.sandstorm.DuneShift}): Andere Ruinen liegen frei, andere verschwinden.
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste freie Block über dem Sand des Platzes (Boden y = -1), die Ruine liegt um die Mitte.
 */
public final class DuneRuin {
    public static final int HALL = 0;
    public static final int FARMSTEAD = 1;
    public static final int OBELISK = 2;
    public static final int CISTERN = 3;
    public static final int VARIANTS = 4;

    /** Halbmesser des ebenen Platzes. */
    static final double PAD = 10.5;
    /** Halbe Kantenlänge des Bereichs, über den eine Düne wehen kann. */
    public static final int REACH = 16;
    /** Die höchste Höhe der Ruine (die Spitze des Obelisken). */
    static final int TOP = 11;

    // die Düne: der Kamm etwas hinter der Mitte (in Windrichtung), auf der Luvseite sanft, auf der Leeseite steil
    private static final double HEIGHT = 7.2;
    private static final double CREST = 2.5;
    private static final double WINDWARD = 14.0;
    private static final double LEEWARD = 6.0;
    private static final double FLANK = 13.5;
    private static final double HORNS = 5.0;
    /** So viele Flugsandblöcke dicht um die Mitte heißen: zugedeckt. */
    private static final int COVERED = 30;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState SAND = Blocks.SAND.defaultBlockState();
    private static final BlockState STONE = Blocks.SANDSTONE.defaultBlockState();
    private static final BlockState CUT = Blocks.CUT_SANDSTONE.defaultBlockState();
    private static final BlockState SMOOTH = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
    private static final BlockState CHISELED = Blocks.CHISELED_SANDSTONE.defaultBlockState();
    private static final BlockState WALL = Blocks.SANDSTONE_WALL.defaultBlockState();
    private static final BlockState ORANGE = Blocks.DYED_TERRACOTTA.pick(DyeColor.ORANGE).defaultBlockState();
    /** Blau wie Fayence: glasierte Keramik (das hellblaue Terrakotta wäre graulila). */
    private static final BlockState BLUE = Blocks.GLAZED_TERRACOTTA.pick(DyeColor.LIGHT_BLUE).defaultBlockState();
    private static final BlockState YELLOW = Blocks.DYED_TERRACOTTA.pick(DyeColor.YELLOW).defaultBlockState();
    private static final BlockState SMOOTH_SLAB = VillageBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM);
    private static final BlockState SLAB = VillageBuilder.slab(Blocks.SANDSTONE_SLAB, SlabType.BOTTOM);

    private DuneRuin() {}

    // =====================================================================================
    // Planen
    // =====================================================================================

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 13, 4);
        if (origin == null) {
            return Optional.empty();
        }
        int variant = (int) Math.floorMod(seed >>> 17, (long) VARIANTS);
        boolean covered = ((seed >>> 29) & 1L) == 0L;
        return Kit.stub(piece(origin, Kit.rotation(seed), seed, variant, covered));
    }

    /** Eine Dünenruine der Bauweise {@code variant}, frei oder zugedeckt. */
    public static SitePiece piece(BlockPos origin, Rotation rotation, long seed, int variant, boolean covered) {
        return new SitePiece(SiteKind.DUNE_RUIN, 0, origin, rotation, seed, new int[] {Math.floorMod(variant, VARIANTS), covered ? 1 : 0},
                SitePiece.box(origin, rotation, -REACH - 1, -12, -REACH - 1, REACH + 1, TOP + 3, REACH + 1));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        Kit.pad(b, PAD, SAND, STONE, 12);
        Ruin ruin = new Ruin(b);
        switch (piece.data(0)) {
            case FARMSTEAD -> ruin.farmstead();
            case OBELISK -> ruin.obelisk();
            case CISTERN -> ruin.cistern();
            default -> ruin.hall();
        }
        drifts(b);
        relics(b);
        decorate(b);
        if (piece.data(1) != 0) {
            cover(b, ((piece.seed() >>> 33) & 0xFFFFL) / 65536.0 * Math.PI * 2.0);
        }
    }

    /** Die Bauweise einer Ruine. */
    public static int variant(SitePiece piece) {
        return piece.data(0);
    }

    // =====================================================================================
    // Die wandernde Düne
    // =====================================================================================

    /**
     * Weht eine Düne über die Ruine: Flugsand füllt Luft (und Pflanzen) von unten nach oben bis zur Höhe der Düne – ein Kamm etwas
     * in Windrichtung hinter der Mitte, davor ein langer, sanfter Hang (Luv), dahinter ein steiler (Lee). Nichts schwebt: Über dem
     * Platz deckt die unterste Lage auch Öffnungen zu (den Treppenschacht der Zisterne, das Brunnengitter), darüber liegt jeder Block
     * auf einem anderen; außerhalb des Platzes folgt die Düne dem Gelände. Was höher ist als die Düne, ragt heraus.
     *
     * @param wind die Richtung, in die der Wind bläst (Bogenmaß, in eigenen Koordinaten: 0 = +x, π/2 = +z)
     * @return wie viele Blöcke Flugsand gesetzt wurden
     */
    public static int cover(VillageBuilder b, double wind) {
        BlockState drift = TempleGear.DRIFT_SAND.get().defaultBlockState();
        double ux = Math.cos(wind);
        double uz = Math.sin(wind);
        int placed = 0;
        for (int x = -REACH; x <= REACH; x++) {
            for (int z = -REACH; z <= REACH; z++) {
                int top = duneTop(b, x, z, ux, uz);
                if (top < -1) {
                    continue;
                }
                boolean pad = x * x + z * z <= PAD * PAD;
                for (int y = pad ? -1 : -4; y <= top; y++) {
                    BlockState here = b.get(x, y, z);
                    if (!buries(here)) {
                        continue;
                    }
                    if (here.is(Blocks.CACTUS) || here.is(Blocks.CACTUS_FLOWER)) {
                        // ein Kaktus, den die Düne halb verschluckt, stünde später ohne Fuß da: Er geht ganz unter
                        for (int k = y + 1; b.get(x, k, z).is(Blocks.CACTUS) || b.get(x, k, z).is(Blocks.CACTUS_FLOWER); k++) {
                            b.set(x, k, z, AIR);
                        }
                    }
                    BlockState below = b.get(x, y - 1, z);
                    boolean held = !below.isAir() && below.getFluidState().isEmpty();
                    if (!held && !(pad && y == -1)) {
                        continue;
                    }
                    // ohne den Anstoß beim Setzen (wie bei der Weltgenerierung): Sonst rieselte die unterste Lage über einer Öffnung
                    // gleich hinab – und die Düne darüber hinterher; so liegt sie, bis jemand an ihr gräbt
                    BlockPos at = b.world(x, y, z);
                    if (b.inside(at)) {
                        b.level.setBlock(at, drift, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);
                    }
                    placed++;
                }
            }
        }
        return placed;
    }

    /**
     * Die höchste Lage der Düne über der Stelle (eigene Koordinaten), oder weniger als -1: dort keine Düne. Eine Sicheldüne: Der Kamm
     * biegt sich an den Flanken mit dem Wind nach hinten (die Hörner), die Ränder sind verweht (die Lage verzieht sich ein wenig, sonst
     * wären die Stufen Ellipsen wie mit dem Zirkel gezogen), und die Höhe wogt.
     */
    private static int duneTop(VillageBuilder b, int x, int z, double ux, double uz) {
        double wx = x + (Kit.smooth(b, x, z, 6.0, 41) - 0.5) * 6.0;
        double wz = z + (Kit.smooth(b, x, z, 6.0, 43) - 0.5) * 6.0;
        double u = wx * ux + wz * uz;
        double v = -wx * uz + wz * ux;
        double crest = CREST + HORNS * sq(v / FLANK);
        double f = u <= crest ? 1.0 - sq((crest - u) / WINDWARD) : 1.0 - Math.pow((u - crest) / LEEWARD, 1.6);
        double g = 1.0 - sq(v / FLANK);
        if (f <= 0.0 || g <= 0.0) {
            return -9;
        }
        double h = HEIGHT * f * Math.pow(g, 0.7) + (Kit.smooth(b, x, z, 4.0, 31) - 0.5) * 2.0 + (Kit.smooth(b, x, z, 9.0, 37) - 0.5) * 1.8;
        return (int) Math.round(h) - 1;
    }

    /** Darf hier Flugsand hin? In Luft, über Pflanzen und Kakteen – nicht in Wasser, nicht in Mauern. */
    private static boolean buries(BlockState state) {
        return state.isAir() || state.is(Blocks.CACTUS) || state.is(Blocks.CACTUS_FLOWER) || state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    private static double sq(double v) {
        return v * v;
    }

    /**
     * Trägt die Düne fort: aller Flugsand im Bereich der Ruine verschwindet (der gewöhnliche Sand der Wehen in den Winkeln bleibt), und
     * auf dem freien Sand wachsen wieder ein paar verdorrte Büsche.
     *
     * @return wie viele Blöcke Flugsand fortgetragen wurden
     */
    public static int uncover(VillageBuilder b) {
        int removed = 0;
        for (int x = -REACH - 1; x <= REACH + 1; x++) {
            for (int z = -REACH - 1; z <= REACH + 1; z++) {
                for (int y = -6; y <= TOP + 3; y++) {
                    if (b.get(x, y, z).is(TempleGear.DRIFT_SAND.get())) {
                        b.set(x, y, z, AIR);
                        removed++;
                    }
                }
            }
        }
        decorate(b);
        return removed;
    }

    /** Liegt die Ruine unter einer Düne? (Viel Flugsand dicht um die Mitte.) */
    public static boolean covered(VillageBuilder b) {
        int drift = 0;
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                for (int y = 0; y <= 3; y++) {
                    if (b.get(x, y, z).is(TempleGear.DRIFT_SAND.get())) {
                        drift++;
                    }
                }
            }
        }
        return drift >= COVERED;
    }

    // =====================================================================================
    // Sand und Büsche
    // =====================================================================================

    /**
     * Sandwehen: In den Winkeln der Ruine, an Mauern und Säulen, liegt Sand – gewöhnlicher Sand, den kein Sturm fortträgt (darum
     * sieht die Ruine auch frei nie wie neu aus).
     */
    static void drifts(VillageBuilder b) {
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                if (x * x + z * z > 96) {
                    continue;
                }
                double n = Kit.smooth(b, x, z, 3.0, 61);
                if (n < 0.62) {
                    continue;
                }
                int y = floorAt(b, x, z);
                if (y == Integer.MIN_VALUE) {
                    continue;
                }
                boolean lean = false;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    lean |= VillageBuilder.isSolidGround(b.get(x + d.getStepX(), y, z + d.getStepZ()));
                }
                if (!lean && n < 0.74) {
                    continue;
                }
                int layers = n > 0.8 && lean ? 2 : 1;
                for (int k = 0; k < layers && b.get(x, y + k, z).isAir(); k++) {
                    b.set(x, y + k, z, SAND);
                }
            }
        }
    }

    /** So viele Stellen im Sand des Platzes bergen etwas (seit 3.3.9). */
    public static final int RELICS = 3;

    /**
     * Seit 3.3.9: An {@value #RELICS} Stellen im Sand des Platzes liegt etwas – verdächtiger Sand, mit dem Pinsel freizulegen (Knochen,
     * Goldkrümel, eine alte Münze, eine Tontafel, selten ein Bruchstück der Krone der alten Könige). Die Stellen liegen auseinander,
     * wo der Sand frei liegt (nicht unter Mauern).
     */
    static void relics(VillageBuilder b) {
        BlockState suspicious = Blocks.SUSPICIOUS_SAND.defaultBlockState();
        java.util.List<int[]> picked = new java.util.ArrayList<>();
        for (int round = 0; round < RELICS; round++) {
            int[] best = null;
            double score = -1.0;
            for (int x = -9; x <= 9; x++) {
                for (int z = -9; z <= 9; z++) {
                    if (x * x + z * z > 81 || !b.get(x, -1, z).is(Blocks.SAND)) {
                        continue;
                    }
                    BlockState above = b.get(x, 0, z);
                    if (!above.isAir() && !above.is(Blocks.SAND) && !above.canBeReplaced()) {
                        continue;
                    }
                    boolean near = false;
                    for (int[] p : picked) {
                        near |= Math.abs(p[0] - x) + Math.abs(p[1] - z) < 6;
                    }
                    double n = b.noise(x, 77, z);
                    if (!near && n > score) {
                        score = n;
                        best = new int[] {x, z};
                    }
                }
            }
            if (best == null) {
                return;
            }
            picked.add(best);
            Kit.brushable(b, best[0], -1, best[1], suspicious, ModLootTables.DUNE_RUIN_ARCHAEOLOGY);
        }
    }

    /** Der erste freie Platz über festem Boden zwischen y = -1 und 3 (oder MIN_VALUE: kein fester Boden, etwa über einem Schacht). */
    private static int floorAt(VillageBuilder b, int x, int z) {
        for (int y = 3; y >= -1; y--) {
            BlockState state = b.get(x, y, z);
            if (state.isAir()) {
                continue;
            }
            return VillageBuilder.isSolidGround(state) && y < 3 ? y + 1 : Integer.MIN_VALUE;
        }
        return Integer.MIN_VALUE;
    }

    /** Verdorrte Büsche und trockenes Gras auf dem Sand des Platzes, selten ein Kaktus am Rand. */
    static void decorate(VillageBuilder b) {
        for (int x = -12; x <= 12; x++) {
            for (int z = -12; z <= 12; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > 12.5 || !b.get(x, 0, z).isAir() || !b.get(x, -1, z).is(Blocks.SAND)) {
                    continue;
                }
                float n = b.noise(x, 77, z);
                if (n < 0.028f) {
                    b.set(x, 0, z, Blocks.DEAD_BUSH.defaultBlockState());
                } else if (n < 0.07f) {
                    b.set(x, 0, z, Blocks.SHORT_DRY_GRASS.defaultBlockState());
                } else if (n < 0.085f) {
                    b.set(x, 0, z, Blocks.TALL_DRY_GRASS.defaultBlockState());
                } else if (n > 0.992f && d > 8.5 && free(b, x, z, 3)) {
                    int h = 2 + (int) (b.noise(x, 78, z) * 2.0f);
                    for (int y = 0; y < h; y++) {
                        b.set(x, y, z, Blocks.CACTUS.defaultBlockState());
                    }
                }
            }
        }
    }

    /** Ringsum nichts (ein Kaktus verträgt keine Nachbarn). */
    private static boolean free(VillageBuilder b, int x, int z, int h) {
        for (int y = 0; y < h; y++) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (!b.get(x + d.getStepX(), y, z + d.getStepZ()).isAir()) {
                    return false;
                }
            }
        }
        return true;
    }

    // =====================================================================================
    // Die Ruinen
    // =====================================================================================

    private static final class Ruin {
        /** Eine Säule in voller Höhe: Fuß, vier Trommeln, Kapitell (y = 1 bis 6 auf dem Sockel). */
        private static final int FULL = 6;

        private final VillageBuilder b;

        Ruin(VillageBuilder b) {
            this.b = b;
        }

        // ---------------------------------------------------------------- Säulenhalle

        /** Die Säulenhalle: ein Sockel mit Stufen, zwei Reihen Säulen (manche gestürzt), hinten Altar und Stele. */
        void hall() {
            // der Sockel: geglätteter Sandstein, gefasst mit geschnittenem; hier und da ist ein Kantenstein ausgebrochen
            for (int x = -6; x <= 6; x++) {
                for (int z = -7; z <= 7; z++) {
                    boolean edge = Math.abs(x) == 6 || Math.abs(z) == 7;
                    if (edge && Math.abs(x) + Math.abs(z) > 4 && this.b.chance(x, 0, z, 0.12f)) {
                        continue;
                    }
                    this.b.set(x, 0, z, edge ? CUT : SMOOTH);
                }
            }
            // vorn (Norden) die Freitreppe
            for (int x = -2; x <= 2; x++) {
                this.b.set(x, 0, -8, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, Direction.SOUTH, Half.BOTTOM));
            }
            // die beiden Säulenreihen: was steht, was fiel, darüber Balken, wo zwei Nachbarn noch stehen
            int[] zs = {-6, -3, 0, 3, 6};
            for (int side : new int[] {-5, 5}) {
                int[] height = new int[zs.length];
                boolean pair = false;
                for (int i = 0; i < zs.length; i++) {
                    height[i] = this.b.noise(side, 40 + i, 3) < 0.45f ? FULL : 1 + (int) (this.b.noise(side, 50 + i, 5) * 4.0f);
                    pair |= i > 0 && height[i] == FULL && height[i - 1] == FULL;
                }
                if (!pair) {
                    int i = side < 0 ? 1 : 2;
                    height[i] = FULL;
                    height[i + 1] = FULL;
                }
                for (int i = 0; i < zs.length; i++) {
                    this.column(side, 1, zs[i], height[i]);
                    if (height[i] < FULL - 1) {
                        this.fallen(side, zs[i], Integer.signum(side), FULL - height[i] - 1);
                    }
                }
                for (int i = 0; i + 1 < zs.length; i++) {
                    if (height[i] == FULL && height[i + 1] == FULL && this.b.noise(side, 60 + i, 7) < 0.85f) {
                        for (int z = zs[i]; z <= zs[i + 1]; z++) {
                            this.b.set(side, FULL + 1, z, SMOOTH);
                        }
                    }
                }
            }
            // hinten (Süden): eine Stufe, der Altar mit Kerzen, daneben die Truhe, dahinter die Stele mit farbigen Bändern
            for (int x = -2; x <= 2; x++) {
                for (int z = 4; z <= 6; z++) {
                    this.b.set(x, 1, z, SMOOTH_SLAB);
                }
            }
            this.b.set(0, 1, 5, CHISELED);
            this.b.set(-1, 1, 5, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.EAST, Half.BOTTOM));
            this.b.set(1, 1, 5, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.WEST, Half.BOTTOM));
            Kit.candles(this.b, 0, 2, 5, Blocks.CANDLE, 3, false);
            Kit.chest(this.b, 2, 1, 5, Direction.NORTH, ModLootTables.SITE_DUNE_RUIN);
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, 1, 7, CUT);
                this.b.set(x, 2, 7, x == 0 ? BLUE : CUT);
                this.b.set(x, 3, 7, x == 0 ? CHISELED : ORANGE);
                this.b.set(x, 4, 7, x == 0 ? SMOOTH : SMOOTH_SLAB);
            }
            this.b.set(0, 5, 7, YELLOW);
            // Krüge, ein Schädel, ein Knochen
            this.pot(-2, 1, 5);
            this.pot(-4, 1, -5);
            this.pot(4, 1, -1);
            this.skull(-3, 1, 2);
            this.bone(3, 1, -4, Direction.Axis.X);
        }

        /** Eine Säule auf dem Boden bei {@code y0}: Fuß, Trommeln (schlanke Mauerstücke), oben – wenn sie ganz steht – das Kapitell. */
        private void column(int x, int y0, int z, int height) {
            this.b.set(x, y0, z, CUT);
            int shaft = Math.min(height, FULL) - 1;
            for (int y = 1; y <= shaft; y++) {
                this.b.set(x, y0 + y, z, y == FULL - 1 ? CHISELED : WALL);
            }
        }

        /** Was von einer Säule fiel: Trommeln in einer Reihe nach außen, am Ende das Kapitell (auf dem Sockel oder im Sand). */
        private void fallen(int x, int z, int dir, int length) {
            int n = Math.max(2, length);
            for (int k = 1; k <= n; k++) {
                int fx = x + dir * k;
                int y = VillageBuilder.isSolidGround(this.b.get(fx, 0, z)) ? 1 : 0;
                this.b.set(fx, y, z, k == n ? CHISELED : SMOOTH);
            }
        }

        // ---------------------------------------------------------------- Gehöft

        /** Das Gehöft: Hofmauer mit Tor, hinten zwei Kammern (eine halb gedeckt), im Hof eine Palme und ein Brunnen unter einem Gitter. */
        void farmstead() {
            int x0 = -7;
            int x1 = 7;
            int z0 = -6;
            int z1 = 6;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean outer = x == x0 || x == x1 || z == z0 || z == z1;
                    boolean inner = z == 1 || x == 0 && z > 1;
                    if (!outer && !inner || z == z0 && Math.abs(x) <= 1) {
                        continue;
                    }
                    boolean doorway = z == 1 && Math.abs(x) == 4;
                    int height = outer && z < 1 ? 3 : 4;
                    for (int y = doorway ? 2 : 0; y < height; y++) {
                        this.b.set(x, y, z, this.b.noise(x * 3, y, z * 3) < 0.55f ? STONE : CUT);
                    }
                }
            }
            // die Mauern bröckeln oben
            Kit.crumble(this.b, x0, z0, x1, z1, 1, 3, 0.5f);
            // die Torpfeiler
            for (int x : new int[] {-2, 2}) {
                for (int y = 0; y <= 3; y++) {
                    this.b.set(x, y, z0, CUT);
                }
                this.b.set(x, 4, z0, CHISELED);
            }
            // die Kammern: Boden aus Platten (ausgetreten, hier und da Sand), die westliche noch halb gedeckt
            for (int x = x0 + 1; x <= x1 - 1; x++) {
                for (int z = 2; z <= z1 - 1; z++) {
                    if (x != 0 && !this.b.chance(x, -1, z, 0.25f)) {
                        this.b.set(x, -1, z, SMOOTH);
                    }
                }
            }
            for (int x = -6; x <= -1; x++) {
                for (int z = 2; z <= 5; z++) {
                    boolean collapsed = x <= -5 && z >= 4 || this.b.chance(x, 4, z, 0.22f);
                    if (!collapsed) {
                        this.b.set(x, 4, z, SMOOTH_SLAB);
                    }
                }
            }
            // westliche Kammer: die Truhe, Krüge, ein Tisch, ein Schädel
            Kit.chest(this.b, -6, 0, 5, Direction.EAST, ModLootTables.SITE_DUNE_RUIN);
            this.pot(-6, 0, 2);
            this.pot(-2, 0, 5);
            this.b.set(-3, 0, 3, CUT);
            this.b.set(-3, 1, 3, SMOOTH_SLAB);
            this.skull(-5, 0, 3);
            // östliche Kammer: die kalte Feuerstelle, ein Knochen, ein Krug
            this.b.set(5, 0, 5, STONE);
            this.b.set(4, 0, 5, SLAB);
            this.b.set(6, 0, 5, SLAB);
            this.b.set(5, 0, 4, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
            this.bone(2, 0, 3, Direction.Axis.Z);
            this.pot(6, 0, 2);
            // im Hof: die Palme, der Brunnen mit Gitter (tief unten Wasser), ein Trog
            Kit.palm(this.b, -4, 0, -3, Direction.EAST, 7);
            for (int x = 2; x <= 4; x++) {
                for (int z = -4; z <= -2; z++) {
                    this.b.set(x, 0, z, x == 3 && z == -3 ? Blocks.IRON_BARS.defaultBlockState() : CUT);
                }
            }
            for (int y = -5; y <= -1; y++) {
                this.b.set(3, y, -3, y == -5 ? Blocks.WATER.defaultBlockState() : AIR);
            }
            this.b.set(3, -6, -3, SMOOTH);
            this.b.set(5, 0, -1, Blocks.CAULDRON.defaultBlockState());
        }

        // ---------------------------------------------------------------- Obelisk

        /** Das Pylontor mit der geflügelten Sonne (halb eingestürzt), davor Sphingen am Weg, dahinter der Obelisk und ein Schrein. */
        void obelisk() {
            // der Prozessionsweg von Norden: Platten aus geglättetem Sandstein, halb im Sand
            for (int z = -10; z <= 2; z++) {
                for (int x = -1; x <= 1; x++) {
                    if (!this.b.chance(x, -1, z, 0.22f)) {
                        this.b.set(x, -1, z, SMOOTH);
                    }
                }
            }
            // die beiden Türme des Tors (über y = 3 tritt die Außenseite zurück), vorn ein Band aus Orange und Blau, oben ein Gesims
            for (int side : new int[] {-1, 1}) {
                for (int y = 0; y <= 6; y++) {
                    int outer = y <= 3 ? 6 : 5;
                    for (int ax = 2; ax <= outer; ax++) {
                        for (int z = -3; z <= -1; z++) {
                            BlockState state = y == 6 ? SMOOTH : y == 5 && z == -3 ? ax % 2 == 0 ? ORANGE : BLUE : CUT;
                            this.b.set(side * ax, y, z, state);
                        }
                    }
                }
                for (int ax = 2; ax <= 5; ax++) {
                    this.b.set(side * ax, 6, -4, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.SOUTH, Half.TOP));
                }
            }
            // der Sturz über dem Tor, vorn die geflügelte Sonne
            for (int x = -1; x <= 1; x++) {
                for (int z = -3; z <= -1; z++) {
                    this.b.set(x, 5, z, z == -3 ? x == 0 ? CHISELED : YELLOW : CUT);
                    this.b.set(x, 6, z, SMOOTH);
                }
                this.b.set(x, 6, -4, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.SOUTH, Half.TOP));
            }
            // eingestürzt: der Osten des Turms bröckelt, ein Stück des Sturzes liegt vor dem Tor im Sand
            Kit.crumble(this.b, 3, -4, 6, -1, 4, 6, 0.7f);
            for (int z = -4; z <= -1; z++) {
                for (int y = 5; y <= 6; y++) {
                    this.b.set(1, y, z, AIR);
                }
            }
            this.b.set(1, 0, -5, YELLOW);
            this.b.set(2, 0, -6, CUT);
            this.b.set(2, 0, -5, SMOOTH_SLAB);
            // zwei Sphingen am Weg
            this.sphinx(-5, -9);
            this.sphinx(3, -9);
            // der Obelisk: ein Sockel aus zwei Lagen, der Schaft mit einem Band, die Spitze wie vergoldet
            int oz = 4;
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    this.b.set(x, 0, oz + z, SMOOTH);
                    this.b.set(x, 1, oz + z, Math.abs(x) == 1 && Math.abs(z) == 1 ? CHISELED : CUT);
                }
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                this.b.set(d.getStepX(), 2, oz + d.getStepZ(), VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, d.getOpposite(), Half.BOTTOM));
            }
            for (int y = 2; y <= 10; y++) {
                this.b.set(0, y, oz, y == 6 ? CHISELED : CUT);
            }
            this.b.set(0, TOP, oz, YELLOW);
            // der kleine Schrein dahinter mit der Truhe
            for (int y = 0; y <= 1; y++) {
                for (int x = -1; x <= 1; x++) {
                    this.b.set(x, y, 9, CUT);
                }
                this.b.set(-1, y, 8, CUT);
                this.b.set(1, y, 8, CUT);
            }
            for (int x = -1; x <= 1; x++) {
                for (int z = 8; z <= 9; z++) {
                    this.b.set(x, 2, z, SMOOTH_SLAB);
                }
            }
            Kit.chest(this.b, 0, 0, 8, Direction.NORTH, ModLootTables.SITE_DUNE_RUIN);
            this.pot(-3, 0, 2);
            this.pot(3, 0, 5);
            this.skull(2, 0, 1);
            this.bone(-3, 0, 6, Direction.Axis.X);
        }

        /**
         * Eine Sphinx (zwei Blöcke breit, von {@code x} nach Osten, vorn bei {@code z}) mit Blick nach Norden, auf einem Sockel: vorn die
         * Pranken, darüber das Gesicht mit dem Kopftuch, der Leib fällt nach hinten ab.
         */
        private void sphinx(int x, int z) {
            for (int dx = 0; dx <= 1; dx++) {
                for (int k = 0; k <= 4; k++) {
                    this.b.set(x + dx, 0, z + k, SMOOTH);
                }
                this.b.set(x + dx, 1, z, SLAB);
                for (int k = 1; k <= 4; k++) {
                    this.b.set(x + dx, 1, z + k, STONE);
                }
                this.b.set(x + dx, 2, z + 1, CHISELED);
                this.b.set(x + dx, 2, z + 2, CUT);
                this.b.set(x + dx, 2, z + 3, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, Direction.NORTH, Half.BOTTOM));
                this.b.set(x + dx, 2, z + 4, SLAB);
                this.b.set(x + dx, 3, z + 1, SMOOTH_SLAB);
            }
            // das Kopftuch fällt zu beiden Seiten herab
            this.b.set(x - 1, 2, z + 1, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, Direction.EAST, Half.TOP));
            this.b.set(x + 2, 2, z + 1, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, Direction.WEST, Half.TOP));
        }

        // ---------------------------------------------------------------- Zisterne

        /** Ein Ring aus Mauerresten und Säulen um ein überdachtes Brunnengitter; eine Treppe führt hinab in die gewölbte Zisterne. */
        void cistern() {
            // die Kammer unter dem Platz: frei von y = -6 bis -3, Boden und Decke aus geglättetem Sandstein, Wände aus geschnittenem
            for (int x = -5; x <= 5; x++) {
                for (int z = -4; z <= 4; z++) {
                    for (int y = -7; y <= -2; y++) {
                        boolean shell = Math.abs(x) == 5 || Math.abs(z) == 4 || y == -7 || y == -2;
                        this.b.set(x, y, z, !shell ? AIR : y == -7 || y == -2 ? SMOOTH : CUT);
                    }
                }
            }
            // zwei Pfeiler tragen das Gewölbe
            for (int x : new int[] {-2, 2}) {
                for (int y = -6; y <= -4; y++) {
                    this.b.set(x, y, 0, CUT);
                }
                this.b.set(x, -3, 0, CHISELED);
            }
            // der Schacht unter dem Gitter, darunter ein Kegel aus hereingerieseltem Sand
            this.b.set(0, -2, 0, AIR);
            this.b.set(0, -1, 0, AIR);
            this.b.set(0, -6, 0, SAND);
            this.b.set(0, -5, 0, SAND);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                this.b.set(d.getStepX(), -6, d.getStepZ(), SAND);
            }
            // die Treppe von Süden hinab (drei breit), mit Wänden zu beiden Seiten und einer niedrigen Brüstung oben
            for (int x = -1; x <= 1; x++) {
                for (int k = 0; k <= 4; k++) {
                    int z = 9 - k;
                    int y = -2 - k;
                    this.b.set(x, y, z, VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, Direction.SOUTH, Half.BOTTOM));
                    for (int h = 1; h <= 3; h++) {
                        if (y + h <= -1) {
                            this.b.set(x, y + h, z, AIR);
                        }
                    }
                }
                for (int y = -6; y <= -4; y++) {
                    this.b.set(x, y, 4, AIR);
                }
            }
            for (int side : new int[] {-2, 2}) {
                for (int z = 4; z <= 9; z++) {
                    for (int y = -6; y <= -1; y++) {
                        this.b.set(side, y, z, CUT);
                    }
                }
                for (int z = 5; z <= 9; z++) {
                    this.b.set(side, 0, z, WALL);
                }
            }
            // oben: der Brunnenkopf aus Platten, darüber ein kleines Dach auf vier Pfosten (einer ist eingestürzt)
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    this.b.set(x, 0, z, x == 0 && z == 0 ? Blocks.IRON_BARS.defaultBlockState() : SMOOTH);
                }
            }
            for (int[] c : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
                boolean fallen = c[0] == 1 && c[1] == 1;
                if (!fallen) {
                    this.b.set(c[0], 1, c[1], WALL);
                    this.b.set(c[0], 2, c[1], WALL);
                }
            }
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (!(x >= 0 && z >= 0 && x + z >= 1)) {
                        this.b.set(x, 3, z, SMOOTH_SLAB);
                    }
                }
            }
            this.b.set(2, 0, 2, SMOOTH_SLAB);
            // der Ring aus Mauerresten mit vier Säulen (Lücken, wo er zerfiel; offen zur Treppe)
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d < 5.6 || d > 6.4 || z > 3 && Math.abs(x) <= 3 || this.b.chance(x, 0, z, 0.25f)) {
                        continue;
                    }
                    this.b.set(x, 0, z, WALL);
                    if (this.b.chance(x, 1, z, 0.35f)) {
                        this.b.set(x, 1, z, WALL);
                    }
                }
            }
            for (int[] c : new int[][] {{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
                int h = 2 + (int) (this.b.noise(c[0], 90, c[1]) * 4.0f);
                for (int y = 0; y < h; y++) {
                    this.b.set(c[0], y, c[1], CUT);
                }
                if (h >= 4) {
                    this.b.set(c[0], h, c[1], CHISELED);
                }
            }
            // unten: die Truhe, Krüge, Gebeine, Spinnweben
            Kit.chest(this.b, -4, -6, 0, Direction.EAST, ModLootTables.SITE_DUNE_RUIN);
            this.pot(4, -6, -2);
            this.pot(4, -6, 2);
            this.pot(-4, -6, -3);
            this.skull(2, -6, -2);
            this.bone(-2, -6, 2, Direction.Axis.X);
            Kit.cobwebs(this.b, -4, -6, -3, 4, -3, 3, 0.05f);
        }

        // ---------------------------------------------------------------- Kleinigkeiten

        /** Ein Krug (manchmal mit ein paar Goldkrümeln). */
        private void pot(int x, int y, int z) {
            Direction facing = Direction.from2DDataValue((int) (this.b.noise(x, y + 11, z) * 4.0f));
            this.b.chest(x, y, z, Blocks.DECORATED_POT.defaultBlockState().setValue(DecoratedPotBlock.HORIZONTAL_FACING, facing),
                    ModLootTables.SITE_DUNE_RUIN_POT);
        }

        private void skull(int x, int y, int z) {
            this.b.set(x, y, z, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, (int) (this.b.noise(x, y + 13, z) * 16.0f)));
        }

        private void bone(int x, int y, int z, Direction.Axis axis) {
            this.b.set(x, y, z, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
        }
    }

    /** Der Bereich der Ruine samt Düne (Weltkoordinaten). */
    public static BoundingBox area(SitePiece piece) {
        return SitePiece.box(piece.origin(), piece.rotation(), -REACH - 1, -7, -REACH - 1, REACH + 1, TOP + 3, REACH + 1);
    }
}
