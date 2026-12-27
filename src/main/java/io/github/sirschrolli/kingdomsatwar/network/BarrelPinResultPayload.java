package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (seit 1.1): die Antwort ans PIN-Fenster ({@link io.github.sirschrolli.kingdomsatwar.lock.BarrelLocks.Result}); {@code number}
 * sind die Versuche, die noch bleiben, oder die Sekunden, die man wartet.
 */
public record BarrelPinResultPayload(BlockPos barrel, int result, int number) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<BarrelPinResultPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("barrel_pin_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BarrelPinResultPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, BarrelPinResultPayload::barrel,
            ByteBufCodecs.VAR_INT, BarrelPinResultPayload::result,
            ByteBufCodecs.VAR_INT, BarrelPinResultPayload::number,
            BarrelPinResultPayload::new);

    @Override
    public CustomPacketPayload.Type<BarrelPinResultPayload> type() {
        return TYPE;
    }
}
