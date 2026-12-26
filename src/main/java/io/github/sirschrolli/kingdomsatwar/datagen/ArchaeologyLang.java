package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte der Archäologie (3.3.9): die Funde (alte Münze, Tontafeln mit der Geschichte der alten Könige, die vier Bruchstücke der Krone,
 * die Krone selbst, die Statuette), der Archäologe mit seinem Beruf, seinem Spawn-Ei und der Karte zu einer anderen Grabung.
 */
final class ArchaeologyLang {
    private ArchaeologyLang() {}

    /** Die Tontafeln: Titel und drei Zeilen der Geschichte (englisch, deutsch). */
    private static final String[][] TABLETS = {
            {"The Founding", "Die Gründung",
                    "“By the river, where the grass stood tall,", "„Am Strom, wo das Gras hoch stand,",
                    "the first kings founded their realm", "gründeten die ersten Könige ihr Reich",
                    "and set the star into every floor.”", "und legten den Stern in jeden Boden.“"},
            {"The Crown", "Die Krone",
                    "“Four tribes, four parts: circlet, spike,", "„Vier Stämme, vier Teile: Reif, Zacke,",
                    "gem and lily. The goldsmith joined them", "Edelstein und Lilie. Der Goldschmied fügte",
                    "into one crown, and the tribes became one.”", "sie zur Krone, und die Stämme wurden eins.“"},
            {"The Pact", "Der Pakt",
                    "“Then the dragons came over the mountains.", "„Dann kamen die Drachen über die Berge.",
                    "The kings gave them gold,", "Die Könige gaben ihnen Gold,",
                    "and the dragons gave them peace.”", "und die Drachen gaben ihnen Frieden.“"},
            {"The Fire", "Das Feuer",
                    "“A king broke the pact. Fire fell", "„Ein König brach den Pakt. Feuer fiel",
                    "upon the fields, and where meadows were,", "auf die Felder, und wo Wiesen waren,",
                    "only sand has blown ever since.”", "weht seitdem nur noch der Sand.“"},
            {"The Sundering", "Die Teilung",
                    "“The tribes blamed one another", "„Die Stämme gaben einander die Schuld",
                    "and broke the crown. Each carried", "und zerbrachen die Krone. Jeder trug",
                    "its piece far away and buried it.”", "sein Stück weit fort und vergrub es.“"},
            {"The Legacy", "Das Vermächtnis",
                    "“Whoever unites the four pieces again", "„Wer die vier Stücke wieder vereint,",
                    "wears the crown of the old kings –", "trägt die Krone der alten Könige –",
                    "and the peace that they lost.”", "und den Frieden, den sie verloren.“"}};

    static void register(HeroLang.Text text) {
        // die Funde
        text.add("item.kingdomsatwar.ancient_coin", "Ancient Coin", "Alte Münze");
        text.add("lore.kingdomsatwar.ancient_coin.1", "The face of a king whose name nobody remembers",
                "Das Bild eines Königs, dessen Namen keiner mehr kennt");
        text.add("lore.kingdomsatwar.ancient_coin.2", "An archaeologist pays good bronze for it", "Ein Archäologe zahlt gute Bronze dafür");
        text.add("item.kingdomsatwar.clay_tablet", "Clay Tablet", "Tontafel");
        text.add("lore.kingdomsatwar.clay_tablet.1", "Covered in the script of the old kingdoms", "Mit der Schrift der alten Königreiche bedeckt");
        text.add("lore.kingdomsatwar.clay_tablet.number", "Tablet %s of %s", "Tafel %s von %s");
        for (int i = 0; i < TABLETS.length; i++) {
            String[] t = TABLETS[i];
            int n = i + 1;
            text.add("item.kingdomsatwar.clay_tablet." + n, "Clay Tablet: " + t[0], "Tontafel: " + t[1]);
            for (int line = 1; line <= ModArchaeologyLootProvider.TABLET_LINES; line++) {
                text.add("lore.kingdomsatwar.clay_tablet." + n + "." + line, t[line * 2], t[line * 2 + 1]);
            }
        }
        text.add("item.kingdomsatwar.crown_circlet", "Crown Circlet", "Reif der Krone");
        text.add("lore.kingdomsatwar.crown_circlet.1", "One of the four pieces of the crown of the old kings",
                "Eines der vier Bruchstücke der Krone der alten Könige");
        text.add("item.kingdomsatwar.crown_spike", "Crown Spike", "Zacke der Krone");
        text.add("lore.kingdomsatwar.crown_spike.1", "One of the four pieces of the crown of the old kings",
                "Eines der vier Bruchstücke der Krone der alten Könige");
        text.add("item.kingdomsatwar.crown_gem", "Crown Gem", "Edelstein der Krone");
        text.add("lore.kingdomsatwar.crown_gem.1", "One of the four pieces of the crown of the old kings",
                "Eines der vier Bruchstücke der Krone der alten Könige");
        text.add("item.kingdomsatwar.crown_lily", "Crown Lily", "Lilie der Krone");
        text.add("lore.kingdomsatwar.crown_lily.1", "One of the four pieces of the crown of the old kings",
                "Eines der vier Bruchstücke der Krone der alten Könige");
        text.add("block.kingdomsatwar.ancient_crown", "Crown of the Old Kings", "Krone der alten Könige");
        text.add("lore.kingdomsatwar.ancient_crown.1", "Joined again from its four pieces", "Aus ihren vier Bruchstücken wieder zusammengefügt");
        text.add("lore.kingdomsatwar.ancient_crown.2", "Wear it – or set it up for all to see", "Trag sie – oder stell sie auf, dass alle sie sehen");
        text.add("block.kingdomsatwar.statuette", "Painted Statuette", "Bemalte Statuette");
        text.add("lore.kingdomsatwar.statuette.1", "A queen of the old days, her arms crossed over her chest",
                "Eine Königin der alten Zeit, die Arme vor der Brust gekreuzt");

        // der Archäologe
        text.add("entity.kingdomsatwar.archaeologist", "Archaeologist", "Archäologe");
        text.add("entity.kingdomsatwar.archaeologist.titled", "Archaeologist %s", "Archäologe %s");
        text.add("entity.kingdomsatwar.archaeologist.titled_female", "Archaeologist %s", "Archäologin %s");
        text.add("villager.kingdomsatwar.profession.archaeologist", "Archaeologist", "Archäologe");
        text.add("villager.kingdomsatwar.profession.archaeologist.female", "Archaeologist", "Archäologin");
        text.add("item.kingdomsatwar.archaeologist_spawn_egg", "Archaeologist Spawn Egg", "Archäologen-Spawn-Ei");
        text.add("item.kingdomsatwar.map.dig_site", "Map to a Dig Site", "Karte zu einer Ausgrabung");
        text.add("lore.kingdomsatwar.map.dig_site", "Leads to another dig site of the old kingdoms",
                "Führt zu einer anderen Ausgrabung der alten Königreiche");
    }
}
