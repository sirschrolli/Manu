package io.github.sirschrolli.kingdomsatwar.client.renderer.festival;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.context.ContextKey;

/** Die Königskrone auf dem Kopf eines Spielers (seit 2.0): Reif, Hermelin, acht Zacken, Bügel und roter Samt, aus tools/kueche/kroenung.py. */
public class RoyalCrownLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public static final ContextKey<ItemStackRenderState> CROWN = new ContextKey<>(KingdomsAtWar.id("royal_crown"));
    /** So viel kleiner als gebaut sitzt sie auf einem Kopf: in der Breite und in der Höhe. */
    public static final float WIDE = 0.385f;
    public static final float HIGH = 0.315f;

    public RoyalCrownLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        ItemStackRenderState crown = state.getRenderData(CROWN);
        if (crown == null || crown.isEmpty() || state.isInvisible) {
            return;
        }
        pose.pushPose();
        this.getParentModel().head.translateAndRotate(pose);
        pose.translate(0.0f, -7.55f / 16.0f, 0.0f);
        pose.rotate(Axis.ZP.rotationDegrees(180.0f));
        pose.scale(WIDE, HIGH, WIDE);
        pose.translate(0.0f, 0.5f, 0.0f);
        crown.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
    }
}
