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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BATTLE_MUSIC =
            ModGameTests.TEST_FUNCTIONS.register("battle_music", () -> AmbienceGameTests::battleMusic);

    private AmbienceGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(BIOME_AMBIENCE, WORLD_MUSIC, BATTLE_MUSIC)) {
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

    /**
     * Seit 4.0.11, die Musik der Kämpfe: Jeder Boss und Mini-Boss mit eigener Leiste (außer Schrolli mit seiner eigenen Musik) hat
     * ein Kampfthema, und jedes zugeordnete Wesen hat wirklich eine Leiste; die zehn Stücke und der Siegesklang stehen gestreamt in
     * sounds.json, mit Datei und Titel; die Stufen und der Sieg.
     */
    private static void battleMusic(GameTestHelper helper) {
        JsonObject sounds = readSoundsJson(helper);
        JsonObject en = readJson(helper, "/assets/" + KingdomsAtWar.MODID + "/lang/en_us.json");
        JsonObject de = readJson(helper, "/assets/" + KingdomsAtWar.MODID + "/lang/de_de.json");
        String prefix = "boss.kingdomsatwar.";
        Set<String> bars = new HashSet<>();
        for (String key : de.keySet()) {
            if (!key.startsWith(prefix)) {
                continue;
            }
            String rest = key.substring(prefix.length());
            boolean named = rest.endsWith(".named") && rest.indexOf('.') == rest.length() - ".named".length();
            boolean plain = rest.indexOf('.') < 0 && !de.get(key).getAsString().contains("%");
            String boss = named ? rest.substring(0, rest.length() - ".named".length()) : rest;
            if ((named || plain) && !io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.ownMusic(boss)) {
                bars.add(key);
                helper.assertTrue(io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.themeOf(key) != null,
                        "Boss ohne Kampfmusik: " + key);
            }
        }
        helper.assertTrue(bars.size() >= 60, "Zu wenige Bossleisten gefunden: " + bars.size());
        for (String boss : io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.bosses().keySet()) {
            helper.assertTrue(de.has(prefix + boss), "Kampfmusik für einen Boss ohne Leiste: " + boss);
        }
        for (String boss : io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.miniBosses().keySet()) {
            helper.assertTrue(de.has(prefix + boss + ".named"), "Kampfmusik für einen Mini-Boss ohne Leiste: " + boss);
        }
        helper.assertTrue("warrior".equals(io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.themeOf("entity.kingdomsatwar.realm_warrior.of"))
                        && io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.themeOf("boss.kingdomsatwar.schrolli") == null
                        && io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.themeOf("boss.kingdomsatwar.enraged") == null
                        && io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.themeOf("raid.kingdomsatwar.x") == null,
                "Zuordnung der Leisten falsch");
        List<String> pieces = io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.pieces();
        helper.assertTrue(pieces.size() == 13 && Set.copyOf(pieces).size() == 13, "Zwölf Stücke und ein Siegesklang erwartet: " + pieces);
        for (String piece : pieces) {
            helper.assertTrue(sounds.has(piece), "Stück fehlt in sounds.json: " + piece);
            for (JsonElement element : sounds.getAsJsonObject(piece).getAsJsonArray("sounds")) {
                JsonObject entry = element.getAsJsonObject();
                helper.assertTrue(entry.has("stream") && entry.get("stream").getAsBoolean(), "Stück wird nicht gestreamt: " + piece);
                String path = Identifier.parse(entry.get("name").getAsString()).getPath();
                helper.assertTrue(AmbienceGameTests.class.getResource("/assets/" + KingdomsAtWar.MODID + "/sounds/" + path + ".ogg") != null,
                        "Musikdatei fehlt: " + path);
                String title = KingdomsAtWar.MODID + "." + path.replace('/', '.');
                helper.assertTrue(en.has(title) && de.has(title), "Titel fehlt: " + title);
            }
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.isPiece(piece), "Stück nicht erkannt: " + piece);
        }
        helper.assertTrue(!io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.isPiece("music.nether"), "Weltmusik als Kampfmusik erkannt");
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.stage(0.8f) == 1
                        && io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.stage(0.49f) == 2
                        && io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.FALLEN < io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes.STAGE_TWO,
                "Stufen falsch");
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
        Set<String> used = new HashSet<>();
        Map<List<Object>, ResourceKey<Biome>> different = new HashMap<>();
        for (ResourceKey<Biome> biome : biomes) {
            AmbienceProfile profile = AmbienceProfiles.of(biome);
            helper.assertTrue(profile != null, "Keine Klangwelt für " + biome.identifier());
            // der Nether behält die Klangschleifen von Minecraft; dort kommen nur Stimmen dazu
            boolean nether = biome.identifier().getNamespace().equals("minecraft") && AmbienceProfiles.fallbackProfiles().get("nether").cave() == profile.cave();
            helper.assertTrue(nether || !profile.beds().isEmpty(), "Klangwelt ohne Teppich: " + biome.identifier());
            helper.assertTrue(profile.spots().size() >= 2, "Klangwelt fast ohne Stimmen: " + biome.identifier());
            for (AmbienceProfile.Bed bed : profile.beds()) {
                helper.assertTrue((bed.around() ? AmbientSounds.LOOPS : AmbientSounds.BEDS).contains(bed.sound()), "Unbekannter Teppich " + bed.sound() + " in " + biome.identifier());
                helper.assertTrue(bed.volume() > 0.0f && bed.volume() <= 1.0f, "Lautstärke außerhalb 0–1: " + bed.sound());
                used.add(bed.sound());
            }
            Set<Object> voices = new HashSet<>();
            for (AmbienceProfile.Spot spot : profile.spots()) {
                helper.assertTrue(AmbientSounds.SPOTS.contains(spot.sound()) || AmbientSounds.LOOPS.contains(spot.sound()), "Unbekannte Stimme " + spot.sound() + " in " + biome.identifier());
                helper.assertTrue(spot.voice().near() < spot.voice().far() && spot.perMinute() > 0.0f, "Stimme falsch eingestellt: " + spot.sound());
                helper.assertTrue(voices.add(spot.voice()), "Stimme doppelt: " + spot.sound() + " in " + biome.identifier());
            }
            // seit 2.0 klingt jedes Biom anders
            ResourceKey<Biome> twin = different.put(List.of(profile.beds(), profile.spots(), profile.cave()), biome);
            helper.assertTrue(twin == null, "Zwei Biome klingen gleich: " + biome.identifier() + " und " + (twin == null ? "" : twin.identifier()));
        }
        for (String bed : AmbientSounds.BEDS) {
            helper.assertTrue(used.contains(bed), "Teppich wird nirgends gespielt: " + bed);
        }
        // seit 0.79 ist jedes Biom zu hören: Wer keine eigene Klangwelt hat (fremde Mods), bekommt eine nach seinen Merkmalen; die Biome von
        // Minecraft und der Mod haben seit 2.0 alle eine eigene, auch die des Nethers
        helper.assertTrue(AmbienceProfiles.fallbackProfiles().size() == 11
                        && AmbienceProfiles.fallbackProfiles().values().stream().noneMatch(java.util.Objects::isNull),
                "Klangwelten nach Merkmalen unvollständig: " + AmbienceProfiles.fallbackProfiles().keySet());
        List<String> without = new ArrayList<>();
        helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME).listElements().forEach(biome -> {
            helper.assertTrue(AmbienceProfiles.of(biome) != null, "Klangwelt fehlt: " + biome.key().identifier());
            if (AmbienceProfiles.of(biome.key()) == null && !biome.key().identifier().getPath().equals("the_void")) {
                without.add(biome.key().identifier().toString());
            }
        });
        helper.assertTrue(without.isEmpty(), "Biome ohne eigene Klangwelt: " + without);
        // jedes Klangereignis ist angemeldet und steht mit seinen Dateien in sounds.json
        JsonObject sounds = readSoundsJson(helper);
        List<String> events = new ArrayList<>();
        AmbientSounds.BEDS.forEach(b -> events.add("ambient.bed." + b));
        AmbientSounds.LOOPS.forEach(l -> events.add("ambient.loop." + l));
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
