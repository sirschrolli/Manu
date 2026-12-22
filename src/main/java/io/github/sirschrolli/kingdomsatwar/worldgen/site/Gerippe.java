package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Gebeine der Riesen (seit 1.0 Beta 18): ein Knochenbaukasten für das Drachengrab, den Seedrachen und die Riesenknochen im Nether. Vorher waren
 * das Ketten aus einzelnen Knochenblöcken, die aus der Nähe wie Gerümpel aussahen; jetzt haben die Knochen Stärke und Gelenkköpfe, die
 * Wirbelsäule einzelne Wirbel mit Dornen, Rippen sind weite, freistehende Bögen, und der Schädel ist eine richtige Form mit
 * Augenhöhlen, Schläfenfenstern, Nüstern, Zähnen und Hörnern.
 *
 * <p>Alles ist reine Rechnung aus den übergebenen Punkten – jeder Chunk kommt auf dieselben Blöcke. Wer zuerst kommt, bleibt: Ein Knochen
 * dreht den anderen nicht um.
 */
final class Gerippe {
    private final VillageBuilder b;
    private final int salz;
    /** Was in Augenhöhlen und Nüstern ist: Luft, unter Wasser Wasser. */
    private final Zier.Stoff hohl;
    private final Set<Long> belegt = new HashSet<>();

    Gerippe(VillageBuilder b, int salz) {
        this(b, salz, Zier.rein(Blocks.AIR));
    }

    Gerippe(VillageBuilder b, int salz, Zier.Stoff hohl) {
        this.b = b;
        this.salz = salz;
        this.hohl = hohl;
    }

    /** Ein Block Knochen; in Flecken ausgeblichen (Calcit) oder blank gerieben (Quarz). */
    void put(int x, int y, int z, Direction.Axis axis) {
        if (!this.belegt.add(BlockPos.asLong(x, y, z)) || !this.b.here(x, y, z)) {
            return;
        }
        float f = Zier.fleck(this.b, x, y, z, 2.4, this.salz);
        this.b.set(x, y, z, f < 0.07f ? Blocks.CALCITE.defaultBlockState() : f > 0.95f ? Blocks.SMOOTH_QUARTZ.defaultBlockState()
                : Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
    }

    private static Direction.Axis achse(double dx, double dy, double dz) {
        double ax = Math.abs(dx);
        double ay = Math.abs(dy);
        double az = Math.abs(dz);
        return ay >= ax && ay >= az ? Direction.Axis.Y : ax >= az ? Direction.Axis.X : Direction.Axis.Z;
    }

    /** Ein Knauf: eine Kugel aus Knochen (Gelenkkopf). */
    void knauf(double cx, double cy, double cz, double r, Direction.Axis axis) {
        for (int x = (int) Math.floor(cx - r); x <= Math.ceil(cx + r); x++) {
            for (int y = (int) Math.floor(cy - r); y <= Math.ceil(cy + r); y++) {
                for (int z = (int) Math.floor(cz - r); z <= Math.ceil(cz + r); z++) {
                    if ((x - cx) * (x - cx) + (y - cy) * (y - cy) + (z - cz) * (z - cz) <= r * r) {
                        this.put(x, y, z, axis);
                    }
                }
            }
        }
    }

    /** Ein Knochen von Punkt zu Punkt, Halbmesser von {@code r0} nach {@code r1}; dünne hängen mit Flächen zusammen. */
    void knochen(double[] a, double[] c, double r0, double r1) {
        double dx = c[0] - a[0];
        double dy = c[1] - a[1];
        double dz = c[2] - a[2];
        Direction.Axis axis = achse(dx, dy, dz);
        int steps = Math.max(1, (int) Math.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz) * 2.2));
        int px = 0;
        int py = 0;
        int pz = 0;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double x = a[0] + dx * t;
            double y = a[1] + dy * t;
            double z = a[2] + dz * t;
            double r = r0 + (r1 - r0) * t;
            int bx = (int) Math.round(x);
            int by = (int) Math.round(y);
            int bz = (int) Math.round(z);
            if (r >= 0.8) {
                this.knauf(x, y, z, r, axis);
            }
            this.put(bx, by, bz, axis);
            if (i > 0) {
                if (bx != px && (by != py || bz != pz)) {
                    this.put(bx, py, pz, axis);
                }
                if (by != py && bz != pz) {
                    this.put(bx, by, pz, axis);
                }
            }
            px = bx;
            py = by;
            pz = bz;
        }
    }

    /** Eine Kette von Knochen durch die Punkte, vom ersten zum letzten gleichmäßig dünner; {@code knauf} &gt; 0: Gelenkköpfe an den Punkten. */
    void kette(double r0, double r1, double knauf, double[]... p) {
        for (int i = 0; i + 1 < p.length; i++) {
            double t0 = i / (double) (p.length - 1);
            double t1 = (i + 1) / (double) (p.length - 1);
            this.knochen(p[i], p[i + 1], r0 + (r1 - r0) * t0, r0 + (r1 - r0) * t1);
        }
        if (knauf > 0) {
            for (int i = 0; i < p.length; i++) {
                double[] q = p[i];
                double[] r = p[i + 1 < p.length ? i + 1 : i - 1];
                this.knauf(q[0], q[1], q[2], knauf, achse(r[0] - q[0], r[1] - q[1], r[2] - q[2]));
            }
        }
    }

    /** Eine glatte Kurve durch die Punkte (Catmull-Rom), je Abschnitt {@code je} Stücke. */
    static double[][] kurve(int je, double[]... p) {
        double[][] out = new double[(p.length - 1) * je + 1][];
        for (int i = 0; i + 1 < p.length; i++) {
            double[] a = p[Math.max(0, i - 1)];
            double[] c = p[i];
            double[] d = p[i + 1];
            double[] e = p[Math.min(p.length - 1, i + 2)];
            for (int k = 0; k < je; k++) {
                out[i * je + k] = punkt(a, c, d, e, k / (double) je);
            }
        }
        out[out.length - 1] = p[p.length - 1];
        return out;
    }

    private static double[] punkt(double[] a, double[] c, double[] d, double[] e, double t) {
        double[] r = new double[3];
        for (int i = 0; i < 3; i++) {
            r[i] = 0.5 * (2 * c[i] + (d[i] - a[i]) * t + (2 * a[i] - 5 * c[i] + 4 * d[i] - e[i]) * t * t + (3 * c[i] - a[i] - 3 * d[i] + e[i]) * t * t * t);
        }
        return r;
    }

    /**
     * Die Wirbelsäule entlang einer {@link #kurve}: dünn, alle {@code abstand} Blöcke ein dicker Wirbel mit Querfortsätzen und einem Dorn.
     * {@code dick} und {@code dorn} geben Stärke und Dornhöhe am Schwanz, in der Mitte und am Kopf an.
     */
    void wirbel(double[][] kurve, double abstand, double[] dick, int[] dorn) {
        double weg = 0;
        double naechster = abstand * 0.5;
        int n = kurve.length - 1;
        for (int i = 0; i < n; i++) {
            double[] a = kurve[i];
            double[] c = kurve[i + 1];
            double len = Math.sqrt((c[0] - a[0]) * (c[0] - a[0]) + (c[1] - a[1]) * (c[1] - a[1]) + (c[2] - a[2]) * (c[2] - a[2]));
            double t = i / (double) n;
            double r = verlauf(dick, t);
            this.knochen(a, c, r * 0.62, r * 0.62);
            while (naechster <= weg + len) {
                double s = (naechster - weg) / len;
                double x = a[0] + (c[0] - a[0]) * s;
                double y = a[1] + (c[1] - a[1]) * s;
                double z = a[2] + (c[2] - a[2]) * s;
                Direction.Axis axis = achse(c[0] - a[0], c[1] - a[1], c[2] - a[2]);
                // dünne Wirbel am Schwanzende bleiben einfache Knöpfe: halb im Grund versunken sähen sie mit Fortsätzen wie Kreuze aus
                boolean gross = r > 0.95;
                this.knauf(x, y, z, gross ? r + 0.15 : 0.75, axis);
                // Querfortsätze: quer zur Laufrichtung in der Ebene
                double qx = c[2] - a[2];
                double qz = a[0] - c[0];
                double ql = Math.max(0.001, Math.sqrt(qx * qx + qz * qz));
                double quer = r + 1.1;
                if (gross) {
                    this.knochen(new double[] {x - qx / ql * quer, y, z - qz / ql * quer}, new double[] {x + qx / ql * quer, y, z + qz / ql * quer}, 0.5, 0.5);
                }
                int h = (int) Math.round(verlauf(new double[] {dorn[0], dorn[1], dorn[2]}, t));
                int oben = (int) Math.round(y + r * 0.6);
                for (int k = 1; k <= h; k++) {
                    this.put((int) Math.round(x), oben + k, (int) Math.round(z), Direction.Axis.Y);
                }
                naechster += abstand;
            }
            weg += len;
        }
    }

    private static double verlauf(double[] w, double t) {
        double u = t * (w.length - 1);
        int i = Math.min(w.length - 2, (int) u);
        return w[i] + (w[i + 1] - w[i]) * (u - i);
    }

    /**
     * Ein Rippenpaar: von der Wirbelsäule (x, y, z) in weitem Bogen nach außen und hinab, unten wieder nach innen gekrümmt. {@code weit} ist die
     * halbe Breite, {@code hoch} die Höhe bis zur Spitze, {@code neigung} neigt sie nach vorn oder hinten. {@code links}/{@code rechts}: wie viel vom
     * Bogen noch steht (1 = ganz).
     */
    void rippen(double x, double y, double z, double weit, double hoch, double neigung, double dick, double links, double rechts) {
        double ende = 2.45;
        double unten = (1.0 - Math.cos(ende)) / 2.0;
        for (int s = -1; s <= 1; s += 2) {
            double bis = ende * (s < 0 ? links : rechts);
            int n = Math.max(4, (int) (18 * bis / ende));
            double[] vorher = null;
            for (int i = 0; i <= n; i++) {
                double a = bis * i / n;
                double[] p = {x + s * (0.6 + weit * Math.sin(a)), y - hoch * (1.0 - Math.cos(a)) / 2.0 / unten, z + neigung * a};
                if (vorher != null) {
                    double t = i / (double) n;
                    this.knochen(vorher, p, dick * (1.0 - 0.35 * t), dick * (1.0 - 0.35 * t));
                }
                vorher = p;
            }
        }
    }

    // =====================================================================================
    // Der Schädel
    // =====================================================================================

    /** Stützstellen von hinten nach vorn: Abstand vom Hinterhaupt, halbe Breite, Oberkante, Unterkante des Oberschädels. */
    private static final double[][] FORM = {{-0.8, 1.6, 5.0, 3.0}, {0.6, 3.1, 6.2, 2.2}, {2.5, 4.0, 6.9, 1.8}, {4.8, 4.3, 6.6, 1.8}, {6.4, 3.4, 5.4, 2.0}, {8.0, 2.9, 4.7, 2.2},
            {10.0, 2.6, 4.3, 2.2}, {12.0, 2.4, 4.2, 2.2}, {13.4, 1.7, 3.6, 2.4}};

    private static double form(int spalte, double w) {
        for (int i = 0; i + 1 < FORM.length; i++) {
            if (w <= FORM[i + 1][0]) {
                double t = Math.clamp((w - FORM[i][0]) / (FORM[i + 1][0] - FORM[i][0]), 0.0, 1.0);
                return FORM[i][spalte] + (FORM[i + 1][spalte] - FORM[i][spalte]) * t;
            }
        }
        return FORM[FORM.length - 1][spalte];
    }

    /** Wie weit (u, v, w) von der Achse des Oberschädels weg ist, gemessen an seiner Außenfläche (≤ 1 innen). */
    private static double innen(double u, double v, double w) {
        if (w < FORM[0][0] || w > FORM[FORM.length - 1][0]) {
            return 9.0;
        }
        double oben = form(2, w);
        double unten = form(3, w);
        double q = Math.abs(u) / form(1, w);
        double h = Math.abs(v - (oben + unten) / 2.0) / ((oben - unten) / 2.0);
        return Math.pow(Math.pow(q, 2.8) + Math.pow(h, 2.8), 1.0 / 2.8);
    }

    private static boolean loch(double u, double v, double w, double cu, double cv, double cw, double ru, double rv, double rw) {
        double a = (Math.abs(u) - cu) / ru;
        double c = (v - cv) / rv;
        double d = (w - cw) / rw;
        return a * a + c * c + d * d <= 1.0;
    }

    /**
     * Ein Drachenschädel, das Hinterhaupt bei (ox, oz) auf dem Boden {@code oy}, die Schnauze zeigt nach {@code blick}; {@code s} ist der Maßstab (1: neun
     * breit, vierzehn lang). Der Unterkiefer liegt am Boden, {@code offen} hebt die Schnauze um so viele Blöcke. In den Augenhöhlen glimmt
     * {@code glut}; {@code zahnOben}/{@code zahnUnten} sind die Zähne (null: Knochen). {@code hoerner}: 0 bis 2 Paare.
     */
    void schaedel(double ox, int oy, double oz, Direction blick, double s, double offen, @Nullable BlockState glut, @Nullable BlockState zahnOben,
            @Nullable BlockState zahnUnten, int hoerner) {
        Direction rechts = blick.getClockWise();
        int R = (int) Math.ceil(15 * s);
        for (int x = (int) Math.floor(ox - R); x <= Math.ceil(ox + R); x++) {
            for (int z = (int) Math.floor(oz - R); z <= Math.ceil(oz + R); z++) {
                if (!this.b.here(x, oy, z)) {
                    continue;
                }
                double w = ((x - ox) * blick.getStepX() + (z - oz) * blick.getStepZ()) / s;
                double u = ((x - ox) * rechts.getStepX() + (z - oz) * rechts.getStepZ()) / s;
                if (w < -1.0 || w > 13.6 || Math.abs(u) > 5.0) {
                    continue;
                }
                double hub = offen * Math.max(0.0, w) / 13.0;
                for (int y = 0; y <= Math.ceil(8 * s + offen); y++) {
                    double v = (y - hub) / s;
                    double d = innen(u, v, w);
                    if (d <= 1.0) {
                        boolean auge = loch(u, v, w, 4.0, 4.5, 5.3, 2.0, 1.25, 1.5);
                        boolean schlaefe = loch(u, v, w, 4.2, 4.4, 1.9, 1.6, 1.1, 1.0);
                        boolean nase = loch(u, v, w, 1.5, 4.2, 12.2, 0.8, 0.9, 0.9);
                        double dick = 1.0 - 1.15 / (s * Math.min(form(1, w), (form(2, w) - form(3, w)) / 2.0 + 0.6));
                        if (auge || schlaefe || nase || d < dick) {
                            Zier.set(this.b, x, oy + y, z, this.hohl);
                            this.belegt.add(BlockPos.asLong(x, oy + y, z));
                        } else {
                            this.put(x, oy + y, z, Math.abs(u) > form(1, w) * 0.72 ? rechts.getAxis() : Direction.Axis.Y);
                        }
                    }
                    // der Unterkiefer: ein U am Boden, hinten als Ast hinauf zum Gelenk
                    double kw = form(1, w);
                    boolean rand = Math.abs(u) <= kw + 0.1 && Math.abs(u) > kw - 1.25 / s;
                    boolean kinn = w > 12.2 && Math.abs(u) <= kw;
                    double kv = y / s;
                    if (w >= 1.4 && w <= 13.2 && (rand && kv <= (w < 3.4 ? 2.4 : 0.6) || kinn && kv <= 0.6)) {
                        this.put(x, oy + y, z, blick.getAxis());
                    }
                }
            }
        }
        for (int seite = -1; seite <= 1; seite += 2) {
            if (glut != null) {
                double[] g = this.welt(ox, oy, oz, blick, s, seite * 2.2, 4.4 + offen * 0.35 / s, 5.2);
                this.b.set((int) Math.round(g[0]), (int) Math.round(g[1]), (int) Math.round(g[2]), glut);
            }
            // Zähne: oben und unten abwechselnd, vorn der Fangzahn doppelt lang
            for (int k = 0; k * 1.9 / s <= 6.0; k++) {
                double w = 6.8 + k * 1.9 / s;
                double u = seite * (form(1, w) - 0.55 / s);
                double hub = offen * w / 13.0;
                double[] o = this.welt(ox, oy, oz, blick, s, u, form(3, w) + hub / s, w);
                boolean fang = w > 11.4;
                for (int i = 1; i <= (fang ? 2 : 1); i++) {
                    this.zahn((int) Math.round(o[0]), (int) Math.floor(o[1]) - i + 1, (int) Math.round(o[2]), zahnOben);
                }
                double[] q = this.welt(ox, oy, oz, blick, s, seite * (form(1, w + 0.9 / s) - 0.55 / s), 0.0, w + 0.9 / s);
                this.zahn((int) Math.round(q[0]), oy + (int) Math.floor(0.6 * s) + 1, (int) Math.round(q[2]), zahnUnten);
            }
            if (hoerner >= 1) {
                this.kette(1.05 * s, 0.45, 0, kurve(4, this.welt(ox, oy, oz, blick, s, seite * 2.6, 6.4, 1.6), this.welt(ox, oy, oz, blick, s, seite * 3.8, 8.3, -1.2),
                        this.welt(ox, oy, oz, blick, s, seite * 4.6, 9.3, -4.4), this.welt(ox, oy, oz, blick, s, seite * 4.2, 11.4, -7.6)));
            }
            if (hoerner >= 2) {
                this.kette(0.8 * s, 0.4, 0, kurve(3, this.welt(ox, oy, oz, blick, s, seite * 3.9, 4.0, 1.4), this.welt(ox, oy, oz, blick, s, seite * 5.6, 4.4, -0.6),
                        this.welt(ox, oy, oz, blick, s, seite * 6.2, 5.6, -3.0)));
            }
            // Brauenwulst
            this.knochen(this.welt(ox, oy, oz, blick, s, seite * 3.9, 6.3, 3.4), this.welt(ox, oy, oz, blick, s, seite * 3.4, 5.9, 6.6), 0.5, 0.5);
        }
    }

    private void zahn(int x, int y, int z, @Nullable BlockState state) {
        if (this.belegt.add(BlockPos.asLong(x, y, z))) {
            this.b.set(x, y, z, state != null ? state : Blocks.BONE_BLOCK.defaultBlockState());
        }
    }

    private double[] welt(double ox, int oy, double oz, Direction blick, double s, double u, double v, double w) {
        Direction rechts = blick.getClockWise();
        return new double[] {ox + s * (u * rechts.getStepX() + w * blick.getStepX()), oy + s * v, oz + s * (u * rechts.getStepZ() + w * blick.getStepZ())};
    }

    // =====================================================================================
    // Flügel und Pranken
    // =====================================================================================

    /**
     * Ein Flügel: Oberarm, Unterarm, Daumenkralle, von der Hand aus lange gebogene Finger zu den {@code spitzen}; dazwischen hängen Fetzen der
     * Flughaut ({@code haut}, Anteil {@code fetzen}), nach außen hin weniger.
     */
    void schwinge(double[] schulter, double[] ellbogen, double[] hand, double[][] spitzen, double dick, double bogen, float fetzen, DyeColor... haut) {
        this.kette(dick, dick * 0.8, dick + 0.35, schulter, ellbogen, hand);
        this.knochen(hand, new double[] {hand[0] + Math.signum(hand[0] - schulter[0]) * 1.4, hand[1] + 2.6, hand[2] + 1.4}, 0.6, 0.5);
        double[][][] finger = new double[spitzen.length][][];
        for (int i = 0; i < spitzen.length; i++) {
            double[] mitte = {hand[0] + (spitzen[i][0] - hand[0]) * 0.55, hand[1] + (spitzen[i][1] - hand[1]) * 0.35 + bogen, hand[2] + (spitzen[i][2] - hand[2]) * 0.55};
            finger[i] = kurve(8, hand, mitte, spitzen[i]);
            this.kette(dick * 0.62, 0.45, 0, finger[i]);
        }
        for (int i = 0; i + 1 < finger.length; i++) {
            this.haut(finger[i], finger[i + 1], fetzen, haut);
        }
    }

    /** Fetzen der Flughaut zwischen zwei Fingern. */
    void haut(double[][] a, double[][] c, float fetzen, DyeColor... farben) {
        int n = (a.length - 1) * 3;
        for (int i = 1; i <= n; i++) {
            double t = i / (double) n;
            double[] p = stelle(a, t);
            double[] q = stelle(c, t);
            double weit = Math.sqrt((p[0] - q[0]) * (p[0] - q[0]) + (p[1] - q[1]) * (p[1] - q[1]) + (p[2] - q[2]) * (p[2] - q[2]));
            int m = Math.max(2, (int) Math.ceil(weit * 1.6));
            for (int k = 1; k < m; k++) {
                double s = k / (double) m;
                int x = (int) Math.round(p[0] + (q[0] - p[0]) * s);
                int y = (int) Math.round(p[1] + (q[1] - p[1]) * s - 1.3 * t * 4 * s * (1 - s));
                int z = (int) Math.round(p[2] + (q[2] - p[2]) * s);
                float f = Zier.fleck(this.b, x, y, z, 3.0, this.salz + 7);
                if (f > fetzen * (1.25 - 0.75 * t) || y < 0 || this.belegt.contains(BlockPos.asLong(x, y, z)) || !this.b.get(x, y, z).isAir()) {
                    continue;
                }
                DyeColor farbe = farben[Math.min(farben.length - 1, (int) (Zier.fleck(this.b, x, y, z, 2.0, this.salz + 9) * farben.length))];
                this.b.set(x, y, z, Blocks.WOOL.pick(farbe));
            }
        }
    }

    private static double[] stelle(double[][] p, double t) {
        double u = t * (p.length - 1);
        int i = Math.min(p.length - 2, (int) u);
        double s = u - i;
        return new double[] {p[i][0] + (p[i + 1][0] - p[i][0]) * s, p[i][1] + (p[i + 1][1] - p[i][1]) * s, p[i][2] + (p[i + 1][2] - p[i][2]) * s};
    }

    /** Ein Bein aus drei Knochen mit Gelenken, unten drei Zehen, die in Richtung {@code vor} (−1/1 entlang z) zeigen und nach vorn dünner werden. */
    void bein(double[] huefte, double[] knie, double[] ferse, double dick, int vor, double zehen) {
        this.kette(dick, dick * 0.8, dick + 0.3, huefte, knie, ferse);
        for (int k = -1; k <= 1; k++) {
            double[] mitte = {ferse[0] + k * zehen * 0.45, ferse[1] + 0.7, ferse[2] + vor * zehen * 0.55};
            double[] spitze = {ferse[0] + k * zehen * 0.75, Math.min(ferse[1], 0.0), ferse[2] + vor * zehen};
            this.kette(0.6, 0.45, 0, kurve(3, ferse, mitte, spitze));
        }
    }
}
