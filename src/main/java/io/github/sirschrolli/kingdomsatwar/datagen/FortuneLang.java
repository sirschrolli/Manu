package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Wahrsagerin (3.6.1): sie selbst, ihr Zelt, die zwölf Karten, die Kristallkugel, das Tuch mit den Karten, das Buch. */
final class FortuneLang {
    private FortuneLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.fortune_teller", "Fortune Teller", "Wahrsagerin");
        text.add("entity.kingdomsatwar.fortune_teller.zora", "Madame Zora", "Madame Zora");
        text.add("entity.kingdomsatwar.fortune_teller.morgana", "Madame Morgana", "Madame Morgana");
        text.add("entity.kingdomsatwar.fortune_teller.sibylla", "Mother Sibylla", "Mutter Sibylla");
        text.add("item.kingdomsatwar.fortune_teller_spawn_egg", "Fortune Teller Spawn Egg", "Wahrsagerin-Spawn-Ei");

        text.add("block.kingdomsatwar.crystal_ball", "Crystal Ball", "Kristallkugel");
        text.add("lore.kingdomsatwar.crystal_ball.1", "Look into it – and see …", "Schau hinein – und sieh …");
        text.add("lore.kingdomsatwar.crystal_ball.2", "Glows softly in the dark", "Leuchtet sanft im Dunkeln");

        card(text, "magician", "The Magician", "Der Magier",
                "All that you need is already in your hands.", "Alles, was du brauchst, liegt schon in deinen Händen.",
                "Blessing: 30 experience points at once", "Segen: sofort 30 Erfahrungspunkte");
        card(text, "lovers", "The Lovers", "Die Liebenden",
                "A heart beats close to yours – today it gives you strength.", "Ein Herz schlägt nah bei deinem – heute gibt es dir Kraft.",
                "Blessing: two extra hearts until dawn", "Segen: zwei Herzen mehr bis zum Morgen");
        card(text, "chariot", "The Chariot", "Der Wagen",
                "The road is open. Do not hesitate – drive on!", "Der Weg ist frei. Zögere nicht – fahr los!",
                "Blessing: Speed until dawn", "Segen: Schnelligkeit bis zum Morgen");
        card(text, "strength", "Strength", "Die Kraft",
                "Courage tames even the lion.", "Mut zähmt selbst den Löwen.",
                "Blessing: Strength until dawn", "Segen: Stärke bis zum Morgen");
        card(text, "hermit", "The Hermit", "Der Eremit",
                "Where others see darkness, a light will guide you.", "Wo andere Dunkel sehen, führt dich ein Licht.",
                "Blessing: Night Vision until dawn", "Segen: Nachtsicht bis zum Morgen");
        card(text, "star", "The Star", "Der Stern",
                "A lucky star watches over you.", "Ein guter Stern wacht über dir.",
                "Blessing: Luck until dawn", "Segen: Glück bis zum Morgen");
        card(text, "sun", "The Sun", "Die Sonne",
                "The sun is on your side – today everything succeeds.", "Die Sonne steht dir bei – heute gelingt alles.",
                "Blessing: Haste until dawn", "Segen: Eile bis zum Morgen");
        card(text, "hanged_man", "The Hanged Man", "Der Gehängte",
                "Today the world stands still. Patience.", "Heute steht die Welt still. Geduld.",
                "Curse: Slowness until dawn", "Fluch: Langsamkeit bis zum Morgen");
        card(text, "death", "Death", "Der Tod",
                "Something comes to an end. It will cost you strength.", "Etwas geht zu Ende. Es kostet dich Kraft.",
                "Curse: Weakness until dawn", "Fluch: Schwäche bis zum Morgen");
        card(text, "devil", "The Devil", "Der Teufel",
                "Greed gnaws at you – today you will never be full.", "Die Gier nagt an dir – heute wirst du nicht satt.",
                "Curse: Hunger until dawn", "Fluch: Hunger bis zum Morgen");
        card(text, "tower", "The Tower", "Der Turm",
                "What you build crumbles. Your hands grow heavy.", "Was du baust, bröckelt. Deine Hände werden schwer.",
                "Curse: Mining Fatigue until dawn", "Fluch: Abbaulähmung bis zum Morgen");
        card(text, "moon", "The Moon", "Der Mond",
                "Shadows cloud your path – do not trust your luck.", "Schatten trüben deinen Weg – trau deinem Glück nicht.",
                "Curse: Bad Luck until dawn", "Fluch: Pech bis zum Morgen");

        text.add("message.kingdomsatwar.tarot.again", "%s: “The cards have spoken for today. Come back tomorrow.”",
                "%s: „Die Karten haben für heute gesprochen. Komm morgen wieder.“");
        text.add("message.kingdomsatwar.tarot.price", "%s: “Three silver coins, and I shall read your cards.”",
                "%s: „Drei Silberlinge, und ich lege dir die Karten.“");
        text.add("message.kingdomsatwar.tarot.curse", "%s curses you: %s!", "%s verflucht dich: %s!");
        String[][] visions = {
            {"You see … a door that was never there.", "Du siehst … eine Tür, die nie da war."},
            {"The mist parts: a dragon's shadow over the mountains.", "Der Nebel teilt sich: der Schatten eines Drachen über den Bergen."},
            {"Gold glitters beneath the sand.", "Unter dem Sand glitzert Gold."},
            {"A stranger will bring you good news.", "Ein Fremder bringt dir gute Nachricht."},
            {"Beware of chests that breathe.", "Hüte dich vor Truhen, die atmen."},
            {"The stars are moving. Something is coming.", "Die Sterne wandern. Etwas kommt."},
            {"You see yourself – older, wiser, richer.", "Du siehst dich selbst – älter, weiser, reicher."},
            {"Only mist. Today the ball keeps its secret.", "Nur Nebel. Heute behält die Kugel ihr Geheimnis."},
            {"A crown of iron, cracked in two.", "Eine eiserne Krone, in zwei Teile gesprungen."},
            {"Somewhere a bell is ringing for you.", "Irgendwo läutet eine Glocke für dich."},
        };
        for (int i = 0; i < visions.length; i++) {
            text.add("message.kingdomsatwar.crystal_ball." + i, visions[i][0], visions[i][1]);
        }

        text.add("gui.kingdomsatwar.tarot.title", "%s lays out the cards", "%s legt die Karten");
        text.add("gui.kingdomsatwar.tarot.price", "One reading: %s – one card a day", "Eine Lesung: %s – eine Karte am Tag");
        text.add("gui.kingdomsatwar.tarot.choose", "Choose a card", "Wähle eine Karte");
        text.add("gui.kingdomsatwar.tarot.wait", "The card turns …", "Die Karte wendet sich …");
        text.add("gui.kingdomsatwar.tarot.close", "Click to close", "Klicke, um das Tuch zu schließen");

        text.add("book.kingdomsatwar.tarot.title", "The Book of Cards", "Das Buch der Karten");
        text.add("book.kingdomsatwar.tarot.page1",
                "Twelve cards lie in my deck: seven blessings, five curses. Each holds for one day – until the next morning.\n\n"
                        + "Draw one, if you dare: three silver coins.\n\nA bucket of milk takes blessing and curse alike.",
                "Zwölf Karten liegen in meinem Blatt: sieben Segen, fünf Flüche. Jede gilt einen Tag – bis zum nächsten Morgen.\n\n"
                        + "Zieh eine, wenn du dich traust: drei Silberlinge.\n\nEin Eimer Milch nimmt Segen wie Fluch.");

        text.add("sign.kingdomsatwar.fortune_tent.1", "Your future", "Die Zukunft");
        text.add("sign.kingdomsatwar.fortune_tent.2", "read in the cards", "aus den Karten");
        text.add("sign.kingdomsatwar.fortune_tent.3", "3 silver coins", "3 Silberlinge");
    }

    private static void card(HeroLang.Text text, String id, String en, String de, String prophecyEn, String prophecyDe, String effectEn,
            String effectDe) {
        text.add("tarot.kingdomsatwar." + id, en, de);
        text.add("tarot.kingdomsatwar." + id + ".prophecy", prophecyEn, prophecyDe);
        text.add("tarot.kingdomsatwar." + id + ".effect", effectEn, effectDe);
        text.add("item.kingdomsatwar.tarot_" + id, "Tarot Card: " + en, "Tarotkarte: " + de);
    }
}
