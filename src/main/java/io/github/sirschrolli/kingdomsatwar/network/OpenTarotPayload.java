package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (seit 3.6.1): die Wahrsagerin {@code entity} legt drei verdeckte Karten aus; eine Lesung kostet {@code price} Bronze. */
public record OpenTarotPayload(int entity, int price) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenTarotPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("open_tarot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenTarotPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenTarotPayload::entity,
            ByteBufCodecs.VAR_INT, OpenTarotPayload::price,
            OpenTarotPayload::new);

    @Override
    public CustomPacketPayload.Type<OpenTarotPayload> type() {
        return TYPE;
    }
}
