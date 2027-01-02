package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zu Orden, Ehrenmal und Triumphzug (seit 2.0, Teil 10). */
final class HonourLang {
    private HonourLang() {}

    static void register(WarLang.Text text) {
        // ---------------------------------------------------------------- Orden
        text.add("item.kingdomsatwar.medal_of_honour", "Medal of Honour", "Orden");
        text.add("lore.kingdomsatwar.medal_of_honour.1", "For a soldier who has done a heroic deed", "Für einen Soldaten, der eine Heldentat vollbracht hat");
        text.add("lore.kingdomsatwar.medal_of_honour.2", "Right-click him: he kneels and you pin it on", "Rechtsklick auf ihn: Er kniet nieder, und du hängst ihn um");
        text.add("honour.kingdomsatwar.medal.crown", "Order of the Crown", "Kronenorden");
        text.add("honour.kingdomsatwar.medal.shield", "Order of the Shield", "Schildorden");
        text.add("honour.kingdomsatwar.medal.bear", "Order of the Bear", "Bärenorden");
        text.add("honour.kingdomsatwar.medal.swords", "Order of the Swords", "Schwerterorden");
        text.add("honour.kingdomsatwar.medal.tower", "Order of the Tower", "Turmorden");
        text.add("honour.kingdomsatwar.deed.crown", "has beaten a leader", "hat einen Anführer besiegt");
        text.add("honour.kingdomsatwar.deed.crown.named", "has beaten %s", "hat %s besiegt");
        text.add("honour.kingdomsatwar.deed.shield", "has saved your life", "hat dir das Leben gerettet");
        text.add("honour.kingdomsatwar.deed.bear", "fought on, badly wounded, and won", "hat schwer verwundet weitergekämpft und gesiegt");
        text.add("honour.kingdomsatwar.deed.swords", "has beaten %s foes", "hat %s Gegner besiegt");
        text.add("honour.kingdomsatwar.deed.tower", "was first in the throne hall", "stand zuerst im Thronsaal");
        text.add("honour.kingdomsatwar.earned", "⚜ A heroic deed! %1$s %2$s. That deserves a medal.", "⚜ Eine Heldentat! %1$s %2$s. Das verdient einen Orden.");
        text.add("honour.kingdomsatwar.earned.hint", "Craft a medal (red wool, gold ingot, gold nuggets) and right-click the soldier it hovers over.",
                "Stell einen Orden her (rote Wolle, Goldbarren, Goldklumpen) und klick damit rechts auf den Soldaten, über dem er schwebt.");
        text.add("honour.kingdomsatwar.awarded", "%1$s now wears the %2$s: %3$s.", "%1$s trägt jetzt den %2$s: %3$s.");
        text.add("honour.kingdomsatwar.no_deed", "%s has not done a heroic deed yet.", "%s hat noch keine Heldentat vollbracht.");
        text.add("honour.kingdomsatwar.deeds", "Heroic deeds: beat a leader · save your life · win while badly wounded · beat %s foes · be first in an enemy throne hall",
                "Heldentaten: einen Anführer besiegen · dir das Leben retten · schwer verwundet siegen · %s Gegner besiegen · zuerst im Thronsaal einer Burg stehen");
        text.add("honour.kingdomsatwar.busy", "%s has no time for that right now.", "%s hat dafür gerade keine Zeit.");

        // ---------------------------------------------------------------- Ehrenmal
        text.add("block.kingdomsatwar.guardian_statue", "Bronze Guardian", "Wächter aus Bronze");
        text.add("lore.kingdomsatwar.guardian_statue.1", "He keeps watch over the fallen. Three blocks tall", "Er wacht über die Gefallenen. Drei Blöcke hoch");
        text.add("block.kingdomsatwar.memorial_tablet", "Memorial Tablet", "Namenstafel");
        text.add("lore.kingdomsatwar.memorial_tablet.1", "Shows the names of your fallen soldiers", "Zeigt die Namen deiner gefallenen Soldaten");
        text.add("lore.kingdomsatwar.memorial_tablet.2", "Each further tablet nearby continues the list", "Jede weitere Tafel daneben führt die Liste fort");
        text.add("block.kingdomsatwar.fire_bowl", "Fire Bowl", "Feuerschale");
        text.add("lore.kingdomsatwar.fire_bowl.1", "Burns day and night", "Brennt Tag und Nacht");
        text.add("honour.kingdomsatwar.memorial.flowers", "You lay flowers for the fallen. Today your soldiers go into battle with more courage.",
                "Du legst Blumen für die Gefallenen nieder. Heute gehen deine Soldaten mutiger in den Kampf.");
        text.add("honour.kingdomsatwar.memorial.flower", "You lay down a flower.", "Du legst eine Blume nieder.");
        text.add("gui.kingdomsatwar.fallen.title", "Book of the Fallen", "Buch der Gefallenen");
        text.add("gui.kingdomsatwar.fallen.heading", "Our Fallen", "Unsere Gefallenen");
        text.add("gui.kingdomsatwar.fallen.one", "1 name", "1 Name");
        text.add("gui.kingdomsatwar.fallen.count", "%s names", "%s Namen");
        text.add("gui.kingdomsatwar.fallen.day", "Day %s", "Tag %s");
        text.add("gui.kingdomsatwar.fallen.nobody", "No one yet", "Noch keiner");
        text.add("gui.kingdomsatwar.fallen.none", "None of your soldiers has fallen yet. May it stay that way for a long time.", "Noch ist keiner deiner Soldaten gefallen. Möge es lange so bleiben.");
        // ---------------------------------------------------------------- Triumphzug
        text.add("triumph.kingdomsatwar.invite", "⚑ Victory over %s! Your settlement wants to celebrate you.", "⚑ Ein Sieg über %s! Deine Siedlung will dich feiern.");
        text.add("triumph.kingdomsatwar.invite.hint", "Go to the edge of your settlement with at least %1$s soldiers. You have %2$s days.",
                "Geh mit mindestens %1$s Soldaten an den Rand deiner Siedlung. Du hast %2$s Tage Zeit.");
        text.add("triumph.kingdomsatwar.begin", "[Begin the triumph]", "[Triumphzug beginnen]");
        text.add("triumph.kingdomsatwar.begin.tip", "Or type /kaw triumph", "Oder gib /kaw triumph ein");
        text.add("triumph.kingdomsatwar.running", "The triumph has already begun.", "Der Triumphzug läuft schon.");
        text.add("triumph.kingdomsatwar.no_victory", "There is no victory to celebrate yet. Conquer a castle or repel an army.", "Noch gibt es keinen Sieg zu feiern. Erobere eine Burg oder schlage ein Heer zurück.");
        text.add("triumph.kingdomsatwar.no_town", "You need a settlement for a triumph.", "Für einen Triumphzug brauchst du eine Siedlung.");
        text.add("triumph.kingdomsatwar.far", "Go to the edge of %s first.", "Geh erst an den Rand von %s.");
        text.add("triumph.kingdomsatwar.few", "You need at least %1$s soldiers near you (there are %2$s).", "Du brauchst mindestens %1$s Soldaten in deiner Nähe (es sind %2$s).");
        text.add("triumph.kingdomsatwar.forms", "Your men line up behind you. Lead them through the streets of %s to your banner!", "Deine Leute stellen sich hinter dir auf. Führe sie durch die Straßen von %s bis zu deinem Banner!");
        text.add("triumph.kingdomsatwar.bar", "Triumph through %s", "Triumphzug durch %s");
        text.add("triumph.kingdomsatwar.bar.banner", "On to the banner of %s!", "Jetzt zum Banner von %s!");
        text.add("triumph.kingdomsatwar.bar.feast", "%s celebrates!", "%s feiert!");
        text.add("triumph.kingdomsatwar.attacked", "You are under attack! The triumph breaks up. You can try again later.", "Ihr werdet angegriffen! Der Zug löst sich auf. Du kannst es später noch einmal versuchen.");
        text.add("triumph.kingdomsatwar.scattered", "The triumph has broken up. You can try again later.", "Der Zug hat sich aufgelöst. Du kannst es später noch einmal versuchen.");
        text.add("triumph.kingdomsatwar.title", "Triumph!", "Triumph!");
        text.add("triumph.kingdomsatwar.subtitle", "%1$s celebrates the victory over %2$s", "%1$s feiert den Sieg über %2$s");
        text.add("triumph.kingdomsatwar.done", "%1$s will not forget this day. For %2$s days everyone is happier, and your soldiers are full of courage.",
                "%1$s wird diesen Tag nicht vergessen. %2$s Tage lang sind alle zufriedener, und deine Soldaten sind voller Mut.");
        text.add("honour.kingdomsatwar.command.nobody", "None of your soldiers is near.", "Keiner deiner Soldaten ist in der Nähe.");
        text.add("gui.kingdomsatwar.fallen.flowers", "Flowers on a tablet give your soldiers courage for a day.", "Blumen an einer Tafel machen deinen Soldaten einen Tag lang Mut.");
    }
}
