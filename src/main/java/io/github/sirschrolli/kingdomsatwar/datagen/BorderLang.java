package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zu Land und Grenzen (3.0.1): Grenzsteine, Grenzfrevel, das eigene Land, Wachen und Wachtürme. */
final class BorderLang {
    private BorderLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.border_stone", "Border Stone", "Grenzstein");
        text.add("lore.kingdomsatwar.border_stone.1", "Stakes out the land of your settlement", "Steckt das Land deiner Siedlung ab");
        text.add("lore.kingdomsatwar.border_stone.2", "Three stones make a border", "Drei Steine ziehen eine Grenze");

        // der Grenzstein
        text.add("border.kingdomsatwar.describe", "Border stone – %s · %s", "Grenzstein – %s · %s");
        text.add("border.kingdomsatwar.side", "%s: %s", "%s: %s");
        text.add("border.kingdomsatwar.unknown", "unknown land", "unbekanntes Land");
        text.add("border.kingdomsatwar.blank", "A border stone without arms", "Ein Grenzstein ohne Wappen");
        text.add("border.kingdomsatwar.town", "Land of %s (%s)", "Land von %s (%s)");
        text.add("border.kingdomsatwar.and", "%s and %s", "%s und %s");
        text.add("border.kingdomsatwar.warning", "Border desecration! Whoever breaks this stone is at war with %s.",
                "Grenzfrevel! Wer diesen Stein bricht, hat Krieg mit %s.");
        text.add("border.kingdomsatwar.desecrated", "Border desecration! %s is now at war with you.", "Grenzfrevel! %s liegt nun mit dir im Krieg.");

        // das eigene Land
        text.add("border.kingdomsatwar.placed_more", "Border stone %s set – %s more, and your land is staked out.",
                "Grenzstein %s gesetzt – noch %s, dann ist dein Land abgesteckt.");
        text.add("border.kingdomsatwar.placed", "Border stone %s of %s – your land: about %s morgen", "Grenzstein %s von %s – dein Land: etwa %s Morgen");
        text.add("border.kingdomsatwar.land_title", "Land staked out", "Land abgesteckt");
        text.add("border.kingdomsatwar.land_subtitle", "%s · about %s morgen", "%s · etwa %s Morgen");
        text.add("border.kingdomsatwar.no_town", "Only the lord of a settlement can stake out land – raise a town banner first.",
                "Land abstecken kann nur, wer eine Siedlung regiert – stelle zuerst ein Stadtbanner auf.");
        text.add("border.kingdomsatwar.other_world", "Your land lies around %s – not here.", "Dein Land liegt um %s – nicht hier.");
        text.add("border.kingdomsatwar.too_far", "Too far: your border stones stand at most %s blocks from the banner of %s (farther as it grows).",
                "Zu weit: Deine Grenzsteine stehen höchstens %s Blöcke vom Banner von %s (je größer die Siedlung, desto weiter).");
        text.add("border.kingdomsatwar.too_many", "Your land already has %s border stones – take one away first.",
                "Dein Land hat schon %s Grenzsteine – nimm erst einen fort.");
        text.add("border.kingdomsatwar.foreign_town", "This is the land of %s (%s).", "Hier ist das Land von %s (%s).");
        text.add("border.kingdomsatwar.castle", "Too close to the castle – here %s rules.", "Zu nah an der Burg – hier gebietet %s.");
        text.add("border.kingdomsatwar.conquered_by_other", "Someone else has conquered %s – this land is not yours.",
                "%s hat ein anderer erobert – dieses Land ist nicht deins.");
        text.add("border.kingdomsatwar.seize_warning",
                "This land belongs to %s. Staking it out means seizing it – and war. Set the stone again to do it.",
                "Dieses Land gehört zu %s. Steckst du es ab, ist das Landnahme – und Krieg. Setze den Stein noch einmal, um es zu tun.");
        text.add("border.kingdomsatwar.seized", "Land seized! %s is now at war with you.", "Landnahme! %s liegt nun mit dir im Krieg.");
        text.add("border.kingdomsatwar.lost", "A border stone of %s is gone (%s left).", "Ein Grenzstein von %s ist fort (noch %s).");
        text.add("border.kingdomsatwar.lost_land", "A border stone of %s is gone – with %s left, only the settlement itself is your land.",
                "Ein Grenzstein von %s ist fort – mit %s Steinen ist nur die Siedlung selbst dein Land.");
        text.add("border.kingdomsatwar.enter_own", "Your land – %s", "Dein Land – %s");
        text.add("border.kingdomsatwar.enter_town", "Land of %s (%s)", "Land von %s (%s)");
        text.add("realm.kingdomsatwar.village.own_land", "%s · your land (%s)", "%s · dein Land (%s)");
        text.add("realm.kingdomsatwar.village.town_land", "%s · land of %s (%s)", "%s · Land von %s (%s)");

        // die Wachen im eigenen Land
        text.add("border.kingdomsatwar.watch", "%s – the watch reports %s %s!", "%s – die Wache meldet %s %s!");
        text.add("border.kingdomsatwar.watch.warriors", "%s warriors of %s", "%s Krieger von %s");
        text.add("border.kingdomsatwar.watch.enemies", "%s × %s", "%s × %s");
        text.add("border.kingdomsatwar.watch.at_banner", "at the town banner", "am Stadtbanner");
        text.add("border.kingdomsatwar.watch.where", "about %s blocks to the %s", "etwa %s Blöcke im %s");

        // die Wachtürme
        text.add("realm.kingdomsatwar.tower.alarm", "The tower watch of %s has spotted you – the bell calls out a patrol!",
                "Die Turmwache von %s hat dich entdeckt – die Glocke ruft die Streife!");
    }
}
