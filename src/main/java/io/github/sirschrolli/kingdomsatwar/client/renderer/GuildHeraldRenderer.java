package io.github.sirschrolli.kingdomsatwar.client.renderer;

import io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.entity.villager.GuildHerald;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;

/**
 * Zeichnet den Gildenherold (seit 2.0) mit dem Menschen-Modell der Bürger: Kappe mit weißer Feder, blauer Wappenrock mit
 * goldener Raute, Umhängetasche voller Aushänge (Texturen aus tools/generate_villagers.py).
 */
public class GuildHeraldRenderer extends HumanoidMobRenderer<GuildHerald, CitizenRenderState, CitizenModel> {
    /** Was der Herold trägt. */
    public static final int PARTS = CitizenModel.CAP | CitizenModel.FEATHER | CitizenModel.SATCHEL;

    public GuildHeraldRenderer(EntityRendererProvider.Context context) {
        super(context, new CitizenModel(context.bakeLayer(ModModelLayers.CITIZEN)), 0.5f);
        this.addLayer(new SkinReliefLayer<>(this));
    }

    @Override
    public CitizenRenderState createRenderState() {
        return new CitizenRenderState();
    }

    @Override
    public void extractRenderState(GuildHerald herald, CitizenRenderState state, float partialTicks) {
        super.extractRenderState(herald, state, partialTicks);
        state.texture = herald.texture();
        state.parts = PARTS;
        state.feminine = herald.isFeminine();
        state.working = false;
        state.hammer = false;
        state.ready = 0.0f;
        SkinReliefLayer.dress(state);
    }

    @Override
    public Identifier getTextureLocation(CitizenRenderState state) {
        return state.texture != null ? state.texture : GuildHerald.texture(0);
    }
}
