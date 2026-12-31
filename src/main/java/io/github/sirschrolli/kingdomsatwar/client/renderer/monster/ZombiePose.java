package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Die Haltung eines Zombies in diesem Augenblick (seit 2.0), ausgerechnet vom {@link ZombieAnimator}: für jeden Knochen des Gerüsts seine Lage im
 * Modell. Das Gerüst und die Reihenfolge der Knochen stehen in tools/entitygen/zombies/rig.py. (Die Spieler haben dasselbe Gerüst und zwei Knochen mehr:
 * {@code client/moves/HeroPose}.)
 */
public class ZombiePose {
    public static final int HIPS = 0;
    public static final int THIGH_R = 1;
    public static final int THIGH_L = 4;
    public static final int ROBE = 7;
    public static final int CHEST = 8;
    public static final int HEAD = 9;
    public static final int JAW = 10;
    public static final int ARM_R = 11;
    public static final int FOREARM_R = 12;
    public static final int ARM_L = 13;
    public static final int COUNT = 15;
    static final String[] NAMES = {"hips", "thigh_r", "shin_r", "foot_r", "thigh_l", "shin_l", "foot_l", "robe", "chest", "head", "jaw", "arm_r", "forearm_r", "arm_l", "forearm_l"};
    /** Ab hier gehören die Knochen zum Oberkörper. */
    public static final int UPPER = CHEST;
    /** Wo Taille, Schultern und Hüftgelenke sitzen, wenn er gerade steht. */
    public static final float WAIST = 9.0f;
    public static final float SHOULDER_X = 6.0f;
    public static final float SHOULDER_Y = 2.0f;
    public static final float HIP_X = 1.9f;

    /** Drehung und Ort jedes Knochens im Modell. */
    public final Quaternionf[] turn;
    public final Vector3f[] place;
    /** Die Drehungen gegen den Elternknochen und die Versätze (siehe RulerMotion). */
    protected final float[] local;
    /** Was ihm fehlt ({@code ZombieBody}). */
    public int lost;
    /** Hält er gerade seinen ausgerissenen Arm in der Hand? */
    public boolean holdsArm;
    /** So sehr (0 bis 1) bleiben die Arme, wie Minecraft sie hält (ein Speer, ein Schild): Nur die Schulter geht mit. */
    public float ownRight;
    public float ownLeft;

    ZombiePose(int size) {
        this(size, COUNT);
    }

    protected ZombiePose(int size, int bones) {
        this.local = new float[size];
        this.turn = new Quaternionf[bones];
        this.place = new Vector3f[bones];
        for (int i = 0; i < bones; i++) {
            this.turn[i] = new Quaternionf();
            this.place[i] = new Vector3f();
        }
    }

    /** Die Drehung eines Knochens gegen seinen Elternknochen. */
    public Quaternionf local(int bone, Quaternionf into) {
        int o = bone * 4;
        return into.set(this.local[o], this.local[o + 1], this.local[o + 2], this.local[o + 3]);
    }
}
