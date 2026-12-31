package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zum Heerlager (3.0.6): Zelt, Feldküche, Verband, Feldeintopf, Meldungen und das Band am Feldherrentisch. */
final class CampLang {
    private CampLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.tent", "Tent", "Zelt");
        text.add("lore.kingdomsatwar.tent.1", "Sleep in it like in a bed", "Darin schläft man wie im Bett");
        text.add("lore.kingdomsatwar.tent.2", "At night your soldiers rest in it and wake up healed",
                "Nachts rasten deine Soldaten darin und stehen geheilt auf");
        text.add("block.kingdomsatwar.field_kitchen", "Field Kitchen", "Feldküche");
        text.add("lore.kingdomsatwar.field_kitchen.1", "Put food in – ladle stew out with a bowl", "Essen hinein – mit einer Schüssel Eintopf heraus");
        text.add("lore.kingdomsatwar.field_kitchen.2", "Soldiers nearby eat warm and heal twice as fast",
                "Soldaten in der Nähe essen warm und heilen doppelt so schnell");
        text.add("block.kingdomsatwar.war_drum", "War Drum", "Kriegstrommel");
        text.add("lore.kingdomsatwar.war_drum.1", "Beat it: your soldiers nearby take heart", "Schlag sie: Deine Soldaten in der Nähe fassen Mut");
        text.add("lore.kingdomsatwar.war_drum.2", "They hold their ground and run faster for a while", "Sie halten stand und sind eine Weile schneller");
        text.add("item.kingdomsatwar.bandage", "Bandage", "Verband");
        text.add("lore.kingdomsatwar.bandage.1", "Use it on one of your wounded soldiers", "An einem deiner verwundeten Soldaten benutzen");
        text.add("lore.kingdomsatwar.bandage.2", "A field surgeon is trained with it", "Damit bildet man einen Feldscher aus");
        text.add("item.kingdomsatwar.field_stew", "Field Stew", "Feldeintopf");
        text.add("lore.kingdomsatwar.field_stew.1", "Ladled hot from the kettle", "Heiß aus dem Kessel geschöpft");

        text.add("camp.kingdomsatwar.tent.no_rest", "You cannot rest here", "Hier kann man nicht rasten");
        text.add("camp.kingdomsatwar.kitchen.empty", "The kettle is empty – put some food in", "Der Kessel ist leer – gib etwas zu essen hinein");
        text.add("camp.kingdomsatwar.kitchen.full", "The kettle is full", "Der Kessel ist voll");
        text.add("camp.kingdomsatwar.kitchen.stock", "Stew in the kettle: %s meals", "Eintopf im Kessel: %s Mahlzeiten");
        text.add("camp.kingdomsatwar.bandage.unhurt", "%s is not wounded", "%s ist nicht verwundet");

        text.add("gui.kingdomsatwar.recruitment.camp.tents", "Tents: %s – at night your soldiers sleep in them and wake up healed",
                "Zelte: %s – nachts schlafen deine Soldaten darin und stehen geheilt auf");
        text.add("gui.kingdomsatwar.recruitment.camp.kitchen", "Stew in the field kitchens: %s meals – your soldiers eat warm in the morning "
                + "and heal twice as fast that day", "Eintopf in den Feldküchen: %s Mahlzeiten – deine Soldaten essen morgens warm und heilen "
                + "an dem Tag doppelt so schnell");
        text.add("gui.kingdomsatwar.recruitment.camp.surgeon", "Field surgeons: %s – they bandage the wounded, and care at this table costs "
                + "half", "Feldschere: %s – sie verbinden die Verwundeten, und die Pflege an diesem Tisch kostet die Hälfte");
        text.add("gui.kingdomsatwar.recruitment.heal.surgeon", "A field surgeon in the camp: care costs half",
                "Ein Feldscher im Lager: Die Pflege kostet die Hälfte");
    }
}
