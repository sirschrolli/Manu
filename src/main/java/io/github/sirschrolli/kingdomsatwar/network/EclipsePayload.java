package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (seit 3.7.0): Ist heute eine Sonnenfinsternis – dann ihr Tag, sonst −1. Den Lauf (wie viel der Sonne verdeckt ist)
 * rechnet das Spiel mit seiner Uhr selbst.
 */
public record EclipsePayload(long day) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<EclipsePayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("eclipse"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EclipsePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, EclipsePayload::day, EclipsePayload::new);

    @Override
    public CustomPacketPayload.Type<EclipsePayload> type() {
        return TYPE;
    }
}
