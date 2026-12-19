package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.entity.monster.VampireEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Vampir mit glühend roten Augen und einer Rubinbrosche, die im Dunkeln glimmt. */
public class VampireRenderer extends MobRenderer<VampireEntity, VampireRenderState, VampireModel> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/vampire/vampire.png");
    private static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/vampire/vampire_glow.png"));

    public VampireRenderer(EntityRendererProvider.Context context) {
        super(context, new VampireModel(context.bakeLayer(ModModelLayers.VAMPIRE)), 0.5f);
        this.addLayer(new GlowLayer<>(this, state -> GLOW));
    }

    @Override
    public Identifier getTextureLocation(VampireRenderState state) {
        return TEXTURE;
    }

    @Override
    public VampireRenderState createRenderState() {
        return new VampireRenderState();
    }

    @Override
    public void extractRenderState(VampireEntity entity, VampireRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.bite.copyFrom(entity.biteAnimation);
        state.vanish.copyFrom(entity.vanishAnimation);
        state.appear.copyFrom(entity.appearAnimation);
        state.hunt = Anim.follow(entity, 0, entity.isAggressive() ? 1.0f : 0.0f, state.ageInTicks, 6.0f);
    }
}
