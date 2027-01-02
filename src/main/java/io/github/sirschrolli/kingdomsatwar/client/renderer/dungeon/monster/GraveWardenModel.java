package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Grabwächter: schwere, langsame Schritte, die Rüstung schwankt, Umhang und Waffenrock schwingen nach. Beim Hieb holt er den
 * Streitkolben hoch über den Kopf und schmettert ihn herab; beim Schildstoß zieht er den Grabstein zurück und rammt ihn vor; beim
 * Grabesruf reißt er Kolben und Grabstein hoch und stampft sie auf den Boden.
 */
public class GraveWardenModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart shield;
    private final ModelPart tabard;
    private final ModelPart tabardBack;
    private final ModelPart cape;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public GraveWardenModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.chest = this.body.getChild("chest");
        this.head = this.chest.getChild("head");
        this.rightArm = this.chest.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.leftArm = this.chest.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.shield = this.leftForearm.getChild("shield");
        this.tabard = this.body.getChild("tabard");
        this.tabardBack = this.body.getChild("tabard_back");
        this.cape = this.chest.getChild("cape");
        this.rightLeg = this.body.getChild("right_leg");
        this.leftLeg = this.body.getChild("left_leg");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);

        // ------------------------------------------------------------ schwere Schritte
        float step = Mth.cos(pos * 0.55f);
        this.rightLeg.xRot += step * 0.9f * speed;
        this.leftLeg.xRot -= step * 0.9f * speed;
        this.rightArm.xRot -= step * 0.25f * speed;
        this.leftArm.xRot += step * 0.3f * speed;
        this.body.y += Math.abs(Mth.sin(pos * 0.55f)) * 0.9f * speed;
        this.chest.zRot += Mth.sin(pos * 0.55f) * 0.05f * speed;
        this.chest.xRot += Mth.sin(t * 0.05f) * 0.02f + 0.06f * speed;
        this.head.yRot += Mth.clamp(state.yRot, -50.0f, 50.0f) * Anim.DEG * 0.9f;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.8f;
        this.cape.xRot += 0.06f + 0.45f * speed + Mth.sin(t * 0.07f) * 0.03f;
        this.cape.zRot += Mth.sin(t * 0.05f) * 0.02f;
        this.tabard.xRot += -Math.max(0.0f, step) * 0.45f * speed - Math.max(0.0f, -step) * 0.45f * speed;
        this.tabardBack.xRot += Math.abs(step) * 0.35f * speed;

        // ------------------------------------------------------------ Hieb: der Kolben hoch über den Kopf, dann herab
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.6f) {
            float raise = Anim.bump(a, 0.18f, 0.22f, 0.32f);
            float strike = Anim.bump(a - 0.2f, 0.07f, 0.16f, 0.4f);
            this.rightArm.xRot += -2.7f * raise - 0.9f * strike;
            this.rightArm.zRot += 0.25f * raise;
            this.rightForearm.xRot += -0.4f * raise + 0.3f * strike;
            this.chest.xRot += -0.12f * raise + 0.22f * strike;
            this.chest.yRot += 0.15f * raise - 0.2f * strike;
        }

        // ------------------------------------------------------------ Schildstoß: zurück, dann vor
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 1.0f) {
            float pull = Anim.bump(b, 0.3f, 0.42f, 0.5f);
            float thrust = Anim.bump(b - 0.45f, 0.06f, 0.22f, 0.5f);
            this.leftArm.xRot += 0.45f * pull - 1.35f * thrust;
            this.leftArm.zRot += 0.25f * thrust;
            this.leftForearm.xRot += 0.3f * pull - 0.25f * thrust;
            this.shield.yRot += 0.5f * thrust;
            this.chest.yRot += 0.25f * pull - 0.35f * thrust;
            this.body.z += -1.2f * thrust;
            this.rightLeg.xRot += 0.35f * thrust;
            this.leftLeg.xRot += -0.45f * thrust;
        }

        // ------------------------------------------------------------ Grabesruf: beides hoch – und aufgestampft
        float c = Anim.seconds(state.skills[1], t);
        if (c >= 0.0f && c < 1.6f) {
            float lift = Anim.bump(c, 0.6f, 0.82f, 0.95f);
            float slam = Anim.bump(c - 0.85f, 0.06f, 0.35f, 0.7f);
            this.rightArm.xRot += -2.5f * lift - 0.5f * slam;
            this.leftArm.xRot += -2.2f * lift - 0.6f * slam;
            this.leftArm.zRot += -0.2f * lift;
            this.chest.xRot += -0.25f * lift + 0.35f * slam;
            this.body.y += 1.4f * slam;
            this.rightLeg.xRot += -0.6f * lift + 0.2f * slam;
            this.head.xRot += -0.3f * lift + 0.2f * slam;
        }
    }
}
