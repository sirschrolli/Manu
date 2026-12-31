package io.github.sirschrolli.kingdomsatwar.client.dragon;

import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Bewegt einen Drachen auf dem Bildschirm (seit 2.0). Alle Drachen teilen sich einen Satz Bewegungen ({@code drache_bewegung.beast}, beschrieben in
 * tools/wesen/drache_clips.py); hier werden sie gemischt – stehen, gehen, rennen, sitzen, schlafen am Boden, schlagen, gleiten, schweben, stürzen in der Luft,
 * dazwischen gleitend –, und was er gerade tut (beißen, speien, brüllen, gähnen), legt sich darüber, auch im Gehen und im Flug.
 *
 * <p>Dazu kommt, was nur im Augenblick entsteht: Seine Beine stehen auf dem Boden, wie er dort wirklich ist, der Leib neigt sich mit dem Hang; Hals und Kopf
 * folgen seinem Blick; der Schwanz zieht der Bahn nach, die er geflogen oder gelaufen ist.
 */
public final class DragonPoser {
    /** Was der Zeichner in diesem Bild über den Drachen weiß. */
    public static final class Input {
        /** Alter in Ticks (mit Bruchteil). */
        public float time;
        /** Ort in der Welt, wohin der Leib zeigt (Grad), Größe. */
        public double x;
        public double y;
        public double z;
        public float yaw;
        public float scale = 1.0f;
        /** 0 am Boden, 1 in der Luft. */
        public float air;
        /** Wo im Flügelschlag er ist (Runden). */
        public float flap;
        /** Tempo (Blöcke je Tick): waagerecht und steigend. */
        public float speed;
        public float climb;
        /** Schräglage und Neigung im Flug (Grad). */
        public float bank;
        public float pitch;
        /** Wie kräftig er schreitet (0 steht, 1 rennt). */
        public float pace;
        public float sit;
        public float sleep;
        /** Was er gerade tut und wie lange schon (Ticks). */
        public @Nullable String act;
        public float since;
        public float hurt;
        public float death;
        /** Wohin er schaut (Grad, vom Leib aus). */
        public float lookYaw;
        public float lookPitch;
        /** Speit er gerade? Dann folgt der Kopf ganz dem Ziel. */
        public boolean aims;
        /** Sitzt jemand auf ihm? Dann schaut er nach vorn und schwankt weniger. */
        public boolean ridden;
        /** Er sitzt auf einer Schulter (nur der Zwergdrache). */
        public boolean perched;
        /** Trägt er Sattel oder Reiter, legen sich die Stacheln zwischen den Schultern an (0 bis 1, weich). */
        public float mount;
        /** Wie hoch der Boden unter jedem Fuß ist (Blöcke über seinem Ort: vorn links, vorn rechts, hinten links, hinten rechts). */
        public final float[] ground = new float[4];
    }

    private static final int STEP = BeastShape.STEP;
    private static final int BODY = 0;
    private static final int UPPER = 1;
    private static final int TAIL = 2;
    private static final int WINGS = 3;
    private static final int LEGS = 4;
    private static final int FEET = 5;
    /** Länge einer Schrittfolge (Blöcke, ausgewachsen): im Schritt und im Galopp. */
    private static final float WALK = 50.0f / 16.0f;
    private static final float RUN = 112.0f / 16.0f;
    /** So viele Ticks später kommt jedes Glied des Schwanzes dort an, wo das vor ihm war. */
    private static final float TRAIL = 1.7f;
    private static final int PAST = 48;

    public final BeastShape shape;
    public final BeastPose out;
    /** Wind unter der Flughaut (Modelleinheiten, > 0 von unten). */
    public float wind;
    private final BeastShape moves;
    /** Je Knochen der Bewegungen: seine Nummer im Drachen (−1: keiner) und zu welcher Gruppe er gehört. */
    private final int[] into;
    private final int[] group;
    /** Beim zweiköpfigen Drachen: der gleiche Knochen am zweiten Hals (−1: gibt es nicht). */
    private final int[] second;
    private final boolean twin;
    /** Hals und Kopf, bevor er zubeißt: Nur einer der beiden Köpfe beißt. */
    private final float[] calm;
    private boolean snapping;
    private final int[] feet = new int[4];
    private final int[][] legs = new int[4][];
    private final int seed;
    private final int chest;
    private final int mane;
    private final float bf;
    // Haltungen in der Reihenfolge der Bewegungen
    private final float[] pose;
    private final float[] air;
    private final float[] act;
    private final float[] ref;
    private final float[] frozen;
    private float time = Float.NaN;
    private float gait;
    private float gliding;
    private float hovering = 1.0f;
    private float diving;
    private float headYaw;
    private float headPitch;
    private float lead;
    private float fade;
    private @Nullable String playing;
    private float glow;
    private float tight;
    private final float[] ground = new float[4];
    // seine Bahn: wohin der Leib vor so vielen Ticks zeigte
    private final float[] pastYaw = new float[PAST];
    private final float[] pastPitch = new float[PAST];
    private float past;
    // Lage im Modell
    public final Matrix3f[] frames;
    private final Quaternionf[] turns;
    public final float[] places;

    public DragonPoser(BeastShape shape, int seed) {
        this.shape = shape;
        this.seed = seed;
        this.out = new BeastPose(shape);
        this.moves = BeastShape.of("drache_bewegung");
        this.bf = shape.measures[0];
        this.chest = Math.max(0, shape.bone("brust"));
        this.mane = shape.bone("sitz");
        int n = this.moves.bones.length;
        this.into = new int[n];
        this.group = new int[n];
        this.second = new int[n];
        this.twin = shape.bone("hals1_b") >= 0;
        for (int i = 0; i < n; i++) {
            String name = this.moves.bones[i].name();
            this.into[i] = shape.bone(name);
            this.second[i] = this.twin ? shape.bone(name + "_b") : -1;
            this.group[i] = name.startsWith("z_") ? FEET : name.startsWith("v") || name.startsWith("ho_") || name.startsWith("hu_") || name.startsWith("hm_") || name.startsWith("hz_") ? LEGS
                    : name.startsWith("schwanz") ? TAIL : name.startsWith("f") ? WINGS : name.equals("wurzel") || name.equals("brust") || name.equals("becken") ? BODY : UPPER;
        }
        String[] sides = {"l", "r", "l", "r"};
        for (int k = 0; k < 4; k++) {
            String s = sides[k];
            this.feet[k] = this.moves.bone((k < 2 ? "z_v" : "z_h") + s);
            String[] names = k < 2 ? new String[] {"vo_" + s, "vu_" + s, "vh_" + s} : new String[] {"ho_" + s, "hu_" + s, "hm_" + s, "hz_" + s};
            this.legs[k] = new int[names.length];
            for (int i = 0; i < names.length; i++) {
                this.legs[k][i] = this.moves.bone(names[i]);
            }
        }
        this.pose = this.moves.rest();
        this.air = this.moves.rest();
        this.act = this.moves.rest();
        this.ref = this.moves.rest();
        this.frozen = this.moves.rest();
        this.calm = this.moves.rest();
        int m = shape.bones.length;
        this.frames = new Matrix3f[m];
        this.turns = new Quaternionf[m];
        for (int i = 0; i < m; i++) {
            this.frames[i] = new Matrix3f();
            this.turns[i] = new Quaternionf();
        }
        this.places = new float[m * 3];
        this.gait = (seed & 255) / 256.0f;
    }

    /** Rechnet die Haltung für dieses Bild aus (mehrmals im selben Augenblick: dieselbe). */
    public BeastPose update(Input in) {
        float dt = in.time - this.time;
        boolean fresh = Float.isNaN(this.time) || dt > 10.0f || dt < -1.0f;
        if (!fresh && dt <= 1.0e-4f) {
            return this.out;
        }
        this.time = in.time;
        this.scale = in.scale;
        if (fresh) {
            dt = 0.0f;
            this.fade = 0.0f;
            java.util.Arrays.fill(this.pastYaw, in.yaw);
            java.util.Arrays.fill(this.pastPitch, in.pitch);
        }
        this.remember(in, dt);
        float up = smooth(in.air);
        this.stand(in, dt, fresh);
        if (up > 0.001f) {
            this.soar(in, dt, fresh);
            this.join(up);
        }
        if (this.twin) {
            System.arraycopy(this.pose, 0, this.calm, 0, this.pose.length);
            this.snapping = in.act != null && in.act.startsWith("biss");
        }
        this.perform(in, up, dt, fresh);
        System.arraycopy(this.pose, 0, this.frozen, 0, this.pose.length);
        this.assemble(in, up, dt, fresh);
        this.out.glow = this.glow;
        this.wind = (this.tight - 1.0f) * 40.0f;
        return this.out;
    }

    /** Ein Stück, das er trägt, in seiner Haltung: Es hängt an Knochen gleichen Namens. */
    private record Worn(BeastPose pose, int[] from) {}

    private final java.util.Map<String, Worn> worn = new java.util.HashMap<>();

    /** Legt ihm ein Stück an ({@code kind}: Ende des Namens seiner Form, „stahl“, „drakonium“, „sattel“) und gibt es in seiner jetzigen Haltung zurück. */
    public BeastPose dress(String kind) {
        Worn w = this.worn.computeIfAbsent(kind, k -> {
            BeastShape piece = BeastShape.of(this.shape.name + "_" + k);
            int[] from = new int[piece.bones.length];
            for (int i = 0; i < from.length; i++) {
                from[i] = this.shape.bone(piece.bones[i].name());
            }
            return new Worn(new BeastPose(piece), from);
        });
        for (int i = 0; i < w.from.length; i++) {
            if (w.from[i] >= 0) {
                System.arraycopy(this.out.bones, w.from[i] * STEP, w.pose.bones, i * STEP, STEP);
            }
        }
        w.pose.glow = 0.9f + 0.1f * Mth.sin(this.time * 0.07f);
        return w.pose;
    }

    /** Zeigt oder verbirgt einen Teil eines Stücks (die Satteltaschen). */
    public void show(BeastPose piece, String bone, boolean visible) {
        int i = piece.shape.bone(bone);
        if (i >= 0) {
            java.util.Arrays.fill(piece.bones, i * STEP + 7, i * STEP + 10, visible ? 1.0f : 0.0f);
        }
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0.0f, 1.0f);
        return x * x * (3.0f - 2.0f * x);
    }

    /** Merkt sich, wohin der Leib zeigte (jeden Tick einmal). */
    private void remember(Input in, float dt) {
        this.past += dt;
        while (this.past >= 1.0f) {
            this.past -= 1.0f;
            System.arraycopy(this.pastYaw, 0, this.pastYaw, 1, PAST - 1);
            System.arraycopy(this.pastPitch, 0, this.pastPitch, 1, PAST - 1);
            this.pastYaw[0] = in.yaw;
            this.pastPitch[0] = in.pitch * in.air;
        }
    }

    /** Wert vor {@code ago} Ticks, als Unterschied zu jetzt (Grad). */
    private float before(float[] past, float now, float ago) {
        float f = ago - this.past;
        if (f <= 0.0f) {
            return Mth.wrapDegrees(past[0] - now) * Mth.clamp(ago / Math.max(0.05f, this.past), 0.0f, 1.0f);
        }
        int i = Math.min((int) f, PAST - 2);
        return Mth.wrapDegrees(past[i] - now) + Mth.wrapDegrees(past[i + 1] - past[i]) * Math.min(1.0f, f - i);
    }

    // =====================================================================================
    // Boden
    // =====================================================================================

    private void stand(Input in, float dt, boolean fresh) {
        float shift = this.seed >>> 8 & 127;
        this.play("ruhe", in.time + shift, this.pose);
        BeastShape.Clip idle = this.moves.clip("ruhe", "ruhe");
        this.glow = idle.glow(in.time + shift);
        this.tight = 1.0f;
        if (in.sit > 0.001f) {
            this.over(in.perched ? "schulter" : "sitzen", in.time + shift, smooth(in.sit));
        }
        if (in.sleep > 0.001f) {
            this.over("schlafen", in.time + shift, smooth(in.sleep));
        }
        float moving = Mth.clamp(in.pace * 4.0f, 0.0f, 1.0f) * (1.0f - in.sit) * (1.0f - in.sleep);
        if (moving > 0.002f) {
            float running = io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonGait.run(in.pace);
            float stride = Mth.lerp(running, WALK, RUN) * this.bf * in.scale;
            this.gait = Mth.positiveModulo(this.gait + dt * in.speed / Math.max(0.05f, stride), 1.0f);
            BeastShape.Clip walk = this.moves.clip("gang", "ruhe");
            BeastShape.Clip run = this.moves.clip("lauf", "ruhe");
            float done = 1.0f - moving;
            float w = moving * (1.0f - running);
            if (w > 0.002f) {
                walk.sample(this.gait * walk.ticks, this.act);
                BeastShape.mix(this.pose, this.act, w / (done + w));
                done += w;
            }
            w = moving * running;
            if (w > 0.002f) {
                run.sample(this.gait * run.ticks, this.act);
                BeastShape.mix(this.pose, this.act, w / (done + w));
            }
        }
        float follow = fresh ? 1.0f : 1.0f - (float) Math.exp(-dt * 0.28f);
        for (int k = 0; k < 4; k++) {
            this.ground[k] += (in.ground[k] - this.ground[k]) * follow;
        }
    }

    private void play(String clip, float t, float[] dest) {
        this.moves.clip(clip, "ruhe").sample(t, dest);
    }

    private void over(String clip, float t, float weight) {
        this.play(clip, t, this.act);
        BeastShape.mix(this.pose, this.act, weight);
    }

    // =====================================================================================
    // Luft
    // =====================================================================================

    private void soar(Input in, float dt, boolean fresh) {
        float size = Math.max(0.2f, in.scale);
        float follow = fresh ? 1.0f : 1.0f - (float) Math.exp(-dt * 0.12f);
        float hover = 1.0f - smooth((in.speed / Mth.sqrt(size) - 0.10f) / 0.26f);
        float dive = smooth((-in.climb / Mth.sqrt(size) - 0.20f) / 0.30f) * (1.0f - hover * 0.6f);
        // drei, vier kräftige Schläge, dann gleitet er ein Stück; im Steigen schlägt er immer, im Sinken gleitet er
        float turn = Mth.positiveModulo(in.flap * 0.13f + (this.seed & 63) / 64.0f, 1.0f);
        float glide = in.climb < -0.05f ? 1.0f : in.climb > 0.06f ? 0.0f : smooth((turn - 0.58f) / 0.10f) * (1.0f - smooth((turn - 0.94f) / 0.06f));
        this.hovering += (hover - this.hovering) * follow;
        this.diving += (dive - this.diving) * follow;
        this.gliding += (glide * (1.0f - hover) - this.gliding) * follow;
        BeastShape.Clip beat = this.moves.clip("flug", "ruhe");
        float at = Mth.positiveModulo(in.flap, 1.0f);
        beat.sample(at * beat.ticks, this.air);
        this.tightAir = beat.tight(at * beat.ticks);
        float w = this.gliding;
        this.lay("gleiten", in.time + (this.seed & 63), w);
        BeastShape.Clip still = this.moves.clip("schweben", "ruhe");
        this.lay("schweben", at * still.ticks, this.hovering);
        this.lay("sturz", in.time, this.diving);
    }

    private float tightAir = 1.0f;

    private void lay(String clip, float t, float weight) {
        if (weight <= 0.003f) {
            return;
        }
        BeastShape.Clip c = this.moves.clip(clip, "ruhe");
        c.sample(t, this.act);
        BeastShape.mix(this.air, this.act, weight);
        this.tightAir = Mth.lerp(weight, this.tightAir, c.tight(t));
    }

    /** Boden und Luft gehen ineinander über; die Beine bleiben vorerst getrennt: Am Boden stehen sie auf ihren Füßen, in der Luft folgen sie ihren Winkeln. */
    private void join(float up) {
        for (int b = 0, o = 0; b < this.group.length; b++, o += STEP) {
            if (this.group[b] == FEET) {
                continue;
            }
            if (this.group[b] == LEGS) {
                System.arraycopy(this.air, o, this.pose, o, STEP);
                continue;
            }
            mix(this.pose, this.air, o, up);
        }
        this.tight = Mth.lerp(up, this.tight, this.tightAir);
    }

    private static void mix(float[] a, float[] b, int o, float k) {
        float dot = a[o] * b[o] + a[o + 1] * b[o + 1] + a[o + 2] * b[o + 2] + a[o + 3] * b[o + 3];
        float s = dot < 0.0f ? -k : k;
        float n = 0.0f;
        for (int c = 0; c < 4; c++) {
            a[o + c] = a[o + c] * (1.0f - k) + b[o + c] * s;
            n += a[o + c] * a[o + c];
        }
        n = 1.0f / Math.max(1.0e-6f, Mth.sqrt(n));
        for (int c = 0; c < 4; c++) {
            a[o + c] *= n;
        }
        for (int c = 4; c < STEP; c++) {
            a[o + c] += (b[o + c] - a[o + c]) * k;
        }
    }

    // =====================================================================================
    // Was er gerade tut
    // =====================================================================================

    private final Quaternionf qa = new Quaternionf();
    private final Quaternionf qr = new Quaternionf();
    private final Quaternionf qb = new Quaternionf();

    private void perform(Input in, float up, float dt, boolean fresh) {
        if (in.death > 0.0f) {
            BeastShape.Clip clip = this.moves.clip("tod", "ruhe");
            clip.sample(in.death, this.act);
            float k = Mth.clamp(in.death / 5.0f, 0.0f, 1.0f);
            for (int o = 0; o < this.pose.length; o += STEP) {
                mix(this.pose, this.act, o, k);
            }
            this.glow = clip.glow(in.death);
            this.tight = 1.0f;
            return;
        }
        float still = 1.0f - Mth.clamp(in.pace * 3.0f, 0.0f, 1.0f);
        this.lay(in.act, in.since, up, still, 1.0f);
        if (in.hurt > 0.0f) {
            BeastShape.Clip clip = this.moves.clip("treffer", "ruhe");
            this.lay("treffer", (1.0f - in.hurt) * clip.ticks, up, still, in.act == null ? 0.9f : 0.4f);
        }
        // wechselt er mitten in einer Bewegung zu einer anderen, blendet das alte Bild kurz über
        if (!java.util.Objects.equals(in.act, this.playing)) {
            this.playing = in.act;
            this.fade = fresh ? 0.0f : 1.0f;
        }
        if (this.fade > 0.0f) {
            float k = smooth(this.fade);
            for (int o = 0; o < this.pose.length; o += STEP) {
                mix(this.pose, this.frozen, o, k * 0.8f);
            }
            this.fade = Math.max(0.0f, this.fade - dt / 4.0f);
        }
    }

    /** Legt eine Bewegung als Unterschied zu ihrem Anfang auf die Haltung: So beißt er auch im Laufen und speit im Flug. */
    private void lay(@Nullable String name, float t, float up, float still, float weight) {
        BeastShape.Clip clip = name == null ? null : this.moves.clip(name);
        if (clip == null || t > clip.ticks && !clip.loop) {
            return;
        }
        clip.sample(t, this.act);
        clip.sample(name.equals("aufsetzen") ? clip.ticks : 0.0f, this.ref);              // (das Aufsetzen endet im Stehen, alles andere beginnt darin)
        this.glow *= clip.glow(t);
        float ground = 1.0f - up;
        this.tight += (clip.tight(t) - 1.0f) * ground * weight;
        for (int b = 0, o = 0; b < this.group.length; b++, o += STEP) {
            float k = weight * switch (this.group[b]) {
                case UPPER -> 1.0f;
                case WINGS -> ground * (0.45f + 0.55f * still);
                case TAIL -> Mth.lerp(up, 0.4f + 0.6f * still, 0.35f);
                case BODY, FEET -> ground * still;
                default -> 0.0f;
            };
            if (k <= 0.001f) {
                continue;
            }
            this.qa.set(this.act[o], this.act[o + 1], this.act[o + 2], this.act[o + 3]);
            this.qr.set(this.ref[o], this.ref[o + 1], this.ref[o + 2], this.ref[o + 3]).conjugate();
            this.qa.mul(this.qr);
            if (k < 0.999f) {
                this.qr.identity().slerp(this.qa, k);
                this.qa.set(this.qr);
            }
            this.qb.set(this.pose[o], this.pose[o + 1], this.pose[o + 2], this.pose[o + 3]).premul(this.qa).normalize();
            this.pose[o] = this.qb.x;
            this.pose[o + 1] = this.qb.y;
            this.pose[o + 2] = this.qb.z;
            this.pose[o + 3] = this.qb.w;
            for (int c = 4; c < 7; c++) {
                this.pose[o + c] += (this.act[o + c] - this.ref[o + c]) * k;
            }
            for (int c = 7; c < STEP; c++) {
                this.pose[o + c] *= Mth.lerp(k, 1.0f, this.act[o + c] / Math.max(0.01f, this.ref[o + c]));
            }
        }
    }

    // =====================================================================================
    // Zusammensetzen
    // =====================================================================================

    private final Quaternionf q = new Quaternionf();
    private final Quaternionf p = new Quaternionf();
    private final Quaternionf r = new Quaternionf();
    private final Vector3f v = new Vector3f();

    /** So weit gehen die beiden Hälse des zweiköpfigen Drachen auseinander und wieder zueinander (Grad je Glied; wie in tools/wesen/drache.py). */
    private static final float[] SPLAY = {17.0f, 8.0f, -2.0f, -9.0f, -10.0f};

    /** Verteilt Hals und Kopf auf beide Hälse: der zweite als Spiegelbild, beide auseinandergespreizt; beißt er zu, tut es nur einer. */
    private void split(Input in, float[] b) {
        boolean first = (Mth.floor(in.time - in.since + 0.5f) & 1) == 0;
        for (int i = 0; i < this.into.length; i++) {
            if (this.second[i] < 0) {
                continue;
            }
            int from = i * STEP;
            String name = this.moves.bones[i].name();
            float spread = name.startsWith("hals") ? SPLAY[Mth.clamp(name.charAt(4) - '1', 0, 4)] * Mth.DEG_TO_RAD : 0.0f;
            float apart = name.equals("hals1") ? 4.8f * this.bf : 0.0f;
            for (int side = 0; side < 2; side++) {
                float s = side == 0 ? 1.0f : -1.0f;
                float[] src = this.snapping && first != (side == 0) ? this.calm : this.pose;
                int to = (side == 0 ? this.into[i] : this.second[i]) * STEP;
                this.q.set(src[from], src[from + 1] * s, src[from + 2] * s, src[from + 3]).premul(this.r.rotationY(-spread * s));
                b[to] = this.q.x;
                b[to + 1] = this.q.y;
                b[to + 2] = this.q.z;
                b[to + 3] = this.q.w;
                b[to + 4] = src[from + 4] * s + apart * s;
                System.arraycopy(src, from + 5, b, to + 5, STEP - 5);
            }
        }
    }

    private void assemble(Input in, float up, float dt, boolean fresh) {
        float[] b = this.out.bones;
        for (int i = 0; i < this.into.length; i++) {
            if (this.into[i] >= 0) {
                System.arraycopy(this.pose, i * STEP, b, this.into[i] * STEP, STEP);
            }
        }
        if (this.twin) {
            this.split(in, b);
        }
        this.blink(in, b);
        if (this.mane >= 0 && in.mount > 0.0f) {
            b[this.mane * STEP + 8] *= Mth.lerp(smooth(in.mount), 1.0f, 0.1f);
        }
        float follow = fresh ? 1.0f : 1.0f - (float) Math.exp(-dt * 0.30f);
        float share = in.death > 0.0f || in.sleep > 0.5f ? 0.0f : in.ridden && !in.aims ? 0.6f : 1.0f;
        this.headYaw += (Mth.clamp(in.lookYaw, -78.0f, 78.0f) * share - this.headYaw) * follow;
        this.headPitch += (Mth.clamp(in.lookPitch, -50.0f, 50.0f) * share - this.headPitch) * follow;
        float turning = -this.before(this.pastYaw, in.yaw, 4.0f) / 4.0f;                 // Grad je Tick, > 0 nach rechts
        this.lead += (Mth.clamp(turning * 3.2f, -26.0f, 26.0f) * (0.35f + 0.65f * up) - this.lead) * follow;
        // der Hang: Der Leib neigt sich mit dem Boden unter seinen Füßen
        float down = 1.0f - up;
        float unit = 16.0f / Math.max(0.05f, in.scale);
        float front = (this.ground[0] + this.ground[1]) * 0.5f * unit * down;
        float hind = (this.ground[2] + this.ground[3]) * 0.5f * unit * down;
        float left = (this.ground[0] + this.ground[2]) * 0.5f * unit * down;
        float right = (this.ground[1] + this.ground[3]) * 0.5f * unit * down;
        float slope = (float) Math.atan2(front - hind, 31.0f * this.bf) * 0.8f;
        float tilt = (float) Math.atan2(left - right, 20.0f * this.bf) * 0.35f;
        if (in.death > 0.0f) {
            tilt = 0.0f;
        }
        for (int i = 0; i < this.shape.bones.length; i++) {
            BeastShape.Bone bone = this.shape.bones[i];
            int o = i * STEP;
            this.q.set(b[o], b[o + 1], b[o + 2], b[o + 3]);
            if (bone.parent() < 0) {
                // die Wurzel: in Kurven legt er sich hinein, im Steigen hebt er die Nase, am Hang folgt er dem Boden
                b[o + 4] *= this.bf;
                b[o + 5] = b[o + 5] * this.bf - (front + hind) * 0.5f * 0.94f;
                b[o + 6] *= this.bf;
                this.q.premul(this.r.rotationZ(in.bank * up * Mth.DEG_TO_RAD - tilt));
                this.q.premul(this.r.rotationX(-in.pitch * up * (1.0f - 0.75f * this.hovering) * Mth.DEG_TO_RAD - slope));
            } else {
                this.bend(bone, in, up);
            }
            int leg = this.leg(i);
            if (leg >= 0) {
                this.step(leg, b, up);
                this.q.set(b[o], b[o + 1], b[o + 2], b[o + 3]);
            }
            this.place(i, bone, b, o);
            b[o] = this.q.x;
            b[o + 1] = this.q.y;
            b[o + 2] = this.q.z;
            b[o + 3] = this.q.w;
        }
    }

    /** Alle paar Sekunden schließt er kurz die Augen. */
    private void blink(Input in, float[] b) {
        int eyes = this.shape.bone("augen");
        if (eyes < 0 || in.death > 0.0f || in.sleep > 0.4f) {
            return;
        }
        this.blink(in.time, eyes, b);
        if (this.twin) {
            this.blink(in.time + 37.0f, this.shape.bone("augen_b"), b);
        }
    }

    private void blink(float time, int eyes, float[] b) {
        float slot = 84.0f;
        int n = Mth.floor(time / slot);
        int h = (this.seed * 0x9E3779B1 + n * 0x85EBCA77) >>> 9;
        float t = time - n * slot - (h & 63);
        if (t >= 0.0f && t < 6.0f) {
            b[eyes * STEP + 8] *= Math.max(0.05f, 1.0f - 1.2f * Mth.sin(t / 6.0f * Mth.PI));
        }
    }

    /** Hals und Kopf folgen dem Blick und schauen in die Kurve; der Schwanz folgt der Bahn. */
    private void bend(BeastShape.Bone bone, Input in, float up) {
        String name = bone.name();
        float yaw = 0.0f;
        float pitch = 0.0f;
        if (name.startsWith("hals")) {
            yaw = this.headYaw * 0.13f + this.lead * 0.16f;
            pitch = this.headPitch * 0.12f;
        } else if (name.startsWith("kopf")) {
            yaw = this.headYaw * 0.35f + this.lead * 0.2f;
            pitch = this.headPitch * 0.40f;
            if (this.twin && in.act == null && in.death <= 0.0f) {
                // zwei Köpfe, zwei Launen: mal schaut der eine zum anderen hinüber
                float s = name.length() > 4 ? -1.0f : 1.0f;
                float mood = Mth.sin(in.time * 0.021f + s * 1.9f + (this.seed & 15));
                yaw += s * 34.0f * smooth((mood - 0.55f) / 0.35f) * (1.0f - up);
                pitch += 5.0f * Mth.sin(in.time * 0.043f + s * 2.4f);
            }
        } else if (name.startsWith("schwanz")) {
            int k = name.charAt(7) - '0';
            float near = (k - 1) * TRAIL;
            float far = k * TRAIL;
            yaw = Mth.clamp(this.before(this.pastYaw, in.yaw, far) - this.before(this.pastYaw, in.yaw, near), -15.0f, 15.0f) * 0.85f;
            float now = in.pitch * in.air;
            pitch = -Mth.clamp(this.before(this.pastPitch, now, far) - this.before(this.pastPitch, now, near), -12.0f, 12.0f) * 0.8f * up;
        } else {
            return;
        }
        if (Math.abs(yaw) + Math.abs(pitch) < 0.02f) {
            return;
        }
        this.p.set(this.turns[bone.parent()]);
        this.q.premul(this.p).premul(this.r.rotationYXZ(yaw * Mth.DEG_TO_RAD, pitch * Mth.DEG_TO_RAD, 0.0f)).premul(this.p.conjugate());
    }

    /** Beginnt mit diesem Knochen ein Bein? (dessen Nummer, sonst −1) */
    private int leg(int bone) {
        for (int k = 0; k < 4; k++) {
            if (this.into[this.legs[k][0]] == bone) {
                return k;
            }
        }
        return -1;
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

    // =====================================================================================
    // Beine (dieselbe Rechnung wie in tools/wesen/drache_clips.py: y nach oben, z nach vorn)
    // =====================================================================================

    private final Vector3f hip = new Vector3f();
    private final Vector3f goal = new Vector3f();
    private final Quaternionf body = new Quaternionf();
    private final Quaternionf lean = new Quaternionf();
    private final Quaternionf low = new Quaternionf();
    private final Quaternionf[] solved = {new Quaternionf(), new Quaternionf(), new Quaternionf(), new Quaternionf()};

    private void step(int k, float[] b, float up) {
        float[] m = this.shape.measures;
        boolean fore = k < 2;
        float side = (k & 1) == 0 ? 1.0f : -1.0f;
        int f = this.feet[k] * STEP;
        float free = Math.max(up, Mth.clamp(1.0f - this.pose[f + 7], 0.0f, 1.0f));
        if (free > 0.999f) {
            return;
        }
        int first = this.into[this.legs[k][0]];
        BeastShape.Bone upper = this.shape.bones[first];
        int parent = upper.parent();
        this.frames[parent].transform(this.hip.set(upper.x(), upper.y(), upper.z())).add(this.places[parent * 3], this.places[parent * 3 + 1], this.places[parent * 3 + 2]);
        this.hip.set(this.hip.x, 24.0f - this.hip.y, -this.hip.z);
        float l1 = fore ? m[1] : m[7];
        float l2 = fore ? m[2] : m[8];
        float high = fore ? m[3] : m[10];
        float tilt = 2.0f * (float) Math.atan2(this.pose[f], this.pose[f + 3]);
        float height = this.ground[k] * (1.0f - up) * this.unit();
        this.goal.set(side * (fore ? m[4] : m[11]) + this.pose[f + 4] * this.bf, -this.pose[f + 5] * this.bf + height,
                (fore ? m[6] + 0.5f : m[13] + 3.0f * this.bf) - this.pose[f + 6] * this.bf);
        float bend = 0.0f;
        if (fore) {
            roll(this.goal, tilt, high, 4.0f);
        } else {
            roll(this.goal, tilt * 0.55f, high, 3.0f);
            bend = this.pose[f + 8] * 45.0f * Mth.DEG_TO_RAD;
            this.goal.add(0.0f, m[9] * Mth.cos(bend), -m[9] * Mth.sin(bend));
        }
        this.goal.sub(this.hip);
        float seit = (float) Math.atan2(this.goal.x, -this.goal.y);
        float dy = -Mth.sqrt(this.goal.x * this.goal.x + this.goal.y * this.goal.y);
        float dz = this.goal.z;
        float d = Math.min(Mth.sqrt(dy * dy + dz * dz), (l1 + l2) * 0.9995f);
        float phi = (float) Math.atan2(-dz, -dy);
        float c1 = (float) Math.acos(Mth.clamp((l1 * l1 + d * d - l2 * l2) / (2.0f * l1 * d), -1.0f, 1.0f));
        float c2 = (float) Math.acos(Mth.clamp((l2 * l2 + d * d - l1 * l1) / (2.0f * l2 * d), -1.0f, 1.0f));
        float knee = fore ? -1.0f : 1.0f;
        float thigh = phi - knee * c1;
        float shin = phi + knee * c2;
        // (im Spiel zeigen y und z andersherum: Drehungen um x bleiben, um z kehren sie sich um)
        this.lean.rotationZ(-seit);
        this.body.set(this.turns[parent]).conjugate();
        this.solved[0].set(this.body).mul(this.lean).rotateX(thigh);
        this.solved[1].rotationX(shin - thigh);
        this.low.set(this.lean).rotateX(shin).conjugate();
        if (fore) {
            this.solved[2].set(this.low).rotateX(tilt);
        } else {
            this.solved[2].set(this.low).rotateX(-bend);
            this.solved[3].rotationX(bend + tilt * 0.55f);
        }
        for (int i = 0; i < this.legs[k].length; i++) {
            int o = this.into[this.legs[k][i]] * STEP;
            Quaternionf now = this.solved[i];
            if (free > 0.001f) {
                now.slerp(this.r.set(b[o], b[o + 1], b[o + 2], b[o + 3]), free);
            }
            b[o] = now.x;
            b[o + 1] = now.y;
            b[o + 2] = now.z;
            b[o + 3] = now.w;
        }
    }

    private float scale = 1.0f;

    private float unit() {
        return 16.0f / Math.max(0.05f, this.scale);
    }

    /** Der Fuß rollt über den Ballen ab: wo das Gelenk darüber ist ({@code high} über der Sohle), wenn er sich um {@code tilt} hebt. */
    private static void roll(Vector3f at, float tilt, float high, float ball) {
        float cos = Mth.cos(tilt);
        float sin = Mth.sin(tilt);
        at.add(0.0f, high * cos + ball * sin, ball + high * sin - ball * cos);
    }

    /**
     * Wo der Sattel gerade ist: ein Punkt, der bei ruhig stehendem Drachen {@code x} links der Mitte, {@code up} über dem Boden und {@code front} vor ihm liegt und am
     * Brustkorb hängt. In Blöcken vom Ort des Drachen aus, wenn er nach Süden schaut (ohne seine Größe).
     */
    public Vector3f seat(float x, float up, float front, Vector3f dest) {
        float px = x * 16.0f;
        float py = (1.501f - up) * 16.0f;
        float pz = -front * 16.0f;
        for (int i = this.chest; i >= 0; i = this.shape.bones[i].parent()) {
            BeastShape.Bone bone = this.shape.bones[i];
            px -= bone.x();
            py -= bone.y();
            pz -= bone.z();
        }
        return this.point("brust", px, py, pz, dest);
    }

    /** Wie der Sattel gegenüber dem ruhigen Stand gedreht ist (y nach oben, der Drache schaut nach Süden). */
    public Quaternionf seatTurn(Quaternionf dest) {
        Quaternionf q = this.turns[this.chest];
        return dest.set(q.x, -q.y, -q.z, q.w);
    }

    /** Wurde er in den letzten Augenblicken gezeichnet (dann stimmt, was er über die Lage seiner Knochen weiß)? */
    public boolean awake(int tick) {
        return !Float.isNaN(this.time) && Math.abs(tick - this.time) < 4.0f;
    }

    /** Wo ein Punkt eines Knochens gerade ist – in Blöcken vom Ort des Drachen aus, wenn er nach Süden schaut (ohne seine Größe). */
    public Vector3f point(String bone, float x, float y, float z, Vector3f dest) {
        int i = this.shape.bone(bone);
        if (i < 0) {
            return dest.set(0.0f, 1.0f, 0.0f);
        }
        this.frames[i].transform(dest.set(x, y, z)).add(this.places[i * 3], this.places[i * 3 + 1], this.places[i * 3 + 2]);
        return dest.set(dest.x / 16.0f, 1.501f - dest.y / 16.0f, -dest.z / 16.0f);
    }
}
