package io.github.sirschrolli.kingdomsatwar.mixin.client;

import com.mojang.blaze3d.audio.SoundBuffer;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Welche Aufnahmen gerade entpackt im Speicher liegen – damit {@code client/sound/SoundMemory} vergisst, was lange nicht mehr klang. */
@Mixin(SoundBufferLibrary.class)
public interface SoundBufferAccess {
    @Accessor("cache")
    Map<Identifier, CompletableFuture<SoundBuffer>> kingdomsatwar$cache();
}
