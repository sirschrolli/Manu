package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.war.captain.CaptainDeals;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (Teil 10): was aus dem Hauptmann wird, der vor dir kniet ({@link CaptainDeals#HIRE} …). */
public record CaptainAnswerPayload(int entity, int choice) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CaptainAnswerPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("captain_answer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CaptainAnswerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CaptainAnswerPayload::entity,
            ByteBufCodecs.VAR_INT, CaptainAnswerPayload::choice,
            CaptainAnswerPayload::new);

    @Override
    public CustomPacketPayload.Type<CaptainAnswerPayload> type() {
        return TYPE;
    }

    static void handle(CaptainAnswerPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            CaptainDeals.answer(player, payload.entity(), payload.choice());
        }
    }
}
