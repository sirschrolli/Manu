package io.github.sirschrolli.kingdomsatwar.network;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server an Spiel (Teil 10): alle Hauptleute, die du kennst – das Fenster öffnet sich. */
public record CaptainListPayload(List<Entry> captains) implements CustomPacketPayload {
    /**
     * Ein Hauptmann, wie der Spieler ihn kennt.
     *
     * @param badge  Name, Rang, Narben, Waffe ({@code CaptainBadge})
     * @param flaw   seine Schwäche (leer: noch unbekannt)
     * @param status 0 bereit, 1 im Feld, 2 heilt, 3 in deinem Dienst, 4 in fremdem Dienst, 5 gefallen
     * @param days   so viele Tage heilt er noch
     */
    public record Entry(String realm, String badge, String flaw, int status, int days, int met, int escaped, int beaten, int wins) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Entry::realm,
                ByteBufCodecs.STRING_UTF8, Entry::badge,
                ByteBufCodecs.STRING_UTF8, Entry::flaw,
                ByteBufCodecs.VAR_INT, Entry::status,
                ByteBufCodecs.VAR_INT, Entry::days,
                ByteBufCodecs.VAR_INT, Entry::met,
                ByteBufCodecs.VAR_INT, Entry::escaped,
                ByteBufCodecs.VAR_INT, Entry::beaten,
                ByteBufCodecs.VAR_INT, Entry::wins,
                Entry::new);
    }

    public static final CustomPacketPayload.Type<CaptainListPayload> TYPE = new CustomPacketPayload.Type<>(KingdomsAtWar.id("captain_list"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CaptainListPayload> STREAM_CODEC = StreamCodec.composite(
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list()), CaptainListPayload::captains,
            CaptainListPayload::new);

    @Override
    public CustomPacketPayload.Type<CaptainListPayload> type() {
        return TYPE;
    }
}
