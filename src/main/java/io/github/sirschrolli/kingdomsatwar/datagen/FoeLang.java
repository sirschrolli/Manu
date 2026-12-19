package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Texte der neuen Gegner (seit 3.5): der Nekromant (3.5.0) mit seinem Spawn-Ei, seiner Bossleiste und dem Schild am Totenacker; der
 * Zyklop (3.5.1) mit Spawn-Ei, Bossleiste, seinen Klängen und dem Warnschild am Strand seiner Insel; die Wilde Jagd (3.5.2) mit dem
 * Wilden Jäger, seinen Reitern und Hunden, den Meldungen der Jagd und ihren Klängen.
 */
final class FoeLang {
    private FoeLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.necromancer", "Malachor, the Necromancer", "Malachor, der Nekromant");
        text.add("item.kingdomsatwar.necromancer_spawn_egg", "Necromancer Spawn Egg", "Nekromanten-Spawn-Ei");
        text.add("boss.kingdomsatwar.necromancer.named", "%s", "%s");
        text.add("sign.kingdomsatwar.graveyard.1", "Here rest", "Hier ruhen");
        text.add("sign.kingdomsatwar.graveyard.2", "the forgotten.", "die Vergessenen.");
        text.add("sign.kingdomsatwar.graveyard.3", "Let them sleep.", "Lasst sie schlafen.");

        text.add("entity.kingdomsatwar.cyclops", "Polyphemus, the Cyclops", "Polyphem, der Zyklop");
        text.add("item.kingdomsatwar.cyclops_spawn_egg", "Cyclops Spawn Egg", "Zyklopen-Spawn-Ei");
        text.add("boss.kingdomsatwar.cyclops.named", "%s", "%s");
        text.add("sign.kingdomsatwar.cyclops_isle.1", "Turn back!", "Kehr um!");
        text.add("sign.kingdomsatwar.cyclops_isle.2", "Here dwells", "Hier haust");
        text.add("sign.kingdomsatwar.cyclops_isle.3", "the One-Eyed.", "der Einäugige.");
        text.add("subtitles.kingdomsatwar.entity.cyclops.ambient", "Cyclops grumbles", "Zyklop brummt");
        text.add("subtitles.kingdomsatwar.entity.cyclops.snore", "Cyclops snores", "Zyklop schnarcht");
        text.add("subtitles.kingdomsatwar.entity.cyclops.roar", "Cyclops roars", "Zyklop brüllt");
        text.add("subtitles.kingdomsatwar.entity.cyclops.hurt", "Cyclops hurts", "Zyklop verletzt");
        text.add("subtitles.kingdomsatwar.entity.cyclops.blind", "Cyclops howls, blinded", "Zyklop heult geblendet auf");
        text.add("subtitles.kingdomsatwar.entity.cyclops.death", "Cyclops dies", "Zyklop stirbt");
        text.add("subtitles.kingdomsatwar.entity.cyclops.step", "Cyclops stomps", "Zyklop stapft");
        text.add("subtitles.kingdomsatwar.entity.cyclops.throw", "Cyclops hurls", "Zyklop schleudert");

        // die Wilde Jagd (3.5.2)
        text.add("entity.kingdomsatwar.wild_huntsman", "The Wild Huntsman", "Der Wilde Jäger");
        text.add("entity.kingdomsatwar.ghost_rider", "Ghost Rider", "Geisterreiter");
        text.add("entity.kingdomsatwar.ghost_hound", "Ghost Hound", "Geisterhund");
        text.add("item.kingdomsatwar.wild_huntsman_spawn_egg", "Wild Huntsman Spawn Egg", "Spawn-Ei des Wilden Jägers");
        text.add("item.kingdomsatwar.ghost_rider_spawn_egg", "Ghost Rider Spawn Egg", "Geisterreiter-Spawn-Ei");
        text.add("item.kingdomsatwar.ghost_hound_spawn_egg", "Ghost Hound Spawn Egg", "Geisterhund-Spawn-Ei");
        text.add("boss.kingdomsatwar.wild_huntsman.named", "%s", "%s");
        text.add("message.kingdomsatwar.wild_hunt.horn", "A horn sounds in the storm clouds – the Wild Hunt! Duck!",
                "Ein Horn erschallt in den Sturmwolken – die Wilde Jagd! Duck dich!");
        text.add("message.kingdomsatwar.wild_hunt.noticed", "The Wild Hunt has caught your scent!", "Die Wilde Jagd hat dich gewittert!");
        text.add("message.kingdomsatwar.wild_hunt.passed", "The Wild Hunt passes over you …", "Die Wilde Jagd zieht über dich hinweg …");
        text.add("message.kingdomsatwar.wild_hunt.lost", "The Wild Hunt has lost your trail.", "Die Wilde Jagd hat deine Spur verloren.");
        text.add("message.kingdomsatwar.wild_hunt.dawn", "The dawn drives the Wild Hunt away.", "Der Morgen vertreibt die Wilde Jagd.");
        text.add("message.kingdomsatwar.wild_hunt.calm", "The storm abates – the Wild Hunt rides away.",
                "Der Sturm legt sich – die Wilde Jagd zieht davon.");
        text.add("message.kingdomsatwar.wild_hunt.fallen", "Halali! The Wild Huntsman has fallen – his hunt scatters on the wind.",
                "Halali! Der Wilde Jäger ist gefallen – seine Jagd zerstiebt im Wind.");
        text.add("subtitles.kingdomsatwar.entity.wild_hunt.horn", "Hunting horn sounds", "Jagdhorn erschallt");
        text.add("subtitles.kingdomsatwar.entity.wild_hunt.gallop", "Hoofbeats in the clouds", "Hufschlag in den Wolken");
        text.add("subtitles.kingdomsatwar.entity.wild_hunt.wail", "Ghost rider wails", "Geisterreiter klagt");
        text.add("subtitles.kingdomsatwar.entity.wild_hunt.hurt", "Ghost rider hurts", "Geisterreiter verletzt");
        text.add("subtitles.kingdomsatwar.entity.wild_hunt.death", "Ghost rider fades", "Geisterreiter vergeht");
        text.add("subtitles.kingdomsatwar.entity.wild_hunt.charge", "Ghost rider charges", "Geisterreiter stürmt heran");
        text.add("subtitles.kingdomsatwar.entity.ghost_hound.bay", "Ghost hound bays", "Geisterhund gibt Laut");
        text.add("subtitles.kingdomsatwar.entity.ghost_hound.hurt", "Ghost hound yelps", "Geisterhund jault");
        text.add("subtitles.kingdomsatwar.entity.ghost_hound.death", "Ghost hound fades", "Geisterhund verweht");
    }
}
