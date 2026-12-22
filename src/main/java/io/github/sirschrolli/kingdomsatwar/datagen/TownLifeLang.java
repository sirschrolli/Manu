package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte zum Leben in der Siedlung (seit 1.0 Beta 18): warum jemand nicht arbeitet und was hilft, der Rat des Vogts, Ausbessern und
 * Abreißen, Zuzug, Alarm, Annehmlichkeiten, Küche und Werkzeug.
 */
final class TownLifeLang {
    private TownLifeLang() {}

    static void register(HeroLang.Text t) {
        messages(t);
        benefits(t);
        idle(t);
        advice(t);
        buildings(t);
        window(t);
    }

    private static void messages(HeroLang.Text t) {
        t.add("message.kingdomsatwar.town.building_gone", "Nothing is left of the building “%s” in %s – it no longer belongs to the settlement.",
                "Vom Gebäude „%s“ in %s steht nichts mehr – es gehört nicht länger zur Siedlung.");
        t.add("message.kingdomsatwar.town.torn_down", "%s in %s has been torn down.", "%s in %s ist abgerissen.");
        t.add("message.kingdomsatwar.town.repaired", "%s in %s is in good order again.", "%s in %s ist wieder ganz.");
        t.add("message.kingdomsatwar.town.alarm", "⚔ Alarm in %1$s! %2$s is attacking %3$s – %4$s blocks from the banner, to the %5$s.",
                "⚔ Alarm in %1$s! %2$s greift %3$s an – %4$s Blöcke vom Banner, Richtung %5$s.");
        t.add("message.kingdomsatwar.town.settled", "%1$s has moved to %2$s and found work here: %3$s.",
                "%1$s ist nach %2$s gezogen und hat hier Arbeit gefunden: %3$s.");
        String[] en = {"east", "south-east", "south", "south-west", "west", "north-west", "north", "north-east"};
        String[] de = {"Osten", "Südosten", "Süden", "Südwesten", "Westen", "Nordwesten", "Norden", "Nordosten"};
        String[] enShort = {"E", "SE", "S", "SW", "W", "NW", "N", "NE"};
        String[] deShort = {"O", "SO", "S", "SW", "W", "NW", "N", "NO"};
        for (int i = 0; i < en.length; i++) {
            t.add("gui.kingdomsatwar.town.direction." + i, en[i], de[i]);
            t.add("gui.kingdomsatwar.town.direction.short." + i, enShort[i], deShort[i]);
        }
    }

    /** Was die ganze Siedlung von einem Beruf hat (beim Anheuern). */
    private static void benefits(HeroLang.Text t) {
        t.add("profession.kingdomsatwar.builder.benefit", "Also repairs damaged buildings and tears down old ones.",
                "Bessert auch beschädigte Gebäude aus und reißt alte ab.");
        t.add("profession.kingdomsatwar.farmer.benefit", "Feeds the settlement. If food runs short, he brings his harvest to the storage at once.",
                "Ernährt die Siedlung. Wird das Essen knapp, bringt er die Ernte sofort ins Lager.");
        t.add("profession.kingdomsatwar.lumberjack.benefit", "If a building site lacks wood, he brings it to the storage at once.",
                "Fehlt einer Baustelle Holz, bringt er es sofort ins Lager.");
        t.add("profession.kingdomsatwar.miner.benefit", "If a building site lacks stone or metal, he looks for it and brings it at once.",
                "Fehlt einer Baustelle Stein oder Metall, sucht er danach und bringt es sofort.");
        t.add("profession.kingdomsatwar.smith.benefit",
                "Makes good tools from iron in the storage every morning – everyone works a fifth faster. Smelts raw ore in the storage with coal.",
                "Macht jeden Morgen aus Eisen im Lager gutes Werkzeug – alle arbeiten um ein Fünftel schneller. Schmilzt rohes Erz im Lager mit Kohle.");
        t.add("profession.kingdomsatwar.merchant.benefit", "Pays 2 bronze in market fees into the treasury every day.",
                "Zahlt jeden Tag 2 Bronze Standgeld in die Stadtkasse.");
        t.add("profession.kingdomsatwar.innkeeper.benefit", "Cooks for everyone: the food lasts half as long again. Lifts the mood.",
                "Kocht für alle: Das Essen reicht um die Hälfte länger. Hebt die Stimmung.");
        t.add("profession.kingdomsatwar.cartographer.benefit", "His maps lead more strangers here who settle down.",
                "Seine Karten führen mehr Fremde her, die sich hier niederlassen.");
        t.add("gui.kingdomsatwar.town.build.mood", "Lifts the mood of the citizens every day", "Hebt jeden Tag die Stimmung der Bürger");
        t.add("gui.kingdomsatwar.town.build.mood.innkeeper", "With an innkeeper it lifts the mood every day", "Mit einem Wirt hebt sie jeden Tag die Stimmung");
        t.add("gui.kingdomsatwar.town.reign.mood.hint.reason", "%s: %s", "%s: %s");
    }

    /** Warum jemand nicht arbeitet – und was hilft. */
    private static void idle(HeroLang.Text t) {
        t.add("gui.kingdomsatwar.town.state.7", "waiting", "wartet");
        t.add("gui.kingdomsatwar.town.state.8", "off work", "hat frei");
        t.add("gui.kingdomsatwar.town.state.9", "in safety", "in Sicherheit");
        t.add("citizen.kingdomsatwar.idle.none", "busy", "beschäftigt");
        t.add("citizen.kingdomsatwar.idle.off", "done for today", "hat Feierabend");
        t.add("citizen.kingdomsatwar.idle.alarm", "takes shelter – there is an alarm!", "bringt sich in Sicherheit – es ist Alarm!");
        t.add("citizen.kingdomsatwar.idle.hungry", "hungry – the storage is empty", "hungrig – das Lager ist leer");
        t.add("citizen.kingdomsatwar.idle.no_workplace", "has no workplace", "hat keinen Arbeitsplatz");
        t.add("citizen.kingdomsatwar.idle.no_project", "has nothing to build", "hat nichts zu bauen");
        t.add("citizen.kingdomsatwar.idle.material", "waits for building materials", "wartet auf Baustoffe");
        t.add("citizen.kingdomsatwar.idle.no_tree", "finds no tree nearby and grows new ones", "findet keinen Baum in der Nähe und zieht neue hoch");
        t.add("citizen.kingdomsatwar.idle.full", "chest and storage are full", "Truhe und Lager sind voll");
        t.add("citizen.kingdomsatwar.idle.off.help", "Builders work until evening, everyone else until the afternoon.",
                "Baumeister arbeiten bis zum Abend, alle anderen bis zum Nachmittag.");
        t.add("citizen.kingdomsatwar.idle.alarm.help", "Defeat the attackers – then everyone goes back to work.",
                "Besiege die Angreifer – dann gehen alle wieder an die Arbeit.");
        t.add("citizen.kingdomsatwar.idle.hungry.help", "Put food into the storage – or build a field and hire a farmer.",
                "Leg Essen ins Lager – oder bau ein Feld und heuere einen Bauern an.");
        t.add("citizen.kingdomsatwar.idle.no_workplace.help", "Build: %s", "Bau das Gebäude „%s“.");
        t.add("citizen.kingdomsatwar.idle.no_project.help", "Take a blueprint under “Build” and use it on the ground.",
                "Nimm unter „Bauen“ einen Bauplan und setz ihn auf den Boden.");
        t.add("citizen.kingdomsatwar.idle.material.help", "Put what is missing into the storage – the building site in the overview shows it.",
                "Leg ins Lager, was fehlt – die Baustelle in der Übersicht zeigt es.");
        t.add("citizen.kingdomsatwar.idle.no_tree.help", "Plant a few trees around the hut – or give the lumberjack some time.",
                "Pflanz ein paar Bäume rund um die Hütte – oder lass dem Holzfäller etwas Zeit.");
        t.add("citizen.kingdomsatwar.idle.full.help", "Empty the chest at the workplace or build another storehouse.",
                "Leer die Truhe am Arbeitsplatz oder bau noch ein Lagerhaus.");
    }

    /** Was der Siedlung am meisten fehlt (unter der Übersicht). */
    private static void advice(HeroLang.Text t) {
        t.add("gui.kingdomsatwar.town.advice", "What helps now", "Was jetzt hilft");
        t.add("gui.kingdomsatwar.town.advice.more", "%s more hints – hover to read them", "%s weitere Hinweise – fahr darüber");
        t.add("advice.kingdomsatwar.alarm", "Alarm! The citizens stay at home until the attackers are gone.",
                "Alarm! Die Bürger bleiben daheim, bis die Angreifer fort sind.");
        t.add("advice.kingdomsatwar.uprising", "Uprising! Defeat the rebels or remit all taxes under “Rule”.",
                "Aufstand! Besiege die Aufständischen oder erlass unter „Herrschaft“ alle Steuern.");
        t.add("advice.kingdomsatwar.no_builder", "Hire a builder – without one nothing gets built.",
                "Heuere einen Baumeister an – ohne ihn wird nichts gebaut.");
        t.add("advice.kingdomsatwar.no_storage", "Put a chest next to the banner (at most %s blocks away): food and building materials go in there.",
                "Stell eine Truhe neben das Banner (höchstens %s Blöcke entfernt): Dort hinein kommen Essen und Baustoffe.");
        t.add("advice.kingdomsatwar.hungry", "%1$s hungry! Put food into the storage.", "%1$s hungern! Leg Essen ins Lager.");
        t.add("advice.kingdomsatwar.hungry_no_farmer", "%1$s hungry! Put food into the storage, build “%2$s” and hire: %3$s.",
                "%1$s hungern! Leg Essen ins Lager, bau „%2$s“ und heuere an: %3$s.");
        t.add("advice.kingdomsatwar.food_low", "The food lasts less than two days: put some into the storage or build another “%1$s”.",
                "Das Essen reicht keine zwei Tage: Leg welches ins Lager oder bau noch ein Gebäude „%1$s“.");
        t.add("advice.kingdomsatwar.food_low_no_farmer", "The food lasts less than two days: build “%1$s” and hire: %2$s.",
                "Das Essen reicht keine zwei Tage: Bau „%1$s“ und heuere an: %2$s.");
        t.add("advice.kingdomsatwar.waiting", "“%1$s” waits for %2$s – put it into the storage.", "„%1$s“ wartet auf %2$s – leg es ins Lager.");
        t.add("advice.kingdomsatwar.waiting_helper", "“%1$s” waits for %2$s – put it into the storage or hire: %3$s.",
                "„%1$s“ wartet auf %2$s – leg es ins Lager oder heuere an: %3$s.");
        t.add("advice.kingdomsatwar.full", "The storage is full: take something out or build another “%s”.",
                "Das Lager ist voll: Nimm etwas heraus oder bau noch ein Gebäude „%s“.");
        t.add("advice.kingdomsatwar.homeless_one", "One citizen has no bed: build “%2$s”.", "Ein Bürger hat kein Bett: Bau „%2$s“.");
        t.add("advice.kingdomsatwar.homeless", "%1$s citizens have no bed: build “%2$s”.", "%1$s Bürger haben kein Bett: Bau „%2$s“.");
        t.add("advice.kingdomsatwar.no_workplace", "%1$s (%2$s) has no workplace: build “%3$s”.", "%1$s (%2$s) hat keinen Arbeitsplatz: Bau „%3$s“.");
        t.add("advice.kingdomsatwar.damaged", "“%1$s” is damaged (%2$s blocks are missing): have it repaired under “Build”, page “Buildings”.",
                "„%1$s“ ist beschädigt (%2$s Blöcke fehlen): Lass es unter „Bauen“ auf der Seite „Gebäude“ ausbessern.");
        t.add("advice.kingdomsatwar.no_tree", "The lumberjack finds no tree nearby. He is growing new ones – plant some too.",
                "Der Holzfäller findet keinen Baum in der Nähe. Er zieht neue hoch – pflanz auch welche.");
        t.add("advice.kingdomsatwar.glum", "The mood is bad and work goes slowly: lower the taxes, build a well and a garden or hire an innkeeper.",
                "Die Stimmung ist schlecht, und die Arbeit geht langsam: Senk die Steuern, bau Brunnen und Garten oder heuere einen Wirt an.");
        t.add("advice.kingdomsatwar.vacancy", "There is room for one more in “%1$s”: hire: %2$s.", "In „%1$s“ ist noch Platz: Heuere an: %2$s.");
        t.add("advice.kingdomsatwar.next_build", "Useful next: build “%s”.", "Als Nächstes nützlich: Bau „%s“.");
        t.add("advice.kingdomsatwar.next_homes", "%1$s more residents and this is a %2$s: build “%3$s” for them.",
                "Noch %1$s Bewohner bis zur Stufe „%2$s“: Bau „%3$s“ für sie.");
        t.add("advice.kingdomsatwar.next_hire", "%1$s more residents and this is a %2$s: there are free beds – hire someone.",
                "Noch %1$s Bewohner bis zur Stufe „%2$s“: Es sind Betten frei – heuere jemanden an.");
        t.add("advice.kingdomsatwar.all_well", "All is well.", "Alles steht gut.");
    }

    /** Ausbessern und Abreißen. */
    private static void buildings(HeroLang.Text t) {
        t.add("gui.kingdomsatwar.town.upkeep.repair", "Will be repaired: %s", "Wird ausgebessert: %s");
        t.add("gui.kingdomsatwar.town.upkeep.demolish", "Will be torn down: %s", "Wird abgerissen: %s");
        t.add("gui.kingdomsatwar.town.upkeep.released", "%s no longer belongs to the settlement", "%s gehört nicht mehr zur Siedlung");
        t.add("gui.kingdomsatwar.town.upkeep.whole", "Nothing is missing here: %s", "Hier fehlt nichts: %s");
        t.add("gui.kingdomsatwar.town.upkeep.busy", "Work is already going on there", "Daran wird schon gearbeitet");
        t.add("gui.kingdomsatwar.town.upkeep.limit", "At most three building sites at once", "Höchstens drei Baustellen gleichzeitig");
        t.add("gui.kingdomsatwar.town.upkeep.too_large", "Too big to repair: %s", "Zu groß zum Ausbessern: %s");
        t.add("gui.kingdomsatwar.town.upkeep.far", "Too far away – go there first: %s", "Zu weit weg – geh erst in die Nähe: %s");
        t.add("gui.kingdomsatwar.town.upkeep.unknown", "This building no longer exists", "Dieses Gebäude gibt es nicht mehr");

        t.add("gui.kingdomsatwar.town.notice.clearing", "Given up: %s – your builder clears it away", "Aufgegeben: %s – dein Baumeister räumt es weg");
        t.add("gui.kingdomsatwar.town.notice.preferred", "This one comes first now: %s", "Kommt jetzt zuerst dran: %s");
        t.add("gui.kingdomsatwar.town.notice.settlers_on", "Strangers may move in again", "Fremde dürfen wieder zuziehen");
        t.add("gui.kingdomsatwar.town.notice.settlers_off", "Nobody moves in uninvited any more", "Ungebeten zieht niemand mehr zu");

        t.add("gui.kingdomsatwar.town.kind.repair", "Repair: %s", "Ausbessern: %s");
        t.add("gui.kingdomsatwar.town.kind.demolish", "Tear down: %s", "Abreißen: %s");
        t.add("gui.kingdomsatwar.town.kind.clear", "Clear away: %s", "Wegräumen: %s");
        t.add("gui.kingdomsatwar.town.kind.repair.hint", "The builder only replaces what is missing. What you have added stays.",
                "Der Baumeister ersetzt nur, was fehlt. Was du dazugestellt hast, bleibt.");
        t.add("gui.kingdomsatwar.town.kind.demolish.hint",
                "The builder takes it down from top to bottom. Half of the building materials and everything from its chests go to the storage.",
                "Der Baumeister trägt es von oben nach unten ab. Die Hälfte der Baustoffe und alles aus den Truhen kommt ins Lager.");
        t.add("gui.kingdomsatwar.town.prefer", "Finish this one first", "Diese zuerst fertig machen");
        t.add("gui.kingdomsatwar.town.prefer.hint", "The builders always finish one site before they start the next.",
                "Die Baumeister machen immer erst eine Baustelle fertig, dann die nächste.");
        t.add("gui.kingdomsatwar.town.cancel.clears", "What is already standing gets cleared away; half of the materials go back to the storage.",
                "Was schon steht, wird weggeräumt; die Hälfte der Baustoffe kommt ins Lager zurück.");
        t.add("gui.kingdomsatwar.town.cancel.repair", "Stop repairing", "Ausbessern abbrechen");
        t.add("gui.kingdomsatwar.town.cancel.demolish", "Stop tearing it down", "Abriss abbrechen");
        t.add("gui.kingdomsatwar.town.cancel.demolish.hint", "What still stands belongs to the settlement again and can be repaired.",
                "Was noch steht, gehört wieder zur Siedlung und lässt sich ausbessern.");
        t.add("gui.kingdomsatwar.town.cancel.clear", "Leave it as it is", "Stehen lassen, wie es ist");

        t.add("gui.kingdomsatwar.town.build.page.buildings", "Buildings", "Gebäude");
        t.add("gui.kingdomsatwar.town.buildings.place", "Where", "Wo");
        t.add("gui.kingdomsatwar.town.buildings.used", "Used", "Belegt");
        t.add("gui.kingdomsatwar.town.buildings.state", "Condition", "Zustand");
        t.add("gui.kingdomsatwar.town.buildings.empty", "Nothing has been built here yet.", "Hier ist noch nichts gebaut.");
        t.add("gui.kingdomsatwar.town.buildings.at_banner", "at the banner", "am Banner");
        t.add("gui.kingdomsatwar.town.buildings.whole", "good", "gut");
        t.add("gui.kingdomsatwar.town.buildings.missing", "−%s blocks", "−%s Blöcke");
        t.add("gui.kingdomsatwar.town.buildings.unknown", "far away", "weit weg");
        t.add("gui.kingdomsatwar.town.buildings.busy", "site", "Baustelle");
        t.add("gui.kingdomsatwar.town.buildings.distance", "%s blocks from the banner, to the %s", "%s Blöcke vom Banner, Richtung %s");
        t.add("gui.kingdomsatwar.town.buildings.sleepers", "Beds: %s of %s taken", "Betten: %s von %s belegt");
        t.add("gui.kingdomsatwar.town.buildings.workers", "Workplaces: %s of %s taken", "Arbeitsplätze: %s von %s besetzt");
        t.add("gui.kingdomsatwar.town.buildings.damage", "%s of %s blocks are missing", "%s von %s Blöcken fehlen");
        t.add("gui.kingdomsatwar.town.buildings.repair", "Have it repaired", "Ausbessern lassen");
        t.add("gui.kingdomsatwar.town.buildings.repair.cost", "Costs no coins, only the missing building materials from the storage.",
                "Kostet keine Münzen, nur die fehlenden Baustoffe aus dem Lager.");
        t.add("gui.kingdomsatwar.town.buildings.demolish", "Tear it down", "Abreißen lassen");
        t.add("gui.kingdomsatwar.town.buildings.demolish.confirm", "Click again: tear down %s", "Noch einmal klicken: %s abreißen");
        t.add("gui.kingdomsatwar.town.buildings.demolish.people", "Whoever lives or works here has to find a new place.",
                "Wer hier wohnt oder arbeitet, muss sich etwas Neues suchen.");
        t.add("gui.kingdomsatwar.town.buildings.release", "Too big to tear down: it would just no longer belong to the settlement.",
                "Zu groß zum Abreißen: Es gehört dann nur nicht mehr zur Siedlung.");
    }

    /** Übersicht: Stufe, Zuzug, Küche, Werkzeug, Stimmung. */
    private static void window(HeroLang.Text t) {
        t.add("gui.kingdomsatwar.town.tier.next", "With %s residents this becomes a %s:", "Mit %s Bewohnern wird daraus die Stufe „%s“:");
        t.add("gui.kingdomsatwar.town.tier.next.radius", "The settlement reaches %s blocks around the banner", "Die Siedlung reicht %s Blöcke um das Banner");
        t.add("gui.kingdomsatwar.town.tier.next.builder", "Room for a second builder", "Ein zweiter Baumeister darf kommen");
        t.add("gui.kingdomsatwar.town.tier.next.builds", "New buildings: %s", "Neue Bauten: %s");
        t.add("gui.kingdomsatwar.town.tier.next.how", "Residents need a bed and a workplace: build houses and workshops, then hire.",
                "Bewohner brauchen Bett und Arbeit: Bau Häuser und Werkstätten, dann heuere an.");

        t.add("gui.kingdomsatwar.town.settlers.open", "Newcomers: %s %% a day", "Zuzug: %s %% am Tag");
        t.add("gui.kingdomsatwar.town.settlers.closed", "Newcomers: not wanted", "Zuzug: unerwünscht");
        t.add("gui.kingdomsatwar.town.settlers.trouble", "Newcomers: none, it's too dangerous", "Zuzug: keiner, zu gefährlich");
        t.add("gui.kingdomsatwar.town.settlers.no_bed", "Newcomers: no free house", "Zuzug: kein freies Haus");
        t.add("gui.kingdomsatwar.town.settlers.no_work", "Newcomers: no free work", "Zuzug: keine freie Arbeit");
        t.add("gui.kingdomsatwar.town.settlers.no_food", "Newcomers: too little food", "Zuzug: zu wenig Essen");
        t.add("gui.kingdomsatwar.town.settlers.bad_mood", "Newcomers: mood too low", "Zuzug: Stimmung zu schlecht");
        t.add("gui.kingdomsatwar.town.settlers.title", "Newcomers", "Zuzug");
        t.add("gui.kingdomsatwar.town.settlers.hint",
                "Every morning somebody may move in on their own, free of charge. They need a free bed in a house, a free workplace, "
                        + "food for two days and a decent mood. The better the mood, the likelier; an inn and a cartographer bring more travellers.",
                "Jeden Morgen kann von selbst jemand zuziehen, ganz umsonst. Dafür braucht es ein freies Bett in einem Haus, freie Arbeit, "
                        + "Essen für zwei Tage und gute Stimmung. Je besser die Stimmung, desto eher; Herberge und Kartograf locken mehr Reisende an.");
        t.add("gui.kingdomsatwar.town.settlers.stop", "Click: let nobody in uninvited", "Klicken: niemanden ungebeten aufnehmen");
        t.add("gui.kingdomsatwar.town.settlers.allow", "Click: welcome strangers", "Klicken: Fremde willkommen heißen");

        t.add("gui.kingdomsatwar.town.food.cook", "Your innkeeper cooks for everyone: the food lasts half as long again.",
                "Dein Wirt kocht für alle: Das Essen reicht um die Hälfte länger.");
        t.add("gui.kingdomsatwar.town.food.no_cook", "An innkeeper in a tavern would cook for everyone – the food would last half as long again.",
                "Ein Wirt in einer Taverne würde für alle kochen – das Essen reichte um die Hälfte länger.");
        t.add("gui.kingdomsatwar.town.food.garrison", "Soldiers who stand guard here eat from the storage too.",
                "Soldaten, die hier Wache stehen, essen mit.");
        t.add("gui.kingdomsatwar.town.tools", "The smith has made good tools: today everyone works a fifth faster.",
                "Der Schmied hat gutes Werkzeug gemacht: Heute arbeiten alle um ein Fünftel schneller.");
        t.add("gui.kingdomsatwar.town.no_tools",
                "A smith makes good tools every morning if there is iron in the storage – then everyone works a fifth faster.",
                "Ein Schmied macht jeden Morgen gutes Werkzeug, wenn Eisen im Lager liegt – dann arbeiten alle um ein Fünftel schneller.");

        // was die Bürger freut und ärgert (Stimmung im Reiter „Herrschaft“)
        t.add("reign.kingdomsatwar.reason.well", "A well", "Ein Brunnen");
        t.add("reign.kingdomsatwar.reason.garden", "A garden", "Ein Garten");
        t.add("reign.kingdomsatwar.reason.tavern", "An innkeeper in the tavern", "Ein Wirt in der Taverne");
        t.add("reign.kingdomsatwar.reason.homeless", "Citizens without a bed", "Bürger ohne Bett");
        t.add("reign.kingdomsatwar.reason.damage", "Damaged buildings", "Beschädigte Gebäude");
        t.add("reign.kingdomsatwar.reason.grief", "Grief for the dead", "Trauer um die Toten");
        t.add("reign.kingdomsatwar.market_fee", "Market fees: %s", "Standgeld vom Markt: %s");
    }
}
