package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Sternschnuppen und Meteoriten (seit 2.4.2). */
final class MeteorLang {
    private MeteorLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.meteorite", "Meteorite", "Meteorit");
        text.add("block.kingdomsatwar.meteoric_iron_block", "Block of Meteoric Iron", "Meteoreisenblock");
        text.add("item.kingdomsatwar.raw_meteoric_iron", "Raw Meteoric Iron", "Meteoreisenbrocken");
        text.add("item.kingdomsatwar.meteoric_iron_ingot", "Meteoric Iron Ingot", "Meteoreisenbarren");
        text.add("item.kingdomsatwar.meteor_blade", "Meteor Blade", "Meteorklinge");
        text.add("entity.kingdomsatwar.meteorite", "Meteorite", "Meteorit");
        text.add("lore.kingdomsatwar.raw_meteoric_iron.1", "Fell from the sky on a night of shooting stars",
                "Fiel in einer Sternschnuppennacht vom Himmel");
        text.add("lore.kingdomsatwar.meteoric_iron_ingot.1", "Dark iron with a pattern of fine lines", "Dunkles Eisen mit einem Muster feiner Linien");
        text.add("lore.kingdomsatwar.meteor_blade.1", "Strike from a jump and it hits like a meteorite:",
                "Wer aus dem Sprung zuschlägt, schlägt ein wie ein Meteorit:");
        text.add("lore.kingdomsatwar.meteor_blade.2", "a shockwave throws back everything around", "eine Druckwelle wirft alles ringsum zurück");
        text.add("message.kingdomsatwar.meteor.shower", "Shooting stars are streaking across the sky …", "Sternschnuppen ziehen über den Himmel …");
        text.add("message.kingdomsatwar.meteor.impact", "A meteorite has struck – %s.", "Ein Meteorit ist eingeschlagen – %s.");
        text.add("command.kingdomsatwar.meteor.on", "Shooting stars will fall tonight.", "Heute Nacht fallen Sternschnuppen.");
        text.add("command.kingdomsatwar.meteor.off", "The shooting stars you called are gone.", "Die herbeigerufenen Sternschnuppen sind fort.");
        text.add("command.kingdomsatwar.meteor.fall", "A meteorite is falling.", "Ein Meteorit fällt.");
        text.add("command.kingdomsatwar.meteor.none", "There is no free, natural land nearby for a meteorite.",
                "In der Nähe ist kein freies, natürliches Land für einen Meteoriten.");
    }
}
