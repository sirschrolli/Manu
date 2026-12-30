package io.github.sirschrolli.kingdomsatwar.entity.creature.creeper;

import org.jspecify.annotations.Nullable;

/** Was ein Kriecher gerade tut (seit 2.0): Der Server sagt es an, das Bild spielt die Bewegung seiner Art dazu. Geht als Nummer übers Netz. */
public enum CreeperAct {
    NONE(null),
    /** Getarnt: still am Boden, für das Auge ein Stumpf, ein Fels, ein Schneehaufen. */
    HIDDEN("tarn"),
    /** Er bricht aus der Tarnung hervor. */
    RISE("auf"),
    /** Er legt sich in die Tarnung. */
    HIDE("ab"),
    /** Seine Attacke. */
    ATTACK("angriff"),
    /** Er stürmt oder rollt los (so schnell gespielt, wie er vorankommt). */
    RUSH("sturm", "rollen"),
    /** Wie der Sturm endet: Er stößt zu oder rollt sich wieder auf. */
    FINISH("stoss", "ausrollen"),
    /** Er zieht sich zu einem Faden zusammen und ist fort … */
    VANISH("weg"),
    /** … und an anderer Stelle wieder da. */
    APPEAR("da"),
    /** Er ist zerplatzt: Seine Teile fliegen. */
    BURST(null);

    private static final CreeperAct[] ALL = values();
    private final @Nullable String clip;
    private final @Nullable String other;

    CreeperAct(@Nullable String clip) {
        this(clip, null);
    }

    CreeperAct(@Nullable String clip, @Nullable String other) {
        this.clip = clip;
        this.other = other;
    }

    /** Wie die Bewegung bei dieser Art heißt ({@code null}: keine eigene). */
    public @Nullable String clip(String kind) {
        return this.other != null && kind.equals("berg") ? this.other : this.clip;
    }

    public static CreeperAct byId(int id) {
        return id >= 0 && id < ALL.length ? ALL[id] : NONE;
    }
}
