package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel: Öffne die Küche der Kochstelle bei {@code pos} ({@code station}: Herd, Ofen oder Brett). Seit 1.0 Beta 11 dazu,
 * welche Gerichte man auf dieser Welt kochen kann ({@code known}, Kennungen; {@code all}: alles – im Kreativmodus).
 */
public record KitchenOpenPayload(BlockPos pos, int station, List<String> known, boolean all) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<KitchenOpenPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("kitchen_open"));
    public static final StreamCodec<RegistryFriendlyByteBuf, KitchenOpenPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, KitchenOpenPayload::pos, ByteBufCodecs.VAR_INT, KitchenOpenPayload::station,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(512)), KitchenOpenPayload::known, ByteBufCodecs.BOOL, KitchenOpenPayload::all,
            KitchenOpenPayload::new);

    @Override
    public CustomPacketPayload.Type<KitchenOpenPayload> type() {
        return TYPE;
    }
}
