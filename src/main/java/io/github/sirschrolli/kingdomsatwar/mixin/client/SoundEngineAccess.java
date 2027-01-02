package io.github.sirschrolli.kingdomsatwar.mixin.client;

import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess.ChannelHandle;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundEngineExecutor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Was gerade spielt und auf welchem Kanal – damit der Raumklang ({@code client/sound/SpatialSound}) auch laufende Klänge nachführt. */
@Mixin(SoundEngine.class)
public interface SoundEngineAccess {
    @Accessor("instanceToChannel")
    Map<SoundInstance, ChannelHandle> kingdomsatwar$channels();

    @Accessor("soundBuffers")
    SoundBufferLibrary kingdomsatwar$buffers();

    @Accessor("executor")
    SoundEngineExecutor kingdomsatwar$executor();
}
