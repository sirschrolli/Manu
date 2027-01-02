package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (seit 2.0): welche Antwort der Spieler im Gespräch mit dieser Figur gewählt hat ({@link TalkPayload}). */
public record TalkAnswerPayload(int entity, int option) implements CustomPacketPayload {
    /** So nah muss er noch stehen. */
    private static final double SLACK = 1.0;
    public static final CustomPacketPayload.Type<TalkAnswerPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("talk_answer"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TalkAnswerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TalkAnswerPayload::entity, ByteBufCodecs.VAR_INT, TalkAnswerPayload::option, TalkAnswerPayload::new);

    @Override
    public CustomPacketPayload.Type<TalkAnswerPayload> type() {
        return TYPE;
    }

    static void handle(TalkAnswerPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && !player.isSpectator() && payload.option() >= 0 && player.level().getEntity(payload.entity()) instanceof TalkPayload.Partner partner
                && partner instanceof net.minecraft.world.entity.LivingEntity who && who.isAlive() && who.distanceTo(player) < partner.reach() + SLACK) {
            partner.answered(player, payload.option());
        }
    }
}
