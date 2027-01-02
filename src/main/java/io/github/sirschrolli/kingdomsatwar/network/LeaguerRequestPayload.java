package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server (Teil 10): was der Spieler am Feldherrentisch zur Belagerung befiehlt ({@link Leaguers#VIEW} …). */
public record LeaguerRequestPayload(BlockPos table, int action) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<LeaguerRequestPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("leaguer_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LeaguerRequestPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, LeaguerRequestPayload::table,
            ByteBufCodecs.VAR_INT, LeaguerRequestPayload::action,
            LeaguerRequestPayload::new);

    @Override
    public CustomPacketPayload.Type<LeaguerRequestPayload> type() {
        return TYPE;
    }

    static void handle(LeaguerRequestPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Leaguers.use(player, payload.table(), payload.action());
        }
    }
}
