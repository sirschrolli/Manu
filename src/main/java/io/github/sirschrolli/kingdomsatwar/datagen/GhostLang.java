package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte des Geisterdorfs (3.3.11): die Namen der fünf Geister von Nebelgrund, ihre Geschichten (je drei Sätze), ihr Lebewohl, die
 * Bitte des Pfarrers, erst allen zuzuhören, das Schild am Weg und das Spawn-Ei.
 */
final class GhostLang {
    private GhostLang() {}

    /** Je Geist: Schlüssel, Name englisch und deutsch, drei Sätze (englisch, deutsch), das Lebewohl (englisch, deutsch). */
    private static final String[][] GHOSTS = {
            {"mayor", "The Mayor", "Der Schultheiß",
                    "I was the mayor of Nebelgrund. In autumn the mist came out of the forest – first into the gardens, then into the lanes.",
                    "Ich war der Schultheiß von Nebelgrund. Im Herbst kam der Nebel aus dem Wald – erst in die Gärten, dann in die Gassen.",
                    "I had the doors barred and the windows nailed shut. If only I had ordered everyone to flee.",
                    "Ich ließ die Türen verriegeln und die Fenster vernageln. Hätte ich doch befohlen zu fliehen.",
                    "Listen to the others, wanderer. Each of us carries a piece of that night.",
                    "Hör die anderen an, Wanderer. Jeder von uns trägt ein Stück dieser Nacht.",
                    "I should have sent them away … Thank you for hearing us.",
                    "Ich hätte sie fortschicken sollen … Danke, dass du uns gehört hast."},
            {"baker", "The Baker", "Die Bäckerin",
                    "My oven was still warm when the mist crept in under the door. The bread turned grey, the water in the well bitter.",
                    "Mein Ofen war noch warm, als der Nebel unter der Tür hindurchkroch. Das Brot wurde grau, das Wasser im Brunnen bitter.",
                    "The children coughed. The animals ran into the forest and never came back.",
                    "Die Kinder husteten. Die Tiere liefen in den Wald und kamen nie zurück.",
                    "I still bake every night. But no one comes for the bread any more.",
                    "Ich backe noch immer jede Nacht. Aber niemand kommt mehr, um das Brot zu holen.",
                    "At last the fire may go out. Farewell.",
                    "Endlich darf das Feuer ausgehen. Leb wohl."},
            {"smith", "The Smith", "Der Schmied",
                    "I forged bolts for every door in the village – iron against what whispered in the mist.",
                    "Ich schmiedete Riegel für jede Tür im Dorf – Eisen gegen das, was im Nebel flüsterte.",
                    "It was no use. It came through the cracks, down the chimney, through the keyhole.",
                    "Es half nichts. Es kam durch die Ritzen, durch den Kamin, durch das Schlüsselloch.",
                    "If you hear a hammer at night – that is me. I am still forging.",
                    "Wenn du nachts einen Hammer hörst – das bin ich. Ich schmiede noch immer.",
                    "The hammer may rest. Good night, wanderer.",
                    "Der Hammer darf ruhen. Gute Nacht, Wanderer."},
            {"child", "The Child", "Das Kind",
                    "Mother told me to hide until the bell rings.",
                    "Mutter sagte, ich soll mich verstecken, bis die Glocke läutet.",
                    "I hid under the bed. I waited and waited. The bell never rang.",
                    "Ich habe mich unter dem Bett versteckt. Ich habe gewartet und gewartet. Die Glocke hat nie geläutet.",
                    "Will you ring it? Then I may finally come out.",
                    "Läutest du sie? Dann darf ich endlich hervorkommen.",
                    "The bell! Mother, I'm coming!",
                    "Die Glocke! Mutter, ich komme!"},
            {"priest", "The Priest", "Der Pfarrer",
                    "When the mist came, I ran to the chapel to ring the bell – its sound keeps the dark away, so the old ones said.",
                    "Als der Nebel kam, lief ich zur Kapelle, um die Glocke zu läuten – ihr Klang hält das Dunkle fern, so sagten die Alten.",
                    "I got as far as the altar. No further. Since then the bell has been silent.",
                    "Ich kam bis zum Altar. Weiter nicht. Seitdem hat die Glocke geschwiegen.",
                    "Without its ringing none of us can find the way across. Once you have heard us all, ring it at night – then we shall find rest.",
                    "Ohne ihr Läuten findet keiner von uns den Weg hinüber. Hast du uns alle gehört, läute sie in der Nacht – dann finden wir Ruhe.",
                    "Do you hear? That is how it sounded back then. Go in peace, as we now go.",
                    "Hörst du? So klang sie damals. Geh in Frieden, wie wir nun gehen."}};

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.village_ghost", "Ghost", "Geist");
        text.add("item.kingdomsatwar.village_ghost_spawn_egg", "Ghost Spawn Egg", "Geister-Spawn-Ei");
        text.add("ghost.kingdomsatwar.says", "%s: “%s”", "%s: „%s“");
        text.add("ghost.kingdomsatwar.not_yet", "Not yet, wanderer. First hear what all of us have to say.",
                "Noch nicht, Wanderer. Höre erst, was wir alle zu sagen haben.");
        text.add("sign.kingdomsatwar.ghost_village.1", "Nebelgrund", "Nebelgrund");
        text.add("sign.kingdomsatwar.ghost_village.2", "– abandoned –", "– verlassen –");
        for (String[] ghost : GHOSTS) {
            String key = ghost[0];
            text.add("entity.kingdomsatwar.village_ghost." + key, ghost[1], ghost[2]);
            for (int k = 1; k <= 3; k++) {
                text.add("ghost.kingdomsatwar." + key + "." + k, ghost[1 + 2 * k], ghost[2 + 2 * k]);
            }
            text.add("ghost.kingdomsatwar." + key + ".farewell", ghost[9], ghost[10]);
        }
    }
}
