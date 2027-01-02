package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feuds;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (Teil 10): was der Spieler dem Boten antwortet ({@link Feuds#ACCEPT} …). */
public record FeudAnswerPayload(int entity, int choice) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<FeudAnswerPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("feud_answer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FeudAnswerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FeudAnswerPayload::entity,
            ByteBufCodecs.VAR_INT, FeudAnswerPayload::choice,
            FeudAnswerPayload::new);

    @Override
    public CustomPacketPayload.Type<FeudAnswerPayload> type() {
        return TYPE;
    }

    static void handle(FeudAnswerPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Feuds.answer(player, payload.entity(), payload.choice());
        }
    }
}
