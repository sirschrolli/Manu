package io.github.sirschrolli.kingdomsatwar.mixin.client;

import com.mojang.blaze3d.audio.Channel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Die Nummer der Klangquelle in OpenAL – für den Raumklang ({@code client/sound/SpatialSound}). */
@Mixin(Channel.class)
public interface ChannelAccess {
    @Accessor("source")
    int kingdomsatwar$source();
}
