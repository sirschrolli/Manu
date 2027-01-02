package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeDish;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/**
 * Server an Spiel: Öffne die Küche der Kochstelle bei {@code pos} ({@code station}: Herd, Ofen oder Brett). Seit 1.0 Beta 11 dazu,
 * welche Gerichte man auf dieser Welt kochen kann ({@code known}, Kennungen; {@code all}: alles – im Kreativmodus). Seit 1.1 auch die
 * Gerichte der einfachen Küche dieser Stelle ({@code home}): Sie entstehen auf dem Server aus dessen Rezepten. Seit 2.0 dazu, was in den Schränken der Küche liegt
 * ({@code cupboards}).
 */
public record KitchenOpenPayload(BlockPos pos, int station, List<String> known, boolean all, List<HomeDish> home, List<ItemStack> cupboards) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<KitchenOpenPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("kitchen_open"));
    public static final StreamCodec<RegistryFriendlyByteBuf, KitchenOpenPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, KitchenOpenPayload::pos, ByteBufCodecs.VAR_INT, KitchenOpenPayload::station,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(512)), KitchenOpenPayload::known, ByteBufCodecs.BOOL, KitchenOpenPayload::all,
            HomeDish.STREAM_CODEC.apply(ByteBufCodecs.list(1024)), KitchenOpenPayload::home,
            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(256)), KitchenOpenPayload::cupboards, KitchenOpenPayload::new);

    @Override
    public CustomPacketPayload.Type<KitchenOpenPayload> type() {
        return TYPE;
    }
}
