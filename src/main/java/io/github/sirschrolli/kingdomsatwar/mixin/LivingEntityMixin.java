package io.github.sirschrolli.kingdomsatwar.mixin;

import io.github.sirschrolli.kingdomsatwar.arms.Slumber;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Wer vom Schlafpfeil getroffen wurde, rührt sich nicht (seit 2.0, siehe {@link Slumber}): kein Schritt, kein Blick, kein Angriff. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "isImmobile", at = @At("RETURN"), cancellable = true)
    private void kingdomsatwar$slumber(CallbackInfoReturnable<Boolean> info) {
        if (!info.getReturnValueZ() && Slumber.asleep((LivingEntity) (Object) this)) {
            info.setReturnValue(true);
        }
    }
}
