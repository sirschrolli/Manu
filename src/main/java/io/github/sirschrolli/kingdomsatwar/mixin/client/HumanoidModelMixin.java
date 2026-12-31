package io.github.sirschrolli.kingdomsatwar.mixin.client;

import io.github.sirschrolli.kingdomsatwar.client.dragon.DragonRiders;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wer auf einem Drachen reitet, sitzt rittlings auf den breiten Schultern (seit 2.0), nicht mit gestreckten Beinen wie im Boot. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void kingdomsatwar$dragonRider(HumanoidRenderState state, CallbackInfo info) {
        DragonRiders.sit((HumanoidModel<?>) (Object) this, state);
    }
}
