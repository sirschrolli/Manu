package io.github.sirschrolli.kingdomsatwar.client.renderer;

import io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.entity.villager.DungeonTrader;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;

/**
 * Zeichnet den Dungeonhändler (seit 3.2.9) mit dem Menschen-Modell der Bürger: violette Gugel, langer Mantel aus fast schwarzem Leder,
 * auf dem Rücken ein Köcher voller Kartenrollen, am Gürtel Geldbeutel und Schlüsselbund; in der Hand eine Seelenlaterne (Texturen aus
 * tools/generate_villagers.py).
 */
public class DungeonTraderRenderer extends HumanoidMobRenderer<DungeonTrader, CitizenRenderState, CitizenModel> {
    /** Was der Händler trägt. */
    public static final int PARTS = CitizenModel.HOOD | CitizenModel.ROBE | CitizenModel.QUIVER | CitizenModel.POUCH;

    public DungeonTraderRenderer(EntityRendererProvider.Context context) {
        super(context, new CitizenModel(context.bakeLayer(ModModelLayers.CITIZEN)), 0.5f);
        this.addLayer(new SkinReliefLayer<>(this));
    }

    @Override
    public CitizenRenderState createRenderState() {
        return new CitizenRenderState();
    }

    @Override
    public void extractRenderState(DungeonTrader trader, CitizenRenderState state, float partialTicks) {
        super.extractRenderState(trader, state, partialTicks);
        state.texture = trader.texture();
        state.parts = PARTS;
        state.feminine = trader.isFeminine();
        state.working = false;
        state.hammer = false;
        state.ready = 0.0f;
        SkinReliefLayer.dress(state);
    }

    @Override
    public Identifier getTextureLocation(CitizenRenderState state) {
        return state.texture != null ? state.texture : DungeonTrader.texture(0);
    }
}
