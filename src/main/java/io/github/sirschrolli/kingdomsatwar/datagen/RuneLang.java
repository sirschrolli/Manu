package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Runenschmiede (3.6.0): die Schmiede, ihr Fenster, der Rohling, die acht Runen und ihre Steine. */
final class RuneLang {
    private RuneLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.rune_forge", "Rune Forge", "Runenschmiede");
        text.add("container.kingdomsatwar.rune_forge", "Rune Forge", "Runenschmiede");
        text.add("lore.kingdomsatwar.rune_forge.1", "Sets rune stones into weapons and armour", "Setzt Runensteine in Waffen und Rüstungen");
        text.add("lore.kingdomsatwar.rune_forge.2", "One rune per piece – costs 5 levels", "Eine Rune je Stück – kostet 5 Stufen");
        text.add("item.kingdomsatwar.blank_rune_stone", "Blank Rune Stone", "Runenrohling");
        text.add("lore.kingdomsatwar.blank_rune_stone.1", "Crafted with an ingredient into a rune stone", "Mit einer Zutat wird daraus ein Runenstein");
        text.add("lore.kingdomsatwar.blank_rune_stone.2", "The ingredient decides the rune", "Die Zutat bestimmt die Rune");

        rune(text, "thurisaz", "Thurisaz", "Rune of the Thorn", "Rune des Dorns", "+1.5 attack damage", "+1,5 Angriffsschaden");
        rune(text, "kenaz", "Kenaz", "Rune of the Torch", "Rune der Fackel",
                "Sets struck foes ablaze for 3 seconds; +2 damage against the undead",
                "Setzt Getroffene 3 Sekunden in Brand; +2 Schaden gegen Untote");
        rune(text, "isa", "Isa", "Rune of Ice", "Rune des Eises", "Slows struck foes for 2 seconds (Slowness II)",
                "Macht Getroffene 2 Sekunden lang langsam (Langsamkeit II)");
        rune(text, "ansuz", "Ansuz", "Rune of Wisdom", "Rune der Weisheit", "Slain foes give half again as much experience",
                "Erschlagene Gegner geben anderthalbmal so viel Erfahrung");
        rune(text, "berkano", "Berkano", "Rune of the Birch", "Rune der Birke", "+1 armour (per piece)", "+1 Rüstung (je Stück)");
        rune(text, "uruz", "Uruz", "Rune of the Aurochs", "Rune des Auerochsen", "+1 health and 10% knockback resistance (per piece)",
                "+1 Lebenspunkt und 10 % Rückstoßfestigkeit (je Stück)");
        rune(text, "ehwaz", "Ehwaz", "Rune of the Horse", "Rune des Pferdes", "4% faster on foot (per piece)", "4 % schneller zu Fuß (je Stück)");
        rune(text, "laguz", "Laguz", "Rune of Water", "Rune des Wassers", "Longer breath and faster swimming (per piece)",
                "Längerer Atem und schneller im Wasser (je Stück)");

        text.add("rune.kingdomsatwar.for_weapons", "For melee weapons", "Für Nahkampfwaffen");
        text.add("rune.kingdomsatwar.for_armor", "For armour", "Für Rüstungsteile");
        text.add("rune.kingdomsatwar.set_at_forge", "Set it into a piece at a rune forge", "An der Runenschmiede in ein Stück setzen");

        text.add("gui.kingdomsatwar.rune_forge.hint",
                "Put in a weapon or a piece of armour and a rune stone. One rune per piece – a new one replaces the old.",
                "Lege eine Waffe oder ein Rüstungsteil und einen Runenstein hinein. Eine Rune je Stück – eine neue ersetzt die alte.");
        text.add("gui.kingdomsatwar.rune_forge.cost", "Cost: %s levels", "Kosten: %s Stufen");
        text.add("gui.kingdomsatwar.rune_forge.replaces", "replaces %s", "ersetzt %s");
        text.add("gui.kingdomsatwar.rune_forge.weapon_only", "This rune belongs in a weapon", "Diese Rune gehört in eine Waffe");
        text.add("gui.kingdomsatwar.rune_forge.armor_only", "This rune belongs in armour", "Diese Rune gehört in eine Rüstung");
        text.add("gui.kingdomsatwar.rune_forge.same", "It already bears this rune", "Es trägt diese Rune schon");
    }

    private static void rune(HeroLang.Text text, String id, String name, String meaningEn, String meaningDe, String effectEn, String effectDe) {
        text.add("rune.kingdomsatwar." + id, name, name);
        text.add("rune.kingdomsatwar." + id + ".meaning", meaningEn, meaningDe);
        text.add("rune.kingdomsatwar." + id + ".effect", effectEn, effectDe);
        text.add("item.kingdomsatwar." + id + "_rune_stone", name + " Rune Stone", name + "-Runenstein");
    }
}
