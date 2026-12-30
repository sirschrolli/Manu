package io.github.sirschrolli.kingdomsatwar.entity.mind;

import net.minecraft.util.Mth;

/**
 * Die Plätze rings um einen Gegner (seit 2.0): gleichmäßig verteilt, symmetrisch zu der Seite, von der die meisten kommen. Die äußeren schwenken links und
 * rechts herum, bis der Kreis geschlossen ist; niemandes Weg kreuzt den eines anderen.
 */
public final class Circle {
    /** Erst wenn sie so deutlich von einer Seite kommen (0: ringsum verteilt, 1: alle am selben Fleck), richtet sich der Kreis neu aus. */
    private static final double ONE_SIDED = 0.34;

    private Circle() {}

    /** Die Mitte ihrer Seite (Winkel um den Gegner, Bogenmaß); stehen sie schon ringsum, bleibt es bei der bisherigen. */
    public static double middle(double[] angles, double before) {
        double x = 0.0;
        double z = 0.0;
        for (double a : angles) {
            x += Math.cos(a);
            z += Math.sin(a);
        }
        return Double.isNaN(before) || Math.sqrt(x * x + z * z) > ONE_SIDED * angles.length ? Math.atan2(z, x) : before;
    }

    /** Für jeden sein Platz. {@code sorted}: wo sie gerade stehen, aufsteigend. */
    public static double[] places(double[] sorted, double middle) {
        int n = sorted.length;
        double step = Mth.TWO_PI / n;
        int best = 0;
        double least = Double.MAX_VALUE;
        for (int shift = 0; shift < n; shift++) {
            double way = 0.0;
            for (int i = 0; i < n; i++) {
                double off = wrap(sorted[i] - place(middle, step, (i + shift) % n, n));
                way += off * off;
            }
            if (way < least) {
                least = way;
                best = shift;
            }
        }
        double[] out = new double[n];
        for (int i = 0; i < n; i++) {
            out[i] = place(middle, step, (i + best) % n, n);
        }
        return out;
    }

    private static double place(double middle, double step, int index, int n) {
        return middle + (index - (n - 1) * 0.5) * step;
    }

    public static double wrap(double angle) {
        double a = angle % Mth.TWO_PI;
        return a > Math.PI ? a - Mth.TWO_PI : a < -Math.PI ? a + Mth.TWO_PI : a;
    }
}
