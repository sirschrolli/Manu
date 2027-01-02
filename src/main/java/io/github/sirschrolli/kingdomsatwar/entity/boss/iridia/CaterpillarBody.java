package io.github.sirschrolli.kingdomsatwar.entity.boss.iridia;

import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadow;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Der lange Leib der Raupe: Das fünfte Glied ist ihre Mitte; was dahinter kommt, kriecht genau dort entlang, wo sie schon war, was davor ist, legt sich in die Kurve. Jedes Glied
 * steigt für sich über Blütenblätter und Zweige. Gerechnet wird auf beiden Seiten gleich: auf dem Server für die Treffer, auf dem Bildschirm für das Bild.
 */
public final class CaterpillarBody {
    public static final int SEGMENTS = 11;
    /** An diesem Glied hängt alles andere (tools/wesen/iridia_clips.py). */
    public static final int ROOT = 4;
    /** So weit liegen die Glieder auseinander (Blöcke). */
    public static final double SPACING = 15.0 / 16.0 * IridiaForm.CATERPILLAR.size;
    private static final int TRAIL = 160;
    private static final double STEP = 0.14;
    private static final float BEND = 27.0f;

    /** Wohin jedes Glied zeigt (Grad, in der Welt) und wie hoch der Boden darunter ist – jetzt und einen Tick vorher. */
    private final float[] yaw = new float[SEGMENTS];
    private final float[] yawO = new float[SEGMENTS];
    private final float[] lift = new float[SEGMENTS];
    private final float[] liftO = new float[SEGMENTS];
    private final double[] x = new double[SEGMENTS];
    private final double[] z = new double[SEGMENTS];
    private final double[] trailX = new double[TRAIL];
    private final double[] trailZ = new double[TRAIL];
    private int newest = -1;
    private int stored;
    private float bend;
    private float lastYaw;

    /** Ein Tick: {@code at} ist ihr Ort, {@code heading} wohin sie zeigt, {@code center} die Mitte der Wiese. */
    public void tick(Vec3 at, float heading, BlockPos center) {
        boolean fresh = this.newest < 0 || Mth.square(at.x - this.trailX[this.newest]) + Mth.square(at.z - this.trailZ[this.newest]) > 64.0;
        if (fresh) {
            this.straight(at, heading);
        } else if (Mth.square(at.x - this.trailX[this.newest]) + Mth.square(at.z - this.trailZ[this.newest]) >= STEP * STEP) {
            this.push(at.x, at.z);
        }
        float turn = Mth.wrapDegrees(heading - this.lastYaw);
        this.lastYaw = heading;
        this.bend += (Mth.clamp(turn * 9.0f, -46.0f, 46.0f) - this.bend) * 0.16f;
        System.arraycopy(this.yaw, 0, this.yawO, 0, SEGMENTS);
        System.arraycopy(this.lift, 0, this.liftO, 0, SEGMENTS);
        this.yaw[ROOT] = heading;
        this.x[ROOT] = at.x;
        this.z[ROOT] = at.z;
        // nach vorn: in die Kurve hinein
        for (int i = ROOT - 1; i >= 0; i--) {
            this.yaw[i] = heading + this.bend * (ROOT - i) / ROOT;
            Vec3 d = direction(this.yaw[i]);
            this.x[i] = this.x[i + 1] + d.x * SPACING;
            this.z[i] = this.z[i + 1] + d.z * SPACING;
        }
        // nach hinten: auf der eigenen Spur
        double[] spot = new double[2];
        for (int i = ROOT + 1; i < SEGMENTS; i++) {
            this.along((i - ROOT) * SPACING, at, spot);
            double dx = this.x[i - 1] - spot[0];
            double dz = this.z[i - 1] - spot[1];
            float want = dx * dx + dz * dz < 1.0e-4 ? this.yaw[i - 1] : (float) (-Mth.atan2(dx, dz) * Mth.RAD_TO_DEG);
            float off = Mth.clamp(Mth.wrapDegrees(want - this.yaw[i - 1]), -BEND, BEND);
            this.yaw[i] = this.yaw[i - 1] + off;
            Vec3 d = direction(this.yaw[i]);
            this.x[i] = this.x[i - 1] - d.x * SPACING;
            this.z[i] = this.z[i - 1] - d.z * SPACING;
        }
        for (int i = 0; i < SEGMENTS; i++) {
            float ground = (float) GiantMeadow.ground(this.x[i] - center.getX() - 0.5, this.z[i] - center.getZ() - 0.5);
            this.lift[i] = fresh ? ground : this.lift[i] + (ground - this.lift[i]) * 0.30f;
        }
        if (fresh) {
            System.arraycopy(this.yaw, 0, this.yawO, 0, SEGMENTS);
            System.arraycopy(this.lift, 0, this.liftO, 0, SEGMENTS);
        }
    }

    private void straight(Vec3 at, float heading) {
        Vec3 d = direction(heading);
        this.stored = 0;
        this.newest = -1;
        for (int i = TRAIL - 1; i >= 0; i--) {
            this.push(at.x - d.x * STEP * i, at.z - d.z * STEP * i);
        }
        this.bend = 0.0f;
        this.lastYaw = heading;
    }

    private void push(double px, double pz) {
        this.newest = (this.newest + 1) % TRAIL;
        this.trailX[this.newest] = px;
        this.trailZ[this.newest] = pz;
        this.stored = Math.min(TRAIL, this.stored + 1);
    }

    /** Ein Punkt auf der Spur, so weit hinter ihr. */
    private void along(double far, Vec3 at, double[] out) {
        double px = at.x;
        double pz = at.z;
        for (int i = 0; i < this.stored; i++) {
            int k = Math.floorMod(this.newest - i, TRAIL);
            double dx = this.trailX[k] - px;
            double dz = this.trailZ[k] - pz;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d >= far) {
                double s = d < 1.0e-6 ? 0.0 : far / d;
                out[0] = px + dx * s;
                out[1] = pz + dz * s;
                return;
            }
            far -= d;
            px = this.trailX[k];
            pz = this.trailZ[k];
        }
        out[0] = px;
        out[1] = pz;
    }

    private static Vec3 direction(float yaw) {
        return new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0.0, Mth.cos(yaw * Mth.DEG_TO_RAD));
    }

    /** Wohin das Glied zeigt (Grad, in der Welt). */
    public float yaw(int i, float partialTick) {
        return Mth.rotLerp(partialTick, this.yawO[i], this.yaw[i]);
    }

    /** Wie hoch der Boden unter dem Glied ist (Blöcke über dem Platz). */
    public float lift(int i, float partialTick) {
        return Mth.lerp(partialTick, this.liftO[i], this.lift[i]);
    }

    /** Wo das Glied am Boden steht (x und z in der Welt, y über dem Platz). */
    public Vec3 foot(int i) {
        return new Vec3(this.x[i], this.lift[i], this.z[i]);
    }
}
