package io.github.sirschrolli.kingdomsatwar.season;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Der Kalender einer Welt (seit 1.1; Anhang an der Oberwelt, den auch die Spieler bekommen).
 *
 * <p>Wie lang eine Jahreszeit ist, lässt sich einstellen. Damit dabei nichts springt, geht der Kalender der Uhr der Welt um einige Tage
 * voraus: Die laufende Jahreszeit bleibt, und von ihr ist so viel vorbei wie zuvor.
 *
 * @param days  so viele Tage hat eine Jahreszeit
 * @param ahead um so viele Tage geht der Kalender der Uhr voraus
 */
public record SeasonCalendar(int days, int ahead) {
    /** Noch keiner: eine neue Welt oder eine aus der Zeit vor 1.1. */
    public static final SeasonCalendar NONE = new SeasonCalendar(0, 0);
    /** Vor 1.1 hatte jede Jahreszeit acht Tage. */
    public static final SeasonCalendar OLD = new SeasonCalendar(Seasons.MOON, 0);

    public static final MapCodec<SeasonCalendar> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.INT.fieldOf("days").forGetter(SeasonCalendar::days),
            Codec.INT.optionalFieldOf("ahead", 0).forGetter(SeasonCalendar::ahead)
    ).apply(instance, SeasonCalendar::new));

    public static final StreamCodec<ByteBuf, SeasonCalendar> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SeasonCalendar::days,
            ByteBufCodecs.VAR_INT, SeasonCalendar::ahead, SeasonCalendar::new);

    /** Gibt es ihn schon? */
    public boolean known() {
        return this.days > 0;
    }

    /** Die Jahreszeit am Tag {@code day} der Welt (ihr erster Tag ist Frühling). */
    public Season season(long day) {
        return Season.values()[(int) Math.floorMod(Math.floorDiv(day + this.ahead, (long) this.days), 4L)];
    }

    /** Der wievielte Tag der Jahreszeit das ist (ab 0). */
    public int dayOf(long day) {
        return (int) Math.floorMod(day + this.ahead, (long) this.days);
    }

    /**
     * Der Kalender mit {@code length} Tagen je Jahreszeit, in dem heute ({@code today}, Tag der Welt) alles weitergeht, wo es war: dieselbe
     * Jahreszeit, und derselbe Teil von ihr ist vorbei (Tag 3 von 8 wird Tag 12 von 32). Am allerersten Tag beginnt das Jahr.
     */
    public SeasonCalendar withLength(int length, long today) {
        if (length == this.days) {
            return this;
        }
        int at = today + this.ahead <= 0 ? 0 : Math.max(0, (this.dayOf(today) + 1) * length / this.days - 1);
        long wanted = this.season(today).ordinal() * (long) length + at;
        return new SeasonCalendar(length, (int) Math.floorMod(wanted - today, 4L * length));
    }
}
