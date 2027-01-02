package io.github.sirschrolli.kingdomsatwar.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Entry;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Goal;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Tab;
import io.github.sirschrolli.kingdomsatwar.advancement.Collector;
import io.github.sirschrolli.kingdomsatwar.advancement.Feats;
import io.github.sirschrolli.kingdomsatwar.advancement.Meters;
import io.github.sirschrolli.kingdomsatwar.advancement.Tally;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.fae.Mondhain;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.worldgen.ModBiomes;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.zip.Deflater;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.locale.Language;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.BuriedTreasurePieces;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Das große Verzeichnis der Fortschritte (seit 1.0 Beta 17): Alles darin gibt es wirklich – Eltern, Symbole, Texte in beiden Sprachen,
 * Bauwerke und Landschaften –, alles lässt sich erreichen, und jede Art, etwas zu erreichen, löst auch aus. Dazu: wie viel der Server beim
 * Betreten schickt, wie viel Zeit das Umsehen kostet, und dass ein Spieler einer älteren Welt still nachholt, was er schon geschafft hat.
 */
final class CatalogueGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();

    static {
        test("advancements_catalogue", CatalogueGameTests::catalogue);
        test("advancements_texts", CatalogueGameTests::texts);
        test("advancements_reachable", CatalogueGameTests::reachable);
        test("advancements_packet", CatalogueGameTests::packet);
        test("advancements_sight", CatalogueGameTests::sight);
        test("advancements_hunt", CatalogueGameTests::hunt);
        test("advancements_feats", CatalogueGameTests::feats);
        test("advancements_duel", CatalogueGameTests::duel);
        test("advancements_pockets", CatalogueGameTests::pockets);
        test("advancements_table", CatalogueGameTests::table);
        test("advancements_places", CatalogueGameTests::places);
        test("advancements_animals", CatalogueGameTests::animals);
        test("advancements_offspring", CatalogueGameTests::offspring);
        test("advancements_numbers", CatalogueGameTests::numbers);
        test("advancements_groups", CatalogueGameTests::groups);
        test("advancements_catch_up", CatalogueGameTests::catchUp);
        test("advancements_cost", CatalogueGameTests::cost);
    }

    private CatalogueGameTests() {}

    private static void test(String name, Consumer<GameTestHelper> function) {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register(name, () -> function));
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.getKey(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(GameTestHelper helper, String name, EmbeddedChannel[] channel, double x, double z) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, channel, 0);
        player.getInventory().clearContent();
        player.connection.markClientLoaded();
        player.getAbilities().invulnerable = false;
        player.getAbilities().instabuild = false;
        Vec3 at = helper.absoluteVec(new Vec3(x, 1.0, z));
        player.teleportTo(helper.getLevel(), at.x, at.y, at.z, Set.of(), 0.0f, 0.0f, true);
        return player;
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        return player(helper, name, new EmbeddedChannel[1], 4.5, 1.5);
    }

    private static void remove(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    private static void has(GameTestHelper helper, ServerPlayer player, String id, String when) {
        helper.assertTrue(Catalogue.index().entry(id) != null, "Kein Fortschritt " + id);
        helper.assertTrue(Collector.has(player, id), id + " fehlt: " + when);
        AdvancementHolder holder = helper.getLevel().getServer().getAdvancements().get(KingdomsAtWar.id(id));
        helper.assertTrue(holder != null && player.getAdvancements().getOrStartProgress(holder).isDone(), id + " ist nicht wirklich verliehen: " + when);
    }

    private static void lacks(GameTestHelper helper, ServerPlayer player, String id, String when) {
        helper.assertTrue(Catalogue.index().entry(id) != null, "Kein Fortschritt " + id);
        helper.assertTrue(!Collector.has(player, id), id + " zu früh: " + when);
    }

    private static <T extends Mob> T still(GameTestHelper helper, EntityType<T> type, double x, double z) {
        T mob = helper.spawnWithNoFreeWill(type, new Vec3(x, 1.0, z));
        mob.setPersistenceRequired();
        return mob;
    }

    private static void slay(ServerLevel level, LivingEntity victim, net.minecraft.world.damagesource.DamageSource source) {
        victim.damageCooldownTime = 0;
        victim.hurtServer(level, source, 100_000.0f);
    }

    private static void report(GameTestHelper helper, List<String> wrong) {
        for (String line : wrong) {
            KingdomsAtWar.LOGGER.warn("[Fortschritte] {}", line);
        }
        helper.assertTrue(wrong.isEmpty(), wrong.size() + " Fehler, etwa: " + String.join("; ", wrong.subList(0, Math.min(6, wrong.size()))));
        helper.succeed();
    }

    // =====================================================================================
    // Das Verzeichnis und die Daten
    // =====================================================================================

    /** Jeder Eintrag steht mit Eltern, Symbol und eigenem Platz in den Daten; Köpfe und Reiter verlangen genau, was zu ihnen gehört. */
    private static void catalogue(GameTestHelper helper) {
        var manager = helper.getLevel().getServer().getAdvancements();
        List<String> wrong = new ArrayList<>();
        Map<String, Integer> perTab = new TreeMap<>();
        for (AdvancementHolder holder : manager.getAllAdvancements()) {
            if (holder.id().getNamespace().equals(KingdomsAtWar.MODID) && !holder.id().getPath().startsWith("recipes/")) {
                perTab.merge(holder.id().getPath().substring(0, holder.id().getPath().indexOf('/')), 1, Integer::sum);
            }
        }
        for (Tab tab : Catalogue.tabs()) {
            Map<String, String> spots = new HashMap<>();
            check(helper, wrong, spots, tab.root(), null);
            Set<String> heads = new HashSet<>();
            for (Group group : tab.groups()) {
                check(helper, wrong, spots, group.head(), tab.root());
                if (!group.optional()) {
                    heads.add(group.head().name());
                }
                Set<String> names = new HashSet<>();
                for (Entry entry : group.entries()) {
                    names.add(entry.name());
                    check(helper, wrong, spots, entry, group.head());
                }
                if (names.size() < 3) {
                    wrong.add("fast leere Gruppe: " + group.head().id());
                }
                criteria(helper, wrong, group.head(), names);
            }
            check(helper, wrong, spots, tab.complete(), tab.root());
            criteria(helper, wrong, tab.complete(), heads);
        }
        int all = perTab.values().stream().mapToInt(Integer::intValue).sum();
        KingdomsAtWar.LOGGER.info("[Fortschritte] {} insgesamt, davon {} im Verzeichnis: {}", all, Catalogue.index().size(), perTab);
        if (all < 1_600) {
            wrong.add("nur " + all + " Fortschritte");
        }
        report(helper, wrong);
    }

    private static void check(GameTestHelper helper, List<String> wrong, Map<String, String> spots, Entry entry, @org.jspecify.annotations.Nullable Entry parent) {
        AdvancementNode node = helper.getLevel().getServer().getAdvancements().tree().get(entry.identifier());
        if (node == null) {
            wrong.add("fehlt in den Daten: " + entry.id());
            return;
        }
        var advancement = node.holder().value();
        if (!advancement.parent().equals(java.util.Optional.ofNullable(parent).map(Entry::identifier))) {
            wrong.add("falscher Elternteil: " + entry.id() + " → " + advancement.parent());
        }
        DisplayInfo display = advancement.display().orElse(null);
        if (display == null) {
            wrong.add("ohne Anzeige: " + entry.id());
            return;
        }
        if (display.icon().create().isEmpty() || entry.icon().get().asItem() != display.icon().create().getItem()) {
            wrong.add("falsches oder leeres Symbol: " + entry.id());
        }
        if (display.type() != entry.type() || display.announceToChat() || display.hidden()) {
            wrong.add("falsche Anzeige: " + entry.id());
        }
        String other = spots.put(node.x() + "/" + node.y(), entry.id());
        if (other != null) {
            wrong.add("auf demselben Platz: " + entry.id() + " und " + other);
        }
        if (node.x() < 0.0f || node.x() > 7.0f) {
            wrong.add("ragt aus dem Fenster: " + entry.id() + " bei " + node.x());
        }
    }

    private static void criteria(GameTestHelper helper, List<String> wrong, Entry head, Set<String> names) {
        AdvancementHolder holder = helper.getLevel().getServer().getAdvancements().get(head.identifier());
        if (holder != null && !holder.value().criteria().keySet().equals(names)) {
            wrong.add(head.id() + " verlangt etwas anderes als seine Einträge");
        }
    }

    // =====================================================================================
    // Die Texte
    // =====================================================================================

    private static JsonObject lang(GameTestHelper helper, String name) {
        try (InputStream in = CatalogueGameTests.class.getResourceAsStream("/assets/" + KingdomsAtWar.MODID + "/lang/" + name + ".json")) {
            helper.assertTrue(in != null, "Sprachdatei fehlt: " + name);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Der Text, wie ihn ein Spieler liest – ohne Übersetzung bleibt der Schlüssel stehen und fällt auf. */
    private static String read(JsonObject lang, Object part, List<String> wrong, String where) {
        if (!(part instanceof Component component)) {
            return String.valueOf(part);
        }
        if (!(component.getContents() instanceof TranslatableContents text)) {
            return component.getString();
        }
        String pattern = lang.has(text.getKey()) ? lang.get(text.getKey()).getAsString() : Language.getInstance().getOrDefault(text.getKey(), "");
        if (pattern.isBlank()) {
            wrong.add("ohne Text: " + text.getKey() + " (" + where + ")");
            return text.getKey();
        }
        Object[] parts = new Object[text.getArgs().length];
        for (int i = 0; i < parts.length; i++) {
            parts[i] = read(lang, text.getArgs()[i], wrong, where);
        }
        int slots = pattern.split("%(?:\\d+\\$)?s", -1).length - 1;
        if (slots != parts.length) {
            wrong.add("Lücken im Text (" + slots + " statt " + parts.length + "): " + text.getKey() + " (" + where + ")");
            return pattern;
        }
        return String.format(Locale.ROOT, pattern, parts);
    }

    /** Titel und Beschreibung in beiden Sprachen: vorhanden, ohne Lücken, nicht zu lang, keine zwei gleichen. */
    private static void texts(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (String name : List.of("de_de", "en_us")) {
            JsonObject lang = lang(helper, name);
            Map<String, String> known = new HashMap<>();
            Map<String, String> titles = new HashMap<>();
            for (AdvancementHolder holder : helper.getLevel().getServer().getAdvancements().getAllAdvancements()) {
                if (!holder.id().getNamespace().equals(KingdomsAtWar.MODID) || holder.value().display().isEmpty()) {
                    continue;
                }
                String id = holder.id().getPath();
                DisplayInfo display = holder.value().display().get();
                String title = read(lang, display.title(), wrong, name + " " + id);
                String description = read(lang, display.description(), wrong, name + " " + id);
                String same = known.put(title + "\n" + description, id);
                if (same != null) {
                    wrong.add(name + ": doppelt: " + id + " und " + same + " („" + title + "“)");
                }
                if (Catalogue.contains(holder.id())) {
                    if (title.length() > 60 || description.length() > 150) {
                        wrong.add(name + ": zu lang: " + id + " („" + title + "“, " + description.length() + " Zeichen)");
                    }
                    if (title.endsWith(".") || description.endsWith(".")) {
                        wrong.add(name + ": Punkt am Ende: " + id);
                    }
                    String twin = titles.put(title, id);
                    if (twin != null) {
                        wrong.add(name + ": zweimal derselbe Name „" + title + "“: " + id + " und " + twin);
                    }
                }
            }
        }
        report(helper, wrong);
    }

    // =====================================================================================
    // Ist alles zu erreichen?
    // =====================================================================================

    /** Jede Landschaft kommt in einer Welt vor, jedes Bauwerk wird gebaut, jede Zahl über das Verzeichnis selbst ist groß genug zu haben. */
    private static void reachable(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        List<String> wrong = new ArrayList<>();
        Set<ResourceKey<Biome>> biomes = new HashSet<>();
        // die Testwelt ist flach und hat nur die Welten von Minecraft: gefragt wird, was eine gewöhnliche Welt hätte, dazu die Welten der Mod
        List<LevelStem> worlds = new ArrayList<>(server.registryAccess().lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).value()
                .createWorldDimensions().dimensions().values());
        var ops = RegistryOps.create(JsonOps.INSTANCE, server.registryAccess());
        server.getResourceManager().listResources("dimension", id -> id.getPath().endsWith(".json")).forEach((id, file) -> {
            try (var reader = file.openAsReader()) {
                worlds.add(LevelStem.CODEC.parse(ops, JsonParser.parseReader(reader)).getOrThrow());
            } catch (IOException e) {
                wrong.add("Welt nicht lesbar: " + id + " " + e);
            }
        });
        for (LevelStem world : worlds) {
            world.generator().getBiomeSource().possibleBiomes().forEach(biome -> biome.unwrapKey().ifPresent(biomes::add));
        }
        // die Länder der Drachennester malt erst das Nest in die Landschaft
        server.registryAccess().lookupOrThrow(Registries.BIOME).listElements().filter(ModBiomes::isNestBiome).forEach(biome -> biomes.add(biome.key()));
        Set<ResourceKey<Structure>> built = new HashSet<>();
        server.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).listElements().forEach(set ->
                set.value().structures().forEach(entry -> entry.structure().unwrapKey().ifPresent(built::add)));
        int places = 0;
        int lands = 0;
        Map<String, Long> counted = new HashMap<>();
        for (Entry entry : Catalogue.index().entries()) {
            if (entry.name().startsWith("place_")) {
                places++;
            }
            if (entry.goal() instanceof Goal.Land) {
                lands++;
            }
        }
        for (Entry entry : Catalogue.index().entries()) {
            switch (entry.goal()) {
                case Goal.Land land when !biomes.contains(land.biome()) -> wrong.add("Landschaft ohne Welt: " + entry.id());
                case Goal.Place place when !built.contains(place.structure()) -> wrong.add("Bauwerk ohne Verteilung: " + entry.id());
                case Goal.Reach reach -> counted.merge(reach.meter().id(), reach.amount(), Math::max);
                default -> { }
            }
        }
        most(wrong, counted, "done/places", places);
        most(wrong, counted, "done/lands", lands);
        most(wrong, counted, "done/jewels", Accessory.values().length);
        most(wrong, counted, "done/tasted", count("kitchen/dish_") + count("kitchen/taste_"));
        most(wrong, counted, "recipes", io.github.sirschrolli.kingdomsatwar.kitchen.Dishes.all().size());
        most(wrong, counted, "fish_species", io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies.count());
        most(wrong, counted, "advancements", (int) server.getAdvancements().getAllAdvancements().stream()
                .filter(holder -> holder.id().getNamespace().equals(KingdomsAtWar.MODID) && holder.value().display().isPresent()).count());
        report(helper, wrong);
    }

    private static int count(String start) {
        int count = 0;
        for (Entry entry : Catalogue.index().entries()) {
            count += entry.id().startsWith(start) ? 1 : 0;
        }
        return count;
    }

    private static void most(List<String> wrong, Map<String, Long> counted, String meter, int possible) {
        Long asked = counted.get(meter);
        if (asked == null) {
            wrong.add("Zahl gibt es nicht mehr: " + meter);
        } else if (asked > possible) {
            wrong.add(meter + ": verlangt " + asked + ", es gibt nur " + possible);
        }
    }

    // =====================================================================================
    // Was der Server schickt
    // =====================================================================================

    private static void drain(EmbeddedChannel channel) {
        while (channel.readOutbound() != null) {
            // verwerfen
        }
    }

    private static List<Object> read(EmbeddedChannel channel) {
        List<Object> packets = new ArrayList<>();
        for (Object message; (message = channel.readOutbound()) != null; ) {
            packets.add(message);
        }
        return packets;
    }

    private static @org.jspecify.annotations.Nullable ClientboundUpdateAdvancementsPacket advancements(List<Object> packets) {
        for (Object packet : packets) {
            if (packet instanceof ClientboundUpdateAdvancementsPacket update) {
                return update;
            }
        }
        return null;
    }

    /** Das erste Paket mit allen Fortschritten: alles ist gleich zu sehen, und es bleibt weit unter dem, was Minecraft übertragen kann. */
    private static void packet(GameTestHelper helper) {
        EmbeddedChannel[] channel = new EmbeddedChannel[1];
        ServerPlayer player = player(helper, "fortschritt-post", channel, 4.5, 1.5);
        try {
            CriteriaTriggers.TICK.trigger(player);
            drain(channel[0]);
            player.getAdvancements().flushDirty(player, true);
            ClientboundUpdateAdvancementsPacket update = advancements(read(channel[0]));
            helper.assertTrue(update != null && update.shouldReset(), "Das erste Paket fehlt oder setzt nicht zurück");
            helper.assertTrue(update.added().size() >= 1_600, "Beim Betreten sind nur " + update.added().size() + " Fortschritte zu sehen");
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            long start = System.nanoTime();
            ClientboundUpdateAdvancementsPacket.STREAM_CODEC.encode(buf, update);
            long written = System.nanoTime();
            byte[] raw = new byte[buf.readableBytes()];
            buf.getBytes(buf.readerIndex(), raw);
            Deflater deflater = new Deflater();
            deflater.setInput(raw);
            deflater.finish();
            byte[] out = new byte[raw.length + 1_024];
            int packed = 0;
            while (!deflater.finished()) {
                packed += deflater.deflate(out);
            }
            deflater.end();
            long decode = System.nanoTime();
            ClientboundUpdateAdvancementsPacket copy = ClientboundUpdateAdvancementsPacket.STREAM_CODEC.decode(buf);
            long read = System.nanoTime();
            KingdomsAtWar.LOGGER.info("[Fortschritte] Erstes Paket: {} Fortschritte, {} KB, gepackt {} KB; schreiben {} ms, lesen {} ms", update.added().size(),
                    raw.length / 1_024, packed / 1_024, (written - start) / 1_000_000, (read - decode) / 1_000_000);
            helper.assertTrue(copy.added().size() == update.added().size(), "Beim Lesen gehen Fortschritte verloren");
            helper.assertTrue(raw.length < 4_194_304 && packed < 1_048_576, "Das Paket ist zu groß: " + raw.length + " Bytes, gepackt " + packed);
            helper.succeed();
        } finally {
            remove(helper, player);
        }
    }

    // =====================================================================================
    // Jede Art, etwas zu erreichen
    // =====================================================================================

    /** Er schaut in diese Richtung (auch mit dem Kopf). */
    private static void turn(ServerPlayer player, float yaw) {
        player.snapTo(player.getX(), player.getY(), player.getZ(), yaw, 0.0f);
        player.setYHeadRot(yaw);
        player.yHeadRotO = yaw;
    }

    /** Gesehen ist, was nah, vor den Augen und nicht hinter einer Wand ist. */
    private static void sight(GameTestHelper helper) {
        ServerPlayer player = player(helper, "fortschritt-auge");
        List<Entity> mobs = new ArrayList<>();
        try {
            mobs.add(still(helper, ModEntities.WOLF.get(), 4.5, 6.5));
            Collector.look(player);
            has(helper, player, "bestiary/seen_wolf", "steht vor ihm");
            // hinter ihm
            turn(player, 180.0f);
            mobs.add(still(helper, ModEntities.FOX.get(), 4.5, 6.5));
            Collector.look(player);
            lacks(helper, player, "bestiary/seen_fox", "steht hinter ihm");
            turn(player, 0.0f);
            // hinter einer Wand
            for (int x = 2; x <= 7; x++) {
                for (int y = 1; y <= 4; y++) {
                    helper.setBlock(new BlockPos(x, y, 4), Blocks.STONE);
                }
            }
            Collector.look(player);
            lacks(helper, player, "bestiary/seen_fox", "steht hinter der Wand");
            for (int x = 2; x <= 7; x++) {
                for (int y = 1; y <= 4; y++) {
                    helper.setBlock(new BlockPos(x, y, 4), Blocks.AIR);
                }
            }
            Collector.look(player);
            has(helper, player, "bestiary/seen_fox", "die Wand ist weg");
            // zu weit fort
            Mob deer = still(helper, ModEntities.DEER.get(), 4.5, 6.5);
            mobs.add(deer);
            deer.snapTo(player.getX(), player.getY(), player.getZ() + 30.0, 0.0f, 0.0f);
            Collector.look(player);
            lacks(helper, player, "bestiary/seen_deer", "ist dreißig Blöcke weit weg");
            helper.succeed();
        } finally {
            mobs.forEach(Entity::discard);
            remove(helper, player);
        }
    }

    /** Der erste Sieg, die Stufen – und auch, was nach seinem Hieb verbrennt, zählt. */
    private static void hunt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, "fortschritt-jagd");
        try {
            for (int i = 0; i < 25; i++) {
                Mob zombie = still(helper, ModEntities.ZOMBIE.get(), 4.5, 6.5);
                slay(level, zombie, level.damageSources().playerAttack(player));
                helper.assertTrue(zombie.isDeadOrDying(), "Der Zombie lebt noch");
                if (i == 0) {
                    has(helper, player, "hunt/kill_zombie", "ein Zombie ist besiegt");
                    has(helper, player, "bestiary/seen_zombie", "ein Zombie ist besiegt");
                    lacks(helper, player, "hunt/hunter1_zombie", "erst einer");
                }
                zombie.discard();
            }
            has(helper, player, "hunt/hunter1_zombie", "25 Zombies sind besiegt");
            lacks(helper, player, "hunt/hunter2_zombie", "erst 25");
            Mob husk = still(helper, ModEntities.HUSK.get(), 4.5, 6.5);
            husk.hurtServer(level, level.damageSources().playerAttack(player), 1.0f);
            slay(level, husk, level.damageSources().onFire());
            helper.assertTrue(husk.isDeadOrDying(), "Der Wüstenzombie lebt noch");
            has(helper, player, "hunt/kill_husk", "nach seinem Hieb verbrannt");
            husk.discard();
            // was ohne ihn stirbt, zählt nicht
            Mob stray = still(helper, ModEntities.STRAY.get(), 4.5, 6.5);
            slay(level, stray, level.damageSources().onFire());
            lacks(helper, player, "hunt/kill_stray", "ohne sein Zutun gestorben");
            stray.discard();
            helper.succeed();
        } finally {
            remove(helper, player);
        }
    }

    /** Die Kunststücke. */
    private static void feats(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, "fortschritt-kunst");
        List<Entity> things = new ArrayList<>();
        try {
            java.util.function.Supplier<Mob> foe = () -> {
                Mob mob = still(helper, ModEntities.SKELETON.get(), 4.5, 6.5);
                things.add(mob);
                return mob;
            };
            slay(level, foe.get(), level.damageSources().playerAttack(player));
            has(helper, player, "hunt/fist", "mit leerer Hand");
            lacks(helper, player, "hunt/arrow", "noch kein Pfeil");
            Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), null);
            slay(level, foe.get(), level.damageSources().arrow(arrow, player));
            has(helper, player, "hunt/arrow", "mit einem Pfeil");
            has(helper, player, "hunt/own_medicine", "ein Gerippe mit einem Pfeil");
            lacks(helper, player, "hunt/long_shot", "aus der Nähe");
            slay(level, foe.get(), level.damageSources().indirectMagic(player, player));
            has(helper, player, "hunt/spell", "mit einem Zauber");
            has(helper, player, "hunt/triple", "drei im selben Augenblick");
            ThrownTrident trident = new ThrownTrident(level, player, new ItemStack(Items.TRIDENT));
            slay(level, foe.get(), level.damageSources().trident(trident, player));
            has(helper, player, "hunt/thrown", "mit einem geworfenen Dreizack");
            Mob burning = foe.get();
            burning.igniteForSeconds(5.0f);
            slay(level, burning, level.damageSources().playerAttack(player));
            has(helper, player, "hunt/fire", "es brannte");
            Mob falling = foe.get();
            falling.hurtServer(level, level.damageSources().playerAttack(player), 1.0f);
            slay(level, falling, level.damageSources().fall());
            has(helper, player, "hunt/fall", "gestürzt nach seinem Stoß");
            player.setHealth(1.0f);
            slay(level, foe.get(), level.damageSources().playerAttack(player));
            has(helper, player, "hunt/last_heart", "mit einem halben Herzen");
            player.setHealth(player.getMaxHealth());
            has(helper, player, "hunt/huge_hit", "ein gewaltiger Hieb");
            // aus großer Entfernung
            Mob far = foe.get();
            player.snapTo(player.getX(), player.getY() + 90.0, player.getZ(), 0.0f, 90.0f);
            slay(level, far, level.damageSources().arrow(arrow, player));
            has(helper, player, "hunt/long_shot", "aus neunzig Blöcken");
            has(helper, player, "hunt/sniper", "aus neunzig Blöcken");
            // ein eigenes Tier siegt für ihn
            TamableAnimal wolf = (TamableAnimal) (Mob) still(helper, ModEntities.WOLF.get(), 6.5, 6.5);
            things.add(wolf);
            wolf.tame(player);
            Mob prey = foe.get();
            slay(level, prey, level.damageSources().mobAttack(wolf));
            has(helper, player, "hunt/companion", "der Wolf hat gesiegt");
            helper.succeed();
        } finally {
            things.forEach(Entity::discard);
            remove(helper, player);
        }
    }

    /** Ein Boss ohne einen Treffer – und einer, der ihn vorher getroffen hat. */
    private static void duel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, "fortschritt-duell");
        List<RealmWarriorEntity> lords = new ArrayList<>();
        try {
            for (int i = 0; i < 2; i++) {
                RealmWarriorEntity lord = ModEntities.REALM_WARRIORS.get(WarriorRole.LORD).get().create(level, EntitySpawnReason.MOB_SUMMONED);
                helper.assertTrue(lord != null, "Kein Fürst");
                Vec3 at = helper.absoluteVec(new Vec3(3.5 + 2 * i, 1.0, 6.5));
                lord.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
                lord.setNoAi(true);
                level.addFreshEntity(lord);
                lords.add(lord);
            }
            player.hurtServer(level, level.damageSources().mobAttack(lords.get(0)), 2.0f);
            slay(level, lords.get(0), level.damageSources().playerAttack(player));
            helper.assertTrue(PartyGameTests.beaten(lords.get(0)), "Der erste Fürst ist nicht besiegt");
            lacks(helper, player, "hunt/untouched_boss", "der Fürst hatte ihn getroffen");
            has(helper, player, "hunt/naked_boss", "er trug keine Rüstung");
            has(helper, player, "hunt/kill_realm_lord", "der Fürst ist besiegt");
            slay(level, lords.get(1), level.damageSources().playerAttack(player));
            helper.assertTrue(PartyGameTests.beaten(lords.get(1)), "Der zweite Fürst ist nicht besiegt");
            has(helper, player, "hunt/untouched_boss", "der zweite Fürst hat ihn nie getroffen");
            helper.succeed();
        } finally {
            lords.forEach(Entity::discard);
            remove(helper, player);
        }
    }

    /** Was er bei sich hat, trägt und verzaubert hat. */
    private static void pockets(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, "fortschritt-tasche");
        try {
            Collector.pockets(player);
            lacks(helper, player, "armoury/item_steel_sword", "die Taschen sind leer");
            ItemStack sword = new ItemStack(ModItems.STEEL_SWORD.get());
            Entry enchanted = Catalogue.index().entry("armoury/enchanted_dragonslayer");
            helper.assertTrue(enchanted != null && enchanted.goal() instanceof Goal.Enchanted, "Drachentöter fehlt im Verzeichnis");
            sword.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(((Goal.Enchanted) enchanted.goal()).enchantment()), 1);
            player.getInventory().add(sword);
            Collector.pockets(player);
            has(helper, player, "armoury/item_steel_sword", "ein Stahlschwert in der Tasche");
            has(helper, player, "armoury/enchanted_dragonslayer", "das Schwert ist verzaubert");
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            Collector.pockets(player);
            lacks(helper, player, "armoury/suit_iron", "die Stiefel fehlen");
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            Collector.pockets(player);
            has(helper, player, "armoury/suit_iron", "die ganze Rüstung");
            ItemStack ring = new ItemStack(AccessoryItems.get(Accessory.STRENGTH_RING));
            player.setData(ModAttachments.ACCESSORIES, Worn.EMPTY.with(AccessorySlot.RING.first(), ring));
            Collector.pockets(player);
            Collector.gauge(player);
            has(helper, player, "armoury/jewel_strength_ring", "am Finger");
            has(helper, player, "armoury/jewels_1", "ein Schmuckstück am Leib");
            // aufgehoben oder hergestellt und gleich wieder weggelegt
            player.awardStat(Stats.ITEM_CRAFTED.get(ModItems.STEEL_BLEND.get()), 1);
            has(helper, player, "armoury/item_steel_blend", "hergestellt");
            helper.succeed();
        } finally {
            remove(helper, player);
        }
    }

    /** Gegessen, getrunken, abgebaut – gepflanzte Beeren zählen nicht als gegessen. */
    private static void table(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, "fortschritt-tisch");
        try {
            ItemStack bread = new ItemStack(Items.BREAD);
            player.setItemSlot(EquipmentSlot.MAINHAND, bread);
            bread.finishUsingItem(level, player);
            has(helper, player, "kitchen/taste_bread", "Brot gegessen");
            player.awardStat(Stats.ITEM_USED.get(Items.SWEET_BERRIES), 1);
            lacks(helper, player, "kitchen/taste_sweet_berries", "Beeren nur gepflanzt");
            ItemStack berries = new ItemStack(Items.SWEET_BERRIES);
            EventHooks.onItemUseFinish(player, berries, 0, berries);
            has(helper, player, "kitchen/taste_sweet_berries", "Beeren gegessen");
            player.awardStat(Stats.BLOCK_MINED.get(Blocks.DEEPSLATE_IRON_ORE), 1);
            has(helper, player, "armoury/mine_iron_ore", "Eisenerz im Tiefenschiefer abgebaut");
            helper.succeed();
        } finally {
            remove(helper, player);
        }
    }

    /** Landschaft, Bauwerk und die Lichtungen des Feenreichs. */
    private static void places(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, "fortschritt-reise");
        Entry entry = Catalogue.index().entry("explorer/place_raeuberlager");
        helper.assertTrue(entry != null && entry.goal() instanceof Goal.Place, "Räuberlager fehlt im Verzeichnis");
        Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(((Goal.Place) entry.goal()).structure());
        BlockPos at = player.blockPosition();
        var chunk = level.getChunkAt(at);
        try {
            helper.assertTrue(structure != null, "Räuberlager fehlt unter den Bauwerken");
            Collector.place(player);
            lacks(helper, player, "explorer/place_raeuberlager", "hier steht noch keines");
            String land = "explorer/land_" + level.getBiome(at).unwrapKey().orElseThrow().identifier().getPath();
            has(helper, player, land, "er steht mittendrin");
            chunk.setStartForStructure(structure, new StructureStart(structure, ChunkPos.containing(at), 0,
                    new PiecesContainer(List.of(new BuriedTreasurePieces.BuriedTreasurePiece(at)))));
            chunk.addReferenceForStructure(structure, ChunkPos.containing(at).pack());
            Collector.place(player);
            has(helper, player, "explorer/place_raeuberlager", "er steht im Räuberlager");
            BlockPos grove = Mondhain.nearest(4_711L, 0, 0);
            Feats.glades(player, 4_711L, grove.getX() + 200, grove.getZ() + 200);
            lacks(helper, player, "explorer/place_mondhain", "zweihundert Blöcke daneben");
            Feats.glades(player, 4_711L, grove.getX() + 5, grove.getZ());
            has(helper, player, "explorer/place_mondhain", "mitten im Mondhain");
            helper.succeed();
        } finally {
            if (structure != null) {
                chunk.setStartForStructure(structure, StructureStart.INVALID_START);
                Map<Structure, it.unimi.dsi.fastutil.longs.LongSet> references = new HashMap<>(chunk.getAllReferences());
                references.remove(structure);
                chunk.setAllReferences(references);
            }
            remove(helper, player);
        }
    }

    /** Zähmen, Reiten, Züchten – wie Minecraft es meldet. */
    private static void animals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, "fortschritt-hirte");
        List<Entity> mobs = new ArrayList<>();
        try {
            TamableAnimal wolf = (TamableAnimal) (Mob) still(helper, ModEntities.WOLF.get(), 3.5, 6.5);
            mobs.add(wolf);
            wolf.tame(player);
            has(helper, player, "bestiary/tame_wolf", "gezähmt");
            Mob horse = still(helper, ModEntities.FARM_HORSE.get(), 6.5, 6.5);
            mobs.add(horse);
            helper.assertTrue(player.startRiding(horse, true, true), "Er kommt nicht aufs Pferd");
            has(helper, player, "bestiary/ride_horse", "aufgesessen");
            player.stopRiding();
            // den Weg auf einem Greif zählt Minecraft nicht: Er wird von Blick zu Blick gemessen
            TamableAnimal griffin = (TamableAnimal) (Mob) still(helper, BiomeBeasts.GRIFFIN.get(), 6.5, 4.5);
            mobs.add(griffin);
            griffin.tame(player);
            helper.assertTrue(player.startRiding(griffin, true, true), "Er kommt nicht auf den Greif");
            Collector.look(player);
            griffin.setPos(griffin.getX() + 12.0, griffin.getY(), griffin.getZ());
            player.setPos(player.getX() + 12.0, player.getY(), player.getZ());
            Collector.look(player);
            long ridden = Meters.RIDDEN.read(player);
            helper.assertTrue(ridden == 12, "Auf dem Greif zurückgelegt: " + ridden + " statt 12 Blöcke");
            has(helper, player, "bestiary/ride_griffin", "auf dem Greif");
            player.stopRiding();
            Animal cow = (Animal) (Mob) still(helper, ModEntities.CATTLE.get(), 3.5, 8.5);
            Animal bull = (Animal) (Mob) still(helper, ModEntities.CATTLE.get(), 5.5, 8.5);
            mobs.add(cow);
            mobs.add(bull);
            cow.setInLove(player);
            bull.setInLove(player);
            cow.spawnChildFromBreeding(level, bull);
            has(helper, player, "bestiary/breed_cattle", "ein Kalb");
            mobs.addAll(level.getEntities((Entity) null, cow.getBoundingBox().inflate(4.0), e -> e.getType() == ModEntities.CATTLE.get()));
            helper.succeed();
        } finally {
            player.stopRiding();
            mobs.forEach(Entity::discard);
            remove(helper, player);
        }
    }

    /** Sucht das Tier sich einen Partner? (Auch in Hüllen wie der, die nur am Boden gilt; manche Tiere tun es mit dem Gehirn.) */
    private static boolean courts(Animal animal) {
        for (WrappedGoal wrapped : animal.goalSelector.getAvailableGoals()) {
            if (courts(wrapped.getGoal(), 0)) {
                return true;
            }
        }
        return animal.getBrain().checkMemory(MemoryModuleType.BREED_TARGET, MemoryStatus.REGISTERED);
    }

    private static boolean courts(net.minecraft.world.entity.ai.goal.Goal goal, int depth) {
        if (goal instanceof BreedGoal) {
            return true;
        }
        if (depth < 2) {
            for (Field field : goal.getClass().getDeclaredFields()) {
                if (net.minecraft.world.entity.ai.goal.Goal.class.isAssignableFrom(field.getType())) {
                    try {
                        field.setAccessible(true);
                        if (field.get(goal) instanceof net.minecraft.world.entity.ai.goal.Goal inner && inner != goal && courts(inner, depth + 1)) {
                            return true;
                        }
                    } catch (IllegalAccessException | RuntimeException ignored) {
                        // dann zählt diese Hülle nicht
                    }
                }
            }
        }
        return false;
    }

    /** Jedes Tier, das man züchten soll, mag das genannte Futter, sucht einen Partner und kann Junge haben; was man zähmen soll, kann einen Herrn haben. */
    private static void offspring(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        List<String> childless = new ArrayList<>();
        for (Entry entry : Catalogue.index().entries()) {
            if (entry.goal() instanceof Goal.Tame tame) {
                Entity pet = tame.type().create(level, EntitySpawnReason.COMMAND);
                if (!(pet instanceof OwnableEntity) && !entry.name().equals("tame_star_ray")) {
                    wrong.add("kann keinen Herrn haben: " + entry.id());
                }
                if (pet != null) {
                    pet.discard();
                }
            } else if (entry.goal() instanceof Goal.Ride ride) {
                Entity mount = ride.type().create(level, EntitySpawnReason.COMMAND);
                if (!(mount instanceof LivingEntity)) {
                    wrong.add("trägt niemanden: " + entry.id());
                }
                if (mount != null) {
                    mount.discard();
                }
            } else if (entry.goal() instanceof Goal.Breed breed) {
                if (!(breed.type().create(level, EntitySpawnReason.COMMAND) instanceof Animal parent)
                        || !(breed.type().create(level, EntitySpawnReason.COMMAND) instanceof Animal other)) {
                    wrong.add("ist kein Tier: " + entry.id());
                    continue;
                }
                // so, wie sie auch in der Welt erscheinen (ein Lama hat erst dann seine Kraft, die es vererbt)
                for (Animal animal : List.of(parent, other)) {
                    EventHooks.finalizeMobSpawn(animal, level, level.getCurrentDifficultyAt(helper.absolutePos(BlockPos.ZERO)), EntitySpawnReason.COMMAND, null);
                }
                if (!parent.isFood(new ItemStack(breed.treat()))) {
                    wrong.add(entry.id() + " mag kein Futter namens " + breed.treat());
                }
                if (!courts(parent)) {
                    wrong.add(entry.id() + " sucht nie einen Partner");
                }
                try {
                    AgeableMob child = parent.getBreedOffspring(level, other);
                    if (child == null) {
                        childless.add(entry.name());
                    } else {
                        child.discard();
                    }
                } catch (RuntimeException e) {
                    KingdomsAtWar.LOGGER.error("[Fortschritte] {}", entry.id(), e);
                    wrong.add(entry.id() + ": " + e);
                }
                parent.discard();
                other.discard();
            }
        }
        KingdomsAtWar.LOGGER.info("[Fortschritte] ohne Junges beim Züchten (legen Eier oder Laich): {}", childless);
        childless.removeAll(List.of("breed_turtle", "breed_frog", "breed_sniffer", "breed_giant_turtle"));
        childless.forEach(name -> wrong.add(name + " bekommt keine Jungen"));
        report(helper, wrong);
    }

    /** Zahlen: aus der Statistik, von der Strichliste; und jede einzelne lässt sich ablesen. */
    private static void numbers(GameTestHelper helper) {
        ServerPlayer player = player(helper, "fortschritt-zahl");
        try {
            for (Entry entry : Catalogue.index().entries()) {
                if (entry.goal() instanceof Goal.Reach reach) {
                    helper.assertTrue(reach.amount() > 0 && reach.meter().read(player) >= 0, "Zahl nicht lesbar: " + entry.id());
                }
            }
            Collector.gauge(player);
            lacks(helper, player, "explorer/walk_10000", "noch keinen Schritt gegangen");
            player.getStats().setValue(player, Stats.CUSTOM.get(Stats.SPRINT_ONE_CM), 1_000_000);
            Tally.add(player, "group/combo", 25);
            Tally.add(player, "gibt/es/nicht", 5);
            helper.assertTrue(Tally.of(player, "group/combo") == 25 && Tally.of(player, "gibt/es/nicht") == 0, "Die Strichliste zählt falsch");
            Collector.gauge(player);
            has(helper, player, "explorer/walk_10000", "zehntausend Blöcke gelaufen");
            lacks(helper, player, "explorer/walk_100000", "erst zehntausend");
            has(helper, player, "settlement/combos_25", "25 Kombo-Schläge");
            lacks(helper, player, "settlement/combos_100", "erst 25");
            helper.succeed();
        } finally {
            remove(helper, player);
        }
    }

    /** Alle Einträge einer Gruppe bringen ihren Kopf, alle Gruppen den ganzen Reiter (ohne die, für die es Freunde braucht). */
    private static void groups(GameTestHelper helper) {
        ServerPlayer player = player(helper, "fortschritt-ganz");
        try {
            Tab tab = Catalogue.tabs().stream().filter(t -> t.id().equals("settlement")).findFirst().orElseThrow();
            helper.assertTrue(tab.groups().stream().anyMatch(Group::optional), "Keine Gruppe für Freunde");
            for (Group group : tab.groups()) {
                if (group.optional()) {
                    continue;
                }
                lacks(helper, player, tab.complete().id(), "es fehlt noch " + group.head().id());
                for (int i = 0; i < group.entries().size(); i++) {
                    lacks(helper, player, group.head().id(), "erst " + i + " Einträge");
                    Collector.give(player, group.entries().get(i).id());
                }
                has(helper, player, group.head().id(), "alle Einträge erreicht");
            }
            has(helper, player, tab.complete().id(), "alle Gruppen erreicht");
            helper.succeed();
        } finally {
            remove(helper, player);
        }
    }

    // =====================================================================================
    // Ältere Welten
    // =====================================================================================

    /** Wer aus einer älteren Welt kommt, hat gleich, was er schon geschafft hat – ohne Meldungen und ohne den Chat zu füllen. */
    private static void catchUp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        EmbeddedChannel[] channel = new EmbeddedChannel[1];
        ServerPlayer player = player(helper, "fortschritt-alt", channel, 4.5, 1.5);
        try {
            var stats = player.getStats();
            for (Entry entry : Catalogue.index().group("hunt/undead").entries()) {
                if (entry.goal() instanceof Goal.Kills kills) {
                    kills.types().forEach(type -> stats.setValue(player, Stats.ENTITY_KILLED.get(type), 30));
                }
            }
            stats.setValue(player, Stats.ITEM_USED.get(Items.BREAD), 12);
            stats.setValue(player, Stats.ITEM_CRAFTED.get(ModItems.STEEL_INGOT.get()), 40);
            stats.setValue(player, Stats.BLOCK_MINED.get(Blocks.IRON_ORE), 7);
            stats.setValue(player, Stats.CUSTOM.get(Stats.WALK_ONE_CM), 20_000_000);
            ItemStack box = new ItemStack(Items.SHULKER_BOX);
            box.set(net.minecraft.core.component.DataComponents.CONTAINER,
                    net.minecraft.world.item.component.ItemContainerContents.fromItems(List.of(new ItemStack(ModItems.STEEL_SWORD.get()))));
            player.getInventory().add(box);
            AdvancementHolder griffin = level.getServer().getAdvancements().get(KingdomsAtWar.id("adventure/griffin"));
            helper.assertTrue(griffin != null, "Greifenzähmer fehlt");
            griffin.value().criteria().keySet().forEach(criterion -> player.getAdvancements().award(griffin, criterion));
            drain(channel[0]);
            int found = Collector.catchUp(player);
            helper.assertTrue(found >= Collector.TELL_FROM, "Nur " + found + " nachgeholt");
            has(helper, player, "hunt/undead", "alle Untoten stehen in der Statistik");
            has(helper, player, "hunt/hunter1_zombie", "dreißig Zombies in der Statistik");
            has(helper, player, "bestiary/seen_zombie", "dreißig Zombies in der Statistik");
            has(helper, player, "kitchen/taste_bread", "Brot in der Statistik");
            has(helper, player, "armoury/item_steel_ingot", "Stahl in der Statistik");
            has(helper, player, "armoury/mine_iron_ore", "Eisenerz in der Statistik");
            has(helper, player, "armoury/item_steel_sword", "ein Schwert in der Kiste in der Tasche");
            has(helper, player, "explorer/walk_100000", "zweihunderttausend Blöcke gelaufen");
            has(helper, player, "bestiary/tame_griffin", "der alte Fortschritt bezeugt es");
            List<Object> packets = read(channel[0]);
            long chat = packets.stream().filter(ClientboundSystemChatPacket.class::isInstance).count();
            helper.assertTrue(chat == 0, chat + " Meldungen im Chat beim Nachholen");
            // was vor dem ersten Paket erreicht ist, kommt mit ihm: Dann zeigt Minecraft keine Meldungen
            CriteriaTriggers.TICK.trigger(player);
            player.getAdvancements().flushDirty(player, true);
            ClientboundUpdateAdvancementsPacket update = advancements(read(channel[0]));
            helper.assertTrue(update != null && update.shouldReset(), "Das Nachgeholte käme mit Meldungen an");
            helper.assertTrue(update.progress().containsKey(KingdomsAtWar.id("hunt/undead")), "Das Nachgeholte fehlt im ersten Paket");
            // beim zweiten Mal ist nichts mehr nachzuholen
            helper.assertTrue(Collector.catchUp(player) == 0, "Beim zweiten Betreten wird noch einmal nachgeholt");
            helper.succeed();
        } finally {
            remove(helper, player);
        }
    }

    // =====================================================================================
    // Was es kostet
    // =====================================================================================

    /** Vierzig Wesen ringsum: So lange braucht der Server je Spieler und Durchgang (die Grenze ist weit, der Testrechner ist oft beschäftigt). */
    private static void cost(GameTestHelper helper) {
        ServerPlayer player = player(helper, "fortschritt-zeit");
        List<Entity> mobs = new ArrayList<>();
        try {
            for (int i = 0; i < 40; i++) {
                double x = 1.5 + i % 8;
                double z = 3.5 + i / 8;
                mobs.add(i % 2 == 0 ? still(helper, ModEntities.CATTLE.get(), x, z) : still(helper, ModEntities.FARM_CHICKEN.get(), x, z));
            }
            for (int i = 0; i < 36; i++) {
                player.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
            }
            Map<String, Runnable> work = new java.util.LinkedHashMap<>();
            work.put("Umsehen", () -> Collector.look(player));
            work.put("Orte", () -> Collector.place(player));
            work.put("Taschen", () -> Collector.pockets(player));
            work.put("Zahlen", () -> Collector.gauge(player));
            StringBuilder report = new StringBuilder();
            double worst = 0.0;
            for (Map.Entry<String, Runnable> step : work.entrySet()) {
                for (int i = 0; i < 200; i++) {
                    step.getValue().run();   // warm laufen
                }
                long start = System.nanoTime();
                for (int i = 0; i < 200; i++) {
                    step.getValue().run();
                }
                double micros = (System.nanoTime() - start) / 200_000.0;
                worst = Math.max(worst, micros);
                report.append(String.format(Locale.ROOT, "%s %.0f µs, ", step.getKey(), micros));
            }
            long start = System.nanoTime();
            Collector.catchUp(player);
            KingdomsAtWar.LOGGER.info("[Fortschritte] Zeit je Durchgang: {}Nachholen beim Betreten {} ms", report, (System.nanoTime() - start) / 1_000_000);
            helper.assertTrue(worst < 3_000.0, "Zu langsam: " + report);
            helper.succeed();
        } finally {
            mobs.forEach(Entity::discard);
            remove(helper, player);
        }
    }
}
