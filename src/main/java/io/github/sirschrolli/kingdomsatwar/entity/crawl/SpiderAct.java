package io.github.sirschrolli.kingdomsatwar.entity.crawl;

import org.jspecify.annotations.Nullable;

/** Was ein krabbelndes Wesen gerade Besonderes tut (seit 2.0); {@code clip} heißt die Bewegung dazu in seiner Datei. (Nur anhängen: Übertragen wird die Nummer.) */
public enum SpiderAct {
    NONE(null),
    /** Reglos an der Decke, die Beine angezogen. */
    LURK("lauern"),
    /** Es lässt sich fallen. */
    FALL("sturz"),
    LAND("landen"),
    /** Es hängt an seinem Faden, den Kopf nach unten. */
    THREAD("faden"),
    /** Heruntergeschlagen: Es liegt auf dem Rücken und strampelt. */
    BACK("ruecken"),
    THREAT("drohen"),
    BITE("biss"),
    /** Ihr eigener Angriff (jede Art hat genau einen). */
    ATTACK("angriff", true),
    /** Mitten im Vorstoß. */
    RUSH("stoss", true),
    /** Sie hält jemanden gepackt. */
    HOLD("halten", true),
    /** Sie verbirgt sich, sitzt verborgen da, bricht hervor. */
    HIDE("tarnen", true),
    HIDDEN("getarnt", true),
    EMERGE("hervor", true),
    /** Mitten im Sprung. */
    LEAP("sprung", true),
    /** Unter der Erde, unterwegs. */
    UNDER("unter", true);

    private static final SpiderAct[] ALL = values();
    private final @Nullable String clip;
    private final boolean own;

    SpiderAct(@Nullable String clip) {
        this(clip, false);
    }

    SpiderAct(@Nullable String clip, boolean own) {
        this.clip = clip;
        this.own = own;
    }

    /** Gehört sie zum eigenen Angriff oder zur Tarnung (und nicht zum Klettern)? */
    public boolean own() {
        return this.own;
    }

    public @Nullable String clip() {
        return this.clip;
    }

    static SpiderAct byId(int id) {
        return id >= 0 && id < ALL.length ? ALL[id] : NONE;
    }
}
