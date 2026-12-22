package io.github.sirschrolli.kingdomsatwar.mixin;

import io.github.sirschrolli.kingdomsatwar.group.Groups;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Wer zu einer Gruppe gehört (seit 1.0 Beta 18), gilt überall als Verbündeter – samt Soldaten, Drachen und Tieren: beim Rundumschlag, bei
 * Zaubern, für die Ziele der Truppen. Ohne Gruppen kostet die Frage nichts.
 */
@Mixin(Entity.class)
public abstract class EntityGroupMixin {
    @Inject(method = "considersEntityAsAlly", at = @At("HEAD"), cancellable = true)
    private void kingdomsatwar$groupMates(Entity other, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (!self.level().isClientSide() && Groups.together(self, other)) {
            cir.setReturnValue(true);
        }
    }
}
