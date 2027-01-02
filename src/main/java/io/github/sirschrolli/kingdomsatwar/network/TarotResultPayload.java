package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (seit 3.6.1): die Karte an Platz {@code slot} ist {@code card} (Ordnungszahl in {@code TarotCard}) – aufdecken. */
public record TarotResultPayload(int slot, int card) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<TarotResultPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("tarot_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TarotResultPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TarotResultPayload::slot,
            ByteBufCodecs.VAR_INT, TarotResultPayload::card,
            TarotResultPayload::new);

    @Override
    public CustomPacketPayload.Type<TarotResultPayload> type() {
        return TYPE;
    }
}
