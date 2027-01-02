package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel: Der Kochgang {@code session} beginnt – die Minispiele laufen; {@code seed} legt ihren Verlauf fest. */
public record CookStartPayload(int session, long seed) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CookStartPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("cook_start"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CookStartPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CookStartPayload::session, ByteBufCodecs.VAR_LONG, CookStartPayload::seed, CookStartPayload::new);

    @Override
    public CustomPacketPayload.Type<CookStartPayload> type() {
        return TYPE;
    }
}
