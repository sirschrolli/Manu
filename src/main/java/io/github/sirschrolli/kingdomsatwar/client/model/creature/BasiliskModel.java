package io.github.sirschrolli.kingdomsatwar.client.model.creature;

import static io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim.DEG;

import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.CreatureRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Basilisk (3.4.0): schreitet im Kreuzgang wie eine Echse (vorn links mit hinten rechts), der Leib wiegt sich, der Schwanz schlängelt
 * nach; im Stehen atmet er, und die Schwanzspitze zuckt. Zum Blick richtet er Hals und Brust auf, spreizt die Hautkragen, sperrt das
 * Maul ein wenig auf und stellt die Krone (beim Starren zittern die Kragen). Biss mit vorschnellendem Hals. Als Stein steht die
 * Haltung still (das besorgt der Renderer).
 */
public class BasiliskModel extends EntityModel<CreatureRenderState> {
    private final ModelPart body;
    private final ModelPart neck;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart crownLeft;
    private final ModelPart crownRight;
    private final ModelPart crownLeft2;
    private final ModelPart crownRight2;
    private final ModelPart leftFrill;
    private final ModelPart rightFrill;
    /** Beine: vorn links, vorn rechts, hinten links, hinten rechts. */
    private final ModelPart[] legs = new ModelPart[4];
    private final ModelPart[] tail = new ModelPart[5];

    public BasiliskModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.neck = this.body.getChild("neck");
        this.head = this.neck.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.crownLeft = this.head.getChild("crown_left");
        this.crownRight = this.head.getChild("crown_right");
        this.crownLeft2 = this.head.getChild("crown_left2");
        this.crownRight2 = this.head.getChild("crown_right2");
        this.leftFrill = this.neck.getChild("left_frill");
        this.rightFrill = this.neck.getChild("right_frill");
        this.legs[0] = this.body.getChild("left_front_leg");
        this.legs[1] = this.body.getChild("right_front_leg");
        this.legs[2] = this.body.getChild("left_hind_leg");
        this.legs[3] = this.body.getChild("right_hind_leg");
        ModelPart parent = this.body;
        for (int i = 0; i < this.tail.length; i++) {
            this.tail[i] = parent.getChild("tail" + (i + 1));
            parent = this.tail[i];
        }
    }

    @Override
    public void setupAnim(CreatureRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(state.walkAnimationSpeed, 1.0f);
        float up = state.spread;
        float e = up * up * (3.0f - 2.0f * up);

        // Kreuzgang: vorn links mit hinten rechts; das Bein schwingt vor (um die Hochachse) und hebt sich dabei
        float phase = pos * 0.62f;
        float swing = Mth.sin(phase) * 0.55f * speed;
        float lift = Math.max(0.0f, Mth.cos(phase)) * 0.35f * speed;
        float liftOther = Math.max(0.0f, -Mth.cos(phase)) * 0.35f * speed;
        // (links heißt +yRot nach vorn, rechts −yRot)
        this.legs[0].yRot += swing;
        this.legs[3].yRot -= swing;
        this.legs[1].yRot += swing;
        this.legs[2].yRot -= swing;
        this.legs[0].zRot -= lift;
        this.legs[3].zRot += lift;
        this.legs[1].zRot += liftOther;
        this.legs[2].zRot -= liftOther;
        // der Leib wiegt sich, der Schwanz schlängelt hinterher
        this.body.yRot += Mth.sin(phase) * 0.09f * speed;
        float idle = t * 0.045f;
        for (int i = 0; i < this.tail.length; i++) {
            this.tail[i].yRot -= Mth.sin(phase - (i + 1) * 0.7f) * (0.1f + i * 0.03f) * speed;
            this.tail[i].yRot += Mth.sin(idle - i * 0.55f) * (0.03f + i * 0.015f) * (1.0f - speed);
        }
        this.tail[4].yRot += Math.max(0.0f, Mth.sin(t * 0.09f) - 0.85f) * 2.2f;          // die Spitze zuckt ab und zu
        // Atmen
        this.neck.xRot += Mth.sin(t * 0.06f) * 0.025f;
        this.body.zRot += Mth.sin(t * 0.06f) * 0.01f;

        // Kopf folgt dem Blick
        float yaw = Mth.clamp(state.yRot, -50.0f, 50.0f) * DEG;
        this.neck.yRot += yaw * 0.45f;
        this.head.yRot += yaw * 0.45f;
        this.head.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * DEG * 0.5f;

        // der Blick: aufgerichtet, die Kragen gespreizt, das Maul offen, die Krone gestellt
        if (e > 0.001f) {
            float tremble = Mth.sin(t * 1.7f) * 0.035f * e;
            this.body.xRot -= 0.1f * e;
            this.neck.xRot -= 0.5f * e;
            this.head.xRot += 0.36f * e;
            this.jaw.xRot += 0.38f * e;
            this.leftFrill.yRot += 1.28f * e + tremble;
            this.rightFrill.yRot -= 1.28f * e + tremble;
            this.leftFrill.zRot -= 0.12f * e;
            this.rightFrill.zRot += 0.12f * e;
            this.crownLeft.zRot += 0.14f * e;
            this.crownRight.zRot -= 0.14f * e;
            this.crownLeft2.zRot += 0.2f * e;
            this.crownRight2.zRot -= 0.2f * e;
            this.tail[0].xRot -= 0.08f * e;
            this.tail[1].xRot -= 0.06f * e;
            this.legs[0].zRot -= 0.1f * e;
            this.legs[1].zRot += 0.1f * e;
        }

        // Biss: der Hals schnellt vor, das Maul klappt auf und zu
        float bite = Anim.seconds(state.attack, t);
        if (bite >= 0.0f) {
            float lunge = Anim.bump(bite, 0.12f, 0.2f, 0.5f);
            float open = bite < 0.12f ? bite / 0.12f : Math.max(0.0f, 1.0f - (bite - 0.12f) / 0.1f);
            this.neck.xRot += 0.4f * lunge;
            this.head.xRot -= 0.2f * lunge;
            this.jaw.xRot += 0.75f * open;
        }
    }
}
