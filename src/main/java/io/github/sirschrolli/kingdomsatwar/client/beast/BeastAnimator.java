package io.github.sirschrolli.kingdomsatwar.client.beast;

import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Bewegt ein geformtes Wesen auf dem Bildschirm (seit 2.0): Es atmet, geht mit Schritten, die genau so lang sind wie sein Weg (kein Fuß rutscht), rennt,
 * schwimmt, blickt sein Ziel an, blinzelt, zuckt unter Treffern; lose Teile schwingen nach. Dazwischen spielt es, was der Server ansagt: tarnen, angreifen,
 * zünden, sterben – und zuletzt fliegt es in Stücken auseinander.
 *
 * <p>Die Bewegungen heißen in jeder Datei gleich: {@code ruhe, umsehen, gang, lauf, schwimmen, treffer, zuenden, tod} und was der Server sonst nennt.
 */
public final class BeastAnimator {
    /** Was der Zeichner in diesem Bild über das Wesen weiß. */
    public static final class Input {
        /** Alter in Ticks (mit Bruchteil). */
        public float time;
        /** Ort in der Welt (Blöcke) und wohin der Leib zeigt (Grad), Größe. */
        public double x;
        public double y;
        public double z;
        public float yaw;
        public float scale = 1.0f;
        /** Weg in diesem Tick (Blöcke): nach vorn und insgesamt. */
        public float ahead;
        public float flat;
        /** Ab hier (Blöcke je Tick, bei gewöhnlicher Größe) rennt es. */
        public float runAt = 0.16f;
        public boolean swims;
        /** Der wievielte Schwimmzug es gerade ist (mit Bruchteil), wenn es ihn selbst zählt (Wale); kleiner 0: nach der Zeit. */
        public float beat = -1.0f;
        /** Die angesagte Bewegung und wie lange sie schon läuft (Ticks). */
        public @Nullable String act;
        public float since;
        /** Schleifen, die nach dem Weg gespielt werden (rollen, stürmen), statt nach der Zeit. */
        public boolean byWay;
        /** Wie weit die Lunte ist (0 bis 1). */
        public float swell;
        /** Ein Treffer: 1 frisch, 0 vorbei. */
        public float hurt;
        /** Ticks seit dem Tod (0: lebt). */
        public float death;
        /** Ticks seit der Explosion (kleiner 0: keine). */
        public float burst = -1.0f;
        /** Wohin es schaut (Grad, vom Leib aus). */
        public float lookYaw;
        public float lookPitch;
        /** Hält es die Augen offen (es blinzelt nicht, solange es etwas tut)? */
        public boolean stares;
        /** So stark leuchtet, was an ihm leuchtet (Augen, die nur im Dunkeln schimmern). */
        public float shine = 1.0f;
        /** Was ihm gerade fehlt (je Knochen ein Bit; mit allem, was daran hängt): die Brut, ein verlorenes Bein. */
        public long gone;
        /** Wo im Schritt es gerade ist (0–1), wenn es das selbst weiß ({@link SpiderGait#pace}); kleiner 0: Der Weg zählt. */
        public float pace = -1.0f;
        /** Ein langer Leib, der sich um Kurven legt (Iridia als Raupe): je Knochen, wie weit er sich gegen den davor dreht (Grad um die Hochachse) und hebt (Bildpunkte). */
        public float @Nullable [] bends;
    }

    private static final String REST = "ruhe";

    public final BeastShape shape;
    private final int seed;
    private final BeastPose out;
    private final float[] pose;
    private final float[] base;
    private final float[] act;
    private final float[] frozen;
    private float time = Float.NaN;
    private float fade;
    private float fadeTicks = 4.0f;
    private float gait;
    private float way;
    private float moving;
    private float running;
    private float swimming;
    private float headYaw;
    private float headPitch;
    private float lookShare = 1.0f;
    private @Nullable String playing;
    private float glow = 1.0f;
    private float tight;
    // Lage im Modell
    private final Matrix3f[] frames;
    private final Quaternionf[] turns;
    private final float[] places;
    // lose Teile: Ort und Schwung ihrer Enden (Blöcke, im Raum der Welt, geteilt durch die Größe)
    private final double[] tips;
    private final double[] speeds;
    private boolean hangs;
    // auseinandergeflogen
    private float @Nullable [] start;
    private float[] middles = new float[0];
    // Beine, die auf ihren Füßen stehen
    private final LegSolver solver = new LegSolver();
    /** Wo die Füße gerade stehen (je Bein x, y, z im Modell), wenn jemand darauf achtet ({@link SpiderGait}); sonst stehen sie auf ihren Ruheplätzen. */
    public float @Nullable [] feet;

    public BeastAnimator(BeastShape shape, int seed) {
        this.shape = shape;
        this.seed = seed;
        this.out = new BeastPose(shape);
        this.pose = shape.rest();
        this.base = shape.rest();
        this.act = shape.rest();
        this.frozen = shape.rest();
        int n = shape.bones.length;
        this.frames = new Matrix3f[n];
        this.turns = new Quaternionf[n];
        for (int i = 0; i < n; i++) {
            this.frames[i] = new Matrix3f();
            this.turns[i] = new Quaternionf();
        }
        this.places = new float[n * 3];
        this.tips = new double[n * 3];
        this.speeds = new double[n * 3];
        this.gait = (seed & 255) / 256.0f;
    }

    /** Rechnet die Haltung für dieses Bild aus (mehrmals im selben Augenblick: dieselbe). */
    public BeastPose update(Input in) {
        float dt = in.time - this.time;
        boolean fresh = Float.isNaN(this.time) || dt > 8.0f || dt < -1.0f;
        if (!fresh && dt <= 1.0e-4f) {
            return this.out;
        }
        this.time = in.time;
        if (fresh) {
            dt = 0.0f;
            this.fade = 0.0f;
            this.hangs = false;
        }
        if (in.burst >= 0.0f) {
            this.fly(in);
            return this.out;
        }
        this.start = null;
        this.out.loose = false;
        this.locomotion(in, dt, fresh);
        System.arraycopy(this.base, 0, this.pose, 0, this.pose.length);
        this.perform(in, fresh);
        if (this.fade > 0.0f) {
            float k = this.fade * this.fade * (3.0f - 2.0f * this.fade);
            BeastShape.mix(this.pose, this.frozen, k);
            this.fade = Math.max(0.0f, this.fade - dt / this.fadeTicks);
        }
        if (in.swell > 0.001f) {
            BeastShape.Clip clip = this.shape.clip("zuenden", REST);
            float at = Mth.clamp(in.swell, 0.0f, 1.0f) * clip.ticks;
            clip.sample(at, this.act);
            float k = Mth.clamp(in.swell * 5.0f, 0.0f, 1.0f);
            BeastShape.mix(this.pose, this.act, k);
            this.glow = Mth.lerp(k, this.glow, clip.glow(at));
        }
        if (in.hurt > 0.0f && in.death <= 0.0f) {
            BeastShape.Clip clip = this.shape.clip("treffer", REST);
            clip.sample((1.0f - in.hurt) * clip.ticks, this.act);
            BeastShape.mix(this.pose, this.act, Mth.clamp(in.hurt * 1.6f, 0.0f, 0.85f) * (in.act == null ? 1.0f : 0.35f));
        }
        System.arraycopy(this.pose, 0, this.out.bones, 0, this.pose.length);
        this.blink(in);
        this.look(in, dt, fresh);
        this.assemble(in, dt);
        this.out.glow = this.glow * in.shine;
        return this.out;
    }

    /** Was in diesem Bild zu sehen war, bleibt stehen und blendet in das Neue über. */
    private void freeze(float ticks) {
        System.arraycopy(this.pose, 0, this.frozen, 0, this.frozen.length);
        this.fade = 1.0f;
        this.fadeTicks = ticks;
    }

    // =====================================================================================
    // Stehen, gehen, rennen, schwimmen
    // =====================================================================================

    private void locomotion(Input in, float dt, boolean fresh) {
        float size = Math.max(0.05f, in.scale);
        float speed = Math.max(Math.abs(in.ahead), in.flat * 0.8f) / size;
        float follow = fresh ? 1.0f : 1.0f - (float) Math.exp(-dt * 0.34f);
        this.moving += (Mth.clamp(speed / 0.028f, 0.0f, 1.0f) - this.moving) * follow;
        this.running += (Mth.clamp((speed - in.runAt) / (in.runAt * 0.4f), 0.0f, 1.0f) - this.running) * follow;
        this.swimming += ((in.swims ? 1.0f : 0.0f) - this.swimming) * follow;
        this.way += dt * speed;
        float shift = this.seed >>> 8 & 127;
        BeastShape.Clip idle = this.shape.clip(REST, REST);
        idle.sample(in.time + shift, this.base);
        this.glow = idle.glow(in.time + shift);
        this.tight = 0.0f;
        // ab und zu sieht es sich um, wenn es nichts zu tun hat
        BeastShape.Clip glance = this.shape.clip("umsehen");
        if (glance != null && this.moving < 0.2f && in.act == null) {
            float slot = 190.0f;
            float t = Mth.positiveModulo(in.time + (this.seed >>> 4 & 255), slot);
            int turn = Mth.floor((in.time + (this.seed >>> 4 & 255)) / slot);
            if ((this.hash(turn) & 3) != 0 && t < glance.ticks) {
                glance.sample(t, this.act);
                BeastShape.mix(this.base, this.act, Mth.clamp(Math.min(t, glance.ticks - t) / 6.0f, 0.0f, 1.0f) * (1.0f - this.moving * 5.0f));
            }
        }
        BeastShape.Clip walk = this.shape.clip("gang");
        BeastShape.Clip run = walk == null ? null : this.shape.clip("lauf", "gang");
        if (walk != null && this.moving > 0.002f) {
            float stride = Math.max(0.05f, Mth.lerp(this.running, walk.stride, run.stride));
            // (wer weiß, wo seine Füße im Schritt gerade sind, gibt den Takt selbst vor)
            this.gait = in.pace >= 0.0f ? in.pace : Mth.positiveModulo(this.gait + dt * (in.ahead < -0.01f ? -speed : speed) / stride, 1.0f);
            float done = this.blend(walk, this.gait * walk.ticks, this.moving * (1.0f - this.running), 1.0f - this.moving);
            this.blend(run, this.gait * run.ticks, this.moving * this.running, done);
        }
        BeastShape.Clip swim = this.shape.clip("schwimmen");
        if (swim != null && this.swimming > 0.01f) {
            swim.sample(in.beat >= 0.0f ? in.beat * swim.ticks : in.time * (0.7f + 0.9f * this.moving), this.act);
            BeastShape.mix(this.base, this.act, this.swimming);
        }
    }

    /** Mischt eine Gangart mit ihrem Anteil in die Grundhaltung, in der schon {@code done} vom Ganzen steckt; gibt zurück, wie viel es danach ist. */
    private float blend(BeastShape.Clip clip, float at, float weight, float done) {
        if (weight <= 0.002f) {
            return done;
        }
        clip.sample(at, this.act);
        BeastShape.mix(this.base, this.act, weight / (done + weight));
        return done + weight;
    }

    // =====================================================================================
    // Was es gerade tut
    // =====================================================================================

    private void perform(Input in, boolean fresh) {
        String wanted = in.death > 0.0f ? "tod" : in.act;
        BeastShape.Clip clip = wanted == null ? null : this.shape.clip(wanted);
        float since = in.death > 0.0f ? in.death : in.since;
        if (clip != null && !clip.loop && since > clip.ticks && in.death <= 0.0f) {
            clip = null;
        }
        String name = clip == null ? null : clip.name;
        if (!java.util.Objects.equals(name, this.playing)) {
            if (!fresh) {
                // (aus einer Bewegung, die genau dort endet, wo die nächste beginnt, blendet man nur kurz über)
                System.arraycopy(this.out.bones, 0, this.pose, 0, this.pose.length);
                this.freeze("treffer".equals(name) || clip != null && !clip.loop ? 2.5f : 4.0f);
                System.arraycopy(this.base, 0, this.pose, 0, this.pose.length);
            }
            this.playing = name;
            this.way = 0.0f;
        }
        if (clip == null) {
            return;
        }
        float at = clip.loop && in.byWay && clip.stride > 0.0f ? this.way / clip.stride * clip.ticks : since;
        clip.sample(at, this.pose);
        this.glow = clip.glow(at);
        this.tight = clip.tight(at);
    }

    // =====================================================================================
    // Augen und Blick
    // =====================================================================================

    private int hash(int n) {
        int h = this.seed * 0x9E3779B1 + n * 0x85EBCA77 + 0x5F356495;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        return h;
    }

    private void blink(Input in) {
        int eyes = this.shape.bone("augen");
        if (eyes < 0 || in.stares || in.death > 0.0f || in.swell > 0.0f) {
            return;
        }
        float slot = 72.0f;
        int n = Mth.floor(in.time / slot);
        float t = in.time - n * slot - (this.hash(n) & 63);
        float close = t >= 0.0f && t < 5.0f ? Mth.sin(t / 5.0f * Mth.PI) : 0.0f;
        if (close > 0.0f) {
            this.out.bones[eyes * BeastShape.STEP + 8] *= Math.max(0.05f, 1.0f - 1.2f * close);
        }
    }

    private void look(Input in, float dt, boolean fresh) {
        boolean busy = in.act != null || in.death > 0.0f;
        float follow = fresh ? 1.0f : 1.0f - (float) Math.exp(-dt * 0.36f);
        this.lookShare += ((in.death > 0.0f ? 0.0f : busy ? 0.3f : 1.0f) - this.lookShare) * follow;
        this.headYaw += (Mth.clamp(in.lookYaw, -62.0f, 62.0f) - this.headYaw) * follow;
        this.headPitch += (Mth.clamp(in.lookPitch, -42.0f, 42.0f) - this.headPitch) * follow;
    }

    // =====================================================================================
    // Zusammensetzen: Blick, lose Teile
    // =====================================================================================

    private final Quaternionf q = new Quaternionf();
    private final Quaternionf p = new Quaternionf();
    private final Vector3f v = new Vector3f();
    private final Vector3f w = new Vector3f();
    private final Matrix3f back = new Matrix3f();

    /** Geht die Knochen der Reihe nach durch: legt den Blick auf den Kopf, lässt lose Teile schwingen und merkt sich, wo alles liegt. */
    private void assemble(Input in, float dt) {
        float[] b = this.out.bones;
        float turn = (180.0f - in.yaw) * Mth.DEG_TO_RAD;
        float sin = Mth.sin(turn);
        float cos = Mth.cos(turn);
        double ox = in.x / in.scale;
        double oy = in.y / in.scale;
        double oz = in.z / in.scale;
        for (int i = 0; i < this.shape.bones.length; i++) {
            BeastShape.Bone bone = this.shape.bones[i];
            int o = i * BeastShape.STEP;
            if ((in.gone >>> i & 1L) != 0L) {
                b[o + 7] = b[o + 8] = b[o + 9] = 0.0f;
            }
            this.q.set(b[o], b[o + 1], b[o + 2], b[o + 3]);
            int limb = this.shape.limb(i);
            if (limb >= 0) {
                if (limb % 3 == 0) {
                    this.stand(limb / 3, b);
                }
                this.q.set(this.solver.bends[limb % 3]);
            }
            if (in.bends != null) {
                if (Math.abs(in.bends[i * 2]) > 0.01f) {
                    this.q.premul(new Quaternionf().rotationY(in.bends[i * 2] * Mth.DEG_TO_RAD));
                }
                b[o + 5] -= in.bends[i * 2 + 1];
            }
            BeastShape.Look look = this.watches(i);
            if (look != null && Math.abs(this.headYaw) + Math.abs(this.headPitch) > 0.05f) {
                float yaw = this.headYaw * look.yaw() * this.lookShare * Mth.DEG_TO_RAD;
                float pitch = this.headPitch * look.pitch() * this.lookShare * Mth.DEG_TO_RAD;
                // im Raum des ganzen Wesens gedreht, nicht in dem des Halses
                Quaternionf parent = bone.parent() < 0 ? this.p.identity() : this.p.set(this.turns[bone.parent()]);
                this.q.premul(parent).premul(new Quaternionf().rotationYXZ(yaw, pitch, 0.0f)).premul(parent.conjugate());
            }
            this.place(i, bone, b, o);
            if (bone.spring() != null) {
                this.swing(i, bone, bone.spring(), b, o, dt, sin, cos, ox, oy, oz);
            }
            b[o] = this.q.x;
            b[o + 1] = this.q.y;
            b[o + 2] = this.q.z;
            b[o + 3] = this.q.w;
        }
        this.hangs = true;
    }

    /**
     * Stellt ein Bein. Der gedachte Knochen seines Fußplatzes sagt, wie frei es ist (Größe x: 1 steht auf seinem Platz in der Welt, 0 folgt der Bewegung), wohin
     * es dann will (Versatz) und wie gestreckt es ist (Größe y).
     */
    private void stand(int k, float[] b) {
        BeastShape.Leg leg = this.shape.legs[k];
        BeastShape.Bone upper = this.shape.bones[leg.upper()];
        BeastShape.Bone foot = this.shape.bones[leg.foot()];
        int body = upper.parent();
        this.frames[body].transform(this.solver.hip.set(upper.x(), upper.y(), upper.z())).add(this.places[body * 3], this.places[body * 3 + 1], this.places[body * 3 + 2]);
        int o = leg.foot() * BeastShape.STEP;
        float free = leg.feeler() ? 1.0f : Mth.clamp(1.0f - b[o + 7], 0.0f, 1.0f);
        this.solver.goal.set(foot.x() + b[o + 4], foot.y() + b[o + 5], foot.z() + b[o + 6]);
        if (free < 1.0f) {
            float[] feet = this.feet;
            float x = feet == null ? foot.x() : feet[k * 3];
            float y = feet == null ? foot.y() : feet[k * 3 + 1];
            float z = feet == null ? foot.z() : feet[k * 3 + 2];
            this.solver.goal.lerp(this.v.set(x, y, z), 1.0f - free);
        }
        this.solver.up.set(0.0f, -1.0f, 0.0f);
        if (free > 0.0f) {
            this.turns[body].transform(this.v.set(0.0f, -1.0f, 0.0f));
            this.solver.up.lerp(this.v, free);
            if (this.solver.up.lengthSquared() < 0.01f) {
                this.solver.up.set(this.v);
            }
            this.solver.up.normalize();
        }
        this.solver.turn(leg, Mth.clamp(1.0f - b[o + 8], 0.0f, 1.0f), this.turns[body]);
    }

    private BeastShape.@Nullable Look watches(int bone) {
        for (BeastShape.Look look : this.shape.looks) {
            if (look.bone() == bone) {
                return look;
            }
        }
        return null;
    }

    /** Lage dieses Knochens im Modell (mit der Drehung in {@link #q}). */
    private void place(int i, BeastShape.Bone bone, float[] b, int o) {
        Matrix3f m = this.frames[i].rotation(this.q).scale(b[o + 7], b[o + 8], b[o + 9]);
        this.v.set(bone.x() + b[o + 4], bone.y() + b[o + 5], bone.z() + b[o + 6]);
        this.turns[i].set(this.q);
        if (bone.parent() >= 0) {
            int k = bone.parent() * 3;
            this.frames[bone.parent()].transform(this.v).add(this.places[k], this.places[k + 1], this.places[k + 2]);
            m.mulLocal(this.frames[bone.parent()]);
            this.turns[i].premul(this.turns[bone.parent()]);
        }
        this.places[i * 3] = this.v.x;
        this.places[i * 3 + 1] = this.v.y;
        this.places[i * 3 + 2] = this.v.z;
    }

    /** Ein loses Teil: Sein Ende will dorthin, wo es in der Haltung wäre, ist aber träge. */
    private void swing(int i, BeastShape.Bone bone, BeastShape.Spring spring, float[] b, int o, float dt, float sin, float cos, double ox, double oy, double oz) {
        this.w.set(spring.x(), spring.y(), spring.z());
        this.frames[i].transform(this.w);
        float length = this.w.length() / 16.0f;
        if (length < 1.0e-4f) {
            return;
        }
        // Drehpunkt und Ziel in der Welt (durch die Größe geteilt): das Modell steht auf dem Kopf und schaut nach −z
        double bx = ox + world(this.places[i * 3], this.places[i * 3 + 2], cos, sin, true);
        double by = oy + 1.501 - this.places[i * 3 + 1] / 16.0;
        double bz = oz + world(this.places[i * 3], this.places[i * 3 + 2], cos, sin, false);
        double gx = bx + world(this.w.x, this.w.z, cos, sin, true);
        double gy = by - this.w.y / 16.0;
        double gz = bz + world(this.w.x, this.w.z, cos, sin, false);
        int k = i * 3;
        double jump = sq(this.tips[k] - gx) + sq(this.tips[k + 1] - gy) + sq(this.tips[k + 2] - gz);
        if (!this.hangs || jump > 9.0) {
            this.tips[k] = gx;
            this.tips[k + 1] = gy;
            this.tips[k + 2] = gz;
            this.speeds[k] = this.speeds[k + 1] = this.speeds[k + 2] = 0.0;
            return;
        }
        int steps = Math.max(1, Mth.ceil(dt * 2.0f));
        double h = dt / steps;
        double keep = Math.pow(spring.keep(), h);
        for (int s = 0; s < steps && dt > 0.0f; s++) {
            this.speeds[k] = this.speeds[k] * keep + (gx - this.tips[k]) * spring.stiff() * h;
            this.speeds[k + 1] = this.speeds[k + 1] * keep + (gy - this.tips[k + 1]) * spring.stiff() * h;
            this.speeds[k + 2] = this.speeds[k + 2] * keep + (gz - this.tips[k + 2]) * spring.stiff() * h;
            this.tips[k] += this.speeds[k] * h;
            this.tips[k + 1] += this.speeds[k + 1] * h;
            this.tips[k + 2] += this.speeds[k + 2] * h;
        }
        double dx = this.tips[k] - bx;
        double dy = this.tips[k + 1] - by;
        double dz = this.tips[k + 2] - bz;
        double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (far < 1.0e-5) {
            return;
        }
        double pull = length / far;
        this.tips[k] = bx + dx * pull;
        this.tips[k + 1] = by + dy * pull;
        this.tips[k + 2] = bz + dz * pull;
        // zurück ins Modell, dann in den Raum des Elternknochens
        Vector3f now = this.v.set((float) -(dx * cos - dz * sin), (float) -dy, (float) (dx * sin + dz * cos)).normalize();
        Vector3f goal = this.w.normalize();
        if (bone.parent() >= 0) {
            this.back.set(this.frames[bone.parent()]).invert();
            this.back.transform(now).normalize();
            this.back.transform(goal).normalize();
        }
        Quaternionf bend = new Quaternionf().rotationTo(goal, now);
        float loose = Mth.clamp(1.0f - this.tight, 0.0f, 1.0f);
        float angle = 2.0f * (float) Math.acos(Mth.clamp(Math.abs(bend.w), 0.0f, 1.0f));
        if (angle > 1.25f) {
            loose *= 1.25f / angle;
        }
        this.q.premul(new Quaternionf().slerp(bend, loose));
        this.place(i, bone, b, o);
    }

    private static double sq(double d) {
        return d * d;
    }

    /** x (oder z) eines Punkts des Modells in der Welt. */
    private static double world(float x, float z, float cos, float sin, boolean first) {
        float mx = -x / 16.0f;
        float mz = z / 16.0f;
        return first ? mx * cos + mz * sin : -mx * sin + mz * cos;
    }

    /** Die Häute dieses Wesens, wie sie gerade zwischen seinen Knochen gespannt sind (Iridias Flügel); erst nach {@link #update}. */
    public io.github.sirschrolli.kingdomsatwar.client.dragon.DragonSkin skin(float wind) {
        return new io.github.sirschrolli.kingdomsatwar.client.dragon.DragonSkin(this.shape, this.frames, this.places, wind);
    }

    /** Wo ein Punkt eines Knochens gerade ist – in Blöcken vom Ort des Wesens aus, wenn es nach Süden schaut (für Seile, Funken, Laute). */
    public Vector3f point(String bone, float x, float y, float z, Vector3f dest) {
        int i = this.shape.bone(bone);
        if (i < 0) {
            return dest.set(0.0f, 1.0f, 0.0f);
        }
        this.frames[i].transform(dest.set(x, y, z)).add(this.places[i * 3], this.places[i * 3 + 1], this.places[i * 3 + 2]);
        return dest.set(dest.x / 16.0f, 1.501f - dest.y / 16.0f, -dest.z / 16.0f);
    }

    // =====================================================================================
    // Auseinanderfliegen
    // =====================================================================================

    /** Seine Teile fliegen davon, prallen auf den Boden, bleiben liegen und zerfallen. */
    private void fly(Input in) {
        int n = this.shape.bones.length;
        if (this.start == null) {
            this.start = this.scatter();
        }
        float[] s = this.start;
        float[] b = this.out.bones;
        float shrink = 1.0f - Mth.clamp((in.burst - 17.0f) / 11.0f, 0.0f, 1.0f);
        for (int i = 0; i < n; i++) {
            int o = i * BeastShape.STEP;
            float cx = s[o + 4];
            float cy = s[o + 5];
            float cz = s[o + 6];
            int h = this.hash(i * 31 + 7);
            float r1 = (h & 255) / 255.0f;
            float r2 = (h >>> 8 & 255) / 255.0f;
            float r3 = (h >>> 16 & 255) / 255.0f;
            float a = r1 * Mth.TWO_PI;
            float out = 2.6f + 4.2f * r2;
            float dx = cx * 0.34f + Mth.cos(a) * out;
            float dz = cz * 0.34f + Mth.sin(a) * out;
            float dy = -4.6f - 5.2f * r3 + (cy - 10.0f) * 0.16f;
            float spin = 0.0f;
            float rate = 16.0f + 34.0f * r2;
            float floor = 24.0f - 1.6f;
            float left = in.burst;
            while (left > 0.0f) {
                float step = Math.min(1.0f, left);
                left -= step;
                dy += 0.78f * step;
                cx += dx * step;
                cy += dy * step;
                cz += dz * step;
                spin += rate * step;
                if (cy > floor) {
                    cy = floor;
                    dy = dy > 1.4f ? -dy * 0.34f : 0.0f;
                    dx *= 0.62f;
                    dz *= 0.62f;
                    rate *= 0.5f;
                }
            }
            this.p.rotationAxis(spin * Mth.DEG_TO_RAD, Mth.cos(a * 1.7f), 0.3f, Mth.sin(a * 1.7f)).mul(this.q.set(s[o], s[o + 1], s[o + 2], s[o + 3]));
            this.p.normalize();
            float size = shrink;
            b[o + 7] = s[o + 7] * size;
            b[o + 8] = s[o + 8] * size;
            b[o + 9] = s[o + 9] * size;
            this.p.transform(this.v.set(this.middles[i * 3] * b[o + 7], this.middles[i * 3 + 1] * b[o + 8], this.middles[i * 3 + 2] * b[o + 9]));
            b[o] = this.p.x;
            b[o + 1] = this.p.y;
            b[o + 2] = this.p.z;
            b[o + 3] = this.p.w;
            b[o + 4] = cx - this.v.x;
            b[o + 5] = cy - this.v.y;
            b[o + 6] = cz - this.v.z;
        }
        this.out.loose = true;
        this.out.glow = 1.8f * Math.max(0.0f, 1.0f - in.burst / 14.0f);
    }

    /** Wo jedes Teil im Augenblick der Explosion ist: Drehung, Mitte, Größe. */
    private float[] scatter() {
        int n = this.shape.bones.length;
        this.middles = middles(this.shape);
        float[] s = new float[n * BeastShape.STEP];
        for (int i = 0; i < n; i++) {
            int o = i * BeastShape.STEP;
            this.frames[i].getScale(this.w);
            // was verborgen war (Schneehaufen, Fels), bleibt es
            float hidden = this.w.x < 0.02f ? 0.0f : 1.0f;
            this.frames[i].transform(this.v.set(this.middles[i * 3], this.middles[i * 3 + 1], this.middles[i * 3 + 2]));
            s[o] = this.turns[i].x;
            s[o + 1] = this.turns[i].y;
            s[o + 2] = this.turns[i].z;
            s[o + 3] = this.turns[i].w;
            s[o + 4] = this.places[i * 3] + this.v.x;
            s[o + 5] = this.places[i * 3 + 1] + this.v.y;
            s[o + 6] = this.places[i * 3 + 2] + this.v.z;
            s[o + 7] = this.w.x * hidden;
            s[o + 8] = this.w.y * hidden;
            s[o + 9] = this.w.z * hidden;
        }
        return s;
    }

    /** Die Mitte jedes Knochens (vom Drehpunkt aus, Modelleinheiten). */
    private static float[] middles(BeastShape shape) {
        BeastShape.Detail detail = shape.details[shape.details.length - 1];
        float[] out = new float[shape.bones.length * 3];
        for (int i = 0; i < shape.bones.length; i++) {
            for (int axis = 0; axis < 3; axis++) {
                float lo = Float.MAX_VALUE;
                float hi = -Float.MAX_VALUE;
                for (int side = axis * 2; side < axis * 2 + 2; side++) {
                    float[] q = detail.quads()[i][side];
                    for (int k = 0; k < q.length; k += 9) {
                        lo = Math.min(lo, q[k]);
                        hi = Math.max(hi, q[k]);
                    }
                }
                out[i * 3 + axis] = hi < lo ? 0.0f : (lo + hi) * 8.0f;
            }
        }
        return out;
    }
}
