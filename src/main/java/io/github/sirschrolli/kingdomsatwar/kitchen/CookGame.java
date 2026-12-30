package io.github.sirschrolli.kingdomsatwar.kitchen;

import java.util.Locale;

/**
 * Die Minispiele der Küche (vier seit 1.0 Beta 9, seit 2.0 eines je Tisch der Burgküche dazu). Jedes gibt 0 bis 100 Punkte; ein Gericht verlangt eines oder zwei davon.
 *
 * <ul>
 * <li>{@link #STIR Rühren}: Der Löffel folgt einem leuchtenden Punkt, der im Topf kreist.</li>
 * <li>{@link #HEAT Hitze halten}: Mit gehaltener Taste schürt man das Feuer – der Zeiger soll im grünen Bereich bleiben.</li>
 * <li>{@link #FLIP Wenden}: Dreimal wenden, wenn die Bräune im goldenen Bereich steht.</li>
 * <li>{@link #CHOP Schneiden und Würzen}: fünf Schnitte im Takt, dann genau so viel Gewürz, wie es braucht.</li>
 * <li>{@link #GRILL Grillen}: mehrere Stücke auf dem Rost, jedes gart nach eigener Uhr.</li>
 * <li>{@link #SURGE Den Kessel hüten}: das Paddel dorthin, wo es aufwallt.</li>
 * <li>{@link #SHOVE Einschießen}: die Laibe mit Schwung auf ihren Platz im Steinofen.</li>
 * <li>{@link #TURN Den Spieß drehen}: blasse Seiten über das Feuer, dunkle vorbei.</li>
 * <li>{@link #ROLL Ausrollen}: den Teig ringsum bis an die Linie.</li>
 * <li>{@link #GRIND Mahlen}: die Kurbel im rechten Tempo.</li>
 * <li>{@link #CHURN Stampfen}: im Takt der Rahmtropfen.</li>
 * <li>{@link #FILLET Filetieren}: das Messer die Linie entlang.</li>
 * <li>{@link #DECORATE Verzieren}: die Reihenfolge merken und nachmachen.</li>
 * <li>{@link #LAYER Schichten}: Eis und Salz genau bis zur Marke.</li>
 * <li>{@link #SORT Auslesen}: Laub, Steine und Faules aus dem Obst klauben.</li>
 * <li>{@link #HERBS Kräuter zupfen}: der Reihe nach, was auf dem Zettel steht.</li>
 * </ul>
 *
 * {@code minSeconds}: so lange dauert das Spiel mindestens (der Server zählt mit – schneller geht es nicht von Hand).
 */
public enum CookGame {
    STIR(8.0f, 7.0f),
    HEAT(10.0f, 9.0f),
    FLIP(7.5f, 4.0f),
    CHOP(7.0f, 4.5f),
    GRILL(9.0f, 2.0f),
    SURGE(10.0f, 7.5f),
    SHOVE(9.0f, 2.0f),
    TURN(10.0f, 9.0f),
    ROLL(9.0f, 1.5f),
    GRIND(9.0f, 8.0f),
    CHURN(9.0f, 6.5f),
    FILLET(10.0f, 1.5f),
    DECORATE(11.0f, 4.0f),
    LAYER(9.0f, 2.0f),
    SORT(13.0f, 6.0f),
    HERBS(9.0f, 1.0f);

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
