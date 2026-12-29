package io.github.sirschrolli.kingdomsatwar.client.renderer;

import io.github.sirschrolli.kingdomsatwar.campfire.WandererEntity;
import io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * Zeichnet den Wanderer vom Lagerfeuer (seit 3.7.9) mit dem Menschen-Modell der Bürger (Texturen aus tools/generate_travelers.py): Gugel mit
 * zurückgeschlagener Kapuze, langer Reisemantel, die Tasche mit der Kartenrolle. Am Feuer sitzt er auf dem Boden, die Beine ausgestreckt.
 */
public class WandererRenderer extends HumanoidMobRenderer<WandererEntity, CitizenRenderState, CitizenModel> {
    /** Was der Wanderer trägt. */
    public static final int PARTS = CitizenModel.HOOD | CitizenModel.ROBE | CitizenModel.SATCHEL;
    /** So tief sitzt er (das Sitzen der Reiter, nur ohne Pferd darunter). */
    private static final Vec3 SITTING = new Vec3(0.0, -0.62, 0.0);

    public WandererRenderer(EntityRendererProvider.Context context) {
        super(context, new CitizenModel(context.bakeLayer(ModModelLayers.CITIZEN)), 0.5f);
        this.addLayer(new SkinReliefLayer<>(this));
    }

    @Override
    public CitizenRenderState createRenderState() {
        return new CitizenRenderState();
    }

    @Override
    public void extractRenderState(WandererEntity wanderer, CitizenRenderState state, float partialTicks) {
        super.extractRenderState(wanderer, state, partialTicks);
        state.texture = wanderer.texture();
        state.parts = PARTS;
        state.feminine = wanderer.isFeminine();
        state.working = false;
        state.hammer = false;
        state.ready = 0.0f;
        if (wanderer.isSitting()) {
            state.isPassenger = true;
        }
        SkinReliefLayer.dress(state);
    }

    @Override
    public Vec3 getRenderOffset(CitizenRenderState state) {
        return state.isPassenger ? SITTING : super.getRenderOffset(state);
    }

    @Override
    public Identifier getTextureLocation(CitizenRenderState state) {
        return state.texture != null ? state.texture : WandererEntity.texture(0);
    }
}
