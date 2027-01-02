package io.github.sirschrolli.kingdomsatwar.world.ambience;

import io.github.sirschrolli.kingdomsatwar.season.Season;
import net.minecraft.util.Mth;

/**
 * Wie es gerade ist (seit 2.0): Tageszeit, Jahreszeit und Wetter – danach richtet sich, wer singt, zirpt, quakt oder schweigt.
 *
 * @param night    Nacht (die vier Tageszeiten ergeben zusammen 1; in der Dämmerung mischen sie sich)
 * @param dawn     Morgendämmerung
 * @param day      Tag
 * @param dusk     Abenddämmerung
 * @param season   Jahreszeit
 * @param seasonal Spürt diese Landschaft die Jahreszeiten (Dschungel, Wüsten und Meere nicht)?
 * @param rain     Regen hier (0 bis 1)
 * @param hush     Gleich regnet es: Die Vögel verstummen (0 bis 1)
 */
public record Moment(float night, float dawn, float day, float dusk, Season season, boolean seasonal, float rain, float hush) {
    /** Heller Tag, trocken, ohne Jahreszeit (für Welten ohne Sonne). */
    public static final Moment TIMELESS = new Moment(0.25f, 0.25f, 0.25f, 0.25f, Season.SPRING, false, 0.0f, 0.0f);

    /** @param clock Uhrzeit in Ticks (0 = sechs Uhr früh, 6000 = Mittag, 18000 = Mitternacht) */
    public static Moment of(long clock, Season season, boolean seasonal, float rain, float hush) {
        float t = Math.floorMod(clock, 24000L);
        // die Dämmerungen als Trapeze (morgens um den Sonnenaufgang bei 23000–0, abends um 12000–13500), dazwischen Tag oder Nacht
        float early = t > 12000.0f ? t - 24000.0f : t;
        float dawn = Math.min(ramp(early, -1700.0f, -700.0f), 1.0f - ramp(early, 1200.0f, 2600.0f));
        float dusk = Math.min(ramp(t, 11000.0f, 12200.0f), 1.0f - ramp(t, 13400.0f, 14600.0f));
        boolean light = t >= 0.0f && t < 12800.0f;
        float rest = Math.max(0.0f, 1.0f - dawn - dusk);
        return new Moment(light ? 0.0f : rest, dawn, light ? rest : 0.0f, dusk, season, seasonal, Mth.clamp(rain, 0.0f, 1.0f), Mth.clamp(hush, 0.0f, 1.0f));
    }

    private static float ramp(float t, float from, float to) {
        return Mth.clamp((t - from) / (to - from), 0.0f, 1.0f);
    }
}
