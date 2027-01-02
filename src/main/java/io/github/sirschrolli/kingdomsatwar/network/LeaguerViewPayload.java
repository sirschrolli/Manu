package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (Teil 10): wie es um die Burg steht, vor der der Feldherrentisch steht ({@link io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers}). {@code running}: Die Belagerung
 * läuft schon; sonst zeigt das Fenster, was noch fehlt.
 */
public record LeaguerViewPayload(BlockPos table, String realm, boolean running, float stores, float full, int garrison, int garrisonFull, int tents, int soldiers, int distance, int day,
        int came, int caught, int sorties, boolean flag, boolean demand, Component ruler) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<LeaguerViewPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("leaguer_view"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LeaguerViewPayload> STREAM_CODEC = StreamCodec.of((buffer, p) -> {
        buffer.writeBlockPos(p.table);
        buffer.writeUtf(p.realm);
        buffer.writeBoolean(p.running);
        buffer.writeFloat(p.stores);
        buffer.writeFloat(p.full);
        buffer.writeVarInt(p.garrison);
        buffer.writeVarInt(p.garrisonFull);
        buffer.writeVarInt(p.tents);
        buffer.writeVarInt(p.soldiers);
        buffer.writeVarInt(p.distance);
        buffer.writeVarInt(p.day);
        buffer.writeVarInt(p.came);
        buffer.writeVarInt(p.caught);
        buffer.writeVarInt(p.sorties);
        buffer.writeBoolean(p.flag);
        buffer.writeBoolean(p.demand);
        ComponentSerialization.STREAM_CODEC.encode(buffer, p.ruler);
    }, buffer -> new LeaguerViewPayload(buffer.readBlockPos(), buffer.readUtf(), buffer.readBoolean(), buffer.readFloat(), buffer.readFloat(), buffer.readVarInt(), buffer.readVarInt(),
            buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(),
            buffer.readBoolean(), ComponentSerialization.STREAM_CODEC.decode(buffer)));

    @Override
    public CustomPacketPayload.Type<LeaguerViewPayload> type() {
        return TYPE;
    }
}
