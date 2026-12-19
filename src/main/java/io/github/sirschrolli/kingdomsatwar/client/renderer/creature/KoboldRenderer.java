package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.KoboldModel;
import io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.Kobold;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Der Kobold (3.4.2): Seine großen Nachtaugen glühen gelb im Dunkeln, und die Flamme der gestohlenen Fackel in seiner Hand leuchtet
 * (gelb, blau oder grün). Das Modell ist großzügig gebaut und wird verkleinert gezeichnet – der Kobold ist klein.
 */
public class KoboldRenderer extends MobRenderer<Kobold, KoboldRenderState, KoboldModel> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/kobold/kobold.png");
    private static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/kobold/kobold_glow.png"));
    /** So groß wird das Modell gezeichnet. */
    public static final float SCALE = 0.8f;

    public KoboldRenderer(EntityRendererProvider.Context context) {
        super(context, new KoboldModel(context.bakeLayer(ModModelLayers.KOBOLD)), 0.3f);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public Identifier getTextureLocation(KoboldRenderState state) {
        return TEXTURE;
    }

    @Override
    public KoboldRenderState createRenderState() {
        return new KoboldRenderState();
    }

    @Override
    public void extractRenderState(Kobold entity, KoboldRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.torch = entity.torchKind();
        state.sack = Anim.follow(entity, 0, entity.lootFill(), state.ageInTicks, 5.0f);
        state.prowl = Anim.follow(entity, 1, entity.isProwling() ? 1.0f : 0.0f, state.ageInTicks, 6.0f);
        state.dig = Anim.follow(entity, 2, entity.isDigging() ? 1.0f : 0.0f, state.ageInTicks, 8.0f);
        state.carry = Anim.follow(entity, 3, state.torch != Kobold.TORCH_NONE ? 1.0f : 0.0f, state.ageInTicks, 6.0f);
        state.snatch.copyFrom(entity.snatchAnimation);
        state.hit.copyFrom(entity.hitAnimation);
    }

    @Override
    protected void scale(KoboldRenderState state, PoseStack poseStack) {
        poseStack.scale(SCALE, SCALE, SCALE);
    }
}
