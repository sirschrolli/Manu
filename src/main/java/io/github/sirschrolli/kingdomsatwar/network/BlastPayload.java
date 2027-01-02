package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (Teil 10): Hier kracht es ({@link io.github.sirschrolli.kingdomsatwar.siege.Blasts}) – Ort, Richtung (oder halbes Maß), Stärke und das getroffene Gestein. */
public record BlastPayload(int kind, double x, double y, double z, float dx, float dy, float dz, float power, int stone) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<BlastPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("blast"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BlastPayload> STREAM_CODEC = StreamCodec.of((buffer, p) -> {
        buffer.writeVarInt(p.kind);
        buffer.writeDouble(p.x);
        buffer.writeDouble(p.y);
        buffer.writeDouble(p.z);
        buffer.writeFloat(p.dx);
        buffer.writeFloat(p.dy);
        buffer.writeFloat(p.dz);
        buffer.writeFloat(p.power);
        buffer.writeVarInt(p.stone);
    }, buffer -> new BlastPayload(buffer.readVarInt(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readFloat(), buffer.readFloat(), buffer.readFloat(),
            buffer.readFloat(), buffer.readVarInt()));

    @Override
    public CustomPacketPayload.Type<BlastPayload> type() {
        return TYPE;
    }
}
