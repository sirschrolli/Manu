package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.quest.Quest;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (seit 2.0): die Auftragstafel eines Gildenherolds öffnen oder auffrischen – sein Name und seine Haut (für das
 * Gesicht), die Angebote des Tages, die eigenen Aufträge, wie viele schon erfüllt sind und wie lange es bis zu neuen Angeboten
 * dauert (ms).
 */
public record QuestBoardPayload(int entity, Component name, String skin, List<Quest> offered, List<Quest> active, int done,
                                long refreshMillis, io.github.sirschrolli.kingdomsatwar.quest.ChainLog.View chains) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<QuestBoardPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("quest_board"));
    public static final StreamCodec<RegistryFriendlyByteBuf, QuestBoardPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, QuestBoardPayload::entity,
            ComponentSerialization.STREAM_CODEC, QuestBoardPayload::name,
            ByteBufCodecs.STRING_UTF8, QuestBoardPayload::skin,
            Quest.LIST_STREAM_CODEC, QuestBoardPayload::offered,
            Quest.LIST_STREAM_CODEC, QuestBoardPayload::active,
            ByteBufCodecs.VAR_INT, QuestBoardPayload::done,
            ByteBufCodecs.VAR_LONG, QuestBoardPayload::refreshMillis,
            io.github.sirschrolli.kingdomsatwar.quest.ChainLog.View.STREAM_CODEC, QuestBoardPayload::chains,
            QuestBoardPayload::new);

    @Override
    public CustomPacketPayload.Type<QuestBoardPayload> type() {
        return TYPE;
    }
}
