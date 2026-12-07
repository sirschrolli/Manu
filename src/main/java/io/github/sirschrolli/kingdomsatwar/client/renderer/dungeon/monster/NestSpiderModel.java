package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Die Spinnen des Nests (3.3.4) – Spinnling und Netzweberin: acht Beine im Wechselschritt (je vier zugleich), der Hinterleib atmet,
 * der Faden der Weberin pendelt. Beim Biss schnellt der Kopf vor, die Klauen schlagen zu.
 * <ul>
 *     <li>Spinnling – zum Sprung duckt er sich tief und schnellt mit gespreizten Beinen los; beim Brutruf zittert er, die Vorderbeine
 *     erhoben;</li>
 *     <li>Netzweberin – für den Netzball reckt sie den Seidenballen hoch und stößt ihn nach vorn; für die Netzfalle hebt sie die
 *     Vorderbeine und webt in der Luft.</li>
 * </ul>
 * An der Wand richten sich beide auf.
 */
public class NestSpiderModel extends EntityModel<DungeonMonsterRenderState> {
    private static final String[] LEGS = {"front", "mid_front", "mid_back", "back"};
    private static final float[] PHASE = {0.0f, Mth.PI, Mth.HALF_PI, Mth.PI * 1.5f};

    private final boolean weaver;
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart rightFang;
    private final ModelPart leftFang;
    private final ModelPart abdomen;
    private final @Nullable ModelPart thread;
    private final ModelPart[] rightLegs = new ModelPart[4];
    private final ModelPart[] leftLegs = new ModelPart[4];
    private final ModelPart[] rightShins = new ModelPart[4];
    private final ModelPart[] leftShins = new ModelPart[4];

    /** @param weaver die Netzweberin (mit Faden; ihre Künste: Netzball und Netzfalle) – sonst der Spinnling (Sprung und Brutruf) */
    public NestSpiderModel(ModelPart root, boolean weaver) {
        super(root);
        this.weaver = weaver;
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.rightFang = this.head.getChild("right_fang");
        this.leftFang = this.head.getChild("left_fang");
        this.abdomen = this.body.getChild("abdomen");
        this.thread = weaver ? this.abdomen.getChild("thread") : null;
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
        // (die kleinen trippeln schneller)
        float cadence = this.weaver ? 1.1f : 1.7f;

        for (int i = 0; i < 4; i++) {
            float swing = -Mth.cos(pos * cadence + PHASE[i]) * 0.42f * speed;
            float lift = Math.max(0.0f, Mth.sin(pos * cadence + PHASE[i])) * 0.45f * speed;
            this.leftLegs[i].yRot += swing;
            this.rightLegs[i].yRot -= swing;
            this.leftLegs[i].zRot -= lift;
            this.rightLegs[i].zRot += lift;
            this.leftShins[i].zRot -= lift * 0.4f;
            this.rightShins[i].zRot += lift * 0.4f;
        }
        this.body.y += Mth.sin(pos * cadence * 2.0f) * 0.25f * speed;
        this.abdomen.xRot += Mth.sin(t * 0.06f) * 0.05f;
        this.head.yRot += Mth.clamp(state.yRot, -40.0f, 40.0f) * Anim.DEG * 0.6f;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.5f;
        this.rightFang.zRot += Mth.sin(t * 0.22f) * 0.08f;
        this.leftFang.zRot -= Mth.sin(t * 0.22f) * 0.08f;
        if (this.thread != null) {
            // der Faden pendelt sacht und schwingt beim Laufen nach
            this.thread.xRot += Mth.sin(t * 0.07f) * 0.12f + speed * 0.5f;
            this.thread.zRot += Mth.sin(t * 0.05f + 1.3f) * 0.1f;
        }

        // ------------------------------------------------------------ Biss
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.5f) {
            float open = Anim.bump(a, 0.1f, 0.14f, 0.2f);
            float strike = Anim.bump(a - 0.12f, 0.05f, 0.12f, 0.3f);
            this.rightFang.zRot += 0.5f * open - 0.3f * strike;
            this.leftFang.zRot += -0.5f * open + 0.3f * strike;
            this.rightFang.xRot += -0.5f * open + 0.6f * strike;
            this.leftFang.xRot += -0.5f * open + 0.6f * strike;
            this.head.z += -1.0f * strike;
            this.body.xRot += 0.12f * strike - 0.08f * open;
        }

        float b = Anim.seconds(state.skills[0], t);
        float c = Anim.seconds(state.skills[1], t);
        if (this.weaver) {
            // ------------------------------------------------------------ Netzball: der Seidenballen hoch, dann nach vorn gestoßen
            if (b >= 0.0f && b < 1.0f) {
                float raise = Anim.bump(b, 0.45f, 0.55f, 0.65f);
                float shoot = Anim.bump(b - 0.58f, 0.05f, 0.15f, 0.4f);
                this.abdomen.xRot += -0.8f * raise + 0.45f * shoot;
                this.body.xRot += 0.15f * raise - 0.1f * shoot;
                this.body.y += -0.8f * raise;
            }
            // ------------------------------------------------------------ Netzfalle: die Vorderbeine hoch, sie webt in der Luft
            if (c >= 0.0f && c < 1.4f) {
                float up = Anim.bump(c, 0.3f, 0.9f, 1.3f);
                float weave = Mth.sin(t * 0.9f) * 0.35f * up;
                this.rightLegs[0].zRot += -0.9f * up;
                this.leftLegs[0].zRot += 0.9f * up;
                this.rightLegs[0].yRot += weave;
                this.leftLegs[0].yRot -= weave;
                this.rightLegs[1].zRot += -0.4f * up;
                this.leftLegs[1].zRot += 0.4f * up;
                this.body.xRot += -0.25f * up;
            }
        } else {
            // ------------------------------------------------------------ Sprung: tief geduckt, dann mit gespreizten Beinen los
            if (b >= 0.0f && b < 0.9f) {
                float crouch = Anim.bump(b, 0.25f, 0.15f, 0.42f);
                float leap = Anim.bump(b - 0.4f, 0.05f, 0.25f, 0.45f);
                this.body.y += 1.2f * crouch;
                this.body.xRot += 0.2f * crouch - 0.3f * leap;
                for (int i = 0; i < 4; i++) {
                    this.rightLegs[i].zRot += -0.35f * crouch + 0.5f * leap;
                    this.leftLegs[i].zRot += 0.35f * crouch - 0.5f * leap;
                }
            }
            // ------------------------------------------------------------ Brutruf: er zittert, die Vorderbeine erhoben
            if (c >= 0.0f && c < 0.6f) {
                float k = Anim.bump(c, 0.05f, 0.4f, 0.55f);
                this.body.zRot += Mth.sin(t * 2.8f) * 0.08f * k;
                this.rightLegs[0].zRot += -0.8f * k;
                this.leftLegs[0].zRot += 0.8f * k;
                this.abdomen.xRot += -0.25f * k;
            }
        }

        // ------------------------------------------------------------ an der Wand: aufgerichtet
        if (state.climbing) {
            this.body.xRot += -1.2f;
        }
    }
}
