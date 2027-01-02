package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Frostpanzer: stapft schwer, der Panzer wiegt, der Kopf nickt. Beim Biss streckt sie den Hals vor; beim Stachelhagel bebt der
 * Panzer und ruckt nach vorn. Eingeigelt (Zustand der Art) zieht sie Kopf und Beine ein und sinkt auf den Bauch.
 */
public class FrostTortoiseModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart shell;
    private final ModelPart head;
    private final ModelPart rightFrontLeg;
    private final ModelPart leftFrontLeg;
    private final ModelPart rightBackLeg;
    private final ModelPart leftBackLeg;
    private final ModelPart tail;

    public FrostTortoiseModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.shell = this.body.getChild("shell");
        this.head = this.body.getChild("head");
        this.rightFrontLeg = this.body.getChild("right_front_leg");
        this.leftFrontLeg = this.body.getChild("left_front_leg");
        this.rightBackLeg = this.body.getChild("right_back_leg");
        this.leftBackLeg = this.body.getChild("left_back_leg");
        this.tail = this.body.getChild("tail");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);
        float shut = state.flagBlend;
        float open = 1.0f - shut;

        this.rightFrontLeg.xRot += Anim.leg(pos * 0.7f, speed, 0.0f, 0.55f) * open;
        this.leftBackLeg.xRot += Anim.leg(pos * 0.7f, speed, 0.0f, 0.55f) * open;
        this.leftFrontLeg.xRot += Anim.leg(pos * 0.7f, speed, Mth.PI, 0.55f) * open;
        this.rightBackLeg.xRot += Anim.leg(pos * 0.7f, speed, Mth.PI, 0.55f) * open;
        this.body.zRot += Mth.sin(pos * 0.466f) * 0.05f * speed;
        this.head.xRot += Mth.sin(pos * 0.93f) * 0.08f * speed + Mth.sin(t * 0.05f) * 0.03f;
        this.head.yRot += Mth.clamp(state.yRot, -40.0f, 40.0f) * Anim.DEG * open;
        this.head.xRot += Mth.clamp(state.xRot, -25.0f, 25.0f) * Anim.DEG * 0.6f * open;
        this.tail.yRot += Mth.sin(t * 0.07f) * 0.15f;

        // ------------------------------------------------------------ Biss: der Hals schnellt vor
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.6f) {
            float back = Anim.bump(a, 0.12f, 0.16f, 0.22f);
            float snap = Anim.bump(a - 0.18f, 0.05f, 0.12f, 0.36f);
            this.head.z += 1.2f * back - 3.0f * snap;
            this.head.xRot += -0.25f * back + 0.3f * snap;
            this.body.xRot += 0.05f * snap;
        }

        // ------------------------------------------------------------ Stachelhagel: der Panzer bebt und ruckt vor
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 1.4f) {
            float shake = Anim.bump(b, 0.2f, 0.7f, 0.8f);
            float jolt = Anim.bump(b - 0.75f, 0.05f, 0.12f, 0.4f);
            this.shell.zRot += Mth.sin(t * 2.2f) * 0.05f * shake;
            this.shell.xRot += -0.12f * shake + 0.2f * jolt;
            this.body.y += -0.6f * shake + 0.8f * jolt;
        }

        // ------------------------------------------------------------ eingeigelt: Kopf und Beine hinein, auf den Bauch
        if (shut > 0.001f) {
            this.head.z += 6.5f * shut;
            this.head.y += 1.0f * shut;
            this.head.xRot += 0.2f * shut;
            for (ModelPart leg : new ModelPart[] {this.rightFrontLeg, this.leftFrontLeg, this.rightBackLeg, this.leftBackLeg}) {
                leg.y += -5.0f * shut;
                leg.zRot *= open;
            }
            this.tail.z += -3.0f * shut;
            this.body.y += 5.4f * shut;
        }
    }
}
