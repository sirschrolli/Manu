package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Das naturgetreue Spinnen-Skelett (seit 1.0 Beta 2; Geometrie aus tools/entitygen/models/spider_rig.py) und seine Bewegungen.
 *
 * <p>Knochen: {@code body} (Kopfbrust) &gt; {@code head} (Augen) &gt; {@code right_fang}/{@code left_fang} (Kieferklauen),
 * {@code right_palp}/{@code left_palp} &gt; {@code *_palp_tip} (Taster); {@code body} &gt; {@code abdomen} (Hinterleib) &gt;
 * {@code spinnerets}; {@code body} &gt; {@code <seite>_<paar>_leg} (Schenkel) &gt; {@code _shin} (Schiene) &gt; {@code _foot} (Fuß).
 * Jedes Bein liegt in seiner eigenen -z-Richtung: um y dreht es nach vorn und hinten (der Schritt), um x hebt und beugt es sich.
 *
 * <p>Der Gang ist der echte Gang der Spinnen, ein Wechsel aus zwei Vierergruppen: links 1, rechts 2, links 3, rechts 4 heben sich
 * zusammen, während die anderen vier den Leib tragen – mit einer kleinen Welle von vorn nach hinten. Dazu ein leises Wippen des
 * Leibs, nachschwingender Hinterleib, tastende Taster, Atmen und hin und wieder ein zuckendes Bein. Die Drohgebärde hebt die
 * Vorderbeine hoch, der Biss schlägt die Klauen zu, im Sprung spreizen sich alle Beine, im Tod krümmen sie sich ein.
 */
public final class SpiderRig {
    public static final String[] PAIRS = {"front", "mid_front", "mid_back", "back"};

    public final ModelPart body;
    public final ModelPart head;
    public final ModelPart abdomen;
    public final @Nullable ModelPart spinnerets;
    public final ModelPart rightFang;
    public final ModelPart leftFang;
    public final @Nullable ModelPart rightPalp;
    public final @Nullable ModelPart leftPalp;
    public final @Nullable ModelPart rightPalpTip;
    public final @Nullable ModelPart leftPalpTip;
    /** 0..3 rechts von vorn nach hinten, 4..7 links. */
    public final ModelPart[] legs = new ModelPart[8];
    public final ModelPart[] shins = new ModelPart[8];
    public final ModelPart[] feet = new ModelPart[8];

    public SpiderRig(ModelPart root) {
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.abdomen = this.body.getChild("abdomen");
        this.spinnerets = this.abdomen.hasChild("spinnerets") ? this.abdomen.getChild("spinnerets") : null;
        this.rightFang = this.head.getChild("right_fang");
        this.leftFang = this.head.getChild("left_fang");
        this.rightPalp = this.head.hasChild("right_palp") ? this.head.getChild("right_palp") : null;
        this.leftPalp = this.head.hasChild("left_palp") ? this.head.getChild("left_palp") : null;
        this.rightPalpTip = this.rightPalp != null && this.rightPalp.hasChild("right_palp_tip") ? this.rightPalp.getChild("right_palp_tip") : null;
        this.leftPalpTip = this.leftPalp != null && this.leftPalp.hasChild("left_palp_tip") ? this.leftPalp.getChild("left_palp_tip") : null;
        for (int side = 0; side < 2; side++) {
            String s = side == 0 ? "right_" : "left_";
            for (int pair = 0; pair < 4; pair++) {
                int i = side * 4 + pair;
                this.legs[i] = this.body.getChild(s + PAIRS[pair] + "_leg");
                this.shins[i] = this.legs[i].getChild(s + PAIRS[pair] + "_shin");
                this.feet[i] = this.shins[i].getChild(s + PAIRS[pair] + "_foot");
            }
        }
    }

    private static boolean right(int i) {
        return i < 4;
    }

    /** Ein Bein nach vorn (+) oder hinten (-) schwenken (Bogenmaß). */
    public void swing(int i, float forward) {
        this.legs[i].yRot += right(i) ? -forward : forward;
    }

    /** Ein Bein heben (+) oder senken (-), Bogenmaß; das Knie beugt sich ein wenig mit. */
    public void raise(int i, float up) {
        this.legs[i].xRot -= up;
        this.shins[i].xRot += up * 0.35f;
    }

    /** Den Hinterleib heben (+) oder senken (-), Bogenmaß. */
    public void lift(float up) {
        this.abdomen.xRot += up;
    }

    /** Flach geduckt wie im Schlaf (0..1): der Leib tief, die Knie gesenkt, die Beine angezogen. */
    public void crouch(float k) {
        if (k <= 0.001f) {
            return;
        }
        this.body.y += 2.4f * k;
        for (int i = 0; i < 8; i++) {
            this.legs[i].xRot += 0.38f * k;
            this.shins[i].xRot -= 0.22f * k;
            this.swing(i, (i % 4 < 2 ? -0.12f : 0.12f) * k);
        }
    }

    /** An der Wand aufgerichtet (0..1), wenn der Renderer die Spinne nicht selbst dreht: der Leib um 90 Grad hoch. */
    public void wall(float k) {
        if (k <= 0.001f) {
            return;
        }
        this.climb(k);
        this.body.xRot -= Mth.HALF_PI * k;
        this.body.y -= 8.0f * k;
        this.body.z -= 8.0f * k;
    }

    /**
     * Der Gang: zwei Vierergruppen im Wechsel. pos und speed wie Minecrafts Lauf-Animation; cadence: Schritte je Laufweg;
     * stride: wie weit ein Bein schwingt; lift: wie hoch es sich hebt.
     */
    public void walk(float pos, float speed, float cadence, float stride, float lift) {
        if (speed <= 0.001f) {
            return;
        }
        float base = pos * cadence;
        for (int i = 0; i < 8; i++) {
            int pair = i % 4;
            int group = (pair + (right(i) ? 1 : 0)) % 2;
            float phase = base + group * Mth.PI - pair * 0.35f;
            float forward = -Mth.cos(phase);                     // Stemmen: von vorn nach hinten; Schwingen: zurück nach vorn
            float up = Math.max(0.0f, Mth.sin(phase));
            this.swing(i, forward * stride * speed);
            this.legs[i].xRot -= up * lift * speed;
            this.shins[i].xRot += up * lift * 0.55f * speed;
            this.feet[i].xRot += up * lift * 0.3f * speed;
        }
        this.body.y += Mth.sin(base * 2.0f) * 0.22f * speed;
        this.body.zRot += Mth.sin(base) * 0.025f * speed;
        this.abdomen.yRot += Mth.sin(base - 0.6f) * 0.05f * speed;
        this.abdomen.xRot += Mth.cos(base * 2.0f) * 0.025f * speed;
    }

    /** Ruhe: Taster tasten, der Hinterleib atmet, hin und wieder zuckt ein Bein oder putzt sich eine Klaue. calm 0..1. */
    public void idle(float age, int seed, float calm) {
        float s = seed % 97;
        if (this.rightPalp != null && this.leftPalp != null) {
            this.rightPalp.xRot += Mth.sin(age * 0.16f + s) * 0.14f;
            this.leftPalp.xRot += Mth.sin(age * 0.16f + s + 1.9f) * 0.14f;
            this.rightPalp.yRot += Mth.sin(age * 0.07f + s) * 0.06f;
            this.leftPalp.yRot -= Mth.sin(age * 0.07f + s + 0.8f) * 0.06f;
        }
        if (this.rightPalpTip != null && this.leftPalpTip != null) {
            this.rightPalpTip.xRot += Mth.sin(age * 0.2f + s + 0.5f) * 0.12f;
            this.leftPalpTip.xRot += Mth.sin(age * 0.2f + s + 2.4f) * 0.12f;
        }
        float breathe = Mth.sin(age * 0.09f + s) * 0.012f;
        this.abdomen.xScale = 1.0f + breathe;
        this.abdomen.yScale = 1.0f + breathe;
        this.rightFang.xRot += Mth.sin(age * 0.11f + s) * 0.03f;
        this.leftFang.xRot += Mth.sin(age * 0.11f + s + 0.4f) * 0.03f;
        if (calm <= 0.01f) {
            return;
        }
        // alle drei Sekunden zuckt ein Bein: kurz anheben und wieder absetzen
        int slot = Mth.floor((age + s * 7.0f) / 60.0f);
        float within = (age + s * 7.0f) - slot * 60.0f;
        if (within < 12.0f) {
            int leg = Math.floorMod(slot * 37 + seed, 8);
            float k = Mth.sin(within / 12.0f * Mth.PI) * calm;
            this.legs[leg].xRot -= 0.3f * k;
            this.shins[leg].xRot += 0.15f * k;
            this.swing(leg, 0.12f * k);
        }
    }

    /** Drohgebärde (0..1): die Vorderbeine hoch und gespreizt, der Vorderleib gehoben, die Klauen gespreizt. */
    public void threat(float k) {
        if (k <= 0.001f) {
            return;
        }
        for (int side = 0; side < 2; side++) {
            int front = side * 4;
            this.legs[front].xRot -= 1.0f * k;
            this.shins[front].xRot -= 0.5f * k;
            this.feet[front].xRot -= 0.3f * k;
            this.swing(front, 0.25f * k);
            this.legs[front + 1].xRot -= 0.35f * k;
            this.swing(front + 1, 0.1f * k);
        }
        this.body.xRot -= 0.22f * k;
        this.abdomen.xRot += 0.2f * k;
        this.rightFang.zRot -= 0.25f * k;
        this.leftFang.zRot += 0.25f * k;
    }

    /** Biss (0..1 über die Dauer des Hiebs): die Klauen auf, dann zustoßen; die Vorderbeine greifen. */
    public void bite(float a) {
        if (a <= 0.001f) {
            return;
        }
        float open = Mth.sin(Math.min(a / 0.4f, 1.0f) * Mth.HALF_PI);
        float strike = a > 0.4f ? Mth.sin((a - 0.4f) / 0.6f * Mth.PI) : 0.0f;
        this.rightFang.xRot += -0.55f * open + 0.7f * strike;
        this.leftFang.xRot += -0.55f * open + 0.7f * strike;
        this.rightFang.zRot -= 0.2f * open;
        this.leftFang.zRot += 0.2f * open;
        this.body.z -= 1.2f * strike;
        this.body.xRot += 0.1f * strike - 0.12f * open;
        for (int side = 0; side < 2; side++) {
            int front = side * 4;
            this.legs[front].xRot += -0.5f * open + 0.6f * strike;
            this.swing(front, 0.2f * open);
        }
    }

    /** Im Sprung (0..1): alle Beine gespreizt, die vorderen nach vorn, die hinteren nach hinten. */
    public void leap(float k) {
        if (k <= 0.001f) {
            return;
        }
        for (int i = 0; i < 8; i++) {
            int pair = i % 4;
            this.legs[i].xRot -= 0.35f * k;
            this.shins[i].xRot -= 0.45f * k;
            this.swing(i, (pair < 2 ? 0.3f : -0.3f) * k);
        }
    }

    /** An der Wand (0..1): die Beine flacher und weiter ausgreifend. */
    public void climb(float k) {
        if (k <= 0.001f) {
            return;
        }
        for (int i = 0; i < 8; i++) {
            this.legs[i].xRot += 0.25f * k;
            this.shins[i].xRot -= 0.35f * k;
        }
    }

    /** Im Tod (0..1): die Beine krümmen sich ein, unter den Leib. */
    public void curl(float k) {
        if (k <= 0.001f) {
            return;
        }
        for (int i = 0; i < 8; i++) {
            int pair = i % 4;
            this.legs[i].xRot += 1.0f * k;
            this.shins[i].xRot += 0.9f * k;
            this.feet[i].xRot += 0.8f * k;
            this.swing(i, (pair < 2 ? -0.25f : 0.25f) * k);
        }
        if (this.rightPalp != null && this.leftPalp != null) {
            this.rightPalp.xRot += 0.6f * k;
            this.leftPalp.xRot += 0.6f * k;
        }
    }
}
