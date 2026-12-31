package io.github.sirschrolli.kingdomsatwar.client.moves;

import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombiePose;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RulerMotion;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Die Haltung eines Spielers in einem Bild (seit 2.0): dasselbe Gerüst wie bei den Zombies, dazu die beiden Waffen. Wohin er schaut, kommt erst beim Zeichnen
 * dazu ({@link #aim}) – im Inventar dreht Minecraft dieselbe Figur zur Maus.
 */
public final class HeroPose extends ZombiePose {
    public static final int WEAPON_R = 15;
    public static final int WEAPON_L = 16;
    public static final int BONES = 17;

    /** Die Lage ohne den Blick. */
    private final Quaternionf[] straight = new Quaternionf[BONES];
    private final Vector3f[] origin = new Vector3f[BONES];
    /** So sehr dreht und neigt sich der Oberkörper mit dem Blick. */
    float yawShare;
    float pitchShare;
    /** Liegt er waagrecht (schwimmen, kriechen, gleiten)? Dann hebt er den Kopf. */
    float prone;
    /** Aus der eigenen Sicht (null: Minecraft zeichnet die Hände). */
    @Nullable HeroPose own;
    /** Was er in der rechten Hand führt. */
    HeroStyle style = HeroStyle.NONE;
    /** Richtet sich die Waffe nach der Bewegung (sonst liegt sie in der Hand wie bei Minecraft)? */
    boolean aligned;
    /** Zieht die Klinge gerade eine Spur? Dann stehen hier Heft und Spitze vor je einem Fünftel Tick, die jüngste zuerst, und wie hell (Modelleinheiten). */
    @Nullable List<float[]> ribbon;
    /** Beim wirbelnden Stab zieht auch das untere Ende eine Spur. */
    @Nullable List<float[]> counter;
    /** Ihre Farbe: Stahl, oder das Leuchten des Drachen, aus dem die Waffe gemacht ist. */
    int trail = HeroTrailLayer.STEEL;
    private final Quaternionf lean = new Quaternionf();
    /** Beide Arme gehören der Bewegung (klettern, schwimmen …), auch wenn Minecraft sie anders hielte. */
    boolean busy;
    /** Für die eigene Sicht: In welchen Grenzen bleibt die Waffe, rennt er, geht er, und wo im Schritt ist er? */
    OwnView.Limits limits = OwnView.Limits.PLAIN;
    /** So sehr gelten diese Grenzen (0: Die Bewegung ist schon für die eigene Sicht gezeichnet). */
    float tame = 1.0f;
    /** Zielt, lädt oder wirbelt er (die rechte Taste gedrückt oder die Büchse geladen)? Dann zeichnen die eigenen Bewegungen auch das. */
    boolean holding;
    float sprint;
    float going;
    float gait;
    private float yaw = Float.NaN;
    private float pitch;

    HeroPose(int size) {
        super(size, BONES);
        for (int i = 0; i < BONES; i++) {
            this.straight[i] = new Quaternionf();
            this.origin[i] = new Vector3f();
        }
    }

    /** Übernimmt die Drehungen und rechnet aus, wo jeder Knochen im Modell liegt. */
    void take(RulerMotion motion, float[] from) {
        System.arraycopy(from, 0, this.local, 0, this.local.length);
        place(motion, this.local, this.straight, this.origin);
        this.yaw = Float.NaN;
        this.aim(0.0f, 0.0f);
    }

    static void place(RulerMotion motion, float[] local, Quaternionf[] turn, Vector3f[] place) {
        int moves = motion.bones.length * 4;
        for (int i = 0; i < motion.bones.length; i++) {
            RulerMotion.Bone b = motion.bones[i];
            int o = i * 4;
            Quaternionf q = turn[i].set(local[o], local[o + 1], local[o + 2], local[o + 3]);
            Vector3f v = place[i].set(b.x(), b.y(), b.z());
            if (b.moved() >= 0) {
                int m = moves + b.moved() * 3;
                v.add(local[m], local[m + 1], local[m + 2]);
            }
            if (b.parent() >= 0) {
                q.premul(turn[b.parent()]);
                turn[b.parent()].transform(v).add(place[b.parent()]);
            }
        }
    }

    /** Dreht Kopf und Oberkörper dorthin, wohin er schaut (Grad, gegen den Leib; beides wie im Bildzustand). */
    public void aim(float lookYaw, float lookPitch) {
        if (lookYaw == this.yaw && lookPitch == this.pitch) {
            return;
        }
        this.yaw = lookYaw;
        this.pitch = lookPitch;
        Quaternionf lean = this.lean.rotationYXZ(lookYaw * this.yawShare * Mth.DEG_TO_RAD, lookPitch * this.pitchShare * Mth.DEG_TO_RAD, 0.0f);
        Vector3f waist = this.origin[CHEST];
        for (int i = 0; i < BONES; i++) {
            this.turn[i].set(this.straight[i]);
            this.place[i].set(this.origin[i]);
            if (i >= CHEST) {
                lean.transform(this.place[i].sub(waist)).add(waist);
                if (i != HEAD && i != JAW) {
                    this.turn[i].premul(lean);
                }
            }
        }
        float up = Mth.lerp(this.prone, lookPitch, -45.0f);
        Quaternionf look = new Quaternionf().rotationYXZ(lookYaw * Mth.DEG_TO_RAD, up * Mth.DEG_TO_RAD, 0.0f);
        this.turn[HEAD].premul(look);
        this.turn[JAW].premul(look);
    }

    /** Die Spur der Klinge im Raum des Modells (Blöcke), zum Blick gedreht. */
    List<List<float[]>> blade() {
        List<List<float[]>> out = new ArrayList<>();
        for (List<float[]> each : java.util.Arrays.asList(this.ribbon, this.counter)) {
            if (each != null) {
                out.add(this.blade(each));
            }
        }
        return out;
    }

    private List<float[]> blade(List<float[]> ribbon) {
        List<float[]> out = new ArrayList<>();
        Vector3f waist = this.origin[CHEST];
        Vector3f p = new Vector3f();
        for (float[] point : ribbon) {
            float[] now = point.clone();
            for (int i = 0; i < 6; i += 3) {
                this.lean.transform(p.set(point[i], point[i + 1], point[i + 2]).sub(waist)).add(waist).div(16.0f);
                now[i] = p.x;
                now[i + 1] = p.y;
                now[i + 2] = p.z;
            }
            out.add(now);
        }
        return out;
    }

    /** Dieselbe Haltung spiegelbildlich (für Linkshänder und die andere Hand). */
    static void mirror(RulerMotion motion, float[] local, float[] scratch) {
        System.arraycopy(local, 0, scratch, 0, local.length);
        int moves = motion.bones.length * 4;
        for (int i = 0; i < motion.bones.length; i++) {
            int from = twin(i);
            local[i * 4] = scratch[from * 4];
            local[i * 4 + 1] = -scratch[from * 4 + 1];
            local[i * 4 + 2] = -scratch[from * 4 + 2];
            local[i * 4 + 3] = scratch[from * 4 + 3];
            int to = motion.bones[i].moved();
            int off = motion.bones[from].moved();
            if (to >= 0 && off >= 0) {
                local[moves + to * 3] = -scratch[moves + off * 3];
                local[moves + to * 3 + 1] = scratch[moves + off * 3 + 1];
                local[moves + to * 3 + 2] = scratch[moves + off * 3 + 2];
            }
        }
    }

    /** Der Knochen der anderen Seite. */
    private static int twin(int bone) {
        return switch (bone) {
            case 1, 2, 3 -> bone + 3;
            case 4, 5, 6 -> bone - 3;
            case ARM_R, FOREARM_R -> bone + 2;
            case ARM_L, ARM_L + 1 -> bone - 2;
            case WEAPON_R -> WEAPON_L;
            case WEAPON_L -> WEAPON_R;
            default -> bone;
        };
    }
}
