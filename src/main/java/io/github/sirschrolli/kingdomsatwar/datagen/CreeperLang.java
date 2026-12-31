package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Kriecher (seit 2.0): was sie werfen und zurücklassen, ihre Stimmen in den Untertiteln. */
final class CreeperLang {
    private CreeperLang() {}

    private static void voice(WarLang.Text text, String kind, String english, String german, String callEnglish, String callGerman) {
        String key = "subtitles.kingdomsatwar.entity.creeper." + kind;
        text.add(key + ".call", callEnglish, callGerman);
        text.add(key + ".hurt", english + " hurts", german + " nimmt Schaden");
        text.add(key + ".death", english + " dies", german + " stirbt");
    }

    static void register(WarLang.Text text) {
        text.add("entity.kingdomsatwar.creeper_aftermath", "Creepling Remains", "Kriecherreste");
        text.add("entity.kingdomsatwar.creeper_shot", "Bursting Seed", "Sprengsamen");
        text.add("entity.kingdomsatwar.root_snare", "Grasping Roots", "Wurzelgriff");
        text.add("entity.kingdomsatwar.crystal_spear", "Crystal Spear", "Kristallspeer");
        text.add("entity.kingdomsatwar.kelp_rope", "Kelp Rope", "Tangseil");
        text.add("entity.kingdomsatwar.gas_cloud", "Swamp Gas", "Faulgas");
        voice(text, "wald", "Forest Creepling", "Waldkriecher", "Old wood creaks", "Altes Holz knarrt");
        voice(text, "wueste", "Desert Creepling", "Wüstenkriecher", "Spines rattle", "Stacheln rasseln");
        voice(text, "schnee", "Snow Creepling", "Schneekriecher", "Snow Creepling growls", "Schneekriecher grollt");
        voice(text, "hoehle", "Cave Creepling", "Höhlenkriecher", "Cave Creepling smacks", "Höhlenkriecher schmatzt");
        voice(text, "dschungel", "Jungle Creepling", "Dschungelkriecher", "Jungle Creepling snaps", "Dschungelkriecher schnappt");
        voice(text, "sumpf", "Swamp Creepling", "Sumpfkriecher", "Swamp Creepling croaks", "Sumpfkriecher quakt");
        voice(text, "kueste", "Coast Creepling", "Küstenkriecher", "Shells clatter", "Muscheln klappern");
        voice(text, "berg", "Mountain Creepling", "Bergkriecher", "Rock grinds", "Fels mahlt");
        voice(text, "tiefe", "Crystal Creepling", "Kristallkriecher", "Crystals chime", "Kristalle klirren");
        voice(text, "glut", "Ember Creepling", "Glutkriecher", "Ember Creepling hisses", "Glutkriecher faucht");
        voice(text, "leere", "Void Creepling", "Leerenkriecher", "The void hums", "Die Leere summt");
        egg(text, "wald", "Forest Creepling", "Waldkriecher");
        egg(text, "wueste", "Desert Creepling", "Wüstenkriecher");
        egg(text, "schnee", "Snow Creepling", "Schneekriecher");
        egg(text, "hoehle", "Cave Creepling", "Höhlenkriecher");
        egg(text, "dschungel", "Jungle Creepling", "Dschungelkriecher");
        egg(text, "sumpf", "Swamp Creepling", "Sumpfkriecher");
        egg(text, "kueste", "Coast Creepling", "Küstenkriecher");
        egg(text, "berg", "Mountain Creepling", "Bergkriecher");
        egg(text, "tiefe", "Crystal Creepling", "Kristallkriecher");
        egg(text, "glut", "Ember Creepling", "Glutkriecher");
        egg(text, "leere", "Void Creepling", "Leerenkriecher");
        // der Urkriecher
        text.add("entity.kingdomsatwar.urkriecher", "Elder Creepling", "Urkriecher");
        text.add("item.kingdomsatwar.urkriecher_spawn_egg", "Elder Creepling Spawn Egg", "Urkriecher-Spawn-Ei");
        text.add("boss.kingdomsatwar.urkriecher.named", "%s", "%s");
        text.add("subtitles.kingdomsatwar.entity.urkriecher.ambient", "Something huge creaks", "Etwas Großes knarrt");
        text.add("subtitles.kingdomsatwar.entity.urkriecher.hurt", "Elder Creepling hurts", "Urkriecher nimmt Schaden");
        text.add("subtitles.kingdomsatwar.entity.urkriecher.death", "Elder Creepling collapses", "Urkriecher bricht zusammen");
        text.add("subtitles.kingdomsatwar.entity.urkriecher.roar", "Elder Creepling roars", "Urkriecher brüllt");
        text.add("subtitles.kingdomsatwar.entity.urkriecher.stomp", "The ground shakes", "Der Boden bebt");
        text.add("subtitles.kingdomsatwar.entity.urkriecher.wake", "A hill rises", "Ein Hügel erhebt sich");
    }

    private static void egg(WarLang.Text text, String kind, String english, String german) {
        text.add("item.kingdomsatwar.creeper_" + kind + "_spawn_egg", english + " Spawn Egg", german + "-Spawn-Ei");
    }
}
