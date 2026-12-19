package io.github.sirschrolli.kingdomsatwar.client.renderer.miniboss;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.end.LeerwandlerModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.end.EndRenderers;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.GlowLayer;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.ChorusWardenEntity;
import net.minecraft.client.model.monster.enderman.EndermanModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Der Gartenhüter: das Modell der Leerwandler in seinem eigenen Bild (Chorusviolett, Blüten in den Rissen), Augen, Sterne
 * und Kristalle leuchten; im Kampf klafft sein Kiefer und er zittert wie ein zorniger Enderman.
 */
public class ChorusWardenRenderer extends MobRenderer<ChorusWardenEntity, EndermanRenderState, EndermanModel<EndermanRenderState>> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/enderman/gartenhueter.png");
    private static final RenderType GLOW = RenderTypes.eyes(KingdomsAtWar.id("textures/entity/enderman/gartenhueter_glow.png"));

    private final RandomSource random = RandomSource.create();

    public ChorusWardenRenderer(EntityRendererProvider.Context context) {
        super(context, new LeerwandlerModel(context.bakeLayer(EndRenderers.LEERWANDLER)), 0.6f);
        this.addLayer(new GlowLayer<>(this, state -> GLOW));
    }

    @Override
    public Vec3 getRenderOffset(EndermanRenderState state) {
        Vec3 offset = super.getRenderOffset(state);
        if (state.isCreepy) {
            double d = 0.02 * state.scale;
            return offset.add(this.random.nextGaussian() * d, 0.0, this.random.nextGaussian() * d);
        }
        return offset;
    }

    @Override
    public Identifier getTextureLocation(EndermanRenderState state) {
        return TEXTURE;
    }

    @Override
    public EndermanRenderState createRenderState() {
        return new EndermanRenderState();
    }

    @Override
    public void extractRenderState(ChorusWardenEntity entity, EndermanRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, this.itemModelResolver);
        state.isCreepy = entity.isCreepy();
        state.carriedBlock.clear();
    }
}
