package io.github.sirschrolli.kingdomsatwar.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Geht der Herr durch ein Tor, bleiben seine Tiere, wo sie sind (seit 2.0). Minecraft kennt ihn auch in der anderen Welt noch: Drachen, Hunde und alle anderen liefen und sprangen sonst in
 * ihrer eigenen Welt zu den Koordinaten, an denen er drüben steht – und waren verschwunden.
 */
@Mixin(TamableAnimal.class)
public abstract class TamableAnimalMixin {
    @Unique
    private boolean kingdomsatwar$ownerElsewhere() {
        TamableAnimal self = (TamableAnimal) (Object) this;
        LivingEntity owner = self.getOwner();
        return owner != null && owner.level() != self.level();
    }

    @Inject(method = "unableToMoveToOwner", at = @At("HEAD"), cancellable = true)
    private void kingdomsatwar$stay(CallbackInfoReturnable<Boolean> info) {
        if (this.kingdomsatwar$ownerElsewhere()) {
            info.setReturnValue(true);
        }
    }

    @Inject(method = "shouldTryTeleportToOwner", at = @At("HEAD"), cancellable = true)
    private void kingdomsatwar$noLeap(CallbackInfoReturnable<Boolean> info) {
        if (this.kingdomsatwar$ownerElsewhere()) {
            info.setReturnValue(false);
        }
    }
}
