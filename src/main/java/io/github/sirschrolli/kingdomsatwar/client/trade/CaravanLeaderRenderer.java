package io.github.sirschrolli.kingdomsatwar.client.trade;

import io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderState;
import io.github.sirschrolli.kingdomsatwar.client.renderer.SkinReliefLayer;
import io.github.sirschrolli.kingdomsatwar.entity.villager.TravelingMerchant;
import io.github.sirschrolli.kingdomsatwar.trade.CaravanLeader;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;

/**
 * Zeichnet den Karawanenführer (seit 2.3.1) mit dem Menschen-Modell der Bürger, in den Reisekleidern des fahrenden Händlers –
 * aber ohne Kiepe (die Last tragen die Lamas): breiter Hut, Gugel über den Schultern, Umhängetasche und Geldbeutel.
 */
public class CaravanLeaderRenderer extends HumanoidMobRenderer<CaravanLeader, CitizenRenderState, CitizenModel> {
    public static final int PARTS = CitizenModel.BRIM | CitizenModel.CROWN | CitizenModel.HOOD | CitizenModel.SATCHEL | CitizenModel.POUCH;

    public CaravanLeaderRenderer(EntityRendererProvider.Context context) {
        super(context, new CitizenModel(context.bakeLayer(ModModelLayers.CITIZEN)), 0.5f);
        this.addLayer(new SkinReliefLayer<>(this));
    }

    @Override
    public CitizenRenderState createRenderState() {
        return new CitizenRenderState();
    }

    @Override
    public void extractRenderState(CaravanLeader leader, CitizenRenderState state, float partialTicks) {
        super.extractRenderState(leader, state, partialTicks);
        state.texture = TravelingMerchant.texture(leader.getVariant());
        state.parts = PARTS;
        state.feminine = leader.getVariant() == CaravanLeader.VARIANTS - 1;
        state.working = false;
        state.hammer = false;
        state.ready = 0.0f;
        SkinReliefLayer.dress(state);
    }

    @Override
    public Identifier getTextureLocation(CitizenRenderState state) {
        return state.texture != null ? state.texture : TravelingMerchant.texture(0);
    }
}
