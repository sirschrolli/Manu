package io.github.sirschrolli.kingdomsatwar.client.renderer;

import io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.inn.TravelerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;

/**
 * Zeichnet die Reisenden der Herbergen (seit 3.2.12) mit dem Menschen-Modell der Bürger (Texturen aus tools/generate_travelers.py):
 * <ul>
 *   <li>der Pilger mit breitkrempigem Pilgerhut, langem Pilgermantel und der Pilgertasche;</li>
 *   <li>der Kaufmann mit Barett und langer Feder, der knielangen Schaube und dem prallen Geldbeutel;</li>
 *   <li>der Söldner mit dem Eisenhut über der Kettenhaube, dem Gambeson und einem Beutel am Gürtel – angeworben trägt er sein Schwert
 *   in der Hand.</li>
 * </ul>
 */
public class TravelerRenderer extends HumanoidMobRenderer<TravelerEntity, CitizenRenderState, CitizenModel> {
    /** Was der Pilger trägt. */
    public static final int PILGRIM = CitizenModel.BRIM | CitizenModel.CROWN | CitizenModel.ROBE | CitizenModel.SATCHEL;
    /** Was der Kaufmann trägt. */
    public static final int MERCHANT = CitizenModel.CAP | CitizenModel.FEATHER | CitizenModel.ROBE | CitizenModel.POUCH;
    /** Was der Söldner trägt. */
    public static final int MERCENARY = CitizenModel.BRIM | CitizenModel.CROWN | CitizenModel.POUCH;
    /** Was auf dem Kopf sitzt (im Bett nicht). */
    private static final int HATS = CitizenModel.BRIM | CitizenModel.CROWN | CitizenModel.CAP | CitizenModel.FEATHER;

    public TravelerRenderer(EntityRendererProvider.Context context) {
        super(context, new CitizenModel(context.bakeLayer(ModModelLayers.CITIZEN)), 0.5f);
        this.addLayer(new SkinReliefLayer<>(this));
    }

    /** Die Zusatzteile einer Art. */
    public static int parts(TravelerEntity.Kind kind) {
        return switch (kind) {
            case PILGRIM -> PILGRIM;
            case MERCHANT -> MERCHANT;
            case MERCENARY -> MERCENARY;
        };
    }

    @Override
    public CitizenRenderState createRenderState() {
        return new CitizenRenderState();
    }

    @Override
    public void extractRenderState(TravelerEntity traveler, CitizenRenderState state, float partialTicks) {
        super.extractRenderState(traveler, state, partialTicks);
        state.texture = traveler.texture();
        // zum Schlafen nimmt er den Hut ab
        state.parts = traveler.isSleeping() ? parts(traveler.kind()) & ~HATS : parts(traveler.kind());
        state.feminine = traveler.isFeminine();
        state.working = false;
        state.hammer = false;
        state.ready = 0.0f;
        SkinReliefLayer.dress(state);
    }

    @Override
    public Identifier getTextureLocation(CitizenRenderState state) {
        return state.texture != null ? state.texture : TravelerEntity.texture(TravelerEntity.Kind.PILGRIM, 0);
    }
}
