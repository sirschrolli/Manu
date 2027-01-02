package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Tiefenaal: eine Welle läuft durch die Glieder (schneller und weiter, wenn er sich bewegt), der Kopf hält dagegen still. Beim Biss
 * reißt er das Maul auf und schnappt; beim Stromschlag bäumt er sich auf und zittert; beim Vorschnellen zieht er sich zusammen und
 * schießt gerade nach vorn.
 */
public class DeepEelModel extends EntityModel<DungeonMonsterRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart[] segments;

    public DeepEelModel(ModelPart root) {
        super(root);
        this.body = root.getChild("body");
        this.head = this.body.getChild("head");
        this.jaw = this.head.getChild("jaw");
        ModelPart seg1 = this.body.getChild("seg1");
        ModelPart seg2 = seg1.getChild("seg2");
        ModelPart seg3 = seg2.getChild("seg3");
        this.segments = new ModelPart[] {seg1, seg2, seg3, seg3.getChild("tail")};
    }

    @Override
    public void setupAnim(DungeonMonsterRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks;
        float move = Math.max(state.drift, Math.min(1.0f, state.walkAnimationSpeed));
        float freq = 0.12f + move * 0.25f;
        float amp = 0.18f + move * 0.22f;

        // die Welle: jedes Glied etwas später
        float coil = 0.0f;
        float straight = 1.0f;
        float tremble = 0.0f;
        float b = Anim.seconds(state.skills[0], t);
        if (b >= 0.0f && b < 1.4f) {
            tremble = Anim.bump(b, 0.5f, 0.95f, 1.2f);
            straight -= 0.6f * tremble;
            this.body.xRot += -0.35f * tremble;
            this.head.xRot += -0.25f * tremble;
            this.jaw.xRot += 0.6f * tremble;
        }
        float c = Anim.seconds(state.skills[1], t);
        if (c >= 0.0f && c < 1.0f) {
            coil = Anim.bump(c, 0.3f, 0.38f, 0.45f);
            float strike = Anim.bump(c - 0.4f, 0.05f, 0.25f, 0.5f);
            straight -= 0.9f * strike;
            this.jaw.xRot += 0.8f * strike;
            this.head.xRot += 0.15f * strike;
        }
        for (int i = 0; i < this.segments.length; i++) {
            float wave = Mth.sin(t * freq * 2.4f - i * 0.95f) * amp * Math.max(0.0f, straight) * (0.7f + i * 0.15f);
            this.segments[i].yRot += wave + coil * (i % 2 == 0 ? 0.55f : -0.55f);
            if (tremble > 0.0f) {
                this.segments[i].yRot += Mth.sin(t * 3.1f + i * 1.7f) * 0.08f * tremble;
                this.segments[i].xRot += Mth.sin(t * 2.7f + i) * 0.05f * tremble + 0.1f * tremble;
            }
        }
        this.body.yRot += -Mth.sin(t * freq * 2.4f + 0.95f) * amp * 0.5f * straight;
        this.head.yRot += Mth.clamp(state.yRot, -40.0f, 40.0f) * Anim.DEG * 0.6f;
        this.jaw.xRot += 0.05f + Mth.sin(t * 0.1f) * 0.04f;

        // ------------------------------------------------------------ Biss
        float a = Anim.seconds(state.attack, t);
        if (a >= 0.0f && a < 0.45f) {
            float open = Anim.bump(a, 0.1f, 0.13f, 0.2f);
            float snap = Anim.bump(a - 0.14f, 0.04f, 0.1f, 0.28f);
            this.jaw.xRot += 0.8f * open - 0.05f * snap;
            this.head.xRot += -0.2f * open + 0.15f * snap;
            this.body.z += -1.5f * snap;
        }
    }
}
