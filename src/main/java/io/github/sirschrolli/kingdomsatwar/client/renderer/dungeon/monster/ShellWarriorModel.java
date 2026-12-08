package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Muschelkrieger: geht aufrecht, der Flossenkamm und die Kiemenflossen zittern. Beim Stoß fällt der Dreizack nach vorn und wird
 * gestoßen (beim Sturmstoß mit einem Ausfallschritt); hinter dem Muschelschild duckt er sich (Zustand der Art); für den Korallenspeer
 * holt er über die Schulter aus und wirft.
 */
public class ShellWarriorModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart crest;
    private final ModelPart rightGill;
    private final ModelPart leftGill;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart trident;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public ShellWarriorModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.chest = this.body.getChild("chest");
        this.head = this.chest.getChild("head");
        this.crest = this.head.getChild("crest");
        this.rightGill = this.head.getChild("right_gill");
        this.leftGill = this.head.getChild("left_gill");
        this.rightArm = this.chest.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.trident = this.rightForearm.getChild("trident");
        this.leftArm = this.chest.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.rightLeg = this.body.getChild("right_leg");
        this.leftLeg = this.body.getChild("left_leg");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);

        float step = Mth.cos(pos * 0.6662f);
        this.rightLeg.xRot += step * 0.9f * speed;
        this.leftLeg.xRot -= step * 0.9f * speed;
        this.rightArm.xRot -= step * 0.2f * speed;
        this.leftArm.xRot += step * 0.25f * speed;
        this.chest.yRot += Mth.sin(pos * 0.6662f) * 0.08f * speed;
        this.body.y += Math.abs(Mth.sin(pos * 0.6662f)) * -0.5f * speed;
        this.head.yRot += Mth.clamp(state.yRot, -50.0f, 50.0f) * Anim.DEG;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.8f;
        this.crest.xRot += Mth.sin(t * 0.15f) * 0.06f + speed * 0.15f;
        this.rightGill.yRot += Mth.sin(t * 0.3f) * 0.15f;
        this.leftGill.yRot -= Mth.sin(t * 0.3f) * 0.15f;

        // ------------------------------------------------------------ Stoß: der Dreizack fällt nach vorn und wird gestoßen
        this.thrust(Anim.seconds(state.attack, t), 1.0f);
        // ------------------------------------------------------------ Sturmstoß: dasselbe mit Ausfallschritt
        float b = Anim.seconds(state.skills[0], t);
        this.thrust(b, 1.15f);
        if (b >= 0.0f && b < 0.9f) {
            float lunge = Anim.bump(b - 0.3f, 0.1f, 0.3f, 0.6f);
            this.rightLeg.xRot += -0.7f * lunge;
            this.leftLeg.xRot += 0.5f * lunge;
            this.body.y += 1.2f * lunge;
            this.chest.xRot += 0.2f * lunge;
        }

        // ------------------------------------------------------------ hinter dem Muschelschild
        float guard = state.flagBlend;
        if (guard > 0.001f) {
            this.leftArm.xRot += -0.75f * guard;
            this.leftArm.yRot += 0.55f * guard;
            this.leftForearm.xRot += -0.35f * guard;
            this.chest.xRot += 0.15f * guard;
            this.head.xRot += 0.25f * guard;
            this.body.y += 1.0f * guard;
            this.rightLeg.xRot += 0.3f * guard;
            this.leftLeg.xRot += -0.3f * guard;
        }

        // ------------------------------------------------------------ Korallenspeer: über die Schulter ausholen und werfen
        float c = Anim.seconds(state.skills[2], t);
        if (c >= 0.0f && c < 1.1f) {
            float wind = Anim.bump(c, 0.55f, 0.65f, 0.72f);
            float hurl = Anim.bump(c - 0.68f, 0.06f, 0.15f, 0.4f);
            this.rightArm.xRot += -2.5f * wind - 1.0f * hurl;
            this.rightArm.zRot += 0.3f * wind;
            this.rightForearm.xRot += -0.4f * wind + 0.5f * hurl;
            this.trident.xRot += 1.2f * wind + 0.4f * hurl;
            this.chest.yRot += 0.45f * wind - 0.5f * hurl;
            this.leftArm.xRot += -0.6f * wind;
        }
    }

    private void thrust(float a, float k) {
        if (a < 0.0f || a >= 0.7f) {
            return;
        }
        float back = Anim.bump(a, 0.15f, 0.22f, 0.28f);
        float stab = Anim.bump(a - 0.24f, 0.06f, 0.16f, 0.42f);
        this.rightArm.xRot += 0.35f * back * k - 1.25f * stab * k;
        this.rightForearm.xRot += 0.2f * back + 0.55f * stab * k;
        // (der Dreizack kippt dabei ganz nach vorn: waagrecht, die Spitze voran)
        this.trident.xRot += 1.1f * back + 2.2f * stab;
        this.chest.yRot += 0.25f * back - 0.35f * stab * k;
        this.chest.xRot += 0.1f * stab * k;
    }
}
