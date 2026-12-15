package io.github.sirschrolli.kingdomsatwar.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.AmbientSounds;
import io.github.sirschrolli.kingdomsatwar.shadow.ShadowBiomes;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AmbienceProfile;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AmbienceProfiles;
import io.github.sirschrolli.kingdomsatwar.worldgen.ModBiomes;
import io.github.sirschrolli.kingdomsatwar.worldgen.overworld.OverworldBiomes;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Prüft die Klangwelten der Biome: jedes eigene Biom hat eine, und jeder Klang darin gibt es wirklich. */
final class AmbienceGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BIOME_AMBIENCE =
            ModGameTests.TEST_FUNCTIONS.register("biome_ambience", () -> AmbienceGameTests::biomeAmbience);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORLD_MUSIC =
            ModGameTests.TEST_FUNCTIONS.register("world_music", () -> AmbienceGameTests::worldMusic);

    private AmbienceGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(BIOME_AMBIENCE, WORLD_MUSIC)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 100, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /**
     * Seit 4.0.10, die Musik der Welten: Oberwelt (Tag und Nacht), Nether, End und die fünf Welten der Mod haben ein eigenes
     * Stück; jedes steht gestreamt in sounds.json, seine Datei liegt bei und es hat einen Titel für die Anzeige „Jetzt läuft“.
     * Der Wechsel mit Minecraft: das erste Stück einer Welt ist ihr eigenes, danach in den Welten der Mod jedes zweite, in der
     * Oberwelt jedes dritte.
     */
    private static void worldMusic(GameTestHelper helper) {
        var themes = io.github.sirschrolli.kingdomsatwar.world.music.WorldMusicThemes.THEMES;
        ResourceKey<Level> shadow = io.github.sirschrolli.kingdomsatwar.world.ShadowGate.SHADOW_WORLD;
        Set<ResourceKey<Level>> worlds = Set.of(Level.OVERWORLD, Level.NETHER, Level.END, shadow,
                io.github.sirschrolli.kingdomsatwar.voidrealm.VoidGate.THE_VOID, io.github.sirschrolli.kingdomsatwar.fae.FaeGate.FAE_REALM,
                io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension.LEVEL, io.github.sirschrolli.kingdomsatwar.abyss.AbyssGate.THE_ABYSS);
        helper.assertTrue(themes.keySet().equals(worlds), "Welten mit eigener Musik: " + themes.keySet());
        JsonObject sounds = readSoundsJson(helper);
        JsonObject en = readJson(helper, "/assets/" + KingdomsAtWar.MODID + "/lang/en_us.json");
        JsonObject de = readJson(helper, "/assets/" + KingdomsAtWar.MODID + "/lang/de_de.json");
        List<String> pieces = io.github.sirschrolli.kingdomsatwar.world.music.WorldMusicThemes.pieces();
        helper.assertTrue(pieces.size() == 9 && Set.copyOf(pieces).size() == 9, "Neun verschiedene Stücke erwartet: " + pieces);
        List<String> all = new ArrayList<>(pieces);
        all.addAll(List.of("music.creation", "music.creation_battle", "music.creation_true", "music.creation_almighty"));
        for (String piece : all) {
            helper.assertTrue(sounds.has(piece), "Stück fehlt in sounds.json: " + piece);
            for (JsonElement element : sounds.getAsJsonObject(piece).getAsJsonArray("sounds")) {
                JsonObject entry = element.getAsJsonObject();
                helper.assertTrue(entry.has("stream") && entry.get("stream").getAsBoolean(), "Stück wird nicht gestreamt: " + piece);
                String path = Identifier.parse(entry.get("name").getAsString()).getPath();
                String file = "/assets/" + KingdomsAtWar.MODID + "/sounds/" + path + ".ogg";
                helper.assertTrue(AmbienceGameTests.class.getResource(file) != null, "Musikdatei fehlt: " + file);
                String title = KingdomsAtWar.MODID + "." + path.replace('/', '.');
                helper.assertTrue(en.has(title) && de.has(title), "Titel für „Jetzt läuft“ fehlt: " + title);
            }
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.world.music.WorldMusicThemes.isPiece(KingdomsAtWar.id(piece))
                    == pieces.contains(piece), "Stück falsch erkannt: " + piece);
        }
        var overworld = themes.get(Level.OVERWORLD);
        helper.assertTrue("music.overworld_day".equals(overworld.pick(false)) && "music.overworld_night".equals(overworld.pick(true))
                && overworld.keepUnderwater(), "Oberwelt: Tag- und Nachtstück");
        helper.assertTrue("music.nether".equals(themes.get(Level.NETHER).pick(true)), "Nether: ein Stück für Tag und Nacht");
        var rotation = new io.github.sirschrolli.kingdomsatwar.world.music.WorldMusicThemes.Rotation();
        var shadowTheme = themes.get(shadow);
        helper.assertTrue(rotation.ownTurn(shadow, shadowTheme), "Das erste Stück einer Welt ist ihr eigenes");
        rotation.started(shadow, true);
        helper.assertTrue(!rotation.ownTurn(shadow, shadowTheme), "Nach dem eigenen Stück eines von Minecraft");
        rotation.started(shadow, false);
        helper.assertTrue(rotation.ownTurn(shadow, shadowTheme), "In den Welten der Mod jedes zweite Stück");
        rotation.started(Level.OVERWORLD, true);
        rotation.started(Level.OVERWORLD, false);
        helper.assertTrue(!rotation.ownTurn(Level.OVERWORLD, overworld), "In der Oberwelt erst nach zwei Stücken von Minecraft");
        rotation.started(Level.OVERWORLD, false);
        helper.assertTrue(rotation.ownTurn(Level.OVERWORLD, overworld), "In der Oberwelt jedes dritte Stück");
        helper.assertTrue(rotation.ownTurn(Level.END, themes.get(Level.END)), "Jede Welt zählt für sich");
        helper.succeed();
    }

    private static JsonObject readJson(GameTestHelper helper, String resource) {
        try (InputStream in = AmbienceGameTests.class.getResourceAsStream(resource)) {
            helper.assertTrue(in != null, resource + " fehlt");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void biomeAmbience(GameTestHelper helper) {
        List<ResourceKey<Biome>> biomes = new ArrayList<>(OverworldBiomes.ALL);
        biomes.addAll(ModBiomes.NESTS);
        biomes.addAll(ShadowBiomes.ALL);
        biomes.addAll(io.github.sirschrolli.kingdomsatwar.voidrealm.VoidBiomes.ALL);
        biomes.addAll(io.github.sirschrolli.kingdomsatwar.fae.FaeBiomes.ALL);
        biomes.addAll(io.github.sirschrolli.kingdomsatwar.abyss.AbyssBiomes.ALL);
        biomes.addAll(io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerBiomes.ALL);
        // seit 0.61 haben auch die Standard-Biome der Oberwelt eine Klangwelt
        biomes.addAll(AmbienceProfiles.STANDARD);
        // seit 0.79 auch das End, das Tiefe Dunkel und die Kampfdimensionen
        biomes.addAll(AmbienceProfiles.EXTRA);
        biomes.add(io.github.sirschrolli.kingdomsatwar.arena.ArcaneSphere.BIOME);
        biomes.add(io.github.sirschrolli.kingdomsatwar.mirror.MirrorRealm.BIOME);
        // seit 3.2.5 die Welten der Dungeons (sonst spielten dort die Vögel des Graslands)
        for (io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme theme : io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme.values()) {
            biomes.add(theme.biome());
        }
        for (io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind kind : io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind.values()) {
            biomes.add(kind.biome());
        }
        helper.assertTrue(AmbienceProfiles.all().keySet().containsAll(biomes) && biomes.containsAll(AmbienceProfiles.all().keySet()),
                "Klangwelten und Biomlisten passen nicht zusammen");
        Set<String> usedBeds = new HashSet<>();
        for (ResourceKey<Biome> biome : biomes) {
            AmbienceProfile profile = AmbienceProfiles.of(biome);
            helper.assertTrue(profile != null, "Keine Klangwelt für " + biome.identifier());
            helper.assertTrue(!profile.beds().isEmpty() && !profile.spots().isEmpty(), "Klangwelt ohne Teppich oder Einzelklänge: " + biome.identifier());
            for (AmbienceProfile.Bed bed : profile.beds()) {
                helper.assertTrue(AmbientSounds.BEDS.contains(bed.sound()), "Unbekannter Teppich " + bed.sound() + " in " + biome.identifier());
                helper.assertTrue(bed.volume() > 0.0f && bed.volume() <= 1.0f, "Lautstärke außerhalb 0–1: " + bed.sound());
                usedBeds.add(bed.sound());
            }
            for (AmbienceProfile.Spot spot : profile.spots()) {
                helper.assertTrue(AmbientSounds.SPOTS.contains(spot.sound()), "Unbekannter Einzelklang " + spot.sound() + " in " + biome.identifier());
                helper.assertTrue(spot.near() < spot.far() && spot.perMinute() > 0.0f, "Einzelklang falsch eingestellt: " + spot.sound());
            }
        }
        for (String bed : AmbientSounds.BEDS) {
            helper.assertTrue(usedBeds.contains(bed), "Teppich wird nirgends gespielt: " + bed);
        }
        // seit 0.79 ist jedes Biom zu hören: Wer keine eigene Klangwelt hat, bekommt eine nach seinen Merkmalen – nur der
        // Nether bleibt bei Minecraft
        helper.assertTrue(AmbienceProfiles.fallbackProfiles().size() == 9
                        && AmbienceProfiles.fallbackProfiles().values().stream().noneMatch(java.util.Objects::isNull),
                "Klangwelten nach Merkmalen unvollständig: " + AmbienceProfiles.fallbackProfiles().keySet());
        helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME).listElements().forEach(biome -> {
            boolean nether = biome.is(net.minecraft.tags.BiomeTags.IS_NETHER);
            helper.assertTrue((AmbienceProfiles.of(biome) != null) != nether, "Klangwelt fehlt (oder im Nether zu viel): " + biome.key().identifier());
        });
        // jedes Klangereignis ist angemeldet und steht mit seinen Dateien in sounds.json
        JsonObject sounds = readSoundsJson(helper);
        List<String> events = new ArrayList<>();
        AmbientSounds.BEDS.forEach(b -> events.add("ambient.bed." + b));
        AmbientSounds.SPOTS.forEach(s -> events.add("ambient.spot." + s));
        for (String event : events) {
            helper.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(KingdomsAtWar.id(event)), "Klangereignis nicht angemeldet: " + event);
            helper.assertTrue(sounds.has(event), "Klangereignis fehlt in sounds.json: " + event);
            for (JsonElement entry : sounds.getAsJsonObject(event).getAsJsonArray("sounds")) {
                String name = entry.isJsonObject() ? entry.getAsJsonObject().get("name").getAsString() : entry.getAsString();
                if (name.startsWith(KingdomsAtWar.MODID + ":")) {
                    String file = "/assets/" + KingdomsAtWar.MODID + "/sounds/" + name.substring(KingdomsAtWar.MODID.length() + 1) + ".ogg";
                    helper.assertTrue(AmbienceGameTests.class.getResource(file) != null, "Klangdatei fehlt: " + file);
                }
            }
            if (event.startsWith("ambient.spot.")) {
                helper.assertTrue(AmbientSounds.SUBTITLES.containsKey(event.substring("ambient.spot.".length())), "Untertitel fehlt: " + event);
            }
        }
        helper.succeed();
    }

    private static JsonObject readSoundsJson(GameTestHelper helper) {
        try (InputStream in = AmbienceGameTests.class.getResourceAsStream("/assets/" + KingdomsAtWar.MODID + "/sounds.json")) {
            helper.assertTrue(in != null, "sounds.json fehlt");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
