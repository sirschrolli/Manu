package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.war.feud.RealmChart;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (Teil 10): Zeig mir die Karte der Reiche. */
public record RealmChartRequestPayload() implements CustomPacketPayload {
    public static final RealmChartRequestPayload INSTANCE = new RealmChartRequestPayload();
    public static final CustomPacketPayload.Type<RealmChartRequestPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("realm_chart_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RealmChartRequestPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public CustomPacketPayload.Type<RealmChartRequestPayload> type() {
        return TYPE;
    }

    static void handle(RealmChartRequestPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            RealmChart.request(player);
        }
    }
}
