package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der neuen Gegner (seit 3.5): der Nekromant (3.5.0) mit seinem Spawn-Ei, seiner Bossleiste und dem Schild am Totenacker. */
final class FoeLang {
    private FoeLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.necromancer", "Malachor, the Necromancer", "Malachor, der Nekromant");
        text.add("item.kingdomsatwar.necromancer_spawn_egg", "Necromancer Spawn Egg", "Nekromanten-Spawn-Ei");
        text.add("boss.kingdomsatwar.necromancer.named", "%s", "%s");
        text.add("sign.kingdomsatwar.graveyard.1", "Here rest", "Hier ruhen");
        text.add("sign.kingdomsatwar.graveyard.2", "the forgotten.", "die Vergessenen.");
        text.add("sign.kingdomsatwar.graveyard.3", "Let them sleep.", "Lasst sie schlafen.");
    }
}
