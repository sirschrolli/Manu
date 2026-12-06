package io.github.sirschrolli.kingdomsatwar.dungeon;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/**
 * Der Grundriss eines Dungeons (seit 3.2.5): {@link #floors} Ebenen (drei bis fünf) übereinander, jede ein Raster aus {@link #grid}
 * × {@link #grid} Feldern (acht bis zehn). Auf jeder Ebene wächst vom Eingang (oben die Ankunft, darunter der Fuß der Treppe) ein Netz
 * aus Räumen. Am anderen Ende jeder Ebene liegt die Halle ihres Wächters, dahinter hinter einem Gitter die Wendeltreppe hinab – das
 * Gitter fällt erst, wenn der Wächter fällt. Auf der untersten Ebene ist es die Halle des Endgegners (2 × 2 Felder) mit der
 * Schatzkammer und dem Rückweg dahinter.
 *
 * <p>Sackgassen werden Schatzkammern, Schreine oder Fallen, die übrigen Räume Kammern, Wachräume, Fallenräume und Gänge; manche Paare
 * werden zu Hallen, in mancher Kammer hängen Spiegel (die Spiegelkammer), und hinter mancher Wand liegt eine verborgene Kammer. Jeder
 * Dungeon hat seinen eigenen Charakter: lange Gänge oder viele Verzweigungen, viele Rundwege oder kaum welche, mehr Fallen oder mehr
 * Wachen, wenige oder viele Hallen. Alles hängt am Samen: derselbe Samen, derselbe Dungeon.
 */
public final class DungeonPlan {
    public static final int MAX_GRID = 10;
    public static final int MAX_FLOORS = 5;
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
        /** Eine Halle aus zwei Feldern. */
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
        SECRET
    }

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
        /** Welche Spielart der Einrichtung (wird reihum vergeben, damit nicht jede Kammer gleich aussieht). */
        public int variant;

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

        @Override
        public String toString() {
            return this.kind + "@" + this.floor + ":" + this.i0 + "," + this.j0 + (this.i1 != this.i0 || this.j1 != this.j0 ? "-" + this.i1 + "," + this.j1 : "");
        }
    }

    public final long seed;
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
        this.grid = 8 + random.nextInt(3);
        this.floors = 3 + random.nextInt(3);
        this.branch = 0.45f + random.nextFloat() * 0.4f;
        this.loops = 0.04f + random.nextFloat() * 0.14f;
        this.fill = 0.56f + random.nextFloat() * 0.12f;
        this.halls = 1 + random.nextInt(4);
        this.weights = new int[] {20 + random.nextInt(21), 15 + random.nextInt(21), 15 + random.nextInt(16), 10 + random.nextInt(26)};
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

    /**
     * Das Gitter hinter der Halle des Wächters der Ebene {@code floor}: das Feld der Halle davor und die Richtung hindurch (zur Treppe
     * oder zur Schatzkammer) – oder {@code null}.
     */
    public @Nullable GateSpot gate(int floor) {
        for (int i = 0; i < this.grid; i++) {
            for (int j = 0; j < this.grid; j++) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    if (this.link(floor, i, j, dir) == Link.GATE) {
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

    /** Wo ein Gitter steht: im Feld (i, j), zur Seite {@code dir}. */
    public record GateSpot(int i, int j, Direction dir) {}

    /** Für das Protokoll: wie groß und welcher Art. */
    public String describe() {
        return this.grid + "×" + this.grid + " Felder, " + this.floors + " Ebenen, " + this.rooms.size() + " Räume (Zweige "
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
        }
        return plan;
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
        int[][] spot = this.lairSpot(origin, w, l, random);
        int[] lair = spot[0];
        int[] beyond = spot[1];
        boolean[][] reserved = new boolean[g][g];
        for (int di = 0; di < w; di++) {
            for (int dj = 0; dj < l; dj++) {
                reserved[lair[0] + di][lair[1] + dj] = true;
            }
        }
        reserved[beyond[0]][beyond[1]] = true;
        // das Netz wächst vom Eingang aus: meist am jüngsten Zweig weiter (lange Gänge), manchmal an einem zufälligen (Verzweigungen)
        int target = Math.max(12, Math.round(this.fill * g * g) - (w * l + 1));
        boolean[][] used = new boolean[g][g];
        List<int[]> active = new ArrayList<>();
        used[origin[0]][origin[1]] = true;
        active.add(origin);
        int count = 1;
        while (!active.isEmpty() && count < target) {
            int index = random.nextFloat() < this.branch ? active.size() - 1 : random.nextInt(active.size());
            int[] cell = active.get(index);
            List<Direction> free = new ArrayList<>();
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                int ni = cell[0] + dir.getStepX();
                int nj = cell[1] + dir.getStepZ();
                if (ni >= 0 && nj >= 0 && ni < g && nj < g && !used[ni][nj] && !reserved[ni][nj]) {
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
        // Rundwege
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                if (!used[i][j]) {
                    continue;
                }
                for (Direction dir : new Direction[] {Direction.EAST, Direction.SOUTH}) {
                    int ni = i + dir.getStepX();
                    int nj = j + dir.getStepZ();
                    if (ni < g && nj < g && used[ni][nj] && this.link(f, i, j, dir) == null && random.nextFloat() < this.loops) {
                        this.setLink(f, i, j, dir, Link.ARCH);
                    }
                }
            }
        }
        int[][] depth = this.depths(f, used, origin);
        this.connectLair(f, used, depth, lair, w, l, reserved);
        depth = this.depths(f, used, origin);
        // die Räume
        boolean shrine = false;
        for (int i = 0; i < g; i++) {
            for (int j = 0; j < g; j++) {
                if (!used[i][j]) {
                    continue;
                }
                Kind kind;
                if (i == origin[0] && j == origin[1]) {
                    kind = f == 0 ? Kind.START : Kind.LANDING;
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
                }
                Room room = new Room(this.rooms.size(), f, i, j, kind);
                room.depth = Math.max(0, depth[i][j]);
                this.rooms.add(room);
                this.roomAt[f][i][j] = room.id;
            }
        }
        this.mirror(f, random);
        this.mergeHalls(f, random);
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
        this.secrets(f, random);
        this.variants(f, random);
        return last ? origin : beyond;
    }

    /**
     * Wo die Halle des Wächters ({@code w} × {@code l} Felder) und das Feld dahinter liegen: möglichst weit vom Eingang der Ebene, das
     * Feld dahinter auf der abgewandten Seite, nie am Eingang.
     */
    private int[][] lairSpot(int[] origin, int w, int l, RandomSource random) {
        int g = this.grid;
        int[][] best = null;
        int bestScore = Integer.MIN_VALUE;
        for (int li = 0; li + w <= g; li++) {
            for (int lj = 0; lj + l <= g; lj++) {
                if (origin[0] >= li - 1 && origin[0] <= li + w && origin[1] >= lj - 1 && origin[1] <= lj + l) {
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
                    if (b[0] < 0 || b[1] < 0 || b[0] >= g || b[1] >= g || (b[0] == origin[0] && b[1] == origin[1])) {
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
                    if (ni < 0 || nj < 0 || ni >= g || nj >= g || !used[ni][nj]) {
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
                    if (used[i][j]) {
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
                        if (!used[c[0]][c[1]]) {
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
            while (!used[c[0]][c[1]]) {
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
     * Hallen: Paare benachbarter Kammern und Wachräume werden eins (höchstens {@link #halls} je Ebene); und manches Paar von
     * Fallenräumen wird zu einer großen Falle (höchstens zwei je Ebene).
     */
    private void mergeHalls(int f, RandomSource random) {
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
        // zusammengelegte Räume aus der Liste nehmen (die Lücke wird geschlossen)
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

    /** Verborgene Kammern: höchstens zwei je Ebene, in freien Feldern neben Kammern, Hallen oder Wachräumen. */
    private void secrets(int f, RandomSource random) {
        int made = 0;
        for (int attempt = 0; attempt < 60 && made < 2; attempt++) {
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

    /** Die Spielarten der Einrichtung: je Raumart reihum, von einem zufälligen Anfang an. */
    private void variants(int f, RandomSource random) {
        Map<Kind, Integer> next = new EnumMap<>(Kind.class);
        for (Room room : this.rooms) {
            if (room.floor == f) {
                int v = next.computeIfAbsent(room.kind, k -> random.nextInt(12));
                room.variant = v;
                next.put(room.kind, v + 1);
            }
        }
    }
}
