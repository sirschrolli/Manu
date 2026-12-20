package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel: Öffne die Küche der Kochstelle bei {@code pos} ({@code station}: Herd, Ofen oder Brett). */
public record KitchenOpenPayload(BlockPos pos, int station) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<KitchenOpenPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("kitchen_open"));
    public static final StreamCodec<RegistryFriendlyByteBuf, KitchenOpenPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, KitchenOpenPayload::pos, ByteBufCodecs.VAR_INT, KitchenOpenPayload::station, KitchenOpenPayload::new);

    @Override
    public CustomPacketPayload.Type<KitchenOpenPayload> type() {
        return TYPE;
    }
}
