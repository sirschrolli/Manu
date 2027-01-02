package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.war.ruin.Ruins;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (Teil 10): Der Spieler gibt dem Dorfältesten Material oder Münzen ({@link Ruins#GIVE}, {@link Ruins#PAY}). */
public record RuinOrderPayload(BlockPos center, int order) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<RuinOrderPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("ruin_order"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RuinOrderPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, RuinOrderPayload::center, ByteBufCodecs.VAR_INT, RuinOrderPayload::order, RuinOrderPayload::new);

    @Override
    public CustomPacketPayload.Type<RuinOrderPayload> type() {
        return TYPE;
    }

    static void handle(RuinOrderPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Ruins.order(player, payload.center(), payload.order());
        }
    }
}
