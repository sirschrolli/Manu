package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.BloodhoundModel;
import io.github.sirschrolli.kingdomsatwar.entity.creature.bloodhound.Bloodhound;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Der Bluthund (3.4.8): drei Gestalten, zahm mit Halsband, die Welpen kleiner. */
public class BloodhoundRenderer extends MobRenderer<Bloodhound, BloodhoundRenderState, BloodhoundModel> {
    private static final String[] LOOKS = {"schwarzloh", "leberloh", "rot"};
    private static final Identifier[] TEXTURES = new Identifier[LOOKS.length];

    static {
        for (int i = 0; i < LOOKS.length; i++) {
            TEXTURES[i] = KingdomsAtWar.id("textures/entity/bloodhound/" + LOOKS[i] + ".png");
        }
    }

    public BloodhoundRenderer(EntityRendererProvider.Context context) {
        super(context, new BloodhoundModel(context.bakeLayer(ModModelLayers.BLOODHOUND)), 0.5f);
    }

    @Override
    public Identifier getTextureLocation(BloodhoundRenderState state) {
        return TEXTURES[Mth.clamp(state.variant, 0, TEXTURES.length - 1)];
    }

    @Override
    protected void scale(BloodhoundRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(state.ageScale, state.ageScale, state.ageScale);
        }
    }

    @Override
    public BloodhoundRenderState createRenderState() {
        return new BloodhoundRenderState();
    }

    @Override
    public void extractRenderState(Bloodhound entity, BloodhoundRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.variant = entity.getVariant();
        state.tame = entity.isTame();
        state.trail = Anim.follow(entity, 0, entity.isTrailing() && !entity.isInSittingPose() ? 1.0f : 0.0f, state.ageInTicks, 5.0f);
        state.sit = Anim.follow(entity, 1, entity.isInSittingPose() ? 1.0f : 0.0f, state.ageInTicks, 6.0f);
        state.angry = Anim.follow(entity, 2, entity.isAggressive() ? 1.0f : 0.0f, state.ageInTicks, 6.0f);
        state.sniff.copyFrom(entity.sniffAnimation);
        state.bay.copyFrom(entity.bayAnimation);
    }
}
