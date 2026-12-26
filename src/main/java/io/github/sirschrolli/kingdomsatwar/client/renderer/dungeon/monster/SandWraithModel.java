package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Sandgeist: Der Wirbel unter ihm dreht sich unablässig (die Ringe gegeneinander), der Leib schwankt darüber, die losen Binden und die
 * Zipfel des Kopftuchs wehen. Beim Krallenhieb holt er mit beiden Armen aus; für den Sandstoß breitet er die Arme und stößt sie nach vorn;
 * beim Zerrinnen sinkt er in sich zusammen und dreht sich rasend.
 */
public class SandWraithModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightLappet;
    private final ModelPart leftLappet;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart rightStrip;
    private final ModelPart leftStrip;
    private final ModelPart wrap;
    private final ModelPart vortex;
    private final ModelPart vortexMid;
    private final ModelPart vortexTip;

    public SandWraithModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.rightLappet = this.head.getChild("right_lappet");
        this.leftLappet = this.head.getChild("left_lappet");
        this.rightArm = this.body.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.leftArm = this.body.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.rightStrip = this.rightArm.getChild("right_strip");
        this.leftStrip = this.leftArm.getChild("left_strip");
        this.wrap = this.body.getChild("wrap");
        this.vortex = this.body.getChild("vortex");
        this.vortexMid = this.vortex.getChild("vortex_mid");
        this.vortexTip = this.vortexMid.getChild("vortex_tip");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);

        // ------------------------------------------------------------ Zerrinnen: in sich zusammensinken, rasend drehen
        float c = Anim.seconds(state.skills[1], t);
        float sink = 0.0f;
        if (c >= 0.0f && c < 0.9f) {
            sink = Anim.bump(c, 0.4f, 0.55f, 0.85f);
        }

        // der Wirbel dreht sich (die Ringe gegeneinander), der Leib schwankt darüber
        this.vortex.yRot += t * 0.35f + 8.0f * sink;
        this.vortexMid.yRot -= t * 0.6f + 11.0f * sink;
        this.vortexTip.yRot += t * 0.9f + 15.0f * sink;
        this.vortex.xRot += Mth.sin(t * 0.09f) * 0.05f;
        this.body.y += Mth.sin(t * 0.08f) * 0.5f + 6.0f * sink;
        this.body.zRot += Mth.sin(t * 0.06f) * 0.04f;
        this.body.xRot += 0.15f * speed;
        // (der Wirbel gleicht das Neigen des Leibs aus, damit er senkrecht bleibt)
        this.vortex.xRot -= 0.15f * speed;
        this.head.yRot += Mth.clamp(state.yRot, -50.0f, 50.0f) * Anim.DEG;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.7f;
        this.rightLappet.zRot += Mth.sin(t * 0.11f) * 0.05f;
        this.leftLappet.zRot -= Mth.sin(t * 0.12f + 0.8f) * 0.05f;
        this.rightArm.xRot += Mth.sin(t * 0.07f) * 0.08f;
        this.leftArm.xRot += Mth.sin(t * 0.07f + 1.4f) * 0.08f;
        this.rightStrip.xRot += Mth.sin(t * 0.23f) * 0.3f + speed * 0.4f;
        this.leftStrip.xRot += Mth.sin(t * 0.21f + 0.9f) * 0.3f + speed * 0.4f;
        this.wrap.xRot += Mth.sin(t * 0.17f) * 0.2f + speed * 0.5f;

        // ------------------------------------------------------------ Krallenhieb: beide Arme hoch und herab
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.6f) {
            float raise = Anim.bump(a, 0.12f, 0.18f, 0.26f);
            float rake = Anim.bump(a - 0.18f, 0.06f, 0.14f, 0.36f);
            this.rightArm.xRot += -1.6f * raise + 1.2f * rake;
            this.leftArm.xRot += -1.6f * raise + 1.2f * rake;
            this.rightForearm.xRot += -0.5f * raise;
            this.leftForearm.xRot += -0.5f * raise;
            this.body.xRot += -0.15f * raise + 0.25f * rake;
        }

        // ------------------------------------------------------------ Sandstoß: Arme breit, dann nach vorn gestoßen
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 1.2f) {
            float spread = Anim.bump(b, 0.3f, 0.5f, 0.75f);
            float push = Anim.bump(b - 0.65f, 0.08f, 0.25f, 0.5f);
            this.rightArm.zRot += 1.1f * spread;
            this.leftArm.zRot -= 1.1f * spread;
            this.rightArm.xRot += -0.4f * spread - 1.0f * push;
            this.leftArm.xRot += -0.4f * spread - 1.0f * push;
            this.rightArm.yRot += 0.6f * push;
            this.leftArm.yRot -= 0.6f * push;
            this.body.xRot += -0.2f * spread + 0.3f * push;
            this.head.xRot += -0.3f * spread + 0.2f * push;
        }
    }
}
