package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Schlackengolem: stampft schwer, die langen Arme pendeln gegenläufig, der Rumpf wiegt mit. Beim Hieb holt eine Faust weit aus und
 * schwingt vor; bei der Hammerfaust reißt er beide Fäuste über den Kopf und schmettert sie auf den Boden; für den Glutbrocken greift die
 * Rechte an die Brust und schleudert.
 */
public class SlagGolemModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public SlagGolemModel(ModelPart root) {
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

        float step = Mth.cos(pos * 0.45f);
        this.rightLeg.xRot += step * 0.8f * speed;
        this.leftLeg.xRot -= step * 0.8f * speed;
        this.rightArm.xRot -= step * 0.55f * speed;
        this.leftArm.xRot += step * 0.55f * speed;
        this.chest.zRot += Mth.sin(pos * 0.45f) * 0.07f * speed;
        this.chest.yRot += Mth.sin(pos * 0.45f) * 0.06f * speed;
        this.body.y += Math.abs(Mth.sin(pos * 0.45f)) * 1.0f * speed;
        this.chest.xRot += Mth.sin(t * 0.04f) * 0.02f;
        this.head.yRot += Mth.clamp(state.yRot, -40.0f, 40.0f) * Anim.DEG * 0.8f;
        this.head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Anim.DEG * 0.7f;

        // ------------------------------------------------------------ Hieb: eine Faust holt aus und schwingt vor
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.7f) {
            float back = Anim.bump(a, 0.2f, 0.26f, 0.34f);
            float swing = Anim.bump(a - 0.24f, 0.08f, 0.18f, 0.42f);
            this.rightArm.xRot += 0.7f * back - 1.6f * swing;
            this.rightArm.zRot += -0.3f * back + 0.2f * swing;
            this.chest.yRot += 0.3f * back - 0.4f * swing;
        }

        // ------------------------------------------------------------ Hammerfaust: beide Fäuste hoch, dann herab auf den Boden
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 1.7f) {
            float lift = Anim.bump(b, 0.65f, 0.85f, 0.95f);
            float smash = Anim.bump(b - 0.88f, 0.07f, 0.45f, 0.75f);
            this.rightArm.xRot += -2.9f * lift - 1.0f * smash;
            this.leftArm.xRot += -2.9f * lift - 1.0f * smash;
            this.rightArm.zRot += -0.2f * lift;
            this.leftArm.zRot += 0.2f * lift;
            this.rightForearm.xRot += -0.4f * lift;
            this.leftForearm.xRot += -0.4f * lift;
            this.chest.xRot += -0.3f * lift + 0.6f * smash;
            this.body.y += 2.0f * smash;
            this.head.xRot += -0.2f * lift + 0.3f * smash;
        }

        // ------------------------------------------------------------ Glutbrocken: die Rechte an die Brust, dann geschleudert
        float c = Anim.seconds(state.skills[1], t);
        if (c >= 0.0f && c < 1.5f) {
            float grab = Anim.bump(c, 0.55f, 0.85f, 0.98f);
            float hurl = Anim.bump(c - 0.92f, 0.08f, 0.22f, 0.5f);
            this.rightArm.xRot += -0.9f * grab - 1.8f * hurl;
            this.rightArm.yRot += 0.6f * grab;
            this.rightForearm.xRot += -1.2f * grab + 0.6f * hurl;
            this.chest.yRot += 0.3f * grab - 0.4f * hurl;
        }
    }
}
