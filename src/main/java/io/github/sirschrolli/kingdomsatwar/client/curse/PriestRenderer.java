package io.github.sirschrolli.kingdomsatwar.client.curse;

import io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.renderer.CitizenRenderState;
import io.github.sirschrolli.kingdomsatwar.client.renderer.SkinReliefLayer;
import io.github.sirschrolli.kingdomsatwar.curse.PriestEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;

/**
 * Zeichnet den Priester (seit 3.6.3) mit dem Menschen-Modell der Bürger: eine lange schwarze Soutane bis zu den Füßen, weißer Kragen,
 * violette Stola, Kordelgürtel; die Priesterin dazu mit einer Gugel. Im Stehen faltet er die Hände, um einen Fluch zu lösen, hebt er sie
 * (Texturen aus tools/priest_textures.py).
 */
public class PriestRenderer extends HumanoidMobRenderer<PriestEntity, CitizenRenderState, CitizenModel> {
    public PriestRenderer(EntityRendererProvider.Context context) {
        super(context, new CitizenModel(context.bakeLayer(ModModelLayers.CITIZEN)), 0.5f);
        this.addLayer(new SkinReliefLayer<>(this));
    }

    @Override
    public CitizenRenderState createRenderState() {
        return new CitizenRenderState();
    }

    @Override
    public void extractRenderState(PriestEntity priest, CitizenRenderState state, float partialTicks) {
        super.extractRenderState(priest, state, partialTicks);
        state.texture = priest.texture();
        state.feminine = priest.isFeminine();
        state.parts = CitizenModel.ROBE | (state.feminine ? CitizenModel.HOOD : 0);
        state.working = false;
        state.hammer = false;
        state.ready = 0.0f;
        float walk = Math.min(1.0f, state.walkAnimationSpeed * 2.5f);
        state.blessing = Anim.follow(priest, 0, priest.isBlessing() ? 1.0f : 0.0f, state.ageInTicks, 6.0f);
        state.folded = Anim.follow(priest, 1, priest.isBlessing() ? 0.0f : 1.0f - walk, state.ageInTicks, 5.0f);
        SkinReliefLayer.dress(state);
    }

    @Override
    public Identifier getTextureLocation(CitizenRenderState state) {
        return state.texture != null ? state.texture : PriestEntity.texture(0);
    }
}
