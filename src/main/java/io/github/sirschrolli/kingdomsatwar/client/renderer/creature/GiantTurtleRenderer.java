package io.github.sirschrolli.kingdomsatwar.client.renderer.creature;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.GiantTurtleModel;
import io.github.sirschrolli.kingdomsatwar.entity.creature.giantturtle.GiantTurtle;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

/** Die Riesenschildkröte (3.4.5): im Wasser neigt sie sich, wohin sie schwimmt; Sattel nur gesattelt, die Jungen kleiner. */
public class GiantTurtleRenderer extends MobRenderer<GiantTurtle, GiantTurtleRenderState, GiantTurtleModel> {
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/entity/giant_turtle/giant_turtle.png");

    public GiantTurtleRenderer(EntityRendererProvider.Context context) {
        super(context, new GiantTurtleModel(context.bakeLayer(ModModelLayers.GIANT_TURTLE)), 1.3f);
    }

    @Override
    public Identifier getTextureLocation(GiantTurtleRenderState state) {
        return TEXTURE;
    }

    @Override
    public GiantTurtleRenderState createRenderState() {
        return new GiantTurtleRenderState();
    }

    @Override
    public void extractRenderState(GiantTurtle entity, GiantTurtleRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.saddled = entity.isSaddled();
        state.hiding = Anim.follow(entity, 0, entity.isHiding() ? 1.0f : 0.0f, state.ageInTicks, 6.0f);
        state.swimming = Anim.follow(entity, 1, entity.isInWater() ? 1.0f : 0.0f, state.ageInTicks, 8.0f);
        state.dash = Anim.follow(entity, 2, entity.isDashing() ? 1.0f : 0.0f, state.ageInTicks, 4.0f);
    }

    /** Im Wasser neigt sie den ganzen Leib, wohin sie schwimmt (um die Mitte des Panzers). */
    @Override
    protected void setupRotations(GiantTurtleRenderState state, PoseStack poseStack, float bodyRot, float scale) {
        super.setupRotations(state, poseStack, bodyRot, scale);
        if (state.swimming > 0.0f && state.xRot != 0.0f) {
            float pivot = 0.6f * scale;
            poseStack.translate(0.0f, pivot, 0.0f);
            poseStack.rotate(Axis.XP.rotationDegrees(-state.xRot * state.swimming));
            poseStack.translate(0.0f, -pivot, 0.0f);
        }
    }
}
