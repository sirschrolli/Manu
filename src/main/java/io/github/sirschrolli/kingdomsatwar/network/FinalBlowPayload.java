package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Ein Boss ist gefallen (seit 2.0): Auf dem Bildschirm vergeht die Zeit einen Augenblick lang langsamer ({@code millis}: wie lange) – siehe {@code arms.FinalBlow}. */
public record FinalBlowPayload(int entity, int millis) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<FinalBlowPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("final_blow"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FinalBlowPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FinalBlowPayload::entity, ByteBufCodecs.VAR_INT, FinalBlowPayload::millis, FinalBlowPayload::new);

    @Override
    public CustomPacketPayload.Type<FinalBlowPayload> type() {
        return TYPE;
    }
}
