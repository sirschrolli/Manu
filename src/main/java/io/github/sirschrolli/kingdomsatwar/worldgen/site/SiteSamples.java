package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Musterstücke der eigenen Bauwerke mit festen Werten (statt aus dem Gelände geplant) – für die Spieltests und die
 * Vorführung, damit sie genau das bauen, was die Welt bauen würde.
 */
public final class SiteSamples {
    private SiteSamples() {}

    /**
     * Ein Sternensturz mit der Mitte bei {@code center} (y = Höhe des Landes). {@code floor}: Boden der Kernkammer
     * (eigene Höhe, in der Welt −30 oder tiefer); {@code angle}: wo der Steg beginnt (Bogenmaß); {@code camp}: Achse des
     * Lagers (0 Norden, 1 Osten, 2 Süden, 3 Westen).
     */
    public static SitePiece fallenStar(BlockPos center, boolean rock, int floor, double angle, int camp, int seaLevel) {
        BoundingBox box = new BoundingBox(center.getX() - FallenStar.REACH, center.getY() + floor - 3, center.getZ() - FallenStar.REACH,
                center.getX() + FallenStar.REACH, center.getY() + 24, center.getZ() + FallenStar.REACH);
        return new SitePiece(SiteKind.FALLEN_STAR, 0, center, Rotation.NONE, 0x57A2L,
                new int[] {rock ? FallenStar.ROCK : FallenStar.CRATER, floor, (int) Math.round(angle * 1000), seaLevel, camp}, box);
    }

    /**
     * Ein Stück Wasserstollen: die Brunnenkammer bei {@code start} (Schacht {@code shaft} Blöcke hoch, mit Brunnenhaus),
     * nach Süden ein Kanal (12 lang, mit Zulauf und Nische), dahinter eine Zisterne, von dort nach Osten eine Treppe hinab
     * und ein Kanal, der an einem Gitter endet.
     */
    public static List<SitePiece> aqueduct(BlockPos start, int shaft) {
        BlockPos tunnel = start.relative(Direction.SOUTH, 7);
        int len = 12;
        BlockPos cistern = tunnel.relative(Direction.SOUTH, len + 7);
        BlockPos stairs = cistern.relative(Direction.EAST, 7);
        BlockPos east = stairs.relative(Direction.EAST, 8).below(4);
        return List.of(
                new SitePiece(SiteKind.AQUEDUCT, Aqueduct.WELL, start, Rotation.NONE, 21L, new int[] {Aqueduct.bit(Direction.SOUTH), shaft},
                        new BoundingBox(start.getX() - 8, start.getY() - 2, start.getZ() - 8, start.getX() + 8, start.getY() + Math.max(8, shaft + 6),
                                start.getZ() + 8)),
                new SitePiece(SiteKind.AQUEDUCT, Aqueduct.TUNNEL, tunnel, Rotation.NONE, 22L, new int[] {len, Aqueduct.INLETS | Aqueduct.ALCOVE | 16},
                        SitePiece.box(tunnel, Rotation.NONE, -5, -2, 0, 5, 6, len - 1)),
                new SitePiece(SiteKind.AQUEDUCT, Aqueduct.CISTERN, cistern, Rotation.NONE, 23L,
                        new int[] {Aqueduct.bit(Direction.NORTH) | Aqueduct.bit(Direction.EAST)},
                        new BoundingBox(cistern.getX() - 8, cistern.getY() - 4, cistern.getZ() - 8, cistern.getX() + 8, cistern.getY() + 9,
                                cistern.getZ() + 8)),
                new SitePiece(SiteKind.AQUEDUCT, Aqueduct.STAIRS, stairs, Rotation.COUNTERCLOCKWISE_90, 24L, new int[] {8, -1},
                        SitePiece.box(stairs, Rotation.COUNTERCLOCKWISE_90, -4, -6, 0, 4, 6, 7)),
                new SitePiece(SiteKind.AQUEDUCT, Aqueduct.TUNNEL, east, Rotation.COUNTERCLOCKWISE_90, 25L, new int[] {12, Aqueduct.END},
                        SitePiece.box(east, Rotation.COUNTERCLOCKWISE_90, -5, -2, 0, 5, 6, 11)));
    }

    /** Die Gebeine eines Seedrachen (Ursprung: Höhe direkt über dem Grund, am Ansatz des Halses); unter {@code sea} Wasser. */
    public static SitePiece seaDragon(BlockPos origin, Rotation rotation, boolean sunken, int sea) {
        return new SitePiece(SiteKind.SEA_DRAGON, 0, origin, rotation, 0x5EAL, new int[] {sunken ? 1 : 0, sea},
                SitePiece.box(origin, rotation, -16, -5, -13, 16, 13, SeaDragon.LENGTH + 2));
    }

    /** Eine Karawanserei mit der Mitte des Hofs bei {@code center} (y = Boden), das Tor im Süden. */
    public static SitePiece caravanserai(BlockPos center) {
        int h = Caravanserai.HALF;
        return new SitePiece(SiteKind.CARAVANSERAI, 0, center, Rotation.NONE, 0xCA2AL, new int[0],
                new BoundingBox(center.getX() - h - 1, center.getY() - 9, center.getZ() - h - 1, center.getX() + h + 1, center.getY() + 12,
                        center.getZ() + h + 1));
    }

    /** Ein Schlangentempel: die Schnauze bei {@code origin} (y = Boden), der Kopf liegt nach Süden. */
    public static SitePiece serpentTemple(BlockPos origin) {
        return new SitePiece(SiteKind.SERPENT_TEMPLE, 0, origin, Rotation.NONE, 0x5E2BL, new int[0],
                SitePiece.box(origin, Rotation.NONE, -18, SerpentTemple.PIT_FLOOR - 3, -13, 18, 32, SerpentTemple.PIT_Z + 17));
    }

    /** Wo in einem so gebauten Schlangentempel der Schlangenaltar steht (mitten in der Grube). */
    public static BlockPos serpentAltar(BlockPos origin) {
        return origin.offset(SerpentTemple.ALTAR);
    }

    /** Die Stufen der Treppe von der Empore hinab in die Grube (0: die oberste, 5: die unterste; darunter der Boden der Grube). */
    public static BlockPos serpentStair(BlockPos origin, int step) {
        return origin.offset(0, SerpentTemple.GALLERY_FLOOR - step, SerpentTemple.STAIRS_Z + step);
    }

    /** Wo man in einem so gebauten Schlangentempel auf der Empore über der Grube steht (an der Treppe). */
    public static BlockPos serpentGallery(BlockPos origin) {
        return origin.offset(0, SerpentTemple.GALLERY_FLOOR + 1, SerpentTemple.STAIRS_Z - 1);
    }

    /** Ein Hexenbaum mit der Mitte des Stamms bei {@code origin} (y = Boden der Hütte), die Tür im Süden. */
    public static SitePiece witchTree(BlockPos origin) {
        return new SitePiece(SiteKind.WITCH_TREE, 0, origin, Rotation.NONE, 0xEC5L, new int[0],
                new BoundingBox(origin.getX() - 12, origin.getY() - 4, origin.getZ() - 12, origin.getX() + 12, origin.getY() + 22, origin.getZ() + 12));
    }

    /** Eine Frostgrotte mit der Mitte der Stube bei {@code origin} (y = Boden), der Eingang im Süden. */
    public static SitePiece frostGrotto(BlockPos origin) {
        return new SitePiece(SiteKind.FROST_GROTTO, 0, origin, Rotation.NONE, 0xF20L, new int[0],
                SitePiece.box(origin, Rotation.NONE, -10, -7, -10, 10, 9, 13));
    }

    /** Ein Räuberlager mit der Mitte bei {@code origin} (y = über dem Boden), das Tor im Süden. */
    public static SitePiece banditCamp(BlockPos origin) {
        return new SitePiece(SiteKind.BANDIT_CAMP, 0, origin, Rotation.NONE, 0xBA4DL, new int[] {0},
                new BoundingBox(origin.getX() - 13, origin.getY() - 5, origin.getZ() - 13, origin.getX() + 13, origin.getY() + 10, origin.getZ() + 13));
    }

    /** Eine Köhlerei mit der Mitte der Lichtung bei {@code origin} (y = über dem Boden); {@code wood}: Holzart 0–7. */
    public static SitePiece charcoalCamp(BlockPos origin, int wood) {
        return new SitePiece(SiteKind.CHARCOAL_CAMP, 0, origin, Rotation.NONE, 0xC0A1L, new int[] {wood},
                new BoundingBox(origin.getX() - 11, origin.getY() - 5, origin.getZ() - 11, origin.getX() + 11, origin.getY() + 13, origin.getZ() + 11));
    }

    /** Eine Fehlerzone mit der Mitte (dem Fehlerkern) bei {@code origin} (y = über dem Boden), Boden der Gegend {@code home}. */
    public static SitePiece errorZone(BlockPos origin, int home) {
        return new SitePiece(SiteKind.ERROR_ZONE, 0, origin, Rotation.NONE, 0x404L, new int[] {home},
                new BoundingBox(origin.getX() - 26, origin.getY() - 15, origin.getZ() - 26, origin.getX() + 26, origin.getY() + 33, origin.getZ() + 26));
    }

    /** Eine Glutpforte mit der Mitte vor dem Tor bei {@code origin} (y = über dem Boden); das Tor steht bei z = −2. */
    public static SitePiece emberGate(BlockPos origin) {
        return new SitePiece(SiteKind.EMBER_GATE, 0, origin, Rotation.NONE, 0xE3BL, new int[0],
                new BoundingBox(origin.getX() - 9, origin.getY() - 4, origin.getZ() - 9, origin.getX() + 9, origin.getY() + 10, origin.getZ() + 9));
    }

    /** Ein Muschelfeld mit der Mitte bei {@code origin} (y = oberster Block des Meeresgrunds); warm: Sand und Korallen. */
    public static SitePiece clamField(BlockPos origin, boolean warm) {
        return new SitePiece(SiteKind.CLAM_FIELD, 0, origin, Rotation.NONE, 0xC1A3L, new int[] {warm ? 1 : 0},
                new BoundingBox(origin.getX() - 17, origin.getY() - 4, origin.getZ() - 17, origin.getX() + 17, origin.getY() + 10, origin.getZ() + 17));
    }

    /** Ein Korallenpalast mit der Mitte bei {@code origin} (y = direkt über dem Meeresgrund). */
    public static SitePiece coralPalace(BlockPos origin) {
        int h = CoralPalace.HALF;
        return new SitePiece(SiteKind.CORAL_PALACE, 0, origin, Rotation.NONE, 0xC02AL, new int[0],
                new BoundingBox(origin.getX() - h - 1, origin.getY() - 10, origin.getZ() - h - 1, origin.getX() + h + 1, origin.getY() + 22,
                        origin.getZ() + h + 1));
    }

    /** Höhe der Mitte des Gezeitentors im Versunkenen Tempel (über dem Ursprung). */
    public static final int SUNKEN_TEMPLE_GATE_Y = SunkenTemple.GATE_Y;

    /** Ein Versunkener Tempel mit der Mitte bei {@code origin} (y = direkt über dem Grund); das Tor entlang {@code axis}. */
    public static SitePiece sunkenTemple(BlockPos origin, net.minecraft.core.Direction.Axis axis, int ruin) {
        return new SitePiece(SiteKind.SUNKEN_TEMPLE, 0, origin, Rotation.NONE, 0x7E3A1L, new int[] {axis == net.minecraft.core.Direction.Axis.Z ? 1 : 0, ruin},
                SunkenTemple.box(origin));
    }

    /** Ein verschüttetes Kloster mit der Mitte des Kreuzgangs bei {@code origin} (Boden); die Erde liegt {@code surface} höher. */
    public static SitePiece buriedAbbey(BlockPos origin, int surface) {
        return new SitePiece(SiteKind.BURIED_ABBEY, 0, origin, Rotation.NONE, 0xAB3L, new int[] {surface},
                new BoundingBox(origin.getX() - 13, origin.getY() - 2, origin.getZ() - 13, origin.getX() + 13, origin.getY() + Math.max(surface, 9) + 9,
                        origin.getZ() + 13));
    }

    /** Eine Stille Kathedrale mit der Mitte des Mittelschiffs bei {@code origin} (y = Schicht des Fußbodens). */
    public static SitePiece silentCathedral(BlockPos origin) {
        return new SitePiece(SiteKind.SILENT_CATHEDRAL, 0, origin, Rotation.NONE, 0xCA7L, new int[0], SilentCathedral.box(origin, Rotation.NONE));
    }

    /** Eine Arena der Prüfungen mit der Mitte der Arena bei {@code origin} (y = Schicht des Sandes). */
    public static SitePiece trialArena(BlockPos origin, long seed) {
        return new SitePiece(SiteKind.TRIAL_ARENA, 0, origin, Rotation.NONE, seed, new int[0], TrialArena.box(origin));
    }

    /**
     * Eine Gruft der Vergessenen mit der Mitte der Halle bei {@code origin} (y = Schicht des Fußbodens), der Thron im Norden;
     * {@code surface}: Höhe des Mausoleums über dem Boden (0: ohne Treppe hinauf).
     */
    public static SitePiece crypt(BlockPos origin, int surface) {
        return new SitePiece(SiteKind.CRYPT, 0, origin, Rotation.NONE, 0xC2A7L, new int[] {surface}, Crypt.box(origin, Rotation.NONE, surface));
    }

    /** Wo in einer so gebauten Gruft der Sitz des Throns ist (dort sitzt der Gruftkönig). */
    public static BlockPos cryptThrone(BlockPos origin) {
        return origin.offset(Crypt.THRONE);
    }

    /** Wo in einer so gebauten Gruft die Mitte der Wendeltreppe liegt. */
    public static BlockPos cryptShaft(BlockPos origin) {
        return origin.offset(0, 0, Crypt.SHAFT_Z);
    }

    /** Eine Brutgrotte mit der Mitte der Höhle bei {@code origin} (y = Schicht des Bodens). */
    public static SitePiece broodGrotto(BlockPos origin) {
        return new SitePiece(SiteKind.BROOD_GROTTO, 0, origin, Rotation.NONE, 0xB2CDL, new int[0], BroodGrotto.box(origin, Rotation.NONE));
    }

    /** Die Nester mit den Spawnern in einer so gebauten Brutgrotte. */
    public static java.util.List<BlockPos> broodNests(BlockPos origin) {
        java.util.List<BlockPos> list = new java.util.ArrayList<>();
        for (int[] n : BroodGrotto.NESTS) {
            list.add(origin.offset(n[0], 1, n[1]));
        }
        return list;
    }

    /** Eine Zwergenhalle mit der Mitte der Halle bei {@code origin} (y = Schicht des Bodens), die Schatzkammer im Norden. */
    public static SitePiece dwarfHall(BlockPos origin) {
        return new SitePiece(SiteKind.DWARF_HALL, 0, origin, Rotation.NONE, 0xD3A2L, new int[0], DwarfHall.box(origin, Rotation.NONE));
    }

    /** Wo in einer so gebauten Zwergenhalle der Runenwächter steht und wo die Tür zur Schatzkammer ist (unten). */
    public static BlockPos dwarfWarden(BlockPos origin) {
        return origin.offset(DwarfHall.WARDEN);
    }

    public static BlockPos dwarfVaultDoor(BlockPos origin) {
        return origin.offset(DwarfHall.VAULT_DOOR);
    }

    /**
     * Ein großes Labyrinth (seit 3.2.1) mit der Mitte der Arena bei {@code origin} (y = erster freier Block über dem Boden), der
     * Eingang im Süden.
     */
    public static SitePiece labyrinth(BlockPos origin) {
        return labyrinth(origin, 0x1AB7L);
    }

    /** Dasselbe mit einem anderen Samen (ein anderer Grundriss). */
    public static SitePiece labyrinth(BlockPos origin, long seed) {
        return new SitePiece(SiteKind.LABYRINTH, 0, origin, Rotation.NONE, seed, new int[] {Labyrinth.GRAND_VERSION},
                Labyrinth.box(origin, Rotation.NONE, Labyrinth.GRAND));
    }

    /** Ein Labyrinth, wie es bis 3.2.0 entstand (11 × 11 Zellen) – so bleiben die alten in bestehenden Welten. */
    public static SitePiece classicLabyrinth(BlockPos origin) {
        return new SitePiece(SiteKind.LABYRINTH, 0, origin, Rotation.NONE, 0x1AB7L, new int[0], Labyrinth.box(origin, Rotation.NONE,
                Labyrinth.CLASSIC));
    }

    /** Wo in einem so gebauten (großen) Labyrinth der Minotaurus schläft und wo sein Hort steht. */
    public static BlockPos labyrinthBed(BlockPos origin) {
        return origin.offset(Labyrinth.BED);
    }

    public static BlockPos labyrinthHoard(BlockPos origin) {
        return origin.offset(Labyrinth.HOARD);
    }

    /** Wo im alten Labyrinth der Minotaurus schläft. */
    public static BlockPos classicLabyrinthBed(BlockPos origin) {
        return origin.offset(Labyrinth.CLASSIC.bed());
    }

    /** Die halbe Breite des Labyrinths (die Außenmauern stehen bei ±HALF), die halbe Breite der Arena innen und die Höhe der Mauern. */
    public static final int LABYRINTH_HALF = Labyrinth.HALF;
    public static final int LABYRINTH_ARENA = Labyrinth.ARENA;
    public static final int LABYRINTH_TOP = Labyrinth.GRAND.top();
    public static final int CLASSIC_LABYRINTH_HALF = Labyrinth.CLASSIC.half();
    public static final int CLASSIC_LABYRINTH_ARENA = Labyrinth.CLASSIC.arena();
    public static final int CLASSIC_LABYRINTH_TOP = Labyrinth.CLASSIC.top();

    /** Die Mitten der Plätze eines so gebauten großen Labyrinths (eigene Koordinaten, y = 0). */
    public static java.util.List<BlockPos> labyrinthPlazas(long seed) {
        Labyrinth.Maze maze = new Labyrinth.Maze(Labyrinth.GRAND, seed);
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        for (int[] p : maze.plazas) {
            out.add(new BlockPos(Labyrinth.GRAND.line(p[0] + 1), 0, Labyrinth.GRAND.line(p[1] + 1)));
        }
        return out;
    }

    /**
     * Der längste gerade Gang von Nord nach Süd in einem so gebauten großen Labyrinth, an dessen Südende eine Mauer steht (für die
     * Vorführung des Stiersturms): {x, zNord, zSüd, Zellen} in eigenen Koordinaten (Mitten der Zellen). Nur Gänge außerhalb der
     * Arena und der Plätze.
     */
    public static int[] labyrinthHall(long seed) {
        Labyrinth.Layout l = Labyrinth.GRAND;
        Labyrinth.Maze maze = new Labyrinth.Maze(l, seed);
        int n = l.cells();
        int[] best = {0, 0, 0, 0};
        for (int i = 0; i < n; i++) {
            int start = 0;
            for (int j = 1; j <= n; j++) {
                boolean free = j < n && !l.arena(i, j - 1) && !l.arena(i, j) && !maze.plaza(i, j - 1) && !maze.plaza(i, j);
                if (free && maze.isOpen(i, j - 1, i, j)) {
                    continue;
                }
                // die Zellen start … j − 1 bilden einen Gang; im Süden eine Mauer (oder die Außenmauer)?
                boolean wall = j == n ? i != l.gate() : !maze.isOpen(i, j - 1, i, j);
                boolean usable = !l.arena(i, j - 1) && !maze.plaza(i, j - 1) && !l.arena(i, start) && !maze.plaza(i, start);
                if (wall && usable && j - start > best[3]) {
                    best = new int[] {l.center(i), l.center(start), l.center(j - 1), j - start};
                }
                start = j;
            }
        }
        return best;
    }

    /** Ein Tiefer Kerker mit der Mitte des Turms bei {@code origin} (y = erster freier Block im Turm), die Tür im Süden. */
    public static SitePiece deepDungeon(BlockPos origin) {
        return DeepDungeon.piece(origin, Rotation.NONE, 0xD0E9L);
    }

    /** Die Ebenen des Tiefen Kerkers: ihre Zahl, der erste freie Block jeder Ebene (eigene Höhe unter dem Turm). */
    public static final int DEEP_DUNGEON_LEVELS = DeepDungeon.FLOOR.length;

    public static int deepDungeonFloor(int level) {
        return DeepDungeon.FLOOR[level];
    }

    /** Die Mitte des Felds {@code tile} im Raster der Ebenen (eigene Koordinate x oder z) und die halbe Breite einer Ebene. */
    public static int deepDungeonTile(int tile) {
        return DeepDungeon.center(tile);
    }

    public static final int DEEP_DUNGEON_EDGE = DeepDungeon.EDGE;

    /** Die Mitte der Schatzkammer zuunterst (auf ihrem Boden). */
    public static BlockPos deepDungeonVault(BlockPos origin) {
        int x = (DeepDungeon.line(DeepDungeon.VAULT[0]) + DeepDungeon.line(DeepDungeon.VAULT[2]) + 4) / 2;
        int z = (DeepDungeon.line(DeepDungeon.VAULT[1]) + DeepDungeon.line(DeepDungeon.VAULT[3]) + 4) / 2;
        return origin.offset(x, DeepDungeon.FLOOR[DeepDungeon.FLOOR.length - 1], z);
    }

    /** Der Stolperdraht im Zellengang des Verlieses (zweite Ebene). */
    public static BlockPos deepDungeonTrap(BlockPos origin) {
        return origin.offset(DeepDungeon.VERLIES_TRAP[0], DeepDungeon.FLOOR[1], DeepDungeon.VERLIES_TRAP[1]);
    }

    /** Auf welcher Ebene liegt diese eigene Höhe (−1: auf keiner)? */
    public static int deepDungeonLevel(int y) {
        return DeepDungeon.level(y);
    }

    // =====================================================================================
    // Piraten (3.1.3)
    // =====================================================================================

    /** Ein Piratenschiff mit der Mitte bei {@code origin} (y = erster Block über dem Wasser), der Bug zeigt nach Süden (+z). */
    public static SitePiece pirateShip(BlockPos origin) {
        return PirateShip.piece(origin, Rotation.NONE, 0x9157L);
    }

    /** Wo im Schiff die Kajüte des Kapitäns, seine Truhe, die Truhe im Laderaum und die Flagge sind (eigene Koordinaten). */
    public static final BlockPos PIRATE_SHIP_CAPTAIN = PirateShip.CAPTAIN;
    public static final BlockPos PIRATE_SHIP_CAPTAIN_CHEST = PirateShip.CAPTAIN_CHEST;
    public static final BlockPos PIRATE_SHIP_HOLD_CHEST = PirateShip.HOLD_CHEST;
    public static final BlockPos PIRATE_SHIP_FLAG = PirateShip.FLAG;
    /** Ein Block im Laderaum (muss trocken sein) und die Länge des Schiffs (Heck, Bug). */
    public static final BlockPos PIRATE_SHIP_HOLD = new BlockPos(0, PirateShip.HOLD + 2, 0);
    public static final int PIRATE_SHIP_STERN = PirateShip.STERN;
    public static final int PIRATE_SHIP_BOW = PirateShip.BOW;
    public static final int PIRATE_SHIP_CREW = PirateShip.CREW.length;

    /** Eine Piratenbucht mit dem Anfang des Stegs bei {@code origin} (y = erster Block über dem Wasser), das Meer im Süden (+z). */
    public static SitePiece pirateBay(BlockPos origin) {
        return PirateBay.piece(origin, Rotation.NONE, 0xBA1L);
    }

    public static final BlockPos PIRATE_BAY_CAPTAIN_CHEST = PirateBay.CAPTAIN_CHEST;
    public static final BlockPos PIRATE_BAY_TAVERN_CHEST = PirateBay.TAVERN_CHEST;
    public static final int PIRATE_BAY_CREW = PirateBay.CREW.length;
    public static final int PIRATE_BAY_WALK = PirateBay.WALK;
    public static final int PIRATE_BAY_PIER = PirateBay.PIER;
    public static final int PIRATE_BAY_SLOOP = PirateBay.SLOOP_X;
    public static final int PIRATE_BAY_TOWER_X = PirateBay.TOWER_X;
    public static final int PIRATE_BAY_TOWER_Z = PirateBay.TOWER_Z;
    public static final int PIRATE_BAY_TOWER_TOP = PirateBay.TOWER_TOP;

    /** Eine Schatzinsel mit der Mitte bei {@code origin} (y = erster Block über dem Wasser). */
    public static SitePiece treasureIsle(BlockPos origin) {
        return TreasureIsle.piece(origin, Rotation.NONE, 0x7EA5L);
    }

    /** Die Mitte des roten X (eigene x, z) und wie tief die Truhe darunter liegt. */
    public static final BlockPos TREASURE_ISLE_MARK = TreasureIsle.MARK;
    public static final int TREASURE_ISLE_DEPTH = TreasureIsle.DEPTH;

    /** Eine Trollhöhle mit der Mitte der Höhle bei {@code origin} (y = Schicht des Bodens), das Lager im Norden. */
    public static SitePiece trollDen(BlockPos origin) {
        return new SitePiece(SiteKind.TROLL_DEN, 0, origin, Rotation.NONE, 0x7201L, new int[0], TrollDen.box(origin, Rotation.NONE));
    }

    /** Wo in einer so gebauten Trollhöhle das Lager (unten) und die Feuerstelle liegen. */
    public static BlockPos trollBed(BlockPos origin) {
        return origin.offset(TrollDen.BED);
    }

    public static BlockPos trollFire(BlockPos origin) {
        return origin.offset(TrollDen.FIRE);
    }

    /** Eine Raubritterburg mit der Mitte des Hofs bei {@code origin} (y = oberste Schicht des Hofs). */
    /** Der Turm der Aschenesse mit der Mitte bei {@code center} (y = Boden der Schlackenhalle, eine Schicht über der Lava). */
    public static SitePiece ashForge(BlockPos center) {
        return AshForge.tower(center, Rotation.NONE, 0xA5E5L);
    }

    /** Wo auf dem Dach eines Turms der Aschenesse der Glutamboss steht. */
    public static BlockPos ashForgeAnvil(SitePiece tower) {
        return ashForgeRoof(tower, AshForge.ANVIL[0], AshForge.ANVIL[1], AshForge.ANVIL[2]);
    }

    /** Ein Punkt im Rahmen eines Turms der Aschenesse (Mitte bei 0, 0, 0; vorn ist +z) in Weltkoordinaten. */
    public static BlockPos ashForgeRoof(SitePiece tower, int x, int y, int z) {
        return tower.origin().offset(new BlockPos(x, y, z).rotate(tower.rotation()));
    }

    /** Ist das der Turm der Aschenesse (und keine ihrer Brücken)? */
    public static boolean isAshForgeTower(SitePiece piece) {
        return piece.kind() == SiteKind.ASH_FORGE && piece.part() == AshForge.TOWER;
    }

    /**
     * Eine Brücke der Aschenesse nach Süden (+z) vom Turm bei {@code center}: {@code len} lang, am Ende ein Wachturm
     * ({@code rock} falsch) oder eine Felsstube ({@code variant}: 0 Glutkammer, 1 Vorrat, 2 Wachstube, 3 Kerker) mit einem
     * Stollen von {@code exit} Blöcken dahinter.
     */
    public static SitePiece ashForgeBridge(BlockPos center, int len, boolean rock, int exit, int variant) {
        return AshForge.bridge(center, Rotation.NONE, 0xA5E6L + variant, len, rock ? AshForge.END_ROCK : AshForge.END_TOWER, exit, variant);
    }

    /** Das Flammenheiligtum (1.2) mit der Mitte der Plattform bei {@code center} (y = Höhe über dem Boden), ein Steg nach vorn. */
    public static SitePiece flameSanctum(BlockPos center) {
        return flameSanctum(center, Rotation.NONE);
    }

    /** Das Flammenheiligtum, gedreht (der Steg und der Blick des Altars drehen mit). */
    public static SitePiece flameSanctum(BlockPos center, Rotation rotation) {
        return FlameSanctum.sanctum(center, rotation, 0xF1A3L, 1);
    }

    /** Ein Steg des Flammenheiligtums nach vorn (+z): {@code tunnel} > 0 endet im Fels, sonst an einer Anlegestelle. */
    public static SitePiece flameSanctumBridge(BlockPos center, int len, int tunnel) {
        return FlameSanctum.bridgePiece(center, Rotation.NONE, 0xF1A4L, len, tunnel);
    }

    /** Ein Punkt im Rahmen des Flammenheiligtums (Mitte bei 0, 0, 0; vorn ist +z) in Weltkoordinaten. */
    public static BlockPos flameSanctumAt(SitePiece sanctum, int x, int y, int z) {
        return sanctum.origin().offset(new BlockPos(x, y, z).rotate(sanctum.rotation()));
    }

    /** Wo im Flammenheiligtum der Flammenaltar steht. */
    public static BlockPos flameSanctumAltar(SitePiece sanctum) {
        return flameSanctumAt(sanctum, FlameSanctum.ALTAR[0], FlameSanctum.ALTAR[1], FlameSanctum.ALTAR[2]);
    }

    /** Das Phasenheiligtum (seit 1.5) mit der Mitte seines Bodens bei {@code center} (dort steht man), ohne Stufen hinab. */
    public static SitePiece phaseSanctum(BlockPos center) {
        return phaseSanctum(center, Rotation.NONE);
    }

    /** Das Phasenheiligtum, gedreht (der Thron und der Zugang drehen mit). */
    public static SitePiece phaseSanctum(BlockPos center, Rotation rotation) {
        return PhaseSanctum.piece(center, rotation, 0x9A5EL, 0);
    }

    /** Ein Punkt im Rahmen des Phasenheiligtums (Mitte bei 0, 0, 0; vorn ist +z) in Weltkoordinaten. */
    public static BlockPos phaseSanctumAt(SitePiece sanctum, int x, int y, int z) {
        return sanctum.origin().offset(new BlockPos(x, y, z).rotate(sanctum.rotation()));
    }

    /** Wo im Phasenheiligtum der Leerenthron steht. */
    public static BlockPos phaseSanctumThrone(SitePiece sanctum) {
        return phaseSanctumAt(sanctum, PhaseSanctum.THRONE[0], PhaseSanctum.THRONE[1], PhaseSanctum.THRONE[2]);
    }

    /** Die Hortfeste mit der Mitte ihres Sockels bei {@code center} (Oberfläche des Sockels eine Schicht darunter). */
    public static SitePiece hortfeste(BlockPos center) {
        return Hortfeste.piece(center.below(), Rotation.NONE, 0x4F27L);
    }

    /**
     * Riesengebeine einer Art ({@code variant}: 0 Brustkorb, 1 Schädel, 2 Riesenschlange, 3 Knochenhand) mit der Mitte bei
     * {@code origin} (erster freier Block über dem Boden), Blick nach +z.
     */
    public static SitePiece giantBones(BlockPos origin, int variant, long seed) {
        return GiantBones.piece(origin, Rotation.NONE, seed, variant);
    }

    /** Die Verlorene Pforte mit der Mitte bei {@code origin} (erster freier Block über dem Boden bzw. der Lava). */
    public static SitePiece lostGate(BlockPos origin, boolean lava, long seed) {
        return LostGate.piece(origin, Rotation.NONE, seed, lava ? LostGate.LAVA : LostGate.GROUND);
    }

    /** Die Sternwarte mit der Mitte ihres Sternenhofs bei {@code origin} (Lage des Pflasters), der Turm hinten (−z). */
    public static SitePiece starwatch(BlockPos origin, long seed) {
        return Starwatch.piece(origin, Rotation.NONE, seed);
    }

    /** Hängen in der Sternwarte mit diesem Samen die Elytren? */
    /** Der Sternstein einer Sternwarte (Mitte des Sternenhofs) in Weltkoordinaten. */
    public static BlockPos starwatchStone(SitePiece piece) {
        return piece.origin().offset(new BlockPos(Starwatch.STARSTONE[0], Starwatch.STARSTONE[1], Starwatch.STARSTONE[2]).rotate(piece.rotation()));
    }

    public static boolean starwatchWings(long seed) {
        return Starwatch.hasWings(seed);
    }

    public static SitePiece robberCastle(BlockPos origin) {
        return new SitePiece(SiteKind.ROBBER_CASTLE, 0, origin, Rotation.NONE, 0xB06L, new int[0], RobberCastle.box(origin));
    }

    /** Die Konfiguration des Prüfungsspawners in einem Käfig der Arena. */
    public static String arenaCage(int cage, long seed) {
        return TrialArena.cageConfig(cage, seed);
    }

    /** Ein Gezeitenschrein mit der Mitte des Altars bei {@code center} (y = Oberfläche des Strands). */
    public static SitePiece tideShrine(BlockPos center) {
        return new SitePiece(SiteKind.TIDE_SHRINE, 0, center, Rotation.NONE, 77L, new int[0],
                new BoundingBox(center.getX() - 6, center.getY() - 5, center.getZ() - 6, center.getX() + 6, center.getY() + 10, center.getZ() + 6));
    }

    /** Der alte Spiegel (seit 3.2.2) mit der Mitte des Pavillons bei {@code origin} (y = erster freier Block über dem Boden). */
    public static SitePiece mirror(BlockPos origin) {
        return MirrorSite.piece(origin, Rotation.NONE, 0x313L);
    }

    /** Wo in einem so gebauten Pavillon der Spiegel steht (untere Hälfte; er blickt nach Süden). */
    public static BlockPos mirrorAt(BlockPos origin) {
        return origin.offset(MirrorSite.MIRROR);
    }

    /** Der Fallentempel (seit 3.3.0) mit der Mitte der Pyramide bei {@code origin} (y = erster freier Block über dem Sand), das Tor im Norden. */
    public static SitePiece trapTemple(BlockPos origin) {
        return TrapTemple.piece(origin, Rotation.NONE, 0x330L);
    }

    /** Was ein so gebauter Fallentempel einnimmt (samt Platz, Allee und Dünen). */
    public static BoundingBox trapTempleBox(BlockPos origin) {
        return TrapTemple.box(origin, Rotation.NONE);
    }

    /** Der Eingang eines Dungeons (seit 3.2.5) dieser Art, mit dem Fuß des Schlunds bei {@code origin} (er blickt nach Süden). */
    public static SitePiece dungeon(BlockPos origin, io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme theme) {
        return DungeonSite.piece(origin, Rotation.NONE, 0x325L + theme.ordinal(), theme);
    }
}
