package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonForms.Form;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/**
 * Der Grundriss eines Dungeons (seit 3.2.5, gigantisch seit 3.2.6): {@link #floors} Ebenen (drei bis sieben) übereinander, jede ein
 * Raster aus {@link #grid} × {@link #grid} Feldern (bis zu zwanzig). Wie die Räume darauf liegen, bestimmt die Bauform
 * ({@link DungeonShape}): ein wachsendes Netz, ein Irrgarten aus Gängen, ein Ring um einen Innenhof, ein Turm um ein Atrium, ein
 * Höhlensystem, ein Palast mit seiner Achse, eine Zitadelle mit ihren Mauerringen oder Inseln über dem Abgrund. Am anderen Ende jeder
 * Ebene liegt die Halle ihres Wächters, dahinter hinter einem Gitter die Wendeltreppe hinab – das Gitter fällt erst, wenn der Wächter
 * fällt. Auf der untersten Ebene ist es die Halle des Endgegners (2 × 2 Felder) mit der Schatzkammer und dem Rückweg dahinter.
 *
 * <p>Sackgassen werden Schatzkammern, Schreine oder Fallen, die übrigen Räume Kammern, Wachräume, Fallenräume und Gänge; manche Paare
 * werden zu Hallen, in mancher Kammer hängen Spiegel (die Spiegelkammer), und hinter mancher Wand liegt eine verborgene Kammer. Jeder
 * Raum bekommt seine Form ({@link Form}: Höhe, Gewölbe, Galerien, Zwischengeschosse, Senken …) und seine Einrichtung. Alles hängt am
 * Samen: derselbe Samen, derselbe Dungeon.
 */
public final class DungeonPlan {
    public static final int MAX_GRID = 20;
    public static final int MAX_FLOORS = 7;
    /** Die Reihe der Ankunft (oberste Ebene, am Nordrand). */
    public static final int START_J = 0;

    /** Wozu ein Raum dient. */
    public enum Kind {
        /** Die Ankunft auf der obersten Ebene, mit dem Tor zurück. */
        START,
        /** Der Fuß einer Wendeltreppe (auf den unteren Ebenen der Eingang). */
        LANDING,
        /** Der Kopf der Wendeltreppe hinab (hinter der Halle des Wächters). */
        STAIRS,
        CHAMBER,
        GUARD,
        TRAP,
        PASSAGE,
        TREASURE,
        SHRINE,
        /** Eine Halle aus zwei oder mehr Feldern (auch der Innenhof, das Atrium, der Bergfried). */
        HALL,
        /** Eine Kammer voller Spiegel: Wer sie betritt, dem treten seine Spiegelbilder entgegen. */
        MIRROR,
        /** Die Halle des Wächters einer Ebene (zwei Felder). */
        LAIR,
        /** Die Halle des Endgegners (2 × 2 Felder). */
        BOSS,
        /** Die Schatzkammer hinter dem Endgegner, mit dem Tor zurück. */
        VAULT,
        /** Eine verborgene Kammer hinter einer Geheimtür. */
        SECRET,
        /** Seit 3.3.1: die Dunkelkammer – kein Licht, und wer darin ist, den hüllt Finsternis ein; in der Mitte eine Truhe. */
        DARK,
        /** Seit 3.3.1: die Bibliothek der Tiefe – Bücherwände, und hinter einer davon ein Versteck, das ein herausragendes Buch öffnet. */
        LIBRARY,
        /** Seit 3.3.1: der Opferaltar – ein Blut- oder Goldopfer, und der Altar gibt einen Segen (einmal). */
        ALTAR,
        /** Seit 3.3.1: der Wunschbrunnen – eine Münze hinein, und vielleicht erfüllt er einen Wunsch (dreimal). */
        WELL
    }

    /** Die besonderen Räume (seit 3.3.1), reihum auf die Ebenen verteilt. */
    public static final List<Kind> SPECIAL = List.of(Kind.DARK, Kind.LIBRARY, Kind.ALTAR, Kind.WELL);

    /** Was zwischen zwei Feldern ist (keine Angabe: eine Mauer). */
    public enum Link {
        /** Ein Durchgang (ein Bogen in der Mauer). */
        ARCH,
        /** Gar keine Mauer: zwei Felder derselben Halle. */
        OPEN,
        /** Das große Tor in die Halle eines Wächters oder des Endgegners. */
        BOSS,
        /** Das Gitter hinter einem Wächter (zur Treppe) oder dem Endgegner (zur Schatzkammer): offen erst, wenn er fällt. */
        GATE,
        /** Eine Geheimtür. */
        SECRET
    }

    /** Ein Raum: die Felder (i0, j0) bis (i1, j1) der Ebene {@code floor}. */
    public static final class Room {
        public final int id;
        public final int floor;
        public int i0;
        public int j0;
        public int i1;
        public int j1;
        public Kind kind;
        /** Wie viele Räume vom Eingang der Ebene entfernt. */
        public int depth;
        /** Welche Spielart (Fallen, Spiegelwand; wird reihum vergeben, damit nicht jede Kammer gleich aussieht). */
        public int variant;
        /** Seit 3.2.6: wie der Raum gebaut ist. */
        public Form form = Form.BOX;
        /** Seit 3.2.6: welche Einrichtung (je Raumart, bei Kammern und Schreinen je Dungeonart verschieden). */
        public int furnish;
        /** Seit 3.2.6: wie hoch der Raum innen ist. */
        public int height = 7;

        Room(int id, int floor, int i, int j, Kind kind) {
            this.id = id;
            this.floor = floor;
            this.i0 = this.i1 = i;
            this.j0 = this.j1 = j;
            this.kind = kind;
        }

        public boolean covers(int i, int j) {
            return i >= this.i0 && i <= this.i1 && j >= this.j0 && j <= this.j1;
        }

        public int width() {
            return this.i1 - this.i0 + 1;
        }

        public int length() {
            return this.j1 - this.j0 + 1;
        }

        public int cells() {
            return this.width() * this.length();
        }

        @Override
        public String toString() {
            return this.kind + "@" + this.floor + ":" + this.i0 + "," + this.j0 + (this.i1 != this.i0 || this.j1 != this.j0 ? "-" + this.i1 + "," + this.j1 : "");
        }
    }

    public final long seed;
    /** Seit 3.2.6: die Bauform. */
    public final DungeonShape shape;
    /** Felder je Seite einer Ebene. */
    public final int grid;
    /** Wie viele Ebenen. */
    public final int floors;
    // ---- der Charakter des Dungeons
    /** Wie oft das Netz am jüngsten Zweig weiterwächst (hoch: lange Gänge; niedrig: viele Verzweigungen). */
    private final float branch;
    /** Wie oft zwei benachbarte Räume einen zweiten Durchgang bekommen (Rundwege). */
    private final float loops;
    /** Welcher Anteil der Felder belegt wird. */
    private final float fill;
    /** Höchstens so viele Hallen je Ebene. */
    private final int halls;
    /** Gewichte für Kammer, Wachraum, Fallenraum und Gang. */
    private final int[] weights;

    /** Der Raum in jedem Feld (Ebene, i, j) – oder −1. */
    private final int[][][] roomAt;
    /** Was zwischen dem Feld (i, j) und seinem östlichen bzw. südlichen Nachbarn ist. */
    private final Link[][][] east;
    private final Link[][][] south;
    private final List<Room> rooms = new ArrayList<>();
    /** Je Ebene (außer der untersten) das Feld der Treppe hinab; darunter liegt das Feld ihres Fußes. */
    private final int[][] stairs;

    private DungeonPlan(long seed, RandomSource random) {
        this.seed = seed;
        DungeonShape[] shapes = DungeonShape.values();
        this.shape = shapes[random.nextInt(shapes.length)];
        int g = this.shape.minGrid + random.nextInt(this.shape.maxGrid - this.shape.minGrid + 1);
        // Ring, Palast, Zitadelle und Inseln brauchen eine Mitte (ungerade Seitenlänge)
        if (g % 2 == 0 && (this.shape == DungeonShape.RING || this.shape == DungeonShape.PALACE || this.shape == DungeonShape.CITADEL
                || this.shape == DungeonShape.ISLANDS)) {
            g--;
        }
        this.grid = g;
        this.floors = this.shape.minFloors + random.nextInt(this.shape.maxFloors - this.shape.minFloors + 1);
        float branch = 0.45f + random.nextFloat() * 0.4f;
        float loops = 0.04f + random.nextFloat() * 0.14f;
        float fill = 0.5f + random.nextFloat() * 0.14f;
        int halls = 2 + random.nextInt(5);
        int[] weights = {20 + random.nextInt(21), 15 + random.nextInt(21), 15 + random.nextInt(16), 10 + random.nextInt(26)};
        switch (this.shape) {
            case LABYRINTH -> {
                branch = 0.9f + random.nextFloat() * 0.08f;
                loops = 0.02f + random.nextFloat() * 0.03f;
                fill = 0.8f + random.nextFloat() * 0.1f;
                halls = 1 + random.nextInt(2);
                weights = new int[] {9 + random.nextInt(6), 6 + random.nextInt(5), 8 + random.nextInt(6), 70 + random.nextInt(10)};
            }
            case CAVES -> {
                branch = 0.4f + random.nextFloat() * 0.3f;
                loops = 0.18f + random.nextFloat() * 0.15f;
                fill = 0.85f;
                halls = 4 + random.nextInt(5);
            }
            case TOWER -> {
                fill = 0.75f + random.nextFloat() * 0.15f;
                halls = 1 + random.nextInt(2);
            }
            case ISLANDS -> {
                branch = 0.35f + random.nextFloat() * 0.3f;
                loops = 0.08f + random.nextFloat() * 0.12f;
                fill = 0.75f;
                halls = 0;
            }
            case PALACE, CITADEL -> fill = 0.6f + random.nextFloat() * 0.15f;
            default -> { }
        }
        this.branch = branch;
        this.loops = loops;
        this.fill = fill;
        this.halls = halls;
        this.weights = weights;
        this.roomAt = new int[this.floors][this.grid][this.grid];
        this.east = new Link[this.floors][this.grid][this.grid];
        this.south = new Link[this.floors][this.grid][this.grid];
        this.stairs = new int[this.floors - 1][];
        for (int[][] floor : this.roomAt) {
            for (int[] row : floor) {
                java.util.Arrays.fill(row, -1);
            }
        }
    }

    /** Die Spalte der Ankunft (oberste Ebene, Mitte des Nordrands). */
    public int startI() {
        return this.grid / 2;
    }

    public List<Room> rooms() {
        return this.rooms;
    }

    /** Die Räume einer Ebene. */
    public List<Room> rooms(int floor) {
        List<Room> list = new ArrayList<>();
        for (Room room : this.rooms) {
            if (room.floor == floor) {
                list.add(room);
            }
        }
        return list;
    }

    public @Nullable Room roomAt(int floor, int i, int j) {
        if (floor < 0 || floor >= this.floors || i < 0 || j < 0 || i >= this.grid || j >= this.grid) {
            return null;
        }
        int id = this.roomAt[floor][i][j];
        return id < 0 ? null : this.rooms.get(id);
    }

    /** Was zwischen dem Feld (i, j) und seinem Nachbarn in Richtung {@code dir} ist ({@code null}: eine Mauer oder kein Nachbar). */
    public @Nullable Link link(int floor, int i, int j, Direction dir) {
        int ni = i + dir.getStepX();
        int nj = j + dir.getStepZ();
        if (floor < 0 || floor >= this.floors || i < 0 || j < 0 || i >= this.grid || j >= this.grid || ni < 0 || nj < 0 || ni >= this.grid
                || nj >= this.grid) {
            return null;
        }
        return switch (dir) {
            case EAST -> this.east[floor][i][j];
            case WEST -> this.east[floor][ni][nj];
            case SOUTH -> this.south[floor][i][j];
            case NORTH -> this.south[floor][ni][nj];
            default -> null;
        };
    }

    private void setLink(int floor, int i, int j, Direction dir, @Nullable Link link) {
        int ni = i + dir.getStepX();
        int nj = j + dir.getStepZ();
        if (ni < 0 || nj < 0 || ni >= this.grid || nj >= this.grid || i < 0 || j < 0 || i >= this.grid || j >= this.grid) {
            return;
        }
        switch (dir) {
            case EAST -> this.east[floor][i][j] = link;
            case WEST -> this.east[floor][ni][nj] = link;
            case SOUTH -> this.south[floor][i][j] = link;
            case NORTH -> this.south[floor][ni][nj] = link;
            default -> { }
        }
    }

    /** Das Feld der Treppe hinab auf der Ebene {@code floor} (die unterste hat keine). */
    public int @Nullable [] stairs(int floor) {
        return floor >= 0 && floor < this.floors - 1 ? this.stairs[floor] : null;
    }

    public @Nullable Room first(Kind kind) {
        for (Room room : this.rooms) {
            if (room.kind == kind) {
                return room;
            }
        }
        return null;
    }

    /** Die Halle des Wächters (oder auf der untersten Ebene des Endgegners) dieser Ebene. */
    public @Nullable Room lair(int floor) {
        for (Room room : this.rooms) {
            if (room.floor == floor && (room.kind == Kind.LAIR || room.kind == Kind.BOSS)) {
                return room;
            }
        }
        return null;
    }

    /** Der Eingang dieser Ebene (oben die Ankunft, sonst der Fuß der Treppe). */
    public @Nullable Room entry(int floor) {
        for (Room room : this.rooms) {
            if (room.floor == floor && (room.kind == Kind.START || room.kind == Kind.LANDING)) {
                return room;
            }
        }
        return null;
    }

    /**
     * Das Gitter hinter der Halle des Wächters der Ebene {@code floor}: das Feld der Halle davor und die Richtung hindurch (zur Treppe
     * oder zur Schatzkammer) – oder {@code null}.
     */
    public @Nullable GateSpot gate(int floor) {
        return this.linkOf(floor, Link.GATE);
    }

    /** Seit 3.2.6: das große Tor in die Halle des Wächters – das Feld davor (außerhalb der Halle) und die Richtung hinein. */
    public @Nullable GateSpot bossDoor(int floor) {
        for (int i = 0; i < this.grid; i++) {
            for (int j = 0; j < this.grid; j++) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    if (this.link(floor, i, j, dir) == Link.BOSS) {
                        Room here = this.roomAt(floor, i, j);
                        if (here == null || here.kind != Kind.LAIR && here.kind != Kind.BOSS) {
                            return new GateSpot(i, j, dir);
                        }
                    }
                }
            }
        }
        return null;
    }

    private @Nullable GateSpot linkOf(int floor, Link wanted) {
        for (int i = 0; i < this.grid; i++) {
            for (int j = 0; j < this.grid; j++) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    if (this.link(floor, i, j, dir) == wanted) {
                        Room here = this.roomAt(floor, i, j);
                        if (here != null && (here.kind == Kind.LAIR || here.kind == Kind.BOSS)) {
                            return new GateSpot(i, j, dir);
                        }
                    }
                }
            }
        }
        return null;
    }

    /** Wo ein Gitter (oder ein Tor) steht: im Feld (i, j), zur Seite {@code dir}. */
    public record GateSpot(int i, int j, Direction dir) {}

    /** Für das Protokoll: wie groß und welcher Art. */
    public String describe() {
        return this.shape.id() + ", " + this.grid + "×" + this.grid + " Felder, " + this.floors + " Ebenen, " + this.rooms.size() + " Räume (Zweige "
                + Math.round(this.branch * 100) + " %, Rundwege " + Math.round(this.loops * 100) + " %, Hallen ≤ " + this.halls + ")";
    }

    // =====================================================================================
    // Planen
    // =====================================================================================

    private static final Map<Long, DungeonPlan> CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    /** Der Grundriss zu diesem Samen (einmal geplant, dann gemerkt). */
    public static DungeonPlan of(long seed) {
        if (CACHE.size() > 64) {
            CACHE.clear();
        }
        return CACHE.computeIfAbsent(seed, DungeonPlan::create);
    }

    public static DungeonPlan create(long seed) {
        RandomSource random = RandomSource.create(seed ^ 0x5DEECE66DL);
        DungeonPlan plan = new DungeonPlan(seed, random);
        int[] origin = {plan.startI(), START_J};
        for (int f = 0; f < plan.floors; f++) {
            origin = plan.floor(f, origin, random);
            plan.specials(f);
        }
        return plan;
    }

    /**
     * Die besonderen Räume (seit 3.3.1): Auf der obersten Ebene wird eine schlichte Kammer (ein Feld, eine kleine Form ohne etwas in der
     * Mitte) zu einem davon, auf jeder weiteren werden es zwei – reihum Dunkelkammer, Bibliothek, Opferaltar, Wunschbrunnen, von einem
     * Anfang, den der Samen bestimmt. Mit eigenem Zufall: Am übrigen Plan ändert sich nichts.
     */
    private void specials(int f) {
        RandomSource random = RandomSource.create(this.seed ^ 0x3301_5EC1A1L ^ f * 0x9E3779B9L);
        List<Room> candidates = new ArrayList<>();
        for (Room room : this.rooms) {
            if (room.floor == f && room.kind == Kind.CHAMBER && room.i0 == room.i1 && room.j0 == room.j1 && DungeonForms.SMALL.contains(room.form)
                    && !room.form.center) {
                candidates.add(room);
            }
        }
        int want = Math.min(candidates.size(), f == 0 ? 1 : 2);
        int start = (int) Math.floorMod(this.seed >>> 7, (long) SPECIAL.size());
        for (int k = 0; k < want; k++) {
            Room room = candidates.remove(random.nextInt(candidates.size()));
            room.kind = SPECIAL.get(Math.floorMod(start + this.specialCount, SPECIAL.size()));
            room.furnish = 0;
            this.specialCount++;
        }
    }

    /** Wie viele besondere Räume der Plan schon hat (für die Reihe). */
    private int specialCount;

    /** Was eine Bauform auf einer Ebene vorgibt: Felder, die frei bleiben müssen, und vorgefertigte Hallen. */
    private static final class Frame {
        /** Felder, auf die weder die Halle des Wächters noch die Treppe darf (Hof, Ringe, Bergfried). */
        final boolean[][] blocked;
        /** Felder, in die das Netz nicht wachsen darf. */
        final boolean[][] closed;
        /** Zu welchem Bereich ein Feld gehört (Zitadelle: Rundwege nur innerhalb eines Bereichs); −1: egal. */
        final int[][] region;
        /** Vorgefertigte Hallen: (i0, j0, i1, j1) und ihre Form. */
        final List<int[]> halls = new ArrayList<>();
        final List<Form> hallForms = new ArrayList<>();

        Frame(int g) {
            this.blocked = new boolean[g][g];
            this.closed = new boolean[g][g];
            this.region = new int[g][g];
            for (int[] row : this.region) {
                java.util.Arrays.fill(row, -1);
            }
        }
    }

    /** Plant die Ebene {@code f} vom Feld {@code origin} aus; gibt das Feld der Treppe hinab zurück. */
    private int[] floor(int f, int[] origin, RandomSource random) {
        int g = this.grid;
        boolean last = f == this.floors - 1;
        // die Halle des Wächters (zwei Felder, längs oder quer) bzw. des Endgegners (2 × 2) und dahinter Treppe bzw. Schatzkammer
        int w;
        int l;
        if (last) {
            w = 2;
            l = 2;
        } else if (random.nextBoolean()) {
            w = 2;
            l = 1;
        } else {
            w = 1;
            l = 2;
        }
        Frame frame = this.frame(origin);
        int[][] spot = this.shape == DungeonShape.PALACE ? this.palaceLair(origin, w, l) : null;
        if (spot == null) {
            spot = this.lairSpot(origin, w, l, frame.blocked, random);
        }
        int[] lair = spot[0];
        int[] beyond = spot[1];
        boolean[][] reserved = new boolean[g][g];
        for (int di = 0; di < w; di++) {
            for (int dj = 0; dj < l; dj++) {
                reserved[lair[0] + di][lair[1] + dj] = true;
            }
        }
        reserved[beyond[0]][beyond[1]] = true;
        boolean[][] used = new boolean[g][g];
        // die vorgefertigten Hallen belegen ihre Felder
        for (int[] h : frame.halls) {
            for (int i = h[0]; i <= h[2]; i++) {
                for (int j = h[1]; j <= h[3]; j++) {
                    used[i][j] = true;
                    if (i < h[2]) {
                        this.setLink(f, i, j, Direction.EAST, Link.OPEN);
                    }
                    if (j < h[3]) {
                        this.setLink(f, i, j, Direction.SOUTH, Link.OPEN);
                    }
                }
            }
        }
        used[origin[0]][origin[1]] = true;
        switch (this.shape) {
            case RING, TOWER -> this.growRing(f, origin, used, reserved, frame, random);
            case CITADEL -> this.growCitadel(f, origin, used, reserved, frame, random);
            case PALACE -> this.growPalace(f, origin, used, reserved, frame, lair, random);
            case CAVES -> this.growCaves(f, origin, used, reserved, frame, random);
            case ISLANDS -> this.growIslands(f, origin, used, reserved, random);
            default -> this.grow(f, List.of(origin), used, reserved, frame.closed, this.target(w, l, 0), this.branch, random);
        }
        // Rundwege (nicht zwischen den Bereichen einer Zitadelle, nicht zwischen Inseln)
        if (this.shape != DungeonShape.ISLANDS) {
            for (int i = 0; i < g; i++) {
                for (int j = 0; j < g; j++) {
                    if (!used[i][j]) {
                        continue;
                    }
                    for (Direction dir : new Direction[] {Direction.EAST, Direction.SOUTH}) {
                        int ni = i + dir.getStepX();
                        int nj = j + dir.getStepZ();
                        if (ni < g && nj < g && used[ni][nj] && this.link(f, i, j, dir) == null && frame.region[i][j] == frame.region[ni][nj]
                                && random.nextFloat() < this.loops) {
                            this.setLink(f, i, j, dir, Link.ARCH);
                        }
                    }
                }
            }
        }
        int[][] depth = this.depths(f, used, origin);
        this.connectLair(f, used, depth, lair, w, l, reserved);
        depth = this.depths(f, used, origin);
        // die vorgefertigten Hallen werden Räume
        for (int k = 0; k < frame.halls.size(); k++) {
            int[] h = frame.halls.get(k);
            Room hall = new Room(this.rooms.size(), f, h[0], h[1], Kind.HALL);
            hall.i1 = h[2];
            hall.j1 = h[3];
            hall.form = frame.hallForms.get(k);
            hall.depth = Math.max(0, depth[h[0]][h[1]]);
            this.rooms.add(hall);
            for (int i = h[0]; i <= h[2]; i++) {
                for (int j = h[1]; j <= h[3]; j++) {
                    this.roomAt[f][i][j] = hall.id;
                }
            }
        }
        // die übrigen Räume
        boolean shrine = false;
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                if (!used[i][j] || this.roomAt[f][i][j] >= 0) {
                    continue;
                }
                Kind kind;
                if (i == origin[0] && j == origin[1]) {
                    kind = f == 0 ? Kind.START : Kind.LANDING;
                } else if (this.shape == DungeonShape.ISLANDS && Math.floorMod(i - origin[0], 2) + Math.floorMod(j - origin[1], 2) == 1) {
                    kind = Kind.PASSAGE;                                 // die Brücken zwischen den Inseln
                } else if (this.doors(f, i, j) == 1) {
                    float roll = random.nextFloat();
                    if (!shrine && roll < 0.18f) {
                        kind = Kind.SHRINE;
                        shrine = true;
                    } else {
                        kind = roll < 0.6f ? Kind.TREASURE : Kind.TRAP;
                    }
                } else {
                    int total = this.weights[0] + this.weights[1] + this.weights[2] + this.weights[3];
                    int roll = random.nextInt(total);
                    kind = roll < this.weights[0] ? Kind.CHAMBER : roll < this.weights[0] + this.weights[1] ? Kind.GUARD
                            : roll < this.weights[0] + this.weights[1] + this.weights[2] ? Kind.TRAP : Kind.PASSAGE;
                    if (this.shape == DungeonShape.ISLANDS && kind == Kind.PASSAGE) {
                        kind = Kind.CHAMBER;                             // eine Insel ist kein Gang
                    }
                }
                Room room = new Room(this.rooms.size(), f, i, j, kind);
                room.depth = Math.max(0, depth[i][j]);
                this.rooms.add(room);
                this.roomAt[f][i][j] = room.id;
            }
        }
        this.mirror(f, random);
        this.mergeHalls(f, random);
        if (this.shape == DungeonShape.PALACE) {
            this.axisHalls(f, origin[0]);
        }
        // die Halle des Wächters (oder des Endgegners) und was dahinter liegt
        Room hall = new Room(this.rooms.size(), f, lair[0], lair[1], last ? Kind.BOSS : Kind.LAIR);
        hall.i1 = lair[0] + w - 1;
        hall.j1 = lair[1] + l - 1;
        hall.depth = 90;
        this.rooms.add(hall);
        for (int di = 0; di < w; di++) {
            for (int dj = 0; dj < l; dj++) {
                this.roomAt[f][lair[0] + di][lair[1] + dj] = hall.id;
                if (di + 1 < w) {
                    this.setLink(f, lair[0] + di, lair[1] + dj, Direction.EAST, Link.OPEN);
                }
                if (dj + 1 < l) {
                    this.setLink(f, lair[0] + di, lair[1] + dj, Direction.SOUTH, Link.OPEN);
                }
            }
        }
        Room after = new Room(this.rooms.size(), f, beyond[0], beyond[1], last ? Kind.VAULT : Kind.STAIRS);
        after.depth = 99;
        this.rooms.add(after);
        this.roomAt[f][beyond[0]][beyond[1]] = after.id;
        int[] beside = beside(lair, w, l, beyond);
        this.setLink(f, beside[0], beside[1], direction(beyond[0] - beside[0], beyond[1] - beside[1]), Link.GATE);
        if (!last) {
            this.stairs[f] = beyond;
        }
        if (this.shape != DungeonShape.ISLANDS) {
            this.secrets(f, random);
        }
        this.variants(f, random);
        return last ? origin : beyond;
    }

    /** Wie viele Felder das Netz belegen soll (ohne die Halle des Wächters und das Feld dahinter, ohne {@code taken}). */
    private int target(int w, int l, int taken) {
        return Math.max(12, Math.round(this.fill * this.grid * this.grid) - (w * l + 1) - taken);
    }

    // =====================================================================================
    // Die Bauformen
    // =====================================================================================

    /** Was die Bauform auf jeder Ebene gleich vorgibt (Hof, Atrium, Ringe, Bergfried). */
    private Frame frame(int[] origin) {
        int g = this.grid;
        Frame frame = new Frame(g);
        switch (this.shape) {
            case RING, TOWER -> {
                int size = this.shape == DungeonShape.TOWER ? (g >= 9 ? 3 : 2) : g >= 18 ? 4 : 3;
                int c0 = (g - size) / 2;
                int c1 = c0 + size - 1;
                frame.halls.add(new int[] {c0, c0, c1, c1});
                frame.hallForms.add(this.shape == DungeonShape.TOWER ? Form.ATRIUM : Form.COURT);
                for (int i = c0 - 1; i <= c1 + 1; i++) {
                    for (int j = c0 - 1; j <= c1 + 1; j++) {
                        if (i >= 0 && j >= 0 && i < g && j < g) {
                            frame.blocked[i][j] = true;
                        }
                    }
                }
            }
            case CITADEL -> {
                int size = g >= 17 ? 3 : 2;
                int k0 = (g - size) / 2;
                int k1 = k0 + size - 1;
                int ring = Math.max(2, (k0 - 1) / 2 + 1);
                int r0 = k0 - ring;
                int r1 = k1 + ring;
                frame.halls.add(new int[] {k0, k0, k1, k1});
                frame.hallForms.add(Form.KEEP);
                for (int i = 0; i < g; i++) {
                    for (int j = 0; j < g; j++) {
                        boolean outer = i == 0 || j == 0 || i == g - 1 || j == g - 1;
                        boolean inner = i >= r0 && i <= r1 && j >= r0 && j <= r1 && (i == r0 || i == r1 || j == r0 || j == r1);
                        boolean keep = i >= k0 && i <= k1 && j >= k0 && j <= k1;
                        frame.blocked[i][j] = outer || inner || keep;
                        frame.region[i][j] = i > r0 && i < r1 && j > r0 && j < r1 ? 2 : i >= r0 && i <= r1 && j >= r0 && j <= r1 ? 1 : 0;
                        if (inner) {
                            frame.region[i][j] = 1;
                        }
                        if (keep) {
                            frame.region[i][j] = 3;
                        }
                    }
                }
            }
            default -> { }
        }
        return frame;
    }

    /**
     * Das Netz wächst von {@code seeds} aus: meist am jüngsten Zweig weiter (lange Gänge), manchmal an einem zufälligen (Verzweigungen),
     * bis {@code target} Felder neu belegt sind. Nie auf reservierte oder gesperrte Felder.
     */
    private int grow(int f, List<int[]> seeds, boolean[][] used, boolean[][] reserved, boolean[][] closed, int target, float branch,
            RandomSource random) {
        int g = this.grid;
        List<int[]> active = new ArrayList<>();
        for (int[] seed : seeds) {
            active.add(seed);
            used[seed[0]][seed[1]] = true;
        }
        int count = 0;
        while (!active.isEmpty() && count < target) {
            int index = random.nextFloat() < branch ? active.size() - 1 : random.nextInt(active.size());
            int[] cell = active.get(index);
            List<Direction> free = new ArrayList<>();
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                int ni = cell[0] + dir.getStepX();
                int nj = cell[1] + dir.getStepZ();
                if (ni >= 0 && nj >= 0 && ni < g && nj < g && !used[ni][nj] && !reserved[ni][nj] && !closed[ni][nj]) {
                    free.add(dir);
                }
            }
            if (free.isEmpty()) {
                active.remove(index);
                continue;
            }
            Direction dir = free.get(random.nextInt(free.size()));
            int[] next = {cell[0] + dir.getStepX(), cell[1] + dir.getStepZ()};
            used[next[0]][next[1]] = true;
            this.setLink(f, cell[0], cell[1], dir, Link.ARCH);
            active.add(next);
            count++;
        }
        return count;
    }

    /** Ein kürzester Weg durch freie Felder von {@code from} bis an ein Feld, das {@code goal} erfüllt; alle Felder darauf werden belegt. */
    private boolean connect(int f, int[] from, boolean[][] used, boolean[][] reserved, boolean[][] allowed, CellTest goal) {
        int g = this.grid;
        if (goal.test(from[0], from[1])) {
            return true;
        }
        int[][][] prev = new int[g][g][];
        boolean[][] seen = new boolean[g][g];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(from);
        seen[from[0]][from[1]] = true;
        int[] end = null;
        while (!queue.isEmpty() && end == null) {
            int[] c = queue.poll();
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                int ni = c[0] + dir.getStepX();
                int nj = c[1] + dir.getStepZ();
                if (ni < 0 || nj < 0 || ni >= g || nj >= g || seen[ni][nj] || reserved[ni][nj]) {
                    continue;
                }
                if (goal.test(ni, nj)) {
                    prev[ni][nj] = c;
                    end = new int[] {ni, nj};
                    break;
                }
                if (!allowed[ni][nj]) {
                    continue;
                }
                seen[ni][nj] = true;
                prev[ni][nj] = c;
                queue.add(new int[] {ni, nj});
            }
        }
        if (end == null) {
            return false;
        }
        int[] c = end;
        while (c[0] != from[0] || c[1] != from[1]) {
            int[] p = prev[c[0]][c[1]];
            used[c[0]][c[1]] = true;
            this.setLink(f, p[0], p[1], direction(c[0] - p[0], c[1] - p[1]), Link.ARCH);
            c = p;
        }
        return true;
    }

    @FunctionalInterface
    private interface CellTest {
        boolean test(int i, int j);
    }

    /** Ring (und Turm): der Ring um den Hof bzw. das Atrium, Durchgänge in alle vier Richtungen, der Weg vom Eingang, dann das Netz. */
    private void growRing(int f, int[] origin, boolean[][] used, boolean[][] reserved, Frame frame, RandomSource random) {
        int g = this.grid;
        int[] hall = frame.halls.get(0);
        int c0 = hall[0];
        int c1 = hall[2];
        List<int[]> ring = new ArrayList<>();
        // der Ring, im Uhrzeigersinn
        for (int i = c0 - 1; i <= c1 + 1; i++) {
            ring.add(new int[] {i, c0 - 1});
        }
        for (int j = c0; j <= c1 + 1; j++) {
            ring.add(new int[] {c1 + 1, j});
        }
        for (int i = c1; i >= c0 - 1; i--) {
            ring.add(new int[] {i, c1 + 1});
        }
        for (int j = c1; j >= c0; j--) {
            ring.add(new int[] {c0 - 1, j});
        }
        for (int k = 0; k < ring.size(); k++) {
            int[] a = ring.get(k);
            int[] b = ring.get((k + 1) % ring.size());
            used[a[0]][a[1]] = true;
            this.setLink(f, a[0], a[1], direction(b[0] - a[0], b[1] - a[1]), Link.ARCH);
        }
        // vier Tore in den Hof: in der Mitte jeder Seite
        int mid = (c0 + c1) / 2;
        this.setLink(f, mid, c0 - 1, Direction.SOUTH, Link.ARCH);
        this.setLink(f, mid, c1 + 1, Direction.NORTH, Link.ARCH);
        this.setLink(f, c0 - 1, mid, Direction.EAST, Link.ARCH);
        this.setLink(f, c1 + 1, mid, Direction.WEST, Link.ARCH);
        // vom Eingang auf dem kürzesten Weg zum Ring
        boolean[][] allowed = new boolean[g][g];
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                allowed[i][j] = !frame.blocked[i][j];
            }
        }
        boolean[][] inRing = new boolean[g][g];
        for (int[] r : ring) {
            inRing[r[0]][r[1]] = true;
        }
        this.connect(f, origin, used, reserved, allowed, (i, j) -> inRing[i][j]);
        List<int[]> seeds = new ArrayList<>(ring);
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                if (used[i][j] && !frame.blocked[i][j]) {
                    seeds.add(new int[] {i, j});
                }
            }
        }
        boolean[][] closed = new boolean[g][g];
        for (int i = c0; i <= c1; i++) {
            for (int j = c0; j <= c1; j++) {
                closed[i][j] = true;
            }
        }
        this.grow(f, seeds, used, reserved, closed, this.target(2, 1, count(used)), this.branch, random);
    }

    /**
     * Zitadelle: der äußere Mauerring (am Rand), der innere Ring um den Bergfried; von außen nach innen führen nur zwei Tore, vom inneren
     * Ring in den Bergfried eines. Zwischen den Ringen wachsen Räume, die nur an ihrem eigenen Ring hängen.
     */
    private void growCitadel(int f, int[] origin, boolean[][] used, boolean[][] reserved, Frame frame, RandomSource random) {
        int g = this.grid;
        int[] keep = frame.halls.get(0);
        int k0 = keep[0];
        int k1 = keep[2];
        int ring = Math.max(2, (k0 - 1) / 2 + 1);
        int r0 = k0 - ring;
        int r1 = k1 + ring;
        this.loop(f, used, 0, 0, g - 1, g - 1, reserved);
        this.loop(f, used, r0, r0, r1, r1, reserved);
        int mid = g / 2;
        Direction[] sides = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        int first = random.nextInt(4);
        // zwei Tore vom äußeren zum inneren Ring (möglichst gegenüber), eines in den Bergfried (quer dazu)
        int gates = 0;
        for (int k : new int[] {0, 2, 1, 3}) {
            if (gates >= 2) {
                break;
            }
            Direction side = sides[(first + k) % 4];
            int[] start = switch (side) {
                case NORTH -> new int[] {mid, 0};
                case SOUTH -> new int[] {mid, g - 1};
                case WEST -> new int[] {0, mid};
                default -> new int[] {g - 1, mid};
            };
            if (this.radial(f, used, reserved, start, side.getOpposite(), (i, j) -> frame.region[i][j] == 1)) {
                gates++;
            }
        }
        int keepFirst = (first + 1 + random.nextInt(2) * 2) % 4;
        for (int k = 0; k < 4; k++) {
            Direction side = sides[(keepFirst + k) % 4];
            int[] start = switch (side) {
                case NORTH -> new int[] {mid, r0};
                case SOUTH -> new int[] {mid, r1};
                case WEST -> new int[] {r0, mid};
                default -> new int[] {r1, mid};
            };
            if (this.radial(f, used, reserved, start, side.getOpposite(), (i, j) -> frame.region[i][j] == 3)) {
                break;
            }
        }
        // der Eingang hängt an seinem Ring (wenn er nicht schon darauf liegt)
        boolean[][] allowed = new boolean[g][g];
        int home = frame.region[origin[0]][origin[1]];
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                allowed[i][j] = frame.region[i][j] == home && !frame.blocked[i][j];
            }
        }
        int ringRegion = home == 2 ? 1 : 0;
        if (!used[origin[0]][origin[1]] || !frame.blocked[origin[0]][origin[1]]) {
            boolean[][] ringCells = new boolean[g][g];
            for (int i = 0; i < g; i++) {
                for (int j = 0; j < g; j++) {
                    ringCells[i][j] = used[i][j] && frame.blocked[i][j] && frame.region[i][j] != 3
                            && (home == 0 ? (i == 0 || j == 0 || i == g - 1 || j == g - 1) : frame.region[i][j] == ringRegion);
                }
            }
            this.connect(f, origin, used, reserved, allowed, (i, j) -> ringCells[i][j]);
        }
        // die Räume zwischen den Ringen: jeder Bereich wächst nur von seinem Ring aus
        for (int region : new int[] {0, 2}) {
            boolean[][] closed = new boolean[g][g];
            List<int[]> seeds = new ArrayList<>();
            for (int i = 0; i < g; i++) {
                for (int j = 0; j < g; j++) {
                    closed[i][j] = frame.region[i][j] != region || frame.blocked[i][j];
                    boolean seed = used[i][j] && (region == 0 ? (i == 0 || j == 0 || i == g - 1 || j == g - 1) && frame.region[i][j] == 0
                            : frame.region[i][j] == 1);
                    if (seed || used[i][j] && frame.region[i][j] == region && !frame.blocked[i][j]) {
                        seeds.add(new int[] {i, j});
                    }
                }
            }
            if (region == 2) {
                // im inneren Bereich wachsen die Räume vom inneren Ring nach innen
                for (int i = 0; i < g; i++) {
                    for (int j = 0; j < g; j++) {
                        if (frame.region[i][j] == 2 && !frame.blocked[i][j]) {
                            closed[i][j] = false;
                        }
                    }
                }
            }
            int free = 0;
            for (int i = 0; i < g; i++) {
                for (int j = 0; j < g; j++) {
                    if (!closed[i][j] && !used[i][j]) {
                        free++;
                    }
                }
            }
            this.grow(f, seeds, used, reserved, closed, Math.round(free * this.fill), this.branch, random);
        }
    }

    /** Ein Ring aus Durchgängen (die Felder am Rand des Rechtecks), wo nichts reserviert ist. */
    private void loop(int f, boolean[][] used, int a0, int b0, int a1, int b1, boolean[][] reserved) {
        List<int[]> cells = new ArrayList<>();
        for (int i = a0; i <= a1; i++) {
            cells.add(new int[] {i, b0});
        }
        for (int j = b0 + 1; j <= b1; j++) {
            cells.add(new int[] {a1, j});
        }
        for (int i = a1 - 1; i >= a0; i--) {
            cells.add(new int[] {i, b1});
        }
        for (int j = b1 - 1; j > b0; j--) {
            cells.add(new int[] {a0, j});
        }
        for (int k = 0; k < cells.size(); k++) {
            int[] a = cells.get(k);
            int[] b = cells.get((k + 1) % cells.size());
            if (reserved[a[0]][a[1]]) {
                continue;
            }
            used[a[0]][a[1]] = true;
            if (!reserved[b[0]][b[1]]) {
                this.setLink(f, a[0], a[1], direction(b[0] - a[0], b[1] - a[1]), Link.ARCH);
            }
        }
    }

    /** Ein gerader Weg von {@code start} in Richtung {@code in}, bis ein Feld erreicht ist, das {@code stop} erfüllt (dann: wahr). */
    private boolean radial(int f, boolean[][] used, boolean[][] reserved, int[] start, Direction in, CellTest stop) {
        int i = start[0];
        int j = start[1];
        for (int guard = 0; guard < this.grid; guard++) {
            int ni = i + in.getStepX();
            int nj = j + in.getStepZ();
            if (ni < 0 || nj < 0 || ni >= this.grid || nj >= this.grid || reserved[i][j] || reserved[ni][nj]) {
                return false;
            }
            used[ni][nj] = true;
            this.setLink(f, i, j, in, Link.ARCH);
            if (stop.test(ni, nj)) {
                return true;
            }
            i = ni;
            j = nj;
        }
        return false;
    }

    /**
     * Palast: die Achse vom Eingang zur Halle des Wächters (alle Felder belegt), links davon wachsen die Flügel, rechts stehen sie
     * spiegelgleich.
     */
    private void growPalace(int f, int[] origin, boolean[][] used, boolean[][] reserved, Frame frame, int[] lair, RandomSource random) {
        int g = this.grid;
        int a = origin[0];
        int step = lair[1] > origin[1] ? 1 : -1;
        List<int[]> axis = new ArrayList<>();
        for (int j = origin[1]; j != lair[1] && j >= 0 && j < g; j += step) {
            if (reserved[a][j]) {
                break;
            }
            used[a][j] = true;
            axis.add(new int[] {a, j});
            int nj = j + step;
            if (nj >= 0 && nj < g && !reserved[a][nj]) {
                this.setLink(f, a, j, step > 0 ? Direction.SOUTH : Direction.NORTH, Link.ARCH);
            }
        }
        boolean[][] closed = new boolean[g][g];
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                closed[i][j] = i >= a;
            }
        }
        int half = Math.round(this.fill * a * g * 0.9f);
        this.grow(f, axis, used, reserved, closed, half, this.branch, random);
        // spiegeln: erst die Felder, dann die Durchgänge
        for (int i = 0; i < a; i++) {
            for (int j = 0; j < g; j++) {
                int mi = 2 * a - i;
                if (mi < g && used[i][j] && !reserved[mi][j]) {
                    used[mi][j] = true;
                }
            }
        }
        for (int i = 0; i < a; i++) {
            for (int j = 0; j < g; j++) {
                int mi = 2 * a - i;
                if (mi >= g || !used[i][j] || reserved[mi][j]) {
                    continue;
                }
                Link south = this.link(f, i, j, Direction.SOUTH);
                if (south != null && j + 1 < g && !reserved[mi][j + 1]) {
                    this.setLink(f, mi, j, Direction.SOUTH, south);
                }
                Link east = this.link(f, i, j, Direction.EAST);
                int wi = mi - 1;
                if (east != null && wi >= 0 && !reserved[wi][j] && (used[wi][j] || wi == a)) {
                    this.setLink(f, mi, j, Direction.WEST, east);
                }
            }
        }
        // was die Spiegelung abgeschnitten hat (am Tor des Wächters), hängt wieder an – Runde um Runde, solange noch etwas dazukommt
        boolean changed = true;
        while (changed) {
            changed = false;
            int[][] depth = this.depths(f, used, origin);
            for (int i = 0; i < g; i++) {
                for (int j = 0; j < g; j++) {
                    if (!used[i][j] || depth[i][j] >= 0) {
                        continue;
                    }
                    for (Direction dir : Direction.Plane.HORIZONTAL) {
                        int ni = i + dir.getStepX();
                        int nj = j + dir.getStepZ();
                        if (ni >= 0 && nj >= 0 && ni < g && nj < g && used[ni][nj] && depth[ni][nj] >= 0) {
                            this.setLink(f, i, j, dir, Link.ARCH);
                            changed = true;
                            break;
                        }
                    }
                }
            }
        }
        // was dann noch abgeschnitten ist, fällt weg
        int[][] depth = this.depths(f, used, origin);
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                if (used[i][j] && depth[i][j] < 0) {
                    used[i][j] = false;
                    for (Direction dir : Direction.Plane.HORIZONTAL) {
                        this.setLink(f, i, j, dir, null);
                    }
                }
            }
        }
    }

    /** Palast: die Halle des Wächters liegt am anderen Ende der Achse, die Treppe (bzw. die Schatzkammer) dahinter auf der Achse. */
    private int @Nullable [][] palaceLair(int[] origin, int w, int l) {
        int g = this.grid;
        int a = origin[0];
        boolean south = origin[1] < g / 2;
        int far = south ? g - 1 : 0;
        // die Halle: auf der Achse (bei 2 × 2 nach Osten verbreitert), direkt vor dem Feld dahinter
        int lj = south ? far - l : far + 1;
        int li = w == 2 ? Math.min(a, g - 2) : a;
        if (lj < 1 || lj + l > g - 1 + (south ? 0 : 1) || Math.abs(lj - origin[1]) < 3) {
            return null;
        }
        return new int[][] {{li, lj}, {a, far}};
    }

    /** Höhlen: wo Höhlen sein können (eine wolkige Fläche), darin das Netz, dazu viele Rundwege und große Grotten. */
    private void growCaves(int f, int[] origin, boolean[][] used, boolean[][] reserved, Frame frame, RandomSource random) {
        int g = this.grid;
        boolean[][] cave = new boolean[g][g];
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                cave[i][j] = random.nextFloat() < 0.58f;
            }
        }
        for (int round = 0; round < 4; round++) {
            boolean[][] next = new boolean[g][g];
            for (int i = 0; i < g; i++) {
                for (int j = 0; j < g; j++) {
                    int n = 0;
                    for (int di = -1; di <= 1; di++) {
                        for (int dj = -1; dj <= 1; dj++) {
                            int ni = i + di;
                            int nj = j + dj;
                            if ((di != 0 || dj != 0) && ni >= 0 && nj >= 0 && ni < g && nj < g && cave[ni][nj]) {
                                n++;
                            }
                        }
                    }
                    next[i][j] = n >= 5 || n == 4 && cave[i][j];
                }
            }
            cave = next;
        }
        // nur die größte Höhle zählt – und sie wächst, bis sie gut ein Drittel der Ebene einnimmt (sonst wäre manche Ebene ein dünner Gang)
        cave = largest(cave, reserved);
        for (int round = 0; round < g && count(cave) < g * g * 0.4f; round++) {
            boolean[][] grown = new boolean[g][g];
            for (int i = 0; i < g; i++) {
                for (int j = 0; j < g; j++) {
                    grown[i][j] = cave[i][j];
                    if (!cave[i][j] && !reserved[i][j] && random.nextFloat() < 0.55f) {
                        for (Direction dir : Direction.Plane.HORIZONTAL) {
                            int ni = i + dir.getStepX();
                            int nj = j + dir.getStepZ();
                            if (ni >= 0 && nj >= 0 && ni < g && nj < g && cave[ni][nj]) {
                                grown[i][j] = true;
                                break;
                            }
                        }
                    }
                }
            }
            cave = grown;
        }
        boolean[][] closed = new boolean[g][g];
        int free = 0;
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                closed[i][j] = !cave[i][j];
                if (cave[i][j]) {
                    free++;
                }
            }
        }
        closed[origin[0]][origin[1]] = false;
        // vom Eingang in die Höhlen (wenn er nicht schon darin liegt)
        boolean[][] allowed = new boolean[g][g];
        for (boolean[] row : allowed) {
            java.util.Arrays.fill(row, true);
        }
        boolean[][] caves = cave;
        this.connect(f, origin, used, reserved, allowed, (i, j) -> caves[i][j] && !reserved[i][j]);
        List<int[]> seeds = new ArrayList<>();
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                if (used[i][j]) {
                    seeds.add(new int[] {i, j});
                    closed[i][j] = false;
                }
            }
        }
        this.grow(f, seeds, used, reserved, closed, Math.max(16, Math.round(free * this.fill)), this.branch, random);
    }

    /** Inseln: jedes zweite Feld (vom Eingang aus gezählt) ist eine Insel, dazwischen liegen die Brücken. */
    private void growIslands(int f, int[] origin, boolean[][] used, boolean[][] reserved, RandomSource random) {
        int g = this.grid;
        List<int[]> active = new ArrayList<>();
        active.add(origin);
        int islands = 1;
        int lattice = 0;
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                if (Math.floorMod(i - origin[0], 2) == 0 && Math.floorMod(j - origin[1], 2) == 0) {
                    lattice++;
                }
            }
        }
        int target = Math.max(6, Math.round(lattice * this.fill));
        while (!active.isEmpty() && islands < target) {
            int index = random.nextFloat() < this.branch ? active.size() - 1 : random.nextInt(active.size());
            int[] cell = active.get(index);
            List<Direction> free = new ArrayList<>();
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                int bi = cell[0] + dir.getStepX();
                int bj = cell[1] + dir.getStepZ();
                int ni = cell[0] + dir.getStepX() * 2;
                int nj = cell[1] + dir.getStepZ() * 2;
                if (ni >= 0 && nj >= 0 && ni < g && nj < g && !used[ni][nj] && !used[bi][bj] && !reserved[ni][nj] && !reserved[bi][bj]) {
                    free.add(dir);
                }
            }
            if (free.isEmpty()) {
                active.remove(index);
                continue;
            }
            Direction dir = free.get(random.nextInt(free.size()));
            int[] bridge = {cell[0] + dir.getStepX(), cell[1] + dir.getStepZ()};
            int[] next = {cell[0] + dir.getStepX() * 2, cell[1] + dir.getStepZ() * 2};
            used[bridge[0]][bridge[1]] = true;
            used[next[0]][next[1]] = true;
            this.setLink(f, cell[0], cell[1], dir, Link.ARCH);
            this.setLink(f, bridge[0], bridge[1], dir, Link.ARCH);
            active.add(next);
            islands++;
        }
        // ein paar zweite Brücken (Rundwege) zwischen benachbarten Inseln
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                if (!used[i][j] || Math.floorMod(i - origin[0], 2) != 0 || Math.floorMod(j - origin[1], 2) != 0) {
                    continue;
                }
                for (Direction dir : new Direction[] {Direction.EAST, Direction.SOUTH}) {
                    int bi = i + dir.getStepX();
                    int bj = j + dir.getStepZ();
                    int ni = i + dir.getStepX() * 2;
                    int nj = j + dir.getStepZ() * 2;
                    if (ni < g && nj < g && used[ni][nj] && !used[bi][bj] && !reserved[bi][bj] && random.nextFloat() < this.loops) {
                        used[bi][bj] = true;
                        this.setLink(f, i, j, dir, Link.ARCH);
                        this.setLink(f, bi, bj, dir, Link.ARCH);
                    }
                }
            }
        }
    }

    /** Palast: die Felder der Achse werden zu Hallen (je zwei hintereinander), wo es Kammern oder Wachräume sind. */
    private void axisHalls(int f, int a) {
        for (int j = 0; j + 1 < this.grid; j++) {
            Room one = this.roomAt(f, a, j);
            Room two = this.roomAt(f, a, j + 1);
            if (one == null || two == null || one == two || one.cells() > 1 || two.cells() > 1
                    || one.kind != Kind.CHAMBER && one.kind != Kind.GUARD && one.kind != Kind.PASSAGE
                    || two.kind != Kind.CHAMBER && two.kind != Kind.GUARD && two.kind != Kind.PASSAGE
                    || this.link(f, a, j, Direction.SOUTH) != Link.ARCH) {
                continue;
            }
            one.j1 = two.j0;
            one.kind = Kind.HALL;
            one.depth = Math.min(one.depth, two.depth);
            two.kind = null;
            this.roomAt[f][a][j + 1] = one.id;
            this.setLink(f, a, j, Direction.SOUTH, Link.OPEN);
            j++;
        }
        this.compact();
    }

    /** Das größte zusammenhängende Stück (über die vier Seiten) der markierten Felder – ohne die reservierten. */
    private static boolean[][] largest(boolean[][] marked, boolean[][] reserved) {
        int g = marked.length;
        int[][] label = new int[g][g];
        int best = 0;
        int bestSize = 0;
        int next = 0;
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                if (!marked[i][j] || reserved[i][j] || label[i][j] != 0) {
                    continue;
                }
                next++;
                int size = 0;
                ArrayDeque<int[]> queue = new ArrayDeque<>();
                queue.add(new int[] {i, j});
                label[i][j] = next;
                while (!queue.isEmpty()) {
                    int[] c = queue.poll();
                    size++;
                    for (Direction dir : Direction.Plane.HORIZONTAL) {
                        int ni = c[0] + dir.getStepX();
                        int nj = c[1] + dir.getStepZ();
                        if (ni >= 0 && nj >= 0 && ni < g && nj < g && marked[ni][nj] && !reserved[ni][nj] && label[ni][nj] == 0) {
                            label[ni][nj] = next;
                            queue.add(new int[] {ni, nj});
                        }
                    }
                }
                if (size > bestSize) {
                    bestSize = size;
                    best = next;
                }
            }
        }
        boolean[][] out = new boolean[g][g];
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                out[i][j] = best != 0 && label[i][j] == best;
            }
        }
        return out;
    }

    private static int count(boolean[][] used) {
        int n = 0;
        for (boolean[] row : used) {
            for (boolean b : row) {
                if (b) {
                    n++;
                }
            }
        }
        return n;
    }

    // =====================================================================================
    // Die Halle des Wächters
    // =====================================================================================

    /**
     * Wo die Halle des Wächters ({@code w} × {@code l} Felder) und das Feld dahinter liegen: möglichst weit vom Eingang der Ebene, das
     * Feld dahinter auf der abgewandten Seite, nie am Eingang und nicht auf gesperrten Feldern.
     */
    private int[][] lairSpot(int[] origin, int w, int l, boolean[][] blocked, RandomSource random) {
        int g = this.grid;
        int[][] best = null;
        int bestScore = Integer.MIN_VALUE;
        for (int li = 0; li + w <= g; li++) {
            for (int lj = 0; lj + l <= g; lj++) {
                if (origin[0] >= li - 1 && origin[0] <= li + w && origin[1] >= lj - 1 && origin[1] <= lj + l) {
                    continue;
                }
                boolean free = true;
                for (int di = 0; di < w && free; di++) {
                    for (int dj = 0; dj < l; dj++) {
                        if (blocked[li + di][lj + dj]) {
                            free = false;
                            break;
                        }
                    }
                }
                if (!free) {
                    continue;
                }
                List<int[]> around = new ArrayList<>();
                for (int k = 0; k < w; k++) {
                    around.add(new int[] {li + k, lj - 1});
                    around.add(new int[] {li + k, lj + l});
                }
                for (int k = 0; k < l; k++) {
                    around.add(new int[] {li - 1, lj + k});
                    around.add(new int[] {li + w, lj + k});
                }
                for (int[] b : around) {
                    if (b[0] < 0 || b[1] < 0 || b[0] >= g || b[1] >= g || (b[0] == origin[0] && b[1] == origin[1]) || blocked[b[0]][b[1]]) {
                        continue;
                    }
                    int dist = Math.abs(li * 2 + w - 1 - origin[0] * 2) + Math.abs(lj * 2 + l - 1 - origin[1] * 2);
                    int away = Math.abs(b[0] - origin[0]) + Math.abs(b[1] - origin[1]);
                    int score = dist * 10 + away * 3 + random.nextInt(14);
                    if (score > bestScore) {
                        bestScore = score;
                        best = new int[][] {{li, lj}, {b[0], b[1]}};
                    }
                }
            }
        }
        if (best == null) {
            // (kommt nicht vor: dann eben ohne Sperren)
            return this.lairSpot(origin, w, l, new boolean[g][g], random);
        }
        return best;
    }

    /** Das Feld der Halle, das an das Feld dahinter grenzt. */
    private static int[] beside(int[] lair, int w, int l, int[] beyond) {
        int i = Math.max(lair[0], Math.min(lair[0] + w - 1, beyond[0]));
        int j = Math.max(lair[1], Math.min(lair[1] + l - 1, beyond[1]));
        return new int[] {i, j};
    }

    static Direction direction(int di, int dj) {
        if (di > 0) {
            return Direction.EAST;
        }
        if (di < 0) {
            return Direction.WEST;
        }
        return dj > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    private static boolean inRect(int i, int j, int[] r, int w, int l) {
        return i >= r[0] && i < r[0] + w && j >= r[1] && j < r[1] + l;
    }

    /**
     * Ein Zugang zur Halle: vom tiefsten Feld des Netzes, das an die Halle grenzt; grenzt keines an, wächst ein Gang durch freie Felder
     * bis zur Halle.
     */
    private void connectLair(int f, boolean[][] used, int[][] depth, int[] lair, int w, int l, boolean[][] reserved) {
        int g = this.grid;
        int[] best = null;
        Direction bestDir = null;
        int bestDepth = -1;
        for (int di = 0; di < w; di++) {
            for (int dj = 0; dj < l; dj++) {
                int bi = lair[0] + di;
                int bj = lair[1] + dj;
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    int ni = bi + dir.getStepX();
                    int nj = bj + dir.getStepZ();
                    if (ni < 0 || nj < 0 || ni >= g || nj >= g || !used[ni][nj] || depth[ni][nj] < 0 || reserved[ni][nj]) {
                        continue;
                    }
                    if (depth[ni][nj] > bestDepth) {
                        bestDepth = depth[ni][nj];
                        best = new int[] {ni, nj};
                        bestDir = dir.getOpposite();
                    }
                }
            }
        }
        if (best == null) {
            // ein Gang durch freie Felder: Breitensuche vom Netz aus bis neben die Halle
            int[][][] from = new int[g][g][];
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            boolean[][] seen = new boolean[g][g];
            for (int i = 0; i < g; i++) {
                for (int j = 0; j < g; j++) {
                    if (used[i][j] && depth[i][j] >= 0) {
                        queue.add(new int[] {i, j});
                        seen[i][j] = true;
                    }
                }
            }
            int[] end = null;
            while (!queue.isEmpty() && end == null) {
                int[] c = queue.poll();
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    int ni = c[0] + dir.getStepX();
                    int nj = c[1] + dir.getStepZ();
                    if (ni < 0 || nj < 0 || ni >= g || nj >= g || seen[ni][nj]) {
                        continue;
                    }
                    if (inRect(ni, nj, lair, w, l)) {
                        if (!used[c[0]][c[1]] || depth[c[0]][c[1]] >= 0) {
                            end = c;
                        }
                        continue;
                    }
                    if (reserved[ni][nj]) {
                        continue;
                    }
                    seen[ni][nj] = true;
                    from[ni][nj] = c;
                    queue.add(new int[] {ni, nj});
                }
            }
            if (end == null) {
                return;
            }
            int[] c = end;
            while (from[c[0]][c[1]] != null) {
                used[c[0]][c[1]] = true;
                int[] p = from[c[0]][c[1]];
                this.setLink(f, p[0], p[1], direction(c[0] - p[0], c[1] - p[1]), Link.ARCH);
                c = p;
            }
            best = end;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (inRect(end[0] + dir.getStepX(), end[1] + dir.getStepZ(), lair, w, l)) {
                    bestDir = dir;
                    break;
                }
            }
        }
        this.setLink(f, best[0], best[1], bestDir, Link.BOSS);
    }

    /** Wie viele Durchgänge (gleich welcher Art) das Feld (i, j) hat. */
    private int doors(int f, int i, int j) {
        int n = 0;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (this.link(f, i, j, dir) != null) {
                n++;
            }
        }
        return n;
    }

    /** Die Entfernung jedes Felds vom Eingang (über Durchgänge), −1 für unerreichte. */
    private int[][] depths(int f, boolean[][] used, int[] origin) {
        int g = this.grid;
        int[][] depth = new int[g][g];
        for (int[] row : depth) {
            java.util.Arrays.fill(row, -1);
        }
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        depth[origin[0]][origin[1]] = 0;
        queue.add(origin);
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                Link link = this.link(f, c[0], c[1], dir);
                int ni = c[0] + dir.getStepX();
                int nj = c[1] + dir.getStepZ();
                if (link == null || link == Link.BOSS || link == Link.GATE || ni < 0 || nj < 0 || ni >= g || nj >= g || !used[ni][nj]
                        || depth[ni][nj] >= 0) {
                    continue;
                }
                depth[ni][nj] = depth[c[0]][c[1]] + 1;
                queue.add(new int[] {ni, nj});
            }
        }
        return depth;
    }

    /** Die Spiegelkammer: auf sieben von zehn Ebenen wird eine Kammer abseits des Eingangs zum Saal der Spiegel. */
    private void mirror(int f, RandomSource random) {
        if (random.nextFloat() >= 0.7f) {
            return;
        }
        List<Room> candidates = new ArrayList<>();
        for (Room room : this.rooms) {
            // (eine Wand ohne Durchgang braucht sie für das Versteck hinter dem großen Spiegel)
            if (room.floor == f && room.kind == Kind.CHAMBER && room.depth >= 2 && this.doors(f, room.i0, room.j0) <= 3) {
                candidates.add(room);
            }
        }
        if (!candidates.isEmpty()) {
            candidates.get(random.nextInt(candidates.size())).kind = Kind.MIRROR;
        }
    }

    /**
     * Hallen: Paare benachbarter Kammern und Wachräume werden eins (höchstens {@link #halls} je Ebene), in Höhlen auch Vierergruppen
     * (große Grotten); und manches Paar von Fallenräumen wird zu einer großen Falle (höchstens zwei je Ebene).
     */
    private void mergeHalls(int f, RandomSource random) {
        if (this.shape == DungeonShape.CAVES || this.shape == DungeonShape.NET && this.grid >= 16) {
            this.mergeSquares(f, random, 1 + this.grid / 8);
        }
        this.merge(f, random, java.util.EnumSet.of(Kind.CHAMBER, Kind.GUARD), Kind.HALL, this.halls, 0.55f);
        this.merge(f, random, java.util.EnumSet.of(Kind.TRAP), Kind.TRAP, 2, 0.6f);
    }

    private void merge(int f, RandomSource random, java.util.Set<Kind> from, Kind result, int max, float chance) {
        int made = 0;
        for (Room room : List.copyOf(this.rooms)) {
            if (made >= max || room.floor != f || room.kind == null || !from.contains(room.kind) || room.width() > 1 || room.length() > 1) {
                continue;
            }
            for (Direction dir : new Direction[] {Direction.EAST, Direction.SOUTH}) {
                Room other = this.roomAt(f, room.i0 + dir.getStepX(), room.j0 + dir.getStepZ());
                if (other == null || other == room || other.kind == null || !from.contains(other.kind) || other.width() > 1
                        || other.length() > 1 || this.link(f, room.i0, room.j0, dir) != Link.ARCH || random.nextFloat() > chance) {
                    continue;
                }
                room.i1 = other.i0;
                room.j1 = other.j0;
                room.kind = result;
                room.depth = Math.min(room.depth, other.depth);
                other.kind = null;
                this.roomAt[f][other.i0][other.j0] = room.id;
                this.setLink(f, room.i0, room.j0, dir, Link.OPEN);
                made++;
                break;
            }
        }
        this.compact();
    }

    /** Große Hallen aus 2 × 2 Feldern: vier Kammern oder Wachräume im Quadrat, die schon verbunden sind, werden eine. */
    private void mergeSquares(int f, RandomSource random, int max) {
        int made = 0;
        for (int attempt = 0; attempt < 80 && made < max; attempt++) {
            int i = random.nextInt(this.grid - 1);
            int j = random.nextInt(this.grid - 1);
            Room[] four = {this.roomAt(f, i, j), this.roomAt(f, i + 1, j), this.roomAt(f, i, j + 1), this.roomAt(f, i + 1, j + 1)};
            boolean ok = true;
            for (Room r : four) {
                if (r == null || r.kind == null || r.kind != Kind.CHAMBER && r.kind != Kind.GUARD || r.cells() > 1) {
                    ok = false;
                    break;
                }
            }
            if (!ok) {
                continue;
            }
            // mindestens ein Durchgang zu den anderen dreien, damit die Halle am Netz hängt (sie hängt ja schon über ihre Felder)
            Room room = four[0];
            room.i1 = i + 1;
            room.j1 = j + 1;
            room.kind = Kind.HALL;
            for (int k = 1; k < 4; k++) {
                room.depth = Math.min(room.depth, four[k].depth);
                four[k].kind = null;
                this.roomAt[f][four[k].i0][four[k].j0] = room.id;
            }
            this.setLink(f, i, j, Direction.EAST, Link.OPEN);
            this.setLink(f, i, j, Direction.SOUTH, Link.OPEN);
            this.setLink(f, i + 1, j, Direction.SOUTH, Link.OPEN);
            this.setLink(f, i, j + 1, Direction.EAST, Link.OPEN);
            made++;
            this.compact();
        }
    }

    /** Zusammengelegte Räume aus der Liste nehmen (die Lücke wird geschlossen). */
    private void compact() {
        List<Room> keep = new ArrayList<>();
        for (Room room : this.rooms) {
            if (room.kind != null) {
                keep.add(room);
            }
        }
        if (keep.size() != this.rooms.size()) {
            this.renumber(keep);
        }
    }

    private void renumber(List<Room> keep) {
        int[] map = new int[this.rooms.size()];
        java.util.Arrays.fill(map, -1);
        List<Room> fresh = new ArrayList<>();
        for (Room room : keep) {
            Room copy = new Room(fresh.size(), room.floor, room.i0, room.j0, room.kind);
            copy.i1 = room.i1;
            copy.j1 = room.j1;
            copy.depth = room.depth;
            copy.variant = room.variant;
            copy.form = room.form;
            copy.furnish = room.furnish;
            copy.height = room.height;
            map[room.id] = copy.id;
            fresh.add(copy);
        }
        for (int f = 0; f < this.floors; f++) {
            for (int i = 0; i < this.grid; i++) {
                for (int j = 0; j < this.grid; j++) {
                    int id = this.roomAt[f][i][j];
                    if (id >= 0) {
                        this.roomAt[f][i][j] = map[id];
                    }
                }
            }
        }
        this.rooms.clear();
        this.rooms.addAll(fresh);
    }

    /** Verborgene Kammern: höchstens zwei je Ebene (in großen Dungeons mehr), in freien Feldern neben Kammern, Hallen oder Wachräumen. */
    private void secrets(int f, RandomSource random) {
        int made = 0;
        int max = 2 + this.grid / 10;
        for (int attempt = 0; attempt < 80 && made < max; attempt++) {
            int i = random.nextInt(this.grid);
            int j = random.nextInt(this.grid);
            if (this.roomAt[f][i][j] >= 0) {
                continue;
            }
            List<Direction> options = new ArrayList<>();
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                Room next = this.roomAt(f, i + dir.getStepX(), j + dir.getStepZ());
                if (next != null && (next.kind == Kind.CHAMBER || next.kind == Kind.HALL || next.kind == Kind.GUARD)) {
                    options.add(dir);
                }
            }
            if (options.isEmpty()) {
                continue;
            }
            Direction dir = options.get(random.nextInt(options.size()));
            Room room = new Room(this.rooms.size(), f, i, j, Kind.SECRET);
            room.depth = 50;
            this.rooms.add(room);
            this.roomAt[f][i][j] = room.id;
            this.setLink(f, i, j, dir, Link.SECRET);
            made++;
        }
    }

    /**
     * Die Spielarten, Formen und Einrichtungen: je Raumart reihum, von einem zufälligen Anfang an (so sehen benachbarte Räume selten
     * gleich aus). Die Höhe folgt aus der Form.
     */
    private void variants(int f, RandomSource random) {
        Map<Kind, Integer> next = new EnumMap<>(Kind.class);
        Map<Kind, Integer> nextForm = new EnumMap<>(Kind.class);
        Map<Kind, Integer> nextFurnish = new EnumMap<>(Kind.class);
        for (Room room : this.rooms) {
            if (room.floor != f) {
                continue;
            }
            int v = next.computeIfAbsent(room.kind, k -> random.nextInt(12));
            room.variant = v;
            next.put(room.kind, v + 1);
            boolean special = room.form == Form.COURT || room.form == Form.ATRIUM || room.form == Form.KEEP;
            if (!special) {
                List<Form> forms = DungeonForms.forms(room.kind, this.shape, room.cells());
                int k = nextForm.computeIfAbsent(room.kind, kk -> random.nextInt(97));
                nextForm.put(room.kind, k + 1 + (random.nextInt(4) == 0 ? 1 : 0));
                room.form = forms.get(Math.floorMod(k, forms.size()));
            }
            int furnishings = DungeonForms.furnishings(room.kind);
            int k = nextFurnish.computeIfAbsent(room.kind, kk -> random.nextInt(31));
            nextFurnish.put(room.kind, k + 1);
            room.furnish = Math.floorMod(k, furnishings);
            room.height = switch (room.kind) {
                case BOSS -> 11;
                case START, LANDING, STAIRS, MIRROR, VAULT -> 7;
                default -> room.form.height;
            };
            // (eine Halle aus vier Feldern bekommt eine höhere Decke)
            if (room.kind == Kind.HALL && room.cells() >= 4 && !special) {
                room.height = Math.max(room.height, 12);
            }
        }
    }
}
