package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Eisspinne: acht Beine im Wechselschritt (je vier zugleich), der Hinterleib atmet. Beim Biss schnellt der Kopf vor und die Klauen
 * schlagen zu; für das Frostnetz reckt sie den Hinterleib hoch und stößt ihn nach vorn. An der Wand richtet sie sich auf.
 */
public class IceSpiderModel extends EntityModel<DungeonMonsterRenderState> {
    private static final String[] LEGS = {"front", "mid_front", "mid_back", "back"};
    /** Phasen der Beinpaare (wie bei der Spinne: zwei Gruppen im Wechsel). */
    private static final float[] PHASE = {0.0f, Mth.PI, Mth.HALF_PI, Mth.PI * 1.5f};

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightFang;
    private final ModelPart leftFang;
    private final ModelPart abdomen;
    private final ModelPart[] rightLegs = new ModelPart[4];
    private final ModelPart[] leftLegs = new ModelPart[4];
    private final ModelPart[] rightShins = new ModelPart[4];
    private final ModelPart[] leftShins = new ModelPart[4];

    public IceSpiderModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.rightFang = this.head.getChild("right_fang");
        this.leftFang = this.head.getChild("left_fang");
        this.abdomen = this.body.getChild("abdomen");
        for (int i = 0; i < 4; i++) {
            this.rightLegs[i] = this.body.getChild("right_" + LEGS[i] + "_leg");
            this.leftLegs[i] = this.body.getChild("left_" + LEGS[i] + "_leg");
            this.rightShins[i] = this.rightLegs[i].getChild("right_" + LEGS[i] + "_shin");
            this.leftShins[i] = this.leftLegs[i].getChild("left_" + LEGS[i] + "_shin");
        }
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);

        for (int i = 0; i < 4; i++) {
            // vor und zurück (um die Hochachse) und beim Vorschwingen gehoben
            float swing = -Mth.cos(pos * 1.3f + PHASE[i]) * 0.42f * speed;
            float lift = Math.max(0.0f, Mth.sin(pos * 1.3f + PHASE[i])) * 0.45f * speed;
            this.leftLegs[i].yRot += swing;
            this.rightLegs[i].yRot -= swing;
            this.leftLegs[i].zRot -= lift;
            this.rightLegs[i].zRot += lift;
            this.leftShins[i].zRot -= lift * 0.4f;
            this.rightShins[i].zRot += lift * 0.4f;
        }
        this.body.y += Mth.sin(pos * 2.6f) * 0.3f * speed;
        this.abdomen.xRot += Mth.sin(t * 0.06f) * 0.04f;
        this.head.yRot += Mth.clamp(state.yRot, -40.0f, 40.0f) * Anim.DEG * 0.6f;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.5f;
        this.rightFang.zRot += Mth.sin(t * 0.2f) * 0.08f;
        this.leftFang.zRot -= Mth.sin(t * 0.2f) * 0.08f;

        // ------------------------------------------------------------ Biss: der Kopf schnellt vor, die Klauen schlagen zu
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.5f) {
            float open = Anim.bump(a, 0.1f, 0.14f, 0.2f);
            float strike = Anim.bump(a - 0.12f, 0.05f, 0.12f, 0.3f);
            this.rightFang.zRot += 0.5f * open - 0.3f * strike;
            this.leftFang.zRot += -0.5f * open + 0.3f * strike;
            this.rightFang.xRot += -0.5f * open + 0.6f * strike;
            this.leftFang.xRot += -0.5f * open + 0.6f * strike;
            this.head.z += -1.2f * strike;
            this.body.xRot += 0.12f * strike - 0.08f * open;
            this.body.z += -1.0f * strike;
        }

        // ------------------------------------------------------------ Frostnetz: Hinterleib hoch, dann nach vorn gestoßen
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 1.0f) {
            float raise = Anim.bump(b, 0.45f, 0.55f, 0.65f);
            float shoot = Anim.bump(b - 0.58f, 0.05f, 0.15f, 0.4f);
            this.abdomen.xRot += -0.7f * raise + 0.4f * shoot;
            this.body.xRot += 0.15f * raise - 0.1f * shoot;
            this.body.y += -0.8f * raise;
        }

        // ------------------------------------------------------------ an der Wand: aufgerichtet
        if (state.climbing) {
            this.body.xRot += -1.2f;
        }
    }
}
