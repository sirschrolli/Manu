package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.war.honour.FallenBook;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (Teil 10): das Buch der Gefallenen ({@code total}: alle, auch die, deren Namen schon herausgefallen sind). */
public record FallenBookPayload(int total, List<FallenBook.Fallen> men) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<FallenBookPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("fallen_book"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FallenBookPayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, FallenBookPayload::total,
            FallenBook.Fallen.STREAM_CODEC.apply(ByteBufCodecs.list(FallenBook.KEEPS)), FallenBookPayload::men, FallenBookPayload::new);

    @Override
    public CustomPacketPayload.Type<FallenBookPayload> type() {
        return TYPE;
    }
}
