package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Hauptleute mit Namen und von Mut und Angst (seit 2.0, Teil 10). */
final class CaptainLang {
    private CaptainLang() {}

    static void register(WarLang.Text text) {
        text.add("captain.kingdomsatwar.name", "%1$s %2$s", "%1$s %2$s");
        text.add("captain.kingdomsatwar.rank.0.his", "Captain", "Hauptmann");
        text.add("captain.kingdomsatwar.rank.0.her", "Captain", "Hauptfrau");
        text.add("captain.kingdomsatwar.rank.1.his", "Field Captain", "Feldhauptmann");
        text.add("captain.kingdomsatwar.rank.1.her", "Field Captain", "Feldhauptfrau");
        text.add("captain.kingdomsatwar.rank.2.his", "Marshal", "Feldherr");
        text.add("captain.kingdomsatwar.rank.2.her", "Marshal", "Feldherrin");

        // Eigenarten: Beiname, was er damit anstellt, und was er in deinem Dienst bringt
        quirk(text, "wall", "the Wall", "the Wall", "der Wall", "die Mauer", "His line stands shoulder to shoulder. Whoever stands in it takes less damage.",
                "In seiner Reihe steht Schild an Schild. Wer darin steht, steckt weniger ein.", "Your soldiers near him take 14 % less damage.", "Deine Soldaten in der Nähe nehmen 14 % weniger Schaden.");
        quirk(text, "fox", "the Fox", "the Vixen", "der Fuchs", "die Füchsin", "Never attacks from the front. Watch your back.", "Greift nie von vorn an. Behalte deinen Rücken im Auge.",
                "Your soldiers nearby run faster.", "Deine Soldaten in der Nähe sind schneller.");
        quirk(text, "torch", "the Torch", "the Torch", "die Fackel", "die Fackel", "The archers under this command shoot burning arrows.", "Die Schützen unter diesem Befehl schießen mit Feuer.",
                "Your archers nearby shoot burning arrows.", "Deine Schützen in der Nähe schießen mit Feuer.");
        quirk(text, "bear", "the Bear", "the She-Bear", "der Bär", "die Bärin", "Very tough, and always in the front row.", "Hart im Nehmen und immer in der ersten Reihe.",
                "Has far more life than other captains.", "Hat viel mehr Leben als andere Hauptleute.");
        quirk(text, "hawk", "Hawkeye", "Hawkeye", "das Falkenauge", "das Falkenauge", "Volley follows volley. Do not stay in the open.", "Eine Salve folgt der anderen. Bleib nicht im Freien stehen.",
                "Your archers nearby hit harder.", "Deine Schützen in der Nähe treffen härter.");
        quirk(text, "hounds", "the Houndmaster", "the Houndmaster", "der Hundemeister", "die Hundemeisterin", "Two war hounds never leave this captain's side.", "Zwei Kriegshunde weichen nie von der Seite.",
                "Your soldiers nearby fight a little fiercer.", "Deine Soldaten in der Nähe kämpfen etwas wilder.");
        quirk(text, "iron", "the Iron", "the Iron", "der Eiserne", "die Eiserne", "As long as this captain stands, nobody flees.", "Solange dieser Hauptmann steht, flieht niemand.",
                "Your soldiers nearby never lose heart.", "Deine Soldaten in der Nähe verlieren nie den Mut.");
        quirk(text, "leech", "the Leech", "the Leech", "der Feldscher", "die Heilerin", "Wounds are dressed behind the line. Give them no rest.", "Hinter der Reihe werden Wunden verbunden. Lass ihnen keine Pause.",
                "Slowly heals your soldiers nearby.", "Heilt langsam deine Soldaten in der Nähe.");
        quirk(text, "duel", "the Blade", "the Blade", "die Klinge", "die Klinge", "Demands a duel. As long as you stay in the ring, nobody interferes.", "Fordert zum Zweikampf. Bleibst du im Kreis, mischt sich niemand ein.",
                "Strikes 30 % harder.", "Schlägt 30 % härter zu.");
        quirk(text, "horn", "the Caller", "the Caller", "der Rufer", "die Ruferin", "One blast of the horn, and four more men arrive.", "Ein Stoß ins Horn, und vier Mann mehr sind da.",
                "Your soldiers nearby hit 12 % harder.", "Deine Soldaten in der Nähe schlagen 12 % härter zu.");

        // Schwächen: Name und wie man sie ausnutzt
        flaw(text, "fire", "Afraid of fire", "Fürchtet Feuer", "Set this captain on fire: panic, and much more damage.", "Wer Feuer fürchtet, verliert im Brand die Nerven und nimmt viel mehr Schaden.");
        flaw(text, "rear", "Old wound in the back", "Alte Wunde im Rücken", "Hits from behind hurt almost twice as much.", "Treffer von hinten tun fast doppelt so weh.");
        flaw(text, "gold", "Greedy", "Goldgierig", "Throw down coins or gold: the captain will bend for them.", "Wirf Münzen oder Gold hin: Das wird aufgehoben, mitten im Kampf.");
        flaw(text, "wolves", "Afraid of wolves", "Angst vor Wölfen", "Bring a tame wolf or bloodhound: the captain backs away.", "Bring einen zahmen Wolf oder Bluthund mit: Vor dem gibt es nur eins, zurückweichen.");
        flaw(text, "rain", "Gout", "Gicht", "In rain and water this captain is slow and weak.", "Bei Regen und im Wasser sind die Knochen steif: langsam und schwach.");
        flaw(text, "temper", "Hot-tempered", "Jähzornig", "Shoot an arrow: the captain will chase you alone, without the troops.", "Ein Pfeil genügt: Dann geht es dir allein hinterher, ohne die Truppe.");
        flaw(text, "night", "Night-blind", "Nachtblind", "In the dark this captain only sees eight blocks far.", "Im Dunkeln reicht der Blick nur acht Blöcke weit.");
        flaw(text, "noise", "Jumpy", "Schreckhaft", "A loud bang stuns the captain for a moment.", "Ein lauter Knall lähmt für einen Augenblick.");
        flaw(text, "drink", "Thirsty", "Trinkfreudig", "Throw down beer or wine: soon the captain will be staggering.", "Wirf Bier oder Wein hin: Bald wird getorkelt.");

        // was man erlebt
        text.add("captain.kingdomsatwar.met", "%1$s, %2$s of %3$s", "%1$s (%2$s, %3$s)");
        text.add("captain.kingdomsatwar.returns", "%1$s is back – stronger, and has not forgotten you. (%2$s)", "%1$s ist wieder da – stärker als zuvor, und hat dich nicht vergessen. (%2$s)");
        text.add("captain.kingdomsatwar.learned", "You found the weakness of %1$s: %2$s. %3$s", "Du kennst jetzt die Schwäche von %1$s: %2$s. %3$s");
        text.add("captain.kingdomsatwar.fallen", "%s has fallen.", "%s ist gefallen.");
        text.add("captain.kingdomsatwar.runs", "%s is running away! Do not let them escape.", "%s macht sich davon! Schnell hinterher!");
        text.add("captain.kingdomsatwar.escaped", "%s has escaped and will be back in a few days – stronger than before.", "%s ist entkommen und kommt in ein paar Tagen wieder – stärker als zuvor.");
        text.add("captain.kingdomsatwar.triumph", "%s has defeated you and grown stronger.", "%s hat dich besiegt und ist daran gewachsen.");
        text.add("captain.kingdomsatwar.promoted", "%1$s has defeated you and has been promoted: %2$s!", "%1$s hat dich besiegt und ist aufgestiegen: %2$s!");
        text.add("captain.kingdomsatwar.reinforced", "%s blows the horn – reinforcements are coming!", "%s bläst ins Horn – Verstärkung kommt!");
        text.add("captain.kingdomsatwar.duel", "%s demands a duel! Stay in the ring and nobody will interfere.", "%s fordert dich zum Zweikampf! Bleib im Kreis, dann mischt sich niemand ein.");
        text.add("captain.kingdomsatwar.duel.coward", "You left the ring. Now they are all coming!", "Du hast den Kreis verlassen. Jetzt kommen sie alle!");
        text.add("captain.kingdomsatwar.duel.meddled", "Someone interfered in the duel. Now they are all coming!", "Jemand hat sich in den Zweikampf eingemischt. Jetzt kommen sie alle!");
        text.add("captain.kingdomsatwar.kneels", "%s kneels before you. Right-click to decide.", "%s kniet vor dir. Rechtsklick: Entscheide, was wird.");
        text.add("captain.kingdomsatwar.hired", "%1$s now serves you. %2$s", "%1$s dient jetzt dir. %2$s");
        text.add("captain.kingdomsatwar.spared", "%1$s bows and leaves. %2$s will leave you in peace for %3$s days.", "%1$s verneigt sich und geht. %2$s lässt dich %3$s Tage in Ruhe.");
        text.add("captain.kingdomsatwar.poor", "That costs %s.", "Das kostet %s.");
        text.add("captain.kingdomsatwar.rumour", "Your spy brings news of %1$s (%2$s).", "Dein Spion berichtet von %1$s (%2$s).");

        // Mut und Angst
        text.add("courage.kingdomsatwar.soldier", "%s loses heart! Stay with your soldiers or put up a banner.", "%s verliert den Mut! Bleib bei deinen Leuten oder stell ein Banner auf.");
        text.add("courage.kingdomsatwar.rallied", "%s soldiers take heart", "%s Soldaten fassen Mut");
        text.add("courage.kingdomsatwar.drummed", "%s soldiers hear the drum", "%s Soldaten hören die Trommel");
        text.add("courage.kingdomsatwar.rout", "Without a captain they run!", "Ohne Hauptmann laufen sie davon!");

        // das Fenster des Besiegten
        text.add("gui.kingdomsatwar.captain.title", "Defeated", "Besiegt");
        text.add("gui.kingdomsatwar.captain.rank", "%1$s · Level %2$s", "%1$s · Stufe %2$s");
        text.add("gui.kingdomsatwar.captain.hire", "Take into service", "In Dienst nehmen");
        text.add("gui.kingdomsatwar.captain.spare", "Let go", "Laufen lassen");
        text.add("gui.kingdomsatwar.captain.spare.desc", "The realm will not send an army against you for %s days.", "Das Reich schickt dir %s Tage lang kein Heer.");
        text.add("gui.kingdomsatwar.captain.parole", "Take their word of honour", "Ehrenwort nehmen");
        text.add("gui.kingdomsatwar.captain.parole.desc", "A letter you can exchange for a captured soldier.", "Ein Brief, den du gegen einen gefangenen Soldaten eintauschst.");
        // die Liste am Feldherrentisch
        text.add("gui.kingdomsatwar.captains.open", "Captains", "Hauptleute");
        text.add("gui.kingdomsatwar.captains.title", "Captains of the Realms", "Hauptleute der Reiche");
        text.add("gui.kingdomsatwar.captains.count", "%s known", "%s bekannt");
        text.add("gui.kingdomsatwar.captains.none", "You do not know any captain yet. They guard the castles of the realms and lead their armies.",
                "Du kennst noch keinen Hauptmann. Sie bewachen die Burgen der Reiche und führen ihre Heere.");
        text.add("gui.kingdomsatwar.captains.status.0", "At the castle", "Auf der Burg");
        text.add("gui.kingdomsatwar.captains.status.1", "On duty", "Im Dienst");
        text.add("gui.kingdomsatwar.captains.status.2", "Healing (%s days)", "Heilt aus (%s Tage)");
        text.add("gui.kingdomsatwar.captains.status.3", "Serves you", "Dient dir");
        text.add("gui.kingdomsatwar.captains.status.4", "Serves another", "Dient jemand anderem");
        text.add("gui.kingdomsatwar.captains.status.5", "Fallen", "Gefallen");
        text.add("gui.kingdomsatwar.captains.met", "Met: %s", "Begegnet: %s");
        text.add("gui.kingdomsatwar.captains.escaped", "Escaped: %s", "Entkommen: %s");
        text.add("gui.kingdomsatwar.captains.beaten", "Beat you: %s", "Hat dich besiegt: %s");
        text.add("gui.kingdomsatwar.captains.flaw", "Weakness: %s", "Schwäche: %s");
        text.add("gui.kingdomsatwar.captains.flaw.unknown", "Weakness: unknown", "Schwäche: unbekannt");
        text.add("gui.kingdomsatwar.captains.flaw.hint", "Try things out in battle, or send a spy.", "Probier im Kampf etwas aus oder schick einen Spion.");
    }

    private static void quirk(WarLang.Text text, String id, String his, String her, String er, String sie, String desc, String was, String own, String dir) {
        String key = "captain.kingdomsatwar.quirk." + id;
        text.add(key + ".his", his, er);
        text.add(key + ".her", her, sie);
        text.add(key + ".desc", desc, was);
        text.add(key + ".own", own, dir);
    }

    private static void flaw(WarLang.Text text, String id, String en, String de, String how, String wie) {
        text.add("captain.kingdomsatwar.flaw." + id, en, de);
        text.add("captain.kingdomsatwar.flaw." + id + ".desc", how, wie);
    }
}
