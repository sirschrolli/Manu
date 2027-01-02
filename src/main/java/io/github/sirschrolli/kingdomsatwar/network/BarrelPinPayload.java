package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.lock.BarrelLocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Spiel an Server (seit 1.1): was der Spieler im PIN-Fenster eines Fasses tut ({@link BarrelLocks.Action}) und die Ziffern dazu. Ob sie
 * stimmen, entscheidet allein der Server ({@link BarrelLocks#handle}).
 */
public record BarrelPinPayload(BlockPos barrel, int action, int pin) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<BarrelPinPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("barrel_pin"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BarrelPinPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, BarrelPinPayload::barrel,
            ByteBufCodecs.VAR_INT, BarrelPinPayload::action,
            ByteBufCodecs.VAR_INT, BarrelPinPayload::pin,
            BarrelPinPayload::new);

    @Override
    public CustomPacketPayload.Type<BarrelPinPayload> type() {
        return TYPE;
    }

    static void handle(BarrelPinPayload payload, IPayloadContext context) {
        BarrelLocks.Action[] actions = BarrelLocks.Action.values();
        if (context.player() instanceof ServerPlayer player && payload.action() >= 0 && payload.action() < actions.length) {
            BarrelLocks.handle(player, payload.barrel(), actions[payload.action()], payload.pin());
        }
    }
}
