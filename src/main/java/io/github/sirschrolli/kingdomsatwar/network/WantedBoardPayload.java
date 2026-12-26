package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;

/**
 * Server an Spiel (seit 2.3.2): die Steckbriefe an einer Tafel öffnen oder auffrischen – je Steckbrief der Hauptmann (Vorname, Beiname,
 * Gesicht), wo das Lager von der Tafel aus liegt, das Kopfgeld und wie es um ihn steht (−1: noch zu haben).
 */
public record WantedBoardPayload(BlockPos board, List<Poster> posters) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<WantedBoardPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("wanted_board"));

    /** Ein Steckbrief an der Tafel. */
    public record Poster(String first, int epithet, int face, int dx, int dz, int reward, int state) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Poster> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Poster::first,
                ByteBufCodecs.VAR_INT, Poster::epithet,
                ByteBufCodecs.VAR_INT, Poster::face,
                ByteBufCodecs.VAR_INT, Poster::dx,
                ByteBufCodecs.VAR_INT, Poster::dz,
                ByteBufCodecs.VAR_INT, Poster::reward,
                ByteBufCodecs.VAR_INT, Poster::state,
                Poster::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, WantedBoardPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, WantedBoardPayload::board,
            Poster.STREAM_CODEC.apply(ByteBufCodecs.list()), WantedBoardPayload::posters,
            WantedBoardPayload::new);

    /** Die Steckbriefe der Tafel bei {@code board}, wie sie jetzt stehen. */
    public static WantedBoardPayload of(ServerLevel level, BlockPos board) {
        List<Poster> posters = new ArrayList<>();
        for (Bounties.Offer offer : Bounties.offers(level, board)) {
            posters.add(new Poster(offer.first(), offer.epithet(), offer.face(), offer.camp().getX() - board.getX(), offer.camp().getZ() - board.getZ(),
                    offer.reward(), offer.state()));
        }
        return new WantedBoardPayload(board, posters);
    }

    @Override
    public CustomPacketPayload.Type<WantedBoardPayload> type() {
        return TYPE;
    }
}
