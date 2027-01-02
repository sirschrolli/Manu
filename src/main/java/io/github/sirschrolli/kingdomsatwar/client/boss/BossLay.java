package io.github.sirschrolli.kingdomsatwar.client.boss;

import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonPoser;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * Übersetzt die Haltung eines Angriffs ({@link DragonMotion}, geglättet von {@link DragonRig}) auf den Leib der neuen Boss-Drachen (seit 2.0): Die Winkel von Hals und
 * Schwanz verteilen sich auf ihre Glieder, und aus den Winkeln der Beine wird, wohin die Füße gehen – was am Boden bleibt, bleibt dort stehen, was sich hebt, hebt sich.
 */
final class BossLay {
    /** Ein Bein der ersten Boss-Drachen: Hüfte, Winkel und Länge von Ober- und Unterschenkel. Für dieses Bein sind die Winkel der Angriffe gedacht. */
    private record Limb(float x, float y, float z, float a1, float l1, float a2, float l2) {}

    private static final Limb FRONT = new Limb(11.5f, 4.0f, -14.0f, 0.1396f, 12.9f, -0.2443f, 11.4f);
    private static final Limb HIND = new Limb(12.0f, 2.0f, 14.0f, -0.2094f, 14.4f, 0.5934f, 11.9f);

    private final Vector3f foot = new Vector3f();
    private final Vector3f part = new Vector3f();

    void fill(DragonPoser.Extra e, BossRenderState s) {
        e.sink = s.bodyY;
        e.pitch = s.bodyPitch;
        e.yaw = s.bodyYaw;
        e.roll = s.bodyRoll;
        e.chest = s.chest;
        share(s.neckPitch, e.neck[0]);
        share(s.neckYaw, e.neck[1]);
        share(s.neckRoll, e.neck[2]);
        e.head[0] = s.headPitch;
        e.head[1] = s.headYaw;
        e.head[2] = s.headRoll;
        e.jaw = s.jaw;
        share(s.tailPitch, e.tail[0]);
        share(s.tailYaw, e.tail[1]);
        for (int k = 0; k < 4; k++) {
            this.foot(k < 2 ? FRONT : HIND, (k & 1) == 0 ? 1.0f : -1.0f, s, s.legs[k], e.feet[k]);
        }
        for (int side = 0; side < 2; side++) {
            e.open[side][0] = 1.0f - s.foldArm[side];
            e.open[side][1] = 1.0f - s.foldFore[side];
            e.open[side][2] = 1.0f - s.foldHand[side];
        }
        e.raise = s.raise;
        e.sweep = s.sweep;
        e.beat = s.flapAmp;
        e.flap = s.flap;
        e.still = s.airBlend > 0.05f ? Mth.clamp(1.0f - s.flapAmp / s.airBlend, 0.0f, 1.0f) : 0.0f;
        e.shut = Math.max(s.deathSeconds > 0.0f ? BossAnim.rise(s.deathSeconds, 2.4f, 3.6f) : 0.0f,
                s.bossState == io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity.State.SLUMBER ? BossAnim.rise(s.stateTime, 1.0f, 2.2f) : 0.0f);
    }

    /** Verteilt die Winkel einer Kette auf eine Kette mit anderer Zahl von Gliedern: Jedes Stück des Weges biegt sich gleich weit. */
    static void share(float[] from, float[] to) {
        int n = from.length;
        for (int j = 0; j < to.length; j++) {
            float a = (float) j * n / to.length;
            float z = (float) (j + 1) * n / to.length;
            float sum = 0.0f;
            for (int i = (int) a; i < n && i < z; i++) {
                sum += from[i] * (Math.min(z, i + 1) - Math.max(a, i));
            }
            to[j] = sum;
        }
    }

    /** Wohin der Fuß gegenüber seinem Platz am Boden geht. */
    private void foot(Limb limb, float side, BossRenderState s, float[] v, float[] out) {
        float a = limb.a1 + v[DragonPose.UPPER_X];
        float b = a + limb.a2 + v[DragonPose.SHIN_X];
        this.foot.set(0.0f, limb.l1 * Mth.cos(a) + limb.l2 * Mth.cos(b), limb.l1 * Mth.sin(a) + limb.l2 * Mth.sin(b)).rotateZ(v[DragonPose.UPPER_Z]);
        this.foot.add(side * limb.x, limb.y, limb.z).rotateX(s.bodyPitch).rotateY(s.bodyYaw).rotateZ(s.bodyRoll).add(0.0f, s.bodyY, 0.0f);
        float r = limb.a1 + limb.a2;
        this.part.set(side * limb.x, limb.y + limb.l1 * Mth.cos(limb.a1) + limb.l2 * Mth.cos(r), limb.z + limb.l1 * Mth.sin(limb.a1) + limb.l2 * Mth.sin(r));
        this.foot.sub(this.part);
        float raised = Math.max(0.0f, -this.foot.y - 1.2f);
        float w = BossAnim.smooth(raised / 5.0f);
        // wer breitbeinig steht, bleibt am Boden, setzt die Füße aber weiter außen auf
        out[0] = this.foot.x * Math.max(w, Math.abs(v[DragonPose.UPPER_Z]) > 0.02f ? 0.6f : 0.0f);
        out[1] = raised;
        out[2] = -this.foot.z * w;
        out[3] = Mth.clamp((s.bodyPitch + v[DragonPose.UPPER_X] + v[DragonPose.SHIN_X] + v[DragonPose.FOOT_X]) * 0.8f, -0.4f, 1.2f) * w;
    }
}
