package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Bewegt einen Herrscher auf dem Bildschirm (seit 2.0): mischt Stehen, Gehen, Zurückweichen, Seitwärtsgehen und Rennen nach dem, was er
 * wirklich tut (die Füße rutschen nicht: ein Schritt ist so lang wie der Weg), blendet Hiebe und Befehle weich ein und aus, lässt den Kopf
 * dem Gegner folgen, Umhang und Haar nachschwingen und merkt sich den Weg der Klinge für die Leuchtspur.
 *
 * <p>Gerechnet wird in den Maßen des Modells (16 Einheiten ein Block, y nach unten), aber fest im Raum: so bleibt der Umhang zurück, wenn
 * der Herrscher losläuft oder sich dreht.
 */
public final class RulerAnimator {
    /** So viele Stellen hat eine Leuchtspur höchstens. */
    private static final int TRAIL = 26;
    /** So lange (Ticks) leuchtet die Spur nach. */
    static final float TRAIL_TICKS = 4.5f;
    /** Abstand der Stellen, wenn zwischen zwei Bildern nachgerechnet wird. */
    private static final float TRAIL_STEP = 0.4f;
    private static final float FADE = 4.0f;
    private static final float GRAVITY = 16.0f * 14.0f;
    /** So weit (Grad gegen die Senkrechte) schwingt ein Glied höchstens hoch, jedes weitere ein Stück mehr – Stoff ist kein Brett. */
    private static final float SWING_LIMIT = 56.0f;
    private static final float SWING_MORE = 9.0f;
    /** Der Boden des Modells (Minecraft setzt es um diese Höhe versetzt). */
    private static final float GROUND = 24.016f;

    private final RulerMotion motion;
    /** Was zuletzt zu sehen war, die Grundhaltung und Zwischenwerte. */
    private final float[] pose;
    private final float[] base;
    private final float[] scratch;
    private final float[] frozen;
    private float fade;
    private int shown = -2;
    private int shownStart;
    private float time = Float.NaN;
    private float gait;
    private final float[] weights = new float[5];
    private float moving;
    private float running;
    private double lastX;
    private double lastY;
    private double lastZ;
    private float lastYaw;
    private float headYaw;
    private float headPitch;
    // Lage der Knochen (im Modell)
    private final Quaternionf[] turn;
    private final Vector3f[] place;
    // Stoff: je Kette je Glied der Ort des Gewichts jetzt und zuvor (fest im Raum)
    private final Vector3d[][] weight;
    private final Vector3d[][] weightOld;
    private final Quaternionf[][] linkTurn;
    private final boolean[] chainAlive;
    private float clothTime;
    // Leuchtspuren (fest im Raum): Ring aus Anfang und Spitze, dazu der Zeitpunkt
    private final double[][] trail;
    private final float[][] trailTime;
    private final int[] trailHead;
    private final int[] trailCount;

    /** Was der Zeichner wissen muss, um eine Haltung auszurechnen. */
    public static final class Input {
        /** Alter in Ticks (mit Bruchteil). */
        public float time;
        public double x;
        public double y;
        public double z;
        /** Weg im letzten Tick (Blöcke). */
        public double dx;
        public double dz;
        /** Richtung des Leibs (Grad), Blick gegen den Leib (Grad). */
        public float bodyYaw;
        public float headYaw;
        public float headPitch;
        public float scale = 1.0f;
        /** Zweite Phase? */
        public boolean broken;
        /** Laufende Bewegung (−1: keine), ihr Beginn (nur zum Unterscheiden) und die Zeit darin. */
        public int move = -1;
        public int moveStart;
        public float moveTime;
        /** Getroffen: 1 gerade eben … 0 vorbei. */
        public float hurt;
        /** Folgt der Kopf dem Ziel, auch während einer Bewegung? */
        public boolean looks = true;
        /** Nur diese wehenden Ketten rechnen ({@code null}: alle) – für Truppen, die nur einen Teil davon tragen. */
        public boolean @Nullable [] chains;
        /** In der Ferne: ohne wehenden Stoff und ohne Leuchtspuren. */
        public boolean simple;
        /** Truppen wechseln oft zwischen Ruhe und Kampf (das ist bei ihnen {@link #broken}); dazwischen wird übergeblendet. */
        public boolean eases;
        /** Statt des gewöhnlichen Gangs dieser (der Meuchler schleicht). */
        public @Nullable String gait;
        /** Statt des gewöhnlichen Stehens dies (ein Gefangener kniet). */
        public @Nullable String stance;
        /** Die Zeit in dieser Haltung, wenn sie im Takt einer Musik läuft (NaN: sein Alter). */
        public float stanceTime = Float.NaN;
        /** Er bleibt in seiner Haltung, auch wenn er dabei von der Stelle kommt (im Tanz, im Sack). */
        public boolean still;
        /** So läuft er, wenn er es eilig hat ({@code null}: wie immer; gilt nicht, solange {@link #gait} einen eigenen Gang vorgibt). */
        public @Nullable String run;
        /** So lange (Ticks) geht eine Haltung in die nächste über. */
        public float fade = FADE;
        /** Ab diesem Tempo (Blöcke je Tick) rennt er, statt zu gehen (Riesen schreiten noch, wo andere schon laufen). */
        public float runAt = 0.17f;
        /** Der ganze Leib neigt sich (Bogenmaß; + nach vorn, + nach seiner Linken) – wer fliegt, legt sich in seine Bahn. */
        public float leanAhead;
        public float leanAside;
    }

    private final Quaternionf lean = new Quaternionf();

    public RulerAnimator(RulerMotion motion) {
        this.motion = motion;
        int n = motion.size();
        this.pose = new float[n];
        this.base = new float[n];
        this.scratch = new float[n];
        this.frozen = new float[n];
        this.turn = new Quaternionf[motion.bones.length];
        this.place = new Vector3f[motion.bones.length];
        for (int i = 0; i < this.turn.length; i++) {
            this.turn[i] = new Quaternionf();
            this.place[i] = new Vector3f();
        }
        int c = motion.chains.length;
        this.weight = new Vector3d[c][];
        this.weightOld = new Vector3d[c][];
        this.linkTurn = new Quaternionf[c][];
        this.chainAlive = new boolean[c];
        for (int i = 0; i < c; i++) {
            int links = motion.chains[i].links().length;
            this.weight[i] = new Vector3d[links];
            this.weightOld[i] = new Vector3d[links];
            this.linkTurn[i] = new Quaternionf[links];
            for (int k = 0; k < links; k++) {
                this.weight[i][k] = new Vector3d();
                this.weightOld[i][k] = new Vector3d();
                this.linkTurn[i][k] = new Quaternionf();
            }
        }
        int t = motion.trails.length;
        this.trail = new double[t][TRAIL * 6];
        this.trailTime = new float[t][TRAIL];
        this.trailHead = new int[t];
        this.trailCount = new int[t];
    }

    public RulerMotion motion() {
        return this.motion;
    }

    /** Rechnet die Haltung für diesen Augenblick aus (mehrmals im selben Bild: dieselbe). */
    public float[] update(Input in) {
        float dt = in.time - this.time;
        boolean fresh = Float.isNaN(this.time) || dt > 8.0f || dt < -1.0f
                || Math.abs(in.x - this.lastX) + Math.abs(in.y - this.lastY) + Math.abs(in.z - this.lastZ) > 8.0;
        if (!fresh && dt <= 1.0e-4f) {
            return this.pose;
        }
        double[] was = {this.lastX, this.lastY, this.lastZ, this.lastYaw};
        this.time = in.time;
        this.lastX = in.x;
        this.lastY = in.y;
        this.lastZ = in.z;
        this.lastYaw = in.bodyYaw;
        this.lean.rotationXYZ(in.leanAhead, 0.0f, in.leanAside);
        if (fresh) {
            dt = 0.0f;
            this.fade = 0.0f;
            this.shown = -2;
        }
        this.locomotion(in, dt, fresh);
        System.arraycopy(this.base, 0, this.scratch, 0, this.scratch.length);
        RulerMotion.Clip clip = this.motion.clip(in.move);
        boolean posture = !java.util.Objects.equals(in.stance, this.wasStance) || !java.util.Objects.equals(in.gait, this.wasGait);
        boolean stance = in.eases && (in.broken != this.wasBroken || posture) && clip == null && in.move == this.shown;
        this.wasBroken = in.broken;
        this.wasStance = in.stance;
        this.wasGait = in.gait;
        if (in.move != this.shown || in.moveStart != this.shownStart || stance) {
            if (this.shown != -2) {
                System.arraycopy(this.pose, 0, this.frozen, 0, this.frozen.length);
                this.fade = 1.0f;
            }
            this.shown = in.move;
            this.shownStart = in.moveStart;
        }
        if (clip != null) {
            float[] act = this.actBuffer();
            if (!fresh && !in.simple && dt > TRAIL_STEP * 1.5f && this.motion.trails.length > 0) {
                this.between(in, clip, act, dt, was);
            }
            clip.sample(in.moveTime, act);
            // Deckung im Gehen: oben die Deckung, unten der Gang
            float legs = guards(clip.name) ? Mth.clamp(this.moving * 1.4f, 0.0f, 1.0f) : 0.0f;
            this.overlay(act, legs);
        }
        if (this.fade > 0.0f) {
            float k = this.fade * this.fade * (3.0f - 2.0f * this.fade);
            this.motion.mix(this.scratch, this.frozen, k);
            this.fade = Math.max(0.0f, this.fade - dt / in.fade);
        }
        System.arraycopy(this.scratch, 0, this.pose, 0, this.pose.length);
        this.flinch(in.hurt);
        this.forward(this.pose);
        this.look(in, dt, fresh, clip);
        if (in.simple) {
            java.util.Arrays.fill(this.chainAlive, false);
            java.util.Arrays.fill(this.trailCount, 0);
        } else {
            this.cloth(in, dt, fresh);
            this.trails(in, fresh);
        }
        return this.pose;
    }

    private boolean wasBroken;
    private @Nullable String wasStance;
    private @Nullable String wasGait;

    private float @Nullable [] act;

    private float[] actBuffer() {
        if (this.act == null) {
            this.act = new float[this.motion.size()];
        }
        return this.act;
    }

    private static boolean guards(String clip) {
        return clip.equals("wall") || clip.equals("parade") || clip.equals("abwehr") || clip.startsWith("schildwall") || clip.startsWith("trommelt")
                || clip.startsWith("spannt") || clip.equals("stemmt") || clip.equals("laedt");
    }

    /** Legt die Bewegung über die Grundhaltung; {@code legs}: so sehr gehören Hüfte und Beine weiter dem Gang. */
    private void overlay(float[] act, float legs) {
        this.motion.mix(this.scratch, act, 1.0f);
        if (legs > 0.0f) {
            for (int i = 0; i < this.motion.bones.length; i++) {
                String name = this.motion.bones[i].name();
                if (name.equals("hips") || name.startsWith("thigh") || name.startsWith("shin") || name.startsWith("foot") || name.startsWith("skirt")
                        || name.startsWith("tasset")) {
                    this.motion.mix(this.scratch, this.base, legs, i, i + 1);
                }
            }
        }
    }

    // =====================================================================================
    // Stehen und Gehen
    // =====================================================================================

    private void locomotion(Input in, float dt, boolean fresh) {
        float yaw = in.bodyYaw * Mth.DEG_TO_RAD;
        // Weg im letzten Tick, zerlegt in vorwärts und seitwärts (+ = nach seiner Linken)
        float fx = -Mth.sin(yaw);
        float fz = Mth.cos(yaw);
        float ahead = (float) (in.dx * fx + in.dz * fz);
        float aside = (float) (in.dx * fz - in.dz * fx);
        float speed = in.still ? 0.0f : Mth.sqrt(ahead * ahead + aside * aside);
        float follow = fresh || in.still && this.moving < 0.02f ? 1.0f : 1.0f - (float) Math.exp(-dt * 0.35f);
        float want = Mth.clamp(speed / 0.05f, 0.0f, 1.0f);
        this.moving += (want - this.moving) * follow;
        this.running += (Mth.clamp((ahead - in.runAt) / (in.runAt * 0.353f), 0.0f, 1.0f) - this.running) * follow;
        float sum = Math.max(1.0e-4f, Math.abs(ahead) + Math.abs(aside));
        float[] to = {Math.max(0.0f, ahead) / sum, Math.max(0.0f, -ahead) / sum, Math.max(0.0f, aside) / sum, Math.max(0.0f, -aside) / sum};
        if (speed > 0.004f || fresh) {
            for (int i = 0; i < 4; i++) {
                this.weights[i] += (to[i] - this.weights[i]) * follow;
            }
        }
        String q = in.broken ? "2" : "";
        RulerMotion.Clip idle = this.motion.clip(in.stance != null ? in.stance : "steht" + q, "steht");
        RulerMotion.Clip[] ways = {this.motion.clip(in.gait == null ? "geht" + q : in.gait, "geht"), this.motion.clip("weicht" + q, "weicht"),
                this.motion.clip("links" + q, "links"), this.motion.clip("rechts" + q, "rechts")};
        RulerMotion.Clip run = in.gait != null ? null : in.run != null ? this.motion.clip(in.run, "rennt")
                : in.eases ? this.motion.clip("rennt" + q, "rennt") : this.motion.clip("rennt" + q);
        // ein Doppelschritt ist so lang wie der Weg, den er dabei zurücklegt
        float stride = 0.0f;
        float total = 0.0f;
        for (int i = 0; i < 4; i++) {
            stride += ways[i].stride * this.weights[i];
            total += this.weights[i];
        }
        stride = total > 1.0e-3f ? stride / total : 1.8f;
        float sprint = run == null ? 0.0f : this.running * this.weights[0];
        if (run != null) {
            stride = Mth.lerp(sprint, stride, run.stride);
        }
        this.gait = (this.gait + dt * speed / Math.max(0.4f, stride * in.scale)) % 1.0f;

        idle.sample(Float.isNaN(in.stanceTime) ? in.time : in.stanceTime, this.base);
        if (this.moving > 0.002f && total > 1.0e-3f) {
            float[] step = this.actBuffer();
            float done = 1.0f - this.moving;
            for (int i = 0; i < 4; i++) {
                float w = this.moving * this.weights[i] / total * (i == 0 ? 1.0f - (run == null ? 0.0f : this.running) : 1.0f);
                if (w > 0.002f) {
                    ways[i].sample(this.gait * ways[i].ticks, step);
                    done += w;
                    this.motion.mix(this.base, step, w / done);
                }
            }
            if (run != null) {
                float w = this.moving * this.weights[0] / total * this.running;
                if (w > 0.002f) {
                    run.sample(this.gait * run.ticks, step);
                    done += w;
                    this.motion.mix(this.base, step, w / done);
                }
            }
        }
    }

    // =====================================================================================
    // Lage der Knochen, Kopf, Treffer
    // =====================================================================================

    /** Rechnet aus, wo jeder gesteuerte Knochen im Modell liegt. */
    private void forward(float[] p) {
        int moves = this.motion.bones.length * 4;
        for (int i = 0; i < this.motion.bones.length; i++) {
            RulerMotion.Bone b = this.motion.bones[i];
            Quaternionf q = this.turn[i].set(p[i * 4], p[i * 4 + 1], p[i * 4 + 2], p[i * 4 + 3]);
            Vector3f v = this.place[i].set(b.x(), b.y(), b.z());
            if (b.moved() >= 0) {
                int o = moves + b.moved() * 3;
                v.add(p[o], p[o + 1], p[o + 2]);
            }
            if (b.parent() >= 0) {
                q.premul(this.turn[b.parent()]);
                this.turn[b.parent()].transform(v).add(this.place[b.parent()]);
            } else if (i == 0) {
                // die Hüfte trägt alles: Neigt sich der Leib, dann um sie
                q.premul(this.lean);
                this.lean.transform(v.sub(b.x(), b.y(), b.z())).add(b.x(), b.y(), b.z());
            }
        }
    }

    /** Die Drehung eines gesteuerten Knochens im Modell, wie sie zuletzt ausgerechnet wurde (nicht verändern). */
    public Quaternionf turn(int bone) {
        return this.turn[bone];
    }

    /** … und sein Ort (Modelleinheiten; nicht verändern). */
    public Vector3f place(int bone) {
        return this.place[bone];
    }

    /** Ein Treffer geht durch den Oberkörper. */
    private void flinch(float hurt) {
        if (hurt <= 0.0f) {
            return;
        }
        float a = hurt * hurt * 0.12f;
        this.add(this.motion.bone("chest"), new Quaternionf().rotationXYZ(-a, a * 0.6f, 0.0f));
        this.add(this.motion.bone("head"), new Quaternionf().rotationX(-a * 0.8f));
    }

    private void add(int bone, Quaternionf turn) {
        if (bone < 0) {
            return;
        }
        int o = bone * 4;
        Quaternionf q = new Quaternionf(this.pose[o], this.pose[o + 1], this.pose[o + 2], this.pose[o + 3]).mul(turn);
        this.pose[o] = q.x;
        this.pose[o + 1] = q.y;
        this.pose[o + 2] = q.z;
        this.pose[o + 3] = q.w;
    }

    /** Der Kopf folgt dem Ziel (während einer Bewegung nur wenig; wer kniet oder fällt, blickt zu Boden). */
    private void look(Input in, float dt, boolean fresh, RulerMotion.@Nullable Clip clip) {
        float share = !in.looks ? 0.0f : clip == null ? 0.85f : 0.3f;
        float yaw = Mth.clamp(in.headYaw, -60.0f, 60.0f) * share;
        float pitch = Mth.clamp(in.headPitch, -35.0f, 35.0f) * share;
        float follow = fresh ? 1.0f : 1.0f - (float) Math.exp(-dt * 0.4f);
        this.headYaw += (yaw - this.headYaw) * follow;
        this.headPitch += (pitch - this.headPitch) * follow;
        int head = this.motion.bone("head");
        int neck = this.motion.bone("neck");
        if (head < 0 || neck < 0 || Math.abs(this.headYaw) + Math.abs(this.headPitch) < 0.05f) {
            return;
        }
        // im Raum des Herrschers gedreht (nicht im geneigten Rumpf): erst Hals, dann Kopf
        Quaternionf extra = new Quaternionf().rotationYXZ(this.headYaw * Mth.DEG_TO_RAD, this.headPitch * Mth.DEG_TO_RAD, 0.0f);
        Quaternionf half = new Quaternionf().slerp(extra, 0.4f);
        Quaternionf world = new Quaternionf(half).mul(this.turn[neck]);
        this.store(neck, world);
        Quaternionf headWorld = new Quaternionf(extra).mul(this.turn[head]);
        this.turn[neck].set(world);
        this.store(head, headWorld);
        this.forward(this.pose);
    }

    /** Setzt die Drehung eines Knochens so, dass er im Raum {@code world} liegt. */
    private void store(int bone, Quaternionf world) {
        int parent = this.motion.bones[bone].parent();
        Quaternionf q = parent < 0 ? new Quaternionf(world) : new Quaternionf(this.turn[parent]).conjugate().mul(world);
        int o = bone * 4;
        this.pose[o] = q.x;
        this.pose[o + 1] = q.y;
        this.pose[o + 2] = q.z;
        this.pose[o + 3] = q.w;
    }

    // =====================================================================================
    // Fest im Raum
    // =====================================================================================

    /** Vom Modell in den Raum (Einheiten, y nach unten): gedreht wie der Leib, dort, wo der Herrscher steht. */
    private static Quaternionf stand(Input in) {
        return new Quaternionf().rotationY((in.bodyYaw - 180.0f) * Mth.DEG_TO_RAD);
    }

    private static Vector3d toSpace(Input in, Quaternionf stand, Vector3f p) {
        Vector3f v = stand.transform(new Vector3f(p.x, p.y - GROUND, p.z).mul(in.scale));
        return new Vector3d(v.x - in.x * 16.0, v.y - in.y * 16.0, v.z + in.z * 16.0);
    }

    // =====================================================================================
    // Umhang, Haar, Bart
    // =====================================================================================

    private void cloth(Input in, float dt, boolean fresh) {
        float left = Math.min(dt, 4.0f) / 20.0f;
        int steps = Math.max(1, Mth.ceil(left / 0.026f));
        float h = left / steps;
        Quaternionf stand = stand(in);
        for (int s = 0; s < steps; s++) {
            this.clothTime += h;
            for (int c = 0; c < this.motion.chains.length; c++) {
                this.swing(in, stand, c, h, fresh);
            }
        }
    }

    private void swing(Input in, Quaternionf stand, int index, float h, boolean fresh) {
        RulerMotion.Chain chain = this.motion.chains[index];
        if ((chain.phases() & (in.broken ? 2 : 1)) == 0 || in.chains != null && !in.chains[index]) {
            this.chainAlive[index] = false;
            return;
        }
        boolean begin = fresh || !this.chainAlive[index];
        this.chainAlive[index] = true;
        // Lage des Knochens, an dem sie hängt, fest im Raum
        Quaternionf r = new Quaternionf(stand).mul(this.turn[chain.parent()]);
        Vector3d base = toSpace(in, stand, this.place[chain.parent()]);
        float ticks = h * 40.0f;
        float keep = (float) Math.pow(1.0f - chain.drag(), ticks);
        float back = 1.0f - (float) Math.pow(1.0f - chain.stiff(), ticks);
        // lehnt sich der Leib selbst weiter vor, liegt der Stoff auf ihm
        float lean = (float) Math.acos(Mth.clamp(r.transform(new Vector3f(0.0f, 1.0f, 0.0f)).y, -1.0f, 1.0f)) * Mth.RAD_TO_DEG + 5.0f;
        for (int i = 0; i < chain.links().length; i++) {
            RulerMotion.Link link = chain.links()[i];
            Vector3f pivot = r.transform(new Vector3f(link.x(), link.y(), link.z()).mul(in.scale));
            base.add(pivot.x, pivot.y, pivot.z);
            Quaternionf rest = new Quaternionf().rotationZYX(link.rz() * Mth.DEG_TO_RAD, link.ry() * Mth.DEG_TO_RAD, link.rx() * Mth.DEG_TO_RAD);
            Quaternionf hang = new Quaternionf(r).mul(rest);
            float length = link.length() * in.scale;
            Vector3d q = this.weight[index][i];
            Vector3d old = this.weightOld[index][i];
            float px = 0.0f;
            float rz = 0.0f;
            if (!begin && h > 0.0f) {
                double vx = (q.x - old.x) * keep;
                double vy = (q.y - old.y) * keep;
                double vz = (q.z - old.z) * keep;
                old.set(q);
                float t = this.clothTime;
                float gust = chain.wind() * 16.0f * 1.2f;
                q.add(vx + Mth.sin(t * 1.7f + index + i * 0.7f) * gust * h * h, vy + GRAVITY * chain.gravity() * h * h,
                        vz + Mth.sin(t * 2.3f + index * 1.3f + i * 0.5f) * gust * h * h);
                Vector3f d = new Vector3f((float) (q.x - base.x), (float) (q.y - base.y), (float) (q.z - base.z));
                if (d.lengthSquared() > 1.0e-8f) {
                    d.normalize();
                    float limit = Math.min(180.0f, Math.max(SWING_LIMIT + SWING_MORE * i, lean)) * Mth.DEG_TO_RAD;
                    float side = Mth.sqrt(d.x * d.x + d.z * d.z);
                    if (side > 1.0e-4f && d.y < Mth.cos(limit)) {
                        d.set(d.x / side * Mth.sin(limit), Mth.cos(limit), d.z / side * Mth.sin(limit));
                    }
                    new Quaternionf(hang).conjugate().transform(d);
                    px = (float) Math.asin(Mth.clamp(d.z, -1.0f, 1.0f)) * Mth.RAD_TO_DEG;
                    rz = (float) Mth.atan2(-d.x, d.y) * Mth.RAD_TO_DEG;
                    if (Math.abs(rz) > 90.0f) {
                        rz = Math.copySign(180.0f - Math.abs(rz), rz);
                        px = Math.copySign(180.0f - Math.abs(px), px);
                    }
                }
                px = Mth.clamp(px * (1.0f - back), chain.pitchLo(), chain.pitchHi());
                rz = Mth.clamp(rz * (1.0f - back), chain.rollLo(), chain.rollHi());
            }
            Quaternionf local = rest.mul(new Quaternionf().rotationZYX(rz * Mth.DEG_TO_RAD, 0.0f, px * Mth.DEG_TO_RAD));
            this.linkTurn[index][i].set(local);
            r.mul(local);
            Vector3f end = r.transform(new Vector3f(0.0f, length, 0.0f));
            q.set(base.x + end.x, base.y + end.y, base.z + end.z);
            if (begin) {
                old.set(q);
            }
        }
    }

    /** Die Drehung eines wehenden Glieds ({@code null}: die Kette ist gerade nicht zu sehen). */
    public @Nullable Quaternionf link(int chain, int link) {
        return this.chainAlive[chain] ? this.linkTurn[chain][link] : null;
    }

    // =====================================================================================
    // Leuchtspuren
    // =====================================================================================

    /**
     * Zeichnet der Rechner langsam, liegen zwischen zwei Bildern ganze Bögen der Klinge: Für die Spur werden die Haltungen dazwischen
     * nachgerechnet (mit dem Ort, an dem er da stand).
     */
    private void between(Input in, RulerMotion.Clip clip, float[] act, float dt, double[] was) {
        double x = in.x;
        double y = in.y;
        double z = in.z;
        float yaw = in.bodyYaw;
        float time = in.time;
        float from = Math.max(0.0f, dt - TRAIL_TICKS);
        for (float s = from + TRAIL_STEP; s < dt - TRAIL_STEP * 0.5f; s += TRAIL_STEP) {
            float moveTime = in.moveTime - (dt - s);
            if (moveTime < 0.0f) {
                continue;
            }
            float k = s / dt;
            clip.sample(moveTime, act);
            if (this.fade > 0.0f) {
                float f = Mth.clamp(this.fade - s / FADE, 0.0f, 1.0f);
                this.motion.mix(act, this.frozen, f * f * (3.0f - 2.0f * f));
            }
            this.forward(act);
            in.x = Mth.lerp(k, was[0], x);
            in.y = Mth.lerp(k, was[1], y);
            in.z = Mth.lerp(k, was[2], z);
            in.bodyYaw = Mth.rotLerp(k, (float) was[3], yaw);
            in.time = time - (dt - s);
            this.trails(in, false);
        }
        in.x = x;
        in.y = y;
        in.z = z;
        in.bodyYaw = yaw;
        in.time = time;
    }

    private void trails(Input in, boolean fresh) {
        Quaternionf stand = stand(in);
        for (int t = 0; t < this.motion.trails.length; t++) {
            RulerMotion.Trail trail = this.motion.trails[t];
            if (fresh || (trail.phases() & (in.broken ? 2 : 1)) == 0) {
                this.trailCount[t] = 0;
                continue;
            }
            Quaternionf q = this.turn[trail.bone()];
            Vector3f p = this.place[trail.bone()];
            Vector3d a = toSpace(in, stand, q.transform(new Vector3f(trail.ax(), trail.ay(), trail.az())).add(p));
            Vector3d b = toSpace(in, stand, q.transform(new Vector3f(trail.bx(), trail.by(), trail.bz())).add(p));
            // die jüngste Stelle ist immer die von jetzt; dahinter genügt alle fünftel Ticks eine (sonst reicht der Ring bei vielen Bildern nicht)
            int head = this.trailHead[t];
            if (this.trailCount[t] < 2 || in.time - this.trailTime[t][Math.floorMod(head - 1, TRAIL)] >= 0.2f) {
                head = (head + 1) % TRAIL;
                this.trailHead[t] = head;
                this.trailCount[t] = Math.min(TRAIL, this.trailCount[t] + 1);
            }
            double[] ring = this.trail[t];
            ring[head * 6] = a.x;
            ring[head * 6 + 1] = a.y;
            ring[head * 6 + 2] = a.z;
            ring[head * 6 + 3] = b.x;
            ring[head * 6 + 4] = b.y;
            ring[head * 6 + 5] = b.z;
            this.trailTime[t][head] = in.time;
        }
    }

    /**
     * Die sichtbaren Stücke einer Leuchtspur, jüngstes zuerst: je Stelle sieben Zahlen – Anfang und Spitze der Klinge (Blöcke, vom Fuß des
     * Herrschers aus) und wie hell (0 bis 1; nur was sich schnell bewegt, leuchtet).
     */
    public void trail(int index, Input in, List<float[]> out) {
        int count = this.trailCount[index];
        double[] ring = this.trail[index];
        double px = 0.0;
        double py = 0.0;
        double pz = 0.0;
        float before = 0.0f;
        for (int k = 0; k < count; k++) {
            int i = Math.floorMod(this.trailHead[index] - k, TRAIL);
            float age = in.time - this.trailTime[index][i];
            if (age > TRAIL_TICKS || age < 0.0f) {
                break;
            }
            double bx = ring[i * 6 + 3];
            double by = ring[i * 6 + 4];
            double bz = ring[i * 6 + 5];
            float fast = 0.0f;
            if (k > 0) {
                float gap = Math.max(0.02f, age - before);
                double way = Math.sqrt((bx - px) * (bx - px) + (by - py) * (by - py) + (bz - pz) * (bz - pz)) / gap;
                fast = Mth.clamp(((float) way - 5.0f) / 9.0f, 0.0f, 1.0f);
            }
            px = bx;
            py = by;
            pz = bz;
            before = age;
            out.add(new float[] {
                    (float) (-ring[i * 6] / 16.0 - in.x), (float) (-ring[i * 6 + 1] / 16.0 - in.y), (float) (ring[i * 6 + 2] / 16.0 - in.z),
                    (float) (-bx / 16.0 - in.x), (float) (-by / 16.0 - in.y), (float) (bz / 16.0 - in.z),
                    fast * (1.0f - age / TRAIL_TICKS)});
        }
        if (out.size() > 1) {
            out.getFirst()[6] = out.get(1)[6];
        }
    }

    public int trailCount() {
        return this.motion.trails.length;
    }

    /** Stellt {@code stack} (im Rahmen des Modells) in einen Knochen: So liegt ein Gegenstand in seiner Faust. */
    public void enter(String bone, com.mojang.blaze3d.vertex.PoseStack stack) {
        int i = this.motion.bone(bone);
        if (i < 0) {
            return;
        }
        this.forward(this.pose);
        stack.translate(this.place[i].x / 16.0f, this.place[i].y / 16.0f, this.place[i].z / 16.0f);
        stack.rotate(this.turn[i]);
    }

    /** Wo dieser Knochen in einer Schleife nacheinander ist ({@code n} Stellen, im Rahmen des Modells) – die Hände eines Jongleurs. */
    static Vector3f[] path(RulerMotion motion, String clip, String bone, int n) {
        RulerAnimator probe = new RulerAnimator(motion);
        RulerMotion.Clip move = motion.clip(clip, "steht");
        int which = Math.max(0, motion.bone(bone));
        Vector3f[] out = new Vector3f[n];
        for (int i = 0; i < n; i++) {
            move.sample(move.ticks * i / n, probe.pose);
            probe.forward(probe.pose);
            out[i] = new Vector3f(probe.place[which]);
        }
        return out;
    }

    /** Wo ein Knochen gerade ist (Blöcke, vom Fuß des Herrschers aus) – für Teilchen und Vorführungen. */
    public Vector3f where(int bone, Input in, float x, float y, float z) {
        Vector3d v = toSpace(in, stand(in), this.turn[bone].transform(new Vector3f(x, y, z)).add(this.place[bone]));
        return new Vector3f((float) (-v.x / 16.0 - in.x), (float) (-v.y / 16.0 - in.y), (float) (v.z / 16.0 - in.z));
    }
}
