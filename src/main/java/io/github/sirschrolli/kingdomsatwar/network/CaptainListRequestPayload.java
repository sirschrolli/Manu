package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.war.captain.Captains;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (Teil 10): Welche Hauptleute kenne ich? */
public record CaptainListRequestPayload() implements CustomPacketPayload {
    public static final CaptainListRequestPayload INSTANCE = new CaptainListRequestPayload();
    public static final CustomPacketPayload.Type<CaptainListRequestPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("captain_list_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CaptainListRequestPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public CustomPacketPayload.Type<CaptainListRequestPayload> type() {
        return TYPE;
    }

    static void handle(CaptainListRequestPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, Captains.known(player));
        }
    }
}
