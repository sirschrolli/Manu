package io.github.sirschrolli.kingdomsatwar.worldgen.site;

/** Die sechs Bauwerke von 2.0 in der Leere. */
final class VoidRealm {
    private VoidRealm() {}

    static void register() {
        VoidBeacon.register();
        WorldArchive.register();
        StarRaft.register();
        SkyStairs.register();
        StarFountain.register();
        StrandedCamp.register();
    }
}
