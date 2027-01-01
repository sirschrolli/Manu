package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.war.ruin.Refugees;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (Teil 10): was der Herr der Siedlung den Flüchtlingen antwortet ({@link Refugees#TAKE_IN} …). */
public record RefugeeAnswerPayload(UUID group, int choice) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<RefugeeAnswerPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("refugee_answer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RefugeeAnswerPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, RefugeeAnswerPayload::group, ByteBufCodecs.VAR_INT, RefugeeAnswerPayload::choice, RefugeeAnswerPayload::new);

    @Override
    public CustomPacketPayload.Type<RefugeeAnswerPayload> type() {
        return TYPE;
    }

    static void handle(RefugeeAnswerPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Refugees.answer(player, payload.group(), payload.choice());
        }
    }
}
