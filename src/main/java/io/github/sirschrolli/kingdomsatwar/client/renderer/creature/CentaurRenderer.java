package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.CentaurModel;
import io.github.sirschrolli.kingdomsatwar.entity.creature.centaur.Centaur;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Der Zentaur (3.4.6): fünf Gestalten, der Bogen in der Hand (wie bei Minecraft gezeichnet, mit gespannter Sehne). */
public class CentaurRenderer extends MobRenderer<Centaur, CentaurRenderState, CentaurModel> {
    private static final String[] LOOKS = {"fuchs", "rappe", "schimmel", "falbe", "schecke"};
    private static final Identifier[] TEXTURES = new Identifier[LOOKS.length];

    static {
        for (int i = 0; i < LOOKS.length; i++) {
            TEXTURES[i] = KingdomsAtWar.id("textures/entity/centaur/" + LOOKS[i] + ".png");
        }
    }

    public CentaurRenderer(EntityRendererProvider.Context context) {
        super(context, new CentaurModel(context.bakeLayer(ModModelLayers.CENTAUR)), 0.9f);
        this.addLayer(new ItemInHandLayer<>(this));
    }

    @Override
    public Identifier getTextureLocation(CentaurRenderState state) {
        return TEXTURES[Mth.clamp(state.variant, 0, TEXTURES.length - 1)];
    }

    @Override
    public CentaurRenderState createRenderState() {
        return new CentaurRenderState();
    }

    @Override
    public void extractRenderState(Centaur entity, CentaurRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        ArmedEntityRenderState.extractArmedEntityRenderState(entity, state, this.itemModelResolver, partialTicks);
        state.variant = entity.getVariant();
        boolean aiming = entity.isAggressive() && entity.isHoldingBow();
        state.aim = Anim.follow(entity, 0, aiming ? 1.0f : 0.0f, state.ageInTicks, 6.0f);
        state.draw = entity.isUsingItem() ? Math.min(1.0f, entity.getTicksUsingItem(partialTicks) / 20.0f) : 0.0f;
        state.gallop = Anim.follow(entity, 1, state.walkAnimationSpeed > 0.5f ? 1.0f : 0.0f, state.ageInTicks, 4.0f);
        state.kick.copyFrom(entity.kickAnimation);
    }
}
