package io.github.sirschrolli.kingdomsatwar.kitchen;

import java.util.Locale;

/**
 * Die vier Minispiele der Küche (1.0 Beta 9). Jedes gibt 0 bis 100 Punkte; ein Gericht verlangt eines oder zwei davon.
 *
 * <ul>
 * <li>{@link #STIR Rühren}: Der Löffel folgt einem leuchtenden Punkt, der im Topf kreist.</li>
 * <li>{@link #HEAT Hitze halten}: Mit gehaltener Taste schürt man das Feuer – der Zeiger soll im grünen Bereich bleiben.</li>
 * <li>{@link #FLIP Wenden}: Dreimal wenden, wenn die Bräune im goldenen Bereich steht.</li>
 * <li>{@link #CHOP Schneiden und Würzen}: fünf Schnitte im Takt, dann genau so viel Gewürz, wie es braucht.</li>
 * </ul>
 *
 * {@code minSeconds}: so lange dauert das Spiel mindestens (der Server zählt mit – schneller geht es nicht von Hand).
 */
public enum CookGame {
    STIR(8.0f, 7.0f),
    HEAT(10.0f, 9.0f),
    FLIP(7.5f, 4.0f),
    CHOP(7.0f, 4.5f);

    /** So lange dauert das Spiel ungefähr (für die Anzeige im Rezept). */
    public final float seconds;
    /** So lange dauert es mindestens. */
    public final float minSeconds;

    CookGame(float seconds, float minSeconds) {
        this.seconds = seconds;
        this.minSeconds = minSeconds;
    }

    public String key() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "kitchen.kingdomsatwar.game." + this.key();
    }
}
