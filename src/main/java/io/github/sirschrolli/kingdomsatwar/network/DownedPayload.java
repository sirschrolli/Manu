package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (seit 1.0 Beta 18): Ein Spieler liegt am Boden. {@code left}: so viele Ticks bleiben ihm noch (0: er steht wieder oder
 * ist tot), {@code help}: wie weit ihm schon aufgeholfen wurde, {@code giveUp}: wie weit er mit Schleichen aufgegeben hat (0 bis 1).
 */
public record DownedPayload(UUID player, int left, int time, float help, float giveUp) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<DownedPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("downed"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DownedPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, DownedPayload::player, ByteBufCodecs.VAR_INT, DownedPayload::left, ByteBufCodecs.VAR_INT, DownedPayload::time,
            ByteBufCodecs.FLOAT, DownedPayload::help, ByteBufCodecs.FLOAT, DownedPayload::giveUp, DownedPayload::new);

    @Override
    public CustomPacketPayload.Type<DownedPayload> type() {
        return TYPE;
    }
}
