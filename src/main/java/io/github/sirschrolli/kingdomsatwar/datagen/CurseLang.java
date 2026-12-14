package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der verfluchten Gegenstände (3.6.3): die fünf Flüche, der Tooltip, der Priester, seine Worte, die Runenschmiede. */
final class CurseLang {
    private CurseLang() {}

    static void register(HeroLang.Text text) {
        // die Flüche
        text.add("curse.kingdomsatwar.blood", "Blood Toll", "Blutzoll");
        text.add("curse.kingdomsatwar.blood.effect", "Every hit costs you half a heart", "Jeder Hieb kostet dich ein halbes Herz");
        text.add("curse.kingdomsatwar.binding", "Binding", "Bindung");
        text.add("curse.kingdomsatwar.binding.effect", "Cannot be taken off once worn", "Lässt sich nicht mehr ablegen");
        text.add("curse.kingdomsatwar.hunger", "Insatiable", "Nimmersatt");
        text.add("curse.kingdomsatwar.hunger.effect", "Makes you hungry faster", "Macht dich schneller hungrig");
        text.add("curse.kingdomsatwar.restless", "Restless", "Ruhelos");
        text.add("curse.kingdomsatwar.restless.effect", "No sleep while you carry it", "Solange du es bei dir hast, kein Schlaf");
        text.add("curse.kingdomsatwar.darkness", "Darkness", "Finsternis");
        text.add("curse.kingdomsatwar.darkness.effect", "Now and then darkness falls over you", "Ab und zu legt sich Dunkelheit über dich");
        // der Tooltip
        text.add("tooltip.kingdomsatwar.curse", "Cursed: %s", "Verflucht: %s");
        text.add("tooltip.kingdomsatwar.curse.priest", "Only a priest can lift the curse", "Nur ein Priester löst den Fluch");
        text.add("tooltip.kingdomsatwar.curse.lifted", "Purified – the curse (%s) is broken", "Geläutert – der Fluch (%s) ist gebrochen");
        text.add("message.kingdomsatwar.curse.restless", "A curse weighs on you – you find no rest", "Ein Fluch lastet auf dir – du findest keine Ruhe");
        // der Priester
        text.add("entity.kingdomsatwar.priest", "Priest", "Priester");
        text.add("entity.kingdomsatwar.priest.titled", "Priest %s", "Priester %s");
        text.add("entity.kingdomsatwar.priest.titled_female", "Priestess %s", "Priesterin %s");
        text.add("item.kingdomsatwar.priest_spawn_egg", "Priest Spawn Egg", "Priester-Spawn-Ei");
        text.add("message.kingdomsatwar.priest.greet", "%s: Be welcome. Bring me what is cursed, and I will lift the curse.",
                "%s: Sei willkommen. Bring mir, was verflucht ist – ich löse den Fluch.");
        text.add("message.kingdomsatwar.priest.sense", "%s: I sense a curse on you. Take the cursed piece in your hand and show it to me.",
                "%s: Ich spüre einen Fluch an dir. Nimm das verfluchte Stück in die Hand und zeig es mir.");
        text.add("message.kingdomsatwar.priest.clean", "%s: No curse lies on this any more.", "%s: Auf diesem Stück liegt kein Fluch mehr.");
        text.add("message.kingdomsatwar.priest.price", "%s: Lifting this curse costs %s.", "%s: Diesen Fluch zu lösen kostet %s.");
        text.add("message.kingdomsatwar.priest.lifted", "%s lifts the curse – %s keeps its power, but the curse is broken.",
                "%s löst den Fluch – %s behält seine Kraft, doch der Fluch ist gebrochen.");
        text.add("message.kingdomsatwar.priest.vampire", "%s recoils from you – there is no help here for a child of the night.",
                "%s weicht vor dir zurück – einem Kind der Nacht hilft hier niemand.");
        // die Runenschmiede
        text.add("gui.kingdomsatwar.rune_forge.cursed", "No rune holds on cursed steel", "Auf Verfluchtem hält keine Rune");
    }
}
