package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Skarabäus: sechs Beine im Dreifußgang (vorn und hinten der einen Seite mit der Mitte der anderen), die Fühler fächeln, die Zangen
 * mahlen. Beim Biss reckt er sich und schnappt zu; zum Flugsprung klappen die Deckflügel auf, die Hautflügel schwirren, er duckt sich
 * und schnellt los. Beim Schwarmruf zittert der ganze Panzer.
 */
public class ScarabModel extends EntityModel<DungeonMonsterRenderState> {
    private static final String[] LEGS = {"front", "mid", "back"};

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightMandible;
    private final ModelPart leftMandible;
    private final ModelPart rightAntenna;
    private final ModelPart leftAntenna;
    private final ModelPart rightElytron;
    private final ModelPart leftElytron;
    private final ModelPart rightWing;
    private final ModelPart leftWing;
    private final ModelPart[] rightLegs = new ModelPart[3];
    private final ModelPart[] leftLegs = new ModelPart[3];
    private final ModelPart[] rightShins = new ModelPart[3];
    private final ModelPart[] leftShins = new ModelPart[3];

    public ScarabModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.rightMandible = this.head.getChild("right_mandible");
        this.leftMandible = this.head.getChild("left_mandible");
        this.rightAntenna = this.head.getChild("right_antenna");
        this.leftAntenna = this.head.getChild("left_antenna");
        this.rightElytron = this.body.getChild("right_elytron");
        this.leftElytron = this.body.getChild("left_elytron");
        this.rightWing = this.body.getChild("right_wing");
        this.leftWing = this.body.getChild("left_wing");
        for (int i = 0; i < 3; i++) {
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

        // ------------------------------------------------------------ Dreifußgang: zwei Gruppen im Wechsel
        for (int i = 0; i < 3; i++) {
            float phase = i == 1 ? Mth.PI : 0.0f;
            float swing = -Mth.cos(pos * 1.6f + phase) * 0.5f * speed;
            float lift = Math.max(0.0f, Mth.sin(pos * 1.6f + phase)) * 0.5f * speed;
            float other = Math.max(0.0f, -Mth.sin(pos * 1.6f + phase)) * 0.5f * speed;
            this.rightLegs[i].yRot -= swing;
            this.leftLegs[i].yRot -= swing;
            this.rightLegs[i].zRot += lift;
            this.leftLegs[i].zRot -= other;
            this.rightShins[i].zRot += lift * 0.4f;
            this.leftShins[i].zRot -= other * 0.4f;
        }
        this.body.y += Mth.sin(pos * 3.2f) * 0.2f * speed;
        this.body.zRot += Mth.sin(pos * 1.6f) * 0.03f * speed;
        this.head.yRot += Mth.clamp(state.yRot, -35.0f, 35.0f) * Anim.DEG * 0.6f;
        this.head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Anim.DEG * 0.5f;
        // die Fühler fächeln, die Zangen mahlen
        this.rightAntenna.yRot += Mth.sin(t * 0.21f) * 0.18f;
        this.leftAntenna.yRot -= Mth.sin(t * 0.19f + 1.1f) * 0.18f;
        this.rightAntenna.xRot += Mth.sin(t * 0.13f) * 0.1f;
        this.leftAntenna.xRot += Mth.sin(t * 0.15f + 0.6f) * 0.1f;
        float chew = Mth.sin(t * 0.35f) * 0.08f;
        this.rightMandible.yRot += chew;
        this.leftMandible.yRot -= chew;

        // ------------------------------------------------------------ Biss: recken und zuschnappen
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.45f) {
            float open = Anim.bump(a, 0.08f, 0.12f, 0.18f);
            float snap = Anim.bump(a - 0.1f, 0.04f, 0.1f, 0.26f);
            this.rightMandible.yRot += -0.5f * open + 0.45f * snap;
            this.leftMandible.yRot += 0.5f * open - 0.45f * snap;
            this.head.z += -0.9f * snap;
            this.head.xRot += -0.2f * open + 0.15f * snap;
            this.body.xRot += -0.1f * open + 0.08f * snap;
        }

        // ------------------------------------------------------------ Flugsprung: Deckflügel auf, Hautflügel schwirren, ducken, los
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 1.2f) {
            float spread = Anim.bump(b, 0.2f, 0.75f, 1.0f);
            float crouch = Anim.bump(b, 0.15f, 0.25f, 0.5f);
            float buzz = Mth.sin(t * 3.1f) * 0.35f * spread;
            this.rightElytron.zRot += 0.9f * spread;
            this.leftElytron.zRot -= 0.9f * spread;
            this.rightElytron.xRot += -0.35f * spread;
            this.leftElytron.xRot += -0.35f * spread;
            this.rightWing.zRot += (0.5f + buzz) * spread;
            this.leftWing.zRot -= (0.5f + buzz) * spread;
            this.rightWing.yRot += 0.6f * spread;
            this.leftWing.yRot -= 0.6f * spread;
            this.body.y += 0.8f * crouch;
            for (int i = 0; i < 3; i++) {
                this.rightLegs[i].zRot -= 0.3f * crouch;
                this.leftLegs[i].zRot += 0.3f * crouch;
            }
        }

        // ------------------------------------------------------------ Schwarmruf: der Panzer zittert, die Fühler stellen sich auf
        float c = Anim.seconds(state.skills[1], t);
        if (c >= 0.0f && c < 0.6f) {
            float k = Anim.bump(c, 0.05f, 0.4f, 0.55f);
            this.body.zRot += Mth.sin(t * 2.6f) * 0.06f * k;
            this.rightAntenna.xRot += -0.6f * k;
            this.leftAntenna.xRot += -0.6f * k;
            this.rightElytron.zRot += 0.12f * k;
            this.leftElytron.zRot -= 0.12f * k;
        }
    }
}
