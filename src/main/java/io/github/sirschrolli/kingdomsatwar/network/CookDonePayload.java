package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/**
 * Server an Spiel: Der Kochgang {@code session} ist fertig – {@code count} Portionen in der Güte {@code quality} (0 einfach … 3
 * meisterhaft) mit {@code score} Punkten; {@code quality} unter 0: Es ist nichts geworden (etwa weil Zutaten fehlen). {@code cupboards}: was jetzt noch in den Schränken
 * der Küche liegt (2.0).
 */
public record CookDonePayload(int session, int quality, int count, int score, List<ItemStack> cupboards) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CookDonePayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("cook_done"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CookDonePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CookDonePayload::session, ByteBufCodecs.INT, CookDonePayload::quality, ByteBufCodecs.VAR_INT, CookDonePayload::count,
            ByteBufCodecs.VAR_INT, CookDonePayload::score, ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(256)), CookDonePayload::cupboards, CookDonePayload::new);

    @Override
    public CustomPacketPayload.Type<CookDonePayload> type() {
        return TYPE;
    }
}
