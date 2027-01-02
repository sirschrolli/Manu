package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (seit 3.7.1): Die Erde bebt (ein Vulkan grollt oder bricht aus) – so stark (0 bis 1). */
public record VolcanoShakePayload(float strength) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<VolcanoShakePayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("volcano_shake"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VolcanoShakePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, VolcanoShakePayload::strength, VolcanoShakePayload::new);

    @Override
    public CustomPacketPayload.Type<VolcanoShakePayload> type() {
        return TYPE;
    }
}
