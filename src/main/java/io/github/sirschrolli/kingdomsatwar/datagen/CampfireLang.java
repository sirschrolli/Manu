package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte der Lagerfeuer-Geschichten (3.7.9): der Wanderer, seine Meldungen, die Sagenkarte und die Sagen selbst – je Ort ein Titel und die
 * Sage (darin %1$s die Richtung, %2$s die Entfernung in Schritten), dazu die Sage vom Drachensiegel für Nächte ohne Ort.
 */
final class CampfireLang {
    private CampfireLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.wanderer", "Wanderer", "Wanderer");
        text.add("message.kingdomsatwar.campfire.far", "A campfire flickers in the distance", "In der Ferne flackert ein Lagerfeuer");
        text.add("message.kingdomsatwar.campfire.greet", "%s sits by the fire and waves you over", "Am Feuer sitzt %s und winkt dich heran");
        text.add("message.kingdomsatwar.campfire.nothing", "%s pokes at the embers: \"That is all I know tonight. Look for my fire another night.\"",
                "%s stochert in der Glut: „Mehr weiß ich heute nicht. Such mein Feuer in einer anderen Nacht.“");
        text.add("message.kingdomsatwar.legend.true", "\"%1$s\" is true – you have found the place: %2$s",
                "„%1$s“ ist wahr – du hast den Ort gefunden: %2$s");
        text.add("legend.kingdomsatwar.intro", "%s tells by the fire:", "%s erzählt am Feuer:");
        text.add("item.kingdomsatwar.legend_map", "Legend Map: %s", "Sagenkarte: %s");
        text.add("command.kingdomsatwar.campfire.none", "No level spot for a camp around here", "Hier ringsum ist kein ebener Platz für ein Lager");
        text.add("command.kingdomsatwar.campfire.camp", "%s camps at %s, %s, %s", "%s lagert bei %s, %s, %s");

        legend(text, "sternensturz", "The Tale of the Fallen Star", "Die Sage vom Sternensturz",
                "One winter night, the shepherds say, a star fell from the sky and burned a hole into the world. The stone there glows to this "
                        + "day, and whoever dares to go finds splinters that smell of the heavens. The crater lies to the %1$s, some %2$s paces "
                        + "from this fire.",
                "In einer Winternacht, so erzählen die Hirten, fiel ein Stern vom Himmel und brannte ein Loch in die Welt. Noch heute glüht "
                        + "dort das Gestein, und wer sich hintraut, findet Splitter, die nach Himmel riechen. Der Krater liegt im %1$s, an die "
                        + "%2$s Schritte von diesem Feuer.");
        legend(text, "hexenbaum", "The Tale of the Witch Tree", "Die Sage vom Hexenbaum",
                "There is a tree whose bark looks like a face, and bones and little bells rattle in its branches. A witch is said to live "
                        + "inside – she brews potions for anyone brave enough to ask. It stands to the %1$s, about %2$s paces from here.",
                "Es gibt einen Baum, dessen Rinde aussieht wie ein Gesicht, und in seinen Ästen klappern Knochen und Glöckchen. Eine Hexe "
                        + "soll darin wohnen – sie braut Tränke für jeden, der den Mut hat zu fragen. Er steht im %1$s, etwa %2$s Schritte "
                        + "von hier.");
        legend(text, "trollhoehle", "The Tale of the Troll Cave", "Die Sage von der Trollhöhle",
                "Where the rocks lie like sleeping giants lives a troll who hoards silver and counts bones. By day he sleeps, and by night he "
                        + "eats whatever loses its way. His cave lies to the %1$s, a good %2$s paces away.",
                "Wo die Felsen wie schlafende Riesen liegen, haust ein Troll, der Silber hortet und Knochen zählt. Am Tag schläft er, und in "
                        + "der Nacht frisst er, was sich verirrt. Seine Höhle liegt im %1$s, gute %2$s Schritte weit.");
        legend(text, "zwergenhalle", "The Tale of the Dwarven Hall", "Die Sage von der Zwergenhalle",
                "Deep in the mountain the dwarves once carved a hall so high that clouds hung inside. They left when the dragons came – yet "
                        + "their forges still glow. The entrance lies to the %1$s, some %2$s paces from here.",
                "Tief im Berg schlugen die Zwerge einst eine Halle, so hoch, dass Wolken darin hingen. Sie gingen fort, als die Drachen kamen "
                        + "– doch ihre Essen glühen noch. Der Eingang liegt im %1$s, an die %2$s Schritte von hier.");
        legend(text, "gruft", "The Tale of the Crypt of the Forgotten", "Die Sage von der Gruft der Vergessenen",
                "There they once buried those whose names no one wished to speak again. Ever since they find no rest, and whoever enters "
                        + "their crypt hears them whisper. It lies to the %1$s, about %2$s paces away – do not go without a torch.",
                "Dort begrub man einst die, deren Namen niemand mehr nennen wollte. Seither finden sie keine Ruhe, und wer ihre Gruft betritt, "
                        + "hört sie flüstern. Sie liegt im %1$s, etwa %2$s Schritte weit – geh nicht ohne Fackel.");
        legend(text, "schlangentempel", "The Tale of the Serpent Temple", "Die Sage vom Schlangentempel",
                "In the thicket stands a temple that no human hand built. The serpents there guard a treasure, and their venom is the price "
                        + "of every step inside. It lies to the %1$s, a good %2$s paces from here.",
                "Im Dickicht steht ein Tempel, den keine Menschenhand gebaut hat. Die Schlangen dort hüten einen Schatz, und ihr Gift ist der "
                        + "Preis für jeden Schritt hinein. Er liegt im %1$s, gute %2$s Schritte von hier.");
        legend(text, "verschuettetes_kloster", "The Tale of the Buried Abbey", "Die Sage vom verschütteten Kloster",
                "In a single day an abbey sank beneath sand and rubble, along with its monks and their books. They say its bell still rings "
                        + "when the wind is right. It lies to the %1$s, some %2$s paces from this fire.",
                "An einem einzigen Tag versank ein Kloster unter Sand und Geröll, mitsamt seinen Mönchen und ihren Büchern. Man sagt, seine "
                        + "Glocke läutet noch, wenn der Wind richtig steht. Es liegt im %1$s, an die %2$s Schritte von diesem Feuer.");
        legend(text, "stille_kathedrale", "The Tale of the Silent Cathedral", "Die Sage von der stillen Kathedrale",
                "There is a cathedral where no sound is heard – no step, no word, no song. Whoever speaks there is heard, but not by people. "
                        + "It stands to the %1$s, about %2$s paces away.",
                "Es gibt eine Kathedrale, in der kein Laut zu hören ist – kein Schritt, kein Wort, kein Lied. Wer dort spricht, wird gehört, "
                        + "aber nicht von Menschen. Sie steht im %1$s, etwa %2$s Schritte weit.");
        legend(text, "labyrinth", "The Tale of the Labyrinth", "Die Sage vom Labyrinth",
                "A king once had a labyrinth built to lock away something that could not be killed. The builder himself never found his way "
                        + "out. It lies to the %1$s, a good %2$s paces from here.",
                "Ein König ließ einst ein Labyrinth bauen, um etwas einzusperren, das man nicht töten konnte. Der Baumeister fand selbst nicht "
                        + "mehr hinaus. Es liegt im %1$s, gute %2$s Schritte von hier.");
        legend(text, "frostgrotte", "The Tale of the Frost Grotto", "Die Sage von der Frostgrotte",
                "In the eternal ice lies a grotto where winter itself sleeps. Whoever stays there one breath too long turns to ice. It lies "
                        + "to the %1$s, some %2$s paces from here.",
                "Im ewigen Eis liegt eine Grotte, in der der Winter selbst schläft. Wer dort einen Atemzug zu lange bleibt, wird zu Eis. Sie "
                        + "liegt im %1$s, an die %2$s Schritte von hier.");
        legend(text, "versunkener_tempel", "The Tale of the Sunken Temple", "Die Sage vom versunkenen Tempel",
                "When the sea rose, a temple sank with all its gold. At low tide, the fishermen say, its spire rises from the waves. It lies "
                        + "to the %1$s, about %2$s paces away.",
                "Als das Meer stieg, versank ein Tempel mit all seinem Gold. Bei Ebbe, sagen die Fischer, ragt seine Spitze aus den Wellen. "
                        + "Er liegt im %1$s, etwa %2$s Schritte weit.");
        legend(text, "seedrachengebeine", "The Tale of the Sea Dragon", "Die Sage vom Seedrachen",
                "A sea dragon as large as an island once died on the shore, and its ribs rise from the sand like a gate. Even the gulls "
                        + "avoid the place. The bones lie to the %1$s, a good %2$s paces from here.",
                "Ein Seedrache, groß wie eine Insel, starb einst am Ufer, und seine Rippen ragen wie ein Tor aus dem Sand. Selbst die Möwen "
                        + "meiden den Ort. Die Gebeine liegen im %1$s, gute %2$s Schritte von hier.");
        legend(text, "geisterdorf", "The Tale of the Ghost Village", "Die Sage vom Geisterdorf",
                "There is a village where lights burn at night, though no one has lived there for a hundred years. Its people act as if "
                        + "nothing had happened. It lies to the %1$s, about %2$s paces from here.",
                "Es gibt ein Dorf, in dem nachts Licht brennt, obwohl dort seit hundert Jahren niemand mehr lebt. Die Bewohner tun, als wäre "
                        + "nichts geschehen. Es liegt im %1$s, etwa %2$s Schritte von hier.");
        legend(text, "basiliskenbrunnen", "The Tale of the Basilisk Well", "Die Sage vom Basiliskenbrunnen",
                "Around an old well stand figures of stone – travellers who once looked into it for too long. Below lives the king of "
                        + "serpents. It lies to the %1$s, a good %2$s paces away. Take a shield.",
                "Um einen alten Brunnen stehen steinerne Gestalten – Wanderer, die einmal zu lange hineingeschaut haben. Unten haust der König "
                        + "der Schlangen. Er liegt im %1$s, gute %2$s Schritte weit. Nimm einen Schild mit.");
        legend(text, "raubritterburg", "The Tale of the Robber Knight's Castle", "Die Sage von der Raubritterburg",
                "A knight who broke his oath took a castle and has robbed everyone who passes ever since. His treasury is said to be full of "
                        + "crowns that are not his. The castle stands to the %1$s, some %2$s paces from here.",
                "Ein Ritter, der seinen Eid brach, nahm sich eine Burg und raubt seither jeden aus, der vorbeizieht. Seine Schatzkammer soll "
                        + "voller Kronen sein, die nicht ihm gehören. Die Burg steht im %1$s, an die %2$s Schritte von hier.");
        legend(text, "schatzinsel", "The Tale of Treasure Island", "Die Sage von der Schatzinsel",
                "A pirate buried on an island all he had plundered in a lifetime, and died before he came back. The palm that marked the spot "
                        + "still stands. The island lies to the %1$s, about %2$s paces away.",
                "Ein Pirat vergrub auf einer Insel, was er ein ganzes Leben lang geraubt hatte, und starb, ehe er zurückkam. Die Palme, die "
                        + "ihm den Platz wies, steht noch. Die Insel liegt im %1$s, etwa %2$s Schritte weit.");
        legend(text, "totenacker", "The Tale of the Boneyard", "Die Sage vom Totenacker",
                "On one field nothing grows but gravestones. On new-moon nights those who lie there rise and search for their names. It lies "
                        + "to the %1$s, a good %2$s paces from here.",
                "Auf einem Feld wächst nichts als Grabsteine. In Neumondnächten stehen die auf, die dort liegen, und suchen nach ihren Namen. "
                        + "Es liegt im %1$s, gute %2$s Schritte von hier.");
        legend(text, "seal", "The Tale of the Dragon Seal", "Die Sage vom Drachensiegel",
                "Long ago six dragons locked Nyxar, the Shadow Dragon, behind a seal, and each of them carries a shard of it in its heart. But "
                        + "the darkness seeps through: the guardians have become beasts, and the seal is crumbling. Whoever frees all six "
                        + "opens the gate – and had better be ready for what waits behind it.",
                "Vor langer Zeit sperrten sechs Drachen Nyxar, den Schattendrachen, hinter ein Siegel, und jeder trägt einen Splitter davon im "
                        + "Herzen. Doch die Dunkelheit sickert hindurch: Aus den Hütern sind Bestien geworden, und das Siegel zerfällt. Wer "
                        + "alle sechs befreit, öffnet das Tor – und sollte bereit sein für das, was dahinter wartet.");
    }

    private static void legend(HeroLang.Text text, String site, String titleEn, String titleDe, String en, String de) {
        text.add("legend.kingdomsatwar." + site + ".title", titleEn, titleDe);
        text.add("legend.kingdomsatwar." + site, en, de);
    }
}
