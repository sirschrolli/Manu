package io.github.sirschrolli.kingdomsatwar.world.ambience;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.Mth;

/**
 * Wer als Nächstes drankommt (seit 2.0): Die Profile sagen, wie oft sich eine Stimme meldet, der Chor sorgt für Abwechslung. Wer eben erst sang,
 * hält sich zurück, wer lange nicht zu hören war, drängt nach vorn; von derselben Art singen höchstens zwei zugleich, und schweigt die Landschaft
 * eine Weile, meldet sich bald jemand – aber nie schreit alles durcheinander.
 */
public final class Chorus {
    /** So viele singen höchstens zugleich (am Morgen kommt es dahin). */
    public static final int MOST = 6;
    /** So viele derselben Art höchstens. */
    public static final int SAME = 2;

    private final Map<String, Integer> started = new HashMap<>();
    private final Map<String, Integer> singing = new HashMap<>();
    private int crowd;
    private int heard = Integer.MIN_VALUE / 2;

    public void clear() {
        this.started.clear();
        this.singing.clear();
        this.crowd = 0;
        this.heard = Integer.MIN_VALUE / 2;
    }

    /** Irgendetwas war gerade zu hören. */
    public void heard(int tick) {
        this.heard = tick;
    }

    /** Diese Stimme meldet sich einmal (sie zieht vorbei, sie knackt) und bleibt nicht. */
    public void passes(Voice voice, int tick) {
        this.started.put(voice.sound(), tick);
        this.heard = tick;
    }

    /** Einer setzt sich und singt. */
    public void begins(Voice voice, int tick) {
        this.passes(voice, tick);
        this.singing.merge(voice.sound(), 1, Integer::sum);
        this.crowd++;
    }

    /** Einer hört auf. */
    public void ends(Voice voice) {
        if (this.singing.getOrDefault(voice.sound(), 0) > 0) {
            this.singing.merge(voice.sound(), -1, Integer::sum);
            this.crowd--;
        }
    }

    public int crowd() {
        return this.crowd;
    }

    /** Darf noch einer dieser Art dazu (auch als Antwort)? */
    public boolean room(Voice voice) {
        return this.crowd < MOST && this.singing.getOrDefault(voice.sound(), 0) < SAME;
    }

    /** Seit wie vielen Ticks sich diese Stimme nicht neu gemeldet hat. */
    public int since(Voice voice, int tick) {
        return tick - this.started.getOrDefault(voice.sound(), tick - 4000);
    }

    /** Wie gern sie jetzt anfinge: 0 gar nicht, 1 so oft wie im Profil, mehr, wenn sie lange nicht dran war oder alles schweigt. */
    public float eager(Voice voice, int tick) {
        int since = this.since(voice, tick);
        if (since < 70 || !this.room(voice)) {
            return 0.0f;
        }
        float fresh = since < 700 ? Mth.lerp(since / 700.0f, 0.15f, 1.0f) : Math.min(1.7f, 1.0f + (since - 700) / 2600.0f);
        if (this.singing.getOrDefault(voice.sound(), 0) > 0) {
            fresh *= 0.4f;
        }
        float room = switch (this.crowd) {
            case 0, 1 -> 1.0f;
            case 2 -> 0.75f;
            case 3 -> 0.5f;
            default -> 0.25f;
        };
        // dreieinhalb Sekunden Stille sind schön, zehn sind genug
        float silence = 1.0f + 3.4f * Mth.clamp((tick - this.heard - 70.0f) / 140.0f, 0.0f, 1.0f);
        return fresh * room * silence;
    }
}
