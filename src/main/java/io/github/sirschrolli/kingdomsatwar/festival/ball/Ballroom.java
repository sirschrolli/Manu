package io.github.sirschrolli.kingdomsatwar.festival.ball;

import io.github.sirschrolli.kingdomsatwar.festival.crown.Hall;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Thronsaal, für den Hofball ausgemessen (seit 2.0): wo getanzt wird, und wo man stehen, trinken und reden kann. Zwischen den Säulen ist oft nur Platz für zwei Paare nebeneinander; dann
 * geht es auf der einen Seite des Teppichs hinauf und auf der anderen wieder hinunter.
 *
 * @param places  wo man sich zum Reden hinstellen kann (im ganzen Saal)
 * @param aside   wo man steht, solange getanzt wird: neben der Tanzfläche, die nächsten an ihr zuerst
 * @param candles wo die Kerzenleuchter stehen ({@link BallDecor})
 */
public record Ballroom(Hall hall, BallFloor floor, List<Vec3> places, List<Vec3> aside, List<Vec3> candles) {
    /** So weit nach jeder Seite wird gemessen, so nah am Thron wird nicht getanzt. */
    private static final int WIDE = 10;
    private static final int NEAR = 3;
    /** So viel Platz braucht einer um sich (Schultern, ein weiter Rock), und so viel von einem Block darf dabei überstehen. */
    private static final double BODY = 0.35;
    private static final double EDGE = 0.43;
    /** So eng dürfen zwei Paare hintereinander gehen, und so weit sollen sie höchstens auseinander sein. */
    private static final double CLOSE = 2.6;
    private static final double LOOSE = 6.0;
    public static final int LEAST = 3;
    /** Ein Leuchter steht höchstens alle so viele Blöcke, so weit von der Wand weg und wenigstens so weit von einem Gast. */
    private static final double APART = 3.5;
    private static final double WALL = 0.12;
    private static final double CLEAR = 0.9;

    /** Wie weit ein Punkt (längs, quer, von der Mitte aus) von der Bahn weg ist; innerhalb der Bahn negativ. */
    private static double off(double along, double across, double straight, double radius) {
        return Math.hypot(Math.max(0.0, Math.abs(along) - straight / 2.0), across) - radius;
    }

    private static double room(double radius) {
        return BallDance.Figure.LEAP.wide(radius) + BODY;
    }

    /** Sucht die beste Tanzfläche für so viele Paare; ist der Saal klein, tanzen weniger ({@code null}: Nicht einmal {@link #LEAST} haben Platz). */
    public static @Nullable Ballroom measure(ServerLevel level, Hall hall, int pairs) {
        int deep = Mth.floor(hall.length());
        boolean[][] free = new boolean[deep + 1][2 * WIDE + 1];
        List<double[]> standing = new ArrayList<>();
        for (int d = NEAR; d < deep; d++) {
            for (int s = -WIDE; s <= WIDE; s++) {
                Vec3 at = hall.stand(level, d, s);
                if (at != null && Math.abs(at.y - hall.floor()) < 0.3) {
                    free[d][s + WIDE] = true;
                }
            }
        }
        for (int d = NEAR; d < deep; d++) {
            // (nur was vom Gang aus ohne Lücke zu erreichen ist: Der Nebenraum gehört nicht dazu)
            for (int way = -1; way <= 1; way += 2) {
                for (int s = way < 0 ? 0 : 1; s <= WIDE && free[d][s * way + WIDE]; s++) {
                    standing.add(new double[] {d, s * way});
                }
            }
        }
        for (int n = pairs; n >= LEAST; n--) {
            BallFloor floor = fit(hall, free, deep, n);
            if (floor != null) {
                List<Vec3> candles = candles(level, hall, floor, standing);
                return new Ballroom(hall, floor, spread(level, hall, floor, standing, candles, false), spread(level, hall, floor, standing, candles, true), candles);
            }
        }
        return null;
    }

    /** Auf beiden Seiten ganz außen an der Wand, zwischen zwei Säulen in der Mitte; nicht dort, wo getanzt wird. */
    private static List<Vec3> candles(ServerLevel level, Hall hall, BallFloor floor, List<double[]> standing) {
        double center = hall.depth(floor.center());
        List<Vec3> out = new ArrayList<>();
        for (int way = -1; way <= 1; way += 2) {
            TreeMap<Integer, Double> reach = new TreeMap<>();
            for (double[] p : standing) {
                if (p[1] * way > 0.0) {
                    reach.merge((int) p[0], p[1] * way, Math::max);
                }
            }
            double wide = reach.values().stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
            List<Integer> rows = reach.entrySet().stream().filter(row -> row.getValue() > wide - 0.5).map(Map.Entry::getKey).toList();
            double last = -APART;
            for (int i = 0; wide >= 2.0 && i < rows.size();) {
                int until = i;
                while (until + 1 < rows.size() && rows.get(until + 1) == rows.get(until) + 1) {
                    until++;
                }
                int run = until - i + 1;
                int many = Math.max(1, Math.round(run / 4.0f));
                for (int k = 0; k < many; k++) {
                    double d = rows.get(i) + run * (k + 0.5) / many - 0.5;
                    if (d - last >= APART && off(d - center, wide - WALL, floor.straight(), floor.radius()) > room(floor.radius()) + 0.25) {
                        out.add(hall.floor(level, d, (wide - WALL) * way));
                        last = d;
                    }
                }
                i = until + 1;
            }
        }
        return out;
    }

    private static @Nullable BallFloor fit(Hall hall, boolean[][] free, int deep, int pairs) {
        BallFloor best = null;
        double most = -1.0e9;
        for (double radius = 3.25; radius >= 1.25; radius -= 0.25) {
            for (double straight = 12.0; straight >= 0.0; straight -= 0.5) {
                double spacing = (2.0 * straight + Mth.TWO_PI * radius) / pairs;
                if (spacing < CLOSE || spacing > LOOSE) {
                    continue;
                }
                double half = straight / 2.0 + radius + room(radius);
                for (int d = Mth.ceil(NEAR - 0.5 + half); d <= deep - 0.5 - half; d++) {
                    // am liebsten gut dreieinhalb Blöcke zwischen den Paaren, weite Bögen, und nicht gleich vor der Tür
                    double worth = -Math.abs(Math.min(spacing, 4.4) - 3.7) * 4.0 + radius * 2.0 - Math.max(0.0, d + half - (deep - 1.5)) * 1.5;
                    if (worth > most && clear(free, deep, d, straight, radius)) {
                        most = worth;
                        best = new BallFloor(new Vec3(hall.at(d, 0.0).x, hall.floor(), hall.at(d, 0.0).z), hall.facing(), straight, radius, pairs);
                    }
                }
            }
        }
        return best;
    }

    private static boolean clear(boolean[][] free, int deep, int center, double straight, double radius) {
        double room = room(radius) + EDGE;
        int reach = Mth.ceil(straight / 2.0 + radius + room);
        int side = Mth.ceil(radius + room);
        for (int d = center - reach; d <= center + reach; d++) {
            for (int s = -side; s <= side; s++) {
                if (Math.abs(off(d - center, s, straight, radius)) < room && (d < 0 || d >= deep || Math.abs(s) > WIDE || !free[d][s + WIDE])) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Plätze mit etwas Abstand zueinander; {@code beside}: nur neben der Tanzfläche (ist dort keiner, auf den Stufen neben dem Thron und am Rand vor der Tür). */
    private static List<Vec3> spread(ServerLevel level, Hall hall, BallFloor floor, List<double[]> standing, List<Vec3> candles, boolean beside) {
        double center = hall.depth(floor.center());
        double away = room(floor.radius()) + BODY;
        List<double[]> out = new ArrayList<>();
        List<double[]> sorted = new ArrayList<>(standing);
        sorted.sort(Comparator.comparingDouble(p -> off(p[0] - center, p[1], floor.straight(), floor.radius())));
        for (double[] p : sorted) {
            double off = off(p[0] - center, p[1], floor.straight(), floor.radius());
            // (wer zusieht, steht auch nicht mitten im Gang zur Tür)
            if (beside && (off < away || Math.abs(p[1]) < 1.5 && p[0] > center) || out.stream().anyMatch(q -> Math.hypot(q[0] - p[0], q[1] - p[1]) < (beside ? 1.15 : 1.6))) {
                continue;
            }
            Vec3 at = hall.at(p[0], p[1]);
            if (candles.stream().noneMatch(candle -> Math.hypot(candle.x - at.x, candle.z - at.z) < CLEAR)) {
                out.add(p);
            }
        }
        List<Vec3> places = new ArrayList<>(out.stream().map(p -> hall.floor(level, p[0], p[1])).toList());
        if (beside && places.size() < 7) {
            for (double[] p : new double[][] {{1, -3}, {1, 3}, {2, -3}, {2, 3}, {0, -3}, {0, 3}, {3, -4}, {3, 4}, {hall.length() - 1.0, -3}, {hall.length() - 1.0, 3}, {hall.length() - 1.0, -4},
                    {hall.length() - 1.0, 4}}) {
                Vec3 at = hall.stand(level, p[0], p[1]);
                if (at != null && places.stream().noneMatch(other -> other.distanceTo(at) < 1.1) && candles.stream().noneMatch(candle -> candle.distanceTo(at) < CLEAR)
                        && Math.abs(off(p[0] - center, p[1], floor.straight(), floor.radius())) > away) {
                    places.add(at);
                }
            }
        }
        return places;
    }
}
