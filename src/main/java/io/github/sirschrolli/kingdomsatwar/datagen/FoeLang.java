package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte der neuen Gegner (seit 3.5): der Nekromant (3.5.0) mit seinem Spawn-Ei, seiner Bossleiste und dem Schild am Totenacker; der
 * Zyklop (3.5.1) mit Spawn-Ei, Bossleiste, seinen Klängen und dem Warnschild am Strand seiner Insel.
 */
final class FoeLang {
    private FoeLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.necromancer", "Malachor, the Necromancer", "Malachor, der Nekromant");
        text.add("item.kingdomsatwar.necromancer_spawn_egg", "Necromancer Spawn Egg", "Nekromanten-Spawn-Ei");
        text.add("boss.kingdomsatwar.necromancer.named", "%s", "%s");
        text.add("sign.kingdomsatwar.graveyard.1", "Here rest", "Hier ruhen");
        text.add("sign.kingdomsatwar.graveyard.2", "the forgotten.", "die Vergessenen.");
        text.add("sign.kingdomsatwar.graveyard.3", "Let them sleep.", "Lasst sie schlafen.");

        text.add("entity.kingdomsatwar.cyclops", "Polyphemus, the Cyclops", "Polyphem, der Zyklop");
        text.add("item.kingdomsatwar.cyclops_spawn_egg", "Cyclops Spawn Egg", "Zyklopen-Spawn-Ei");
        text.add("boss.kingdomsatwar.cyclops.named", "%s", "%s");
        text.add("sign.kingdomsatwar.cyclops_isle.1", "Turn back!", "Kehr um!");
        text.add("sign.kingdomsatwar.cyclops_isle.2", "Here dwells", "Hier haust");
        text.add("sign.kingdomsatwar.cyclops_isle.3", "the One-Eyed.", "der Einäugige.");
        text.add("subtitles.kingdomsatwar.entity.cyclops.ambient", "Cyclops grumbles", "Zyklop brummt");
        text.add("subtitles.kingdomsatwar.entity.cyclops.snore", "Cyclops snores", "Zyklop schnarcht");
        text.add("subtitles.kingdomsatwar.entity.cyclops.roar", "Cyclops roars", "Zyklop brüllt");
        text.add("subtitles.kingdomsatwar.entity.cyclops.hurt", "Cyclops hurts", "Zyklop verletzt");
        text.add("subtitles.kingdomsatwar.entity.cyclops.blind", "Cyclops howls, blinded", "Zyklop heult geblendet auf");
        text.add("subtitles.kingdomsatwar.entity.cyclops.death", "Cyclops dies", "Zyklop stirbt");
        text.add("subtitles.kingdomsatwar.entity.cyclops.step", "Cyclops stomps", "Zyklop stapft");
        text.add("subtitles.kingdomsatwar.entity.cyclops.throw", "Cyclops hurls", "Zyklop schleudert");
    }
}
