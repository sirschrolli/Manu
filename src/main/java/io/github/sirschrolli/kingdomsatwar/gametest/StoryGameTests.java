package io.github.sirschrolli.kingdomsatwar.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.story.Chapter;
import io.github.sirschrolli.kingdomsatwar.story.ChronicleData;
import io.github.sirschrolli.kingdomsatwar.story.Moments;
import io.github.sirschrolli.kingdomsatwar.story.Story;
import io.github.sirschrolli.kingdomsatwar.story.StoryGate;
import io.github.sirschrolli.kingdomsatwar.story.StoryProgress;
import io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag;
import io.github.sirschrolli.kingdomsatwar.world.SealState;
import io.github.sirschrolli.kingdomsatwar.world.music.BattleThemes;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die Geschichte „Das Siegel“ von vorn bis hinten (seit 1.0 Beta 17): Jeder Stand führt ins richtige Kapitel, ältere Spielstände laufen
 * weiter, jede Karte und jede Seite hat ihre Texte, und der Erzähler sagt nie etwas, das es nicht gibt.
 */
final class StoryGameTests {
    private static final Identifier PLATFORM = KingdomsAtWar.id("test_platform");
    private static final Set<Flag> GATE = EnumSet.of(Flag.RECRUITED, Flag.TOWN_FOUNDED, Flag.FOUND_CIRCLE);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAPTERS = test("story_chapters", StoryGameTests::chapters);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SAVES = test("story_saves", StoryGameTests::saves);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TEXTS = test("story_texts", StoryGameTests::texts);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> INTRO = test("story_intro", StoryGameTests::intro);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORDER = test("story_order", StoryGameTests::order);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLAYER = test("story_player", StoryGameTests::player);

    private StoryGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> function) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> function);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(CHAPTERS, SAVES, TEXTS, INTRO, ORDER, PLAYER)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, PLATFORM, 100, 0, true, Rotation.NONE, false, 1, 1, false, 0)));
        }
    }

    // =====================================================================================
    // Der rote Faden
    // =====================================================================================

    private static void expect(GameTestHelper helper, String what, Chapter expected, Set<Flag> flags, boolean broken, int inserted, int defeated) {
        Chapter chapter = Story.chapter(flags::contains, broken, inserted, defeated);
        helper.assertTrue(chapter == expected, what + ": Kapitel " + chapter + " statt " + expected);
    }

    private static Set<Flag> with(Set<Flag> base, Flag... more) {
        EnumSet<Flag> set = base.isEmpty() ? EnumSet.noneOf(Flag.class) : EnumSet.copyOf(base);
        set.addAll(List.of(more));
        return set;
    }

    /** Ein ganzer Durchlauf, Schritt für Schritt, und die Abkürzungen, die Spieler nehmen können. */
    private static void chapters(GameTestHelper helper) {
        Set<Flag> none = EnumSet.noneOf(Flag.class);
        expect(helper, "neue Welt", Chapter.KINGDOM, none, false, 0, 0);
        expect(helper, "nur Siedlung gegründet", Chapter.KINGDOM, with(none, Flag.TOWN_FOUNDED), false, 0, 0);
        expect(helper, "nur einen Getreuen, keine Siedlung", Chapter.KINGDOM, with(none, Flag.RECRUITED), false, 0, 0);
        expect(helper, "Kreis gesehen, bevor das Königreich steht", Chapter.KINGDOM, with(none, Flag.TOWN_FOUNDED, Flag.SAW_CIRCLE), false, 0, 0);
        expect(helper, "erster Getreuer", Chapter.CHRONICLE, with(none, Flag.TOWN_FOUNDED, Flag.RECRUITED), false, 0, 0);
        expect(helper, "Drache vor dem Siegelkreis besiegt", Chapter.CHRONICLE, with(none, Flag.RECRUITED), false, 0, 1);
        for (int defeated = 0; defeated <= 6; defeated++) {
            Chapter chapter = Chapter.values()[Chapter.DRAGON_1.ordinal() + Math.min(5, defeated)];
            expect(helper, defeated + " Drachen frei", chapter, GATE, false, Math.max(0, defeated - 1), defeated);
        }
        expect(helper, "Siegel gebrochen", Chapter.SEAL, GATE, true, 6, 6);
        Set<Flag> shadow = with(GATE, Flag.ENTERED_SHADOW);
        expect(helper, "in der Schattenwelt", Chapter.NYXAR, shadow, true, 6, 6);
        expect(helper, "früh gekrönt", Chapter.NYXAR, with(shadow, Flag.CROWNED), true, 6, 6);
        Set<Flag> nyxar = with(shadow, Flag.NYXAR_DEFEATED);
        expect(helper, "Nyxar besiegt", Chapter.CROWN, nyxar, true, 6, 6);
        expect(helper, "Nyxar besiegt und gekrönt", Chapter.VOID, with(nyxar, Flag.CROWNED), true, 6, 6);
        expect(helper, "ohne Krone in die Leere", Chapter.VOID, with(nyxar, Flag.ENTERED_VOID), true, 6, 6);
        expect(helper, "König besiegt", Chapter.ABYSS, with(nyxar, Flag.ENTERED_VOID, Flag.KING_DEFEATED), true, 6, 6);
        expect(helper, "durch den Riss eines anderen", Chapter.ABYSS, with(nyxar, Flag.ENTERED_ABYSS), true, 6, 6);
        expect(helper, "Weltenfresser besiegt", Chapter.CREATOR, with(nyxar, Flag.KING_DEFEATED, Flag.EATER_DEFEATED), true, 6, 6);
        expect(helper, "Schöpfer bezwungen", Chapter.END, with(nyxar, Flag.KING_DEFEATED, Flag.EATER_DEFEATED, Flag.CREATOR_DEFEATED), true, 6, 6);
        // wer später in eine Welt kommt, steigt dort ein, wo die Welt gerade steht
        expect(helper, "neu in einer Welt mit offenem Tor", Chapter.SEAL, none, true, 6, 6);
        expect(helper, "neu in einer Welt ohne Nyxar", Chapter.CROWN, with(none, Flag.NYXAR_DEFEATED), true, 6, 6);
        // jedes Ziel bringt höchstens voran, nie zurück
        List<Flag> order = List.of(Flag.TOWN_FOUNDED, Flag.RECRUITED, Flag.FOUND_CIRCLE, Flag.ENTERED_SHADOW, Flag.NYXAR_DEFEATED, Flag.CROWNED,
                Flag.ENTERED_VOID, Flag.KING_DEFEATED, Flag.ENTERED_ABYSS, Flag.EATER_DEFEATED, Flag.CREATOR_DEFEATED);
        for (boolean broken : new boolean[] {false, true}) {
            EnumSet<Flag> sofar = EnumSet.noneOf(Flag.class);
            int last = -1;
            for (Flag flag : order) {
                sofar.add(flag);
                int now = Story.chapter(sofar::contains, broken, broken ? 6 : 0, broken ? 6 : 0).ordinal();
                helper.assertTrue(now >= last, "Mit " + flag + " geht die Geschichte zurück (Kapitel " + now + " nach " + last + ")");
                last = now;
            }
        }
        helper.succeed();
    }

    // =====================================================================================
    // Der Reihe nach
    // =====================================================================================

    private static void gate(GameTestHelper helper, String what, StoryGate.Step step, boolean open, Set<Flag> flags, boolean broken, int inserted,
            int defeated) {
        helper.assertTrue(StoryGate.open(step, flags::contains, broken, inserted, defeated) == open,
                what + ": " + step + " ist " + (open ? "noch verschlossen" : "schon offen"));
    }

    /** Jeder Abschnitt öffnet sich mit dem Ziel davor – und bleibt für alle offen, die (etwa in einer älteren Welt) schon weiter sind. */
    private static void order(GameTestHelper helper) {
        Set<Flag> none = EnumSet.noneOf(Flag.class);
        StoryGate.Step dragons = StoryGate.Step.DRAGONS;
        gate(helper, "neue Welt", dragons, false, none, false, 0, 0);
        gate(helper, "Königreich, aber kein Siegelkreis", dragons, false, with(none, Flag.TOWN_FOUNDED, Flag.RECRUITED, Flag.SAW_CIRCLE), false, 0, 0);
        gate(helper, "Siegelkreis gefunden", dragons, true, GATE, false, 0, 0);
        gate(helper, "Mitspieler haben schon einen Drachen befreit", dragons, true, none, false, 0, 1);
        gate(helper, "Siegel gebrochen", dragons, true, none, true, 6, 6);
        StoryGate.Step empty = StoryGate.Step.VOID;
        Set<Flag> nyxar = with(GATE, Flag.ENTERED_SHADOW, Flag.NYXAR_DEFEATED);
        gate(helper, "Nyxar besiegt, ohne Krone", empty, false, nyxar, true, 6, 6);
        gate(helper, "gekrönt", empty, true, with(nyxar, Flag.CROWNED), true, 6, 6);
        gate(helper, "schon einmal in der Leere (ältere Welt)", empty, true, with(nyxar, Flag.ENTERED_VOID), true, 6, 6);
        StoryGate.Step creator = StoryGate.Step.CREATOR;
        gate(helper, "König besiegt, Weltenfresser nicht", creator, false, with(nyxar, Flag.CROWNED, Flag.ENTERED_VOID, Flag.KING_DEFEATED,
                Flag.ENTERED_ABYSS), true, 6, 6);
        gate(helper, "Weltenfresser besiegt", creator, true, with(nyxar, Flag.KING_DEFEATED, Flag.EATER_DEFEATED), true, 6, 6);
        // wer ein Kapitel erreicht hat, dem ist alles offen, was er dafür braucht
        Map<Chapter, StoryGate.Step> needs = Map.of(Chapter.DRAGON_1, dragons, Chapter.SEAL, dragons, Chapter.CREATOR, creator, Chapter.END, creator);
        for (int bits = 0; bits < 1 << Flag.values().length; bits += 7) {
            EnumSet<Flag> flags = EnumSet.noneOf(Flag.class);
            for (Flag flag : Flag.values()) {
                if ((bits & 1 << flag.ordinal()) != 0) {
                    flags.add(flag);
                }
            }
            for (boolean broken : new boolean[] {false, true}) {
                StoryGate.Step step = needs.get(Story.chapter(flags::contains, broken, broken ? 6 : 0, broken ? 6 : 0));
                helper.assertTrue(step == null || StoryGate.open(step, flags::contains, broken, broken ? 6 : 0, broken ? 6 : 0),
                        "Das Kapitel ist erreicht, aber " + step + " verschlossen: " + flags);
            }
        }
        helper.succeed();
    }

    /** Ein Spieler in der Welt: Das Herz der Schatten gehorcht erst nach der Krönung; jeder Augenblick wird genau einmal erzählt. */
    private static void player(GameTestHelper helper) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-chronist", new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        try {
            SealState seal = SealState.of(helper.getLevel());
            if (!seal.won(Flag.KING_DEFEATED) && !seal.won(Flag.EATER_DEFEATED) && !seal.won(Flag.CREATOR_DEFEATED)) {     // (von anderen Spieltests)
                helper.assertFalse(StoryGate.pass(player, StoryGate.Step.VOID), "Das Herz der Schatten öffnet auch ohne Krone einen Riss");
                helper.assertTrue(Story.progress(player).hasTold("gate_void"), "Der Erzähler erklärt nicht, warum das Herz nicht gehorcht");
                Story.progress(player).set(Flag.CROWNED);
                helper.assertTrue(StoryGate.open(player, StoryGate.Step.VOID), "Auch mit Krone gehorcht das Herz nicht");
            }
            helper.assertTrue(Moments.once(player, "eclipse") && !Moments.once(player, "eclipse"), "Ein Augenblick wird zweimal erzählt");
            Story.reset(player);
            helper.assertTrue(Moments.once(player, "eclipse"), "Nach dem Zurücksetzen bleibt der Erzähler stumm");
            for (String advancement : List.of("dragons/hatch_fire", "dragons/ride", "adventure/griffin_flight", "hero/vampire", "adventure/dungeon")) {
                helper.assertTrue(player.level().getServer().getAdvancements().get(KingdomsAtWar.id(advancement)) != null
                        && Moments.byAdvancement(advancement) != null, "Kein Augenblick oder kein Fortschritt: " + advancement);
            }
            helper.assertTrue(Moments.byAdvancement("dragons/horn") == null, "Das Horn ist kein Augenblick");
            helper.assertTrue(Moments.byHeroLevel(99) == null && "hero_100".equals(Moments.byHeroLevel(100)) && "hero_1000".equals(Moments.byHeroLevel(1000)),
                    "Falsche Heldenstufe gefeiert");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    // =====================================================================================
    // Spielstände
    // =====================================================================================

    private static void saves(GameTestHelper helper) {
        StoryProgress progress = new StoryProgress();
        for (Flag flag : Flag.values()) {
            progress.set(flag);
        }
        progress.setLastCard(Chapter.CREATOR.ordinal());
        progress.setDefeatsTold(6);
        progress.tell("blood_moon");
        var tag =StoryProgress.CODEC.encodeStart(NbtOps.INSTANCE, progress).getOrThrow();
        StoryProgress back = StoryProgress.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        for (Flag flag : Flag.values()) {
            helper.assertTrue(back.has(flag), "Ziel nicht gespeichert: " + flag);
        }
        helper.assertTrue(back.lastCard() == Chapter.CREATOR.ordinal() && back.defeatsTold() == 6 && back.hasTold("blood_moon") && !back.hasTold("raid"),
                "Fortschritt falsch gespeichert: " + tag);

        // ein Spielstand aus Beta 16: in der Schattenwelt, letzte Karte 10 (damals „Die Krone“) – keine Karte doppelt, nichts verloren
        CompoundTag old = new CompoundTag();
        old.put("flags", Codec.STRING.listOf().encodeStart(NbtOps.INSTANCE, List.of("chronicle_given", "recruited", "found_circle", "entered_shadow",
                "ziel_aus_der_zukunft")).getOrThrow());
        old.putInt("last_card", 10);
        old.putInt("defeats_told", 6);
        StoryProgress loaded = StoryProgress.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
        helper.assertTrue(loaded.has(Flag.RECRUITED) && loaded.has(Flag.FOUND_CIRCLE) && loaded.has(Flag.ENTERED_SHADOW) && !loaded.has(Flag.CROWNED),
                "Alter Spielstand falsch gelesen");
        Chapter chapter = Story.chapter(loaded::has, true, 6, 6);
        helper.assertTrue(chapter == Chapter.NYXAR && chapter.ordinal() <= loaded.lastCard(), "Alter Spielstand zeigt eine Karte noch einmal: " + chapter);

        SealState seal = new SealState();
        seal.setBroken(true);
        seal.addNyxarDefeat();
        helper.assertTrue(seal.win(Flag.KING_DEFEATED) && !seal.win(Flag.KING_DEFEATED), "Ein Sieg zählt zweimal als neu");
        SealState sealBack = SealState.CODEC.parse(NbtOps.INSTANCE, SealState.CODEC.encodeStart(NbtOps.INSTANCE, seal).getOrThrow()).getOrThrow();
        helper.assertTrue(sealBack.isBroken() && sealBack.won(Flag.NYXAR_DEFEATED) && sealBack.won(Flag.KING_DEFEATED) && !sealBack.won(Flag.EATER_DEFEATED),
                "Siege der Welt falsch gespeichert");
        SealState before = SealState.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow();
        helper.assertTrue(!before.isBroken() && !before.won(Flag.NYXAR_DEFEATED) && !before.won(Flag.KING_DEFEATED), "Leerer Siegelstand falsch gelesen");

        // und die Chronik übers Netz, mit allem, was dazugekommen ist
        ChronicleData data = new ChronicleData(Chapter.VOID.ordinal(), progress.flagBits(), 6, true, ChronicleData.Place.NONE,
                new ChronicleData.Place(3, 512), 9, List.of(new ChronicleData.Dragon(DragonType.FIRE, 2, true, true, ChronicleData.Place.NOWHERE_PLACE),
                new ChronicleData.Dragon(DragonType.ICE, 0, true, false, new ChronicleData.Place(1, 900)),
                new ChronicleData.Dragon(DragonType.EARTH, 1, true, false, new ChronicleData.Place(6, 400))));
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        ChronicleData.STREAM_CODEC.encode(buf, data);
        ChronicleData copy = ChronicleData.STREAM_CODEC.decode(buf);
        helper.assertTrue(copy.equals(data) && buf.readableBytes() == 0, "Chronik übers Netz verändert: " + copy);
        helper.assertTrue(copy.current() == Chapter.VOID && copy.has(Flag.CREATOR_DEFEATED), "Kapitel oder Ziele der Chronik falsch");
        helper.assertTrue(copy.nearest() != null && copy.nearest().element() == DragonType.EARTH, "Der nächste Drache ist nicht der nächste");
        helper.succeed();
    }

    // =====================================================================================
    // Texte und Stimmen
    // =====================================================================================

    private static JsonObject json(GameTestHelper helper, String path) {
        try (InputStream in = StoryGameTests.class.getResourceAsStream("/assets/" + KingdomsAtWar.MODID + "/" + path)) {
            helper.assertTrue(in != null, "Datei fehlt: " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Alles, was der Erzähler in irgendeiner Lage sagen kann. */
    private static Set<String> lines() {
        Set<String> lines = new LinkedHashSet<>();
        List<Set<Flag>> states = List.of(EnumSet.noneOf(Flag.class), EnumSet.of(Flag.ENTERED_VOID), EnumSet.of(Flag.KING_DEFEATED));
        for (Chapter chapter : Chapter.values()) {
            for (int fallen = -1; fallen < DragonType.values().length; fallen++) {
                for (int defeated = 0; defeated <= 6; defeated++) {
                    for (Set<Flag> state : states) {
                        for (int last : new int[] {Chapter.NYXAR.ordinal(), Chapter.CROWN.ordinal()}) {
                            lines.addAll(List.of(Story.narration(chapter, fallen, defeated, state::contains, last).split(",")));
                        }
                    }
                }
            }
        }
        lines.addAll(List.of("void", "abyss", "all_fallen"));
        lines.addAll(Moments.ALL);
        lines.addAll(bosses());
        lines.remove("");
        return lines;
    }

    /** Zu jedem Boss mit einer Leiste gehört ein Satz des Erzählers. */
    private static Set<String> bosses() {
        Set<String> bosses = new LinkedHashSet<>(BattleThemes.bosses().keySet());
        bosses.addAll(BattleThemes.miniBosses().keySet());
        bosses.remove("anni2");     // dieselbe Anni, nur schlimmer
        bosses.addAll(List.of("schrolli", "schrolli_true", "schrolli_almighty", "realm_lord", "ender_dragon", "wither"));
        Set<String> lines = new LinkedHashSet<>();
        bosses.forEach(boss -> lines.add("boss_" + boss));
        return lines;
    }

    /** Die Aufnahmen der vorgelesenen Seiten: je Abschnitt der Chronik eine. */
    private static Set<String> pages() {
        Set<String> pages = new LinkedHashSet<>();
        for (Chapter chapter : Chapter.values()) {
            pages.add("page_" + (chapter.isDragon() ? "dragons" : chapter.id()));
        }
        return pages;
    }

    private static void texts(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        Map<String, JsonObject> languages = Map.of("de", json(helper, "lang/de_de.json"), "en", json(helper, "lang/en_us.json"));
        languages.forEach((language, lang) -> {
            List<String> keys = new ArrayList<>();
            for (Chapter chapter : Chapter.values()) {
                keys.add(chapter.titleKey());
                keys.add(chapter.titleKey() + ".short");
                keys.add(chapter.titleKey() + ".card");
                if (chapter != Chapter.PROLOG && chapter != Chapter.END) {
                    keys.add(chapter.titleKey() + ".goal");
                }
                keys.add("chronicle.kingdomsatwar." + (chapter.isDragon() ? "dragons" : chapter.id()) + ".text");
            }
            for (String line : lines()) {
                keys.add("story.kingdomsatwar.narration." + line);
            }
            for (String key : lang.keySet()) {
                helper.assertTrue(!key.startsWith("story.kingdomsatwar.narration.") || keys.contains(key), "Diese Zeile sagt niemand: " + key);
            }
            for (StoryGate.Step step : StoryGate.Step.values()) {
                keys.add(step.hintKey());
            }
            keys.addAll(List.of("story.kingdomsatwar.gate.circle", "message.kingdomsatwar.story.remembered_circle"));
            for (String key : keys) {
                if (!lang.has(key) || lang.get(key).getAsString().isBlank()) {
                    missing.add(language + " " + key);
                }
            }
            // eine Karte zeigt höchstens fünf Zeilen Text (360 Punkte breit, gut 60 Zeichen je Zeile)
            for (String line : lines()) {
                JsonElement text = lang.get("story.kingdomsatwar.narration." + line);
                helper.assertTrue(text == null || text.getAsString().length() <= 290, "Zu lang für die Titelkarte (" + language + "): " + line);
            }
        });
        helper.assertTrue(missing.isEmpty(), "Texte der Geschichte fehlen: " + missing);

        // zu jeder Aufnahme gehört eine Zeile und umgekehrt: beide Sprachen, Ton und Dauer
        JsonObject narration = json(helper, "story/narration.json");
        JsonObject recorded = narration.getAsJsonObject("lines");
        JsonObject sounds = json(helper, "sounds.json");
        Set<String> known = lines();
        known.addAll(pages());
        // eine vorgelesene Seite hat so viele Absätze wie ihr Text, der Reihe nach, und der letzte beginnt vor dem Ende
        JsonObject marks = narration.has("marks") ? narration.getAsJsonObject("marks") : new JsonObject();
        for (String page : marks.keySet()) {
            languages.forEach((language, lang) -> {
                JsonArray starts = marks.getAsJsonObject(page).getAsJsonArray(language);
                int paragraphs = lang.get("chronicle.kingdomsatwar." + page.substring("page_".length()) + ".text").getAsString().split("\n\n").length;
                helper.assertTrue(starts.size() == paragraphs, "Die Seite " + page + " (" + language + ") hat " + starts.size() + " statt "
                        + paragraphs + " Absätze");
                double before = -1.0;
                for (JsonElement start : starts) {
                    helper.assertTrue(start.getAsDouble() > before, "Absätze durcheinander: " + page + " (" + language + ")");
                    before = start.getAsDouble();
                }
                helper.assertTrue(before < recorded.getAsJsonObject(page).get(language).getAsDouble(), "Absatz nach dem Ende: " + page);
            });
        }
        for (String line : recorded.keySet()) {
            helper.assertTrue(known.contains(line), "Aufnahme ohne Zeile in der Geschichte: " + line);
            for (String language : List.of("de", "en")) {
                helper.assertTrue(recorded.getAsJsonObject(line).has(language) && sounds.has("story." + line + "." + language),
                        "Aufnahme unvollständig: " + line + " (" + language + ")");
            }
        }
        for (String event : sounds.keySet()) {
            if (event.startsWith("story.")) {
                String line = event.substring(6, event.lastIndexOf('.'));
                helper.assertTrue(recorded.has(line), "Ton ohne Dauer in narration.json: " + event);
                checkFiles(helper, event, sounds.getAsJsonObject(event));
            }
        }
        helper.succeed();
    }

    private static void checkFiles(GameTestHelper helper, String event, JsonObject sound) {
        JsonArray files = sound.getAsJsonArray("sounds");
        for (JsonElement file : files) {
            String name = file.isJsonObject() ? file.getAsJsonObject().get("name").getAsString() : file.getAsString();
            String path = "/assets/" + KingdomsAtWar.MODID + "/sounds/" + name.substring(name.indexOf(':') + 1) + ".ogg";
            helper.assertTrue(StoryGameTests.class.getResource(path) != null, "Tondatei fehlt zu " + event + ": " + path);
        }
    }

    /** Das Intro: zehn Zeilen in beiden Sprachen, nacheinander, ohne sich ins Wort zu fallen, und am Ende genug Zeit für den Titel. */
    private static void intro(GameTestHelper helper) {
        JsonObject script = json(helper, "intro/intro.json");
        JsonObject sounds = json(helper, "sounds.json");
        double title = script.get("title_card_start").getAsDouble();
        double length = script.get("length").getAsDouble();
        for (String language : List.of("de_de", "en_us")) {
            JsonObject lang = json(helper, "lang/" + language + ".json");
            JsonArray lines = script.getAsJsonObject("languages").getAsJsonObject(language).getAsJsonArray("lines");
            helper.assertTrue(lines.size() == 10, "Das Intro hat " + lines.size() + " statt 10 Zeilen (" + language + ")");
            double end = 0.0;
            for (JsonElement element : lines) {
                JsonObject line = element.getAsJsonObject();
                String key = line.get("key").getAsString();
                double start = line.get("start").getAsDouble();
                helper.assertTrue(lang.has(key), "Text des Intros fehlt: " + language + " " + key);
                helper.assertTrue(start >= end + 0.3, "Der Erzähler fällt sich ins Wort: " + language + " " + key);
                end = start + line.get("duration").getAsDouble();
                String event = line.get("sound").getAsString();
                event = event.substring(event.indexOf(':') + 1);
                if (sounds.has(event)) {
                    checkFiles(helper, event, sounds.getAsJsonObject(event));
                }
            }
            helper.assertTrue(title >= end, "Der Titel erscheint, bevor der Erzähler fertig ist (" + language + ")");
            helper.assertTrue(!lang.has("intro.kingdomsatwar.line11"), "Rest des alten Intros: Zeile 11 (" + language + ")");
        }
        helper.assertTrue(length >= title + 3.0, "Für den Titel bleibt keine Zeit");
        helper.succeed();
    }
}
