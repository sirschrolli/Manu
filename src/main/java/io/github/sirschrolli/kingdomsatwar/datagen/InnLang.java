package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Herberge (3.2.6): Gästebuch, Zimmerschlüssel, ausgeruht – und seit 3.2.12 die Reisenden, ihre Neuigkeiten und das Anheuern. */
final class InnLang {
    private InnLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.inn_register", "Inn Register", "Gästebuch");
        text.add("lore.kingdomsatwar.inn_register.1", "Rent a room for the night here", "Hier mietest du ein Zimmer für die Nacht");
        text.add("lore.kingdomsatwar.inn_register.2", "The beds nearby are its guest beds", "Die Betten ringsum sind seine Gästebetten");
        text.add("item.kingdomsatwar.room_key", "Room Key", "Zimmerschlüssel");
        text.add("item.kingdomsatwar.room_key.number", "Room %s", "Zimmer %s");
        text.add("item.kingdomsatwar.room_key.until", "Valid until the morning", "Gilt bis zum Morgen");
        text.add("effect.kingdomsatwar.well_rested", "Well Rested", "Ausgeruht");
        text.add("effect.kingdomsatwar.well_rested.description", "A night at the inn: you heal faster and gain a quarter more experience.",
                "Eine Nacht in der Herberge: Du heilst schneller und bekommst ein Viertel mehr Erfahrung.");

        text.add("inn.kingdomsatwar.rented", "Room %s is yours for the night (%s). Sleep well!",
                "Zimmer %s gehört dir für die Nacht (%s). Schlaf gut!");
        text.add("inn.kingdomsatwar.your_room", "Your room is number %s – the green sparks show your bed.",
                "Dein Zimmer ist Nummer %s – die grünen Funken zeigen dein Bett.");
        text.add("inn.kingdomsatwar.no_beds", "No beds belong to this register.", "Zu diesem Gästebuch gehören keine Betten.");
        text.add("inn.kingdomsatwar.full", "All rooms are taken – come back tomorrow.", "Alle Zimmer sind belegt – versuch es morgen wieder.");
        text.add("inn.kingdomsatwar.price", "A room for the night costs %s.", "Ein Zimmer für die Nacht kostet %s.");
        text.add("inn.kingdomsatwar.guest_bed", "This bed belongs to the inn – rent a room at the register.",
                "Dieses Bett gehört der Herberge – miete ein Zimmer am Gästebuch.");
        text.add("inn.kingdomsatwar.not_your_bed", "That is not your room.", "Das ist nicht dein Zimmer.");
        text.add("inn.kingdomsatwar.rested", "You wake up well rested: for a day you heal faster and gain a quarter more experience.",
                "Du wachst ausgeruht auf: Einen Tag lang heilst du schneller und bekommst ein Viertel mehr Erfahrung.");
        text.add("inn.kingdomsatwar.key_returned", "You hand back the room key.", "Du gibst den Zimmerschlüssel ab.");

        // die Reisenden (seit 3.2.12 im Spiel): Art, Art mit Namen („Pilger Konrad“), das Spawn-Ei
        String e = "entity.kingdomsatwar.traveler";
        text.add(e, "Traveler", "Reisender");
        traveler(text, "pilgrim", "Pilgrim", "Pilger", "Pilgerin");
        traveler(text, "merchant", "Merchant", "Kaufmann", "Kauffrau");
        traveler(text, "mercenary", "Mercenary", "Söldner", "Söldnerin");
        text.add("item.kingdomsatwar.traveler_spawn_egg", "Traveler Spawn Egg", "Reisenden-Spawn-Ei");

        String n = "traveler.kingdomsatwar.news.";
        text.add(n + "far_from_home", "I have been on the road for weeks – I know nothing of these parts.",
                "Ich bin seit Wochen unterwegs – von dieser Gegend weiß ich nichts.");
        // (Orte und Reiche heißen ohne Artikel – „Stille Kathedrale“, „Königreich Eisenmark“ –, darum stehen sie hier wie eine Überschrift)
        text.add(n + "pilgrim.1", "On my way here I passed a place worth seeing: %1$s – about %3$s blocks to the %2$s.",
                "Auf dem Weg hierher kam ich an einem Ort vorbei, den man gesehen haben muss: %1$s – etwa %3$s Blöcke im %2$s.");
        text.add(n + "pilgrim.2", "A place for prayer: %1$s – about %3$s blocks to the %2$s. I have been there.",
                "Ein Ort zum Beten: %1$s – etwa %3$s Blöcke im %2$s. Ich war dort.");
        text.add(n + "pilgrim.3", "Seeking adventure? %1$s – about %3$s blocks to the %2$s. Go carefully.",
                "Suchst du Abenteuer? %1$s – etwa %3$s Blöcke im %2$s. Geh mit Bedacht.");
        text.add(n + "pilgrim.none", "I have heard of no holy places nearby.", "Von heiligen Stätten in der Nähe habe ich nichts gehört.");
        text.add(n + "merchant.none", "Business is quiet – no news from the realms.", "Die Geschäfte sind ruhig – aus den Reichen gibt es nichts Neues.");
        text.add(n + "merchant.conquered", "Conquered: %1$s! Its castle lies about %3$s blocks to the %2$s.",
                "Erobert: %1$s! Die Burg liegt etwa %3$s Blöcke im %2$s.");
        text.add(n + "merchant.war", "War with %1$s! Its castle lies about %3$s blocks to the %2$s – I would not trade there now.",
                "Krieg mit %1$s! Die Burg liegt etwa %3$s Blöcke im %2$s – dort würde ich jetzt nicht handeln.");
        text.add(n + "merchant.lord_fallen", "%1$s is in mourning – its ruler has fallen! The castle lies about %3$s blocks to the %2$s.",
                "%1$s trägt Trauer – der Herrscher ist gefallen! Die Burg liegt etwa %3$s Blöcke im %2$s.");
        text.add(n + "merchant.tribute", "%1$s pays you tribute, they grumble in its market – about %3$s blocks to the %2$s.",
                "%1$s zahlt dir Tribut, murrt man auf seinem Markt – etwa %3$s Blöcke im %2$s.");
        text.add(n + "merchant.alliance", "%1$s stands by you – your alliance holds; about %3$s blocks to the %2$s they speak well of you.",
                "%1$s hält zu dir – das Bündnis steht; etwa %3$s Blöcke im %2$s spricht man gut von dir.");
        text.add(n + "merchant.trade", "%1$s likes trading with you – since your pact the roads are full of wagons, about %3$s blocks to the %2$s.",
                "%1$s handelt gern mit dir – seit dem Vertrag sind die Straßen voller Wagen, etwa %3$s Blöcke im %2$s.");
        text.add(n + "merchant.traits", "%1$s, about %3$s blocks to the %2$s – strength: %4$s, weakness: %5$s.",
                "%1$s, etwa %3$s Blöcke im %2$s – Stärke: %4$s, Schwäche: %5$s.");
        text.add(n + "merchant.ruler", "%2$s, about %4$s blocks to the %3$s: %1$s rules there – strength: %5$s.",
                "%2$s, etwa %4$s Blöcke im %3$s: Dort herrscht %1$s – Stärke: %5$s.");
        text.add(n + "mercenary.wanted", "%1$s is wanted – %2$s on his head. His band camps about %4$s blocks to the %3$s.",
                "%1$s wird gesucht – %2$s auf seinen Kopf. Seine Bande lagert etwa %4$s Blöcke im %3$s.");
        text.add(n + "mercenary.raeuberlager", "There is a robbers' camp about %2$s blocks to the %1$s. Watch your purse.",
                "Etwa %2$s Blöcke im %1$s liegt ein Räuberlager. Pass auf deinen Beutel auf.");
        text.add(n + "mercenary.raubritterburg", "A robber knight sits in his castle about %2$s blocks to the %1$s.",
                "Etwa %2$s Blöcke im %1$s sitzt ein Raubritter auf seiner Burg.");
        text.add(n + "mercenary.none", "No bandits about, as far as I know.", "Von Banditen weiß ich hier nichts.");
        text.add("traveler.kingdomsatwar.place.gang", "the camp of %s", "das Lager von %s");
        text.add("item.kingdomsatwar.map.rumor", "Map: %s", "Karte: %s");
        String h = "traveler.kingdomsatwar.hire.";
        text.add(h + "offer", "Hire for a day", "Für einen Tag anheuern");
        text.add(h + "lore.1", "Fights at your side until tomorrow", "Kämpft bis morgen an deiner Seite");
        text.add(h + "lore.2", "Follows you wherever you go", "Folgt dir, wohin du gehst");
        text.add(h + "not_for_hire", "I am no sellsword.", "Ich bin kein Söldner.");
        text.add(h + "already_yours", "I am already in your service.", "Ich stehe doch schon in deinem Dienst.");
        text.add(h + "taken", "Someone else has already hired me.", "Mich hat schon ein anderer angeheuert.");
        text.add(h + "hired", "For a day, my sword is yours.", "Einen Tag lang gehört mein Schwert dir.");
        text.add(h + "farewell", "The day is over – I go my own way again.", "Der Tag ist um – ich gehe wieder meiner Wege.");
        text.add(h + "fallen", "%s has fallen.", "%s ist gefallen.");
        text.add("traveler.kingdomsatwar.asleep", "%s is asleep.", "%s schläft.");
    }

    /** Eine Art der Reisenden: Name (männlich, weiblich) und mit Namen dahinter. */
    private static void traveler(HeroLang.Text text, String kind, String en, String de, String deFemale) {
        String key = "entity.kingdomsatwar.traveler." + kind;
        text.add(key, en, de);
        text.add(key + ".female", en, deFemale);
        text.add(key + ".titled", en + " %s", de + " %s");
        text.add(key + ".titled_female", en + " %s", deFemale + " %s");
    }
}
