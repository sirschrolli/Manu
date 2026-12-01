package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.smithing.Forging;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Spiel an Server: der Schlag Nummer {@code index} eines Schmiedegangs und wie gut er saß (0–2; unter 0: abgebrochen). */
public record ForgeStrikePayload(int session, int index, int rating) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ForgeStrikePayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("forge_strike"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ForgeStrikePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ForgeStrikePayload::session, ByteBufCodecs.VAR_INT, ForgeStrikePayload::index, ByteBufCodecs.INT,
            ForgeStrikePayload::rating, ForgeStrikePayload::new);

    @Override
    public CustomPacketPayload.Type<ForgeStrikePayload> type() {
        return TYPE;
    }

    static void handle(ForgeStrikePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Forging.strike(player, payload.session(), payload.index(), payload.rating());
        }
    }
}
