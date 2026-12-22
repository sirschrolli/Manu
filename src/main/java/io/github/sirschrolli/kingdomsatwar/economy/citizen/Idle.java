package io.github.sirschrolli.kingdomsatwar.economy.citizen;

import java.util.Locale;

/**
 * Warum ein Bürger gerade nicht arbeitet (seit 1.0 Beta 18). Das Stadtfenster (Reiter „Bewohner“) und ein Rechtsklick auf den Bürger
 * sagen es – und was hilft (Texte {@code citizen.kingdomsatwar.idle.<id>}).
 */
public enum Idle {
    /** Er arbeitet (oder es gibt keinen besonderen Grund). */
    NONE,
    /** Feierabend. */
    OFF,
    /** Es ist Gefahr: Er bringt sich in Sicherheit. */
    ALARM,
    /** Er hat heute nichts zu essen bekommen. */
    HUNGRY,
    /** Er hat keine Werkstatt. */
    NO_WORKPLACE,
    /** Der Baumeister hat keine Baustelle. */
    NO_PROJECT,
    /** Der Baumeister wartet auf Baustoffe. */
    MATERIAL,
    /** Der Holzfäller findet keinen Baum. */
    NO_TREE,
    /** Truhe und Lager sind voll. */
    FULL;

    /** Steht er deshalb wartend herum (statt frei zu haben oder sich zu verstecken)? */
    public boolean waits() {
        return this == NO_WORKPLACE || this == NO_PROJECT || this == MATERIAL || this == NO_TREE || this == FULL;
    }

    public String key() {
        return "citizen.kingdomsatwar.idle." + this.name().toLowerCase(Locale.ROOT);
    }
}
