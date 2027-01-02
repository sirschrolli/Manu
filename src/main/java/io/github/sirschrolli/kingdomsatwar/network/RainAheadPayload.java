package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (seit 2.0): In so vielen Ticks fängt es an zu regnen – kurz davor verstummen die Vögel. {@code -1}: doch nicht. */
public record RainAheadPayload(int ticks) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<RainAheadPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("rain_ahead"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RainAheadPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RainAheadPayload::ticks, RainAheadPayload::new);

    @Override
    public CustomPacketPayload.Type<RainAheadPayload> type() {
        return TYPE;
    }
}
