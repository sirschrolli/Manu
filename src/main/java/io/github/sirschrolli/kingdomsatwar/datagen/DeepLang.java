package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des tiefen Urmeers (seit 2.0): Landschaften, Gestein, Pflanzen, die beiden bösen Fische, Lähmung und die Klänge der Tiefe. */
final class DeepLang {
    private DeepLang() {}

    private static void block(WarLang.Text text, String id, String english, String deutsch) {
        text.add("block.kingdomsatwar." + id, english, deutsch);
    }

    private static void fish(WarLang.Text text, String id, String english, String deutsch) {
        text.add("entity.kingdomsatwar." + id, english, deutsch);
        text.add("item.kingdomsatwar." + id + "_spawn_egg", english + " Spawn Egg", deutsch + "-Spawn-Ei");
    }

    private static void subtitle(WarLang.Text text, String sound, String english, String deutsch) {
        text.add("subtitles.kingdomsatwar." + sound, english, deutsch);
    }

    static void register(WarLang.Text text) {
        text.add("biome.kingdomsatwar.urmeer_high_sea", "High Seas", "Hochsee");
        text.add("biome.kingdomsatwar.urmeer_vent_fields", "Smoker Fields", "Schlotfelder");
        text.add("biome.kingdomsatwar.urmeer_bone_fields", "Bone Grounds", "Knochengründe");
        text.add("biome.kingdomsatwar.urmeer_lantern_gardens", "Lantern Gardens", "Laternengärten");
        text.add("biome.kingdomsatwar.urmeer_crystal_chasm", "Crystal Chasm", "Kristallklüfte");

        block(text, "pressure_stone", "Pressure Stone", "Druckstein");
        block(text, "pressure_stone_stairs", "Pressure Stone Stairs", "Drucksteintreppe");
        block(text, "pressure_stone_slab", "Pressure Stone Slab", "Drucksteinstufe");
        block(text, "pressure_stone_wall", "Pressure Stone Wall", "Drucksteinmauer");
        block(text, "pressure_stone_bricks", "Pressure Stone Bricks", "Drucksteinziegel");
        block(text, "pressure_stone_brick_stairs", "Pressure Stone Brick Stairs", "Drucksteinziegeltreppe");
        block(text, "pressure_stone_brick_slab", "Pressure Stone Brick Slab", "Drucksteinziegelstufe");
        block(text, "pressure_stone_brick_wall", "Pressure Stone Brick Wall", "Drucksteinziegelmauer");
        block(text, "chiseled_pressure_stone", "Chiseled Pressure Stone", "Gemeißelter Druckstein");
        block(text, "deep_aquamarine_ore", "Pressure Stone Aquamarine Ore", "Druckstein-Aquamarinerz");
        block(text, "deep_sea_silver_ore", "Pressure Stone Sea Silver Ore", "Druckstein-Seesilbererz");
        block(text, "bone_sand", "Bone Sand", "Knochensand");
        block(text, "lantern_silt", "Glowing Silt", "Leuchtschlick");
        block(text, "deep_crystal", "Deep Crystal", "Tiefenkristall");
        block(text, "deep_crystal_cluster", "Deep Crystal Cluster", "Tiefenkristalldruse");
        block(text, "bone_coral", "Bone Coral", "Knochenkoralle");
        block(text, "glow_bell", "Glow Bell", "Leuchtglocke");
        block(text, "spiral_fern", "Spiral Fern", "Spiralfarn");
        block(text, "giant_tube_worms", "Giant Tube Worms", "Riesenröhrenwürmer");
        block(text, "lantern_kelp", "Lantern Kelp", "Laternentang");
        block(text, "lantern_kelp_plant", "Lantern Kelp", "Laternentang");

        fish(text, "gulper", "Abyssal Gulper", "Tiefenschlinger");
        fish(text, "storm_eel", "Storm Eel", "Blitzaal");
        text.add("message.kingdomsatwar.gulper_holds", "The gulper has you in its jaws – strike until it lets go!",
                "Der Tiefenschlinger hat dich im Maul – schlag zu, bis er loslässt!");
        text.add("message.kingdomsatwar.urmeer_reborn", "The Primordial Sea has risen anew, far deeper than before. The tide has carried you out.",
                "Das Urmeer ist neu entstanden, viel tiefer als zuvor. Die Flut hat dich hinausgetragen.");
        text.add("effect.kingdomsatwar.paralyzed", "Paralyzed", "Gelähmt");
        text.add("effect.kingdomsatwar.paralyzed.description", "A shock has run through your limbs: for a moment you can barely move, in the water as on land.",
                "Ein Stromschlag ist dir in die Glieder gefahren: Einen Augenblick lang kommst du kaum vom Fleck, im Wasser wie an Land.");
        text.add("death.attack.kingdomsatwar.eel_shock", "%1$s was electrocuted by %2$s", "%1$s bekam von %2$s einen tödlichen Stromschlag");
        text.add("death.attack.kingdomsatwar.eel_shock.item", "%1$s was electrocuted by %2$s using %3$s",
                "%1$s bekam von %2$s mit %3$s einen tödlichen Stromschlag");
        text.add("death.attack.kingdomsatwar.eel_shock.player", "%1$s was electrocuted whilst trying to escape %2$s",
                "%1$s bekam auf der Flucht vor %2$s einen tödlichen Stromschlag");

        subtitle(text, "entity.gulper.ambient", "Something huge moans in the dark", "Etwas Riesiges stöhnt im Dunkeln");
        subtitle(text, "entity.gulper.warn", "Gulper opens its jaws", "Tiefenschlinger reißt das Maul auf");
        subtitle(text, "entity.gulper.snap", "Jaws snap shut", "Ein Maul schnappt zu");
        subtitle(text, "entity.gulper.hold", "Gulper shakes its prey", "Tiefenschlinger schüttelt seine Beute");
        subtitle(text, "entity.gulper.hurt", "Gulper hurts", "Tiefenschlinger wird verletzt");
        subtitle(text, "entity.gulper.death", "Gulper dies", "Tiefenschlinger stirbt");
        subtitle(text, "entity.storm_eel.ambient", "Storm eel buzzes", "Blitzaal summt");
        subtitle(text, "entity.storm_eel.charge", "Storm eel charges up", "Blitzaal lädt sich auf");
        subtitle(text, "entity.storm_eel.shock", "Lightning leaps through the water", "Ein Blitz springt durchs Wasser");
        subtitle(text, "entity.storm_eel.bite", "Storm eel bites", "Blitzaal beißt");
        subtitle(text, "entity.storm_eel.hurt", "Storm eel hurts", "Blitzaal wird verletzt");
        subtitle(text, "entity.storm_eel.death", "Storm eel dies", "Blitzaal stirbt");
    }
}
