package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel: So sehr bannen den Spieler gerade die Augen auf Iridias Flügeln (0: gar nicht, 1: ganz). */
public record IridiaHexPayload(int entity, float hex) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<IridiaHexPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("iridia_hex"));
    public static final StreamCodec<RegistryFriendlyByteBuf, IridiaHexPayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, IridiaHexPayload::entity, ByteBufCodecs.FLOAT, IridiaHexPayload::hex, IridiaHexPayload::new);

    @Override
    public CustomPacketPayload.Type<IridiaHexPayload> type() {
        return TYPE;
    }
}
