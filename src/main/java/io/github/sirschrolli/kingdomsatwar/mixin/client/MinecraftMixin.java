package io.github.sirschrolli.kingdomsatwar.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.sirschrolli.kingdomsatwar.client.arms.SlowMotion;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Wie lange ein Tick auf dem Bildschirm dauert: in der Zeitlupe beim Todesstoß länger (seit 2.0, siehe {@link SlowMotion}). */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @ModifyReturnValue(method = "getTickTargetMillis", at = @At("RETURN"))
    private float kingdomsatwar$slowMotion(float millis) {
        return millis / SlowMotion.pace();
    }
}
