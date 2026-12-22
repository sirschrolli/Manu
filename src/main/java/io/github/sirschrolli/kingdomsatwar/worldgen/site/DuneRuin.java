package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.TempleGear;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Dünenruine (seit 3.3.8): was die alten Königreiche in der Wüste zurückließen – eine von vier Bauweisen auf einem ebenen
 * Platz im Sand (gebaut von {@link DuneRuinBuild}):
 *
 * <ul>
 *   <li><b>Säulenhalle:</b> ein Sockel mit Sonnenmosaik, zwei Reihen Säulen mit bemalten Kapitellen (manche gestürzt, ihre Trommeln
 *       liegen daneben, über anderen noch der Balken), hinten der Altar vor der Wand mit der geflügelten Sonne;</li>
 *   <li><b>Gehöft:</b> verputzter Lehm, eine bröckelnde Hofmauer mit Tor, hinten zwei Kammern (eine noch gedeckt, über der kalten Feuerstelle
 *       der anderen ein Windturm), im Hof eine Palme, ein Sonnensegel und ein Ziehbrunnen, tief unten Wasser;</li>
 *   <li><b>Obelisk:</b> ein Pylontor mit der Sonnenscheibe, halb eingestürzt, davor zwei Sphingen am Prozessionsweg, dahinter
 *       der Obelisk mit goldener Spitze, sein gestürzter Zwilling und ein kleiner Schrein;</li>
 *   <li><b>Zisterne:</b> ein Geviert aus Säulen um einen Brunnenkiosk mit grüner, halb eingestürzter Kuppel; eine Treppe führt hinab in die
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
        relics(b, piece.data(0));
        DuneRuinBuild ruin = new DuneRuinBuild(b);
        switch (piece.data(0)) {
            case FARMSTEAD -> ruin.farmstead();
            case OBELISK -> ruin.obelisk();
            case CISTERN -> ruin.cistern();
            default -> ruin.hall();
        }
        drifts(b);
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
                if (n < 0.66) {
                    continue;
                }
                int y = floorAt(b, x, z);
                if (y == Integer.MIN_VALUE || b.get(x, y - 1, z).is(Blocks.SUSPICIOUS_SAND)) {
                    continue;
                }
                boolean lean = false;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    lean |= VillageBuilder.isSolidGround(b.get(x + d.getStepX(), y, z + d.getStepZ()));
                }
                if (!lean && n < 0.8) {
                    continue;
                }
                int layers = n > 0.84 && lean ? 2 : 1;
                for (int k = 0; k < layers && b.get(x, y + k, z).isAir(); k++) {
                    b.set(x, y + k, z, SAND);
                }
            }
        }
    }

    /** So viele Stellen im Sand des Platzes bergen etwas (seit 3.3.9). */
    public static final int RELICS = 3;

    /**
     * Wo der Sand sicher frei liegt (seit 1.0 Beta 18 nur noch nach der Stelle entschieden: Vorher sah jeder Chunk nach, was bei ihm schon
     * steht – und suchte sich seine eigenen Stellen aus, an Chunkgrenzen wurden es zu viele).
     */
    private static boolean open(int variant, int x, int z) {
        int ax = Math.abs(x);
        int az = Math.abs(z);
        return switch (variant) {
            case FARMSTEAD -> ax >= 8 || az >= 8;
            case OBELISK -> ax >= 7 && z >= 0 && z != 5 && z != 6;
            case CISTERN -> ax >= 5 && ax <= 6 && az <= 5;
            default -> ax >= 8 && az % 3 != 0;
        };
    }

    /**
     * Seit 3.3.9: An {@value #RELICS} Stellen im Sand des Platzes liegt etwas – verdächtiger Sand, mit dem Pinsel freizulegen (Knochen,
     * Goldkrümel, eine alte Münze, eine Tontafel, selten ein Bruchstück der Krone der alten Könige). Die Stellen liegen auseinander,
     * wo der Sand frei liegt (nicht unter Mauern).
     */
    static void relics(VillageBuilder b, int variant) {
        BlockState suspicious = Blocks.SUSPICIOUS_SAND.defaultBlockState();
        java.util.List<int[]> picked = new java.util.ArrayList<>();
        for (int round = 0; round < RELICS; round++) {
            int[] best = null;
            double score = -1.0;
            for (int x = -9; x <= 9; x++) {
                for (int z = -9; z <= 9; z++) {
                    if (x * x + z * z > 88 || !open(variant, x, z)) {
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

    /** Ringsum nichts (ein Kaktus verträgt keine Nachbarn) – und alles in diesem Chunk, denn was jenseits steht, weiß hier niemand. */
    private static boolean free(VillageBuilder b, int x, int z, int h) {
        for (int y = 0; y < h; y++) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (!b.here(x + d.getStepX(), y, z + d.getStepZ()) || !b.get(x + d.getStepX(), y, z + d.getStepZ()).isAir()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Der Bereich der Ruine samt Düne (Weltkoordinaten). */
    public static BoundingBox area(SitePiece piece) {
        return SitePiece.box(piece.origin(), piece.rotation(), -REACH - 1, -7, -REACH - 1, REACH + 1, TOP + 3, REACH + 1);
    }
}
