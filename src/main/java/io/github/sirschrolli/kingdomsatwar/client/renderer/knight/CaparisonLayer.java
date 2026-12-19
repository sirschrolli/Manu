package io.github.sirschrolli.kingdomsatwar.client.renderer.knight;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.knight.Bardings;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EquineRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/**
 * Zeichnet die Schabracke über einem gefärbten Rossharnisch der Mod (seit 2.5.1): das Tuch in der Farbe des Färbens, darüber der
 * goldene Saum mit den Lilien (ungefärbt).
 */
public class CaparisonLayer<S extends EquineRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M> {
    private static final Identifier CLOTH = KingdomsAtWar.id("textures/entity/caparison/caparison.png");
    private static final Identifier TRIM = KingdomsAtWar.id("textures/entity/caparison/caparison_trim.png");

    private final CaparisonModel model;

    public CaparisonLayer(RenderLayerParent<S, M> parent, EntityModelSet models) {
        super(parent);
        this.model = new CaparisonModel(models.bakeLayer(CaparisonModel.LAYER));
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
        int color = Bardings.caparison(state.bodyArmorItem);
        if (color < 0) {
            return;
        }
        coloredCutoutModelCopyLayerRender(this.model, CLOTH, poseStack, collector, light, state, ARGB.opaque(color), 3);
        coloredCutoutModelCopyLayerRender(this.model, TRIM, poseStack, collector, light, state, -1, 4);
    }
}
