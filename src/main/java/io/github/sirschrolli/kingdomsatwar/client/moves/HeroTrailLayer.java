package io.github.sirschrolli.kingdomsatwar.client.moves;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RulerRenderer;

import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** Die Spur, die eine schnelle Klinge in die Luft zeichnet (seit 2.0), wie bei den Herrschern der Reiche – nur zarter. */
public final class HeroTrailLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    static final int STEEL = 0xEEF4FF;
    /** Der Himmelsspeer zieht Sternenlicht hinter sich her, die Lichtklinge Gold. */
    static final int HEAVEN = 0xA8DCFF;
    static final int LIGHT = 0xFFDC84;

    public HeroTrailLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        HeroPose hero = HeroMoves.of(state);
        if (hero == null || hero.ribbon == null || state.isInvisible) {
            return;
        }
        pose.pushPose();
        this.getParentModel().root().translateAndRotate(pose);
        RulerRenderer.trails(hero.blade(), hero.trail, pose, collector);
        pose.popPose();
    }
}
