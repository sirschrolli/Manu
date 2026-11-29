package io.github.sirschrolli.kingdomsatwar.worldgen.site;

/** Die Bauwerke von 2.0 in der Oberwelt: sechs auf dem Land und an der Küste, zwei tief unter der Erde. */
final class Overworld {
    private Overworld() {}

    static void register() {
        SennHut.register();
        SmugglerCove.register();
        Apiary.register();
        Barrow.register();
        AlchemistTower.register();
        HuntingLodge.register();
        // unter der Erde (seit 2.0)
        CrystalGrotto.register();
        ForgottenVault.register();
    }
}
