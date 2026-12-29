package io.github.sirschrolli.kingdomsatwar.client.renderer;

import io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.entity.villager.Archaeologist;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;

/**
 * Zeichnet den Archäologen (seit 3.3.9) mit dem Menschen-Modell der Bürger: der Tropenhelm (Krempe und Kopf des Huts), die
 * Umhängetasche und der Beutel am Gürtel; in der Hand der Pinsel (Texturen aus tools/generate_villagers.py).
 */
public class ArchaeologistRenderer extends HumanoidMobRenderer<Archaeologist, CitizenRenderState, CitizenModel> {
    /** Was der Archäologe trägt. */
    public static final int PARTS = CitizenModel.BRIM | CitizenModel.CROWN | CitizenModel.SATCHEL | CitizenModel.POUCH;

    public ArchaeologistRenderer(EntityRendererProvider.Context context) {
        super(context, new CitizenModel(context.bakeLayer(ModModelLayers.CITIZEN)), 0.5f);
        this.addLayer(new SkinReliefLayer<>(this));
    }

    @Override
    public CitizenRenderState createRenderState() {
        return new CitizenRenderState();
    }

    @Override
    public void extractRenderState(Archaeologist archaeologist, CitizenRenderState state, float partialTicks) {
        super.extractRenderState(archaeologist, state, partialTicks);
        state.texture = archaeologist.texture();
        state.parts = PARTS;
        state.feminine = archaeologist.isFeminine();
        state.working = false;
        state.hammer = false;
        state.ready = 0.0f;
        SkinReliefLayer.dress(state);
    }

    @Override
    public Identifier getTextureLocation(CitizenRenderState state) {
        return state.texture != null ? state.texture : Archaeologist.texture(0);
    }
}
