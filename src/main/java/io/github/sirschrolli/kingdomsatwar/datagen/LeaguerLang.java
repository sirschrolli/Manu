package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Belagerungen: eine Burg aushungern, Nachschubzüge, Ausfälle, die weiße Fahne – und wenn das Heer vor der eigenen Siedlung liegt (seit 2.0, Teil 10). */
final class LeaguerLang {
    private LeaguerLang() {}

    static void register(WarLang.Text text) {
        // am Feldherrentisch
        text.add("gui.kingdomsatwar.leaguer.open", "Siege", "Belagerung");
        text.add("gui.kingdomsatwar.leaguer.title", "Siege", "Belagerung");
        text.add("gui.kingdomsatwar.leaguer.of", "Castle of %s", "Burg von %s");
        text.add("gui.kingdomsatwar.leaguer.day", "Day %s", "Tag %s");
        text.add("gui.kingdomsatwar.leaguer.distance", "%s blocks away", "%s Blöcke entfernt");
        text.add("gui.kingdomsatwar.leaguer.stores", "Stores", "Vorräte");
        text.add("gui.kingdomsatwar.leaguer.days", "%s days", "%s Tage");
        text.add("gui.kingdomsatwar.leaguer.garrison", "Garrison", "Besatzung");
        text.add("gui.kingdomsatwar.leaguer.count", "%1$s of %2$s", "%1$s von %2$s");
        text.add("gui.kingdomsatwar.leaguer.trains", "Supplies: %1$s got in, %2$s caught", "Nachschub: %1$s kam an, %2$s gefangen");
        text.add("gui.kingdomsatwar.leaguer.sorties", "Sorties so far: %s", "Ausfälle bisher: %s");
        text.add("gui.kingdomsatwar.leaguer.camp", "Camp: %1$s tents, %2$s soldiers", "Lager: %1$s Zelte, %2$s Soldaten");
        text.add("gui.kingdomsatwar.leaguer.need.tents", "%1$s tents (you have %2$s)", "%1$s Zelte (du hast %2$s)");
        text.add("gui.kingdomsatwar.leaguer.need.men", "%1$s soldiers (you have %2$s)", "%1$s Soldaten (du hast %2$s)");
        text.add("gui.kingdomsatwar.leaguer.need.hint", "Nobody gets in or out any more. In a few days their stores are empty – and it means war.",
                "Dann kommt niemand mehr hinein. In ein paar Tagen sind ihre Vorräte leer. Es bedeutet Krieg.");
        text.add("gui.kingdomsatwar.leaguer.begin", "Lay siege", "Belagerung beginnen");
        text.add("gui.kingdomsatwar.leaguer.demand", "Demand surrender", "Zur Übergabe auffordern");
        text.add("gui.kingdomsatwar.leaguer.lift", "Break camp", "Abziehen");
        text.add("gui.kingdomsatwar.leaguer.mood.calm", "Behind the walls nobody suspects a thing.", "Hinter den Mauern ahnt noch niemand etwas.");
        text.add("gui.kingdomsatwar.leaguer.mood.0", "They have plenty to eat and jeer from the walls.", "Sie haben genug zu essen und spotten von den Mauern.");
        text.add("gui.kingdomsatwar.leaguer.mood.1", "Bread is being rationed.", "Das Brot wird eingeteilt.");
        text.add("gui.kingdomsatwar.leaguer.mood.2", "They are hungry. Some run away at night.", "Sie hungern. Nachts laufen einige davon.");
        text.add("gui.kingdomsatwar.leaguer.mood.3", "There is nothing left to eat.", "Es gibt nichts mehr zu essen.");
        text.add("gui.kingdomsatwar.leaguer.mood.flag", "The white flag flies over the gate.", "Über dem Tor weht die weiße Fahne.");

        text.add("leaguer.kingdomsatwar.no_castle", "There is no foreign castle within %s blocks of this table.", "Im Umkreis von %s Blöcken um diesen Tisch steht keine fremde Burg.");
        text.add("leaguer.kingdomsatwar.too_close", "Your camp is right under their walls. Move back a little.", "Dein Lager steht direkt unter ihren Mauern. Geh ein Stück zurück.");
        text.add("leaguer.kingdomsatwar.taken", "The castle of %s is already under siege.", "Die Burg von %s wird schon belagert.");
        text.add("leaguer.kingdomsatwar.elsewhere", "You are already laying siege to %s.", "Du belagerst schon %s.");
        text.add("leaguer.kingdomsatwar.ally", "%s is your ally.", "%s ist mit dir verbündet.");
        text.add("leaguer.kingdomsatwar.tents", "You need a camp with at least %s tents around the table.", "Dafür brauchst du ein Lager: mindestens %s Zelte um den Tisch.");
        text.add("leaguer.kingdomsatwar.men", "You need at least %s soldiers in the camp.", "Dafür brauchst du mindestens %s Soldaten im Lager.");
        text.add("leaguer.kingdomsatwar.begin.title", "Siege!", "Belagerung!");
        text.add("leaguer.kingdomsatwar.begin.subtitle", "%s", "%s");
        text.add("leaguer.kingdomsatwar.begin", "The ring around %1$s is closed. Their stores will last about %2$s days.", "Der Ring um %1$s ist geschlossen. Ihre Vorräte reichen etwa %2$s Tage.");
        text.add("leaguer.kingdomsatwar.begin.hint", "Keep soldiers in the camp or stay nearby. Stop their supply trains, and beware of the nights.",
                "Lass Soldaten im Lager oder bleib in der Nähe. Halte ihre Nachschubzüge auf, und gib in den Nächten acht.");
        text.add("leaguer.kingdomsatwar.bar", "Siege of %1$s – stores for %2$s days", "Belagerung von %1$s – Vorräte für %2$s Tage");
        text.add("leaguer.kingdomsatwar.bar.flag", "The white flag flies over %s", "Über %s weht die weiße Fahne");
        text.add("leaguer.kingdomsatwar.lifted.open", "Nobody was left before the walls. The siege of %s is over.", "Vor den Mauern lag niemand mehr. Die Belagerung von %s ist vorbei.");
        text.add("leaguer.kingdomsatwar.lifted.peace", "Peace with %s. The siege is over.", "Frieden mit %s. Die Belagerung ist vorbei.");
        text.add("leaguer.kingdomsatwar.lifted.order", "You break off the siege of %s.", "Du brichst die Belagerung von %s ab.");
        text.add("leaguer.kingdomsatwar.hunger.1", "Smoke rises from only one chimney in %s now. They are rationing their bread.", "In %s raucht nur noch ein Schornstein. Sie teilen das Brot ein.");
        text.add("leaguer.kingdomsatwar.hunger.2", "In %s they are slaughtering the horses.", "In %s schlachten sie die Pferde.");
        text.add("leaguer.kingdomsatwar.hunger.3", "Hardly anyone still stands on the walls of %s. They will not hold out much longer.", "Auf den Mauern von %s steht kaum noch jemand. Lange halten sie nicht mehr durch.");
        text.add("leaguer.kingdomsatwar.deserters", "In the night %1$s hungry men climbed down the walls of %2$s and ran.", "In der Nacht sind %1$s hungrige Leute über die Mauer von %2$s geklettert und davongelaufen.");
        for (int i = 0; i < 4; i++) {
            text.add("leaguer.kingdomsatwar.scorn." + i, new String[] {"%s answers with a dead fish that lands at your feet.", "%s asks whether you have lost your way.",
                    "The guards of %s sing. Badly, but loudly.", "From the walls of %s flies a boot. Only one."}[i],
                    new String[] {"%s antwortet mit einem toten Fisch, der vor deinen Füßen landet.", "%s fragt, ob du dich verlaufen hast.",
                            "Die Wachen von %s singen. Schlecht, aber laut.", "Von der Mauer von %s fliegt ein Stiefel. Nur einer."}[i]);
        }
        // Nachschub
        text.add("leaguer.kingdomsatwar.train", "Scouts report a supply train for %1$s, coming from the %2$s (%3$s / %4$s). Stop it!", "Späher melden einen Nachschubzug für %1$s aus Richtung %2$s (%3$s / %4$s). Halte ihn auf!");
        text.add("leaguer.kingdomsatwar.train.slipped", "A supply train slipped into %s unseen.", "Ein Nachschubzug ist unbemerkt nach %s durchgeschlüpft.");
        text.add("leaguer.kingdomsatwar.train.came", "The supply train has reached %1$s. They have food for %2$s days again.", "Der Nachschub hat %1$s erreicht. Sie haben wieder für %2$s Tage zu essen.");
        text.add("leaguer.kingdomsatwar.train.caught", "The supply train is yours, cargo and all. In %s they will go to bed hungry.", "Der Nachschubzug gehört dir, samt Ladung. In %s geht man heute hungrig zu Bett.");
        // Ausfälle
        text.add("leaguer.kingdomsatwar.sortie.title", "Sortie!", "Ausfall!");
        text.add("leaguer.kingdomsatwar.sortie.subtitle", "The garrison of %s is in your camp", "Die Besatzung von %s ist in deinem Lager");
        text.add("leaguer.kingdomsatwar.sortie.burns", "They are setting fire to the tents!", "Sie stecken die Zelte an!");
        text.add("leaguer.kingdomsatwar.sortie.retreat", "The raiders from %1$s withdraw behind their gate.", "Die Schar aus %1$s zieht sich hinter ihr Tor zurück.");
        text.add("leaguer.kingdomsatwar.sortie.retreat.burnt", "The raiders from %1$s withdraw. They burnt %2$s of your tents.", "Die Schar aus %1$s zieht sich zurück. %2$s deiner Zelte sind verbrannt.");
        text.add("leaguer.kingdomsatwar.sortie.beaten", "Not one of the raiders returns to %s.", "Keiner von der Schar kehrt nach %s zurück.");
        // die weiße Fahne
        text.add("leaguer.kingdomsatwar.flag.title", "The White Flag", "Die weiße Fahne");
        text.add("leaguer.kingdomsatwar.flag.subtitle", "%s gives up", "%s gibt auf");
        text.add("leaguer.kingdomsatwar.flag", "The white flag flies over the gate of %s. Weapons rest, and a herald is on his way.", "Über dem Tor von %s weht die weiße Fahne. Die Waffen ruhen, und ein Herold ist unterwegs.");
        text.add("leaguer.kingdomsatwar.flag.down", "Nobody spoke to the herald of %s. The white flag comes down again.", "Niemand hat mit dem Herold von %s gesprochen. Die weiße Fahne ist wieder unten.");
        text.add("leaguer.kingdomsatwar.herald", "A herald from %s approaches under the white flag. Talk to him.", "Ein Herold aus %s kommt unter der weißen Fahne. Sprich mit ihm.");
        text.add("leaguer.kingdomsatwar.herald.name", "Herald from %s", "Herold aus %s");
        text.add("leaguer.kingdomsatwar.broken", "You strike under the white flag! %s will now fight to the last.", "Du schlägst unter der weißen Fahne zu! %s kämpft jetzt bis zum Letzten.");
        text.add("leaguer.kingdomsatwar.done.take", "The gates of %s are open. Not a single sword was drawn.", "Die Tore von %s stehen offen. Kein einziges Schwert wurde gezogen.");
        text.add("leaguer.kingdomsatwar.done.submit", "%1$s submits. They pay %2$s at once and %3$s every day.", "%1$s unterwirft sich. Sie zahlen %2$s sofort und jeden Tag %3$s.");
        text.add("leaguer.kingdomsatwar.done.merciless", "The herald goes back pale. %s will fight to the last.", "Der Herold geht blass zurück. %s kämpft bis zum Letzten.");
        // das Fenster des Herolds
        text.add("gui.kingdomsatwar.terms.title", "Under the White Flag", "Unter der weißen Fahne");
        text.add("gui.kingdomsatwar.terms.from", "Herald from %s", "Herold aus %s");
        text.add("gui.kingdomsatwar.terms.men", "%s men", "%s Mann");
        text.add("gui.kingdomsatwar.terms.speech.castle", "We have eaten the last horse. %s offers you the castle – or gold, if you let us keep it.",
                "Wir haben das letzte Pferd gegessen. %s bietet dir die Burg an – oder Gold, wenn wir sie behalten dürfen.");
        text.add("gui.kingdomsatwar.terms.speech.town", "Nobody gets into %1$s, nobody gets out. Your stores last %2$s more days, we have counted. Pay, and we march home.",
                "Nach %1$s kommt niemand mehr hinein und niemand hinaus. Eure Speicher reichen noch %2$s Tage, wir haben mitgezählt. Zahlt, und wir ziehen ab.");
        text.add("gui.kingdomsatwar.terms.take", "Open the gates", "Die Tore auf");
        text.add("gui.kingdomsatwar.terms.take.desc", "The castle is yours. Ruler and garrison may leave freely.", "Die Burg gehört dir. Herrscher und Besatzung dürfen frei abziehen.");
        text.add("gui.kingdomsatwar.terms.submit", "Submission", "Unterwerfung");
        text.add("gui.kingdomsatwar.terms.submit.desc", "Peace, the ransom at once and %s tribute a day.", "Frieden, das Lösegeld sofort und jeden Tag %s Tribut.");
        text.add("gui.kingdomsatwar.terms.merciless", "No mercy", "Keine Gnade");
        text.add("gui.kingdomsatwar.terms.merciless.desc", "The flag comes down. They fight to the last.", "Die Fahne kommt herunter. Sie kämpfen bis zum Letzten.");
        text.add("gui.kingdomsatwar.terms.pay", "Pay", "Zahlen");
        text.add("gui.kingdomsatwar.terms.pay.desc", "The army breaks camp and leaves your settlement alone.", "Das Heer bricht das Lager ab und lässt deine Siedlung in Ruhe.");
        text.add("gui.kingdomsatwar.terms.defy", "Never", "Niemals");
        text.add("gui.kingdomsatwar.terms.defy.desc", "You hold out. If your stores last longer than theirs, you win.", "Du hältst durch. Reichen deine Vorräte länger als ihre, gewinnst du.");
        // das Heer vor der eigenen Siedlung
        text.add("war.kingdomsatwar.bar.siege", "Besieged by %1$s – day %2$s of %3$s", "Belagert von %1$s – Tag %2$s von %3$s");
        text.add("war.kingdomsatwar.siege.title", "Besieged!", "Belagert!");
        text.add("war.kingdomsatwar.siege.subtitle", "%s want to starve you out", "%s wollen dich aushungern");
        text.add("war.kingdomsatwar.siege.begins", "%1$s are blocking every road to %2$s. They mean to wait %3$s days.", "%1$s sperren alle Wege nach %2$s. Sie wollen %3$s Tage lang warten.");
        text.add("war.kingdomsatwar.siege.hint", "Your people now live on what is in your stores. Burn the supplies in their camp, and they must leave.",
                "Deine Leute leben jetzt von dem, was im Lager liegt. Verbrenne die Vorräte in ihrem Heerlager, dann müssen sie abziehen.");
        text.add("message.kingdomsatwar.map_table.besieged", "An army is blocking every road. Your caravan cannot get through.", "Ein Heer sperrt alle Wege. Deine Karawane kommt nicht durch.");
        text.add("war.kingdomsatwar.siege.day", "Day %1$s of the siege. The stores of %2$s last %3$s more days.", "Tag %1$s der Belagerung. Die Speicher von %2$s reichen noch %3$s Tage.");
        text.add("war.kingdomsatwar.siege.day.hungry", "Day %1$s of the siege. In %2$s people go hungry!", "Tag %1$s der Belagerung. In %2$s wird gehungert!");
        text.add("war.kingdomsatwar.siege.burnt", "A stack of their supplies burns! %s are left.", "Ein Stapel ihrer Vorräte brennt! Noch %s sind übrig.");
        text.add("war.kingdomsatwar.siege.broken", "Their stomachs growl louder than their drums. %s march home.", "Ihre Mägen knurren lauter als ihre Trommeln. %s ziehen ab.");
        text.add("war.kingdomsatwar.siege.gives_up", "%1$s are out of bread. %2$s held out longer!", "%1$s haben kein Brot mehr. %2$s hat länger durchgehalten!");
        text.add("war.kingdomsatwar.siege.storm.hungry", "They know that %s is starving. Now they attack!", "Sie wissen, dass in %s gehungert wird. Jetzt greifen sie an!");
        text.add("war.kingdomsatwar.siege.storm.angry", "They are tired of waiting. They attack %s!", "Sie haben das Warten satt. Sie greifen %s an!");
        text.add("war.kingdomsatwar.siege.herald", "A herald from %s asks to speak with you.", "Ein Herold aus %s will mit dir sprechen.");
        text.add("war.kingdomsatwar.siege.paid", "%1$s take %2$s and march home.", "%1$s nehmen %2$s und ziehen ab.");
        text.add("war.kingdomsatwar.siege.refused", "The herald of %s leaves without a word.", "Der Herold aus %s geht wortlos davon.");
        // Befehle
        text.add("command.kingdomsatwar.leaguer.none", "There is no siege going on. Stand near a foreign castle and use /kaw krieg belagern first.", "Gerade läuft keine Belagerung. Stell dich in die Nähe einer fremden Burg und gib zuerst /kaw krieg belagern ein.");
        text.add("command.kingdomsatwar.leaguer.begin", "The siege of %s has begun.", "Die Belagerung von %s hat begonnen.");
        text.add("command.kingdomsatwar.leaguer.done", "Done.", "Erledigt.");
    }
}
