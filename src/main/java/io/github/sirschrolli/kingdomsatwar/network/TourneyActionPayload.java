package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.tourney.TourneyBoardBlockEntity;
import io.github.sirschrolli.kingdomsatwar.tourney.Tournament;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server: An der Turniertafel {@code board} meldet sich der Spieler zum Turnier ({@code join}) oder gibt auf ({@code leave}). */
public record TourneyActionPayload(BlockPos board, String action) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<TourneyActionPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("tourney_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TourneyActionPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, TourneyActionPayload::board,
            ByteBufCodecs.STRING_UTF8, TourneyActionPayload::action,
            TourneyActionPayload::new);
    /** So nah muss der Spieler an der Tafel stehen. */
    public static final double RANGE = 8.0;

    @Override
    public CustomPacketPayload.Type<TourneyActionPayload> type() {
        return TYPE;
    }

    /** Auf dem Server: Tafel, Entfernung und alles andere werden dort geprüft; danach kommt das Fenster aufgefrischt zurück. */
    static void handle(TourneyActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = payload.board();
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof TourneyBoardBlockEntity board)
                || player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > RANGE * RANGE) {
            return;
        }
        Tournament.Result result = switch (payload.action()) {
            case "join" -> Tournament.join(level, player, board);
            case "leave" -> Tournament.leave(level, player, board);
            default -> null;
        };
        if (result != null) {
            Tournament.open(level, player, board, result.message(), result.success());
        }
    }
}
