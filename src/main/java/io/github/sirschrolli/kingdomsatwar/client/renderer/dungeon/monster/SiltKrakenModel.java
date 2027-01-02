package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Schlickkrake: der Mantel atmet, die acht Arme wogen (im Lauf schneller). Beim Biss heben sich die vorderen Arme und schlagen zu;
 * für die Tintenwolke zieht er den Mantel zusammen und spreizt alle Arme; beim Griff greifen die vorderen Arme weit nach vorn und
 * ziehen zurück.
 */
public class SiltKrakenModel extends EntityModel<DungeonMonsterRenderState> {
    private static final int TENTACLES = 8;
    /** Die vorderen Arme (sie zeigen nach vorn, -z). */
    private static final int[] FRONT = {3, 4};

    private final ModelPart body;
    private final ModelPart mantle;
    private final ModelPart[] tentacles = new ModelPart[TENTACLES];
    private final ModelPart[] tips = new ModelPart[TENTACLES];

    public SiltKrakenModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.mantle = this.body.getChild("mantle");
        for (int k = 0; k < TENTACLES; k++) {
            this.tentacles[k] = this.body.getChild("tentacle_" + k);
            this.tips[k] = this.tentacles[k].getChild("tentacle_" + k + "_tip");
        }
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float speed = Math.min(1.0f, Math.max(state.walkAnimationSpeed, state.drift));
        float freq = 0.1f + speed * 0.3f;

        this.mantle.xRot += Mth.sin(t * 0.07f) * 0.06f - speed * 0.2f;
        this.body.y += Mth.sin(t * 0.07f) * 0.3f;
        for (int k = 0; k < TENTACLES; k++) {
            float phase = k * 0.8f;
            this.tentacles[k].xRot += Mth.sin(t * freq + phase) * (0.12f + speed * 0.2f);
            this.tips[k].xRot += Mth.sin(t * freq + phase - 0.9f) * (0.2f + speed * 0.25f);
        }
        this.body.yRot += Mth.clamp(state.yRot, -30.0f, 30.0f) * Anim.DEG * 0.3f;

        // ------------------------------------------------------------ Biss: die vorderen Arme heben sich und schlagen
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.5f) {
            float lift = Anim.bump(a, 0.12f, 0.16f, 0.22f);
            float slap = Anim.bump(a - 0.18f, 0.05f, 0.1f, 0.3f);
            for (int k : FRONT) {
                this.tentacles[k].xRot += 1.1f * lift - 0.3f * slap;
                this.tips[k].xRot += 0.6f * lift - 0.5f * slap;
            }
            this.body.z += -1.0f * slap;
        }

        // ------------------------------------------------------------ Tintenwolke: Mantel zusammen, alle Arme gespreizt
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 0.9f) {
            float squeeze = Anim.bump(b, 0.4f, 0.5f, 0.75f);
            this.mantle.xRot += 0.35f * squeeze;
            this.body.y += 1.0f * squeeze;
            for (int k = 0; k < TENTACLES; k++) {
                this.tentacles[k].xRot += 0.35f * squeeze;
                this.tips[k].xRot += -0.3f * squeeze;
            }
        }

        // ------------------------------------------------------------ Griff: weit nach vorn, dann zurück
        float c = Anim.seconds(state.skills[1], t);
        if (c >= 0.0f && c < 1.2f) {
            float reach = Anim.bump(c - 0.3f, 0.2f, 0.35f, 0.5f);
            float pull = Anim.bump(c - 0.5f, 0.1f, 0.3f, 0.6f);
            for (int k : FRONT) {
                this.tentacles[k].xRot += 0.5f * reach + 0.9f * pull;
                this.tips[k].xRot += -0.6f * reach + 1.2f * pull;
            }
            this.mantle.xRot += -0.2f * reach + 0.2f * pull;
        }
    }
}
