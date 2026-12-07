package io.github.sirschrolli.kingdomsatwar.client.renderer.nest;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Die Spinnenkönigin: schlafend liegt sie flach, die Beine eingezogen, nur der Hinterleib hebt und senkt sich. Wach schreitet sie
 * schwer, Taster und Klauen tasten, die Krone schimmert. Der Biss: sie bäumt sich auf und schlägt mit den Klauen zu. Ihre Künste: zu den
 * Giftfontänen stemmt sie den Hinterleib hoch und spritzt; zum Netzgefängnis reckt sie die Vorderbeine und spinnt; zur Brut senkt sie
 * den Hinterleib, er bebt; zum Seidensog richtet sie sich auf, die Vorderbeine weit; zur Giftwolke stampft sie und bäumt sich auf.
 */
public class SpiderQueenModel extends EntityModel<TombBossRenderState> {
    private static final String[] LEGS = {"front", "mid_front", "mid_back", "back"};
    private static final float[] PHASE = {0.0f, Mth.PI, Mth.HALF_PI, Mth.PI * 1.5f};

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart abdomen;
    private final ModelPart rightFang;
    private final ModelPart leftFang;
    private final ModelPart rightPalp;
    private final ModelPart leftPalp;
    private final ModelPart[] rightLegs = new ModelPart[4];
    private final ModelPart[] leftLegs = new ModelPart[4];
    private final ModelPart[] rightShins = new ModelPart[4];
    private final ModelPart[] leftShins = new ModelPart[4];

    public SpiderQueenModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.abdomen = this.body.getChild("abdomen");
        this.rightFang = this.head.getChild("right_fang");
        this.leftFang = this.head.getChild("left_fang");
        this.rightPalp = this.head.getChild("right_palp");
        this.leftPalp = this.head.getChild("left_palp");
        for (int i = 0; i < 4; i++) {
            this.rightLegs[i] = this.body.getChild("right_" + LEGS[i] + "_leg");
            this.leftLegs[i] = this.body.getChild("left_" + LEGS[i] + "_leg");
            this.rightShins[i] = this.rightLegs[i].getChild("right_" + LEGS[i] + "_shin");
            this.leftShins[i] = this.leftLegs[i].getChild("left_" + LEGS[i] + "_shin");
        }
    }

    @Override
    public void setupAnim(TombBossRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);
        float wake = state.wake;
        float sleep = 1.0f - wake;

        // ------------------------------------------------------------ der schwere Gang
        for (int i = 0; i < 4; i++) {
            float swing = -Mth.cos(pos * 0.8f + PHASE[i]) * 0.38f * speed;
            float lift = Math.max(0.0f, Mth.sin(pos * 0.8f + PHASE[i])) * 0.4f * speed;
            this.leftLegs[i].yRot += swing;
            this.rightLegs[i].yRot -= swing;
            this.leftLegs[i].zRot -= lift;
            this.rightLegs[i].zRot += lift;
            this.leftShins[i].zRot -= lift * 0.4f;
            this.rightShins[i].zRot += lift * 0.4f;
        }
        this.body.y += Mth.sin(pos * 1.6f) * 0.35f * speed;
        this.abdomen.xRot += Mth.sin(t * 0.045f) * 0.05f;
        this.head.yRot += Mth.clamp(state.yRot, -35.0f, 35.0f) * Anim.DEG * 0.7f * wake;
        this.head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Anim.DEG * 0.5f * wake;
        this.rightPalp.xRot += Mth.sin(t * 0.17f) * 0.2f * wake;
        this.leftPalp.xRot += Mth.sin(t * 0.17f + 1.7f) * 0.2f * wake;
        this.rightFang.zRot += Mth.sin(t * 0.15f) * 0.06f;
        this.leftFang.zRot -= Mth.sin(t * 0.15f) * 0.06f;

        // ------------------------------------------------------------ Schlaf: flach, die Beine eingezogen
        this.body.y += 2.0f * sleep;
        this.head.xRot += 0.25f * sleep;
        for (int i = 0; i < 4; i++) {
            this.rightLegs[i].zRot += -0.35f * sleep;
            this.leftLegs[i].zRot += 0.35f * sleep;
            this.rightShins[i].zRot += 0.2f * sleep;
            this.leftShins[i].zRot += -0.2f * sleep;
        }

        // ------------------------------------------------------------ der Biss: aufbäumen, die Klauen schlagen zu
        float a = Anim.seconds(state.swing, t);
        if (a >= 0.0f && a < 0.7f) {
            float rear = Anim.bump(a, 0.18f, 0.12f, 0.25f);
            float strike = Anim.bump(a - 0.25f, 0.06f, 0.12f, 0.3f);
            this.body.xRot += -0.35f * rear + 0.25f * strike;
            this.rightLegs[0].zRot += -0.7f * rear;
            this.leftLegs[0].zRot += 0.7f * rear;
            this.rightFang.xRot += -0.6f * rear + 0.8f * strike;
            this.leftFang.xRot += -0.6f * rear + 0.8f * strike;
            this.head.z += -1.2f * strike;
        }

        // ------------------------------------------------------------ die Künste
        float s = state.specialTicks / 20.0f;
        switch (state.special) {
            case 1 -> {
                // Giftfontänen: den Hinterleib hoch, dann ein Stoß
                float raise = Anim.bump(s, 0.4f, 0.4f, 0.6f);
                float spray = Anim.bump(s - 0.8f, 0.05f, 0.15f, 0.4f);
                this.abdomen.xRot += -0.6f * raise + 0.35f * spray;
                this.body.xRot += 0.12f * raise;
                this.head.xRot += 0.15f * raise;
            }
            case 2 -> {
                // Netzgefängnis: die Vorderbeine recken sich und spinnen
                float up = Anim.bump(s, 0.3f, 0.7f, 1.0f);
                float spin = Mth.sin(t * 1.1f) * 0.3f * up;
                this.rightLegs[0].zRot += -1.0f * up;
                this.leftLegs[0].zRot += 1.0f * up;
                this.rightLegs[0].yRot += spin;
                this.leftLegs[0].yRot -= spin;
                this.body.xRot += -0.2f * up;
            }
            case 3 -> {
                // Brut: der Hinterleib gesenkt, er bebt
                float low = Anim.bump(s, 0.3f, 0.9f, 1.3f);
                this.abdomen.xRot += 0.3f * low + Mth.sin(t * 1.8f) * 0.08f * low;
                this.body.y += 0.6f * low;
                this.head.xRot += -0.15f * low;
            }
            case 4 -> {
                // Seidensog: aufgerichtet, die Vorderbeine weit
                float rise = Anim.bump(s, 0.35f, 0.8f, 1.2f);
                this.body.xRot += -0.45f * rise;
                this.rightLegs[0].zRot += -1.1f * rise;
                this.leftLegs[0].zRot += 1.1f * rise;
                this.rightLegs[1].zRot += -0.6f * rise;
                this.leftLegs[1].zRot += 0.6f * rise;
                this.rightFang.xRot += -0.4f * rise;
                this.leftFang.xRot += -0.4f * rise;
            }
            case 5 -> {
                // Giftwolke: aufbäumen und niederstampfen
                float rear = Anim.bump(s, 0.4f, 0.4f, 0.8f);
                float stomp = Anim.bump(s - 0.8f, 0.05f, 0.15f, 0.4f);
                this.body.xRot += -0.5f * rear + 0.2f * stomp;
                this.body.y += 1.0f * stomp;
                this.rightLegs[0].zRot += -0.9f * rear + 0.6f * stomp;
                this.leftLegs[0].zRot += 0.9f * rear - 0.6f * stomp;
            }
            default -> { }
        }
    }
}
