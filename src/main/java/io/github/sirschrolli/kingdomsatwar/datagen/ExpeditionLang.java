package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte der verschollenen Expedition (3.3.10): Aldrics Kartenblatt, die Karten zu den Lagern, das Grab im dritten Lager und Aldrics
 * Tagebuch in vier Teilen (Titel und Seiten).
 */
final class ExpeditionLang {
    private ExpeditionLang() {}

    /** Die Teile des Tagebuchs: Titel, dann je Seite englisch und deutsch. */
    private static final String[][] DIARY = {
            {"Aldric's Diary", "Aldrics Tagebuch",
                    "Day 1. We set out: twelve men, six pack animals, supplies for three moons. The king wants to know where the old kings "
                            + "had their throne – and so do I.",
                    "Tag 1. Wir brechen auf: zwölf Mann, sechs Lasttiere, Vorräte für drei Monde. Der König will wissen, wo die alten Könige "
                            + "ihren Thron hatten – und ich will es auch.",
                    "Day 4. An archaeologist by the river swears the tribes moved on after the fire, each carrying a piece of the crown. We "
                            + "follow them. The sketch of the way lies with the supplies.",
                    "Tag 4. Ein Archäologe am Fluss schwört, die Stämme seien nach dem Feuer fortgezogen, jeder mit einem Stück der Krone. "
                            + "Wir folgen ihnen. Die Skizze des Weges liegt bei den Vorräten."},
            {"Aldric's Diary, Continued", "Aldrics Tagebuch, Fortsetzung",
                    "Day 19. Rain for a week. Two pack animals are gone, the cart has lost a wheel, and Bernhard has a fever. We leave "
                            + "behind what we cannot carry.",
                    "Tag 19. Regen seit einer Woche. Zwei Lasttiere sind fort, der Karren hat ein Rad verloren, und Bernhard hat Fieber. "
                            + "Wir lassen zurück, was wir nicht tragen können.",
                    "Day 23. In a stream bed I found a shard with the star of the old kings. We are on the right path. Tomorrow we move "
                            + "on – the sketch lies in the chest.",
                    "Tag 23. In einem Bachbett fand ich eine Scherbe mit dem Stern der alten Könige. Wir sind auf dem richtigen Weg. "
                            + "Morgen ziehen wir weiter – die Skizze liegt in der Truhe."},
            {"Aldric's Diary, Torn Pages", "Aldrics Tagebuch, zerrissene Seiten",
                    "Day 38. We buried Bernhard. Only four of us are left. At night the wolves howl – and something else. Nobody sleeps "
                            + "any more.",
                    "Tag 38. Wir haben Bernhard begraben. Nur noch vier von uns. Nachts heulen die Wölfe – und etwas anderes. Niemand "
                            + "schläft mehr.",
                    "Day 44. I have sent the others home. I go on alone – so close to the goal I cannot turn back. Whoever reads this: "
                            + "the sketch shows where.",
                    "Tag 44. Ich habe die anderen heimgeschickt. Ich gehe allein weiter – so nah am Ziel kann ich nicht umkehren. Wer dies "
                            + "liest: Die Skizze zeigt, wohin."},
            {"Aldric's Last Diary", "Aldrics letztes Tagebuch",
                    "Day 52. I have found it – not the throne, but a piece of the crown, in the grave of a tribal chief beneath this "
                            + "rock. It is cold and heavy in my hand.",
                    "Tag 52. Ich habe es gefunden – nicht den Thron, aber ein Stück der Krone, im Grab eines Stammesfürsten unter diesem "
                            + "Felsen. Es liegt kalt und schwer in meiner Hand.",
                    "Day 55. The supplies are gone, and my leg will not heal. I write for as long as the candles burn.",
                    "Tag 55. Die Vorräte sind aufgebraucht, und mein Bein will nicht heilen. Ich schreibe, solange die Kerzen brennen.",
                    "Whoever finds this: take the piece. Bring it to the others and join the crown together again. I will never see "
                            + "it – but perhaps you will. – A. W.",
                    "Wer dies findet: Nimm das Stück. Bring es zu den anderen und füge die Krone wieder zusammen. Ich werde sie nie "
                            + "sehen – aber du vielleicht. – A. W."}};

    static void register(HeroLang.Text text) {
        text.add("item.kingdomsatwar.expedition_note", "Aldric's Sketch", "Aldrics Kartenblatt");
        text.add("lore.kingdomsatwar.expedition_note.1", "A hasty sketch of the way to the next camp", "Eine eilige Skizze des Weges zum nächsten Lager");
        text.add("item.kingdomsatwar.expedition_note.leg.1", "From the base camp to the second camp", "Vom Basislager zum zweiten Lager");
        text.add("item.kingdomsatwar.expedition_note.leg.2", "From the second camp to the third", "Vom zweiten zum dritten Lager");
        text.add("item.kingdomsatwar.expedition_note.leg.3", "From the third camp to the last", "Vom dritten zum letzten Lager");
        text.add("item.kingdomsatwar.expedition_note.use", "Right-click to decipher it", "Rechtsklick: entziffern");
        text.add("message.kingdomsatwar.expedition.deciphered", "You decipher Aldric's sketch – a map to the next camp.",
                "Du entzifferst Aldrics Skizze – eine Karte zum nächsten Lager.");
        text.add("message.kingdomsatwar.expedition.faded", "The sketch has faded – it leads nowhere.",
                "Die Skizze ist verblasst – sie führt nirgendwohin.");
        text.add("item.kingdomsatwar.map.expedition.2", "Map to the Second Camp", "Karte zum zweiten Lager");
        text.add("item.kingdomsatwar.map.expedition.3", "Map to the Third Camp", "Karte zum dritten Lager");
        text.add("item.kingdomsatwar.map.expedition.4", "Map to the Last Camp", "Karte zum letzten Lager");
        text.add("sign.kingdomsatwar.expedition.grave.1", "Bernhard", "Bernhard");
        text.add("sign.kingdomsatwar.expedition.grave.2", "Day 38", "Tag 38");
        for (int s = 0; s < DIARY.length; s++) {
            String[] part = DIARY[s];
            String key = "book.kingdomsatwar.expedition." + (s + 1);
            text.add(key + ".title", part[0], part[1]);
            for (int k = 1; 2 * k + 1 < part.length; k++) {
                text.add(key + ".page" + k, part[2 * k], part[2 * k + 1]);
            }
        }
    }
}
