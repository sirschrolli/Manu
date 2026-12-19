package io.github.sirschrolli.kingdomsatwar.worldgen.site;

/** Die sechs Bauwerke von 2.0 im Feenreich. */
final class FaeRealm {
    private FaeRealm() {}

    static void register() {
        MushroomTeaHouse.register();
        LakePavilion.register();
        GingerbreadHouse.register();
        FaeMarket.register();
        PumpkinCarriage.register();
        ThornCastle.register();
    }
}
