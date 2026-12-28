package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel: So weit reicht die Siedlung, in der man mit dem Bauplan in der Hand bauen würde – alles, was höchstens {@code radius} Blöcke vom Banner entfernt ist
 * (seit 1.1.1). Kommt zweimal je Sekunde, solange man ihn hält.
 */
public record TownEdgePayload(BlockPos banner, int radius, String town) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<TownEdgePayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("town_edge"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TownEdgePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, TownEdgePayload::banner,
            ByteBufCodecs.VAR_INT, TownEdgePayload::radius,
            ByteBufCodecs.STRING_UTF8, TownEdgePayload::town,
            TownEdgePayload::new);

    @Override
    public CustomPacketPayload.Type<TownEdgePayload> type() {
        return TYPE;
    }
}
