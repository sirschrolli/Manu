package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Vulkanausbruchs (3.7.1): das Grollen, der Titel, das Ende, die Asche, die Lavabombe, der Befehl. */
final class VolcanoLang {
    private VolcanoLang() {}

    static void register(HeroLang.Text text) {
        text.add("message.kingdomsatwar.volcano.rumble", "The mountain rumbles – the ground trembles beneath your feet …",
                "Der Berg grollt – die Erde bebt unter deinen Füßen …");
        text.add("title.kingdomsatwar.volcano", "Volcanic Eruption", "Vulkanausbruch");
        text.add("title.kingdomsatwar.volcano.subtitle", "Take cover from the lava bombs!", "Geh in Deckung vor den Lavabomben!");
        text.add("message.kingdomsatwar.volcano.calm", "The volcano falls silent. Ash covers the land – soon it will bloom.",
                "Der Vulkan verstummt. Asche bedeckt das Land – bald wird es blühen.");
        text.add("block.kingdomsatwar.fresh_ash", "Fresh Ash", "Frische Asche");
        text.add("item.kingdomsatwar.volcanic_ash", "Volcanic Ash", "Vulkanasche");
        text.add("lore.kingdomsatwar.volcanic_ash.1", "Fine and fertile – makes plants grow like bone meal",
                "Fein und fruchtbar – lässt Pflanzen wachsen wie Knochenmehl");
        text.add("entity.kingdomsatwar.lava_bomb", "Lava Bomb", "Lavabombe");
        text.add("command.kingdomsatwar.volcano.on", "The volcano at %s %s %s erupts", "Der Vulkan bei %s %s %s bricht aus");
        text.add("command.kingdomsatwar.volcano.none", "No volcano nearby (only the loaded land around the players is searched)",
                "Kein Vulkan in der Nähe (gesucht wird nur im geladenen Land um die Spieler)");
    }
}
