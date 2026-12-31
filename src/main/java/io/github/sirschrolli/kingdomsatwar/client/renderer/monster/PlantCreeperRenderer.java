package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastAnimator;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModel;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastRenderer;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastShape;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperAct;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Kriecher (seit 2.0): elf ganz verschiedene Körper, jeder aus Tausenden kleiner Vierecke geformt ({@link BeastShape}), jeder mit eigenen Bewegungen
 * ({@link BeastAnimator}). Weißes Blinken und die Blitz-Aura kennt man von Minecraft.
 */
public class PlantCreeperRenderer extends BeastRenderer<PlantCreeper, PlantCreeperRenderState> {
    private static final Identifier AURA = Identifier.withDefaultNamespace("textures/entity/creeper/creeper_armor.png");
    private static final float[] SHADOWS = {0.6f, 0.55f, 0.8f, 0.6f, 0.65f, 0.8f, 0.65f, 0.8f, 0.6f, 0.55f, 0.5f};

    public PlantCreeperRenderer(EntityRendererProvider.Context context) {
        super(context, new PlantCreeperRenderState(), 0.6f);
        this.addLayer(new Aura());
    }

    @Override
    public PlantCreeperRenderState createRenderState() {
        return new PlantCreeperRenderState();
    }

    @Override
    protected BeastShape shape(PlantCreeper mob) {
        return BeastShape.of("kriecher_" + mob.getLook().id());
    }

    @Override
    protected void animate(PlantCreeper mob, PlantCreeperRenderState state, BeastAnimator.Input in, float partialTicks) {
        PlantCreeper.Look look = mob.getLook();
        CreeperAct act = mob.act();
        state.look = look.ordinal();
        state.swelling = mob.getSwelling(partialTicks);
        state.isPowered = mob.isPowered();
        state.burst = act == CreeperAct.BURST;
        in.act = act.clip(look.id());
        in.since = mob.actTime(partialTicks);
        in.byWay = act == CreeperAct.RUSH;
        in.swell = state.burst ? 0.0f : state.swelling;
        in.burst = state.burst ? in.since : -1.0f;
        in.stares = act != CreeperAct.NONE || mob.isAggressive();
        in.swims = look == PlantCreeper.Look.KUESTE && mob.isInWater() && !mob.onGround();
        in.runAt = 0.135f;
    }

    /** Das Blinken kurz vor dem Knall. */
    @Override
    protected float getWhiteOverlayProgress(PlantCreeperRenderState state) {
        float swell = state.burst ? 0.0f : state.swelling;
        return (int) (swell * 10.0f) % 2 == 0 ? 0.0f : Mth.clamp(swell, 0.5f, 1.0f);
    }

    @Override
    protected float getShadowRadius(PlantCreeperRenderState state) {
        return state.burst ? 0.0f : SHADOWS[Mth.clamp(state.look, 0, SHADOWS.length - 1)] * state.scale;
    }

    /** Hörner, Ranken und fliegende Teile ragen über seinen Kasten hinaus. */
    @Override
    protected AABB getBoundingBoxForCulling(PlantCreeper mob, float partialTicks) {
        return super.getBoundingBoxForCulling(mob, partialTicks).inflate(mob.bursting() ? 4.0 : 1.0, mob.bursting() ? 2.5 : 0.7, mob.bursting() ? 4.0 : 1.0);
    }

    /** Vom Blitz getroffen: Funken ziehen über den ganzen Körper. */
    private final class Aura extends RenderLayer<PlantCreeperRenderState, BeastModel<PlantCreeperRenderState>> {
        Aura() {
            super(PlantCreeperRenderer.this);
        }

        @Override
        public void submit(PoseStack poses, SubmitNodeCollector collector, int light, PlantCreeperRenderState state, float yRot, float xRot) {
            if (state.isPowered && !state.burst) {
                float t = state.ageInTicks * 0.01f;
                collector.order(1).submitModel(PlantCreeperRenderer.this.models.get(state.pose, BeastModel.Layer.AURA), state, poses, RenderTypes.energySwirl(AURA, t % 1.0f, t % 1.0f), light,
                        OverlayTexture.NO_OVERLAY, 0xFF808080, null, state.outlineColor);
            }
        }
    }
}
