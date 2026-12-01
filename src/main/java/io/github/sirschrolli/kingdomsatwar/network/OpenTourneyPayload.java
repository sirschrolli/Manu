package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.tourney.Lists;
import io.github.sirschrolli.kingdomsatwar.tourney.Ranking;
import io.github.sirschrolli.kingdomsatwar.tourney.Tourney;
import io.github.sirschrolli.kingdomsatwar.tourney.TourneyBoardBlockEntity;
import io.github.sirschrolli.kingdomsatwar.tourney.Tournament;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Server an Spiel: das Fenster der Turniertafel {@code board} öffnen oder auffrischen (seit 3.0.5) – die Rangliste (alle Ritter, nach
 * Ruhm; {@code own}: die Zeile des Spielers, −1: er steht nicht darauf), eine Zeile zu den Schranken oder zum laufenden Turnier,
 * ob man sich melden kann ({@code mode} 0: ja, 1: nein – warum, steht in {@code note}; 2: man reitet gerade und kann aufgeben) und die
 * Antwort auf die letzte Meldung ({@code feedback}, leer: keine).
 */
public record OpenTourneyPayload(BlockPos board, List<Row> rows, int own, Component status, boolean statusGood, int mode, Component note,
        Component feedback, boolean good) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenTourneyPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("open_tourney"));

    /** Eine Zeile der Rangliste: Vorname (bei Spielern der Name), Reich (leer bei Spielern), Ruhm, Turniersiege, Siege und Tjoste. */
    public record Row(String name, String realm, int rating, int titles, int wins, int bouts) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Row> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Row::name,
                ByteBufCodecs.STRING_UTF8, Row::realm,
                ByteBufCodecs.VAR_INT, Row::rating,
                ByteBufCodecs.VAR_INT, Row::titles,
                ByteBufCodecs.VAR_INT, Row::wins,
                ByteBufCodecs.VAR_INT, Row::bouts,
                Row::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenTourneyPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OpenTourneyPayload::board,
            Row.STREAM_CODEC.apply(ByteBufCodecs.list()), OpenTourneyPayload::rows,
            ByteBufCodecs.VAR_INT, OpenTourneyPayload::own,
            ComponentSerialization.STREAM_CODEC, OpenTourneyPayload::status,
            ByteBufCodecs.BOOL, OpenTourneyPayload::statusGood,
            ByteBufCodecs.VAR_INT, OpenTourneyPayload::mode,
            ComponentSerialization.STREAM_CODEC, OpenTourneyPayload::note,
            ComponentSerialization.STREAM_CODEC, OpenTourneyPayload::feedback,
            ByteBufCodecs.BOOL, OpenTourneyPayload::good,
            OpenTourneyPayload::new);

    /** Das Fenster für diesen Spieler an der Tafel {@code board}, mit der Antwort {@code feedback} (oder ohne). */
    public static OpenTourneyPayload of(ServerLevel level, ServerPlayer player, TourneyBoardBlockEntity board, @Nullable Component feedback,
            boolean good) {
        Ranking ranking = Ranking.of(level.getServer());
        List<Row> rows = new ArrayList<>();
        int own = -1;
        String key = player.getUUID().toString();
        for (Ranking.Entry entry : ranking.sorted()) {
            if (entry.key().equals(key)) {
                own = rows.size();
            }
            rows.add(new Row(entry.name(), entry.realmId(), entry.rating(), entry.titles(), entry.wins(), entry.bouts()));
        }
        Tourney tourney = board.tourney();
        Component status;
        boolean statusGood;
        if (tourney != null) {
            Ranking.Entry foe = ranking.get(tourney.opponent());
            Ranking.Entry rider = ranking.get(tourney.player().toString());
            status = Component.translatable("gui.kingdomsatwar.tourney.status.running", tourney.round() + 1,
                    rider == null ? Component.literal("?") : rider.displayName(), foe == null ? Component.literal("?") : foe.displayName(),
                    tourney.scorePlayer(), tourney.scoreKnight());
            statusGood = true;
        } else {
            Lists lists = Lists.find(level, board.getBlockPos());
            if (lists == null) {
                status = Component.translatable("gui.kingdomsatwar.tourney.status.no_lists");
                statusGood = false;
            } else {
                statusGood = lists.longEnough() && lists.obstruction(level) == null;
                status = Component.translatable(statusGood ? "gui.kingdomsatwar.tourney.status.lists" : "gui.kingdomsatwar.tourney.status.lists_bad",
                        lists.count());
            }
        }
        Component refusal = Tournament.refusal(level, player, board);
        int mode;
        if (tourney != null && tourney.player().equals(player.getUUID())) {
            mode = 2;
        } else {
            mode = refusal == null ? 0 : 1;
        }
        return new OpenTourneyPayload(board.getBlockPos(), rows, own, status, statusGood, mode,
                refusal == null || mode == 2 ? Component.empty() : refusal, feedback == null ? Component.empty() : feedback, good);
    }

    @Override
    public CustomPacketPayload.Type<OpenTourneyPayload> type() {
        return TYPE;
    }
}
