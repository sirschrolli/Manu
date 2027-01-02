package io.github.sirschrolli.kingdomsatwar.client.model.creature;

import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.YetiRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Der Yeti (3.4.3): stapft schwer daher – kurze Schritte, der Leib wiegt sich, die langen Arme schwingen weit. Wen er sieht, den warnt
 * er: Er richtet sich auf, trommelt sich zweimal auf die Brust und reißt brüllend die Arme hoch. Zum Werfen bückt er sich, reißt einen
 * Brocken Eis aus dem Boden, stemmt ihn mit beiden Händen über den Kopf und schleudert ihn mit dem ganzen Leib nach vorn; ganz nah
 * holt er mit beiden Fäusten aus und schlägt zu.
 */
public class YetiModel extends EntityModel<YetiRenderState> {
    private final ModelPart hips;
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftLeg;
    private final ModelPart leftShin;
    private final ModelPart rightLeg;
    private final ModelPart rightShin;

    public YetiModel(ModelPart root) {
        super(root);
        this.hips = root.getChild("hips");
        this.body = this.hips.getChild("body");
        this.head = this.body.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.leftArm = this.body.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.rightArm = this.body.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.leftLeg = root.getChild("left_leg");
        this.leftShin = this.leftLeg.getChild("left_shin");
        this.rightLeg = root.getChild("right_leg");
        this.rightShin = this.rightLeg.getChild("right_shin");
    }

    @Override
    public void setupAnim(YetiRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float speed = Math.min(state.walkAnimationSpeed, 1.0f);
        float phase = state.walkAnimationPos * 0.55f;

        // der Blick (der Kopf sitzt tief, er dreht ihn nur halb so weit)
        this.head.yRot += Mth.clamp(state.yRot, -50.0f, 50.0f) * Anim.DEG * 0.6f;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.5f;

        // schwer stapfen: kurze Schritte, der Leib wiegt sich und hebt sich mit jedem Schritt, die langen Arme schwingen weit
        float swing = Mth.sin(phase) * 0.6f * speed;
        this.leftLeg.xRot -= swing;
        this.rightLeg.xRot += swing;
        this.leftShin.xRot += Math.max(0.0f, Mth.sin(phase - 1.3f)) * 0.55f * speed;
        this.rightShin.xRot += Math.max(0.0f, -Mth.sin(phase - 1.3f)) * 0.55f * speed;
        this.hips.y -= Math.abs(Mth.cos(phase)) * 0.9f * speed;
        this.hips.zRot += Mth.sin(phase) * 0.05f * speed;
        this.body.zRot += Mth.sin(phase) * 0.06f * speed;
        this.body.yRot += Mth.sin(phase) * 0.08f * speed;
        this.leftArm.xRot += swing * 1.1f;
        this.rightArm.xRot -= swing * 1.1f;
        this.leftForearm.xRot -= Math.max(0.0f, swing) * 0.4f;
        this.rightForearm.xRot -= Math.max(0.0f, -swing) * 0.4f;
        // atmen: die Brust hebt sich, die Arme pendeln leise
        float breath = Mth.sin(t * 0.08f);
        this.body.xRot += breath * 0.025f;
        this.head.xRot -= breath * 0.02f;
        this.leftArm.zRot -= (breath * 0.03f + 0.02f) * (1.0f - speed);
        this.rightArm.zRot += (breath * 0.03f + 0.02f) * (1.0f - speed);
        this.jaw.xRot += (Mth.sin(t * 0.05f) * 0.5f + 0.5f) * 0.06f;

        this.roar(state, t);
        this.grab(state, t);
        this.slam(state, t);
    }

    /** Brüllen: aufrichten, zweimal auf die Brust trommeln, dann brüllend die Arme hochreißen (das Maul weit auf). */
    private void roar(YetiRenderState state, float t) {
        float r = Anim.seconds(state.roar, t);
        if (r < 0.0f || r >= 2.2f) {
            return;
        }
        float up = Anim.bump(r, 0.25f, 1.85f, 2.2f);
        this.body.xRot -= 0.55f * up;
        this.head.xRot += 0.45f * up;               // der Blick bleibt beim Aufrichten nach vorn
        // erst trommeln (bis 0,8 s): die Ellbogen nach außen, die Unterarme quer vor der Brust – abwechselnd schlagen die Fäuste zu
        float beat = Anim.bump(r, 0.15f, 0.7f, 0.85f);
        if (beat > 0.0f) {
            float left = Math.max(0.0f, Mth.sin(r * 15.0f));
            float right = Math.max(0.0f, -Mth.sin(r * 15.0f));
            this.leftArm.xRot = Mth.lerp(beat, this.leftArm.xRot, -1.3f - 0.35f * left);
            this.rightArm.xRot = Mth.lerp(beat, this.rightArm.xRot, -1.3f - 0.35f * right);
            this.leftArm.yRot = Mth.lerp(beat, this.leftArm.yRot, 1.05f);
            this.rightArm.yRot = Mth.lerp(beat, this.rightArm.yRot, -1.05f);
            this.leftArm.zRot = Mth.lerp(beat, this.leftArm.zRot, -0.37f);
            this.rightArm.zRot = Mth.lerp(beat, this.rightArm.zRot, 0.37f);
            this.leftForearm.xRot = Mth.lerp(beat, this.leftForearm.xRot, -1.5f + 0.25f * left);
            this.rightForearm.xRot = Mth.lerp(beat, this.rightForearm.xRot, -1.5f + 0.25f * right);
        }
        // dann brüllen (ab 0,7 s): die Arme hoch und weit auseinander, der Kopf in den Nacken, das Maul auf
        float howl = Anim.bump(r - 0.7f, 0.25f, 1.1f, 1.5f);
        if (howl > 0.0f) {
            float shake = Mth.sin(t * 2.1f) * 0.05f;
            this.leftArm.xRot = Mth.lerp(howl, this.leftArm.xRot, -2.95f + shake);
            this.rightArm.xRot = Mth.lerp(howl, this.rightArm.xRot, -2.95f - shake);
            this.leftArm.zRot = Mth.lerp(howl, this.leftArm.zRot, 0.45f);
            this.rightArm.zRot = Mth.lerp(howl, this.rightArm.zRot, -0.45f);
            this.leftForearm.xRot = Mth.lerp(howl, this.leftForearm.xRot, -0.5f);
            this.rightForearm.xRot = Mth.lerp(howl, this.rightForearm.xRot, -0.5f);
            this.head.xRot -= 0.35f * howl;
            this.jaw.xRot += 0.75f * howl;
        }
    }

    /**
     * Der Wurf: bücken und mit beiden Händen in den Boden greifen (bis der Brocken heraus ist), aufrichten und ihn über den Kopf stemmen
     * (solange er ihn hält), dann mit dem ganzen Leib nach vorn schleudern.
     */
    private void grab(YetiRenderState state, float t) {
        float g = Anim.seconds(state.grab, t);
        if (g >= 0.0f && g < 0.75f) {
            float bow = Anim.bump(g, 0.25f, 0.4f, 0.75f);
            this.body.xRot += 0.5f * bow;
            this.head.xRot += 0.15f * bow;
            this.leftArm.xRot += 0.2f * bow;
            this.rightArm.xRot += 0.2f * bow;
            this.leftForearm.xRot += 0.25f * bow;
            this.rightForearm.xRot += 0.25f * bow;
            this.leftArm.zRot += 0.15f * bow;
            this.rightArm.zRot -= 0.15f * bow;
        }
        // über dem Kopf: die Hände greifen den Brocken von beiden Seiten, die Ellbogen nach außen
        float hold = state.holding;
        if (hold > 0.0f) {
            this.body.xRot -= 0.32f * hold;
            this.head.xRot += 0.18f * hold;
            this.leftArm.xRot = Mth.lerp(hold, this.leftArm.xRot, -3.05f);
            this.rightArm.xRot = Mth.lerp(hold, this.rightArm.xRot, -3.05f);
            this.leftArm.zRot = Mth.lerp(hold, this.leftArm.zRot, -0.3f);
            this.rightArm.zRot = Mth.lerp(hold, this.rightArm.zRot, 0.3f);
            this.leftForearm.xRot = Mth.lerp(hold, this.leftForearm.xRot, -0.75f);
            this.rightForearm.xRot = Mth.lerp(hold, this.rightForearm.xRot, -0.75f);
            this.jaw.xRot += 0.2f * hold;
        }
        // der Wurf: der ganze Leib geht mit nach vorn (die Arme schwingen von selbst herab, wenn der Brocken fort ist)
        float h = Anim.seconds(state.hurl, t);
        if (h >= 0.0f && h < 0.7f) {
            float lunge = Anim.bump(h, 0.12f, 0.22f, 0.7f);
            this.body.xRot += 0.3f * lunge;
            this.head.xRot -= 0.2f * lunge;
            this.jaw.xRot += 0.35f * lunge;
        }
    }

    /** Der Schlag: beide Fäuste hoch über den Kopf – und mit dem ganzen Gewicht herab. */
    private void slam(YetiRenderState state, float t) {
        float s = Anim.seconds(state.slam, t);
        if (s < 0.0f || s >= 0.75f) {
            return;
        }
        float raise = Anim.bump(s, 0.18f, 0.22f, 0.32f);
        float smash = Anim.bump(s - 0.22f, 0.08f, 0.2f, 0.53f);
        this.body.xRot += -0.3f * raise + 0.45f * smash;
        this.leftArm.xRot = Mth.lerp(raise, this.leftArm.xRot, -3.1f);
        this.rightArm.xRot = Mth.lerp(raise, this.rightArm.xRot, -3.1f);
        this.leftArm.xRot = Mth.lerp(smash, this.leftArm.xRot, -1.35f);
        this.rightArm.xRot = Mth.lerp(smash, this.rightArm.xRot, -1.35f);
        this.leftArm.zRot = Mth.lerp(Math.max(raise, smash), this.leftArm.zRot, 0.18f);
        this.rightArm.zRot = Mth.lerp(Math.max(raise, smash), this.rightArm.zRot, -0.18f);
        this.leftForearm.xRot -= 0.4f * raise;
        this.rightForearm.xRot -= 0.4f * raise;
        this.jaw.xRot += 0.4f * Math.max(raise, smash);
    }
}
