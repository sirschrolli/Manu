package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (seit 2.0): was der Graf auf dem Thron antwortet, welchen Zeugen er hört, wie er urteilt ({@link Court#CHOOSE} …). */
public record CourtAnswerPayload(int kind, int value) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CourtAnswerPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("court_answer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CourtAnswerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CourtAnswerPayload::kind, ByteBufCodecs.VAR_INT, CourtAnswerPayload::value, CourtAnswerPayload::new);

    @Override
    public CustomPacketPayload.Type<CourtAnswerPayload> type() {
        return TYPE;
    }

    static void handle(CourtAnswerPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Court.answer(player, payload.kind(), payload.value());
        }
    }
}
