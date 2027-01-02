package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (seit 2.3.2): Der Spieler nimmt einen Steckbrief von der Tafel – der Server prüft, ob er davorsteht und ob er noch hängt. */
public record TakeWantedPayload(BlockPos board, int index) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<TakeWantedPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("take_wanted"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TakeWantedPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, TakeWantedPayload::board,
            ByteBufCodecs.VAR_INT, TakeWantedPayload::index,
            TakeWantedPayload::new);

    @Override
    public CustomPacketPayload.Type<TakeWantedPayload> type() {
        return TYPE;
    }

    static void handle(TakeWantedPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        BlockPos board = payload.board();
        if (player.distanceToSqr(board.getX() + 0.5, board.getY() + 0.5, board.getZ() + 0.5) > 8.0 * 8.0
                || !player.level().getBlockState(board).is(Bounty.WANTED_BOARD.get())) {
            return;
        }
        Bounties.take(player, board, payload.index());
        ModNetwork.send(player, WantedBoardPayload.of(player.level(), board));
    }
}
