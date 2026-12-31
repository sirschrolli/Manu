package io.github.sirschrolli.kingdomsatwar.client.beast;

import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Stellt ein dreigliedriges Bein (Spinnen, Echsen): Die Hüfte sitzt am Leib, der Fuß steht auf seinem Platz, das Knie ragt nach oben, und der Fuß lehnt ein
 * wenig nach außen. Reicht das nicht, streckt es sich. Dieselbe Rechnung wie {@code beuge} in tools/wesen/spinne.py; alles im Modell (y nach unten, −z vorn).
 *
 * <p>Gebaut sind die Beine ausgestreckt zur Seite (links +x, rechts −x), ihre Oberseite zeigt nach oben.
 */
final class LegSolver {
    /** Eingabe: Hüfte, Fußplatz, wo oben ist. */
    final Vector3f hip = new Vector3f();
    final Vector3f goal = new Vector3f();
    final Vector3f up = new Vector3f();
    /** Ergebnis: die Drehungen der drei Glieder, jede im Raum des Glieds davor ({@link #turn} braucht dazu die Drehung des Leibs). */
    final Quaternionf[] bends = {new Quaternionf(), new Quaternionf(), new Quaternionf()};

    private final Vector3f way = new Vector3f();
    private final Vector3f out = new Vector3f();
    private final Vector3f toe = new Vector3f();
    private final Vector3f line = new Vector3f();
    private final Vector3f pole = new Vector3f();
    private final Vector3f knee = new Vector3f();
    private final Vector3f ankle = new Vector3f();
    private final Vector3f across = new Vector3f();
    private final Vector3f x = new Vector3f();
    private final Vector3f y = new Vector3f();
    private final Vector3f z = new Vector3f();
    private final Matrix3f frame = new Matrix3f();
    private final Quaternionf first = new Quaternionf();
    private final Quaternionf second = new Quaternionf();
    private final Quaternionf third = new Quaternionf();

    /**
     * @param straight wie gestreckt es sein soll (0: steht, 1: ganz gestreckt)
     * @param body     die Drehung des Knochens, an dem das Bein sitzt
     */
    void turn(BeastShape.Leg leg, float straight, Quaternionf body) {
        float a = leg.a();
        float b = leg.b();
        float c = leg.c();
        this.goal.sub(this.hip, this.way);
        float high = this.way.dot(this.up);
        this.out.set(this.up).mul(-high).add(this.way);
        if (this.out.lengthSquared() < 1.0e-4f) {
            this.out.set(leg.side(), 0.0f, 0.0f);
        }
        this.out.normalize();
        if (this.way.lengthSquared() < 1.0e-6f) {
            this.way.set(this.out);
        }
        this.way.normalize();
        float lean = leg.lean() * Mth.DEG_TO_RAD;
        this.toe.set(this.up).mul(-Mth.cos(lean)).fma(Mth.sin(lean), this.out);
        this.blend(this.toe, 1.0f - straight, straight);
        float far = 0.0f;
        for (int i = 0; i < 8; i++) {
            this.line.set(this.goal).fma(-c, this.toe).sub(this.hip);
            far = this.line.length();
            if (far <= (a + b) * 0.985f) {
                break;
            }
            this.blend(this.toe, 0.72f, 0.28f);
        }
        if (far < 1.0e-4f) {
            this.line.set(this.out);
            far = 1.0e-4f;
        }
        this.line.div(far);
        far = Mth.clamp(far, Math.abs(a - b) + 0.05f, (a + b) * 0.9995f);
        // das Knie: nach oben (Spinnen) oder nach außen (Echsen)
        this.pole.set(this.up).mul(leg.pole()).fma(1.0f - leg.pole(), this.out);
        this.pole.fma(-this.pole.dot(this.line), this.line);
        if (this.pole.lengthSquared() < 0.0025f) {
            this.pole.set(this.out).negate().fma(this.out.dot(this.line), this.line);
        }
        this.pole.normalize();
        float along = (a * a - b * b + far * far) / (2.0f * far);
        float rise = Mth.sqrt(Math.max(0.0f, a * a - along * along));
        this.knee.set(this.line).mul(along).fma(rise, this.pole);
        this.ankle.set(this.line).mul(far);
        this.out.cross(this.up, this.across).normalize();
        this.lay(this.knee, leg.side(), this.first);
        this.lay(this.ankle.sub(this.knee), leg.side(), this.second);
        this.lay(this.toe, leg.side(), this.third);
        body.conjugate(this.bends[0]).mul(this.first);
        this.first.conjugate(this.bends[1]).mul(this.second);
        this.second.conjugate(this.bends[2]).mul(this.third);
    }

    /** {@code v} · p + Weg zum Fuß · q, auf Länge 1. */
    private void blend(Vector3f v, float p, float q) {
        v.mul(p).fma(q, this.way);
        if (v.lengthSquared() < 1.0e-6f) {
            v.set(this.way);
        }
        v.normalize();
    }

    /** Die Drehung, die ein ausgestrecktes Glied in die Richtung {@code e} legt. */
    private void lay(Vector3f e, int side, Quaternionf dest) {
        this.x.set(e).normalize().mul(side);
        this.z.set(this.across).mul(side);
        this.z.fma(-this.z.dot(this.x), this.x);
        if (this.z.lengthSquared() < 1.0e-6f) {
            this.z.set(0.0f, 0.0f, -1.0f).fma(this.x.z, this.x);
        }
        this.z.normalize();
        this.z.cross(this.x, this.y);
        // (im Modell zeigen y und z andersherum als beim Bauen)
        this.frame.setColumn(0, this.x).setColumn(1, this.y.negate()).setColumn(2, this.z.negate());
        dest.setFromNormalized(this.frame);
    }
}
