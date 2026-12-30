package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Klangereignisse der Umgebungsklänge (erzeugt von tools/audio/ambience.py – nicht von Hand ändern): Teppiche der Fantasiewelten
 * ({@code ambient.bed.*}, beidohrig), echte Schleifen, die einen Ort haben ({@code ambient.loop.*}: Wind, Wasser, Regen, Grillen …), und
 * Einzelklänge ({@code ambient.spot.*}). Welche wo erklingen, steht in {@code world.ambience}: {@code Voices} und {@code AmbienceProfiles}.
 */
public final class AmbientSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, KingdomsAtWar.MODID);
    public static final List<String> BEDS = List.of(
            "storm_charge", "deep_water", "magic_grove", "earth_rumble", "shadow_forest", "shadow_wastes",
            "shadow_crystal", "shadow_marsh", "shadow_peaks", "shadow_glimmer", "shadow_sea", "shadow_isles",
            "shadow_depths", "whispers", "void_hum", "void_wind", "void_crystal", "void_stardust",
            "void_ruins", "void_remnants", "abyss_chaos");
    public static final List<String> LOOPS = List.of(
            "wind_light", "wind_leaves", "wind_bamboo", "wind_desert", "wind_rocks", "wind_snow",
            "wind_howl", "wind_sea", "wind_grass", "stream", "river", "waterfall",
            "surf_gentle", "surf_heavy", "lapping", "sea_cave", "rain_light", "rain_heavy",
            "rain_leaves", "rain_roof", "rain_metal", "rain_glass", "rain_tent", "rain_water",
            "crickets_night", "crickets_field", "crickets_warm", "cicadas", "frogs", "frogs_deep",
            "bees", "bee", "bumblebee", "fly", "flies", "beetle",
            "birds_far", "jungle_far", "gulls_far", "fire", "lava", "cave_draft",
            "cave_deep", "cave_dread", "drips", "reef");
    public static final List<String> SPOTS = List.of(
            "bird_blackbird", "bird_tit", "bird_finch", "bird_cuckoo", "woodpecker", "bird_owl",
            "bird_crow", "bird_gull", "wolf_howl", "wood_creak", "twig_snap", "ice_crack",
            "ice_creak", "pebbles", "steam_vent", "thunder_far", "zap", "bog_burp",
            "whale_far", "sparkle", "shadow_call", "soul_wail", "crystal_chime", "star_song",
            "rock_grind", "glitch_far", "void_choir", "world_tear", "dragon_far", "dragon_wings",
            "fireflies", "amethyst", "soul_voices", "basalt", "thunder", "dolphin",
            "frog", "whale", "pale_moss", "warped_creak", "leaves_rustle", "grass_wind",
            "sand_wind", "desert_brush", "parrot", "bees", "goat", "eyeblossom",
            "turtle", "water_flow", "bubbles", "fox", "bird_songthrush", "bird_robin",
            "bird_wren", "bird_warbler", "bird_blackcap", "bird_whitethroat", "bird_redstart", "bird_pipit",
            "bird_chough", "bird_starling", "bird_dove", "bird_greenwoodpecker", "bird_reedbunting", "bird_woodthrush",
            "bird_cardinal", "bird_jay", "bird_raven", "bird_rooks", "bird_magpie", "bird_goose",
            "bird_duck", "bird_quail", "bird_peacock", "bird_parrot", "bird_jungle", "bird_canary",
            "bird_vulture", "cricket", "grasshopper", "cicada", "frog_water", "frog_deep",
            "coyote", "squirrel", "snake_rattle", "hyena", "monkey", "jaguar_far",
            "elephant_far", "snake_hiss", "lion_far", "seal", "undergrowth", "leaves_dry",
            "snow_slide", "ice_sing", "fish_jump", "water_plop", "tree_drip", "wing_small",
            "wing_flock", "wing_large", "bat_wings", "bat_squeak", "cave_drip", "cave_trickle",
            "cave_gurgle", "cave_pebble", "cave_wind", "cave_rockfall", "cave_scuttle", "cave_cricket",
            "cave_rat", "cave_frog", "cave_steps", "cave_knock", "cave_whisper", "cave_breath",
            "cave_growl", "cave_snore", "cave_wail", "cave_dread", "cave_strings", "cave_drum",
            "cave_bell", "cave_rumble", "cave_collapse", "cave_roar_far", "cave_bones", "cave_scrape",
            "cave_pick", "cave_sand", "cave_wood", "cave_ice", "cave_sea", "cave_crystal",
            "lava_glug", "fae_bird", "fae_chime", "shadow_owl", "shadow_raven", "void_song",
            "end_call", "abyss_shards", "nether_groan", "clock_far");
    /** Untertitel der Einzelklänge: Englisch, Deutsch. */
    public static final Map<String, List<String>> SUBTITLES = Map.ofEntries(
            Map.entry("bird_blackbird", List.of("Blackbird sings", "Amsel singt")),
            Map.entry("bird_tit", List.of("Blue tit calls", "Blaumeise ruft")),
            Map.entry("bird_finch", List.of("Chaffinch sings", "Buchfink schmettert")),
            Map.entry("bird_cuckoo", List.of("Cuckoo calls", "Kuckuck ruft")),
            Map.entry("woodpecker", List.of("Woodpecker drums", "Specht trommelt")),
            Map.entry("bird_owl", List.of("Owl hoots", "Eule ruft")),
            Map.entry("bird_crow", List.of("Crow caws", "Krähe krächzt")),
            Map.entry("bird_gull", List.of("Gull cries", "Möwe kreischt")),
            Map.entry("wolf_howl", List.of("Distant wolf howls", "Wolf heult in der Ferne")),
            Map.entry("wood_creak", List.of("Tree creaks", "Baum knarrt")),
            Map.entry("twig_snap", List.of("Twig snaps", "Ast knackt")),
            Map.entry("ice_crack", List.of("Ice cracks", "Eis knackt")),
            Map.entry("ice_creak", List.of("Ice groans", "Eis ächzt")),
            Map.entry("pebbles", List.of("Pebbles fall", "Steine rieseln")),
            Map.entry("steam_vent", List.of("Vent hisses", "Glutspalte faucht")),
            Map.entry("thunder_far", List.of("Distant thunder", "Donner in der Ferne")),
            Map.entry("zap", List.of("Sparks crackle", "Funken knistern")),
            Map.entry("bog_burp", List.of("The bog gurgles", "Das Moor gluckst")),
            Map.entry("whale_far", List.of("A humpback whale sings", "Ein Buckelwal singt")),
            Map.entry("sparkle", List.of("Chimes sparkle", "Glöckchen funkeln")),
            Map.entry("shadow_call", List.of("Shadow bird wails", "Schattenvogel klagt")),
            Map.entry("soul_wail", List.of("Souls wail", "Seelen klagen")),
            Map.entry("crystal_chime", List.of("Crystal chimes", "Kristall singt")),
            Map.entry("star_song", List.of("Distant star ray song", "Sternenrochen singt in der Ferne")),
            Map.entry("rock_grind", List.of("Rock grinds on rock", "Fels schabt auf Fels")),
            Map.entry("glitch_far", List.of("Something glitches", "Etwas flackert")),
            Map.entry("void_choir", List.of("A distant choir", "Ein ferner Chor")),
            Map.entry("world_tear", List.of("The world tears in the distance", "Die Welt reißt in der Ferne")),
            Map.entry("dragon_far", List.of("Distant dragon roar", "Drache brüllt in der Ferne")),
            Map.entry("dragon_wings", List.of("Great wings beat", "Schwingen rauschen")),
            Map.entry("fireflies", List.of("Fireflies buzz", "Glühwürmchen summen")),
            Map.entry("amethyst", List.of("Crystal resonates", "Kristall schwingt")),
            Map.entry("soul_voices", List.of("Voices", "Stimmen")),
            Map.entry("basalt", List.of("Rock crumbles", "Fels bröckelt")),
            Map.entry("thunder", List.of("Thunder rolls", "Donnergrollen")),
            Map.entry("dolphin", List.of("Dolphin whistles", "Delfin pfeift")),
            Map.entry("frog", List.of("Tree frog croaks", "Laubfrosch quakt")),
            Map.entry("whale", List.of("Whale song", "Walgesang")),
            Map.entry("pale_moss", List.of("Something rustles", "Etwas raschelt")),
            Map.entry("warped_creak", List.of("Shadow wood creaks", "Schattenholz knarrt")),
            Map.entry("leaves_rustle", List.of("Leaves rustle", "Blätter rascheln")),
            Map.entry("grass_wind", List.of("Wind in the grass", "Wind streicht durchs Gras")),
            Map.entry("sand_wind", List.of("Sand trickles", "Sand rieselt")),
            Map.entry("desert_brush", List.of("Dry brush rustles", "Trockenes Gestrüpp raschelt")),
            Map.entry("parrot", List.of("Parrot calls", "Papagei ruft")),
            Map.entry("bees", List.of("Bees buzz", "Bienen summen")),
            Map.entry("goat", List.of("Distant goat bleats", "Ziege meckert in der Ferne")),
            Map.entry("eyeblossom", List.of("Eyeblossoms whisper", "Augenblüten wispern")),
            Map.entry("turtle", List.of("Turtle chirps", "Schildkröte fiept")),
            Map.entry("water_flow", List.of("Water burbles", "Wasser plätschert")),
            Map.entry("bubbles", List.of("Bubbles rise", "Blasen steigen auf")),
            Map.entry("fox", List.of("Distant fox yips", "Fuchs keckert in der Ferne")),
            Map.entry("bird_songthrush", List.of("Song thrush sings", "Singdrossel singt")),
            Map.entry("bird_robin", List.of("Robin sings", "Rotkehlchen perlt")),
            Map.entry("bird_wren", List.of("Wren sings", "Zaunkönig schmettert")),
            Map.entry("bird_warbler", List.of("Chiffchaff sings", "Zilpzalp ruft seinen Namen")),
            Map.entry("bird_blackcap", List.of("Blackcap warbles", "Mönchsgrasmücke plaudert")),
            Map.entry("bird_whitethroat", List.of("Whitethroat scolds", "Grasmücke zetert im Gestrüpp")),
            Map.entry("bird_redstart", List.of("Redstart calls from the rocks", "Rotschwanz knirscht vom Fels")),
            Map.entry("bird_pipit", List.of("Water pipit sings", "Bergpieper steigt singend auf")),
            Map.entry("bird_chough", List.of("Alpine chough whistles", "Alpendohle pfeift")),
            Map.entry("bird_starling", List.of("Starlings chatter", "Stare schwatzen")),
            Map.entry("bird_dove", List.of("Collared dove coos", "Türkentaube gurrt")),
            Map.entry("bird_greenwoodpecker", List.of("Green woodpecker laughs", "Grünspecht lacht")),
            Map.entry("bird_reedbunting", List.of("Reed bunting calls", "Rohrammer ruft")),
            Map.entry("bird_woodthrush", List.of("Wood thrush flutes", "Walddrossel flötet")),
            Map.entry("bird_cardinal", List.of("Cardinal whistles", "Kardinal pfeift")),
            Map.entry("bird_jay", List.of("Jay calls", "Häher warnt")),
            Map.entry("bird_raven", List.of("Raven croaks", "Rabe ruft dunkel")),
            Map.entry("bird_rooks", List.of("Rooks quarrel", "Saatkrähen streiten")),
            Map.entry("bird_magpie", List.of("Magpie rattles", "Elster schackert")),
            Map.entry("bird_goose", List.of("Geese honk", "Graugänse rufen")),
            Map.entry("bird_duck", List.of("Duck quacks", "Ente quakt")),
            Map.entry("bird_quail", List.of("Quail calls", "Wachtel schlägt")),
            Map.entry("bird_peacock", List.of("Peacock cries", "Pfau schreit")),
            Map.entry("bird_parrot", List.of("Parrots squabble", "Papageien zanken")),
            Map.entry("bird_jungle", List.of("A rainforest bird calls", "Ein Regenwaldvogel ruft")),
            Map.entry("bird_canary", List.of("A small songbird trills", "Ein kleiner Sänger trillert")),
            Map.entry("bird_vulture", List.of("A vulture rasps", "Ein Geier krächzt")),
            Map.entry("cricket", List.of("Cricket chirps", "Grille zirpt")),
            Map.entry("grasshopper", List.of("Grasshopper rasps", "Heuschrecke schnarrt")),
            Map.entry("cicada", List.of("Cicada rasps in a tree", "Zikade sägt im Baum")),
            Map.entry("frog_water", List.of("Water frogs cackle", "Wasserfrösche keckern")),
            Map.entry("frog_deep", List.of("A toad calls from the pool", "Eine Unke ruft aus dem Tümpel")),
            Map.entry("coyote", List.of("Distant coyote yips", "Kojote jault in der Ferne")),
            Map.entry("squirrel", List.of("Squirrel chatters", "Eichhörnchen schimpft")),
            Map.entry("snake_rattle", List.of("Rattlesnake rattles", "Klapperschlange warnt")),
            Map.entry("hyena", List.of("Hyena laughs in the night", "Hyäne lacht in der Nacht")),
            Map.entry("monkey", List.of("Monkeys chatter in the canopy", "Affen zetern in den Kronen")),
            Map.entry("jaguar_far", List.of("A big cat rasps in the night", "Eine große Katze sägt in der Nacht")),
            Map.entry("elephant_far", List.of("An elephant trumpets far away", "Ein Elefant trompetet in der Ferne")),
            Map.entry("snake_hiss", List.of("A snake hisses", "Eine Schlange zischt")),
            Map.entry("lion_far", List.of("A lion roars far off", "Ein Löwe brüllt weit draußen")),
            Map.entry("seal", List.of("Seals bark", "Robben bellen")),
            Map.entry("undergrowth", List.of("Something rustles in the undergrowth", "Etwas raschelt im Unterholz")),
            Map.entry("leaves_dry", List.of("Dry leaves tumble", "Trockenes Laub weht")),
            Map.entry("snow_slide", List.of("Snow slides off a branch", "Schnee rutscht vom Ast")),
            Map.entry("ice_sing", List.of("The ice sings", "Das Eis singt")),
            Map.entry("fish_jump", List.of("A fish jumps", "Ein Fisch springt")),
            Map.entry("water_plop", List.of("Something plops into the water", "Es plumpst ins Wasser")),
            Map.entry("tree_drip", List.of("Drops fall from the leaves", "Es tropft von den Blättern")),
            Map.entry("wing_small", List.of("Small wings whir past", "Flügel schwirren vorbei")),
            Map.entry("wing_flock", List.of("A flock passes", "Ein Schwarm zieht vorbei")),
            Map.entry("wing_large", List.of("Heavy wings beat", "Schwere Flügel schlagen")),
            Map.entry("bat_wings", List.of("Bats flutter past", "Fledermäuse flattern vorbei")),
            Map.entry("bat_squeak", List.of("Bats squeak", "Fledermäuse fiepen")),
            Map.entry("cave_drip", List.of("A drop falls", "Ein Tropfen fällt")),
            Map.entry("cave_trickle", List.of("Water trickles through the rock", "Wasser rinnt durch den Fels")),
            Map.entry("cave_gurgle", List.of("The rock gurgles", "Es gluckst im Gestein")),
            Map.entry("cave_pebble", List.of("A stone comes loose", "Ein Stein löst sich")),
            Map.entry("cave_wind", List.of("A draught howls through the tunnels", "Ein Luftzug heult durch die Gänge")),
            Map.entry("cave_rockfall", List.of("Rubble tumbles in a passage", "Geröll poltert in einem Gang")),
            Map.entry("cave_scuttle", List.of("Something scuttles over the rock", "Etwas krabbelt über den Fels")),
            Map.entry("cave_cricket", List.of("A cave cricket chirps", "Eine Höhlengrille zirpt")),
            Map.entry("cave_rat", List.of("A rat squeaks", "Eine Ratte quiekt")),
            Map.entry("cave_frog", List.of("An olm croaks in the dark", "Ein Grottenolm quakt")),
            Map.entry("cave_steps", List.of("Footsteps in the distance", "Schritte in der Ferne")),
            Map.entry("cave_knock", List.of("Something knocks inside the rock", "Es klopft im Fels")),
            Map.entry("cave_whisper", List.of("Someone whispers", "Jemand flüstert")),
            Map.entry("cave_breath", List.of("Something breathes beside you", "Etwas atmet neben dir")),
            Map.entry("cave_growl", List.of("A growl from the dark", "Ein Knurren aus dem Dunkel")),
            Map.entry("cave_snore", List.of("Something large is snoring", "Etwas Großes schnarcht")),
            Map.entry("cave_wail", List.of("A wail in the deep", "Ein Klagen in der Tiefe")),
            Map.entry("cave_dread", List.of("The darkness swells", "Die Dunkelheit schwillt an")),
            Map.entry("cave_strings", List.of("Something is here", "Etwas ist hier")),
            Map.entry("cave_drum", List.of("Drums in the deep", "Trommeln in der Tiefe")),
            Map.entry("cave_bell", List.of("A sunken bell tolls", "Eine versunkene Glocke schlägt")),
            Map.entry("cave_rumble", List.of("The mountain rumbles", "Der Berg grollt")),
            Map.entry("cave_collapse", List.of("Far off, a tunnel collapses", "Weit weg stürzt ein Gang ein")),
            Map.entry("cave_roar_far", List.of("A roar echoes through the deep", "Ein Brüllen hallt durch die Tiefe")),
            Map.entry("cave_bones", List.of("Bones rattle in the dark", "Knochen klappern im Dunkeln")),
            Map.entry("cave_scrape", List.of("Something drags across the stone", "Etwas schleift über den Stein")),
            Map.entry("cave_pick", List.of("Someone mines, far away", "Jemand schlägt Stein, weit weg")),
            Map.entry("cave_sand", List.of("Sand trickles from the ceiling", "Sand rieselt von der Decke")),
            Map.entry("cave_wood", List.of("Mine timbers groan", "Grubenholz ächzt")),
            Map.entry("cave_ice", List.of("Ice shifts inside the mountain", "Das Eis im Berg arbeitet")),
            Map.entry("cave_sea", List.of("The sea surges into the rock", "Das Meer drückt in den Fels")),
            Map.entry("cave_crystal", List.of("Crystals ring softly", "Kristalle singen leise")),
            Map.entry("lava_glug", List.of("Lava bubbles", "Lava blubbert")),
            Map.entry("fae_bird", List.of("A fae bird flutes", "Ein Feenvogel flötet")),
            Map.entry("fae_chime", List.of("Chimes ring in the wind", "Glöckchen klingen im Wind")),
            Map.entry("shadow_owl", List.of("Something calls like an owl", "Etwas ruft wie eine Eule")),
            Map.entry("shadow_raven", List.of("A shadow raven croaks", "Ein Schattenrabe krächzt")),
            Map.entry("void_song", List.of("A song without a singer", "Ein Gesang ohne Sänger")),
            Map.entry("end_call", List.of("A call out of nowhere", "Ein Ruf aus dem Nichts")),
            Map.entry("abyss_shards", List.of("Shards of the world clatter", "Scherben der Welt klirren")),
            Map.entry("nether_groan", List.of("The Nether groans", "Der Nether stöhnt")),
            Map.entry("clock_far", List.of("Clockwork ticks", "Ein Uhrwerk tickt"))
    );
    private static final Map<String, DeferredHolder<SoundEvent, SoundEvent>> EVENTS = new LinkedHashMap<>();

    static {
        for (String bed : BEDS) {
            register("ambient.bed." + bed);
        }
        for (String loop : LOOPS) {
            register("ambient.loop." + loop);
        }
        for (String spot : SPOTS) {
            register("ambient.spot." + spot);
        }
    }

    private AmbientSounds() {}

    private static void register(String id) {
        EVENTS.put(id, SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(KingdomsAtWar.id(id))));
    }

    /** Ein Teppich (Schleife). */
    public static SoundEvent bed(String name) {
        return EVENTS.get("ambient.bed." + name).get();
    }

    /** Eine Schleife mit einem Ort (einohrig). */
    public static SoundEvent loop(String name) {
        return EVENTS.get("ambient.loop." + name).get();
    }

    /** Ein Satz Einzelklänge. */
    public static SoundEvent spot(String name) {
        return EVENTS.get("ambient.spot." + name).get();
    }

    /** Gibt es dieses Ereignis? (für Tests) */
    public static boolean has(String id) {
        return EVENTS.containsKey(id);
    }
}
