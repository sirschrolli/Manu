package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (seit 3.7.3): Welche Sternbilder heute Nacht am Himmel stehen (die Bits der Sternbilder; 0: keins) – bei der Anmeldung,
 * wenn eine neue Nacht anbricht und wenn ein Befehl den Himmel ändert.
 */
public record ConstellationsTonightPayload(int mask) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ConstellationsTonightPayload> TYPE =
            new CustomPacketPayload.Type<>(KingdomsAtWar.id("constellations_tonight"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ConstellationsTonightPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ConstellationsTonightPayload::mask, ConstellationsTonightPayload::new);

    @Override
    public CustomPacketPayload.Type<ConstellationsTonightPayload> type() {
        return TYPE;
    }
}
