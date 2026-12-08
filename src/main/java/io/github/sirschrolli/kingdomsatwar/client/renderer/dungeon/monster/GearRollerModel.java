package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Zahnradroller (3.3.6): seine beiden Zahnräder rollen, wenn er fährt, der Kessel schaukelt dazwischen ein wenig nach, obenauf dreht
 * sich das kleine Zahnrad. Zum Anrollen dreht er die Räder auf der Stelle schneller und schneller (der Kessel zittert), dann rast er los
 * und die Räder wirbeln; beim Funkenschlag duckt er sich, das kleine Zahnrad surrt, und er springt hoch. Beim Hieb ruckt er vor.
 */
public class GearRollerModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart core;
    private final ModelPart wheelRight;
    private final ModelPart wheelLeft;
    private final ModelPart topGear;

    public GearRollerModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.core = this.body.getChild("core");
        this.wheelRight = this.body.getChild("wheel_r");
        this.wheelLeft = this.body.getChild("wheel_l");
        this.topGear = this.body.getChild("top_gear");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);
        float rolling = state.flagBlend;

        // ------------------------------------------------------------ die Räder rollen (beim Anrollen rasend), der Kessel schaukelt nach
        float roll = pos * 0.9f + t * 0.95f * rolling;
        this.core.xRot += Mth.sin(pos * 0.45f) * 0.05f * speed - 0.18f * rolling;
        this.topGear.yRot += t * 0.06f + t * 0.4f * rolling;
        this.body.y -= Math.abs(Mth.sin(pos * 0.9f)) * 0.25f * speed;

        // ------------------------------------------------------------ Anrollen: die Räder drehen auf der Stelle hoch, der Kessel zittert
        float c = Anim.seconds(state.skills[0], t);
        if (c >= 0.0f && c < 0.9f) {
            float wind = Mth.clamp(c / 0.8f, 0.0f, 1.0f);
            roll += wind * wind * 9.0f;
            this.core.zRot += Mth.sin(t * 3.1f) * 0.05f * wind;
            this.core.xRot += -0.15f * wind;
            this.topGear.yRot += wind * wind * 6.0f;
        }
        this.wheelRight.xRot += roll;
        this.wheelLeft.xRot += roll;

        // ------------------------------------------------------------ Funkenschlag: ducken (0,6 s), dann hoch, das Zahnrad surrt
        float s = Anim.seconds(state.skills[1], t);
        if (s >= 0.0f && s < 1.0f) {
            float duck = Anim.bump(s, 0.45f, 0.55f, 0.65f);
            float pop = Anim.bump(s - 0.58f, 0.06f, 0.12f, 0.35f);
            this.body.y += 1.0f * duck - 1.8f * pop;
            this.topGear.yRot += s * s * 14.0f;
            float flare = 1.0f + 0.12f * pop;
            this.wheelRight.zRot += -0.12f * pop;
            this.wheelLeft.zRot += 0.12f * pop;
            this.topGear.xScale = flare;
            this.topGear.zScale = flare;
        }

        // ------------------------------------------------------------ Hieb: ein Ruck nach vorn
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.4f) {
            float jab = Anim.bump(a, 0.08f, 0.12f, 0.3f);
            this.body.z += -1.6f * jab;
            this.core.xRot += 0.25f * jab;
        }
    }
}
