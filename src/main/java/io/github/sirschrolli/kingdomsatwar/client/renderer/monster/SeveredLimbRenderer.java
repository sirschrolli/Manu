package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.SeveredLimb;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.Shambler;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** Ein abgefallenes Glied (seit 2.0): Es überschlägt sich im Flug, liegt dann flach am Boden und versinkt am Ende. */
public class SeveredLimbRenderer extends EntityRenderer<SeveredLimb, SeveredLimbRenderer.State> {
    public static final class State extends EntityRenderState {
        Shambler.LimbLook look = new Shambler.LimbLook(Shambler.Kind.REVENANT, 0);
        SeveredLimb.Part part = SeveredLimb.Part.LEFT_ARM;
        float yaw;
        float spin;
        float scale = 1.0f;
        float sinks;
        boolean lies;
        int turn;
    }

    private final LimbParts limbs;

    public SeveredLimbRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.limbs = new LimbParts(context);
        this.shadowRadius = 0.2f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SeveredLimb entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.look = entity.look();
        state.part = entity.part();
        state.yaw = entity.getYRot();
        state.spin = entity.spin(partialTicks);
        state.scale = entity.limbScale();
        state.lies = entity.lies();
        state.turn = entity.getId();
        state.sinks = Mth.clamp((entity.tickCount + partialTicks - SeveredLimb.LIFE + SeveredLimb.SINKS) / SeveredLimb.SINKS, 0.0f, 1.0f);
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        stack.pushPose();
        boolean head = state.part == SeveredLimb.Part.HEAD;
        float thick = (head ? 4.0f : 2.0f) / 16.0f * state.scale;
        stack.translate(0.0f, thick - state.sinks * thick * 2.4f, 0.0f);
        stack.rotate(Axis.YP.rotationDegrees(180.0f - state.yaw + (state.turn * 47 % 120 - 60)));
        if (state.lies) {
            // Arme und Beine liegen längs, ein Kopf auf der Seite
            stack.rotate(head ? Axis.ZP.rotationDegrees((state.turn & 1) == 0 ? 90.0f : -84.0f) : Axis.XP.rotationDegrees((state.turn & 1) == 0 ? 90.0f : -90.0f));
        } else {
            stack.rotate(Axis.XP.rotationDegrees(-state.spin));
            stack.rotate(Axis.ZP.rotationDegrees(state.spin * 0.31f));
        }
        stack.scale(-state.scale, -state.scale, state.scale);
        collector.submitModelPart(this.limbs.limb(state.look.kind(), state.part), stack, RenderTypes.entityCutout(LimbParts.texture(state.look)), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        collector.submitModelPart(this.limbs.end(state.part), stack, LimbParts.STUMPS, state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        stack.popPose();
        super.submit(state, stack, collector, camera);
    }
}
