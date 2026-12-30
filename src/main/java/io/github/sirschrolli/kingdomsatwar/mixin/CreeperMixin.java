package io.github.sirschrolli.kingdomsatwar.mixin;

import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Unsere Kriecher zerplatzen auf ihre eigene Art (seit 2.0): ohne einen einzigen Block zu zerstören ({@link PlantCreeper#burst}). */
@Mixin(Creeper.class)
public abstract class CreeperMixin {
    @Inject(method = "explodeCreeper", at = @At("HEAD"), cancellable = true)
    private void kingdomsatwar$burst(CallbackInfo info) {
        if ((Object) this instanceof PlantCreeper creeper) {
            creeper.burst();
            info.cancel();
        }
    }
}
