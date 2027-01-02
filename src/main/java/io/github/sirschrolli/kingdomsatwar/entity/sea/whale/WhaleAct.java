package io.github.sirschrolli.kingdomsatwar.entity.sea.whale;

import org.jspecify.annotations.Nullable;

/** Was ein Wal gerade vorführt: die Bewegung in seiner Datei (tools/wesen/wal_clips.py) und wie lange sie dauert. */
public enum WhaleAct {
    NONE(null, 0),
    /** Ausatmen an der Oberfläche. */
    BLOW("blas", 36),
    /** Er krümmt den Rücken, die Fluke steigt aus dem Wasser, dann ist er fort. */
    DIVE("abtauchen", 90),
    BREACH("sprung", 60),
    /** Die Fluke klatscht aufs Wasser (oder auf einen Angreifer). */
    SLAP("schlag", 46),
    /** Auf der Seite liegend schlägt er zweimal mit der langen Brustflosse. */
    WAVE("winken", 100),
    SING("singen", 0),
    /** Aufrecht im Wasser, der Kopf schaut heraus. */
    SPY("spaehen", 0),
    FEED("fressen", 48),
    /** Zwei Narwale kreuzen die Stoßzähne. */
    FENCE("fechten", 90),
    BITE("biss", 16);

    /** Wann die Fluke aufschlägt. */
    public static final int SLAP_HIT = 22;
    /** Wann die Flosse aufs Wasser klatscht. */
    public static final int WAVE_ONE = 36;
    public static final int WAVE_TWO = 76;
    public static final int BITE_HIT = 8;

    private static final WhaleAct[] ALL = values();

    public final @Nullable String clip;
    /** Dauer in Ticks (0: bis er aufhört). */
    public final int ticks;

    WhaleAct(@Nullable String clip, int ticks) {
        this.clip = clip;
        this.ticks = ticks;
    }

    static WhaleAct of(int ordinal) {
        return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : NONE;
    }
}
