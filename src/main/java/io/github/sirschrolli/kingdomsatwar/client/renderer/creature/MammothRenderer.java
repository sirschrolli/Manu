package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.MammothModel;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mammoth.Mammoth;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** Das Mammut (3.4.4): Sattel und Packtaschen sichtbar, wenn es sie trägt; die Kälber kleiner und ohne Stoßzähne. */
public class MammothRenderer extends MobRenderer<Mammoth, MammothRenderState, MammothModel> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/mammoth/mammoth.png");

    public MammothRenderer(EntityRendererProvider.Context context) {
        super(context, new MammothModel(context.bakeLayer(ModModelLayers.MAMMOTH)), 1.4f);
    }

    @Override
    public Identifier getTextureLocation(MammothRenderState state) {
        return TEXTURE;
    }

    @Override
    protected void scale(MammothRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(state.ageScale, state.ageScale, state.ageScale);
        }
    }

    @Override
    public MammothRenderState createRenderState() {
        return new MammothRenderState();
    }

    @Override
    public void extractRenderState(Mammoth entity, MammothRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.saddled = entity.isSaddled();
        state.chested = entity.hasChest();
        state.eat = entity.getEatAnim(partialTicks);
        state.charge = Anim.follow(entity, 0, entity.isCharging() ? 1.0f : 0.0f, state.ageInTicks, 5.0f);
        state.trumpet.copyFrom(entity.trumpetAnimation);
        state.stomp.copyFrom(entity.stompAnimation);
    }
}
