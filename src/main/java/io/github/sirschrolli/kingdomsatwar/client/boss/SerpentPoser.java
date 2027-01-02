package io.github.sirschrolli.kingdomsatwar.client.boss;

import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/**
 * Bewegt Thalassa, die Seeschlange (seit 2.0 mit neuem Leib aus tools/wesen/drachen_bosse.py): fünf Glieder Hals, sechzehn Glieder Leib, zwei Brustflossen in je drei
 * Gliedern, ein Kragen aus sieben Fächern, der sich bei Gefahr aufstellt, und Barteln. Was sie tut, sagt {@link ThalassaMotion}.
 */
final class SerpentPoser {
    private static final int STEP = BeastShape.STEP;
    private static final float DEG = Mth.DEG_TO_RAD;
    /** So hält sie Hals und Kopf in Ruhe (Grad je Glied). */
    private static final float[] NECK = {-28.0f, -16.0f, -6.0f, 6.0f, 12.0f};
    /** Wohin die sieben Fächer des Kragens zeigen (Grad von oben aus). */
    private static final float[] FRILL = {0.0f, 40.0f, -40.0f, 80.0f, -80.0f, 118.0f, -118.0f};

    final BeastPose out;
    private final BeastShape shape;
    private final int root;
    private final int chest;
    private final int[] neck = new int[5];
    private final int head;
    private final int jaw;
    private final int eyes;
    private final int[] tail = new int[16];
    private final int[][] fins = new int[2][3];
    private final int[] frill = new int[7];
    private final int[] barbels = new int[4];
    private final int seed;
    private final Quaternionf q = new Quaternionf();
    private final Quaternionf r = new Quaternionf();

    SerpentPoser(BeastShape shape, int seed) {
        this.shape = shape;
        this.seed = seed;
        this.out = new BeastPose(shape);
        this.root = shape.bone("wurzel");
        this.chest = shape.bone("brust");
        for (int i = 0; i < 5; i++) {
            this.neck[i] = shape.bone("hals" + (i + 1));
        }
        this.head = shape.bone("kopf");
        this.jaw = shape.bone("kiefer");
        this.eyes = shape.bone("augen");
        for (int i = 0; i < 16; i++) {
            this.tail[i] = shape.bone("schwanz" + (i + 1));
        }
        String[] parts = {"vo_", "vu_", "vh_"};
        for (int k = 0; k < 2; k++) {
            for (int i = 0; i < 3; i++) {
                this.fins[k][i] = shape.bone(parts[i] + (k == 0 ? "l" : "r"));
            }
        }
        for (int i = 0; i < 7; i++) {
            this.frill[i] = shape.bone("kragen" + (i + 1));
        }
        String[] barbel = {"bartel1_l", "bartel1_r", "bartel2_l", "bartel2_r"};
        for (int i = 0; i < 4; i++) {
            this.barbels[i] = shape.bone(barbel[i]);
        }
    }

    BeastPose update(BossRenderState s) {
        float[] b = this.out.bones;
        for (int i = 0; i < this.shape.bones.length; i++) {
            java.util.Arrays.fill(b, i * STEP, i * STEP + 7, 0.0f);
            b[i * STEP + 3] = 1.0f;
            java.util.Arrays.fill(b, i * STEP + 7, i * STEP + STEP, 1.0f);
        }
        float t = s.ageInTicks / 20.0f;
        this.turn(this.root, s.bodyPitch, s.bodyYaw, s.bodyRoll);
        b[this.root * STEP + 5] = s.bodyY;
        b[this.chest * STEP + 7] = s.chest;
        b[this.chest * STEP + 8] = 1.0f + (s.chest - 1.0f) * 0.7f;
        for (int i = 0; i < 5 && i < s.neckPitch.length; i++) {
            this.turn(this.neck[i], NECK[i] * DEG + s.neckPitch[i], s.neckYaw[i], s.neckRoll[i]);
        }
        this.turn(this.head, 32.0f * DEG + s.headPitch, s.headYaw, s.headRoll);
        this.turn(this.jaw, 3.0f * DEG + s.jaw, 0.0f, 0.0f);
        for (int i = 0; i < 16 && i < s.tailYaw.length; i++) {
            this.turn(this.tail[i], (i == 0 ? -0.0349f : 0.0f) + s.tailPitch[i], s.tailYaw[i], 0.0f);
        }
        for (int k = 0; k < 2; k++) {
            float side = k == 0 ? 1.0f : -1.0f;
            float[] v = s.legs[k == 0 ? DragonPose.FRONT_L : DragonPose.FRONT_R];
            this.turn(this.fins[k][0], 0.4363f + v[DragonPose.UPPER_X], 0.0f, -1.0123f * side + v[DragonPose.UPPER_Z]);
            this.turn(this.fins[k][1], 0.4887f + v[DragonPose.SHIN_X], 0.0f, 0.0f);
            this.turn(this.fins[k][2], 0.3840f + v[DragonPose.FOOT_X], 0.0f, 0.0f);
        }
        // Kragen: angelegt (0) bis voll aufgestellt (1); jeder Fächer klappt für sich nach hinten
        float flare = Mth.clamp(s.spread, 0.0f, 1.2f);
        for (int i = 0; i < 7; i++) {
            float w = FRILL[i] * DEG;
            float fold = 0.95f * (1.0f - Math.min(1.0f, flare)) - 0.22f * Math.max(0.0f, flare - 1.0f) + Mth.sin(t * 9.0f + i * 1.3f) * 0.03f * flare;
            this.set(this.frill[i], this.q.rotationAxis(fold, -Mth.cos(w), -Mth.sin(w), 0.0f));
        }
        for (int i = 0; i < 4; i++) {
            float side = i % 2 == 0 ? 1.0f : -1.0f;
            float lag = i < 2 ? 0.0f : 0.8f;
            this.turn(this.barbels[i], Mth.sin(t * 1.3f - lag + side) * 0.12f - s.headPitch * 0.4f, 0.0f, Mth.sin(t * 0.9f - lag) * 0.1f * side - s.headYaw * 0.3f);
        }
        // Lider: alle paar Sekunden ein Blinzeln, im Schlaf und im Tod zu
        float shut = Math.max(s.deathSeconds > 0.0f ? BossAnim.rise(s.deathSeconds, 2.4f, 3.6f) : 0.0f,
                s.bossState == io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity.State.SLUMBER ? BossAnim.rise(s.stateTime, 1.0f, 2.2f) : 0.0f);
        float blink = Mth.positiveModulo(s.ageInTicks + (this.seed & 63), 97.0f);
        if (blink < 6.0f) {
            shut = Math.max(shut, Mth.sin(blink / 6.0f * Mth.PI));
        }
        if (this.eyes >= 0) {
            b[this.eyes * STEP + 8] = 1.0f - 0.95f * shut;
        }
        this.out.glow = Mth.clamp(s.glow, 0.0f, 1.0f);
        return this.out;
    }

    /** Wo ein Punkt eines Knochens gerade ist – in Blöcken vom Ort des Wesens aus, wenn es nach Süden schaut (ohne seine Größe). */
    org.joml.Vector3f point(String name, float x, float y, float z, org.joml.Vector3f dest) {
        float[] b = this.out.bones;
        dest.set(x, y, z);
        for (int i = this.shape.bone(name); i >= 0; i = this.shape.bones[i].parent()) {
            BeastShape.Bone bone = this.shape.bones[i];
            int o = i * STEP;
            dest.mul(b[o + 7], b[o + 8], b[o + 9]).rotate(this.q.set(b[o], b[o + 1], b[o + 2], b[o + 3])).add(bone.x() + b[o + 4], bone.y() + b[o + 5], bone.z() + b[o + 6]);
        }
        return dest.set(dest.x / 16.0f, 1.501f - dest.y / 16.0f, -dest.z / 16.0f);
    }

    private void turn(int bone, float pitch, float yaw, float roll) {
        this.set(bone, this.r.rotationZYX(roll, yaw, pitch));
    }

    private void set(int bone, @Nullable Quaternionf turn) {
        if (bone < 0 || turn == null) {
            return;
        }
        float[] b = this.out.bones;
        int o = bone * STEP;
        b[o] = turn.x;
        b[o + 1] = turn.y;
        b[o + 2] = turn.z;
        b[o + 3] = turn.w;
    }
}
