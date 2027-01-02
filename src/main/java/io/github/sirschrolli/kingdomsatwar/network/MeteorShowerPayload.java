package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (seit 2.4.2): Fallen Sternschnuppen über der Oberwelt? Dann ziehen dort Leuchtspuren über den Himmel. */
public record MeteorShowerPayload(boolean active) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<MeteorShowerPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("meteor_shower"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MeteorShowerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, MeteorShowerPayload::active, MeteorShowerPayload::new);

    @Override
    public CustomPacketPayload.Type<MeteorShowerPayload> type() {
        return TYPE;
    }
}
