package io.github.sirschrolli.kingdomsatwar.client.renderer.dungeon;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Manuel der Dungeon Master (seit 3.2.8): Augen, Würfel, Knöpfe und die Würfel auf Gürtel und Hut leuchten sanft; unter der Natürlichen
 * Zwanzig schimmert alles golden. Am Tor und am Ende des Dungeons steht sein Name über ihm. Im Tod kippt er nicht um – er sinkt in die
 * Knie und vergeht am Ende in violettem Rauch (er wird durchsichtig).
 */
public class DungeonMasterRenderer extends MobRenderer<DungeonMasterEntity, DungeonMasterRenderState, DungeonMasterModel> {
    public static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/dungeon_master/dungeon_master.png");
    public static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/dungeon_master/dungeon_master_glow.png"));
    /** So weit ist sein Name zu lesen, solange er nicht kämpft. */
    private static final double NAME_RANGE = 20.0;

    public DungeonMasterRenderer(EntityRendererProvider.Context context) {
        super(context, new DungeonMasterModel(context.bakeLayer(DungeonRenderers.DUNGEON_MASTER)), 0.6f);
        this.addLayer(new GlowLayer(this));
    }

    /** Die leuchtenden Teile, sanft atmend; unter der Natürlichen Zwanzig ein zweites Mal in Gold. */
    static final class GlowLayer extends RenderLayer<DungeonMasterRenderState, DungeonMasterModel> {
        GlowLayer(RenderLayerParent<DungeonMasterRenderState, DungeonMasterModel> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, DungeonMasterRenderState state, float yRot, float xRot) {
            if (state.isInvisible) {
                return;
            }
            float time = state.ageInTicks;
            float glow = (0.84f + Mth.sin(time * 0.11f) * 0.1f + Mth.sin(time * 0.53f) * 0.04f) * fade(state);
            collector.order(1).submitModel(this.getParentModel(), state, poseStack, GLOW, light, OverlayTexture.NO_OVERLAY,
                    ARGB.color(Math.round(Mth.clamp(glow, 0.0f, 1.0f) * 255.0f), 0xFFFFFF), null, state.outlineColor);
            if (state.rage && state.deathTime <= 0.0f) {
                float shine = 0.5f + Mth.sin(time * 0.35f) * 0.25f;
                collector.order(2).submitModel(this.getParentModel(), state, poseStack, GLOW, light, OverlayTexture.NO_OVERLAY,
                        ARGB.color(Math.round(shine * 255.0f), 0xFFD35A), null, state.outlineColor);
            }
        }
    }

    /** Im Sterben: das letzte Viertel wird er durchsichtig (er vergeht in Rauch). */
    static float fade(DungeonMasterRenderState state) {
        if (state.deathTime <= 0.0f) {
            return 1.0f;
        }
        float d = Mth.clamp(state.deathTime / DungeonMasterEntity.DEATH_TICKS, 0.0f, 1.0f);
        return d < 0.75f ? 1.0f : 1.0f - (d - 0.75f) / 0.25f;
    }

    @Override
    public Identifier getTextureLocation(DungeonMasterRenderState state) {
        return TEXTURE;
    }

    @Override
    protected @Nullable RenderType getRenderType(DungeonMasterRenderState state, boolean isBodyVisible, boolean forceTransparent,
            boolean appearGlowing) {
        if (!isBodyVisible && !forceTransparent && !appearGlowing) {
            return null;
        }
        return appearGlowing && !isBodyVisible ? RenderTypes.outline(TEXTURE) : RenderTypes.entityTranslucent(TEXTURE);
    }

    @Override
    protected int getModelTint(DungeonMasterRenderState state) {
        return ARGB.color(Math.round(fade(state) * 255.0f), 0xFFFFFF);
    }

    @Override
    public DungeonMasterRenderState createRenderState() {
        return new DungeonMasterRenderState();
    }

    @Override
    public void extractRenderState(DungeonMasterEntity entity, DungeonMasterRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.mode = entity.mode().ordinal();
        state.attack = entity.currentAttack().ordinal();
        state.attackTime = entity.attackTime(partialTicks);
        state.rage = entity.raging();
        state.speed = (float) entity.getDeltaMovement().horizontalDistance();
        if (entity.deathTime > 0) {
            state.hasRedOverlay = false;
        }
    }

    /** Am Tor und am Ende des Dungeons steht sein Name über ihm (im Kampf zeigt ihn die Bossleiste). */
    @Override
    protected boolean shouldShowName(DungeonMasterEntity entity, double distanceSquared) {
        if (entity.mode() != DungeonMasterEntity.Mode.BOSS && distanceSquared < NAME_RANGE * NAME_RANGE && !entity.isInvisible()) {
            return true;
        }
        return super.shouldShowName(entity, distanceSquared);
    }

    /** Er kippt im Tod nicht um, er sinkt in die Knie (siehe {@link DungeonMasterModel}). */
    @Override
    protected float getFlipDegrees() {
        return 0.0f;
    }

    @Override
    protected int getBlockLightLevel(DungeonMasterEntity entity, BlockPos pos) {
        return Math.max(7, super.getBlockLightLevel(entity, pos));
    }

    @Override
    protected float getShadowStrength(DungeonMasterRenderState state) {
        return 0.5f;
    }
}
