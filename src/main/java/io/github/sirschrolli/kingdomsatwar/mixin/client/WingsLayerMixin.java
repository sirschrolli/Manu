package io.github.sirschrolli.kingdomsatwar.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Elytren sitzen auf dem Rücken, auch wenn sich der Spieler vorbeugt oder dreht (seit 2.0). */
@Mixin(WingsLayer.class)
public abstract class WingsLayerMixin {
    @Unique
    private boolean kingdomsatwar$leaned;

    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
            at = @At("HEAD"))
    private void kingdomsatwar$lean(PoseStack stack, SubmitNodeCollector collector, int light, HumanoidRenderState state, float yRot, float xRot, CallbackInfo info) {
        stack.pushPose();
        this.kingdomsatwar$leaned = ((WingsLayer<?, ?>) (Object) this).getParentModel() instanceof HumanoidModel<?> model && HeroMoves.toChest(model, state, stack);
        if (this.kingdomsatwar$leaned && state.isCrouching) {
            stack.translate(0.0f, -3.0f / 16.0f, 0.0f);         // (beim Schleichen rückt Minecraft die Flügel selbst um drei Punkte tiefer)
        }
    }

    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
            at = @At("RETURN"))
    private void kingdomsatwar$back(PoseStack stack, SubmitNodeCollector collector, int light, HumanoidRenderState state, float yRot, float xRot, CallbackInfo info) {
        stack.popPose();
    }
}
