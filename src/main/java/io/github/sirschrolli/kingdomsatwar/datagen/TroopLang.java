package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Truppen der Reiche und ihrer geplanten Kriege (seit 2.0). */
final class TroopLang {
    private TroopLang() {}

    static void register(WarLang.Text text) {
        text.add("entity.kingdomsatwar.realm_pikeman", "Pikeman", "Pikenier");
        text.add("entity.kingdomsatwar.realm_greatsword", "Greatswordsman", "Doppelsöldner");
        text.add("entity.kingdomsatwar.realm_halberdier", "Halberdier", "Hellebardier");
        text.add("entity.kingdomsatwar.realm_berserker", "Berserker", "Berserker");
        text.add("entity.kingdomsatwar.realm_longbowman", "Longbowman", "Langbogenschütze");
        text.add("entity.kingdomsatwar.realm_pavisier", "Pavisier", "Setzschildschütze");
        text.add("entity.kingdomsatwar.realm_firepot", "Fire Thrower", "Feuertopfwerfer");
        text.add("entity.kingdomsatwar.realm_healer", "Field Healer", "Feldheiler");
        text.add("entity.kingdomsatwar.realm_drummer", "Drummer", "Trommler");
        text.add("entity.kingdomsatwar.realm_bannerman", "Standard Bearer", "Bannerträger");
        text.add("entity.kingdomsatwar.realm_battlemage", "Battle Mage", "Kampfmagier");
        text.add("entity.kingdomsatwar.realm_assassin", "Assassin", "Meuchler");
        text.add("entity.kingdomsatwar.realm_guard", "Royal Guard", "Leibgardist");
        text.add("entity.kingdomsatwar.realm_dragonhunter", "Dragon Hunter", "Drachenjäger");
        text.add("entity.kingdomsatwar.realm_lancer", "Lancer", "Lanzenreiter");
        text.add("entity.kingdomsatwar.realm_horse_archer", "Mounted Archer", "Berittener Bogenschütze");
        text.add("entity.kingdomsatwar.realm_scout", "Scout", "Späher");
        text.add("entity.kingdomsatwar.fire_pot", "Fire Pot", "Feuertopf");
        text.add("entity.kingdomsatwar.fire_pool", "Burning Oil", "Brennendes Öl");
        text.add("entity.kingdomsatwar.pavise", "Pavise", "Setzschild");
    }
}
