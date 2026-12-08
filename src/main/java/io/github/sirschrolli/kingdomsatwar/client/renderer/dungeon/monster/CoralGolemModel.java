package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Korallengolem: schwankt gebeugt voran, die langen Arme schleifen fast am Boden. Beim Hieb schwingt eine Faust von unten herauf;
 * für den Korallenhagel reckt er den Buckel und breitet die Arme aus (die Splitter brechen aus dem Riff); bei der Flutwelle reißt er
 * beide Fäuste hoch und schmettert sie auf den Boden.
 */
public class CoralGolemModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public CoralGolemModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.chest = this.body.getChild("chest");
        this.head = this.chest.getChild("head");
        this.rightArm = this.chest.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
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

        float step = Mth.cos(pos * 0.5f);
        this.rightLeg.xRot += step * 0.75f * speed;
        this.leftLeg.xRot -= step * 0.75f * speed;
        this.rightArm.xRot -= step * 0.45f * speed;
        this.leftArm.xRot += step * 0.45f * speed;
        this.chest.zRot += Mth.sin(pos * 0.5f) * 0.08f * speed;
        this.body.y += Math.abs(Mth.sin(pos * 0.5f)) * 0.9f * speed;
        this.chest.xRot += Mth.sin(t * 0.045f) * 0.025f;
        this.rightArm.zRot += Mth.sin(t * 0.05f) * 0.03f;
        this.leftArm.zRot -= Mth.sin(t * 0.05f + 0.6f) * 0.03f;
        this.head.yRot += Mth.clamp(state.yRot, -40.0f, 40.0f) * Anim.DEG * 0.8f;
        this.head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Anim.DEG * 0.7f;

        // ------------------------------------------------------------ Hieb: eine Faust von unten herauf
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.75f) {
            float back = Anim.bump(a, 0.22f, 0.28f, 0.36f);
            float swing = Anim.bump(a - 0.26f, 0.08f, 0.2f, 0.45f);
            this.leftArm.xRot += 0.8f * back - 1.7f * swing;
            this.leftArm.zRot += 0.2f * back - 0.2f * swing;
            this.chest.yRot += -0.3f * back + 0.4f * swing;
        }

        // ------------------------------------------------------------ Korallenhagel: Buckel gereckt, Arme aus
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 1.3f) {
            float hunch = Anim.bump(b, 0.55f, 0.68f, 0.75f);
            float burst = Anim.bump(b - 0.7f, 0.05f, 0.2f, 0.5f);
            this.chest.xRot += 0.35f * hunch - 0.3f * burst;
            this.rightArm.zRot += 0.25f * hunch + 0.8f * burst;
            this.leftArm.zRot += -0.25f * hunch - 0.8f * burst;
            this.rightArm.xRot += 0.2f * hunch - 0.5f * burst;
            this.leftArm.xRot += 0.2f * hunch - 0.5f * burst;
            this.head.xRot += 0.3f * hunch - 0.4f * burst;
            this.body.y += 1.0f * hunch;
        }

        // ------------------------------------------------------------ Flutwelle: beide Fäuste hoch, dann herab
        float c = Anim.seconds(state.skills[1], t);
        if (c >= 0.0f && c < 1.7f) {
            float lift = Anim.bump(c, 0.65f, 0.85f, 0.95f);
            float smash = Anim.bump(c - 0.88f, 0.07f, 0.45f, 0.75f);
            this.rightArm.xRot += -2.9f * lift - 1.0f * smash;
            this.leftArm.xRot += -2.9f * lift - 1.0f * smash;
            this.rightForearm.xRot += -0.4f * lift;
            this.leftForearm.xRot += -0.4f * lift;
            this.chest.xRot += -0.35f * lift + 0.6f * smash;
            this.body.y += 2.0f * smash;
            this.head.xRot += -0.2f * lift + 0.3f * smash;
        }
    }
}
