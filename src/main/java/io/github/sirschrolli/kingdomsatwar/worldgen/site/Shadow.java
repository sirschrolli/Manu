package io.github.sirschrolli.kingdomsatwar.worldgen.site;

/** Die sechs Bauwerke von 2.0 in der Schattenwelt. */
final class Shadow {
    private Shadow() {}

    static void register() {
        IslandMonastery.register();
        NightCaravan.register();
        MoonWell.register();
        HerbHut.register();
        ShadowLibrary.register();
        SkyHermitage.register();
    }
}
