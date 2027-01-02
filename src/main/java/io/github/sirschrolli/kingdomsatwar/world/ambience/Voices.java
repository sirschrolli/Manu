package io.github.sirschrolli.kingdomsatwar.world.ambience;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Alle Stimmen der Landschaft (seit 2.0): wer wo sitzt, wann er sich meldet und wie oft er seinen Ruf wiederholt. Fast alle sind echte
 * Aufnahmen ({@code tools/audio/aufnahmen_tabelle.py}). Welche Stimme in welchem Biom zu Hause ist, steht in {@link AmbienceProfiles}, was in den
 * Höhlen klingt, in {@link CaveFlavor}.
 */
public final class Voices {
    private static final Map<String, Voice> ALL = new LinkedHashMap<>();

    // ------------------------------------------------------------------ Singvögel

    public static final Voice BLACKBIRD = sing("bird_blackbird", Habitat.TREE, 8, 40).when(When.LATE_SONG).sings(3, 7, 2.5f, 6.0f).answered(0.35f);
    public static final Voice SONGTHRUSH = sing("bird_songthrush", Habitat.TREE, 10, 44).when(When.LATE_SONG).sings(4, 8, 1.8f, 4.0f);
    public static final Voice ROBIN = sing("bird_robin", Habitat.TREE, 6, 30).when(When.LATE_SONG).sings(3, 6, 3.0f, 7.0f).loud(0.85f);
    public static final Voice WREN = sing("bird_wren", Habitat.BUSH, 6, 30).when(When.RESIDENT).sings(2, 5, 4.0f, 9.0f);
    public static final Voice CHAFFINCH = sing("bird_finch", Habitat.TREE, 8, 36).when(When.SONG).sings(4, 8, 4.0f, 9.0f).answered(0.45f);
    public static final Voice TIT = sing("bird_tit", Habitat.TREE, 6, 28).when(When.RESIDENT).sings(2, 5, 1.2f, 3.5f).answered(0.4f);
    public static final Voice CHIFFCHAFF = sing("bird_warbler", Habitat.TREE, 8, 32).when(When.SONG).sings(3, 6, 2.5f, 6.0f);
    public static final Voice BLACKCAP = sing("bird_blackcap", Habitat.TREE, 8, 32).when(When.SONG).sings(2, 5, 4.0f, 8.0f);
    public static final Voice WHITETHROAT = sing("bird_whitethroat", Habitat.BUSH, 6, 30).when(When.SONG).sings(2, 5, 3.0f, 7.0f);
    public static final Voice REEDBUNTING = sing("bird_reedbunting", Habitat.BUSH, 6, 30).when(When.SONG).sings(3, 6, 3.0f, 6.0f);
    public static final Voice REDSTART = sing("bird_redstart", Habitat.PERCH, 8, 34).when(When.SONG).sings(2, 5, 4.0f, 8.0f);
    public static final Voice PIPIT = sing("bird_pipit", Habitat.GRASS, 8, 36).when(When.SONG).sings(3, 7, 1.5f, 4.0f);
    public static final Voice STARLINGS = sing("bird_starling", Habitat.PERCH, 8, 32).when(When.RESIDENT).sings(2, 4, 1.0f, 3.0f);
    public static final Voice CANARY = sing("bird_canary", Habitat.TREE, 6, 30).when(When.SONG).sings(3, 6, 2.0f, 5.0f);
    public static final Voice WOODTHRUSH = sing("bird_woodthrush", Habitat.TREE, 10, 44).when(When.LATE_SONG).sings(3, 7, 2.5f, 6.0f).answered(0.3f);
    public static final Voice CARDINAL = sing("bird_cardinal", Habitat.TREE, 8, 36).when(When.RESIDENT).sings(2, 5, 3.0f, 6.0f);

    // ------------------------------------------------------------------ andere Vögel

    public static final Voice CUCKOO = sing("bird_cuckoo", Habitat.TREE, 24, 60).when(When.SONG).sings(3, 7, 1.5f, 3.5f);
    public static final Voice DOVE = sing("bird_dove", Habitat.PERCH, 8, 34).when(When.RESIDENT).sings(3, 6, 1.5f, 3.0f);
    public static final Voice QUAIL = sing("bird_quail", Habitat.GRASS, 10, 34).when(When.SONG).sings(2, 5, 1.5f, 4.0f);
    public static final Voice WOODPECKER = sing("woodpecker", Habitat.TRUNK, 12, 48).when(When.RESIDENT).sings(2, 5, 5.0f, 12.0f).answered(0.3f);
    public static final Voice GREEN_WOODPECKER = sing("bird_greenwoodpecker", Habitat.TREE, 14, 48).when(When.RESIDENT).sings(1, 3, 6.0f, 12.0f);
    public static final Voice JAY = sing("bird_jay", Habitat.TREE, 8, 40).when(When.DAYTIME).sings(1, 3, 1.5f, 4.0f);
    public static final Voice MAGPIE = sing("bird_magpie", Habitat.PERCH, 8, 36).when(When.CROWS).sings(1, 3, 1.5f, 4.0f);
    public static final Voice CROW = sing("bird_crow", Habitat.PERCH, 12, 48).when(When.CROWS).sings(1, 4, 1.5f, 5.0f).answered(0.5f);
    public static final Voice ROOKS = sing("bird_rooks", Habitat.PERCH, 20, 52).when(When.CROWS).sings(2, 4, 0.8f, 2.5f);
    public static final Voice RAVEN = sing("bird_raven", Habitat.PERCH, 14, 56).when(When.CROWS).sings(1, 3, 2.0f, 6.0f).answered(0.25f);
    public static final Voice CHOUGH = sing("bird_chough", Habitat.SKY, 14, 50).when(When.BY_DAY).sings(1, 3, 2.0f, 5.0f);
    public static final Voice VULTURE = sing("bird_vulture", Habitat.PERCH, 16, 50).when(When.BY_DAY).sings(1, 2, 4.0f, 9.0f);
    public static final Voice GULL = sing("bird_gull", Habitat.SKY, 10, 48).when(When.SHORE).sings(1, 4, 1.0f, 4.0f).answered(0.5f);
    public static final Voice GULL_PERCHED = keep("gull_perched", sing("bird_gull", Habitat.PERCH, 8, 40).when(When.SHORE).sings(1, 3, 1.5f, 4.0f));
    public static final Voice DUCK = sing("bird_duck", Habitat.WATER, 6, 32).when(When.SHORE).sings(2, 5, 1.0f, 4.0f).answered(0.4f);
    public static final Voice PEACOCK = sing("bird_peacock", Habitat.GRASS, 16, 60).when(When.BY_DAY).sings(1, 3, 3.0f, 7.0f);
    public static final Voice PARROTS = sing("bird_parrot", Habitat.TREE, 8, 40).when(When.BY_DAY).sings(2, 5, 0.8f, 3.0f).answered(0.4f);
    public static final Voice JUNGLE_BIRD = sing("bird_jungle", Habitat.TREE, 12, 50).when(When.BY_DAY).sings(2, 5, 2.5f, 7.0f).answered(0.35f);
    public static final Voice OWL = sing("bird_owl", Habitat.TREE, 14, 56).when(When.OWLS).sings(2, 5, 6.0f, 14.0f).answered(0.4f);
    public static final Voice OWL_PERCHED = keep("owl_perched", sing("bird_owl", Habitat.PERCH, 20, 56).when(When.OWLS).sings(2, 4, 6.0f, 14.0f));

    // ------------------------------------------------------------------ Insekten und Frösche

    public static final Voice CRICKET = sing("cricket", Habitat.GRASS, 3, 14).when(When.CRICKETS).sings(3, 7, 0.8f, 2.6f);
    public static final Voice GRASSHOPPER = sing("grasshopper", Habitat.GRASS, 3, 12).when(When.SUNNY).sings(3, 7, 0.8f, 2.8f);
    public static final Voice CICADA = sing("cicada", Habitat.TREE, 5, 24).when(When.CICADAS).sings(3, 7, 0.6f, 2.0f);
    public static final Voice FROG = sing("frog", Habitat.SHORE, 4, 26).when(When.FROGS).sings(3, 7, 0.6f, 2.2f).answered(0.7f);
    public static final Voice WATER_FROGS = sing("frog_water", Habitat.WATER, 5, 30).when(When.FROGS).sings(2, 5, 1.0f, 3.0f).answered(0.5f);
    public static final Voice TOAD = sing("frog_deep", Habitat.SHORE, 8, 34).when(When.FROGS).sings(3, 7, 1.5f, 3.5f);
    public static final Voice TREE_FROG = keep("tree_frog", sing("frog", Habitat.TREE, 5, 26).when(When.FROGS).sings(3, 6, 0.6f, 2.4f).answered(0.6f));
    public static final Voice FIREFLIES = one("fireflies", Habitat.GROUND, 2, 9).when(When.CRICKETS);

    // ------------------------------------------------------------------ vierbeinig, geschuppt, im Wasser

    public static final Voice WOLVES = sing("wolf_howl", Habitat.HORIZON, 50, 92).when(When.HOWLS).sings(1, 3, 3.0f, 7.0f).answered(0.6f);
    public static final Voice COYOTES = sing("coyote", Habitat.HORIZON, 40, 80).when(When.HOWLS).sings(2, 4, 1.5f, 4.0f).answered(0.5f);
    public static final Voice FOX = sing("fox", Habitat.GROUND, 14, 36).when(When.BY_NIGHT).sings(1, 3, 2.0f, 5.0f);
    public static final Voice SQUIRREL = sing("squirrel", Habitat.TRUNK, 5, 24).when(When.DAYTIME).sings(1, 3, 2.0f, 5.0f);
    public static final Voice UNDERGROWTH = one("undergrowth", Habitat.BUSH, 5, 18);
    public static final Voice LION = sing("lion_far", Habitat.HORIZON, 54, 96).when(When.BY_NIGHT).sings(1, 2, 5.0f, 9.0f);
    public static final Voice HYENA = sing("hyena", Habitat.HORIZON, 36, 72).when(When.BY_NIGHT).sings(1, 3, 2.0f, 5.0f);
    public static final Voice ELEPHANT = one("elephant_far", Habitat.HORIZON, 60, 110).when(When.BY_DAY);
    public static final Voice MONKEYS = sing("monkey", Habitat.TREE, 12, 52).when(When.BY_DAY).sings(2, 5, 1.0f, 3.0f).answered(0.5f);
    public static final Voice JAGUAR = sing("jaguar_far", Habitat.HORIZON, 34, 66).when(When.BY_NIGHT).sings(1, 3, 2.5f, 5.0f);
    public static final Voice RATTLESNAKE = sing("snake_rattle", Habitat.SAND, 6, 14).when(When.BY_DAY).sings(1, 3, 1.0f, 3.0f);
    public static final Voice SNAKE = one("snake_hiss", Habitat.BUSH, 5, 12).when(When.BY_DAY);
    public static final Voice GOAT = sing("goat", Habitat.ROCK, 14, 48).sings(1, 3, 2.0f, 5.0f);
    public static final Voice SEALS = sing("seal", Habitat.SHORE, 20, 60).when(When.SHORE).sings(2, 4, 1.5f, 4.0f);
    public static final Voice SEALS_ICE = keep("seals_ice", sing("seal", Habitat.ICE, 16, 60).when(When.SHORE).sings(2, 4, 1.5f, 4.0f));
    public static final Voice DOLPHINS = sing("dolphin", Habitat.WATER, 8, 40).sings(2, 5, 0.6f, 2.0f);
    public static final Voice TURTLE = one("turtle", Habitat.SAND, 3, 12);
    public static final Voice WHALE = sing("whale_far", Habitat.HORIZON, 44, 110).sings(1, 3, 4.0f, 9.0f);
    public static final Voice WHALE_DEEP = keep("whale_deep", sing("whale", Habitat.BELOW, 10, 40).sings(1, 2, 5.0f, 10.0f));
    public static final Voice FISH = one("fish_jump", Habitat.WATER, 5, 26);

    // ------------------------------------------------------------------ Bäume, Boden, Wasser, Eis

    public static final Voice LEAVES = one("leaves_rustle", Habitat.TREE, 5, 22);
    public static final Voice GRASS_WIND = one("grass_wind", Habitat.GRASS, 4, 24);
    public static final Voice DRY_LEAVES = one("leaves_dry", Habitat.GROUND, 4, 18).when(When.DRY_LEAVES);
    public static final Voice CREAK = one("wood_creak", Habitat.TRUNK, 6, 26);
    public static final Voice TWIG = one("twig_snap", Habitat.TRUNK, 6, 24);
    public static final Voice SNOW_SLIDE = one("snow_slide", Habitat.SNOWY_TREE, 4, 20).when(When.SNOWY);
    public static final Voice SAND = one("sand_wind", Habitat.SAND, 3, 18);
    public static final Voice BRUSH = one("desert_brush", Habitat.GROUND, 3, 14);
    public static final Voice PEBBLES = one("pebbles", Habitat.ROCK, 6, 28);
    public static final Voice PEBBLES_ANYWHERE = keep("pebbles_anywhere", one("pebbles", Habitat.GROUND, 6, 28));
    public static final Voice ROCKFALL = one("cave_rockfall", Habitat.HORIZON, 26, 56).loud(0.8f);
    public static final Voice AVALANCHE = one("cave_rumble", Habitat.HORIZON, 50, 100).loud(0.85f);
    public static final Voice ICE_CRACK = one("ice_crack", Habitat.ICE, 8, 46);
    public static final Voice ICE_GROAN = one("ice_creak", Habitat.ICE, 12, 50);
    public static final Voice ICE_SONG = sing("ice_sing", Habitat.ICE, 14, 64).sings(1, 3, 2.0f, 6.0f);
    public static final Voice ICE_ANYWHERE = keep("ice_anywhere", one("ice_crack", Habitat.GROUND, 14, 50).loud(0.8f));
    public static final Voice PLOP = one("water_plop", Habitat.WATER, 5, 22);
    public static final Voice LAPPING = one("water_flow", Habitat.WATER, 3, 14);
    public static final Voice BUBBLES = one("bubbles", Habitat.WATER, 3, 12);
    public static final Voice BOG = one("bog_burp", Habitat.WATER, 3, 16);
    public static final Voice BOG_GROUND = keep("bog_ground", one("bog_burp", Habitat.GROUND, 3, 14));
    public static final Voice THUNDER = one("thunder_far", Habitat.HORIZON, 60, 130);
    public static final Voice RUMBLE = one("cave_rumble", Habitat.BELOW, 10, 40);

    // ------------------------------------------------------------------ was vorbeizieht

    public static final Voice GEESE_PASS = one("bird_goose", Habitat.SKY, 40, 60).when(When.PASSAGE).sings(5, 9, 0.5f, 1.4f).passing(9.0f);
    public static final Voice SWARM_PASS = one("wing_flock", Habitat.SKY, 18, 28).when(When.BY_DAY).passing(14.0f);
    public static final Voice BIRD_PASS = one("wing_small", Habitat.GROUND, 8, 14).when(When.BY_DAY).passing(11.0f);
    public static final Voice GULL_PASS = keep("gull_pass", one("bird_gull", Habitat.SKY, 24, 40).when(When.SHORE).sings(2, 4, 0.8f, 2.0f).passing(8.0f));
    public static final Voice BAT_PASS = one("bat_wings", Habitat.GROUND, 8, 14).when(When.BATS).passing(9.0f);
    public static final Voice BEE_PASS = one("bee", Habitat.FLOWER, 6, 12).when(When.SUNNY).passing(3.2f);
    public static final Voice BUMBLEBEE_PASS = one("bumblebee", Habitat.FLOWER, 6, 12).when(When.SUNNY).passing(2.6f);
    public static final Voice FLY_PASS = one("fly", Habitat.GROUND, 5, 9).when(When.SUNNY).passing(4.0f);
    public static final Voice BEETLE_PASS = one("beetle", Habitat.GROUND, 6, 11).when(When.CRICKETS).passing(3.0f);
    public static final Voice DRAGON_PASS = one("dragon_wings", Habitat.SKY, 50, 70).loud(0.9f).passing(16.0f);
    public static final Voice BIG_WINGS_PASS = one("wing_large", Habitat.SKY, 24, 36).passing(9.0f);

    // ------------------------------------------------------------------ Feuer, Glut, Nether

    public static final Voice STEAM = one("steam_vent", Habitat.GROUND, 5, 26);
    public static final Voice BASALT = one("basalt", Habitat.GROUND, 6, 32);
    public static final Voice LAVA_GLUG = one("lava_glug", Habitat.GROUND, 4, 20);
    public static final Voice NETHER_GROAN = one("nether_groan", Habitat.HORIZON, 40, 90);

    public static final Voice NETHER_SCREAM = one("nether_scream", Habitat.HORIZON, 46, 100);
    public static final Voice NETHER_CRACK = one("nether_crack", Habitat.GROUND, 12, 44);
    public static final Voice EMBERS = one("ember_fall", Habitat.ANY, 4, 18);
    public static final Voice CHAIN = one("chain", Habitat.ANY, 7, 32);
    public static final Voice HAMMER = one("hammer_far", Habitat.ANY, 22, 60);
    public static final Voice PIGLIN_DRUM = one("piglin_drum", Habitat.HORIZON, 26, 70);
    public static final Voice PIGLIN_GRUNT = one("piglin_grunt", Habitat.ANY, 9, 34);
    public static final Voice SOUL_WHISPER = one("soul_whisper", Habitat.ANY, 3, 14);

    // ------------------------------------------------------------------ unter Wasser

    public static final Voice WHALE_SONG = sing("whale_song", Habitat.HORIZON, 30, 90).sings(1, 3, 6.0f, 13.0f).answered(1.6f);
    public static final Voice DOLPHIN_PASS = keep("dolphin_pass", one("dolphin", Habitat.ANY, 16, 26).sings(4, 7, 0.3f, 1.3f).passing(6.5f));
    public static final Voice FISH_PASS = one("fish_dart", Habitat.ANY, 5, 10).passing(5.0f);
    public static final Voice DIVE_BUBBLES = one("dive_bubbles", Habitat.BELOW, 5, 18).loud(0.7f);
    public static final Voice PRESSURE = one("sub_creak", Habitat.ANY, 8, 34);
    public static final Voice PEBBLE_ROLL = one("pebble_roll", Habitat.ANY, 3, 12);
    // ---- die Tiefe des Urmeers (seit 2.0 Vorschau 30)
    /** Hunderte Blöcke Wasser liegen auf dem Fels: Er ächzt und springt. */
    public static final Voice DEEP_GROAN = one("deep_groan", Habitat.ANY, 14, 52);
    public static final Voice DEEP_CRACK = one("deep_crack", Habitat.ANY, 18, 60);
    /** Zwei Riesen, die einander über die ganze Tiefsee hinweg rufen; gesehen hat sie noch niemand. */
    public static final Voice LEVIATHAN = sing("leviathan_call", Habitat.HORIZON, 70, 130).sings(1, 2, 9.0f, 18.0f);
    public static final Voice LEVIATHAN_ANSWER = sing("leviathan_answer", Habitat.HORIZON, 80, 140).sings(1, 2, 8.0f, 15.0f);
    public static final Voice DEEP_WHISPER = one("deep_whisper", Habitat.ANY, 2, 8);
    public static final Voice DEEP_HEART = one("deep_heart", Habitat.BELOW, 10, 30);
    public static final Voice VENT_BURST = one("vent_burst", Habitat.BELOW, 6, 26);
    public static final Voice VENT_BUBBLES = one("vent_bubbles", Habitat.BELOW, 4, 18);
    public static final Voice BONE_KNOCK = one("bone_knock", Habitat.ANY, 8, 30);
    public static final Voice LANTERN_CHIME = one("lantern_chime", Habitat.ANY, 5, 26);
    public static final Voice CRYSTAL_SONG = one("crystal_song", Habitat.ANY, 8, 34);
    public static final Voice SUNKEN_SONG = one("ruin_song", Habitat.ANY, 12, 40);
    /** Von unten gehört: Das Eis arbeitet über einem. */
    public static final Voice ICE_OVERHEAD = keep("ice_overhead", one("ice_crack", Habitat.SURFACE, 8, 44));
    public static final Voice ICE_SONG_OVERHEAD = keep("ice_song_overhead", sing("ice_sing", Habitat.SURFACE, 10, 50).sings(1, 3, 2.0f, 6.0f));
    public static final Voice ICE_GROAN_OVERHEAD = keep("ice_groan_overhead", one("ice_creak", Habitat.SURFACE, 10, 46));
    public static final Voice FROGS_OVERHEAD = keep("frogs_overhead", sing("frog_deep", Habitat.SURFACE, 8, 26).when(When.FROGS).sings(2, 5, 1.5f, 3.5f).loud(0.8f));
    public static final Voice DRIPS_OVERHEAD = keep("drips_overhead", one("water_plop", Habitat.SURFACE, 3, 16));
    public static final Voice MUD_BELOW = keep("mud_below", one("bog_burp", Habitat.BELOW, 4, 18));
    public static final Voice GURGLE_BELOW = keep("gurgle_below", one("cave_gurgle", Habitat.BELOW, 6, 24));

    // ------------------------------------------------------------------ Fantasiewelten

    public static final Voice FAE_SINGER = sing("fae_choir", Habitat.TREE, 10, 34).when(When.BY_NIGHT).sings(1, 3, 2.0f, 5.0f).answered(1.0f).loud(0.8f);
    public static final Voice END_CHATTER = one("end_chatter", Habitat.HORIZON, 26, 70);
    public static final Voice PURPUR_CHIME = one("purpur_chime", Habitat.ANY, 4, 24);
    public static final Voice SHULKER_CLACK = one("shulker_clack", Habitat.ANY, 5, 22);
    public static final Voice REVERSE_SONG = one("reverse_song", Habitat.HORIZON, 28, 76);
    public static final Voice GIANT_BREATH = one("giant_breath", Habitat.HORIZON, 50, 90);
    public static final Voice HEARTBEAT = one("boss_heart", Habitat.BELOW, 10, 24);
    public static final Voice SPARKLE = one("sparkle", Habitat.ANY, 3, 10);
    public static final Voice CHIMES = one("fae_chime", Habitat.ANY, 6, 24);
    public static final Voice CRYSTAL = one("crystal_chime", Habitat.ANY, 8, 28);
    public static final Voice AMETHYST = one("amethyst", Habitat.ANY, 8, 28);
    public static final Voice FAE_BIRD = sing("fae_bird", Habitat.TREE, 8, 36).sings(2, 5, 3.0f, 7.0f).answered(0.4f);
    public static final Voice FAE_BIRD_ANYWHERE = keep("fae_bird_anywhere", sing("fae_bird", Habitat.HORIZON, 14, 40).sings(2, 4, 3.0f, 7.0f));
    public static final Voice EYEBLOSSOM = one("eyeblossom", Habitat.GROUND, 3, 12);
    public static final Voice PALE_MOSS = one("pale_moss", Habitat.ANY, 5, 20);
    public static final Voice SHADOW_CALL = one("shadow_call", Habitat.HORIZON, 24, 60);
    public static final Voice SHADOW_OWL = sing("shadow_owl", Habitat.HORIZON, 24, 66).sings(1, 3, 5.0f, 12.0f);
    public static final Voice SHADOW_RAVEN = sing("shadow_raven", Habitat.PERCH, 14, 50).sings(1, 3, 2.0f, 6.0f).answered(0.3f);
    public static final Voice SOUL_WAIL = one("soul_wail", Habitat.ANY, 12, 40);
    public static final Voice SOUL_VOICES = one("soul_voices", Habitat.ANY, 10, 34);
    public static final Voice WARPED_CREAK = one("warped_creak", Habitat.ANY, 8, 28);
    public static final Voice WHISPER = one("cave_whisper", Habitat.ANY, 3, 9).loud(0.8f);
    public static final Voice WAIL = one("cave_wail", Habitat.HORIZON, 34, 80);
    public static final Voice STRINGS = one("cave_strings", Habitat.ANY, 14, 40).loud(0.7f);
    public static final Voice BONES = one("cave_bones", Habitat.GROUND, 8, 26);
    public static final Voice STAR_SONG = one("star_song", Habitat.HORIZON, 40, 90);
    public static final Voice VOID_SONG = one("void_song", Habitat.HORIZON, 36, 90);
    public static final Voice VOID_CHOIR = one("void_choir", Habitat.HORIZON, 30, 66);
    public static final Voice END_CALL = one("end_call", Habitat.HORIZON, 30, 80);
    public static final Voice ROCK_GRIND = one("rock_grind", Habitat.ANY, 10, 36);
    public static final Voice GLITCH = one("glitch_far", Habitat.ANY, 8, 26);
    public static final Voice WORLD_TEAR = one("world_tear", Habitat.HORIZON, 44, 100);
    public static final Voice SHARDS = one("abyss_shards", Habitat.ANY, 14, 48);
    public static final Voice ZAP = one("zap", Habitat.ANY, 4, 18);
    public static final Voice DRAGON_FAR = one("dragon_far", Habitat.HORIZON, 50, 100);
    public static final Voice CLOCK = one("clock_far", Habitat.ANY, 5, 18);
    public static final Voice BELL = one("cave_bell", Habitat.HORIZON, 40, 90).loud(0.8f);
    public static final Voice DRIP = one("cave_drip", Habitat.ANY, 4, 20);
    public static final Voice GROT_WAVE = one("cave_sea", Habitat.ANY, 12, 36);
    public static final Voice SCUTTLE = one("cave_scuttle", Habitat.GROUND, 5, 18);
    public static final Voice GROT_CREAK = one("cave_wood", Habitat.ANY, 8, 28);

    private Voices() {}

    private static Voice sing(String sound, Habitat home, int near, int far) {
        return one(sound, home, near, far);
    }

    private static Voice one(String sound, Habitat home, int near, int far) {
        return keep(sound, Voice.of(sound, home, near, far));
    }

    private static Voice keep(String name, Voice voice) {
        ALL.put(name, voice);
        return voice;
    }

    /** Die Klänge aller Stimmen (für die Prüfung: Gibt es sie wirklich?). */
    public static Map<String, Voice> all() {
        return java.util.Collections.unmodifiableMap(ALL);
    }
}
