package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (seit 1.0 Beta 18): Mehrere Spieler haben denselben Gegner kurz nacheinander getroffen. {@code count}: wie viele Hiebe
 * die Kombo schon hat, {@code burst}: ob der letzte sie entladen hat.
 */
public record ComboPayload(int entity, int count, boolean burst) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ComboPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("combo"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ComboPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ComboPayload::entity, ByteBufCodecs.VAR_INT, ComboPayload::count, ByteBufCodecs.BOOL, ComboPayload::burst,
            ComboPayload::new);

    @Override
    public CustomPacketPayload.Type<ComboPayload> type() {
        return TYPE;
    }
}
