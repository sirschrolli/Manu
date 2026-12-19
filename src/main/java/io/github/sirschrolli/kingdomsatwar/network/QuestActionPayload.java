package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.villager.GuildHerald;
import io.github.sirschrolli.kingdomsatwar.quest.Quests;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Spiel an Server (seit 2.0): ein Knopf der Auftragstafel – annehmen ({@link Quests#ACCEPT}, Index des Angebots), abgeben
 * ({@link Quests#TURN_IN}) oder aufgeben ({@link Quests#ABANDON}, Index des eigenen Auftrags). Der Server prüft alles selbst.
 */
public record QuestActionPayload(int entity, int action, int index) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<QuestActionPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("quest_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, QuestActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, QuestActionPayload::entity,
            ByteBufCodecs.VAR_INT, QuestActionPayload::action,
            ByteBufCodecs.VAR_INT, QuestActionPayload::index,
            QuestActionPayload::new);

    @Override
    public CustomPacketPayload.Type<QuestActionPayload> type() {
        return TYPE;
    }

    static void handle(QuestActionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.level().getEntity(payload.entity()) instanceof GuildHerald herald) {
            Quests.act(player, herald, payload.action(), payload.index());
        }
    }
}
