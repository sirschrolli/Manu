package io.github.sirschrolli.kingdomsatwar.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.entity.ghost.VillageGhost;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Zeichnet die Geister des Geisterdorfs (seit 3.3.11) mit dem Menschen-Modell der Bürger: bleich, halb durchsichtig und von innen
 * leuchtend (auch in finsterer Nacht), eine Handbreit über dem Boden schwebend und sacht auf und ab; das Kind kleiner. Beim Abschied
 * verblassen sie ganz. Texturen aus tools/ghost_textures.py.
 */
public class GhostRenderer extends HumanoidMobRenderer<VillageGhost, CitizenRenderState, CitizenModel> {
    /** Was jeder Geist trägt (wie einst im Leben). */
    private static final int[] PARTS = {
            CitizenModel.CAP | CitizenModel.FEATHER | CitizenModel.POUCH,   // der Schultheiß: die Mütze mit der Feder, der Geldbeutel
            CitizenModel.TALL_HAT | CitizenModel.APRON,                     // die Bäckerin: die hohe Mütze, die Schürze
            CitizenModel.APRON,                                             // der Schmied: die Lederschürze
            CitizenModel.HOOD,                                              // das Kind: die Gugel
            CitizenModel.ROBE,                                              // der Pfarrer: das lange Gewand
    };
    /** So sichtbar ist ein Geist (0 bis 255). */
    private static final int ALPHA = 170;
    /** So groß ist das Kind. */
    private static final float CHILD = 0.62f;

    public GhostRenderer(EntityRendererProvider.Context context) {
        super(context, new CitizenModel(context.bakeLayer(ModModelLayers.CITIZEN)), 0.0f);
    }

    @Override
    public CitizenRenderState createRenderState() {
        return new CitizenRenderState();
    }

    @Override
    public void extractRenderState(VillageGhost ghost, CitizenRenderState state, float partialTicks) {
        super.extractRenderState(ghost, state, partialTicks);
        state.ghostRole = ghost.role();
        state.texture = VillageGhost.texture(state.ghostRole);
        state.parts = PARTS[Mth.clamp(state.ghostRole, 0, PARTS.length - 1)];
        state.feminine = state.ghostRole == VillageGhost.BAKER;
        state.working = false;
        state.hammer = false;
        state.ready = 0.0f;
        int farewell = ghost.farewellTicks();
        state.fade = farewell < 0 ? 1.0f : 1.0f - Mth.clamp((farewell + partialTicks) / VillageGhost.FAREWELL_TICKS, 0.0f, 1.0f);
        state.bob = Mth.sin((ghost.tickCount + partialTicks) * 0.07f + ghost.getId() * 1.7f) * 0.06f;
    }

    @Override
    public Identifier getTextureLocation(CitizenRenderState state) {
        return state.texture != null ? state.texture : VillageGhost.texture(0);
    }

    /** Eine Handbreit über dem Boden, sacht auf und ab; das Kind kleiner. */
    @Override
    protected void scale(CitizenRenderState state, PoseStack poseStack) {
        poseStack.translate(0.0f, -(0.18f + state.bob), 0.0f);
        if (state.ghostRole == VillageGhost.CHILD) {
            poseStack.scale(CHILD, CHILD, CHILD);
        }
        super.scale(state, poseStack);
    }

    @Override
    protected @Nullable RenderType getRenderType(CitizenRenderState state, boolean isBodyVisible, boolean forceTransparent, boolean appearGlowing) {
        if (!isBodyVisible) {
            return super.getRenderType(state, isBodyVisible, forceTransparent, appearGlowing);
        }
        return RenderTypes.entityTranslucent(this.getTextureLocation(state));
    }

    @Override
    protected int getModelTint(CitizenRenderState state) {
        return ARGB.color(Math.round(ALPHA * state.fade), 230, 244, 255);
    }

    /** Er leuchtet von innen. */
    @Override
    protected int getBlockLightLevel(VillageGhost ghost, BlockPos pos) {
        return 15;
    }
}
