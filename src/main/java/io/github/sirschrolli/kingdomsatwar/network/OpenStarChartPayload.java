package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (seit 3.6.4): die Sternkarte entrollen (was darauf steht, kennt das Spiel schon – die Anlage des Spielers). */
public record OpenStarChartPayload() implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenStarChartPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("open_star_chart"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenStarChartPayload> STREAM_CODEC = StreamCodec.unit(new OpenStarChartPayload());

    @Override
    public CustomPacketPayload.Type<OpenStarChartPayload> type() {
        return TYPE;
    }
}
