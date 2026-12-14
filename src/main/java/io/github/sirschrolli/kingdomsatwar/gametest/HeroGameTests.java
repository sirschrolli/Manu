package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.CrystalFormationBlock;
import io.github.sirschrolli.kingdomsatwar.hero.Crystals;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.magic.Mana;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.worldgen.CrystalFormationFeature;
import io.github.sirschrolli.kingdomsatwar.worldgen.ModWorldgen;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests zum eigenen Helden: Herz- und Manakristalle geben dauerhaft ein halbes Herz bzw. 10 Mana mehr (seit 1.9.1 höchstens 50
 * jeder Sorte), sie wachsen auf Höhlenböden (nie unter freiem Himmel, im Wasser oder auf Erde), lassen sich abbauen, und
 * Schatztruhen, Drachenbosse und Erzmagier geben sie her. Dazu die Heldenstufen bis 500, die Talente mit ihrer
 * Meisterschaft, die Heldenkraft und das Licht der Unsterblichkeit.
 */
final class HeroGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRYSTALS =
            ModGameTests.TEST_FUNCTIONS.register("hero_crystals", () -> HeroGameTests::crystals);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRYSTAL_CAVES =
            ModGameTests.TEST_FUNCTIONS.register("hero_crystal_caves", () -> HeroGameTests::crystalCaves);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRYSTAL_LOOT =
            ModGameTests.TEST_FUNCTIONS.register("hero_crystal_loot", () -> HeroGameTests::crystalLoot);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEVELS =
            ModGameTests.TEST_FUNCTIONS.register("hero_levels", () -> HeroGameTests::levels);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TALENTS =
            ModGameTests.TEST_FUNCTIONS.register("hero_talents", () -> HeroGameTests::talents);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SOURCES =
            ModGameTests.TEST_FUNCTIONS.register("hero_sources", () -> HeroGameTests::sources);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SETTLE =
            ModGameTests.TEST_FUNCTIONS.register("hero_settle", () -> HeroGameTests::settle);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PAT =
            ModGameTests.TEST_FUNCTIONS.register("hero_pat", () -> HeroGameTests::pat);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COMMAND =
            ModGameTests.TEST_FUNCTIONS.register("hero_command", () -> HeroGameTests::command);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MIGHT =
            ModGameTests.TEST_FUNCTIONS.register("hero_might", () -> HeroGameTests::might);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> IMMORTAL =
            ModGameTests.TEST_FUNCTIONS.register("hero_immortal", () -> HeroGameTests::immortal);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FAME =
            ModGameTests.TEST_FUNCTIONS.register("hero_fame", () -> HeroGameTests::fame);

    private HeroGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(CRYSTALS, CRYSTAL_CAVES, CRYSTAL_LOOT, LEVELS, TALENTS, SOURCES, SETTLE, PAT, COMMAND, MIGHT, IMMORTAL, FAME)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /**
     * Herzkristalle: Rechtsklick nimmt einen auf – ein halbes Herz mehr (seit 1.3), gleich gefüllt; nach 25 ist Schluss (der
     * Kristall bleibt in der Hand). Die Herzen kommen nach dem Wiedereinstieg zurück. Manakristalle: 10 Mana mehr, gleich gefüllt,
     * und das Mana erholt sich bis zum neuen Höchstwert.
     */
    private static void crystals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            Crystals.set(player, Crystals.Count.NONE);
            helper.assertTrue(near(player.getMaxHealth(), 20.0f), "Ohne Kristalle sollte man zehn Herzen haben: " + player.getMaxHealth());

            // --- Herzkristalle ---
            player.setHealth(10.0f);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HEART_CRYSTAL.get(), Crystals.MAX + 2));
            InteractionResult first = player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(first.consumesAction(), "Herzkristall lässt sich nicht aufnehmen: " + first);
            helper.assertTrue(Crystals.of(player).hearts() == 1 && near(player.getMaxHealth(), 21.0f) && near(player.getHealth(), 11.0f),
                    "Ein Herzkristall sollte ein halbes Herz mehr geben (und es füllen): " + Crystals.of(player) + ", "
                            + player.getHealth() + "/" + player.getMaxHealth());
            helper.assertTrue(player.getMainHandItem().getCount() == Crystals.MAX + 1, "Der Kristall wird nicht verbraucht");
            for (int i = 1; i < Crystals.MAX; i++) {
                player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
            }
            helper.assertValueEqual(Crystals.MAX, 50, "so viele Kristalle jeder Sorte (seit 1.9.1)");
            helper.assertTrue(Crystals.of(player).hearts() == Crystals.MAX && near(player.getMaxHealth(), 20.0f + 1.0f * Crystals.MAX),
                    "Alle Herzkristalle sollten 35 Herzen geben (je ein halbes): " + player.getMaxHealth());
            InteractionResult full = player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(!full.consumesAction() && player.getMainHandItem().getCount() == 2 && Crystals.of(player).hearts() == Crystals.MAX,
                    "Über alle Herzkristalle hinaus sollte nichts gehen: " + full + ", " + player.getMainHandItem().getCount());

            // nach dem Tod oder Wiedereinstieg: die Herzen kommen zurück
            var health = player.getAttribute(Attributes.MAX_HEALTH);
            helper.assertTrue(health != null && health.getModifier(Crystals.HEALTH_ID) != null, "Die Herzen fehlen als Steigerung");
            health.removeModifier(Crystals.HEALTH_ID);
            helper.assertTrue(near(player.getMaxHealth(), 20.0f), "Steigerung lässt sich nicht entfernen");
            Crystals.applyHealth(player);
            helper.assertTrue(near(player.getMaxHealth(), 20.0f + 1.0f * Crystals.MAX), "Die Herzen kommen nicht zurück: " + player.getMaxHealth());

            // --- Manakristalle ---
            Mana.set(player, 0.0f);
            helper.assertTrue(near(Mana.maxFor(player), Mana.BASE_MAX), "Ohne Manakristall sollte man " + Mana.BASE_MAX + " Mana fassen");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MANA_CRYSTAL.get(), 3));
            helper.assertTrue(player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND).consumesAction(),
                    "Manakristall lässt sich nicht aufnehmen");
            helper.assertTrue(Crystals.of(player).mana() == 1 && near(Mana.maxFor(player), Mana.BASE_MAX + Crystals.MANA_PER_CRYSTAL)
                    && near(Mana.get(player), Crystals.MANA_PER_CRYSTAL), "Ein Manakristall sollte 10 Mana mehr geben (und füllen): "
                    + Mana.get(player) + "/" + Mana.maxFor(player));
            Mana.regenerate(player, 20 * 120);
            helper.assertTrue(near(Mana.get(player), Mana.BASE_MAX + Crystals.MANA_PER_CRYSTAL),
                    "Mana erholt sich nicht bis zum neuen Höchstwert: " + Mana.get(player));
            helper.assertTrue(Crystals.of(player).hearts() == Crystals.MAX, "Manakristall verändert die Herzen");

            // zurücksetzen: Lebenspunkte sinken wieder auf zehn Herzen
            Crystals.set(player, Crystals.Count.NONE);
            helper.assertTrue(near(player.getMaxHealth(), 20.0f) && player.getHealth() <= 20.0f, "Zurücksetzen nimmt die Herzen nicht");
            helper.succeed();
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
    }

    /**
     * Höhlenkristalle: Beide Weltgen-Merkmale gibt es und sie setzen ihren Kristall. Er wächst auf Gestein in einer Höhle
     * (Luft darüber), nicht unter freiem Himmel, nicht auf Erde, nicht im Wasser und nicht unter einer zu niedrigen Decke;
     * er schaut in verschiedene Richtungen. Abgebaut gibt er den Kristall – auch wenn man ihm den Boden wegschlägt.
     */
    private static void crystalCaves(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        var placed = level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
        for (ModWorldgen.CrystalVein vein : ModWorldgen.CRYSTAL_VEINS) {
            Feature feature = features.getOrThrow(vein.featureKey()).value();
            helper.assertTrue(feature instanceof CrystalFormationFeature f && f.crystal().is(vein.crystal().get()),
                    "Weltgen-Merkmal " + vein.name() + " setzt nicht " + vein.crystal().get());
            helper.assertTrue(placed.get(vein.placedKey()).isPresent(), "Platziertes Merkmal " + vein.name() + " fehlt");
        }

        BlockPos column = new BlockPos(4, 0, 4);
        BlockPos floor = column.above();
        BlockPos spot = floor.above();
        BlockPos origin = spot.above();
        LevelChunk chunk = level.getChunkAt(helper.absolutePos(column));
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG));
        try {
            BlockState heart = ModBlocks.HEART_CRYSTAL_FORMATION.get().defaultBlockState();
            CrystalFormationFeature small = new CrystalFormationFeature(heart, 3);

            // unter freiem Himmel: nichts
            clear(helper, column);
            helper.setBlock(floor, Blocks.STONE);
            helper.assertTrue(!place(helper, small, origin, 1), "Kristall wächst unter freiem Himmel");

            // in einer Höhle (die Oberfläche liegt weit darüber): auf Gestein ja ...
            BlockPos abs = helper.absolutePos(column);
            chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG)
                    .update(abs.getX() & 15, abs.getY() + 30, abs.getZ() & 15, Blocks.STONE.defaultBlockState());
            for (Block rock : List.of(Blocks.STONE, Blocks.DEEPSLATE, Blocks.TUFF)) {
                clear(helper, column);
                helper.setBlock(floor, rock);
                helper.assertTrue(place(helper, small, origin, 2), "Kristall wächst nicht auf " + rock);
                helper.assertBlockPresent(ModBlocks.HEART_CRYSTAL_FORMATION.get(), spot);
            }
            // ... auf Erde, im Wasser und unter zu niedriger Decke nicht
            clear(helper, column);
            helper.setBlock(floor, Blocks.DIRT);
            helper.assertTrue(!place(helper, small, origin, 3), "Kristall wächst auf Erde");
            clear(helper, column);
            helper.setBlock(floor, Blocks.STONE);
            helper.setBlock(spot, Blocks.WATER);
            helper.setBlock(origin, Blocks.WATER);
            helper.assertTrue(!place(helper, small, origin, 4), "Kristall wächst im Wasser");
            clear(helper, column);
            helper.setBlock(floor, Blocks.STONE);
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(spot.above(y), Blocks.STONE);
            }
            helper.assertTrue(!place(helper, small, spot, 5), "Kristall wächst unter zu niedriger Decke");

            // verschiedene Richtungen
            Set<Direction> facings = new HashSet<>();
            for (int seed = 0; seed < 12; seed++) {
                clear(helper, column);
                helper.setBlock(floor, Blocks.STONE);
                place(helper, small, origin, 0x9E3779B97F4A7C15L * (seed + 1));
                facings.add(helper.getBlockState(spot).getValue(HorizontalDirectionalBlock.FACING));
            }
            helper.assertTrue(facings.size() >= 3, "Kristalle schauen immer gleich: " + facings);

            // Abbauen gibt den Kristall; ohne Boden zerbricht er und gibt ihn ebenso
            for (Crystals.Kind kind : Crystals.Kind.values()) {
                Block block = kind == Crystals.Kind.HEART ? ModBlocks.HEART_CRYSTAL_FORMATION.get() : ModBlocks.MANA_CRYSTAL_FORMATION.get();
                Item item = kind == Crystals.Kind.HEART ? ModItems.HEART_CRYSTAL.get() : ModItems.MANA_CRYSTAL.get();
                helper.assertTrue(((CrystalFormationBlock) block).kind() == kind, block + " ist kein " + kind);

                clear(helper, column);
                helper.setBlock(floor, Blocks.STONE);
                helper.setBlock(spot, block);
                level.destroyBlock(helper.absolutePos(spot), true);
                helper.assertTrue(takeDrops(helper, spot, item) == 1, block + " gibt beim Abbauen keinen Kristall");

                clear(helper, column);
                helper.setBlock(floor, Blocks.STONE);
                helper.setBlock(spot, block);
                level.destroyBlock(helper.absolutePos(floor), false);
                helper.assertBlockNotPresent(block, spot);
                helper.assertTrue(takeDrops(helper, spot, item) == 1, block + " gibt ohne Boden keinen Kristall");
            }
            clear(helper, column);
            helper.succeed();
        } finally {
            Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG));
        }
    }

    /**
     * Beute: In der Schatzkammer der Stammburg liegen Herz- und Manakristalle, im Allerheiligsten des Magierturms vor
     * allem Manakristalle; jeder Drachenboss lässt etwa jedes zweite Mal einen Herzkristall fallen (Nyxar je zur Hälfte zwei
     * und sicher einen Manakristall), jeder Erzmagier beim ersten Sieg einen Manakristall.
     */
    private static void crystalLoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var tables = level.getServer().reloadableRegistries();
        LootParams chest = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                .create(LootContextParamSets.CHEST);
        // seit 1.3 (seltenere Schätze) halb so oft: in der Schatzkammer etwa jede siebte Truhe ein Herzkristall, jede zwölfte
        // ein Manakristall; im Allerheiligsten fast jede vierte ein Manakristall
        int[] treasury = count(tables.getLootTable(ModLootTables.REALM_TREASURY), chest, 400);
        helper.assertTrue(treasury[0] >= 35 && treasury[0] <= 90 && treasury[1] >= 15 && treasury[1] <= 55,
                "Schatzkammer gibt nicht die erwarteten Kristalle: " + treasury[0] + " Herz, " + treasury[1] + " Mana in 400 Truhen");
        int[] sanctum = count(tables.getLootTable(ModLootTables.MAGE_TOWER_SANCTUM), chest, 400);
        helper.assertTrue(sanctum[1] >= 65 && sanctum[1] <= 125 && sanctum[1] > sanctum[0] * 2,
                "Allerheiligstes gibt nicht die erwarteten Manakristalle: " + sanctum[0] + " Herz, " + sanctum[1] + " Mana in 400 Truhen");

        ServerPlayer victim = helper.makeMockServerPlayerInLevel();
        try {
            LootParams death = new LootParams.Builder(level)
                    .withParameter(LootContextParams.THIS_ENTITY, victim)
                    .withParameter(LootContextParams.ORIGIN, victim.position())
                    .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                    .create(LootContextParamSets.ENTITY);
            List<EntityType<?>> bosses = new ArrayList<>(List.of(ModEntities.PYRRHON.get(), ModEntities.GLACIARA.get(), ModEntities.VERDANTIS.get(),
                    ModEntities.TERRAGON.get(), ModEntities.VOLTARION.get(), ModEntities.THALASSA.get()));
            // seit 1.2 ist der Herzkristall nie sicher: die Drachen (je einer) und Nyxar (zwei) lassen jeden nur etwa jedes zweite
            // Mal fallen
            for (EntityType<?> boss : bosses) {
                int[] loot = count(table(level, boss), death, 200);
                helper.assertTrue(loot[0] >= 70 && loot[0] <= 130 && loot[1] == 0, boss + " lässt den Herzkristall nicht etwa jedes zweite Mal fallen: "
                        + loot[0] + "/" + loot[1] + " in 200 Siegen");
            }
            int[] nyxar = count(table(level, ModEntities.NYXAR.get()), death, 200);
            helper.assertTrue(nyxar[0] >= 140 && nyxar[0] <= 260 && nyxar[1] == 200, "Nyxar lässt nicht im Schnitt einen Herz- und sicher einen "
                    + "Manakristall fallen: " + nyxar[0] + "/" + nyxar[1] + " in 200 Siegen");
            // die Erzmagier (in jedem ihrer Türme einer): der Manakristall nur beim ersten eigenen Sieg (seit 1.1.3)
            for (var mage : ModEntities.MAGES.values()) {
                victim.getStats().setValue(victim, net.minecraft.stats.Stats.ENTITY_KILLED.get(mage.get()), 1);
                LootParams first = new LootParams.Builder(level)
                        .withParameter(LootContextParams.THIS_ENTITY, victim)
                        .withParameter(LootContextParams.ORIGIN, victim.position())
                        .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                        .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, victim)
                        .create(LootContextParamSets.ENTITY);
                int[] loot = count(table(level, mage.get()), first, 1);
                helper.assertTrue(loot[0] == 0 && loot[1] == 1, mage.getId() + " lässt beim ersten Sieg nicht genau einen Manakristall fallen: "
                        + loot[0] + "/" + loot[1]);
                int[] again = count(table(level, mage.get()), death, 1);
                helper.assertTrue(again[0] == 0 && again[1] == 0, mage.getId() + " lässt danach noch Kristalle fallen: " + again[0] + "/" + again[1]);
            }
        } finally {
            level.getServer().getPlayerList().remove(victim);
        }
        helper.succeed();
    }

    /**
     * Heldenstufen: steigende Schwellen bis Stufe 500 (Stufe 100: 1.171.566 Heldenerfahrung, Stufe 200: 4.307.066, Stufe 500:
     * 20.913.566), jede Stufe zu genau ihrer Erfahrung, ein Talentpunkt je Kraftstufe (199 bis Stufe 500, etwa alle zweieinhalb
     * Stufen) und zwei für jeden neuen Rang (Recke 20 … Unsterblicher 200); mit allen Punkten lässt sich nicht jedes Talent
     * meistern. Auf Stufe 500 ist der Held so stark wie bis 1.9 auf Stufe 200; alte Helden werden auf die Stufe gehoben, die sie
     * genauso stark macht.
     */
    private static void levels(GameTestHelper helper) {
        helper.assertValueEqual(HeroLevel.total(1), 0, "Stufe 1 ohne Erfahrung");
        for (int level = 2; level <= HeroLevel.MAX_LEVEL; level++) {
            int need = HeroLevel.total(level);
            helper.assertTrue(need > HeroLevel.total(level - 1), "Schwelle zu Heldenstufe " + level + " steigt nicht");
            helper.assertValueEqual(HeroLevel.levelFor(need), level, "Heldenstufe zur Schwelle " + need);
            helper.assertValueEqual(HeroLevel.levelFor(need - 1), level - 1, "Heldenstufe knapp unter der Schwelle " + need);
        }
        helper.assertValueEqual(HeroLevel.levelFor(Integer.MAX_VALUE / 2), HeroLevel.MAX_LEVEL, "höchste Heldenstufe");
        HeroLevel.Hero hero = new HeroLevel.Hero(HeroLevel.total(40), List.of(3, 2), 0);
        helper.assertValueEqual(hero.skills().size(), io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.values().length, "Knoten werden aufgefüllt");
        helper.assertValueEqual(HeroLevel.pointsFor(40), 15 + 2 * HeroLevel.RANK_BONUS, "Talentpunkte auf Stufe 40");
        helper.assertValueEqual(hero.unspent(), HeroLevel.pointsFor(40) - 5, "freie Talentpunkte auf Stufe 40");
        helper.assertValueEqual(HeroLevel.MAX_LEVEL, 500, "höchste Heldenstufe (seit 1.9.1)");
        helper.assertValueEqual(HeroLevel.total(HeroLevel.LEGEND_LEVEL), 1_171_566, "Heldenerfahrung für Stufe 100 (unverändert)");
        helper.assertValueEqual(HeroLevel.total(101) - HeroLevel.total(100), 25_295 + HeroLevel.LATE_GROWTH, "Stufe 101: sanft weiter");
        helper.assertValueEqual(HeroLevel.total(HeroLevel.IMMORTAL_LEVEL), 4_307_066, "Heldenerfahrung für Stufe 200 (unverändert)");
        helper.assertValueEqual(HeroLevel.total(HeroLevel.MAX_LEVEL), 20_913_566, "Heldenerfahrung für Stufe 500");
        helper.assertTrue(HeroLevel.total(51) - HeroLevel.total(50) > 10_000, "eine Stufe um 50 ist zu schnell erreicht");
        // seit 0.61: alte Spielstände behalten Stufe und Fortschritt, nur der weitere Weg wird länger
        for (int level = 1; level < HeroLevel.LEGEND_LEVEL; level += 7) {
            int old = 40 * (level - 1) * (level - 1);
            int half = old + (40 * level * level - old) / 2;
            helper.assertValueEqual(HeroLevel.levelFor(HeroLevel.migrate(old)), level, "Stufe nach dem Umrechnen (Stufe " + level + ")");
            helper.assertValueEqual(HeroLevel.levelFor(HeroLevel.migrate(half)), level, "halbe Stufe nach dem Umrechnen (Stufe " + level + ")");
            float progress = HeroLevel.progress(HeroLevel.migrate(half));
            helper.assertTrue(progress > 0.45f && progress < 0.55f, "Fortschritt nach dem Umrechnen: " + progress);
        }
        helper.assertValueEqual(HeroLevel.migrate(392_040), HeroLevel.total(HeroLevel.LEGEND_LEVEL), "Legende bleibt Legende");
        net.minecraft.nbt.CompoundTag legacyTag = new net.minecraft.nbt.CompoundTag();
        legacyTag.putInt("experience", 3240);
        legacyTag.putInt("discoveries", 4);
        HeroLevel.Hero legacy = HeroLevel.Hero.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, legacyTag).getOrThrow();
        helper.assertValueEqual(legacy.level(), HeroLevel.stretched(10), "alter Held (Stufe 10) nach dem Laden");
        helper.assertValueEqual(legacy.experience(), HeroLevel.total(HeroLevel.stretched(10)), "alter Held: Erfahrung auf die neue Kurve umgerechnet");
        net.minecraft.nbt.Tag saved = HeroLevel.Hero.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, legacy).getOrThrow();
        helper.assertValueEqual(HeroLevel.Hero.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, saved).getOrThrow().experience(),
                legacy.experience(), "neuer Held wird beim Laden nicht noch einmal umgerechnet");
        // seit 1.9.1: der Weg geht bis 500, die Kraft verteilt sich darauf – Stufe 500 ist so stark wie bisher Stufe 200
        helper.assertValueEqual(HeroLevel.might(1), 0, "Kraftstufen auf Stufe 1");
        helper.assertValueEqual(HeroLevel.might(HeroLevel.MAX_LEVEL), HeroLevel.MIGHT_STEPS, "Kraftstufen auf Stufe 500");
        helper.assertValueEqual(HeroLevel.levelHealth(500), 38.0, "Heldenkraft auf Stufe 500: 19 Herzen");
        helper.assertTrue(Math.abs(HeroLevel.levelDamage(500) - 7.96) < 1.0e-9, "Heldenkraft auf Stufe 500: Schaden " + HeroLevel.levelDamage(500));
        helper.assertValueEqual(HeroLevel.levelToughness(500), 7.0, "Heldenkraft auf Stufe 500: Härte");
        helper.assertValueEqual(HeroLevel.levelMana(500), 398, "Heldenkraft auf Stufe 500: Mana");
        helper.assertTrue(Math.abs(HeroLevel.levelRegen(500) - 0.995f) < 1.0e-5f, "Heldenkraft auf Stufe 500: Erholung");
        for (int level = 2; level <= HeroLevel.MAX_LEVEL; level++) {
            int step = HeroLevel.might(level) - HeroLevel.might(level - 1);
            helper.assertTrue(step == 0 || step == 1, "Stufe " + level + " bringt " + step + " Kraftstufen");
            helper.assertTrue(HeroLevel.levelDamage(level) > HeroLevel.levelDamage(level - 1), "Stufe " + level + " bringt keinen Schaden");
        }
        // alte Helden (Fassung 2, Weg bis 200): auf die Stufe gehoben, die sie genauso stark macht – nichts geht verloren
        for (int old = 1; old <= HeroLevel.IMMORTAL_LEVEL; old += old < 190 ? 7 : 1) {
            int now = HeroLevel.stretched(old);
            int oldRanks = HeroLevel.Rank.of(old).ordinal();
            helper.assertValueEqual(HeroLevel.levelFor(HeroLevel.stretch(HeroLevel.total(old))), now, "Stufe nach dem Umrechnen (alte Stufe " + old + ")");
            helper.assertTrue(HeroLevel.might(now) == old - 1 && (now == 1 || HeroLevel.might(now - 1) < old - 1),
                    "alte Stufe " + old + " → " + now + ": nicht die erste gleich starke Stufe");
            helper.assertTrue(HeroLevel.pointsFor(now) >= old - 1 + oldRanks * HeroLevel.RANK_BONUS, "Talentpunkte gehen verloren (alte Stufe " + old + ")");
            helper.assertTrue(HeroLevel.levelHealth(now) >= 2.0 * ((old - 1) / 10) && HeroLevel.levelDamage(now) >= 0.04 * (old - 1) - 1.0e-9
                    && HeroLevel.levelToughness(now) >= (old - 1) / 25 && HeroLevel.levelMana(now) >= 2 * (old - 1),
                    "Heldenkraft geht verloren (alte Stufe " + old + " → " + now + ")");
            helper.assertTrue(HeroLevel.Rank.of(now).ordinal() >= oldRanks, "Rang geht verloren (alte Stufe " + old + ")");
            if (old < HeroLevel.IMMORTAL_LEVEL) {
                int half = HeroLevel.total(old) + (HeroLevel.total(old + 1) - HeroLevel.total(old)) / 2;
                int moved = HeroLevel.levelFor(HeroLevel.stretch(half));
                helper.assertTrue(moved >= now && moved < HeroLevel.stretched(old + 1), "halbe alte Stufe " + old + " → " + moved);
            }
        }
        helper.assertValueEqual(HeroLevel.stretched(200), 500, "Stufe 200 wird 500");
        helper.assertValueEqual(HeroLevel.stretch(HeroLevel.total(200)), HeroLevel.total(500), "der Unsterbliche wird Stufe 500");
        net.minecraft.nbt.CompoundTag oldTag = new net.minecraft.nbt.CompoundTag();
        oldTag.putInt("experience", HeroLevel.total(100));
        oldTag.putInt("curve", 2);
        HeroLevel.Hero oldHero = HeroLevel.Hero.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, oldTag).getOrThrow();
        helper.assertValueEqual(oldHero.level(), HeroLevel.stretched(100), "die alte Legende nach dem Laden");
        net.minecraft.nbt.Tag again = HeroLevel.Hero.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, oldHero).getOrThrow();
        helper.assertValueEqual(HeroLevel.Hero.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, again).getOrThrow().experience(), oldHero.experience(),
                "umgerechneter Held wird beim Laden nicht noch einmal umgerechnet");
        // seit 3.6.2: frei verteilte Talentpunkte von vor dem Talentbaum kommen beim Laden zurück, Stufe und Erfahrung bleiben
        net.minecraft.nbt.CompoundTag freeTag = new net.minecraft.nbt.CompoundTag();
        freeTag.putInt("experience", HeroLevel.total(120));
        freeTag.putInt("curve", HeroLevel.CURVE_VERSION);
        freeTag.putInt("discoveries", 9);
        net.minecraft.nbt.ListTag talentTag = new net.minecraft.nbt.ListTag();
        for (int points : new int[] {12, 3, 0, 8, 0, 4, 6}) {
            talentTag.add(net.minecraft.nbt.IntTag.valueOf(points));
        }
        freeTag.put("talents", talentTag);
        HeroLevel.Hero freeHero = HeroLevel.Hero.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, freeTag).getOrThrow();
        helper.assertTrue(freeHero.spent() == 0 && freeHero.spent(HeroLevel.Pot.CRAFT) == 0 && freeHero.level() == 120 && freeHero.discoveries() == 9,
                "Held von vor dem Talentbaum nach dem Laden: " + freeHero);
        HeroLevel.Hero treeHero = HeroLevel.Hero.withTalents(HeroLevel.total(120), List.of(12, 3), 9)
                .with(io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.CRITICAL, 2);
        net.minecraft.nbt.Tag treeTag = HeroLevel.Hero.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, treeHero).getOrThrow();
        helper.assertValueEqual(HeroLevel.Hero.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, treeTag).getOrThrow(), treeHero,
                "ein Held mit Talentbaum wird genau so geladen, wie er gespeichert wurde");
        // Ränge und ihre Punkte
        helper.assertValueEqual(HeroLevel.Rank.of(1), HeroLevel.Rank.SQUIRE, "Rang auf Stufe 1");
        helper.assertValueEqual(HeroLevel.Rank.of(19), HeroLevel.Rank.SQUIRE, "Rang auf Stufe 19");
        helper.assertValueEqual(HeroLevel.Rank.of(20), HeroLevel.Rank.WARRIOR, "Rang auf Stufe 20");
        helper.assertValueEqual(HeroLevel.Rank.of(40), HeroLevel.Rank.KNIGHT, "Rang auf Stufe 40");
        helper.assertValueEqual(HeroLevel.Rank.of(79), HeroLevel.Rank.HERO, "Rang auf Stufe 79");
        helper.assertValueEqual(HeroLevel.Rank.of(99), HeroLevel.Rank.WARLORD, "Rang auf Stufe 99");
        helper.assertValueEqual(HeroLevel.Rank.of(100), HeroLevel.Rank.LEGEND, "Rang auf Stufe 100");
        helper.assertValueEqual(HeroLevel.Rank.of(119), HeroLevel.Rank.LEGEND, "Rang auf Stufe 119");
        helper.assertValueEqual(HeroLevel.Rank.of(120), HeroLevel.Rank.MYTH, "Rang auf Stufe 120");
        helper.assertValueEqual(HeroLevel.Rank.of(140), HeroLevel.Rank.DEMIGOD, "Rang auf Stufe 140");
        helper.assertValueEqual(HeroLevel.Rank.of(160), HeroLevel.Rank.TITAN, "Rang auf Stufe 160");
        helper.assertValueEqual(HeroLevel.Rank.of(199), HeroLevel.Rank.STARWALKER, "Rang auf Stufe 199");
        helper.assertValueEqual(HeroLevel.Rank.of(200), HeroLevel.Rank.IMMORTAL, "Rang auf Stufe 200");
        helper.assertValueEqual(HeroLevel.Rank.of(500), HeroLevel.Rank.IMMORTAL, "Rang auf Stufe 500");
        helper.assertTrue(HeroLevel.Rank.IMMORTAL.next() == null, "nach dem Unsterblichen kommt kein Rang mehr");
        helper.assertValueEqual(HeroLevel.pointsFor(19), 7, "Talentpunkte auf Stufe 19");
        helper.assertValueEqual(HeroLevel.pointsFor(20), 7 + HeroLevel.RANK_BONUS, "Talentpunkte auf Stufe 20 (mit Rangbonus)");
        helper.assertValueEqual(HeroLevel.pointsFor(100), 39 + 5 * HeroLevel.RANK_BONUS, "Talentpunkte auf Stufe 100");
        helper.assertValueEqual(HeroLevel.pointsFor(200), 79 + 10 * HeroLevel.RANK_BONUS, "Talentpunkte auf Stufe 200");
        helper.assertValueEqual(HeroLevel.pointsFor(500), 199 + 10 * HeroLevel.RANK_BONUS, "Talentpunkte auf Stufe 500 (wie bisher auf 200)");
        helper.assertTrue(HeroLevel.pointsFor(HeroLevel.MAX_LEVEL) < HeroLevel.Talent.of(HeroLevel.Pot.COMBAT).size() * HeroLevel.MAX_TALENT,
                "mit allen Punkten ließe sich jedes Kampftalent meistern");
        // der Talentbaum (3.6.2) fasst in beiden Töpfen mehr, als der ganze Weg hergibt – man muss wählen
        for (HeroLevel.Pot pot : HeroLevel.Pot.values()) {
            int room = 0;
            for (var skill : io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.of(pot)) {
                room += skill.max();
            }
            int all = pot == HeroLevel.Pot.COMBAT ? HeroLevel.pointsFor(HeroLevel.MAX_LEVEL) : HeroLevel.craftPointsFor(HeroLevel.MAX_LEVEL);
            helper.assertTrue(room > all, "der Baum " + pot + " fasst nur " + room + " von " + all + " Punkten");
        }
        helper.succeed();
    }

    /**
     * Talente: Punkte gibt es nur, so viele die Stufe hergibt, höchstens vierzig je Talent; jeder Punkt wirkt sofort (Schaden,
     * Leben, Tempo, Rüstung, Mana, Glück). Neu verteilen kostet eine Silbermünze je Punkt – ohne Geld geht es nicht.
     * Die Erfahrung von Minecraft bleibt dabei unberührt.
     */
    private static void talents(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            double damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            double health = player.getAttributeValue(Attributes.MAX_HEALTH);
            double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
            double armor = player.getAttributeValue(Attributes.ARMOR);
            double luck = player.getAttributeValue(Attributes.LUCK);
            float mana = Mana.maxFor(player);
            int vanilla = player.totalExperience;
            helper.assertTrue(!HeroLevel.spend(player, HeroLevel.Talent.STRENGTH), "Punkt ohne Heldenstufe");
            HeroLevel.award(player, HeroLevel.total(19));
            helper.assertValueEqual(HeroLevel.of(player).level(), 19, "Heldenstufe nach der Erfahrung");
            helper.assertValueEqual(HeroLevel.pointsFor(19), HeroLevel.Talent.of(HeroLevel.Pot.COMBAT).size(),
                    "Talentpunkte auf Stufe 19 (je Kampftalent einer)");
            helper.assertValueEqual(HeroLevel.craftPointsFor(19), HeroLevel.Talent.of(HeroLevel.Pot.CRAFT).size(),
                    "Handwerkspunkte auf Stufe 19 (je Handwerk einer)");
            helper.assertValueEqual(player.totalExperience, vanilla, "die Minecraft-Erfahrung darf sich nicht ändern");
            // seit 3.6.2 ein Baum: zuerst je ein Punkt in den Anfang jedes Asts, die Knoten darunter sind noch zu
            for (var skill : io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.values()) {
                if (skill.parent() == null) {
                    helper.assertTrue(HeroLevel.spend(player, skill), "Punkt für " + skill + " geht nicht");
                }
            }
            helper.assertTrue(!HeroLevel.spend(player, io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.TOUGHNESS),
                    "Zähigkeit ist ohne zehn Punkte Lebenskraft schon offen");
            helper.assertTrue(HeroLevel.spend(player, HeroLevel.Talent.VITALITY) && HeroLevel.spend(player, HeroLevel.Talent.VITALITY),
                    "die letzten Punkte in die Lebenskraft");
            helper.assertTrue(!HeroLevel.spend(player, HeroLevel.Talent.STRENGTH), "mehr Punkte als die Stufe hergibt");
            helper.assertTrue(!HeroLevel.spend(player, HeroLevel.Talent.MINING), "mehr Handwerkspunkte als die Stufe hergibt");
            double might = HeroLevel.levelDamage(19);
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - (damage + 0.3 + might)) < 1.0e-6, "Stärke");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MAX_HEALTH) - (health + 3.0 + HeroLevel.levelHealth(19))) < 1.0e-6,
                    "Lebenskraft");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * 1.0125) < 1.0e-6, "Gewandtheit");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ARMOR) - armor) < 1.0e-6, "Zähigkeit ohne Punkt");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.LUCK) - (luck + 0.2)) < 1.0e-6, "Glück");
            helper.assertTrue(Math.abs(Mana.maxFor(player) - (mana + 8.0f + HeroLevel.levelMana(19))) < 1.0e-3f, "Zauberkunst");
            helper.assertTrue(Math.abs(HeroLevel.fishingHaste(player) - 0.015f) < 1.0e-6f && Math.abs(HeroLevel.fishingZone(player) - 0.01f) < 1.0e-6f,
                    "Angelkunst: " + HeroLevel.fishingHaste(player));
            // höchstens vierzig Punkte je Talent (seit 0.77; die zweiten zwanzig sind die Meisterschaft)
            HeroLevel.award(player, HeroLevel.total(100));
            int spent = 0;
            while (HeroLevel.spend(player, HeroLevel.Talent.STRENGTH)) {
                spent++;
            }
            helper.assertValueEqual(HeroLevel.of(player).points(HeroLevel.Talent.STRENGTH), HeroLevel.MAX_TALENT, "Stärke voll");
            helper.assertValueEqual(spent, HeroLevel.MAX_TALENT - 1, "Punkte bis zum vollen Talent");
            double mightNow = HeroLevel.levelDamage(HeroLevel.of(player).level());
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - (damage + 12.0 + mightNow)) < 1.0e-6,
                    "Stärke gemeistert: " + player.getAttributeValue(Attributes.ATTACK_DAMAGE));
            // die Werte kommen nach dem Wiedereinstieg zurück
            player.getAttribute(Attributes.ATTACK_DAMAGE).removeModifier(KingdomsAtWar.id("hero_strength"));
            player.getAttribute(Attributes.ATTACK_DAMAGE).removeModifier(KingdomsAtWar.id("hero_level_damage"));
            HeroLevel.apply(player);
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - (damage + 12.0 + mightNow)) < 1.0e-6,
                    "Stärke nach dem Wiedereinstieg");
            // neu verteilen: erst ohne, dann mit Geld
            int cost = HeroLevel.resetCost(HeroLevel.of(player));
            helper.assertValueEqual(cost, HeroLevel.of(player).spent() * HeroLevel.RESET_PER_POINT, "Preis des Neuverteilens");
            helper.assertTrue(!HeroLevel.reset(player), "Neu verteilen ohne Geld");
            player.getInventory().add(new ItemStack(ModItems.GOLD_COIN.get(), 9));
            int before = io.github.sirschrolli.kingdomsatwar.economy.Coins.total(player);
            helper.assertTrue(HeroLevel.reset(player), "Neu verteilen mit Geld");
            helper.assertValueEqual(io.github.sirschrolli.kingdomsatwar.economy.Coins.total(player), before - cost, "Münzen nach dem Neuverteilen");
            HeroLevel.Hero hero = HeroLevel.of(player);
            helper.assertTrue(hero.spent() == 0 && hero.unspent() == HeroLevel.pointsFor(hero.level()), "nach dem Neuverteilen sind alle Punkte frei");
            helper.assertTrue(hero.spent(HeroLevel.Pot.CRAFT) == HeroLevel.Talent.of(HeroLevel.Pot.CRAFT).size(),
                    "das Neuverteilen der Kampftalente nimmt auch das Handwerk zurück");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - (damage + mightNow)) < 1.0e-6,
                    "Stärke nach dem Neuverteilen (die Heldenkraft bleibt)");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MAX_HEALTH) - (health + HeroLevel.levelHealth(hero.level()))) < 1.0e-6,
                    "Leben nach dem Neuverteilen (die Heldenkraft bleibt)");
            helper.assertValueEqual(player.totalExperience, vanilla, "die Minecraft-Erfahrung darf sich nicht ändern");
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            helper.succeed();
        } finally {
            level(helper).getServer().getPlayerList().remove(player);
        }
    }

    /**
     * Woher Heldenerfahrung kommt: ein besiegter Zombie (die Hälfte seiner Lebenspunkte), ein Viertel davon, wenn ein
     * eigener Soldat siegt, nichts für Tiere; Erze nach ihrem Wert (Diamant viel, Kohle wenig, Stein gar nicht);
     * Fortschritte nach ihrer Art; Biome werden zu ihrem Namen.
     */
    private static void sources(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            // die Fortschritte, die der erste Sieg bringt, hat er schon (die gäben selbst Heldenerfahrung)
            var advancements = level.getServer().getAdvancements();
            for (String id : List.of("adventure/root", "adventure/kill_a_mob")) {
                var holder = advancements.get(net.minecraft.resources.Identifier.withDefaultNamespace(id));
                if (holder != null) {
                    holder.value().criteria().keySet().forEach(criterion -> player.getAdvancements().award(holder, criterion));
                }
            }
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            int vanilla = player.totalExperience;
            var zombie = helper.spawn(ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 6));
            int expected = HeroLevel.killExperience(zombie);
            zombie.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
            helper.assertValueEqual(HeroLevel.of(player).experience(), expected, "Heldenerfahrung für den Zombie");
            helper.assertValueEqual(player.totalExperience, vanilla, "die Minecraft-Erfahrung darf sich nicht ändern");
            // ein eigener Soldat siegt: ein Viertel
            var soldier = helper.spawn(ModEntities.SOLDIERS.get(io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType.SWORDSMAN).get(),
                    new BlockPos(2, 1, 2));
            soldier.setOwner(player);
            var second = helper.spawn(ModEntities.ZOMBIE.get(), new BlockPos(6, 1, 6));
            second.hurtServer(level, level.damageSources().mobAttack(soldier), 1000.0f);
            helper.assertValueEqual(HeroLevel.of(player).experience(), expected + Math.round(expected * HeroLevel.FOLLOWER_SHARE),
                    "Anteil am Sieg des Soldaten");
            // Tiere geben nichts
            int before = HeroLevel.of(player).experience();
            var cow = helper.spawn(net.minecraft.world.entity.EntityTypes.COW, new BlockPos(6, 1, 2));
            cow.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
            helper.assertValueEqual(HeroLevel.of(player).experience(), before, "Heldenerfahrung für eine Kuh");
            // Erze
            helper.assertTrue(HeroLevel.oreExperience(net.minecraft.world.level.block.Blocks.DIAMOND_ORE.defaultBlockState())
                    > HeroLevel.oreExperience(net.minecraft.world.level.block.Blocks.IRON_ORE.defaultBlockState()), "Diamant lohnt nicht mehr als Eisen");
            helper.assertTrue(HeroLevel.oreExperience(net.minecraft.world.level.block.Blocks.IRON_ORE.defaultBlockState())
                    > HeroLevel.oreExperience(net.minecraft.world.level.block.Blocks.COAL_ORE.defaultBlockState()), "Eisen lohnt nicht mehr als Kohle");
            helper.assertValueEqual(HeroLevel.oreExperience(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()), 0, "Stein gibt etwas");
            helper.assertTrue(HeroLevel.oreExperience(ModBlocks.GEMSTONE_ORE.get().defaultBlockState()) >= 5, "Edelsteinerz gibt zu wenig");
            // Fortschritte: nur noch die eigenen (die von Minecraft sind fort), eine Herausforderung lohnt mehr als eine Aufgabe
            helper.assertTrue(advancements.get(net.minecraft.resources.Identifier.withDefaultNamespace("story/mine_stone")) == null
                    && advancements.get(net.minecraft.resources.Identifier.withDefaultNamespace("adventure/kill_all_mobs")) == null,
                    "Fortschritte von Minecraft sind noch da");
            var task = advancements.get(io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("kingdoms/coin"));
            var challenge = advancements.get(io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("bosses/world_eater"));
            helper.assertTrue(task != null && challenge != null, "eigene Fortschritte fehlen");
            helper.assertTrue(HeroLevel.advancementExperience(challenge.value().display().orElseThrow())
                    > HeroLevel.advancementExperience(task.value().display().orElseThrow()), "Herausforderung lohnt nicht mehr als Aufgabe");
            helper.succeed();
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
    }

    /**
     * Alte Spielstände: Wer nach den neuen Stufen weniger Punkte hat, als er verteilt hat, bekommt alle zurück (kostenlos);
     * wer genug hat, behält seine Verteilung.
     */
    private static void settle(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            // mehr verteilte Punkte, als die Stufe hergibt: Stufe 30 hat nur dreizehn Punkte (elf Kraftstufen, zwei vom Recken)
            int xp = HeroLevel.total(30) + 100;
            helper.assertValueEqual(HeroLevel.pointsFor(30), 13, "Talentpunkte auf Stufe 30");
            HeroLevel.set(player, new HeroLevel.Hero(xp, List.of(5, 5, 4, 0, 0, 0), 4));
            helper.assertValueEqual(HeroLevel.of(player).level(), 30, "Stufe mit " + xp + " Heldenerfahrung");
            helper.assertTrue(HeroLevel.settle(player), "zu viele verteilte Punkte werden nicht zurückgegeben");
            HeroLevel.Hero hero = HeroLevel.of(player);
            helper.assertTrue(hero.spent() == 0 && hero.experience() == xp && hero.discoveries() == 4 && hero.unspent() == 13,
                    "nach dem Zurückgeben: " + hero);
            HeroLevel.set(player, new HeroLevel.Hero(xp, List.of(5, 5, 3, 0, 0, 0), 4));
            helper.assertTrue(!HeroLevel.settle(player) && HeroLevel.of(player).spent() == 13, "passende Verteilung wurde angetastet");
            // seit 3.6.2: Punkte in einem Knoten, der gar nicht offen ist (Zähigkeit ohne zehn Punkte Lebenskraft), kommen auch zurück
            HeroLevel.set(player, HeroLevel.Hero.withTalents(xp, List.of(0, 2, 0, 3, 0, 0), 4));
            helper.assertTrue(!HeroLevel.of(player).valid(HeroLevel.Pot.COMBAT), "Zähigkeit ohne Lebenskraft gilt als richtig verteilt");
            helper.assertTrue(HeroLevel.settle(player) && HeroLevel.of(player).spent() == 0, "Punkte in einem verschlossenen Knoten bleiben");
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            helper.succeed();
        } finally {
            level(helper).getServer().getPlayerList().remove(player);
        }
    }

    /**
     * Streicheln, die Belohnung der Legende: unter Stufe 100 geht es nicht; als Legende streichelt man das Wesen vor sich,
     * nicht zweimal im selben Augenblick und nicht aus der Ferne. Ein eigenes, verletztes Tier bekommt ein halbes Herz
     * zurück – aber nicht bei jedem Streicheln.
     */
    private static void pat(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(1, 1, 1));
        net.minecraft.world.entity.animal.wolf.Wolf[] wolf = {null};
        net.minecraft.world.entity.animal.cow.Cow[] far = {null};
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.snapTo(floor.getX() + 0.5, floor.getY(), floor.getZ() + 0.5, 0.0f, 0.0f);
            wolf[0] = net.minecraft.world.entity.EntityTypes.WOLF.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            wolf[0].snapTo(floor.getX() + 0.5, floor.getY(), floor.getZ() + 2.5, 0.0f, 0.0f);
            wolf[0].setNoAi(true);
            level.addFreshEntity(wolf[0]);
            far[0] = net.minecraft.world.entity.EntityTypes.COW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            far[0].snapTo(floor.getX() + 0.5, floor.getY(), floor.getZ() + 12.5, 0.0f, 0.0f);
            far[0].setNoAi(true);
            level.addFreshEntity(far[0]);
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(99), List.of(), 0));
            HeroPatCheck.locked(helper, player, wolf[0]);
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(100), List.of(), 0));
            helper.assertValueEqual(HeroLevel.of(player).rank(), HeroLevel.Rank.LEGEND, "Rang auf Stufe 100");
            io.github.sirschrolli.kingdomsatwar.hero.HeroPat.forget(player);
            helper.assertValueEqual(io.github.sirschrolli.kingdomsatwar.hero.HeroPat.pat(player, wolf[0]),
                    io.github.sirschrolli.kingdomsatwar.hero.HeroPat.Result.PATTED, "Streicheln als Legende");
            helper.assertValueEqual(io.github.sirschrolli.kingdomsatwar.hero.HeroPat.pat(player, wolf[0]),
                    io.github.sirschrolli.kingdomsatwar.hero.HeroPat.Result.WAIT, "gleich noch einmal");
            io.github.sirschrolli.kingdomsatwar.hero.HeroPat.forget(player);
            helper.assertValueEqual(io.github.sirschrolli.kingdomsatwar.hero.HeroPat.pat(player, far[0]),
                    io.github.sirschrolli.kingdomsatwar.hero.HeroPat.Result.TOO_FAR, "Streicheln aus zwölf Blöcken");
            // ein eigener, verletzter Wolf: ein halbes Herz zurück, beim nächsten Streicheln gleich danach nicht noch eins
            wolf[0].tame(player);
            wolf[0].setHealth(wolf[0].getMaxHealth() - 6.0f);
            float before = wolf[0].getHealth();
            io.github.sirschrolli.kingdomsatwar.hero.HeroPat.forget(player);
            io.github.sirschrolli.kingdomsatwar.hero.HeroPat.pat(player, wolf[0]);
            helper.assertTrue(Math.abs(wolf[0].getHealth() - (before + io.github.sirschrolli.kingdomsatwar.hero.HeroPat.HEAL)) < 1.0e-4f,
                    "der eigene Wolf bekommt kein halbes Herz: " + before + " → " + wolf[0].getHealth());
            io.github.sirschrolli.kingdomsatwar.hero.HeroPat.forget(player);
            io.github.sirschrolli.kingdomsatwar.hero.HeroPat.pat(player, wolf[0]);
            helper.assertTrue(Math.abs(wolf[0].getHealth() - (before + io.github.sirschrolli.kingdomsatwar.hero.HeroPat.HEAL)) < 1.0e-4f,
                    "Leben bei jedem Streicheln");
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            helper.succeed();
        } finally {
            if (wolf[0] != null) {
                wolf[0].discard();
            }
            if (far[0] != null) {
                far[0].discard();
            }
            level.getServer().getPlayerList().remove(player);
        }
    }

    /**
     * Mit Cheats: {@code /kaw hero level} springt auf eine Heldenstufe, {@code xp add} gibt Heldenerfahrung dazu,
     * {@code xp set} setzt sie, {@code reset} fängt von vorn an; die Erfahrung von Minecraft bleibt dabei, wie sie ist.
     */
    private static void command(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            int vanilla = player.totalExperience;
            // Der Testspieler gibt die Befehle selbst (mit Cheat-Rechten) – im großen Testlauf heißen viele Testspieler gleich.
            var source = player.createCommandSourceStack()
                    .withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.GAMEMASTER)
                    .withSuppressedOutput();
            run(helper, source, "kaw hero level 40");
            helper.assertValueEqual(HeroLevel.of(player).level(), 40, "Heldenstufe nach /kaw hero level 40");
            helper.assertValueEqual(HeroLevel.of(player).rank(), HeroLevel.Rank.KNIGHT, "Rang nach /kaw hero level 40");
            run(helper, source, "kaw hero xp add 1000");
            helper.assertValueEqual(HeroLevel.of(player).experience(), HeroLevel.total(40) + 1000, "Heldenerfahrung nach xp add");
            run(helper, source, "kaw hero xp set " + HeroLevel.total(100));
            helper.assertValueEqual(HeroLevel.of(player).level(), 100, "Heldenstufe nach xp set");
            run(helper, source, "kaw hero reset");
            helper.assertValueEqual(HeroLevel.of(player).experience(), 0, "Heldenerfahrung nach reset");
            helper.assertValueEqual(player.totalExperience, vanilla, "die Minecraft-Erfahrung darf sich nicht ändern");
            helper.succeed();
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
    }

    /**
     * Führt einen Befehl sofort aus und meldet, warum er scheiterte. (Über {@code performPrefixedCommand} liefe er im großen
     * Testlauf womöglich erst später – wenn gerade schon ein Befehl läuft, reiht das Spiel neue nur ein – und Fehler gingen
     * stumm verloren.)
     */
    private static void run(GameTestHelper helper, net.minecraft.commands.CommandSourceStack source, String command) {
        int result;
        try {
            result = source.getServer().getCommands().getDispatcher().execute(command, source);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw helper.assertionException(net.minecraft.network.chat.Component.literal("/" + command + ": " + e.getMessage()));
        } catch (RuntimeException e) {
            throw helper.assertionException(net.minecraft.network.chat.Component.literal("/" + command + ": " + e));
        }
        helper.assertTrue(result > 0, "/" + command + " traf keinen Spieler");
    }

    /** Unter Stufe 100: Streicheln geht nicht. */
    private static final class HeroPatCheck {
        static void locked(GameTestHelper helper, ServerPlayer player, net.minecraft.world.entity.Entity target) {
            io.github.sirschrolli.kingdomsatwar.hero.HeroPat.forget(player);
            helper.assertValueEqual(io.github.sirschrolli.kingdomsatwar.hero.HeroPat.pat(player, target),
                    io.github.sirschrolli.kingdomsatwar.hero.HeroPat.Result.LOCKED, "Streicheln unter Stufe 100");
        }
    }

    private static ServerLevel level(GameTestHelper helper) {
        return helper.getLevel();
    }

    // --- Hilfen ---

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 0.01f;
    }

    /** Leert die Säule über dem Boden der Arena (Boden, Kristallplatz und alles darüber bis unters Dach der Arena). */
    private static void clear(GameTestHelper helper, BlockPos column) {
        for (int y = 1; y <= 5; y++) {
            helper.setBlock(column.above(y), Blocks.AIR);
        }
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(column)).inflate(3, 6, 3)).forEach(ItemEntity::discard);
    }

    private static boolean place(GameTestHelper helper, CrystalFormationFeature feature, BlockPos origin, long seed) {
        ServerLevel level = helper.getLevel();
        return feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), helper.absolutePos(origin));
    }

    /** Wie viele dieser Dinge um die Stelle herum liegen (sie werden dabei weggeräumt). */
    private static int takeDrops(GameTestHelper helper, BlockPos local, Item item) {
        int count = 0;
        for (ItemEntity drop : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(local)).inflate(2))) {
            if (drop.getItem().is(item)) {
                count += drop.getItem().getCount();
            }
            drop.discard();
        }
        return count;
    }

    private static LootTable table(ServerLevel level, EntityType<?> type) {
        ResourceKey<LootTable> key = type.getDefaultLootTable().orElseThrow();
        return level.getServer().reloadableRegistries().getLootTable(key);
    }

    /** Herz- und Manakristalle in so vielen Würfen. */
    private static int[] count(LootTable table, LootParams params, int rolls) {
        int[] found = new int[2];
        for (int i = 0; i < rolls; i++) {
            for (ItemStack stack : table.getRandomItems(params)) {
                if (stack.is(ModItems.HEART_CRYSTAL.get())) {
                    found[0] += stack.getCount();
                } else if (stack.is(ModItems.MANA_CRYSTAL.get())) {
                    found[1] += stack.getCount();
                }
            }
        }
        return found;
    }

    /**
     * Heldenkraft und Meisterschaft (seit 0.77): Auf Stufe 375 (bis 1.9: Stufe 150) hat der Held von selbst 14 Herzen, knapp
     * sechs Schaden, 298 Mana und 5 Rüstungshärte mehr; in der Meisterschaft gibt die Gewandtheit weniger, die Zähigkeit dazu
     * Härte.
     */
    private static void might(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
            Crystals.set(player, Crystals.Count.NONE);
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            double damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            double toughness = player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
            double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
            float mana = Mana.maxFor(player);
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(375), List.of(), 0));
            helper.assertValueEqual(HeroLevel.of(player).level(), 375, "Stufe");
            helper.assertTrue(near(player.getMaxHealth(), 20.0f + 28.0f), "Heldenkraft: 14 Herzen mehr auf Stufe 375: " + player.getMaxHealth());
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_DAMAGE) - (damage + HeroLevel.levelDamage(375))) < 1.0e-6
                    && HeroLevel.levelDamage(375) > 5.9 && HeroLevel.levelDamage(375) < 6.0, "Heldenkraft: Schaden");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS) - (toughness + 5.0)) < 1.0e-6, "Heldenkraft: Härte");
            helper.assertTrue(Math.abs(Mana.maxFor(player) - (mana + 298.0f)) < 1.0e-3f, "Heldenkraft: Mana " + Mana.maxFor(player));
            helper.assertTrue(Math.abs(HeroLevel.manaRegenFactor(player) - (1.0f + HeroLevel.levelRegen(375))) < 1.0e-4f, "Heldenkraft: Erholung");
            // Meisterschaft: Gewandtheit 30 Punkte = 25 % + 10 · 0,5 %; Zähigkeit 30 Punkte = 12 Rüstung und 2,5 Härte
            HeroLevel.set(player, HeroLevel.Hero.withTalents(HeroLevel.total(375), List.of(0, 0, 30, 30, 0, 0), 0));
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * 1.30) < 1.0e-6,
                    "Gewandtheit in der Meisterschaft: " + player.getAttributeValue(Attributes.MOVEMENT_SPEED) / speed);
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS) - (toughness + 5.0 + 2.5)) < 1.0e-6,
                    "Zähigkeit in der Meisterschaft: Härte");
            helper.assertTrue(Math.abs(HeroLevel.Talent.TOUGHNESS.value(30) - 12.0) < 1.0e-9, "Zähigkeit: Rüstung");
            helper.assertValueEqual(HeroLevel.of(player).points(HeroLevel.Talent.AGILITY), 30, "Punkte über zwanzig bleiben");
            // ein Aufstieg bringt die Heldenkraft sofort (und füllt das neue Herz)
            int heart = HeroLevel.nextHeartLevel(400);
            helper.assertValueEqual(heart, 403, "das sechzehnte Herz");
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(heart) - 10, List.of(), 0));
            player.setHealth(player.getMaxHealth());
            float before = player.getMaxHealth();
            HeroLevel.award(player, 20);
            helper.assertValueEqual(HeroLevel.of(player).level(), heart, "Aufstieg auf " + heart);
            helper.assertTrue(near(player.getMaxHealth(), before + 2.0f) && near(player.getHealth(), player.getMaxHealth()),
                    "Stufe " + heart + " bringt ein Herz (gleich gefüllt): " + before + " → " + player.getMaxHealth() + ", " + player.getHealth());
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            helper.succeed();
        } finally {
            level(helper).getServer().getPlayerList().remove(player);
        }
    }

    /**
     * Das Licht der Unsterblichkeit: Auf Stufe 199 hilft es nicht; als Unsterblicher (200) übersteht man einen tödlichen
     * Treffer einmal (halbe Herzen, Regeneration), danach ruht es – der nächste tödliche Treffer tötet. Ein echtes Totem
     * wirkt zuerst (das Licht bleibt bereit).
     */
    /**
     * Ruhm (seit 1.12): Die Heldenstufe steht vor dem Namen – über dem Kopf, im Chat und in der Spielerliste – in der Farbe
     * des Rangs; nach einem Aufstieg die neue Stufe. Der Name selbst (für Rat und Einladungen) bleibt, wie er ist.
     */
    private static void fame(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-hero-fame", new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        try {
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(47), List.of(), 0));
            helper.assertValueEqual(io.github.sirschrolli.kingdomsatwar.hero.HeroFame.level(player), 47, "Ruhm nach dem Setzen");
            String shown = player.getDisplayName().getString();
            helper.assertTrue(shown.equals("[47] test-hero-fame"), "Name über dem Kopf: " + shown);
            helper.assertValueEqual(player.getName().getString(), "test-hero-fame", "Der Name selbst");
            net.minecraft.network.chat.Component tab = player.getTabListDisplayName();
            helper.assertTrue(tab != null && tab.getString().equals("[47] test-hero-fame"), "Spielerliste: " + (tab == null ? "–" : tab.getString()));
            // die Zahl in der Farbe des Rangs (Ritter)
            int[] color = {-1};
            player.getDisplayName().visit((style, text) -> {
                if (text.contains("47") && style.getColor() != null) {
                    color[0] = style.getColor().getValue();
                }
                return java.util.Optional.empty();
            }, net.minecraft.network.chat.Style.EMPTY);
            helper.assertValueEqual(color[0], HeroLevel.Rank.KNIGHT.color() & 0xFFFFFF, "Farbe der Stufe");
            // ein Aufstieg: die neue Stufe steht sofort vor dem Namen
            HeroLevel.award(player, HeroLevel.total(61) - HeroLevel.of(player).experience());
            helper.assertTrue(player.getDisplayName().getString().equals("[61] test-hero-fame"), "Nach dem Aufstieg: " + player.getDisplayName().getString());
            helper.succeed();
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
    }

    private static void immortal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Stufe 199: kein Licht
        ServerPlayer mortal = MageGameTests.survivalPlayer(helper, "test-hero-mortal", new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        try {
            vulnerable(mortal);
            HeroLevel.set(mortal, new HeroLevel.Hero(HeroLevel.total(199), List.of(), 0));
            mortal.setHealth(mortal.getMaxHealth());
            mortal.hurtServer(level, level.damageSources().generic(), 10_000.0f);
            helper.assertTrue(mortal.isDeadOrDying(), "Auf Stufe 199 sollte das Licht nicht helfen");
        } finally {
            level.getServer().getPlayerList().remove(mortal);
        }
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-hero-immortal", new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        try {
            vulnerable(player);
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(200), List.of(), 0));
            helper.assertValueEqual(HeroLevel.of(player).rank(), HeroLevel.Rank.IMMORTAL, "Rang auf Stufe 200");
            player.setHealth(player.getMaxHealth());
            // zuerst hilft ein Totem in der Hand
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING));
            player.hurtServer(level, level.damageSources().generic(), 10_000.0f);
            helper.assertTrue(player.isAlive() && !player.isDeadOrDying() && player.getOffhandItem().isEmpty(),
                    "Das Totem wirkt nicht zuerst: " + player.getHealth() + ", " + player.getOffhandItem());
            helper.assertTrue(HeroLevel.immortalCooldown(player) == 0L, "Nach dem Totem sollte das Licht noch bereit sein");
            // dann das Licht
            player.setHealth(player.getMaxHealth());
            player.damageCooldownTime = 0;
            player.hurtServer(level, level.damageSources().generic(), 10_000.0f);
            helper.assertTrue(player.isAlive() && player.getHealth() >= player.getMaxHealth() * 0.5f - 0.01f,
                    "Das Licht bewahrt nicht vor dem Tod: " + player.getHealth());
            helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION), "Keine Regeneration nach dem Licht");
            helper.assertTrue(HeroLevel.immortalCooldown(player) > 0L, "Das Licht ruht nicht: zuletzt "
                    + player.getData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.HERO_IMMORTAL) + ", jetzt " + level.getGameTime()
                    + ", Leben " + player.getHealth() + "/" + player.getMaxHealth() + ", Wirkungen " + player.getActiveEffects());
            // es ruht: der nächste tödliche Treffer tötet
            player.damageCooldownTime = 0;
            player.removeAllEffects();
            player.setAbsorptionAmount(0.0f);
            player.hurtServer(level, level.damageSources().generic(), 10_000.0f);
            helper.assertTrue(player.isDeadOrDying(), "Ein zweites Mal sollte das Licht nicht gleich helfen");
            helper.succeed();
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
    }

    /** Ein Testspieler, der Schaden nimmt (im Spiel angekommen, nicht unverwundbar, keine Kreativkräfte). */
    private static void vulnerable(ServerPlayer player) {
        player.connection.markClientLoaded();
        player.getAbilities().invulnerable = false;
        player.getAbilities().instabuild = false;
        player.damageCooldownTime = 0;
        player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.HERO_IMMORTAL, -1L);
    }
}
