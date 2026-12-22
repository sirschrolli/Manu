package io.github.sirschrolli.kingdomsatwar.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.sirschrolli.kingdomsatwar.client.story.StoryNarration;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Während der Erzähler spricht, tritt die Musik zurück, damit man jedes Wort versteht (seit 1.0 Beta 17). */
@Mixin(Minecraft.class)
public abstract class MinecraftMusicMixin {
    @ModifyReturnValue(method = "getMusicVolume", at = @At("RETURN"))
    private float kingdomsatwar$quieterForTheNarrator(float volume) {
        return StoryNarration.duck(volume);
    }
}
