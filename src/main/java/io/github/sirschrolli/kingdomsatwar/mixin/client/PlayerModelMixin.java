package io.github.sirschrolli.kingdomsatwar.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Was ein Spieler hält, folgt seinem Unterarm und nicht dem ganzen Arm (seit 2.0). */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "translateToHand(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @At("HEAD"), cancellable = true)
    private void kingdomsatwar$forearm(AvatarRenderState state, HumanoidArm arm, PoseStack stack, CallbackInfo info) {
        if (HeroMoves.toHand((HumanoidModel<?>) (Object) this, state, arm, stack)) {
            info.cancel();
        }
    }
}
