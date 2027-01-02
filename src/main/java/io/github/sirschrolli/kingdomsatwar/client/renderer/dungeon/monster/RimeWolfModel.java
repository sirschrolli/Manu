package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Raureifwolf: trabt mit gegengleichen Beinen, der Schwanz wedelt, die Ohren zucken. Beim Biss reißt er das Maul auf und schnappt;
 * beim Heulen hebt er den Kopf und setzt sich halb zurück; beim Ansprung duckt er sich und schnellt mit gestreckten Beinen vor.
 */
public class RimeWolfModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart rightEar;
    private final ModelPart leftEar;
    private final ModelPart rightFrontLeg;
    private final ModelPart leftFrontLeg;
    private final ModelPart rightBackLeg;
    private final ModelPart leftBackLeg;
    private final ModelPart tail;
    private final ModelPart tailTip;

    public RimeWolfModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.rightEar = this.head.getChild("right_ear");
        this.leftEar = this.head.getChild("left_ear");
        this.rightFrontLeg = this.body.getChild("right_front_leg");
        this.leftFrontLeg = this.body.getChild("left_front_leg");
        this.rightBackLeg = this.body.getChild("right_back_leg");
        this.leftBackLeg = this.body.getChild("left_back_leg");
        this.tail = this.body.getChild("tail");
        this.tailTip = this.tail.getChild("tail_tip");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);

        this.rightFrontLeg.xRot += Anim.leg(pos, speed, 0.0f, 1.1f);
        this.leftBackLeg.xRot += Anim.leg(pos, speed, 0.0f, 1.1f);
        this.leftFrontLeg.xRot += Anim.leg(pos, speed, Mth.PI, 1.1f);
        this.rightBackLeg.xRot += Anim.leg(pos, speed, Mth.PI, 1.1f);
        this.body.y += Math.abs(Mth.sin(pos * 0.6662f)) * -0.8f * speed;
        this.head.yRot += Mth.clamp(state.yRot, -50.0f, 50.0f) * Anim.DEG;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG;
        this.tail.yRot += Mth.sin(t * 0.25f) * 0.25f * (0.4f + speed * 0.6f);
        this.tail.xRot += -0.3f * speed;
        this.tailTip.yRot += Mth.sin(t * 0.25f - 0.8f) * 0.2f;
        this.rightEar.zRot += Math.max(0.0f, Mth.sin(t * 0.09f) - 0.92f) * 3.0f;
        this.leftEar.zRot -= Math.max(0.0f, Mth.sin(t * 0.09f + 2.0f) - 0.92f) * 3.0f;
        this.jaw.xRot += 0.08f + speed * 0.12f;

        // ------------------------------------------------------------ Biss
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.45f) {
            float open = Anim.bump(a, 0.1f, 0.13f, 0.2f);
            float snap = Anim.bump(a - 0.14f, 0.04f, 0.1f, 0.28f);
            this.jaw.xRot += 0.7f * open - 0.1f * snap;
            this.head.xRot += -0.2f * open + 0.25f * snap;
            this.head.z += -1.5f * snap;
            this.body.xRot += 0.08f * snap;
        }

        // ------------------------------------------------------------ Heulen: Kopf in den Nacken, halb zurückgesetzt
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 2.0f) {
            float howl = Anim.bump(b, 0.35f, 1.5f, 1.9f);
            this.head.xRot += -1.0f * howl;
            this.jaw.xRot += 0.55f * howl * (0.8f + Mth.sin(t * 0.6f) * 0.2f);
            this.body.xRot += -0.3f * howl;
            this.rightBackLeg.xRot += 0.5f * howl;
            this.leftBackLeg.xRot += 0.5f * howl;
            this.rightFrontLeg.xRot += 0.3f * howl;
            this.leftFrontLeg.xRot += 0.3f * howl;
            this.body.y += 1.2f * howl;
            this.tail.xRot += 0.4f * howl;
        }

        // ------------------------------------------------------------ Ansprung: ducken, dann gestreckt vor
        float c = Anim.seconds(state.skills[1], t);
        if (c >= 0.0f && c < 1.3f) {
            float crouch = Anim.bump(c, 0.3f, 0.36f, 0.42f);
            float leap = Anim.bump(c - 0.38f, 0.06f, 0.4f, 0.7f);
            this.body.y += 2.0f * crouch;
            this.body.xRot += 0.15f * crouch - 0.25f * leap;
            this.rightFrontLeg.xRot += 0.6f * crouch - 1.3f * leap;
            this.leftFrontLeg.xRot += 0.6f * crouch - 1.3f * leap;
            this.rightBackLeg.xRot += -0.4f * crouch + 1.1f * leap;
            this.leftBackLeg.xRot += -0.4f * crouch + 1.1f * leap;
            this.jaw.xRot += 0.6f * leap;
            this.tail.xRot += -0.5f * leap;
        }
    }
}
