package io.github.sirschrolli.kingdomsatwar.embassy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;

/**
 * Ein Pfand (seit 2.0): ein eigener Soldat, der für den Frieden ein paar Tage an den Hof eines Reichs gegangen ist. Kommt er zurück, hat er bei ihren Rittern gelernt; bricht sein Herr den Frieden, sieht
 * er ihn erst wieder, wenn er ihn freikauft.
 *
 * @param until bis zu welchem Tag ({@code PlayerRealms.day})
 */
record Pledge(UUID host, String realm, CompoundTag soldier, long until) {
    static final Codec<Pledge> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.STRING_CODEC.fieldOf("host").forGetter(Pledge::host),
            Codec.STRING.fieldOf("realm").forGetter(Pledge::realm),
            CompoundTag.CODEC.fieldOf("soldier").forGetter(Pledge::soldier),
            Codec.LONG.fieldOf("until").forGetter(Pledge::until)
    ).apply(i, Pledge::new));
}
