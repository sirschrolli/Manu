package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.YetiModel;
import io.github.sirschrolli.kingdomsatwar.entity.creature.yeti.Yeti;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Der Yeti (3.4.3): Seine kleinen, tief liegenden Augen glühen eisblau – im Schneesturm sieht man sie zuerst. */
public class YetiRenderer extends MobRenderer<Yeti, YetiRenderState, YetiModel> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/yeti/yeti.png");
    private static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/yeti/yeti_glow.png"));

    public YetiRenderer(EntityRendererProvider.Context context) {
        super(context, new YetiModel(context.bakeLayer(ModModelLayers.YETI)), 1.0f);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public Identifier getTextureLocation(YetiRenderState state) {
        return TEXTURE;
    }

    @Override
    public YetiRenderState createRenderState() {
        return new YetiRenderState();
    }

    @Override
    public void extractRenderState(Yeti entity, YetiRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.holding = Anim.follow(entity, 0, entity.isHolding() ? 1.0f : 0.0f, state.ageInTicks, 9.0f);
        state.roar.copyFrom(entity.roarAnimation);
        state.slam.copyFrom(entity.slamAnimation);
        state.grab.copyFrom(entity.grabAnimation);
        state.hurl.copyFrom(entity.throwAnimation);
    }
}
