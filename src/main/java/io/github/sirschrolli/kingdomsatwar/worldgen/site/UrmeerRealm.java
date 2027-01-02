package io.github.sirschrolli.kingdomsatwar.worldgen.site;

/** Die sechs Bauwerke von 2.0 im Urmeer. */
final class UrmeerRealm {
    private UrmeerRealm() {}

    static void register() {
        Galleon.register();
        FisherIsle.register();
        DivingBell.register();
        ResearchDome.register();
        TidePillars.register();
        DriftRaft.register();
    }
}
