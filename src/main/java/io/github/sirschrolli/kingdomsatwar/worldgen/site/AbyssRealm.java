package io.github.sirschrolli.kingdomsatwar.worldgen.site;

/** Die sechs Bauwerke von 2.0 im Abgrund. */
final class AbyssRealm {
    private AbyssRealm() {}

    static void register() {
        InvertedHouse.register();
        ChainKeep.register();
        PilgrimRest.register();
        BellTower.register();
        TornBridge.register();
        FloatingGarden.register();
    }
}
