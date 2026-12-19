package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Hammerknecht: stapft gebeugt voran, den Hammer geschultert, die Ketten an den Schellen schwingen, die Schürze schlägt. Beim Hieb
 * hebt er den Hammer von der Schulter und schlägt ihn schräg vor sich nieder; beim Rüstungsbrecher reißt er ihn mit beiden Armen hoch
 * über den Kopf und lässt ihn auf den Boden krachen.
 */
public class HammerThrallModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart rightChain;
    private final ModelPart leftChain;
    private final ModelPart hammer;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart apron;

    public HammerThrallModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.chest = this.body.getChild("chest");
        this.head = this.chest.getChild("head");
        this.rightArm = this.chest.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.leftArm = this.chest.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.rightChain = this.rightForearm.getChild("right_chain");
        this.leftChain = this.leftForearm.getChild("left_chain");
        this.hammer = this.rightForearm.getChild("hammer");
        this.rightLeg = this.body.getChild("right_leg");
        this.leftLeg = this.body.getChild("left_leg");
        this.apron = this.body.getChild("apron");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);

        float step = Mth.cos(pos * 0.55f);
        this.rightLeg.xRot += step * 0.85f * speed;
        this.leftLeg.xRot -= step * 0.85f * speed;
        this.leftArm.xRot += step * 0.45f * speed;
        this.rightArm.xRot -= step * 0.12f * speed;
        this.chest.zRot += Mth.sin(pos * 0.55f) * 0.06f * speed;
        this.body.y += Math.abs(Mth.sin(pos * 0.55f)) * 0.9f * speed;
        this.chest.xRot += Mth.sin(t * 0.06f) * 0.03f;
        this.head.yRot += Mth.clamp(state.yRot, -45.0f, 45.0f) * Anim.DEG * 0.8f;
        this.head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Anim.DEG * 0.7f;
        this.apron.xRot += -Math.abs(step) * 0.3f * speed - 0.05f * speed;
        this.rightChain.zRot += Mth.sin(t * 0.13f) * 0.15f + step * 0.2f * speed;
        this.leftChain.zRot += Mth.sin(t * 0.13f + 1.2f) * 0.15f - step * 0.2f * speed;
        this.hammer.xRot += -Math.abs(step) * 0.1f * speed;

        // ------------------------------------------------------------ Hieb: von der Schulter gehoben, schräg vor sich nieder
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.7f) {
            float back = Anim.bump(a, 0.22f, 0.28f, 0.36f);
            float swing = Anim.bump(a - 0.26f, 0.08f, 0.2f, 0.44f);
            this.rightArm.xRot += -0.7f * back - 0.87f * swing;
            this.rightForearm.xRot += 0.35f * back + 2.27f * swing;
            this.hammer.xRot += 1.4f * swing;
            this.chest.xRot += -0.14f * back + 0.3f * swing;
            this.chest.yRot += 0.2f * back - 0.25f * swing;
        }

        // ------------------------------------------------------------ Rüstungsbrecher: mit beiden Armen hoch über den Kopf, dann herab
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 1.8f) {
            float lift = Anim.bump(b, 0.8f, 1.05f, 1.15f);
            float crash = Anim.bump(b - 1.08f, 0.07f, 0.4f, 0.7f);
            this.rightArm.xRot += -2.04f * lift - 1.24f * crash;
            this.rightForearm.xRot += 1.4f * lift + 2.44f * crash;
            this.hammer.xRot += 0.7f * lift + 1.57f * crash;
            this.leftArm.xRot += -2.6f * lift - 1.0f * crash;
            this.leftArm.zRot += -0.5f * lift;
            this.chest.xRot += -0.4f * lift + 0.55f * crash;
            this.body.y += 1.2f * crash;
            this.head.xRot += -0.3f * lift + 0.2f * crash;
        }
    }
}
