package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Schreitpilz (3.3.5): stapft steifbeinig, der schwere Hut nickt bei jedem Schritt nach, die Wurzelarme schlenkern. Beim Hieb holt der
 * rechte Wurzelarm weit aus und peitscht herab; beim Hutschlag lehnt er sich zurück und schmettert dann den ganzen Hut nach vorn; beim
 * Wurzelgriff reckt er beide Arme vor und rammt sie in die Erde.
 */
public class ShroomWalkerModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart cap;
    private final ModelPart rightArm;
    private final ModelPart rightHand;
    private final ModelPart leftArm;
    private final ModelPart leftHand;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public ShroomWalkerModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.cap = this.head.getChild("cap");
        this.rightArm = this.body.getChild("right_arm");
        this.rightHand = this.rightArm.getChild("right_hand");
        this.leftArm = this.body.getChild("left_arm");
        this.leftHand = this.leftArm.getChild("left_hand");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);

        // ------------------------------------------------------------ Gang: steife Wurzelbeine, schlenkernde Arme, der Hut nickt nach
        float step = Mth.cos(pos * 0.6f);
        this.rightLeg.xRot += step * 0.9f * speed;
        this.leftLeg.xRot -= step * 0.9f * speed;
        this.rightArm.xRot -= step * 0.6f * speed;
        this.leftArm.xRot += step * 0.6f * speed;
        this.rightHand.xRot += -Math.abs(step) * 0.3f * speed;
        this.leftHand.xRot += -Math.abs(step) * 0.3f * speed;
        this.body.zRot += Mth.sin(pos * 0.6f) * 0.06f * speed;
        this.body.y -= Math.abs(Mth.sin(pos * 0.6f)) * 0.8f * speed;
        this.cap.xRot += Mth.sin(pos * 1.2f) * 0.06f * speed;
        this.cap.zRot += Mth.sin(t * 0.05f) * 0.02f;
        this.rightArm.zRot += Mth.sin(t * 0.06f) * 0.05f;
        this.leftArm.zRot -= Mth.sin(t * 0.06f + 1.0f) * 0.05f;
        this.head.yRot += Mth.clamp(state.yRot, -45.0f, 45.0f) * Anim.DEG;
        this.head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Anim.DEG * 0.6f;

        // ------------------------------------------------------------ Hieb: der rechte Wurzelarm holt aus und peitscht herab
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.6f) {
            float raise = Anim.bump(a, 0.15f, 0.2f, 0.3f);
            float lash = Anim.bump(a - 0.2f, 0.06f, 0.14f, 0.4f);
            this.rightArm.xRot += -2.6f * raise + 1.9f * lash;
            this.rightHand.xRot += -0.6f * raise + 0.4f * lash;
            this.body.yRot += 0.2f * raise - 0.3f * lash;
        }

        // ------------------------------------------------------------ Hutschlag: zurücklehnen (0,7 s), dann den Hut nach vorn schmettern
        float c = Anim.seconds(state.skills[0], t);
        if (c >= 0.0f && c < 1.2f) {
            float back = Anim.bump(c, 0.55f, 0.65f, 0.75f);
            float slam = Anim.bump(c - 0.68f, 0.06f, 0.25f, 0.5f);
            this.body.xRot += -0.35f * back + 1.0f * slam;
            this.head.xRot += -0.3f * back + 0.45f * slam;
            this.rightArm.xRot += -0.5f * back + 0.7f * slam;
            this.leftArm.xRot += -0.5f * back + 0.7f * slam;
            this.rightLeg.xRot += -0.3f * slam;
            this.leftLeg.xRot += 0.2f * slam;
        }

        // ------------------------------------------------------------ Wurzelgriff: die Arme vor (0,8 s), dann hinein in die Erde
        float g = Anim.seconds(state.skills[1], t);
        if (g >= 0.0f && g < 1.3f) {
            float reach = Anim.bump(g, 0.5f, 0.72f, 0.85f);
            float plunge = Anim.bump(g - 0.78f, 0.06f, 0.25f, 0.5f);
            this.rightArm.xRot += -1.5f * reach - 0.7f * plunge;
            this.leftArm.xRot += -1.5f * reach - 0.7f * plunge;
            this.rightArm.zRot += 0.2f * reach;
            this.leftArm.zRot += -0.2f * reach;
            this.rightHand.xRot += -0.5f * reach + 0.5f * plunge;
            this.leftHand.xRot += -0.5f * reach + 0.5f * plunge;
            this.body.xRot += 0.15f * reach + 0.6f * plunge;
            this.head.xRot += 0.2f * plunge;
        }
    }
}
