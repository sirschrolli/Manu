package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWatch;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Spiel an Server (seit 3.2.13): Auf dem Todesbildschirm hat der Spieler „Den Gefährten zusehen“ gewählt – nach dem Wiederbeleben (das
 * gleich danach kommt) sieht er ihnen zu. Wer „Wiederbeleben“ wählt, schickt nichts und wird einfach wiederbelebt.
 */
public record DungeonWatchChoicePayload() implements CustomPacketPayload {
    public static final DungeonWatchChoicePayload INSTANCE = new DungeonWatchChoicePayload();
    public static final CustomPacketPayload.Type<DungeonWatchChoicePayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("dungeon_watch_choice"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DungeonWatchChoicePayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public CustomPacketPayload.Type<DungeonWatchChoicePayload> type() {
        return TYPE;
    }

    /** Auf dem Server: ob er wirklich gefallen ist und zusehen kann, prüft {@link DungeonWatch#chooseWatching}. */
    static void handle(DungeonWatchChoicePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            DungeonWatch.chooseWatching(player);
        }
    }
}
