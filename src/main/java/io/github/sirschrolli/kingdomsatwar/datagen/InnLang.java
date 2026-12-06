package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Herberge (3.2.6): Gästebuch, Zimmerschlüssel, ausgeruht. */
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
    }
}
