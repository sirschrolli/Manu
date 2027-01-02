package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Sporenbovist (3.3.5): trippelt auf seinen Stummelbeinen und wiegt sich dabei hin und her; im Stand atmet er, der Ball schwillt sacht
 * an und ab. Für die Sporenwolke bläht er sich zitternd auf und presst sich dann zusammen, der Schlot reckt sich dabei; für den
 * Sporenstoß schwillt er rasch an und fällt mit einem Ruck in sich zusammen. Beim Hieb wirft er sich nach vorn.
 */
public class SporePufferModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart vent;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public SporePufferModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.vent = this.body.getChild("vent");
        this.rightLeg = this.body.getChild("right_leg");
        this.leftLeg = this.body.getChild("left_leg");
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float pos = state.walkAnimationPos;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);

        // ------------------------------------------------------------ Trippeln und Atmen
        float step = Mth.cos(pos * 0.9f);
        this.rightLeg.xRot += step * 1.0f * speed;
        this.leftLeg.xRot -= step * 1.0f * speed;
        this.body.zRot += Mth.sin(pos * 0.9f) * 0.12f * speed;
        this.body.y -= Math.abs(Mth.sin(pos * 0.9f)) * 0.8f * speed;
        this.vent.zRot += Mth.sin(t * 0.07f) * 0.08f;
        float swell = Mth.sin(t * 0.12f) * 0.03f;                              // + aufgebläht, - eingefallen
        float squash = 0.0f;                                                   // + plattgedrückt (niedriger und breiter)
        float stretch = 0.0f;                                                  // der Schlot reckt sich

        // ------------------------------------------------------------ Hieb: nach vorn werfen
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.5f) {
            float lunge = Anim.bump(a, 0.12f, 0.18f, 0.45f);
            this.body.xRot += 0.45f * lunge;
            this.body.z -= 1.5f * lunge;
        }

        // ------------------------------------------------------------ Sporenwolke: zitternd aufblähen (0,7 s), dann zusammenpressen
        float c = Anim.seconds(state.skills[0], t);
        if (c >= 0.0f && c < 1.2f) {
            float inflate = Anim.bump(c, 0.6f, 0.7f, 0.8f);
            float press = Anim.bump(c - 0.7f, 0.06f, 0.2f, 0.5f);
            swell += 0.18f * inflate;
            squash += 0.22f * press;
            stretch += 0.8f * press;
            this.body.zRot += Mth.sin(t * 2.2f) * 0.05f * inflate;
        }

        // ------------------------------------------------------------ Sporenstoß: rasch anschwellen (0,5 s), dann in sich zusammenfallen
        float b = Anim.seconds(state.skills[1], t);
        if (b >= 0.0f && b < 0.9f) {
            float inflate = Anim.bump(b, 0.45f, 0.5f, 0.55f);
            float burst = Anim.bump(b - 0.5f, 0.04f, 0.12f, 0.4f);
            swell += 0.26f * inflate - 0.12f * burst;
            squash += 0.12f * burst;
            stretch += 0.5f * burst;
        }

        float wide = 1.0f + swell + squash * 0.6f;
        float high = 1.0f + swell - squash;
        this.body.xScale = wide;
        this.body.zScale = wide;
        this.body.yScale = high;
        // die Beinchen bleiben, wie sie sind (sonst schwebte er beim Zusammenpressen)
        this.rightLeg.xScale = this.leftLeg.xScale = 1.0f / wide;
        this.rightLeg.zScale = this.leftLeg.zScale = 1.0f / wide;
        this.rightLeg.yScale = this.leftLeg.yScale = 1.0f / high;
        this.vent.yScale = 1.0f + stretch;
    }
}
