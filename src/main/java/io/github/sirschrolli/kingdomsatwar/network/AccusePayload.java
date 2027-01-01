package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.court.Nobles;
import io.github.sirschrolli.kingdomsatwar.court.Plots;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (seit 2.0): Der Herr beschuldigt einen der drei Verdächtigen. */
public record AccusePayload(int suspect) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<AccusePayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("accuse"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AccusePayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, AccusePayload::suspect, AccusePayload::new);

    @Override
    public CustomPacketPayload.Type<AccusePayload> type() {
        return TYPE;
    }

    static void handle(AccusePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Plots.accuse(player, payload.suspect());
            Nobles.show(player);
        }
    }
}
