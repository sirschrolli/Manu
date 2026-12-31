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
    BITE("biss");

    private static final SpiderAct[] ALL = values();
    private final @Nullable String clip;

    SpiderAct(@Nullable String clip) {
        this.clip = clip;
    }

    public @Nullable String clip() {
        return this.clip;
    }

    static SpiderAct byId(int id) {
        return id >= 0 && id < ALL.length ? ALL[id] : NONE;
    }
}
