package io.github.sirschrolli.kingdomsatwar.entity.sea.deep;

import org.jspecify.annotations.Nullable;

/** Was ein Fisch der Tiefe gerade tut: die Bewegung in seiner Datei (tools/wesen/tiefsee_clips.py) und wie lange sie dauert. */
public enum DeepAct {
    /** Er schwimmt (oder steht). */
    NONE(null, 0),
    /** Der Schlinger steht fast reglos im Dunkeln; nur der Köder schwingt. */
    LURK("lauern", 0),
    HUNT("jagen", 0),
    /** Die Lichter gehen an, das Maul klappt auf: Jetzt noch zur Seite! */
    WARN("warnen", 26),
    SNAP("schnappen", 20),
    /** Er hat jemanden im Maul und wirft ihn hin und her. */
    HOLD("halten", 0),
    LET_GO("loslassen", 16),
    /** Der Aal ringelt sich und lädt auf. */
    CHARGE("laden", 28),
    DISCHARGE("entladen", 18),
    BITE("biss", 16);

    /** Wann das Maul zuklappt, wann der Strom überspringt, wann ein gewöhnlicher Biss trifft. */
    public static final int SNAP_HIT = 7;
    public static final int SHOCK = 2;

    private static final DeepAct[] ALL = values();

    public final @Nullable String clip;
    /** Dauer in Ticks (0: bis er aufhört). */
    public final int ticks;

    DeepAct(@Nullable String clip, int ticks) {
        this.clip = clip;
        this.ticks = ticks;
    }

    static DeepAct of(int ordinal) {
        return ordinal >= 0 && ordinal < ALL.length ? ALL[ordinal] : NONE;
    }
}
