package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (seit 2.0): das Herbarium der Hängenden Gärten.
 *
 * @param givers wer die Blume gebracht hat, in der Reihenfolge von {@code gardens.Bloom} (leer: Sie fehlt noch)
 */
public record HerbariumPayload(List<String> givers) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<HerbariumPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("herbarium"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HerbariumPayload> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(64)),
            HerbariumPayload::givers, HerbariumPayload::new);

    @Override
    public CustomPacketPayload.Type<HerbariumPayload> type() {
        return TYPE;
    }
}
