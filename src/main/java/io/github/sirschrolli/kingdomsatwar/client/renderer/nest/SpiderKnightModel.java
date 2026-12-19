package io.github.sirschrolli.kingdomsatwar.client.renderer.nest;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.SpiderRig;
import io.github.sirschrolli.kingdomsatwar.client.renderer.tomb.TombBossRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Der Spinnenritter (seit 1.0 Beta 2 auf dem naturgetreuen Spinnen-Skelett, siehe {@link SpiderRig}): schlafend kauert er reglos,
 * die Lanze gesenkt, der Helm geneigt. Wach stelzt er auf acht Beinen im echten Wechselschritt der Spinnen, der Oberkörper wiegt
 * sich, die Lanze nickt im Takt. Der gewöhnliche Angriff ist ein Lanzenstoß nach vorn. Seine Künste: zum Abseilen duckt er sich
 * und schnellt hoch; zum Netzwurf holt der Schildarm aus und schleudert; zum Giftstoß reißt er die Lanze hoch und rammt sie nieder;
 * zur Brut lehnt er sich zurück und breitet die Arme, der Hinterleib bebt; im Seidensturm dreht er sich mit erhobenen Armen.
 */
public class SpiderKnightModel extends EntityModel<TombBossRenderState> {
    private final SpiderRig rig;
    private final ModelPart torso;
    private final ModelPart helm;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart lance;

    public SpiderKnightModel(ModelPart root) {
        super(root);
        this.rig = new SpiderRig(root);
        this.torso = this.rig.body.getChild("torso");
        this.helm = this.torso.getChild("helm");
        this.rightArm = this.torso.getChild("right_arm");
        this.leftArm = this.torso.getChild("left_arm");
        this.lance = this.rightArm.getChild("lance");
    }

    @Override
    public void setupAnim(TombBossRenderState state) {
        super.setupAnim(state);
        SpiderRig rig = this.rig;
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed * 1.4f);
        float wake = state.wake;
        float sleep = 1.0f - wake;

        // ------------------------------------------------------------ der Gang der Spinne, der Ritter wiegt sich
        rig.walk(pos, speed, 0.9f, 0.4f, 0.45f);
        if (wake > 0.05f) {
            rig.idle(t, 23, (1.0f - speed) * wake);
        }
        rig.body.y += Mth.sin(t * 0.07f) * 0.2f * wake;
        this.torso.zRot += Mth.sin(pos * 0.9f) * 0.05f * speed;
        this.torso.xRot += Mth.sin(t * 0.06f) * 0.03f * wake;
        this.lance.xRot += Mth.sin(pos * 1.8f) * 0.05f * speed;
        this.helm.yRot += Mth.clamp(state.yRot, -50.0f, 50.0f) * Anim.DEG * wake;
        this.helm.xRot += Mth.clamp(state.xRot, -30.0f, 30.0f) * Anim.DEG * 0.7f * wake;

        // ------------------------------------------------------------ Schlaf: geduckt, die Lanze gesenkt, der Helm geneigt
        rig.crouch(0.6f * sleep);
        this.helm.xRot += 0.4f * sleep;
        this.torso.xRot += 0.18f * sleep;
        this.lance.xRot += 0.5f * sleep;
        this.leftArm.xRot += -0.25f * sleep;

        // ------------------------------------------------------------ der Lanzenstoß
        float a = Anim.seconds(state.swing, t);
        if (a >= 0.0f && a < 0.6f) {
            float back = Anim.bump(a, 0.15f, 0.1f, 0.2f);
            float thrust = Anim.bump(a - 0.18f, 0.06f, 0.12f, 0.3f);
            this.rightArm.xRot += 0.6f * back - 1.1f * thrust;
            this.rightArm.z += 1.2f * back - 2.4f * thrust;
            this.lance.xRot += -0.2f * back + 0.25f * thrust;
            this.torso.yRot += 0.25f * back - 0.3f * thrust;
            this.torso.xRot += 0.15f * thrust;
        }

        // ------------------------------------------------------------ die Künste
        float s = state.specialTicks / 20.0f;
        switch (state.special) {
            case 1 -> {
                // Abseilen: ducken, dann hoch hinauf (er verschwindet und lässt sich im Rücken herab)
                float crouch = Anim.bump(s, 0.3f, 0.2f, 0.5f);
                float jump = Anim.bump(s - 0.5f, 0.06f, 0.15f, 0.35f);
                rig.crouch(0.7f * crouch);
                rig.leap(jump);
                rig.body.y -= 1.0f * jump;
                this.torso.xRot += 0.3f * crouch - 0.4f * jump;
                this.rightArm.xRot += -1.6f * jump;
                this.leftArm.xRot += -1.6f * jump;
            }
            case 2 -> {
                // Netzwurf: der Schildarm holt aus und schleudert das Netz
                float wind = Anim.bump(s, 0.35f, 0.15f, 0.5f);
                float hurl = Anim.bump(s - 0.55f, 0.06f, 0.12f, 0.3f);
                this.leftArm.xRot += -2.2f * wind + 1.4f * hurl;
                this.leftArm.zRot += -0.4f * wind;
                this.torso.yRot += -0.35f * wind + 0.45f * hurl;
                this.helm.xRot += -0.2f * wind;
            }
            case 3 -> {
                // Giftstoß: die Lanze hoch, dann in den Boden gerammt
                float lift = Anim.bump(s, 0.35f, 0.3f, 0.7f);
                float slam = Anim.bump(s - 0.75f, 0.05f, 0.2f, 0.35f);
                this.rightArm.xRot += -2.6f * lift + 1.8f * slam;
                this.lance.xRot += -1.2f * lift + 0.9f * slam;
                this.torso.xRot += -0.25f * lift + 0.35f * slam;
                rig.body.y += 0.8f * slam;
            }
            case 4 -> {
                // Brut: er lehnt sich zurück, breitet die Arme, der Hinterleib bebt
                float spread = Anim.bump(s, 0.3f, 0.8f, 1.2f);
                this.torso.xRot += -0.35f * spread;
                this.rightArm.zRot += 1.0f * spread;
                this.leftArm.zRot += -1.0f * spread;
                rig.lift(Mth.sin(t * 1.6f) * 0.1f * spread - 0.2f * spread);
                this.helm.xRot += -0.4f * spread;
            }
            case 5 -> {
                // Seidensturm: die Arme hoch, er dreht sich, dann ein Stoß
                float up = Anim.bump(s, 0.25f, 1.1f, 1.5f);
                this.rightArm.xRot += -2.4f * up;
                this.leftArm.xRot += -2.4f * up;
                this.rightArm.zRot += 0.4f * up;
                this.leftArm.zRot += -0.4f * up;
                this.torso.yRot += s * 8.0f * up;
            }
            default -> { }
        }
        if (state.deathTime > 0.0f) {
            rig.curl(Math.min(1.0f, state.deathTime / 10.0f));
        }
    }
}
