package io.github.sirschrolli.kingdomsatwar.festival.ball;

import io.github.sirschrolli.kingdomsatwar.festival.crown.Hall;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Thronsaal, für den Hofball ausgemessen (seit 2.0): wo getanzt wird, und wo man daneben stehen, trinken und reden kann.
 *
 * @param places alle Stellen neben der Tanzfläche, an denen jemand stehen kann, die nächsten an ihrer Mitte zuerst
 */
public record Ballroom(Hall hall, BallFloor floor, List<Vec3> places) {
    /** So weit nach jeder Seite wird gemessen, so nah am Thron wird nicht getanzt. */
    private static final int WIDE = 10;
    private static final int NEAR = 4;
    /** So viel Platz braucht ein Tänzer neben der Bahn: beim Springtanz steht er fast einen Block daneben, und er hat Schultern und einen weiten Rock. */
    private static final double ROOM = 1.25;
    /** So eng dürfen zwei Paare hintereinander gehen, und so weit sollen sie höchstens auseinander sein. */
    private static final double CLOSE = 2.5;
    private static final double LOOSE = 5.6;
    /** Wer danebensteht, hält so viel Abstand zur Bahn und zu seinem Nachbarn. */
    private static final double ASIDE = 1.45;
    private static final double APART = 1.15;
    public static final int LEAST = 3;

    /** Wie weit ein Punkt (längs, quer, von der Mitte aus) von der Bahn weg ist. */
    private static double off(double along, double across, double straight, double radius) {
        return Math.abs(Math.hypot(Math.max(0.0, Math.abs(along) - straight / 2.0), across) - radius);
    }

    /** Sucht die beste Tanzfläche für so viele Paare; ist der Saal klein, tanzen weniger ({@code null}: Nicht einmal {@link #LEAST} haben Platz). */
    public static @Nullable Ballroom measure(ServerLevel level, Hall hall, int pairs) {
        int deep = Mth.floor(hall.length());
        boolean[][] free = new boolean[deep + 1][2 * WIDE + 1];
        List<double[]> standing = new ArrayList<>();
        for (int d = NEAR - 1; d < deep; d++) {
            for (int s = -WIDE; s <= WIDE; s++) {
                Vec3 at = hall.stand(level, d, s);
                if (at != null && Math.abs(at.y - hall.floor()) < 0.3) {
                    free[d][s + WIDE] = true;
                }
            }
        }
        for (int d = NEAR - 1; d < deep; d++) {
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
                return new Ballroom(hall, floor, aside(level, hall, floor, standing));
            }
        }
        return null;
    }

    private static @Nullable BallFloor fit(Hall hall, boolean[][] free, int deep, int pairs) {
        BallFloor best = null;
        double most = -1.0e9;
        for (double radius = 3.25; radius >= 1.5; radius -= 0.25) {
            for (double straight = 11.0; straight >= 0.0; straight -= 0.5) {
                double spacing = (2.0 * straight + Mth.TWO_PI * radius) / pairs;
                if (spacing < CLOSE || spacing > LOOSE) {
                    continue;
                }
                double half = straight / 2.0 + radius + ROOM;
                for (int d = Mth.ceil(NEAR + half - 0.5); d <= deep - half; d++) {
                    // am liebsten gut drei Blöcke zwischen den Paaren, weite Bögen, und nicht gleich vor der Tür
                    double worth = -Math.abs(Math.min(spacing, 4.2) - 3.6) * 4.0 + radius * 2.0 - Math.max(0.0, d + half - (deep - 1.5)) * 1.5;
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
        int reach = Mth.ceil(straight / 2.0 + radius + ROOM);
        int side = Mth.ceil(radius + ROOM);
        for (int d = center - reach; d <= center + reach; d++) {
            for (int s = -side; s <= side; s++) {
                if (off(d - center, s, straight, radius) < ROOM && (d < 0 || d >= deep || Math.abs(s) > WIDE || !free[d][s + WIDE])) {
                    return false;
                }
            }
        }
        return true;
    }

    private static List<Vec3> aside(ServerLevel level, Hall hall, BallFloor floor, List<double[]> standing) {
        double center = hall.depth(floor.center());
        List<double[]> out = new ArrayList<>();
        standing.sort(Comparator.comparingDouble(p -> off(p[0] - center, p[1], floor.straight(), floor.radius())));
        for (double[] p : standing) {
            double along = p[0] - center;
            boolean inside = Math.hypot(Math.max(0.0, Math.abs(along) - floor.straight() / 2.0), p[1]) < floor.radius();
            // (auch nicht mitten im Gang zur Tür: Dort kommen die Gäste herein)
            if (inside || off(along, p[1], floor.straight(), floor.radius()) < ASIDE || Math.abs(p[1]) < 1.5 && p[0] > center
                    || out.stream().anyMatch(q -> Math.hypot(q[0] - p[0], q[1] - p[1]) < APART)) {
                continue;
            }
            out.add(p);
        }
        return out.stream().map(p -> hall.floor(level, p[0], p[1])).toList();
    }
}
