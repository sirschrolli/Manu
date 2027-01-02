package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * Ein geplanter Weg: Anfang, Richtung, je Schritt Höhe, Merkmale und – seit 1.0 Beta 17 – wie weit seine Mitte zur Seite gerückt ist. Früher
 * liefen alle Wege schnurgerade; jetzt suchen sie sich ihren Lauf durch das Gelände ({@link #trace}): um Kuppen und Senken herum, am Hang auf
 * gleicher Höhe, am Ufer entlang, und auf ebenem Land in weiten Bögen.
 */
final class VillageRoad {
    /** Wie ein Weg läuft: schnurgerade, in Bögen durch das Gelände, am Hang auf gleicher Höhe, am Ufer entlang (Wasser rechts bzw. links). */
    enum Course { STRAIGHT, WINDING, CONTOUR, SHORE_RIGHT, SHORE_LEFT }

    /** So weit darf ein Weg von seiner geraden Linie abweichen. */
    private static final int REACH = 7;
    private static final int WIDTH = 2 * REACH + 1;

    final BlockPos start;
    final Direction dir;
    final int[] heights;
    final int[] flags;
    /** Je Schritt: wie weit die Mitte nach rechts (im Uhrzeigersinn von der Richtung aus) gerückt ist. */
    final int[] shift;
    /** Je Schritt: wie viel weiter der Weg nach links (untere vier Bit) und rechts (obere vier) reicht – der Zugang zu einer Tür. */
    final int[] wide;
    /** Ab diesem Schritt wird gebaut (davor liegt der Platz oder der Weg, von dem dieser abzweigt). */
    final int skip;
    /** Ein Hauptweg vom Platz nach draußen. */
    final boolean arm;
    /** Ein Weg um die Dorfwiese bzw. längs des Angers: die wichtigen Häuser stehen am liebsten hier. */
    boolean green;
    /** Ab diesem Schritt stehen keine Häuser mehr (hinter dem Dorfeingang, vor dem Stadttor). */
    int end;
    /** Belegte Schritte je Seite (für Laternen und weitere Bauplätze). */
    final boolean[][] used;

    VillageRoad(BlockPos start, Direction dir, int[] heights, int[] flags, int[] shift, int skip, boolean arm) {
        this.start = start;
        this.dir = dir;
        this.heights = heights;
        this.flags = flags;
        this.shift = shift;
        this.wide = new int[heights.length];
        this.skip = skip;
        this.arm = arm;
        this.end = heights.length - 1;
        this.used = new boolean[2][heights.length];
    }

    int length() {
        return this.heights.length - 1;
    }

    Direction side() {
        return this.dir.getClockWise();
    }

    int x(int t) {
        return this.start.getX() + this.dir.getStepX() * t + this.side().getStepX() * this.shift[Math.clamp(t, 0, this.length())];
    }

    int z(int t) {
        return this.start.getZ() + this.dir.getStepZ() * t + this.side().getStepZ() * this.shift[Math.clamp(t, 0, this.length())];
    }

    BlockPos at(int t) {
        return new BlockPos(this.x(t), this.heights[Math.clamp(t, 0, this.length())], this.z(t));
    }

    /** Die Stelle beim Schritt {@code t}, {@code w} Blöcke rechts der geraden Linie. */
    BlockPos beside(int t, int w) {
        return new BlockPos(this.start.getX() + this.dir.getStepX() * t + this.side().getStepX() * w, this.heights[Math.clamp(t, 0, this.length())],
                this.start.getZ() + this.dir.getStepZ() * t + this.side().getStepZ() * w);
    }

    /** Wie weit der Weg zwischen {@code from} und {@code to} höchstens nach dieser Seite reicht ({@code right}), von der geraden Linie aus. */
    int extent(int from, int to, boolean right) {
        int most = Integer.MIN_VALUE;
        for (int t = Math.max(0, from); t <= Math.min(this.length(), to); t++) {
            most = Math.max(most, right ? this.shift[t] : -this.shift[t]);
        }
        return most == Integer.MIN_VALUE ? 0 : most;
    }

    /** Der Zugang zu einer Tür: Beim Schritt {@code t} reicht der Weg bis {@code w} Blöcke neben die gerade Linie. */
    void widen(int t, boolean right, int w) {
        if (t < 0 || t > this.length()) {
            return;
        }
        int more = Math.clamp((right ? w - this.shift[t] : w + this.shift[t]) - 1, 0, 15);
        int bits = right ? 4 : 0;
        if ((this.wide[t] >> bits & 15) < more) {
            this.wide[t] = this.wide[t] & ~(15 << bits) | more << bits;
        }
    }

    boolean bridge(int t) {
        return (this.flags[t] & KingdomVillagePiece.BRIDGE) != 0;
    }

    /** Die Flächen, die der Weg ab {@code from} bedeckt (drei Blöcke breit, dazu {@code pad}): je gerades Stück eine. */
    List<BoundingBox> areas(int from, int pad) {
        List<BoundingBox> areas = new ArrayList<>();
        Direction side = this.side();
        for (int a = from; a <= this.length(); ) {
            int b = a;
            while (b < this.length() && this.shift[b + 1] == this.shift[a]) {
                b++;
            }
            BlockPos p = this.at(a).relative(side, -1);
            BlockPos q = this.at(b).relative(side, 1);
            areas.add(new BoundingBox(Math.min(p.getX(), q.getX()) - pad, 0, Math.min(p.getZ(), q.getZ()) - pad, Math.max(p.getX(), q.getX()) + pad, 0,
                    Math.max(p.getZ(), q.getZ()) + pad));
            a = b + 1;
        }
        return areas;
    }

    // =====================================================================================
    // Einen Weg suchen
    // =====================================================================================

    /** Was beim Suchen feststeht: das Land, die Bauweise, der Zufall des Dorfs. */
    record Land(VillageGround ground, boolean stilt, long seed) {
        /** Höhe, auf der ein Weg hier läge (oberster Block). */
        int target(int x, int z) {
            if (this.stilt) {
                return Math.max(this.ground.ground(x, z), this.ground.surface(x, z) - 1) + 2;
            }
            return this.ground.water(x, z) ? Math.max(this.ground.surface(x, z), this.ground.seaLevel() + 1) : this.ground.ground(x, z);
        }
    }

    /** Ein ebener Weg auf Höhe {@code y} (um die Dorfwiese bzw. längs des Angers): nur über Land, das höchstens drei Blöcke davon abweicht. */
    static @Nullable VillageRoad flat(Land land, BlockPos start, Direction dir, int length, int y) {
        int[] heights = new int[length + 1];
        for (int t = 0; t <= length; t++) {
            int x = start.getX() + dir.getStepX() * t;
            int z = start.getZ() + dir.getStepZ() * t;
            if (!land.ground().buildable(x, z) || land.ground().water(x, z) || Math.abs(land.ground().ground(x, z) - y) > 3) {
                return null;
            }
            heights[t] = y;
        }
        VillageRoad road = new VillageRoad(start.atY(y), dir, heights, new int[length + 1], new int[length + 1], 0, false);
        road.green = true;
        return road;
    }

    /**
     * Sucht einen Weg von {@code start} in Richtung {@code dir}. Er folgt dem Gelände, je Block höchstens eine Stufe; über Wasser und Senken
     * führt eine Brücke. Er bricht ab, wo das Land nicht zum Dorf gehört oder zu steil wird; {@code null}, wenn zu wenig Weg bleibt.
     */
    static @Nullable VillageRoad trace(Land land, BlockPos start, Direction dir, int length, int skip, int startY, boolean arm, Course course) {
        return trace(land, start, dir, length, skip, startY, arm, course, -1, -1);
    }

    /** Wie oben; zwischen den Schritten {@code evenFrom} und {@code evenTo} nimmt der Weg keine Stufe (unter einem Tor). */
    static @Nullable VillageRoad trace(Land land, BlockPos start, Direction dir, int length, int skip, int startY, boolean arm, Course course,
            int evenFrom, int evenTo) {
        int[] shift = course == Course.STRAIGHT ? new int[length + 1] : course(land, start, dir, length, skip, startY, course);
        VillageGround ground = land.ground();
        Direction side = dir.getClockWise();
        int[] heights = new int[length + 1];
        int[] flags = new int[length + 1];
        int previous = startY;
        int end = length;
        int waterRun = 0;
        for (int t = 0; t <= length; t++) {
            if (t < skip) {
                heights[t] = startY;
                continue;
            }
            int x = start.getX() + dir.getStepX() * t + side.getStepX() * shift[t];
            int z = start.getZ() + dir.getStepZ() * t + side.getStepZ() * shift[t];
            boolean water = ground.water(x, z);
            int target = land.target(x, z);
            if (!ground.allowed(x, z) || Math.abs(target - previous) > 4 || !land.stilt() && waterRun > 12
                    || land.stilt() && ground.waterDepth(x, z) > 5) {
                end = t - 1;
                break;
            }
            waterRun = water ? waterRun + 1 : 0;
            // der erste Block nach dem Anschluss liegt auf dessen Höhe (eine Stufe gleich am Anschluss hätte keine Treppe – die läge auf dem
            // anderen Weg), und wo der Weg zur Seite rückt, nimmt er keine Stufe
            boolean level = t == skip && skip > 0 || t > 0 && shift[t] != shift[t - 1] || t > evenFrom && t <= evenTo;
            int y = level ? previous : Math.max(previous - 1, Math.min(previous + 1, target));
            heights[t] = y;
            flags[t] = land.stilt() || water || y > ground.ground(x, z) + 2 ? KingdomVillagePiece.BRIDGE : 0;
            previous = y;
        }
        // nicht mitten auf einer Brücke enden – und nicht mit Stufen hinauf (dort endet der Weg am Hang: oben stieße man an den Fels)
        while (end > skip && (flags[end] & KingdomVillagePiece.BRIDGE) != 0 && !land.stilt()) {
            end--;
        }
        while (end > skip && !land.stilt() && heights[end] > heights[end - 1]) {
            end--;
        }
        if (end < skip + 8) {
            return null;
        }
        return new VillageRoad(start, dir, Arrays.copyOf(heights, end + 1), Arrays.copyOf(flags, end + 1), Arrays.copyOf(shift, end + 1), skip, arm);
    }

    /**
     * Der Lauf des Wegs: aus allen Läufen, die höchstens alle drei Schritte um einen Block zur Seite rücken, der bequemste. Bezahlt wird für
     * Stufen, Wasser und jede Kehre; auf ebenem Land lockt ein weiter Bogen, am Hang die Höhe des Anfangs, am Ufer die Nähe zum Wasser.
     */
    private static int[] course(Land land, BlockPos start, Direction dir, int length, int skip, int startY, Course course) {
        Direction side = dir.getClockWise();
        RandomSource random = RandomSource.create(land.seed() ^ start.asLong() * 31L ^ dir.ordinal() * 0x9E3779B9L);
        // ein Bogen, der erst zur einen, dann zur anderen Seite ausschwingt
        double swing = (random.nextBoolean() ? 1 : -1) * (2.0 + random.nextDouble() * 3.0);
        double wave = 22.0 + random.nextDouble() * 20.0;
        int straight = skip + 4;
        double[][] cost = new double[length + 1][WIDTH * 3];
        int[][] from = new int[length + 1][WIDTH * 3];
        for (double[] row : cost) {
            Arrays.fill(row, Double.MAX_VALUE);
        }
        cost[Math.min(straight, length)][REACH * 3 + 2] = 0.0;
        int[] last = new int[WIDTH];
        for (int t = straight + 1; t <= length; t++) {
            int[] now = new int[WIDTH];
            for (int i = 0; i < WIDTH; i++) {
                int w = i - REACH;
                now[i] = land.target(start.getX() + dir.getStepX() * t + side.getStepX() * w, start.getZ() + dir.getStepZ() * t + side.getStepZ() * w);
                if (t == straight + 1) {
                    last[i] = land.target(start.getX() + dir.getStepX() * straight + side.getStepX() * w,
                            start.getZ() + dir.getStepZ() * straight + side.getStepZ() * w);
                }
            }
            double bend = swing * Math.sin((t - straight) * 2.0 * Math.PI / wave);
            for (int i = 0; i < WIDTH; i++) {
                int w = i - REACH;
                int x = start.getX() + dir.getStepX() * t + side.getStepX() * w;
                int z = start.getZ() + dir.getStepZ() * t + side.getStepZ() * w;
                double here = place(land, x, z, side, now[i], startY, w, bend, course);
                for (int move = -1; move <= 1; move++) {
                    int j = i - move;
                    if (j < 0 || j >= WIDTH) {
                        continue;
                    }
                    double climb = Math.abs(now[i] - last[j]);
                    double step = here + climb * 1.5 + (climb > 1 ? (climb - 1) * 8.0 : 0.0) + (move != 0 ? 0.8 : 0.0);
                    for (int wait = 0; wait < 3; wait++) {
                        double before = cost[t - 1][j * 3 + wait];
                        if (before == Double.MAX_VALUE || move != 0 && wait < 2) {
                            continue;
                        }
                        int state = i * 3 + (move != 0 ? 0 : Math.min(2, wait + 1));
                        if (before + step < cost[t][state]) {
                            cost[t][state] = before + step;
                            from[t][state] = j * 3 + wait;
                        }
                    }
                }
            }
            last = now;
        }
        int best = REACH * 3 + 2;
        for (int s = 0; s < WIDTH * 3; s++) {
            if (cost[length][s] < cost[length][best]) {
                best = s;
            }
        }
        int[] shift = new int[length + 1];
        for (int t = length; t > straight; t--) {
            shift[t] = best / 3 - REACH;
            best = from[t][best];
        }
        return shift;
    }

    /** Was es kostet, dass der Weg über diese Stelle führt. */
    private static double place(Land land, int x, int z, Direction side, int height, int startY, int w, double bend, Course course) {
        VillageGround ground = land.ground();
        double cost = land.stilt() ? 0.0 : ground.water(x, z) ? 6.0 : 0.0;
        if (!ground.allowed(x, z)) {
            cost += 25.0;
        }
        switch (course) {
            case CONTOUR -> cost += Math.abs(height - startY) * 1.6 + Math.abs(w) * 0.04;
            case SHORE_RIGHT, SHORE_LEFT -> {
                // drei bis vier Blöcke Land zwischen Weg und Wasser: Platz für den Kai, aber keine Häuser davor
                int distance = 9;
                for (int d = 2; d <= 8; d++) {
                    int out = course == Course.SHORE_RIGHT ? d : -d;
                    if (ground.water(x + side.getStepX() * out, z + side.getStepZ() * out)) {
                        distance = d;
                        break;
                    }
                }
                cost += Math.abs(distance - 3) * 1.4;
            }
            default -> cost += Math.abs(w - bend) * 0.35;
        }
        return cost;
    }
}
