package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.TrufflePigModel;
import io.github.sirschrolli.kingdomsatwar.entity.creature.trufflepig.TrufflePig;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Das Trüffelschwein (3.4.7): drei Gestalten, zahm mit Geschirr, die Ferkel kleiner. */
public class TrufflePigRenderer extends MobRenderer<TrufflePig, TrufflePigRenderState, TrufflePigModel> {
    private static final String[] LOOKS = {"rotbraun", "schwarz", "gefleckt"};
    private static final Identifier[] TEXTURES = new Identifier[LOOKS.length];

    static {
        for (int i = 0; i < LOOKS.length; i++) {
            TEXTURES[i] = KingdomsAtWar.id("textures/entity/truffle_pig/" + LOOKS[i] + ".png");
        }
    }

    public TrufflePigRenderer(EntityRendererProvider.Context context) {
        super(context, new TrufflePigModel(context.bakeLayer(ModModelLayers.TRUFFLE_PIG)), 0.55f);
    }

    @Override
    public Identifier getTextureLocation(TrufflePigRenderState state) {
        return TEXTURES[Mth.clamp(state.variant, 0, TEXTURES.length - 1)];
    }

    @Override
    protected void scale(TrufflePigRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(state.ageScale, state.ageScale, state.ageScale);
        }
    }

    @Override
    public TrufflePigRenderState createRenderState() {
        return new TrufflePigRenderState();
    }

    @Override
    public void extractRenderState(TrufflePig entity, TrufflePigRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.variant = entity.getVariant();
        state.tame = entity.isTame();
        state.dig = Anim.follow(entity, 0, entity.isDigging() ? 1.0f : 0.0f, state.ageInTicks, 6.0f);
        state.sit = Anim.follow(entity, 1, entity.isInSittingPose() ? 1.0f : 0.0f, state.ageInTicks, 6.0f);
        state.sniff.copyFrom(entity.sniffAnimation);
        state.found.copyFrom(entity.foundAnimation);
    }
}
