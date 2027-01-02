package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenParts;
import io.github.sirschrolli.kingdomsatwar.kitchen.Meal;

/** Die Maße des Küchenfensters und der Bühne darin (die Bilder: {@link StageArt} und {@link CookbookArt}, gezeichnet von {@code tools/kueche}). */
final class KitchenArt {
    private KitchenArt() {}

    /** Das Fenster beim Kochen und die Bühne der Spiele darin. */
    static final int PANEL_W = 316;
    static final int PANEL_H = 222;
    static final int STAGE_X = 16;
    static final int STAGE_Y = 24;
    static final int STAGE_W = 284;
    static final int STAGE_H = 150;
    /** So breit ist, was auf dem Brett geschnitten wird. */
    static final int FOOD_W = 128;

    /** Die Farbe dessen, was im Topf ist: Brühe, Teig oder Kompott – dieselbe wie im Kessel in der Welt. */
    static int soup(Meal meal) {
        return KitchenParts.soup(meal);
    }
}
