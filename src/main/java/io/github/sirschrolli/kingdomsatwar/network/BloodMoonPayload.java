package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (seit 2.4.0): Scheint der Blutmond über der Oberwelt? Dann färbt sich dort der Himmel rot. */
public record BloodMoonPayload(boolean active) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<BloodMoonPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("blood_moon"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BloodMoonPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, BloodMoonPayload::active, BloodMoonPayload::new);

    @Override
    public CustomPacketPayload.Type<BloodMoonPayload> type() {
        return TYPE;
    }
}
