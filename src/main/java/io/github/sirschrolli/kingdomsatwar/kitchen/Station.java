package io.github.sirschrolli.kingdomsatwar.kitchen;

import java.util.Locale;

/**
 * Die Kochstellen (1.0 Beta 9: Küchenherd, Backofen, Schneidebrett; seit 2.0 dazu die zwölf Tische der Burgküche). Jede hat ihr eigenes Minispiel; {@code most}
 * sagt, wie viele Ladungen eines Gerichts dort auf einmal gehen – im großen Kessel kocht man für die ganze Burg.
 */
public enum Station {
    /** Im Topf kochen, in der Pfanne braten. */
    STOVE("kitchen_stove", CookGame.STIR, true, 2),
    /** Brot, Kuchen, Braten und Aufläufe backen. */
    OVEN("bake_oven", CookGame.HEAT, true, 2),
    /** Salate, Sushi und kalte Platten anrichten. */
    BOARD("cutting_board", CookGame.CHOP, false, 2),
    /** Fleisch, Fisch und Spieße über der Glut. */
    GRILL("grill", CookGame.GRILL, true, 3),
    /** Eintöpfe für viele – wer in der Nähe steht, rührt mit. */
    CAULDRON("great_cauldron", CookGame.SURGE, true, 6),
    /** Brot, Fladen und Pasteten, mit dem Brotschieber eingeschossen. */
    STONE_OVEN("stone_oven", CookGame.SHOVE, true, 4),
    /** Ferkel, Gans, Lamm und Keule am Spieß. */
    SPIT("roasting_spit", CookGame.TURN, true, 1),
    /** Teig, Maultaschen und Knödel. */
    DOUGH_TABLE("dough_table", CookGame.ROLL, false, 4),
    /** Mehl und Gewürze. */
    MILL("hand_mill", CookGame.GRIND, false, 8),
    /** Rahm, Butter, Quark und Käse. */
    CHURN("butter_churn", CookGame.CHURN, false, 4),
    /** Alles aus rohem und geräuchertem Fisch. */
    FISH_TABLE("fish_table", CookGame.FILLET, false, 3),
    /** Lebkuchen, Marzipan und Zuckerwerk. */
    CONFECTIONERY("confectionery", CookGame.DECORATE, false, 3),
    /** Sülze, Buttermilch und kalte Suppen. */
    COOLING_BARREL("cooling_barrel", CookGame.LAYER, false, 3),
    /** Most und Säfte. */
    JUICE_PRESS("juice_press", CookGame.SORT, false, 4),
    /** Würzwein und Kräutertrank. */
    HERB_TABLE("herb_table", CookGame.HERBS, true, 4);

    private final String block;
    private final CookGame game;
    private final boolean fire;
    private final int most;

    Station(String block, CookGame game, boolean fire, int most) {
        this.block = block;
        this.game = game;
        this.fire = fire;
        this.most = most;
    }

    public String key() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** Die Kennung des Blocks („kitchen_stove“). */
    public String block() {
        return this.block;
    }

    /** Das Minispiel, das zu dieser Stelle gehört. */
    public CookGame game() {
        return this.game;
    }

    /** Brennt hier beim Kochen ein Feuer? */
    public boolean fire() {
        return this.fire;
    }

    /** So viele Ladungen eines Gerichts gehen hier auf einmal. */
    public int most() {
        return this.most;
    }

    /** Der Name im Fenster („Küchenherd“, „Backofen“, „Schneidebrett“). */
    public String translationKey() {
        return "kitchen.kingdomsatwar.station." + this.key();
    }

    public static Station byIndex(int index) {
        Station[] all = values();
        return all[Math.floorMod(index, all.length)];
    }
}
