package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Rätsel-Schatzsuche (2.6.0): die Rätselkarte, ihre Verse, der Rätselstein. */
final class RiddleLang {
    private RiddleLang() {}

    /**
     * Die acht Richtungen, wie die Verse sie nennen (0 = Mitternacht, im Uhrzeigersinn) – mit den alten Namen der Himmelsgegenden,
     * genau so, wie sie an der Windrose der Karte stehen: Mitternacht (Norden), Morgen (Osten), Mittag (Süden), Abend (Westen).
     */
    private static final String[][] DIRECTIONS = {
            {"towards midnight", "gen Mitternacht"},
            {"between midnight and sunrise", "zwischen Mitternacht und Morgen"},
            {"towards sunrise", "gen Morgen"},
            {"between sunrise and noon", "zwischen Morgen und Mittag"},
            {"towards noon", "gen Mittag"},
            {"between noon and sunset", "zwischen Mittag und Abend"},
            {"towards sunset", "gen Abend"},
            {"between sunset and midnight", "zwischen Abend und Mitternacht"}};

    /** Die Ziele, wie sie auf der Karte abgehakt werden. */
    private static final String[][] NAMES = {
            {"cairn", "The cairn", "Der Steinmann"},
            {"stone_circle", "The stone circle", "Der Steinkreis"},
            {"dead_tree", "The dead tree", "Der tote Baum"},
            {"wayside_cross", "The wayside cross", "Das Wegkreuz"},
            {"treasure", "The treasure", "Der Schatz"}};

    static void register(HeroLang.Text text) {
        text.add("item.kingdomsatwar.riddle_map", "Riddle Map", "Rätselkarte");
        text.add("item.kingdomsatwar.riddle_map.blank", "A yellowed sheet full of verses", "Ein vergilbtes Blatt voller Verse");
        text.add("item.kingdomsatwar.riddle_map.progress", "Clue %s of %s", "Hinweis %s von %s");
        text.add("item.kingdomsatwar.riddle_map.solved", "The treasure has been found", "Der Schatz ist gefunden");
        text.add("item.kingdomsatwar.riddle_map.hint", "Right-click: read", "Rechtsklick: lesen");
        text.add("block.kingdomsatwar.riddle_stone", "Riddle Stone", "Rätselstein");
        text.add("lore.kingdomsatwar.riddle_stone.1", "A spiral carved by an unknown hand", "Eine Spirale, von unbekannter Hand gemeißelt");

        text.add("riddle.kingdomsatwar.title", "Riddle Map", "Rätselkarte");
        text.add("riddle.kingdomsatwar.start", "Unrolled at %s / %s", "Entrollt bei %s / %s");
        text.add("riddle.kingdomsatwar.hint", "Read the map again once you have arrived.", "Lies die Karte erneut, wenn du am Ziel bist.");
        text.add("riddle.kingdomsatwar.hidden", "… the rest is still faded …", "… was weiter steht, ist noch verblasst …");
        text.add("riddle.kingdomsatwar.found", "%s – found", "%s – gefunden");
        text.add("riddle.kingdomsatwar.found_now", "%s – found just now!", "%s – eben gefunden!");
        for (String[] name : NAMES) {
            text.add("riddle.kingdomsatwar.name." + name[0], name[1], name[2]);
        }
        text.add("riddle.kingdomsatwar.solved", "Unearthed", "Gehoben");
        text.add("riddle.kingdomsatwar.compass.north", "Midnight", "Mitternacht");
        text.add("riddle.kingdomsatwar.compass.east", "Sunrise", "Morgen");
        text.add("riddle.kingdomsatwar.compass.south", "Noon", "Mittag");
        text.add("riddle.kingdomsatwar.compass.west", "Sunset", "Abend");
        for (int i = 0; i < DIRECTIONS.length; i++) {
            text.add("riddle.kingdomsatwar.dir." + i, DIRECTIONS[i][0], DIRECTIONS[i][1]);
        }
        text.add("riddle.kingdomsatwar.way.first", "From where you first unrolled this sheet, walk %s paces %s.",
                "Von dort, wo du dies Blatt zuerst entrollt hast, geh %s Schritte %s.");
        text.add("riddle.kingdomsatwar.way.next", "%s, walk %s paces %s.", "%s geh %s Schritte %s.");
        text.add("riddle.kingdomsatwar.from.cairn", "From the cairn", "Vom Steinmann aus");
        text.add("riddle.kingdomsatwar.from.stone_circle", "From the stone circle", "Vom Steinkreis aus");
        text.add("riddle.kingdomsatwar.from.dead_tree", "From the dead tree", "Vom toten Baum aus");
        text.add("riddle.kingdomsatwar.from.wayside_cross", "From the wayside cross", "Vom Wegkreuz aus");
        text.add("riddle.kingdomsatwar.verse.cairn.0", "There stones are heaped on stones by long-gone hands – a silent guard no storm has toppled.",
                "Dort türmen sich Steine, von Händen geschichtet – ein stummer Wächter, den kein Sturm umwirft.");
        text.add("riddle.kingdomsatwar.verse.cairn.1", "Seek the heap of stones; the marked stone near its top points the way.",
                "Such den Hügel aus Steinen; der gezeichnete Stein unter seiner Spitze weist dir den Weg.");
        text.add("riddle.kingdomsatwar.verse.stone_circle.0", "There eight grey stones stand in a ring and hold council; in their midst lies what points onward.",
                "Dort stehen acht graue Steine im Kreis und halten Rat; in ihrer Mitte liegt, was weiterweist.");
        text.add("riddle.kingdomsatwar.verse.stone_circle.1", "Eight grey watchmen in a ring, as old as the hills – step into their midst.",
                "Acht graue Wächter im Ring, so alt wie die Hügel – tritt in ihre Mitte.");
        text.add("riddle.kingdomsatwar.verse.dead_tree.0", "There stands a tree that bears no leaf; at its foot waits a marked stone.",
                "Dort steht ein Baum, der kein Blatt mehr trägt; an seinem Fuß wartet ein gezeichneter Stein.");
        text.add("riddle.kingdomsatwar.verse.dead_tree.1", "Bare and grey it stretches its withered boughs – among its roots lies the next sign.",
                "Kahl und grau reckt er die verdorrten Äste – zu seinen Wurzeln liegt das nächste Zeichen.");
        text.add("riddle.kingdomsatwar.verse.wayside_cross.0", "There a wooden cross greets the wanderer, a lantern on its arm; the marked stone lies at its feet.",
                "Dort grüßt ein Kreuz aus Holz den Wanderer, eine Laterne am Arm; zu seinen Füßen liegt der gezeichnete Stein.");
        text.add("riddle.kingdomsatwar.verse.wayside_cross.1", "Where flowers grow at the foot of a wayside cross, the next sign awaits you.",
                "Wo Blumen am Fuß eines Wegkreuzes blühen, wartet das nächste Zeichen auf dich.");
        text.add("riddle.kingdomsatwar.verse.treasure.0", "There a cross of coarse earth lies in the ground – dig two spades deep, and the treasure is yours.",
                "Dort liegt ein Kreuz aus grober Erde im Boden – grab zwei Spaten tief, und der Schatz ist dein.");
        text.add("riddle.kingdomsatwar.verse.treasure.1", "Look for the cross of coarse earth; two spades beneath it rests what was hidden.",
                "Such das Kreuz aus grober Erde; zwei Spaten tief darunter ruht, was verborgen wurde.");
        text.add("message.kingdomsatwar.riddle.found", "Found! The map reveals the next verse.", "Gefunden! Die Karte verrät den nächsten Vers.");
        text.add("message.kingdomsatwar.riddle.dig", "This must be the place – dig!", "Hier muss es sein – grab!");
        text.add("message.kingdomsatwar.riddle.faded", "The verses are too faded to read here – try somewhere else.",
                "Die Verse sind hier zu verblasst – versuch es an einem anderen Ort.");
        text.add("message.kingdomsatwar.riddle.overworld", "This map only speaks of the Overworld.", "Diese Karte spricht nur von der Oberwelt.");
    }
}
