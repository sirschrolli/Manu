package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server an Spiel (seit 1.0 Beta 18): wie es der Gruppe gerade geht – zweimal in der Sekunde, für die Anzeige am linken Bildrand und das
 * Gruppenfenster. Ohne Mitglieder ist man allein unterwegs; {@code invitations}: wer einen gerade einlädt; {@code chat}: ob alles, was
 * man schreibt, nur an die Gruppe geht.
 */
public record GroupPayload(UUID leader, List<Entry> members, List<Invitation> invitations, boolean chat) implements CustomPacketPayload {
    /**
     * Ein Mitglied: ob es da ist, Heldenstufe, Leben, Absorption, wo es steht, wie viele Sekunden es noch am Boden liegt (0: es steht) und
     * wie viele Soldaten man ihm geliehen hat.
     */
    public record Entry(UUID id, String name, boolean online, int level, float health, float maxHealth, float absorption, Identifier dimension,
            float x, float y, float z, int downed, int lent) {
        static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.of((buf, e) -> {
            UUIDUtil.STREAM_CODEC.encode(buf, e.id);
            buf.writeUtf(e.name, 64);
            buf.writeBoolean(e.online);
            buf.writeVarInt(e.level);
            buf.writeFloat(e.health);
            buf.writeFloat(e.maxHealth);
            buf.writeFloat(e.absorption);
            Identifier.STREAM_CODEC.encode(buf, e.dimension);
            buf.writeFloat(e.x);
            buf.writeFloat(e.y);
            buf.writeFloat(e.z);
            buf.writeVarInt(e.downed);
            buf.writeVarInt(e.lent);
        }, buf -> new Entry(UUIDUtil.STREAM_CODEC.decode(buf), buf.readUtf(64), buf.readBoolean(), buf.readVarInt(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), Identifier.STREAM_CODEC.decode(buf), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readVarInt(),
                buf.readVarInt()));
    }

    /** Eine offene Einladung: von wem. */
    public record Invitation(UUID from, String name) {
        static final StreamCodec<RegistryFriendlyByteBuf, Invitation> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Invitation::from, ByteBufCodecs.STRING_UTF8, Invitation::name, Invitation::new);
    }

    public static final CustomPacketPayload.Type<GroupPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("group"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GroupPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, GroupPayload::leader,
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list(16)), GroupPayload::members,
            Invitation.STREAM_CODEC.apply(ByteBufCodecs.list(16)), GroupPayload::invitations,
            ByteBufCodecs.BOOL, GroupPayload::chat, GroupPayload::new);

    @Override
    public CustomPacketPayload.Type<GroupPayload> type() {
        return TYPE;
    }
}
