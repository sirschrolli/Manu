package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (Teil 10): Ein Bote trägt vor, was sein Reich will ({@link io.github.sirschrolli.kingdomsatwar.war.feud.Feuds}). {@code war}: Es liegt mit dem Spieler im Krieg und
 * bietet dafür auch Frieden. {@code both}: Der Spieler hat schon das Gold der anderen Seite.
 */
public record OpenFeudPayload(int entity, String realm, String foe, int cause, int price, boolean haggled, boolean war, boolean both, int strength, int foeStrength, int distance)
        implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenFeudPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("open_feud"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenFeudPayload> STREAM_CODEC = StreamCodec.of((buffer, p) -> {
        buffer.writeVarInt(p.entity);
        buffer.writeUtf(p.realm);
        buffer.writeUtf(p.foe);
        buffer.writeVarInt(p.cause);
        buffer.writeVarInt(p.price);
        buffer.writeBoolean(p.haggled);
        buffer.writeBoolean(p.war);
        buffer.writeBoolean(p.both);
        buffer.writeVarInt(p.strength);
        buffer.writeVarInt(p.foeStrength);
        buffer.writeVarInt(p.distance);
    }, buffer -> new OpenFeudPayload(buffer.readVarInt(), buffer.readUtf(), buffer.readUtf(), buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(), buffer.readBoolean(),
            buffer.readBoolean(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()));

    @Override
    public CustomPacketPayload.Type<OpenFeudPayload> type() {
        return TYPE;
    }
}
