package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (seit 1.0 Beta 18): was beim Start der Welt gerade ansteht – die Frage „allein oder gemeinsam“, der Warteraum mit allen,
 * die da sind, oder nichts mehr. {@code world}: Name der Welt (auf einem eigenen Server leer – dort kennt das Spiel selbst einen besseren);
 * {@code intro}: ob alle zusammen das Intro ansehen; {@code countdown}: Ticks bis zum Start (−1: noch nicht gedrückt); {@code address} und
 * {@code port}: wie man im Heimnetz dazukommt (Port 0: die Welt ist nicht offen); {@code failed}: sie ließ sich nicht öffnen;
 * {@code owner}: ob einem die Welt gehört, und {@code remembered}: was sie sich gemerkt hat („alone“, „together“ oder nichts).
 */
public record LobbyPayload(Phase phase, String world, UUID host, List<Entry> players, boolean intro, int countdown, String address, int port,
        boolean failed, boolean owner, String remembered) implements CustomPacketPayload {
    public enum Phase {
        /** Nichts (mehr) zu tun: Man spielt. */
        NONE,
        /** Die Frage in der eigenen Welt: allein oder gemeinsam? */
        ASK_WORLD,
        /** Die Frage an den ersten Spieler eines eigenen Servers: sofort los oder auf Freunde warten? */
        ASK_SERVER,
        /** Man ist im Warteraum. */
        ROOM;

        private static final Phase[] ALL = values();

        public boolean asks() {
            return this == ASK_WORLD || this == ASK_SERVER;
        }
    }

    /** Einer im Warteraum: wer er ist und ob er bereit ist. */
    public record Entry(UUID id, String name, boolean ready) {}

    private static final UUID NOBODY = new UUID(0L, 0L);
    public static final CustomPacketPayload.Type<LobbyPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("lobby"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LobbyPayload> STREAM_CODEC = StreamCodec.of((buf, p) -> {
        buf.writeVarInt(p.phase.ordinal());
        buf.writeUtf(p.world, 128);
        UUIDUtil.STREAM_CODEC.encode(buf, p.host);
        buf.writeVarInt(p.players.size());
        for (Entry entry : p.players) {
            UUIDUtil.STREAM_CODEC.encode(buf, entry.id);
            buf.writeUtf(entry.name, 64);
            buf.writeBoolean(entry.ready);
        }
        buf.writeBoolean(p.intro);
        buf.writeVarInt(p.countdown + 1);
        buf.writeUtf(p.address, 64);
        buf.writeVarInt(p.port);
        buf.writeBoolean(p.failed);
        buf.writeBoolean(p.owner);
        buf.writeUtf(p.remembered, 16);
    }, buf -> {
        Phase phase = Phase.ALL[Math.floorMod(buf.readVarInt(), Phase.ALL.length)];
        String world = buf.readUtf(128);
        UUID host = UUIDUtil.STREAM_CODEC.decode(buf);
        int size = Math.min(buf.readVarInt(), 256);
        List<Entry> players = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            players.add(new Entry(UUIDUtil.STREAM_CODEC.decode(buf), buf.readUtf(64), buf.readBoolean()));
        }
        return new LobbyPayload(phase, world, host, players, buf.readBoolean(), buf.readVarInt() - 1, buf.readUtf(64), buf.readVarInt(),
                buf.readBoolean(), buf.readBoolean(), buf.readUtf(16));
    });

    public LobbyPayload {
        players = List.copyOf(players);
    }

    /** Es steht nichts an. */
    public static LobbyPayload none(boolean owner, String remembered) {
        return new LobbyPayload(Phase.NONE, "", NOBODY, List.of(), false, -1, "", 0, false, owner, remembered);
    }

    /** Die Frage. */
    public static LobbyPayload ask(Phase phase, String world, boolean owner) {
        return new LobbyPayload(phase, world, NOBODY, List.of(), false, -1, "", 0, false, owner, "");
    }

    @Override
    public CustomPacketPayload.Type<LobbyPayload> type() {
        return TYPE;
    }
}
