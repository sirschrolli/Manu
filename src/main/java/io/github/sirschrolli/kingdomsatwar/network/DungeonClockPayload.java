package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server an Spiel (seit 3.3.2): die Frist des Dungeons, in dem man ist – für die Sanduhr am Bildschirmrand. {@code left} und {@code total}
 * in Ticks; {@code kind}: 0 die Sanduhr (goldener Sand), 1 der Einsturz (grauer Staub), 2 die fünf Minuten nach dem Sieg (roter Sand).
 * Kommt zweimal je Sekunde, solange die Frist läuft; bleibt sie aus, verschwindet die Sanduhr.
 */
public record DungeonClockPayload(int left, int total, int kind) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<DungeonClockPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("dungeon_clock"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DungeonClockPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DungeonClockPayload::left, ByteBufCodecs.VAR_INT, DungeonClockPayload::total,
            ByteBufCodecs.VAR_INT, DungeonClockPayload::kind, DungeonClockPayload::new);

    public static final int HOURGLASS = 0;
    public static final int COLLAPSE = 1;
    public static final int CONQUERED = 2;

    @Override
    public CustomPacketPayload.Type<DungeonClockPayload> type() {
        return TYPE;
    }
}
