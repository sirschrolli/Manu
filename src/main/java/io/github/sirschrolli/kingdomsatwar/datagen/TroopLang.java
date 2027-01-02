package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Truppen der Reiche und ihrer geplanten Kriege (seit 2.0). */
final class TroopLang {
    private TroopLang() {}

    private static void egg(WarLang.Text text, String role, String english, String german) {
        text.add("item.kingdomsatwar.realm_" + role + "_spawn_egg", english + " Spawn Egg", german + "-Spawn-Ei");
    }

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
        text.add("entity.kingdomsatwar.realm_hound", "War Hound", "Kriegshund");
        text.add("entity.kingdomsatwar.realm_chariot", "War Chariot", "Streitwagen");
        text.add("entity.kingdomsatwar.realm_dragon_rider", "Dragon Rider", "Drachenreiter");
        // ihre Eier im Kreativmodus
        egg(text, "footman", "Footman", "Fußknecht");
        egg(text, "archer", "Wall Archer", "Wallschützen");
        egg(text, "crossbowman", "Crossbowman", "Armbrustschützen");
        egg(text, "knight", "Castle Knight", "Burgritter");
        egg(text, "captain", "Castle Captain", "Burghauptmann");
        egg(text, "lord", "Ruler", "Herrscher");
        egg(text, "pikeman", "Pikeman", "Pikenier");
        egg(text, "greatsword", "Greatswordsman", "Doppelsöldner");
        egg(text, "halberdier", "Halberdier", "Hellebardier");
        egg(text, "berserker", "Berserker", "Berserker");
        egg(text, "longbowman", "Longbowman", "Langbogenschützen");
        egg(text, "pavisier", "Pavisier", "Setzschildschützen");
        egg(text, "firepot", "Fire Thrower", "Feuertopfwerfer");
        egg(text, "healer", "Field Healer", "Feldheiler");
        egg(text, "drummer", "Drummer", "Trommler");
        egg(text, "bannerman", "Standard Bearer", "Bannerträger");
        egg(text, "battlemage", "Battle Mage", "Kampfmagier");
        egg(text, "assassin", "Assassin", "Meuchler");
        egg(text, "guard", "Royal Guard", "Leibgardisten");
        egg(text, "dragonhunter", "Dragon Hunter", "Drachenjäger");
        egg(text, "lancer", "Lancer", "Lanzenreiter");
        egg(text, "horse_archer", "Mounted Archer", "Reiterschützen");
        egg(text, "scout", "Scout", "Späher");
        egg(text, "hound", "War Hound", "Kriegshund");
        egg(text, "chariot", "War Chariot", "Streitwagen");
        egg(text, "dragon_rider", "Dragon Rider", "Drachenreiter");
        // der Befehl /kaw krieg
        text.add("command.kingdomsatwar.war.council", "The rulers are called to a council of war", "Die Herrscher werden zum Kriegsrat gerufen");
        text.add("command.kingdomsatwar.war.camp", "The army pitches its camp outside your town", "Das Heer schlägt vor deiner Siedlung sein Lager auf");
        text.add("command.kingdomsatwar.war.assault", "The assault begins", "Der Angriff beginnt");
        text.add("command.kingdomsatwar.war.next", "The war moves on to its next stage", "Der Krieg geht in die nächste Stufe");
        text.add("command.kingdomsatwar.war.stopped", "The planned wars have been called off", "Die geplanten Kriege sind abgesagt");
        text.add("command.kingdomsatwar.war.running", "A war against your town is already under way (/kaw krieg weiter moves it on)",
                "Gegen deine Siedlung ist schon ein Krieg im Gang (/kaw krieg weiter bringt ihn voran)");
        text.add("command.kingdomsatwar.war.none", "No war is planned against your town", "Gegen deine Siedlung ist kein Krieg geplant");
        // was man von einem Heer hört
        text.add("subtitles.kingdomsatwar.entity.troop.drum", "War drum beats", "Kriegstrommel schlägt");
        text.add("subtitles.kingdomsatwar.entity.troop.drum_roll", "Drum roll", "Trommelwirbel");
        text.add("subtitles.kingdomsatwar.entity.troop.horn_advance", "Horn sounds the advance", "Horn bläst zum Vorrücken");
        text.add("subtitles.kingdomsatwar.entity.troop.horn_charge", "Horn sounds the charge", "Horn bläst zum Angriff");
        text.add("subtitles.kingdomsatwar.entity.troop.horn_retreat", "Horn sounds the retreat", "Horn bläst zum Rückzug");
        text.add("subtitles.kingdomsatwar.entity.troop.horn_scout", "Scout raises the alarm", "Späher schlägt Alarm");
        text.add("subtitles.kingdomsatwar.entity.troop.swing", "Blade swings", "Klinge saust");
        text.add("subtitles.kingdomsatwar.entity.troop.swing_heavy", "Heavy weapon swings", "Schwere Waffe saust");
        text.add("subtitles.kingdomsatwar.entity.troop.clash", "Steel clashes", "Stahl trifft auf Stahl");
        text.add("subtitles.kingdomsatwar.entity.troop.shields", "Shield wall closes", "Schildwall schließt sich");
        text.add("subtitles.kingdomsatwar.entity.chariot.roll", "Chariot rattles", "Streitwagen rattert");
        text.add("subtitles.kingdomsatwar.entity.chariot.crash", "Chariot breaks apart", "Streitwagen zerbricht");
        text.add("subtitles.kingdomsatwar.entity.chariot.scythe", "Scythe blades slash", "Sensen schneiden");
        text.add("subtitles.kingdomsatwar.entity.chariot.reins", "Reins crack", "Zügel knallen");
        text.add("entity.kingdomsatwar.fire_pot", "Fire Pot", "Feuertopf");
        text.add("entity.kingdomsatwar.fire_pool", "Burning Oil", "Brennendes Öl");
        text.add("entity.kingdomsatwar.pavise", "Pavise", "Setzschild");
        // was die Zombies hinterlassen
        text.add("entity.kingdomsatwar.severed_limb", "Severed Limb", "Abgerissenes Glied");
        text.add("entity.kingdomsatwar.bile_puddle", "Bile", "Galle");
        text.add("entity.kingdomsatwar.grave_hands", "Hands from the Grave", "Hände aus dem Boden");
        // geliehene Truppen, Kopfgeld, Handelssperre
        text.add("war.kingdomsatwar.lent", "%1$s has lent soldiers to %2$s – the realms are starting to work together against you.",
                "%1$s hat %2$s Leute geliehen – die Reiche fangen an, sich gegen dich zusammenzutun.");
        text.add("war.kingdomsatwar.bounty", "%1$s have put a bounty of %2$s silver on your head – and their villages charge you double.",
                "%1$s: Auf deinen Kopf sind %2$s Silbermünzen ausgesetzt – und in ihren Dörfern zahlst du doppelt drauf.");
        text.add("war.kingdomsatwar.bounty.hint", "Bounty hunters strike at night, out in the wild and from behind. Peace with these realms ends it.",
                "Kopfgeldjäger kommen nachts, in der Wildnis und von hinten. Friede mit diesen Reichen macht dem ein Ende.");
        text.add("war.kingdomsatwar.bounty.over", "Nobody pays for your head any more. The trade ban is lifted, too.", "Niemand zahlt mehr für deinen Kopf. Auch die Handelssperre ist vorbei.");
        // der Rat der Herrscher
        text.add("war.kingdomsatwar.and", " and ", " und ");
        text.add("war.kingdomsatwar.council.rumour", "Rumours: %1$s are getting worried about you. Tomorrow their rulers will meet %2$s.",
                "Gerüchte gehen um: %1$s fürchten deine Macht. Morgen treffen sich ihre Herrscher %2$s.");
        text.add("war.kingdomsatwar.council.where", "at the castle of %1$s, about %2$s blocks to the %3$s (%4$s / %5$s)", "in der Burg von %1$s, rund %2$s Blöcke im %3$s (%4$s / %5$s)");
        text.add("war.kingdomsatwar.council.somewhere", "at the court of %s", "am Hof von %s");
        text.add("war.kingdomsatwar.council.hint", "They confer from noon until evening. Listen in (in the colours of the realm) and you will know their plan – or break up the meeting.",
                "Sie beraten vom Mittag bis zum Abend. Schleich dich ein (in den Farben des Reichs) und hör zu, dann kennst du ihren Plan – oder spreng den Rat.");
        text.add("war.kingdomsatwar.council.line", "%1$s: “%2$s”", "%1$s: „%2$s“");
        text.add("war.kingdomsatwar.council.line.1", "%s is getting too powerful.", "%s wird uns zu mächtig.");
        text.add("war.kingdomsatwar.council.line.2", "Alone, none of us stands a chance.", "Allein kommt keiner von uns dagegen an.");
        text.add("war.kingdomsatwar.council.line.3", "Then we march together. My men are ready.", "Dann ziehen wir gemeinsam. Meine Leute stehen bereit.");
        text.add("war.kingdomsatwar.council.line.4", "First the scouts. I want to know every gate.", "Erst die Späher. Ich will jedes Tor kennen.");
        text.add("war.kingdomsatwar.council.line.5", "We camp just out of sight and attack at dawn.", "Wir lagern außer Sichtweite und greifen im Morgengrauen an.");
        text.add("war.kingdomsatwar.council.line.6", "Not from one side only. From all of them.", "Nicht nur von einer Seite. Von allen zugleich.");
        text.add("war.kingdomsatwar.council.line.7", "And if they drive us back?", "Und wenn sie uns zurückschlagen?");
        text.add("war.kingdomsatwar.council.line.8", "Then we gather and come again – with fire.", "Dann sammeln wir uns und kommen wieder – mit Feuer.");
        text.add("war.kingdomsatwar.council.heard", "You have heard enough: You know their plan.", "Du hast genug gehört: Du kennst ihren Plan.");
        text.add("war.kingdomsatwar.council.disturbed", "The council has broken up in a hurry! They need a day longer, and fewer will come.",
                "Der Rat ist geplatzt! Sie brauchen einen Tag länger, und es kommen weniger.");
        text.add("war.kingdomsatwar.council.disturbed.leaves", "The council has broken up in a hurry! %s wants nothing more to do with this alliance.",
                "Der Rat ist geplatzt! %s will mit diesem Bündnis nichts mehr zu tun haben.");
        text.add("war.kingdomsatwar.declared", "%s have formed an alliance against you. War is coming to your settlement!", "%s haben sich gegen dich verbündet. Der Krieg kommt zu deiner Siedlung!");
        text.add("war.kingdomsatwar.details", "Their army: %1$s soldiers, attacking from the %2$s, at dawn.", "Ihr Heer: %1$s Krieger, sie kommen im Morgengrauen aus Richtung %2$s.");
        // Späher
        text.add("war.kingdomsatwar.scouts", "Strangers are watching %1$s, off to the %2$s. Hunt them down before they report back!",
                "Fremde beobachten %1$s, draußen im %2$s. Stell sie, ehe sie Bericht erstatten!");
        text.add("war.kingdomsatwar.letter", "The Scout’s Letter", "Brief des Spähers");
        text.add("war.kingdomsatwar.letter.found", "The scout was carrying a letter. Without his report, fewer soldiers will come.", "Der Späher trug einen Brief bei sich. Ohne seinen Bericht kommen weniger Krieger.");
        text.add("war.kingdomsatwar.letter.page1", "To %1$s\n\nMy liege, we have seen the walls of %2$s. Many hands are at work there, and they are not afraid of us.\n\nCome in strength.",
                "An %1$s\n\nHoheit, wir haben die Mauern gesehen, hinter denen %2$s regiert. Viele Hände arbeiten dort, und sie fürchten uns nicht.\n\nKommt mit großer Macht.");
        text.add("war.kingdomsatwar.letter.page2", "The alliance: %1$s.\n\n%2$s", "Das Bündnis: %1$s.\n\n%2$s");
        // das Heerlager
        text.add("war.kingdomsatwar.camp", "Smoke on the horizon! An army has set up camp %3$s blocks to the %1$s of %2$s. They will attack at dawn.",
                "Rauch am Horizont! Im %1$s, %3$s Blöcke vor %2$s, lagert ein Heer. Im Morgengrauen greift es an.");
        text.add("war.kingdomsatwar.camp.hidden", "The enemy army is near %s, but nobody knows where it is camping. It will attack at dawn.",
                "Das feindliche Heer steht vor %s, aber niemand weiß, wo es lagert. Im Morgengrauen greift es an.");
        text.add("war.kingdomsatwar.camp.supplies", "Their supplies are gone! %1$s soldiers fewer. (%2$s stacks left)", "Ihre Vorräte sind dahin! %1$s Krieger weniger. (Noch %2$s Stapel)");
        text.add("war.kingdomsatwar.camp.razed", "You have razed the camp! %s call off the war.", "Das Lager ist geschleift! %s blasen den Krieg ab.");
        text.add("war.kingdomsatwar.leaves", "The army of %s is tired of waiting and marches home.", "Das Heer von %s ist des Wartens müde und zieht heim.");
        // der Angriff
        text.add("war.kingdomsatwar.title", "War!", "Krieg!");
        text.add("war.kingdomsatwar.title.again", "They are back!", "Sie kommen wieder!");
        text.add("war.kingdomsatwar.subtitle", "%1$s – %2$s soldiers", "%1$s – %2$s Krieger");
        text.add("war.kingdomsatwar.begins", "%1$s are attacking %2$s with %3$s soldiers! Hold the town banner.", "%1$s greifen %2$s mit %3$s Kriegern an! Halte das Stadtbanner.");
        text.add("war.kingdomsatwar.king", "%s leads the last assault in person!", "%s führt den letzten Sturm selbst an!");
        text.add("war.kingdomsatwar.retreat", "They are falling back! %s gather their army and make a new plan. Use the time.",
                "Sie weichen zurück! %s sammeln ihr Heer und schmieden einen neuen Plan. Nutz die Zeit.");
        text.add("war.kingdomsatwar.won", "Victory! The army of %1$s is beaten. Its war chest (%2$s silver) is in your storage.",
                "Sieg! Das Heer von %1$s ist geschlagen. Seine Kriegskasse (%2$s Silber) liegt in deinem Lager.");
        text.add("war.kingdomsatwar.won.hint", "Their castles are almost empty now – and they are ready to talk about peace.", "Ihre Burgen stehen jetzt fast leer – und über Frieden lassen sie mit sich reden.");
        text.add("war.kingdomsatwar.lost", "%1$s have plundered %2$s (%3$s items) and march home.", "%1$s haben %2$s geplündert (%3$s Gegenstände) und ziehen heim.");
        text.add("war.kingdomsatwar.bar.council", "%1$s confer", "%1$s beraten");
        text.add("war.kingdomsatwar.bar.scouts", "%1$s send scouts", "%1$s schicken Späher");
        text.add("war.kingdomsatwar.bar.camp", "The camp of %1$s – %2$s soldiers, attack at dawn", "Heerlager: %1$s – %2$s Krieger, Angriff im Morgengrauen");
        text.add("war.kingdomsatwar.bar.assault", "%1$s – %2$s of %3$s soldiers", "%1$s – noch %2$s von %3$s Kriegern");
        text.add("war.kingdomsatwar.bar.regroup", "%1$s are gathering – %2$s of %3$s soldiers", "%1$s sammeln sich – noch %2$s von %3$s Kriegern");
    }
}
