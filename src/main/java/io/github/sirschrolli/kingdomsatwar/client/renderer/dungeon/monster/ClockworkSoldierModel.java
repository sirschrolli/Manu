package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Aufziehsoldat (3.3.6): marschiert steifbeinig wie ein Zinnsoldat, die Arme schwingen im Takt, der Schlüssel im Rücken dreht sich ruckweise
 * (ein Zahn alle fünf Ticks). Beim Hieb stößt er das Bajonett vor; beim Federstoß lehnt er sich zurück und schnellt dann mit beiden Armen
 * voran; beim Wirbel streckt er die Arme aus und dreht sich einmal ganz herum. Läuft er ab, sackt er vornüber, der Schlüssel dreht sich
 * zurück und steht still – bis er sich am Ende rasend schnell wieder aufzieht und der Soldat sich aufrichtet.
 */
public class ClockworkSoldierModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart key;
    private final ModelPart rightArm;
    private final ModelPart rightForearm;
    private final ModelPart leftArm;
    private final ModelPart leftForearm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public ClockworkSoldierModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.key = this.body.getChild("key");
        this.rightArm = this.body.getChild("right_arm");
        this.rightForearm = this.rightArm.getChild("right_forearm");
        this.leftArm = this.body.getChild("left_arm");
        this.leftForearm = this.leftArm.getChild("left_forearm");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);
        float down = state.flagBlend;
        float up = 1.0f - down;

        // ------------------------------------------------------------ Marsch: steife Beine, Arme im Takt, ein Wippen
        float step = Mth.cos(pos * 0.66f);
        this.rightLeg.xRot += step * 0.8f * speed;
        this.leftLeg.xRot -= step * 0.8f * speed;
        this.rightArm.xRot -= step * 0.55f * speed * up;
        this.leftArm.xRot += step * 0.55f * speed * up;
        this.body.y -= Math.abs(Mth.sin(pos * 0.66f)) * 0.5f * speed;
        // das Bajonett zeigt ein wenig nach vorn
        this.rightArm.xRot += -0.25f;
        this.rightForearm.xRot += -0.35f;
        this.head.yRot += Mth.clamp(state.yRot, -40.0f, 40.0f) * Anim.DEG * up;
        this.head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Anim.DEG * 0.6f * up;

        // ------------------------------------------------------------ der Schlüssel: ruckweise, ein Zahn alle fünf Ticks (abgelaufen: steht)
        float tooth = (float) Math.floorMod((int) (t / 5.0f), 12) * (Mth.PI / 6.0f);
        this.key.zRot = tooth * up;

        // ------------------------------------------------------------ Hieb: das Bajonett vorstoßen
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.5f) {
            float aim = Anim.bump(a, 0.1f, 0.14f, 0.24f);
            float thrust = Anim.bump(a - 0.12f, 0.05f, 0.12f, 0.3f);
            this.rightArm.xRot += -0.9f * aim - 0.5f * thrust;
            this.rightForearm.xRot += 0.2f * aim + 0.35f * thrust;
            this.body.xRot += 0.18f * thrust;
            this.body.yRot += 0.15f * aim - 0.2f * thrust;
        }

        // ------------------------------------------------------------ Federstoß: zurücklehnen (0,5 s), dann mit beiden Armen voran
        float l = Anim.seconds(state.skills[0], t);
        if (l >= 0.0f && l < 1.2f) {
            float coil = Anim.bump(l, 0.35f, 0.45f, 0.55f);
            float leap = Anim.bump(l - 0.5f, 0.08f, 0.45f, 0.7f);
            this.body.xRot += -0.3f * coil + 0.45f * leap;
            this.rightArm.xRot += 0.4f * coil - 1.3f * leap;
            this.leftArm.xRot += 0.4f * coil - 1.0f * leap;
            this.rightLeg.xRot += 0.3f * coil - 0.6f * leap;
            this.leftLeg.xRot += -0.2f * coil + 0.5f * leap;
            this.head.xRot += -0.3f * leap;
        }

        // ------------------------------------------------------------ Wirbel: die Arme aus (0,6 s), dann einmal ganz herum
        float w = Anim.seconds(state.skills[1], t);
        if (w >= 0.0f && w < 1.5f) {
            float spread = Anim.bump(w, 0.45f, 1.1f, 1.4f);
            float turn = Mth.clamp((w - 0.6f) / 0.45f, 0.0f, 1.0f);
            this.rightArm.zRot += 1.35f * spread;
            this.leftArm.zRot += -1.35f * spread;
            this.rightForearm.xRot += 0.35f * spread;
            this.body.yRot += turn * Mth.TWO_PI;
        }

        // ------------------------------------------------------------ abgelaufen: vornübergesackt; am Ende zieht der Schlüssel ihn auf
        float r = Anim.seconds(state.skills[2], t);
        float slump = Math.max(down, r >= 0.0f ? Anim.bump(r, 0.3f, 2.1f, 2.8f) : 0.0f);
        if (slump > 0.0f) {
            this.body.xRot += 0.55f * slump;
            this.body.y += 0.8f * slump;
            this.head.xRot += 0.6f * slump;
            this.head.zRot += 0.15f * slump;
            this.rightArm.xRot += 0.35f * slump;
            this.leftArm.xRot += 0.35f * slump;
            this.rightArm.zRot += -0.1f * slump;
            this.leftArm.zRot += 0.1f * slump;
            this.rightForearm.xRot += 0.3f * slump;
            this.leftForearm.xRot += 0.2f * slump;
        }
        if (r >= 2.0f && r < 2.9f) {
            // (das Aufziehen: der Schlüssel dreht sich rasend schnell)
            this.key.zRot += (r - 2.0f) * (r - 2.0f) * 40.0f;
        }
    }
}
