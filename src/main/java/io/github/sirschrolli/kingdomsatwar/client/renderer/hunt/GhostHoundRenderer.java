package io.github.sirschrolli.kingdomsatwar.client.renderer.hunt;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.CreatureRenderState;
import io.github.sirschrolli.kingdomsatwar.entity.hunt.GhostHoundEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Die Geisterhunde der Wilden Jagd (3.5.2): das Modell aus {@code tools/entitygen/models/ghost_hound.py}, fahl und halb
 * durchscheinend, Augen und Nebel leuchten. Sie laufen im gestreckten Galopp durch die Luft, die Rute weht, beim Biss schnappt das
 * Maul auf; beim Erscheinen werden sie sichtbar, beim Abzug und im Tod verwehen sie.
 */
public class GhostHoundRenderer extends MobRenderer<GhostHoundEntity, CreatureRenderState, GhostHoundRenderer.Model> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/ghost_hound/ghost_hound.png");
    private static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/ghost_hound/ghost_hound_glow.png"));
    private static final RenderType SHEEN = RenderTypes.eyes(TEXTURE);

    public static class State extends CreatureRenderState {
        public float gallop;
        public float fade = 1.0f;
    }

    public static final class Model extends EntityModel<CreatureRenderState> {
        private final ModelPart body;
        private final ModelPart neck;
        private final ModelPart head;
        private final ModelPart jaw;
        private final ModelPart earL;
        private final ModelPart earR;
        private final ModelPart tail;
        private final ModelPart tailTip;
        private final ModelPart lf;
        private final ModelPart rf;
        private final ModelPart lh;
        private final ModelPart rh;
        private final ModelPart lhShin;
        private final ModelPart rhShin;

        public Model(ModelPart root) {
            super(root, RenderTypes::entityTranslucent);
            this.body = root.getChild("body");
            this.neck = this.body.getChild("neck");
            this.head = this.neck.getChild("head");
            this.jaw = this.head.getChild("jaw");
            this.earL = this.head.getChild("ear_l");
            this.earR = this.head.getChild("ear_r");
            this.tail = this.body.getChild("tail");
            this.tailTip = this.tail.getChild("tail_tip");
            this.lf = root.getChild("left_front_leg");
            this.rf = root.getChild("right_front_leg");
            this.lh = root.getChild("left_hind_leg");
            this.rh = root.getChild("right_hind_leg");
            this.lhShin = this.lh.getChild("left_hind_shin");
            this.rhShin = this.rh.getChild("right_hind_shin");
        }

        @Override
        public void setupAnim(CreatureRenderState state) {
            super.setupAnim(state);
            float t = state.ageInTicks;
            float gallop = state instanceof State s ? s.gallop : 0.6f;
            float k = 0.4f + 0.6f * gallop;
            float p = t * (0.55f + 0.3f * gallop);
            // gestreckter Galopp: vorn und hinten weit auseinander, dann unter dem Leib zusammen
            this.lf.xRot += Mth.sin(p) * 1.0f * k;
            this.rf.xRot += Mth.sin(p + 0.35f) * 1.0f * k;
            this.lh.xRot += Mth.sin(p + Mth.PI) * 0.9f * k;
            this.rh.xRot += Mth.sin(p + Mth.PI + 0.35f) * 0.9f * k;
            this.lhShin.xRot += Math.max(0.0f, Mth.cos(p)) * 0.6f * k;
            this.rhShin.xRot += Math.max(0.0f, Mth.cos(p + 0.35f)) * 0.6f * k;
            this.body.xRot += Mth.sin(p) * 0.08f * k;
            this.body.y += Mth.cos(p * 2.0f) * 0.6f * k;
            this.neck.xRot += 0.25f * gallop + Mth.sin(p + 0.6f) * 0.08f * k;
            this.head.xRot -= 0.15f * gallop;
            this.earL.xRot -= 0.25f * gallop;
            this.earR.xRot -= 0.25f * gallop;
            this.tail.xRot -= 0.5f * gallop;
            this.tail.yRot += Mth.sin(t * 0.3f) * 0.15f;
            this.tailTip.yRot += Mth.sin(t * 0.3f - 0.8f) * 0.25f;
            this.head.yRot += Mth.clamp(state.yRot, -40.0f, 40.0f) * Anim.DEG * 0.6f;
            float bite = Anim.seconds(state.attack, t);
            if (bite >= 0.0f) {
                float a = Anim.bump(bite, 0.06f, 0.12f, 0.3f);
                this.jaw.xRot += 0.7f * a;
                this.neck.xRot += 0.25f * a;
            }
        }
    }

    public GhostHoundRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModModelLayers.GHOST_HOUND)), 0.0f);
        this.addLayer(new Glow(this));
    }

    static final class Glow extends RenderLayer<CreatureRenderState, Model> {
        Glow(RenderLayerParent<CreatureRenderState, Model> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, CreatureRenderState state, float yRot, float xRot) {
            if (state.isInvisible) {
                return;
            }
            float fade = Mth.clamp(state instanceof State s ? s.fade : 1.0f, 0.0f, 1.0f);
            collector.order(1).submitModel(this.getParentModel(), state, poseStack, SHEEN, light, OverlayTexture.NO_OVERLAY,
                    ARGB.color(Math.round(fade * 0.4f * 255.0f), 0xD0F0FF), null, state.outlineColor);
            collector.order(2).submitModel(this.getParentModel(), state, poseStack, GLOW, light, OverlayTexture.NO_OVERLAY,
                    ARGB.color(Math.round(fade * 255.0f), 0xFFFFFF), null, state.outlineColor);
        }
    }

    @Override
    public Identifier getTextureLocation(CreatureRenderState state) {
        return TEXTURE;
    }

    @Override
    public CreatureRenderState createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GhostHoundEntity entity, CreatureRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.attack.copyFrom(entity.biteAnimation);
        if (state instanceof State s) {
            s.gallop = entity.gallop(partialTicks);
            float death = state.deathTime > 0.0f ? Mth.clamp(1.0f - state.deathTime / 20.0f, 0.0f, 1.0f) : 1.0f;
            s.fade = entity.fade(partialTicks) * death;
        }
    }

    @Override
    protected void setupRotations(CreatureRenderState state, PoseStack poseStack, float bodyRot, float entityScale) {
        float death = state.deathTime;
        state.deathTime = 0.0f;
        super.setupRotations(state, poseStack, bodyRot, entityScale);
        state.deathTime = death;
    }

    @Override
    protected @Nullable RenderType getRenderType(CreatureRenderState state, boolean isBodyVisible, boolean forceTransparent, boolean appearGlowing) {
        if (!isBodyVisible && !forceTransparent && !appearGlowing) {
            return null;
        }
        return appearGlowing && !isBodyVisible ? RenderTypes.outline(TEXTURE) : RenderTypes.entityTranslucent(TEXTURE);
    }

    @Override
    protected int getModelTint(CreatureRenderState state) {
        float fade = state instanceof State s ? s.fade : 1.0f;
        return ARGB.color(Math.round(Mth.clamp(fade, 0.0f, 1.0f) * 225.0f), 0xFFFFFF);
    }

    @Override
    protected int getBlockLightLevel(GhostHoundEntity entity, BlockPos pos) {
        return 15;
    }
}
