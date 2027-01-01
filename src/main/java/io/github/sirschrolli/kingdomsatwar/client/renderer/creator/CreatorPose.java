package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RulerAnimator;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RulerMotion;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Die Haltung Schrollis in diesem Augenblick (seit 2.0): Leib, Arme und Beine kommen aus seiner Bewegung ({@link RulerAnimator}), der Umhang schwingt nach; was
 * von selbst geht, wird hier gerechnet – der Schlag der sechs Schwingen mit jeder einzelnen Feder (Ellbogen, Handgelenk und Federspitzen kommen ein wenig später
 * als die Schulter), der Strahlenkranz, die Räder voller Augen, die Krone aus Flammen und die Weltkugel, die über seiner Linken schwebt und hinter seine Schulter
 * weicht, wenn er die Hand braucht. Genau so rechnet tools/entitygen/rulers/schrolli_export.py ({@code lage}).
 */
final class CreatorPose extends CreatorStance {
    private static final float D = Mth.DEG_TO_RAD;
    /** Mittelpunkt des Leibs, Zahl der Hand- und Armschwingen je Paar, Ausschlag der Schwingen je Paar (Grad). */
    private static final int[] PRIMARIES = {9, 8, 7, 8, 8, 7};
    private static final int[] SECONDARIES = {8, 7, 6, 7, 7, 6};
    private static final float[] BEAT = {13.0f, 10.0f, 7.0f, 7.0f, 6.0f, 5.0f};
    /** Die drei hinteren Paare des Sternenwesens: ihre Ruhe (nach hinten, gehoben) – und die des vorderen Paars, dem sie halb folgen (wie OFFEN in schrolli_moves.py). */
    private static final float[][] BEHIND = {{-14.0f, -84.0f}, {-16.0f, -36.0f}, {-16.0f, 12.0f}};
    private static final float[][] BEFORE = {{-13.0f, -66.0f}, {-24.0f, -16.0f}, {-26.0f, 30.0f}};
    /** Neigung, Kippung und Tempo der drei Räder (Grad, Grad, Grad je Sekunde): Zwei kreisen flach um seine Mitte, das größte steht aufrecht hinter ihm. */
    private static final float[][] WHEELS = {{78.0f, 15.0f, 34.0f}, {84.0f, -17.0f, -27.0f}, {3.0f, 0.0f, 21.0f}};

    private enum Kind {
        /** Steht in der Bewegung / hängt im Umhang / sitzt fest an seinem Elternknochen. */
        DRIVEN, LINK, REST, WING, ELBOW, WRIST, PRIMARY, SECONDARY, RAYS, INNER, WHEEL, WHEEL_SPIN, FLAME, ORB, ORB_RING, MOON, SPEAR, SWORD, LIGHT, HALO, FLAMES, FIST, PALM,
        /** Am Sternenwesen: ein Auge, das blinzelt; eins, das dem Betrachter nachblickt; sein Herz und dessen Strahlen; ein Glied seines Schweifs. */
        BLINK, WATCH, HEART, HEART_RAYS, TAIL
    }

    /** Was sich an ihm gerade ändert (alles, was nicht in der Bewegung steht). */
    static final class Look {
        int form = 1;
        /** Sekunden, seit es ihn gibt; und die Phase seines Flügelschlags (Bogenmaß). */
        float seconds;
        float beat;
        /** Wie weit Speer, Klinge, Räder, drittes Rad und Flammen gewachsen sind (0 – 1). */
        float spear = 1.0f;
        float sword;
        float wheels;
        float crown;
        /** So viel länger und breiter ist die Klinge aus Licht (1: gewöhnlich). */
        float longer = 1.0f;
        float wider = 1.0f;
        boolean halo = true;
        boolean orb = true;
        /** Ist die Linke offen (sonst eine Faust)? */
        boolean open = true;
        /** Wie weit sich seine Schwingen schon entfaltet haben (das Sternenwesen entsteht, 0 – 1). */
        float unfolded = 1.0f;
        /** Wo das Auge des Betrachters ist (im Modell). */
        final Vector3f watcher = new Vector3f(0.0f, 0.0f, -100.0f);
    }

    private final Kind[] kinds;
    /** Je Knochen: Nummer in der Bewegung, Kette, Paar, Rad oder Flamme – und Glied, Seite (+1 links) oder Feder. */
    private final int[] first;
    private final int[] second;
    private final int[] third;
    private final int chest;
    private final int palm;
    private final int[] flight = new int[6];
    private final int beat;
    private final float[] fold = new float[12];
    private final float[] stroke = new float[12];
    private final boolean star;
    private final Vector3f v = new Vector3f();
    private final Vector3f w = new Vector3f();

    /** {@code shape}: „schrolli“ oder „stern“ (das Sternenwesen, seine vierte Gestalt); die Knochen heißen bei beiden gleich. */
    CreatorPose(RulerMotion motion, String shape) {
        super(CreatorShape.of(shape));
        this.star = shape.equals("stern");
        int n = this.shape.bones.length;
        this.kinds = new Kind[n];
        this.first = new int[n];
        this.second = new int[n];
        this.third = new int[n];
        for (int i = 0; i < n; i++) {
            this.kinds[i] = this.kind(i, this.shape.bones[i].name(), motion);
        }
        this.chest = motion.bone("chest");
        this.palm = motion.bone("weapon_l");
        for (int i = 0; i < 6; i++) {
            this.flight[i] = motion.bone("f" + (i / 2 + 1) + "_" + ((i & 1) == 0 ? "r" : "l"));
        }
        this.beat = motion.bone("takt");
    }

    private Kind kind(int i, String name, RulerMotion motion) {
        int driven = motion.bone(name);
        if (driven >= 0) {
            this.first[i] = driven;
            return Kind.DRIVEN;
        }
        for (int c = 0; c < motion.chains.length; c++) {
            RulerMotion.Link[] links = motion.chains[c].links();
            for (int k = 0; k < links.length; k++) {
                if (links[k].bone().equals(name)) {
                    this.first[i] = c;
                    this.second[i] = k;
                    return Kind.LINK;
                }
            }
        }
        // die Schwingen heißen w1_l, w1_l_b, w1_l_c, w1_l_p0 …, w1_l_s0 …
        if (name.length() >= 4 && name.charAt(0) == 'w' && Character.isDigit(name.charAt(1)) && name.charAt(2) == '_') {
            this.first[i] = name.charAt(1) - '1';
            this.second[i] = name.charAt(3) == 'l' ? 1 : 0;
            if (name.length() == 4) {
                return Kind.WING;
            }
            char part = name.charAt(5);
            if (part == 'b' || part == 'c') {
                return part == 'b' ? Kind.ELBOW : Kind.WRIST;
            }
            this.third[i] = Integer.parseInt(name.substring(6));
            return part == 'p' ? Kind.PRIMARY : Kind.SECONDARY;
        }
        if (name.startsWith("wheel")) {
            this.first[i] = name.charAt(5) - '1';
            return name.length() == 6 ? Kind.WHEEL : Kind.WHEEL_SPIN;
        }
        if (name.startsWith("flame") && name.endsWith("b")) {
            this.first[i] = Integer.parseInt(name.substring(5, name.length() - 1));
            return Kind.FLAME;
        }
        if (name.startsWith("auge_")) {
            this.first[i] = i;
            return name.startsWith("auge_b") ? Kind.WATCH : Kind.BLINK;
        }
        if (name.startsWith("schweif")) {
            this.first[i] = Integer.parseInt(name.substring(7));
            return Kind.TAIL;
        }
        return switch (name) {
            case "halo" -> Kind.HALO;
            case "halo_rays" -> Kind.RAYS;
            case "halo_in" -> Kind.INNER;
            case "flames" -> Kind.FLAMES;
            case "orb" -> Kind.ORB;
            case "orb_ring" -> Kind.ORB_RING;
            case "moon" -> Kind.MOON;
            case "spear" -> Kind.SPEAR;
            case "sword" -> Kind.SWORD;
            case "light" -> Kind.LIGHT;
            case "fist_l" -> Kind.FIST;
            case "open_l" -> Kind.PALM;
            case "herz" -> Kind.HEART;
            case "herz_strahl" -> Kind.HEART_RAYS;
            default -> Kind.REST;
        };
    }


    /** Rechnet die Lage aller Knochen aus; {@code animator} hat die Bewegung dieses Augenblicks gerade gerechnet, {@code pose} ist, was er zurückgab. */
    void set(RulerAnimator animator, float[] pose, Look look) {
        RulerMotion motion = animator.motion();
        this.form = this.star ? 1 : look.form;
        int offsets = motion.bones.length * 4;
        int takt = offsets + motion.bones[this.beat].moved() * 3;
        float power = pose[takt];
        float aside = Mth.clamp(pose[takt + 1], 0.0f, 1.0f);
        float t = look.seconds;
        for (int i = 0; i < (this.star ? 12 : 6); i++) {
            int o = this.flight[i % 6] * 4;
            float f = (float) Mth.atan2(pose[o], pose[o + 3]) * 4.0f / Mth.PI * (i < 6 ? 1.0f : 0.5f);
            float a = power * (1.0f - 0.6f * f);
            float ph = look.beat - 0.55f * (i >> 1);
            this.stroke[i] = a;
            this.fold[i] = Mth.clamp(f + a * (0.03f + 0.07f * Math.max(0.0f, Mth.cos(ph + 0.5f))), 0.0f, 1.0f);
            if (look.unfolded < 1.0f) {
                // er entsteht: Ein Paar nach dem anderen breitet sich aus
                float u = Mth.clamp(look.unfolded * 2.2f - (i >> 1) * 0.24f, 0.0f, 1.0f);
                this.fold[i] = Mth.lerp(u * u * (3.0f - 2.0f * u), 1.0f, this.fold[i]);
            }
        }
        for (int b = 0; b < this.shape.bones.length; b++) {
            CreatorShape.Bone bone = this.shape.bones[b];
            int p = bone.parent();
            boolean shown = p < 0 || this.shown[p];
            Vector3f at = this.place[b];
            if (this.kinds[b] == Kind.DRIVEN) {
                this.shown[b] = true;
                this.turns[b].set(animator.turn(this.first[b]));
                this.shapes[b].set(this.turns[b]);
                at.set(animator.place(this.first[b]));
                continue;
            }
            at.set(bone.x(), bone.y(), bone.z());
            if (p >= 0) {
                this.shapes[p].transform(at).add(this.place[p]);
            }
            float sx = 1.0f;
            float sy = 1.0f;
            float sz = 1.0f;
            int k = this.first[b];
            float side = this.second[b] == 0 ? -1.0f : 1.0f;
            int w = k * 2 + this.second[b];
            switch (this.kinds[b]) {
                case LINK -> {
                    Quaternionf link = animator.link(k, this.second[b]);
                    if (link == null) {
                        this.q.set(bone.qx(), bone.qy(), bone.qz(), bone.qw());
                    } else {
                        this.q.set(link);
                    }
                }
                case WING -> {
                    int o = offsets + motion.bones[this.flight[w % 6]].moved() * 3;
                    float a = this.stroke[w];
                    float ph = look.beat - 0.55f * k;
                    float rx = pose[o] * 4.0f;
                    float ry = pose[o + 1] * 4.0f;
                    float rz = pose[o + 2] * 4.0f;
                    if (k > 2) {
                        // die hinteren Paare folgen den vorderen nur halb, und sie wiegen sich langsam
                        rx *= 0.4f;
                        ry = BEHIND[k - 3][0] + 0.4f * (ry - BEFORE[k - 3][0]) + 2.5f * Mth.sin(t * 0.7f + k);
                        rz = BEHIND[k - 3][1] + 0.4f * (rz - BEFORE[k - 3][1]) + 2.5f * Mth.sin(t * 0.9f + k * 1.7f);
                    }
                    this.euler(rx, (ry - a * 7.0f * Mth.cos(ph)) * side, (rz + a * BEAT[k] * Mth.sin(ph)) * side);
                }
                case ELBOW -> this.euler(0.0f, 0.0f, side * (26.0f + 98.0f * this.fold[w] + this.stroke[w] * 6.0f * Mth.sin(look.beat - 0.55f * k - 0.35f)));
                case WRIST -> this.euler(0.0f, 0.0f, side * (this.stroke[w] * 9.0f * Mth.sin(look.beat - 0.55f * k - 0.7f) - 20.0f - 122.0f * this.fold[w]));
                case PRIMARY -> {
                    float u = this.third[b] / (PRIMARIES[k] - 1.0f);
                    float f = this.fold[w];
                    float a = (4.0f + 74.0f * (float) Math.pow(u, 0.9)) * (1.0f - f) + (7.0f * u - 50.0f) * f;
                    this.euler(-3.0f, 7.0f * side, side * (this.stroke[w] * 5.0f * Mth.sin(look.beat - 0.55f * k - 0.9f - 0.10f * this.third[b]) - a));
                }
                case SECONDARY -> {
                    float u = this.third[b] / (SECONDARIES[k] - 1.0f);
                    float f = this.fold[w];
                    float a = (10.0f * u - 7.0f) * (1.0f - f) + (20.0f + 4.0f * u) * f;
                    this.euler(-3.0f, 7.0f * side, side * (this.stroke[w] * 5.0f * Mth.sin(look.beat - 0.55f * k - 0.9f - 0.10f * this.third[b]) - a));
                }
                case HALO -> {
                    shown &= look.halo;
                    this.q.set(bone.qx(), bone.qy(), bone.qz(), bone.qw());
                }
                case RAYS -> this.euler(0.0f, 0.0f, 9.0f * t);
                case INNER -> this.euler(0.0f, 0.0f, -14.0f * t);
                case WHEEL -> {
                    float grown = k < 2 ? look.wheels : look.crown;
                    shown &= grown > 0.01f;
                    sx = sy = sz = grown;
                    float sway = k < 2 ? 1.0f : 0.3f;
                    at.add(0.0f, k < 2 ? 9.0f : -4.0f, k < 2 ? 0.0f : 11.0f);
                    this.euler(WHEELS[k][0] + sway * 7.0f * Mth.sin(t * 0.7f + k * 2.0f), 0.0f, WHEELS[k][1] + sway * 9.0f * Mth.cos(t * 0.6f + k * 1.7f));
                }
                case WHEEL_SPIN -> this.euler(0.0f, 0.0f, WHEELS[k][2] * t);
                case FLAMES -> {
                    shown &= look.crown > 0.01f;
                    sy = look.crown;
                    this.q.identity();
                }
                case FLAME -> {
                    sy = 0.85f + 0.35f * Mth.sin(t * 11.0f + k * 2.1f) * Mth.sin(t * 7.3f + k * 1.3f);
                    this.euler(9.0f + 5.0f * Mth.sin(t * 8.0f + k), 0.0f, 6.0f * Mth.sin(t * 9.0f + k * 1.9f));
                    this.q.rotateLocalY(20.0f * k * D);                                     // (die achtzehn Flammen stehen im Kreis)
                }
                case SPEAR -> {
                    shown &= look.spear > 0.02f;
                    sx = sy = sz = look.spear;
                    this.q.identity();
                }
                case SWORD -> {
                    shown &= look.sword > 0.02f;
                    sx = sy = sz = look.sword;
                    this.q.identity();
                }
                case LIGHT -> {
                    sx = sz = look.wider;
                    sy = look.longer;
                    this.q.identity();
                }
                case FIST, PALM -> {
                    shown &= look.open == (this.kinds[b] == Kind.PALM);
                    this.q.set(bone.qx(), bone.qy(), bone.qz(), bone.qw());
                }
                case ORB -> {
                    // (sie steht für sich: Sie dreht sich nicht mit dem Arm)
                    shown &= look.orb;
                    Vector3f hand = animator.place(this.palm);
                    Vector3f body = animator.place(this.chest);
                    at.set(Mth.lerp(aside, hand.x, body.x + 15.5f), Mth.lerp(aside, hand.y - 8.0f - 0.5f * Mth.sin(t * 2.2f), body.y - 12.5f - 0.7f * Mth.sin(t * 1.9f)),
                            Mth.lerp(aside, hand.z, body.z + 3.0f));
                    this.euler(0.0f, 24.0f * t, 0.0f);
                    this.shown[b] = shown;
                    this.turns[b].set(this.q);
                    this.shapes[b].set(this.turns[b]);
                    continue;
                }
                case BLINK -> {
                    // ab und zu schlägt es die Lider zu, jedes zu seiner Zeit
                    float time = Mth.frac(t * (0.13f + 0.011f * (k % 7)) + k * 0.381f);
                    sy = time < 0.045f ? 0.08f + 0.92f * Math.abs(time - 0.0225f) / 0.0225f : 1.0f;
                    this.q.set(bone.qx(), bone.qy(), bone.qz(), bone.qw());
                }
                case WATCH -> {
                    float time = Mth.frac(t * (0.11f + 0.013f * (k % 5)) + k * 0.271f);
                    sy = time < 0.05f ? 0.08f + 0.92f * Math.abs(time - 0.025f) / 0.025f : 1.0f;
                    // seine Achse zeigt zum Auge des Betrachters, oben bleibt oben
                    Vector3f to = this.v.set(look.watcher).sub(at).normalize();
                    Vector3f across = this.w.set(0.0f, 1.0f, 0.0f).cross(to);
                    if (across.lengthSquared() < 1.0e-4f) {
                        across.set(1.0f, 0.0f, 0.0f);
                    }
                    across.normalize();
                    float ux = to.y * across.z - to.z * across.y;
                    float uy = to.z * across.x - to.x * across.z;
                    float uz = to.x * across.y - to.y * across.x;
                    this.shown[b] = shown;
                    this.turns[b].set(across.x, across.y, across.z, ux, uy, uz, to.x, to.y, to.z);
                    this.shapes[b].set(this.turns[b]).scale(look.wheels, sy * look.wheels, look.wheels);
                    continue;
                }
                case HEART -> {
                    // es schlägt: zwei Schläge, eine Pause
                    float time = Mth.frac(t * 0.8f);
                    sx = sy = sz = 1.0f + 0.22f * Math.max(0.0f, 1.0f - Math.abs(time - 0.08f) / 0.08f) + 0.14f * Math.max(0.0f, 1.0f - Math.abs(time - 0.30f) / 0.09f);
                    this.q.rotationY(t * 0.6f);
                }
                case HEART_RAYS -> {
                    sx = sy = sz = 0.9f + 0.12f * Mth.sin(t * 2.3f);
                    this.q.rotationY(-t * 0.6f).rotateZ(t * 0.25f);
                }
                case TAIL -> {
                    float sway = t * 2.0f - k * 0.55f;
                    this.euler((k == 0 ? 4.0f : 7.0f) + 4.5f * Mth.sin(sway), 0.0f, 5.5f * Mth.sin(t * 1.3f - k * 0.5f));
                }
                case ORB_RING -> this.euler(20.0f + 8.0f * Mth.sin(t), -24.0f * t, 14.0f);
                case MOON -> this.euler(-14.0f, 50.0f + 46.0f * t, 0.0f);
                default -> this.q.set(bone.qx(), bone.qy(), bone.qz(), bone.qw());
            }
            this.shown[b] = shown;
            this.set(b, p, sx, sy, sz);
        }
    }

    /** Wie ein ModelPart (Grad): erst um x, dann um y, dann um z. */
    private void euler(float x, float y, float z) {
        this.q.rotationZYX(z * D, y * D, x * D);
    }
}
