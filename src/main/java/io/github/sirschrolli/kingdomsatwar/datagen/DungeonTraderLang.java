package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte zum Dungeonhändler (3.2.9): sein Name und Titel, sein Beruf im Handelsfenster, sein Spawn-Ei, die Karten zu Dungeons (je Art des
 * Eingangs) und was er sagt, wenn er keinen Dungeon weiß oder einen Vampir abweist.
 */
final class DungeonTraderLang {
    private DungeonTraderLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.dungeon_trader", "Dungeon Trader", "Dungeonhändler");
        text.add("entity.kingdomsatwar.dungeon_trader.titled", "Dungeon Trader %s", "Dungeonhändler %s");
        text.add("entity.kingdomsatwar.dungeon_trader.titled_female", "Dungeon Trader %s", "Dungeonhändlerin %s");
        text.add("villager.kingdomsatwar.profession.dungeon_trader", "Dungeon Trader", "Dungeonhändler");
        text.add("villager.kingdomsatwar.profession.dungeon_trader.female", "Dungeon Trader", "Dungeonhändlerin");
        text.add("item.kingdomsatwar.dungeon_trader_spawn_egg", "Dungeon Trader Spawn Egg", "Dungeonhändler-Spawn-Ei");

        // die Karten
        text.add("item.kingdomsatwar.map.dungeon", "Map to a Dungeon", "Karte zu einem Dungeon");
        text.add("item.kingdomsatwar.map.dungeon.crypt", "Map to the Crypt Portal", "Karte zum Gruftportal");
        text.add("item.kingdomsatwar.map.dungeon.forge", "Map to the Ember Portal", "Karte zum Glutportal");
        text.add("item.kingdomsatwar.map.dungeon.ice", "Map to the Frost Gate", "Karte zum Frosttor");
        text.add("item.kingdomsatwar.map.dungeon.sunken", "Map to the Tide Gate", "Karte zum Flutentor");
        text.add("item.kingdomsatwar.map.dungeon.tomb", "Map to the Sand Gate", "Karte zum Sandtor");
        text.add("item.kingdomsatwar.map.dungeon.nest", "Map to the Silk Gate", "Karte zum Seidentor");
        text.add("item.kingdomsatwar.map.dungeon.fungal", "Map to the Spore Gate", "Karte zum Sporentor");
        text.add("item.kingdomsatwar.map.dungeon.clockwork", "Map to the Cogwheel Gate", "Karte zum Zahnradtor");
        text.add("lore.kingdomsatwar.map.dungeon", "Leads to a dungeon nobody has entered yet",
                "Führt zu einem Dungeon, durch dessen Schlund noch niemand ging");

        // was er sagt
        text.add("message.kingdomsatwar.trade.no_dungeon", "He knows of no dungeon around here that nobody has entered yet.",
                "Er weiß von keinem Dungeon in der Gegend, durch dessen Schlund noch niemand ging.");
        text.add("message.kingdomsatwar.dungeon_trader.vampire", "%s won't trade with your kind – he knows what lurks in the crypts.",
                "%s handelt nicht mit deinesgleichen – er weiß, was in den Grüften umgeht.");
    }
}
