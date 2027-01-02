package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.army.Recruitment;
import io.github.sirschrolli.kingdomsatwar.block.BattlementBlock;
import io.github.sirschrolli.kingdomsatwar.block.ElementalDragonEggBlock;
import io.github.sirschrolli.kingdomsatwar.block.FeastBlock;
import io.github.sirschrolli.kingdomsatwar.block.SeatBlock;
import io.github.sirschrolli.kingdomsatwar.block.TableBlock;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.item.DragonScaleArmorItem;
import io.github.sirschrolli.kingdomsatwar.magic.AetheritStaffItem;
import io.github.sirschrolli.kingdomsatwar.magic.KnownSpells;
import io.github.sirschrolli.kingdomsatwar.magic.Spell;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.worldgen.ModWorldgen;
import java.util.EnumSet;
import java.util.List;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Automatische Tests, die auf GitHub bei jedem Build in einem echten Minecraft-Server laufen
 * ({@code gradlew runGameTestServer}). Sie prüfen, ob Blöcke, Loot-Tables, Rezepte und
 * Weltgenerierung korrekt geladen werden.
 */
public final class ModGameTests {
    public static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, KingdomsAtWar.MODID);

    private static final Identifier PLATFORM = KingdomsAtWar.id("test_platform");
    /** Größere Fläche (9x6x9) für Lebewesen; offen zum Himmel. */
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final BlockPos TEST_POS = new BlockPos(2, 1, 2);

    /**
     * Für Tests, die weit draußen Chunks laden (Schießplätze, Felder): Der Testserver tickt so schnell er kann, das Laden
     * der Chunks und ihrer Wesen läuft aber in anderen Threads. Solange {@code loaded} noch nicht stimmt, wartet dieser
     * Tick darum ein paar Millisekunden, damit das Laden hinterherkommt (sonst ist die Zeit des Tests in zwei Sekunden um).
     */
    /**
     * Wartet Takt für Takt, bis {@code done} stimmt (höchstens {@code maxTicks}), dann {@code then}; sonst scheitert der Test mit
     * {@code message}. Für Prüfungen, die an den Takten eines Wesens hängen: In der vollen Testreihe ticken die Wesen nicht
     * immer im Gleichschritt mit dem Test.
     */
    static void await(GameTestHelper helper, java.util.function.BooleanSupplier done, int maxTicks,
            java.util.function.Supplier<String> message, Runnable then) {
        if (done.getAsBoolean()) {
            then.run();
        } else if (maxTicks <= 0) {
            helper.fail(message.get());
        } else {
            helper.runAfterDelay(1, () -> await(helper, done, maxTicks - 1, message, then));
        }
    }

    private static @org.jspecify.annotations.Nullable BlockPos anchor;

    /**
     * Der feste Punkt, von dem aus Tests ihre Felder weit draußen abstecken (die Felder einer Klasse unterscheiden sich durch ihre Nummer). Bis
     * 1.0 Beta 17.2 ging jeder Test von seiner eigenen Stelle aus: Lagen zwei Tests ungünstig zueinander, überdeckten sich ihre Felder, und wer
     * zuerst fertig war, gab die Chunks des anderen frei – ein Drache blieb dann mitten im Angriff in der Luft stehen.
     */
    static BlockPos anchor(GameTestHelper helper) {
        BlockPos known = anchor;
        if (known == null) {
            known = helper.absolutePos(BlockPos.ZERO);
            anchor = known;
        }
        return known;
    }

    /**
     * Der eigene Bereich eines Tests (sein Bauwerk, nach oben um {@code up} Blöcke verlängert) – für Aufräumen und Suchen. Die
     * Tests stehen dicht an dicht: Wer über sein Bauwerk hinaus aufräumt, nimmt den Nachbartests ihre Ritter und Bosse weg.
     */
    static AABB ownArea(GameTestHelper helper, double up) {
        return helper.getBounds().expandTowards(0.0, up, 0.0);
    }

    static boolean awaitLoading(boolean loaded) {
        if (!loaded) {
            try {
                Thread.sleep(15L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return loaded;
    }

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLACE_BLOCKS =
            TEST_FUNCTIONS.register("place_blocks", () -> ModGameTests::placeBlocks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOOT_TABLES =
            TEST_FUNCTIONS.register("loot_tables", () -> ModGameTests::lootTables);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORE_DROPS =
            TEST_FUNCTIONS.register("ore_drops", () -> ModGameTests::oreDrops);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CROP_HARVEST =
            TEST_FUNCTIONS.register("crop_harvest", () -> ModGameTests::cropHarvest);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RECIPES =
            TEST_FUNCTIONS.register("recipes", () -> ModGameTests::recipes);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRAFTING =
            TEST_FUNCTIONS.register("crafting", () -> ModGameTests::crafting);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NATURAL_CHAINS =
            TEST_FUNCTIONS.register("natural_chains", () -> ModGameTests::naturalChains);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WORLDGEN =
            TEST_FUNCTIONS.register("worldgen", () -> ModGameTests::worldgen);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ORE_VEINS =
            TEST_FUNCTIONS.register("ore_veins", () -> ModGameTests::oreVeins);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FLOWER_PATCHES =
            TEST_FUNCTIONS.register("flower_patches", () -> ModGameTests::flowerPatches);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FLOWER_POTS =
            TEST_FUNCTIONS.register("flower_pots", () -> ModGameTests::flowerPots);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WOOD_BURNS =
            TEST_FUNCTIONS.register("wood_burns", () -> ModGameTests::woodBurns);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRAGON_EGG_INCUBATION =
            TEST_FUNCTIONS.register("dragon_egg_incubation", () -> ModGameTests::dragonEggIncubation);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRAGON_EGG_HATCHES =
            TEST_FUNCTIONS.register("dragon_egg_hatches", () -> ModGameTests::dragonEggHatches);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRAGON_HATCHLING_FRIENDLY =
            TEST_FUNCTIONS.register("dragon_hatchling_friendly", () -> ModGameTests::dragonHatchlingFriendly);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRAGON_GROWTH =
            TEST_FUNCTIONS.register("dragon_growth", () -> ModGameTests::dragonGrowth);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRAGON_FEEDING =
            TEST_FUNCTIONS.register("dragon_feeding", () -> ModGameTests::dragonFeeding);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRAGON_BREATH =
            TEST_FUNCTIONS.register("dragon_breath", () -> ModGameTests::dragonBreath);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SOLDIER_RECRUIT =
            TEST_FUNCTIONS.register("soldier_recruit", () -> ModGameTests::soldierRecruit);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SOLDIER_FIGHTS =
            TEST_FUNCTIONS.register("soldier_fights", () -> ModGameTests::soldierFights);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SOLDIER_ALLIES =
            TEST_FUNCTIONS.register("soldier_allies", () -> ModGameTests::soldierAllies);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SOLDIER_HOLDS_POST =
            TEST_FUNCTIONS.register("soldier_holds_post", () -> ModGameTests::soldierHoldsPost);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BANDIT_LOOT =
            TEST_FUNCTIONS.register("bandit_loot", () -> ModGameTests::banditLoot);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KONTERIT_ARMOR =
            TEST_FUNCTIONS.register("konterit_armor", () -> ModGameTests::konteritArmor);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCALE_ARMOR_SET =
            TEST_FUNCTIONS.register("scale_armor_set", () -> ModGameTests::scaleArmorSet);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRACONIUM_IGNITES =
            TEST_FUNCTIONS.register("draconium_ignites", () -> ModGameTests::draconiumIgnites);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRAGON_ARMOR =
            TEST_FUNCTIONS.register("dragon_armor", () -> ModGameTests::dragonArmor);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLIDER_AND_CROWN =
            TEST_FUNCTIONS.register("glider_and_crown", () -> ModGameTests::gliderAndCrown);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CREATURES_SPAWN =
            TEST_FUNCTIONS.register("creatures_spawn", () -> ModGameTests::creaturesSpawn);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOAR_RETALIATES =
            TEST_FUNCTIONS.register("boar_retaliates", () -> ModGameTests::boarRetaliates);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LINDWORM_HUNTS =
            TEST_FUNCTIONS.register("lindworm_hunts", () -> ModGameTests::lindwormHunts);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TROLL_FIGHTS_SOLDIERS =
            TEST_FUNCTIONS.register("troll_fights_soldiers", () -> ModGameTests::trollFightsSoldiers);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FURNITURE_SEATS =
            TEST_FUNCTIONS.register("furniture_seats", () -> ModGameTests::furnitureSeats);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DECOR_BLOCKS =
            TEST_FUNCTIONS.register("decor_blocks", () -> ModGameTests::decorBlocks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRINKS_AND_FEAST =
            TEST_FUNCTIONS.register("drinks_and_feast", () -> ModGameTests::drinksAndFeast);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STAFF_SPELLS =
            TEST_FUNCTIONS.register("staff_spells", () -> ModGameTests::staffSpells);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STRUCTURES_GENERATE =
            TEST_FUNCTIONS.register("structures_generate", () -> ModGameTests::structuresGenerate);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRAGON_BOSS_LIFECYCLE =
            TEST_FUNCTIONS.register("dragon_boss_lifecycle", () -> ModGameTests::dragonBossLifecycle);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRAGON_BOSS_RAGE =
            TEST_FUNCTIONS.register("dragon_boss_rage", () -> ModGameTests::dragonBossRage);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRAGON_COMPASS =
            TEST_FUNCTIONS.register("dragon_compass", () -> ModGameTests::dragonCompass);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL_CIRCLE =
            TEST_FUNCTIONS.register("seal_circle", () -> ModGameTests::sealCircle);

    static {
        ShadowGameTests.init();   // meldet die Tests der Schattenwelt an
        VoidGameTests.init();     // meldet die Tests der Leere an
        SpawnBalanceGameTests.init();   // seit 1.0 Beta 3: wie oft Wesen von selbst erscheinen
        SeaGameTests.init();      // meldet die Tests des Meeres an
        ReefGameTests.init();     // Meeresgrund, Versunkenes Atoll, Karkinos
        KrakenGameTests.init();   // seit 0.91: der Kraken und sein Schlund im Urmeer
        UnderwaterGameTests.init();   // seit 0.92: Meereshölzer, Meeresbäume und die Landschaften unter Wasser
        MerfolkGameTests.init();      // seit 0.93: das Meervolk und die Meeresdörfer
        FaeGameTests.init();      // das Feenreich, der Mondhain, Noctua
        UrmeerGameTests.init();   // seit 0.89: das Urmeer und die Gezeitentore
        ForgeGameTests.init();    // Malleus, der Glutschmied, und der Glutspeer
        StarGameTests.init();     // Asteria, die Sternenreiterin, Sternenlanze und Sternenschwingen
        MystikGameTests.init();   // MissMystik, die Feen-Zauberkünstlerin, Kartendeck, Zylinder, Zauberbühne
        KeeperGameTests.init();   // seit 0.96: der Steinhüter, der alte Mondsteinbruch, Mondstein, Mondsteinrüstung, Hüterhammer
        SeaWitchGameTests.init(); // seit 0.97: die Meerhexe, die Hexengrotte, der Hexenstab
        SoulShepherdGameTests.init(); // seit 0.98: der Seelenhirte, der Seelenpferch, der Hirtenstab
        StarWeaverGameTests.init(); // seit 0.99: Himmelseisen, die Rüstung der Sternwandler, das Sternennetz, die Sternenweberin
        ClockTowerGameTests.init(); // seit 1.1: Chronit, die Rüstung der Zeitwächter, der Uhrturm, der Stundenwächter
        FlameGameTests.init(); // seit 1.1.6: Feueropal und die Rüstung der Glutwandler
        IgnaraGameTests.init(); // seit 1.2: Ignara, die Flammenpriesterin, ihr Altar, die Flammenpeitsche, das Flammenheiligtum
        PhasmorGameTests.init(); // seit 1.5: Phasmor, der Leerwandlerkönig, sein Thron, die Phasenklinge, das Phasenheiligtum
        HardnessGameTests.init(); // seit 1.3: das Härte-Paket
        PhaseGameTests.init(); // seit 1.4: Phasit und die Rüstung der Leerwandler
        EchoGameTests.init(); // seit 1.6: Hallkristall und die Rüstung der Lauscher
        SordinGameTests.init(); // seit 1.7: Sordin, der Kantor der Stille, sein Orgelpult und die Stimmgabel
        RobberKnightGameTests.init(); // seit 1.8: Kuno von Rabenfels, der Raubritter, sein Rabenbanner und der Morgenstern
        VentorGameTests.init(); // seit 1.9: Ventor, der Gladiator der Winde, das Arenasiegel, Sturmdreizack und Wurfnetz
        QuetzaraGameTests.init(); // seit 1.10: Quetzara, die Gefiederte Schlange, der Schlangenaltar und der Schlangenzahn
        HeroCraftGameTests.init(); // seit 1.11: Handwerkspunkte, Bergbau, Holzfällen, Ackerbau, Bogenschießen, Fähigkeiten, Titel
        WaystoneGameTests.init(); // seit 1.12: Wegkompass und Wegsteine
        AnniGameTests.init();     // Anni der Troll, Fehlerkern, Wiederherstellung als Anni 2.0, Bannhammer, Fehlerflügel
        BeastGameTests.init();    // die neuen Monster: Werwolf, Moorschlurfer, Glutwurm, Aschengeist
        VampireGameTests.init();    // der Vampir-Modus (2.0)
        GearGameTests.init();     // Waffen und Rüstungen aus Monsterteilen
        RealmGameTests.init();    // Monster der Schattenwelt und des Ends
        AbyssGameTests.init();    // der Abgrund
        HoardGameTests.init();    // der Schlund der Welten und der Weltenfresser
        BossArenaGameTests.init();    // die Kampfdimensionen der großen Bosse
        SchrolliGameTests.init();     // Schrolli der Schöpfer, Wahre Gestalt, Altar, Zepter, Schwingen, Gottbezwinger
        CreatorWonderGameTests.init(); // seine großen Künste und Tricks (seit 2.0)
        CreatorStarGameTests.init(); // das Sternenwesen, seine vierte Gestalt (seit 2.0)
        CreatorSpoilGameTests.init(); // seine Beute: Rüstung, Speer, Lichtklinge, Weltkugel (seit 2.0)
        AlmightyGameTests.init();     // seit 0.78: der Allmächtige, die drei Bühnen, die Ausrüstung, das bewahrte Hab und Gut
        UmbrerGameTests.init();   // und die der Umbrer
        EconomyGameTests.init();  // und die der Wirtschaft
        TownGameTests.init();     // und die der eigenen Siedlung
        TownLifeGameTests.init(); // seit 1.0 Beta 17: das Leben darin (Rat des Vogts, Ausbessern, Alarm, Zuzug, ältere Spielstände …)
        PerfGameTests.init();     // seit 1.0 Beta 16: Leistungsmessung (nur mit -Dkingdomsatwar.perf=true)
        SessionGameTests.init();  // seit 1.0 Beta 16: beim Wechsel der Welt bleibt nichts zurück
        StoryGameTests.init();    // seit 1.0 Beta 17: die Geschichte von vorn bis hinten, ihre Texte und das Intro
        SpacingGameTests.init();  // seit 1.0 Beta 17: Bauwerke halten Abstand voneinander
        GroupGameTests.init();    // seit 1.0 Beta 17: Gruppen, Aufhelfen, Kombo-Schläge, verliehene Truppen
        LobbyGameTests.init();    // seit 1.0 Beta 17: allein oder gemeinsam, der Warteraum
        AcousticsGameTests.init();   // seit 1.0 Beta 17: der Raumklang
        SoundscapeGameTests.init();   // seit 2.0: die Klanglandschaft
        SiteDumpGameTests.init(); // seit 1.0 Beta 17: Werkzeug, Bauwerke als Text zum Zeichnen
        BedrockStructures.init(); // Werkzeug: alle Bauwerke für die Bedrock-Fassung
        BedrockTown.init(); // Werkzeug: Baupläne, Angebote und Warenwerte für die Bedrock-Fassung
        MagicGameTests.init();    // und die der Magie
        MageGameTests.init();     // Erzmagier und ihre Türme
        OverworldGameTests.init(); // die eigenen Oberwelt-Biome
        VillageGameTests.init();   // die Dörfer und ihre Bewohner
        SiteGameTests.init();      // die eigenen Bauwerke statt der alten
        FarmGameTests.init();      // die eigenen Hof- und Weidetiere
        WildGameTests.init();      // die eigenen Wildtiere
        MonsterGameTests.init();   // die eigenen Monster
        CombatGameTests.init();    // seit 1.14: die Kampfstile der Monster
        FuryGameTests.init();      // seit 1.14: der Zorn der Bosse
        MiniBossGameTests.init();  // seit 1.15: die Mini-Bosse der Tiefe
        DeepLairGameTests.init();  // seit 1.15: die Hallen der Tiefe
        PirateGameTests.init();    // seit 3.1.3: die Piraten
        CastleGameTests.init();    // seit 3.2.0: die Burgbausteine
        GardenGameTests.init();    // seit 3.2.1: Gärten und Statuen
        LabyrinthGameTests.init(); // seit 3.2.1: das große Heckenlabyrinth und sein Bann
        MirrorGameTests.init();    // seit 3.2.2: die Spiegelwelt
        SecretGameTests.init();    // seit 3.2.3: Geheimgänge
        JailGameTests.init();      // seit 3.2.4: Kerker und Lösegeld
        DungeonGameTests.init();   // seit 3.2.5: Dungeons
        DungeonRoomGameTests.init(); // seit 3.2.6: Dungeon-Räume
        DungeonLootGameTests.init(); // seit 3.2.7: Dungeon-Beute
        DungeonMasterGameTests.init(); // seit 3.2.8: Manuel der Dungeon Master
        DungeonTraderGameTests.init(); // seit 3.2.9: der Dungeonhändler und seine Karten
        DungeonCurseGameTests.init();  // seit 3.2.10: die neuen Flüche
        DungeonMonsterGameTests.init();  // seit 3.2.11: die Gegner der Dungeons und die Champions
        InnGameTests.init();       // seit 3.2.12: die Herberge und ihre Reisenden
        DungeonCollapseGameTests.init(); // seit 3.2.13: Einsturz und Zusehen
        DungeonSpecialGameTests.init();  // seit 3.3.1: die besonderen Räume
        CuisineGameTests.init();   // seit 2.0: die Küche der Welten
        BreweryGameTests.init();   // seit 2.2: die Brauerei
        PantryGameTests.init();    // seit 2.2: Räucherei und Vorrat
        SmithingGameTests.init();  // seit 2.2: Schmieden im Takt
        TailoringGameTests.init(); // seit 2.2: Schneiderei
        GlassGameTests.init();     // seit 3.2.14: Glasbläserei
        TempleGameTests.init();    // seit 3.3.0: Fallentempel
        NestGameTests.init();      // seit 3.3.4: das Spinnennest
        FungalGameTests.init();    // seit 3.3.5: die Pilzhöhle
        ClockworkGameTests.init(); // seit 3.3.6: das Uhrwerk
        QuicksandGameTests.init(); // seit 3.3.7: Treibsand in freier Natur
        SandstormGameTests.init(); // seit 3.3.8: Sandstürme und wandernde Dünen
        ArchaeologyGameTests.init(); // seit 3.3.9: Archäologie
        ExpeditionGameTests.init();  // seit 3.3.10: die verschollene Expedition
        GhostGameTests.init();       // seit 3.3.11: das Geisterdorf
        BasiliskGameTests.init();    // seit 3.4.0: der Basilisk
        MimicGameTests.init();       // seit 3.4.1: die Mimik
        KoboldGameTests.init();      // seit 3.4.2: der Kobold
        YetiGameTests.init();        // seit 3.4.3: der Yeti
        MammothGameTests.init();     // seit 3.4.4: das Mammut
        GiantTurtleGameTests.init(); // seit 3.4.5: die Riesenschildkröte
        CentaurGameTests.init();     // seit 3.4.6: die Zentauren
        TrufflePigGameTests.init();  // seit 3.4.7: das Trüffelschwein
        BloodhoundGameTests.init();  // seit 3.4.8: der Bluthund
        PigeonGameTests.init();      // seit 3.4.9: die Brieftaube
        NecromancerGameTests.init(); // seit 3.5.0: der Nekromant
        CyclopsGameTests.init(); // seit 3.5.1: der Zyklop
        WildHuntGameTests.init(); // seit 3.5.2: die Wilde Jagd
        RuneGameTests.init(); // seit 3.6.0: die Runenschmiede
        FortuneGameTests.init(); // seit 3.6.1: die Wahrsagerin
        TalentGameTests.init(); // seit 3.6.2: der Talentbaum
        JewelGameTests.init();  // seit 1.0 Beta 4: die Kleinode des Talentbaums
        WishGameTests.init();   // seit 1.0 Beta 5: Spawner, Klingen gegen Spinnweben, Wölfe
        KitchenGameTests.init(); // seit 1.0 Beta 9: die große Küche
        CastleKitchenGameTests.init(); // seit 2.0: die Burgküche
        KitchenFurnitureGameTests.init();
        ServingGameTests.init(); // seit 2.0: der gedeckte Tisch
        Fix11KuecheGameTests.init(); // seit 1.1: Essen nur noch an den Kochstellen
        DeathSleepGameTests.init(); // seit 1.0 Beta 11: Todeszähler und Schlafen im Mehrspieler
        Beta11GameTests.init(); // seit 1.0 Beta 11: mehr Zubehör, Meteoreisen, Rezeptkarten, Heldenstufe ab 0
        Fix11GameTests.init(); // seit 1.1: kleine Fehlerbehebungen
        Fix112GameTests.init(); // seit 1.1.2: Erfahrung für alle, die mitgekämpft haben
        Fix113GameTests.init(); // seit 1.1.3: der ganze Stapel mit Schleichen, Baupläne richtig herum
        Fix114GameTests.init(); // seit 1.1.4: Mimiken nur in Bauwerken, Soldaten gegen Creeper
        Fix116GameTests.init(); // seit 1.1.6: keine Mimik mehr in Höhlen, nach der Jagd zurück an ihren Platz
        CreeperGameTests.init(); // seit 2.0: elf Kriecher mit eigenen Körpern
        SpiderGameTests.init(); // seit 2.0: Spinnen an Wänden und Decken, Attacken und Nachwirkungen
        ZombieGameTests.init(); // seit 2.0: die Zombies mit eigenen Bewegungen und Attacken
        MindGameTests.init();   // seit 2.0: die klügeren Monster
        RulerGameTests.init(); // seit 2.0: die Kampfkunst der Herrscher
        RealmTroopGameTests.init(); // seit 2.0: die Truppen der Reiche
        CaptainGameTests.init();    // seit 2.0, Teil 10: Hauptleute mit Namen, Mut und Angst
        FeudGameTests.init();       // seit 2.0, Teil 10: Kriege der Reiche untereinander
        LeaguerGameTests.init();    // seit 2.0, Teil 10: Belagerungen
        HoldingGameTests.init();    // seit 2.0, Teil 10: eroberte Burgen verwalten
        HonourGameTests.init();     // seit 2.0, Teil 10: Orden und Ehrenmal
        CourtGameTests.init();      // seit 2.0: Audienz, Gericht und Herold
        NobleGameTests.init();      // seit 2.0: Adelshäuser und Verschwörung
        FairGameTests.init();       // seit 2.0: Dorffest mit Tanz und Spielen
        MarketGameTests.init();     // seit 2.0: der Jahrmarkt
        CrownGameTests.init();      // seit 2.0: die Große Krönung
        BallGameTests.init();       // seit 2.0: der Hofball
        EmbassyGameTests.init();    // seit 2.0: Geschenke, Gesandtschaften und Mündel
        FallGameTests.init();       // seit 2.0: Reiche zerfallen, neue entstehen
        MagpieGameTests.init();     // seit 2.0: die Diebesgilde
        GamesGameTests.init();      // seit 2.0: die Große Arena
        TerraceGameTests.init();    // seit 2.0: die Hängenden Gärten
        IridiaGameTests.init();     // seit 2.0: der Schmetterlings-Boss
        IridiaLootGameTests.init();
        OwnersGameTests.init();
        RuinGameTests.init();       // seit 2.0, Teil 10: Flüchtlinge und geplünderte Dörfer
        OwnTroopGameTests.init();   // seit 2.0: die eigenen Soldaten
        RogueGameTests.init();      // seit 2.0: Räuber und Piraten in 3D
        CivilGameTests.init();      // seit 2.0: Bürger, Dorfbewohner und Reisende in 3D
        WhaleGameTests.init();      // seit 2.0: die Wale
        DeepSeaGameTests.init();    // seit 2.0: das tiefe Urmeer
        CannonGameTests.init();     // seit 2.0, Teil 10: Kanone, Pulverfass, einstürzende Mauern
        DynastyGameTests.init(); // seit 2.0: das Urteil über besiegte Herrscher
        Fix11WeltGameTests.init(); // seit 1.1: Tauwetter, lange Jahreszeiten, Spawner bei Licht, keine Boote im Urmeer
        Beta12GameTests.init(); // seit 1.0 Beta 12: Haltung in der Hand, schönere Burgen
        Fix11SchlossGameTests.init(); // seit 1.1: Blutmondsplitter, Leeres verzaubertes Buch, Fassschloss
        CurseGameTests.init(); // seit 3.6.3: verfluchte Gegenstände und der Priester
        Fix11WesenGameTests.init(); // seit 1.1: Kobold, Zähmen
        ConstellationGameTests.init(); // seit 3.6.4: die Sternbilder
        EclipseGameTests.init(); // seit 3.7.0: die Sonnenfinsternis
        VolcanoGameTests.init(); // seit 3.7.1: der Vulkanausbruch
        WildfireGameTests.init(); // seit 3.7.4: der Waldbrand
        FletchingGameTests.init(); // seit 3.7.5: der Pfeilmacher
        TrappingGameTests.init(); // seit 3.7.6: der Fallensteller
        DisguiseGameTests.init(); // seit 3.7.7: die Verkleidung
        ContestGameTests.init();  // seit 3.7.8: der Angelwettbewerb
        CampfireGameTests.init(); // seit 3.7.9: die Lagerfeuer-Geschichten
        VoiceGameTests.init();    // seit 4.0.2: eigene Stimmen der Wesen in Dungeons und Kerkern
        TradeGameTests.init();    // seit 2.3: Handel
        BountyGameTests.init();    // seit 2.3.2: gesuchte Banditen
        BloodMoonGameTests.init(); // seit 2.4.0: der Blutmond
        SeasonGameTests.init();    // seit 2.4.1: die Jahreszeiten
        MeteorGameTests.init();    // seit 2.4.2: Sternschnuppen und Meteoriten
        FestivalGameTests.init();  // seit 2.4.3: die Dorffeste
        KnightGameTests.init();    // seit 2.5.0: Ritter und Reiter (Wurfwaffen)
        WonderGameTests.init();    // seit 2.0: sechs neue Bauwerke je Dimension
        PotionGameTests.init();    // seit 2.0: eigene Tränke
        BackpackGameTests.init();  // seit 2.0: der Rucksack
        AccessoryGameTests.init();  // seit 2.0: das Zubehör
        QuestGameTests.init();      // seit 2.0: die Gildenherolde und ihre Aufträge
        RealmLordGameTests.init();  // seit 2.0: die Hüter der Wunder der Dimensionen
        EndRealmGameTests.init();  // seit 2.0: die End-Biome
        SettleGameTests.init();    // seit 2.0: Aufräumen nach dem Bauen
        WalkGameTests.init();      // seit 2.0.1: Begehbarkeit der Bauwerke
        CompanionGameTests.init(); // seit 2.0: zähmbare Begleiter
        AdvancementGameTests.init(); // seit 2.0: nur noch eigene Fortschritte
        CatalogueGameTests.init(); // seit 1.0 Beta 17: das große Verzeichnis der Fortschritte
        OutlawGameTests.init();    // die übrigen eigenen Monster
        WaterGameTests.init();     // die eigenen Wassertiere
        ArmyGameTests.init();      // Ausbildung, Söldnertafel und Söldnerhaus
        VillageLayoutGameTests.init(); // Grundrisse der Dörfer
        GolemGameTests.init();     // Golems und Wichtel
        AmbienceGameTests.init();  // Klangwelten der Biome
        FishingGameTests.init();   // das Angeln
        WeaponGameTests.init();    // Verzauberungen auf den Waffen der Mod
        RelicGameTests.init();     // Totems und Äpfel der Macht
        SkyWardGameTests.init();   // die Himmelswacht der Bosse
        RareGameTests.init();      // seltene Wesen, Dorfbewohner, fahrender Händler
        NetherGameTests.init();    // Nether-Volk
        EndGameTests.init();       // Wesen des Ends
        TreeGameTests.init();      // neue Baumformen, karge Truhen
        IdentityGameTests.init();  // die eigenen Wesen gelten für Vanilla als die ersetzten
        NetworkGameTests.init();   // Mehrspieler: Nachrichten, Gegenstände und Spielerdaten kommen übers Netz heil an
        PartyGameTests.init();     // Mehrspieler: Bosse gemeinsam bekämpfen (stärker je Mitstreiter, Beute für jeden)
        WarGameTests.init();       // Krieg der Königreiche: Stammburgen und ihre Besatzung
        RealmsGameTests.init();    // die vielen Reiche (3.0): Namen, Bergfried, Burg, Eroberung, Stärken und Schwächen
        BorderGameTests.init();    // Land und Grenzen (3.0.1): Grenzsteine, Wachtürme, eigenes Land, Wachen
        DiplomacyGameTests.init(); // Verhandeln (3.0.2): Frieden, Verträge, Tribut, weiße Fahne, Gefangene, Ehrenwort
        LordGameTests.init(); // Mehrspieler (3.0.3): Bündnis, Fehde, Frieden, Lehnseid und Tribut unter Spielern
        ReignGameTests.init(); // Herrschen (3.0.4): Steuern, Aufstand, Erlasse, Heerbann, Spione
        TourneyGameTests.init(); // Ritterturniere (3.0.5): Schranken, Wertung, Rangliste, Tjost, Turniersieg
        CampGameTests.init(); // Heerlager (3.0.6): Zelt, Nachtruhe, Feldküche, Feldscher, Verband
        ChainGameTests.init(); // Questreihen (3.1.0): Karawane, Hauptmann mit Schatulle, Unruhe der Toten, Aufgeben, die Spur
        RulesGameTests.init();     // Regeln: Mod-Sperre, Koordinaten, Härte, Verzauberungen
        KawCommandGameTests.init(); // /kaw: Dimensionen, Bosse, Bauwerke, Landeplätze, Reisen per Klick
        BossLootGameTests.init(); // Beute der Bosse, die mehrfach kommen: Sonderstück beim ersten Sieg sicher, danach selten
        ArenaGameTests.init();     // die Arkane Sphäre: Arena, Bauverbot, Kampf
        SpellGameTests.init();     // Meisterzauber und Fähigkeiten der Erzmagier, der Aetherit-Stab
        SiegeGameTests.init();     // Belagerungswaffen und ihre Mannschaften
        RaidGameTests.init();      // Heerhaufen der Reiche gegen die eigene Siedlung
        WarPlanGameTests.init();   // seit 2.0: die geplanten Kriege der Reiche
        TroopGameTests.init();     // die neuen Truppen (Speerträger bis Belagerungsknecht)
        DragonWarGameTests.init(); // Drachen im Krieg (Drachenhorn, Sturzangriff, Luftangriff)
        DragonCombatGameTests.init(); // Drachen im Kampf: Herrn verteidigen, helfen, Schützen, Glutgeist, Boss
        ArchitectGameTests.init(); // Dragon Architect (Vermessen, eigene Baupläne, Nachbau)
        HeroGameTests.init();      // der eigene Held: Herz- und Manakristalle
        VeterancyGameTests.init(); // Kampferfahrung der Truppen: Stufen, Meister, Legende
        ArmoryGameTests.init();    // die Waffenkammer: Waffen, Spitzhacken, Schilde
        HeroArmsGameTests.init();  // seit 2.0: Rapier, Kampfstab, Blasrohr, Donnerbüchse, Drachenknochen
        BiomeBeastGameTests.init();    // die Tiere der eigenen Biome: Schneeleopard, Urelch, Sturmmöwe, Greif
        WildCompanionGameTests.init(); // die neuen Begleiter (2.5.4): Rabe, Eule und Fuchs
        RiddleGameTests.init();       // die Rätsel-Schatzsuche (2.6.0)
        AuditGameTests.init();     // Bauprüfung aller Gebäude (Betten, Türen, Halt)
        PlanDumpGameTests.init();  // Werkzeug: Baupläne als Text für tools/plan_preview.py
        TownDesignGameTests.init(); // alte Entwürfe der Siedlung unverändert, neue im Angebot (1.0 Beta 17)
        VillageSiteGameTests.init(); // Dörfer im echten Gelände planen und bauen (1.0 Beta 17)
        DragonAttackGameTests.init(); // die großen eigenen Angriffe der Drachen-Bosse
        WildDragonGameTests.init(); // die wilden Drachen, ihr Hort, der Raubzug, das Knäuel in der Luft
        DragonGearGameTests.init(); // Sattel, Satteltaschen, Drachenfenster, Biss, Pranke und Schwanz (2.0)
    }

    private ModGameTests() {}

    /** Wird nur auf dem Test-Server bzw. in der Entwicklungsumgebung ausgelöst. */
    public static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(KingdomsAtWar.id("default"));
        for (DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test :
                List.of(PLACE_BLOCKS, LOOT_TABLES, ORE_DROPS, CROP_HARVEST, RECIPES, CRAFTING, NATURAL_CHAINS, WORLDGEN, ORE_VEINS, FLOWER_PATCHES,
                        FLOWER_POTS, WOOD_BURNS, DRAGON_COMPASS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, PLATFORM, 100, 0, true)));
        }
        for (DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test :
                List.of(DRAGON_EGG_INCUBATION, DRAGON_EGG_HATCHES, DRAGON_HATCHLING_FRIENDLY, DRAGON_GROWTH, DRAGON_FEEDING, DRAGON_BREATH,
                        SOLDIER_RECRUIT, SOLDIER_FIGHTS, SOLDIER_ALLIES, SOLDIER_HOLDS_POST, BANDIT_LOOT, KONTERIT_ARMOR,
                        SCALE_ARMOR_SET, DRACONIUM_IGNITES, DRAGON_ARMOR, GLIDER_AND_CROWN, CREATURES_SPAWN, BOAR_RETALIATES,
                        LINDWORM_HUNTS, TROLL_FIGHTS_SOLDIERS, FURNITURE_SEATS, DECOR_BLOCKS, DRINKS_AND_FEAST,
                        STAFF_SPELLS, STRUCTURES_GENERATE, SEAL_CIRCLE, DRAGON_BOSS_RAGE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        ShadowGameTests.register(event, environment);
        VoidGameTests.register(event, environment);
        SpawnBalanceGameTests.register(event, environment);
        SeaGameTests.register(event, environment);
        ReefGameTests.register(event, environment);
        KrakenGameTests.register(event, environment);
        UnderwaterGameTests.register(event, environment);
        MerfolkGameTests.register(event, environment);
        FaeGameTests.register(event, environment);
        UrmeerGameTests.register(event, environment);
        ForgeGameTests.register(event, environment);
        StarGameTests.register(event, environment);
        MystikGameTests.register(event, environment);
        KeeperGameTests.register(event, environment);
        SeaWitchGameTests.register(event, environment);
        SoulShepherdGameTests.register(event, environment);
        StarWeaverGameTests.register(event, environment);
        ClockTowerGameTests.register(event, environment);
        FlameGameTests.register(event, environment);
        IgnaraGameTests.register(event, environment);
        PhasmorGameTests.register(event, environment);
        HardnessGameTests.register(event, environment);
        PhaseGameTests.register(event, environment);
        EchoGameTests.register(event, environment);
        SordinGameTests.register(event, environment);
        RobberKnightGameTests.register(event, environment);
        VentorGameTests.register(event, environment);
        QuetzaraGameTests.register(event, environment);
        HeroCraftGameTests.register(event, environment);
        WaystoneGameTests.register(event, environment);
        AnniGameTests.register(event, environment);
        BeastGameTests.register(event, environment);
        VampireGameTests.register(event);
        GearGameTests.register(event, environment);
        RealmGameTests.register(event, environment);
        AbyssGameTests.register(event, environment);
        HoardGameTests.register(event, environment);
        BossArenaGameTests.register(event, environment);
        SchrolliGameTests.register(event, environment);
        CreatorWonderGameTests.register(event, environment);
        CreatorStarGameTests.register(event, environment);
        CreatorSpoilGameTests.register(event, environment);
        AlmightyGameTests.register(event, environment);
        UmbrerGameTests.register(event, environment);
        EconomyGameTests.register(event, environment);
        TownGameTests.register(event, environment);
        TownLifeGameTests.register(event);
        PerfGameTests.register(event);
        SessionGameTests.register(event, environment);
        StoryGameTests.register(event, environment);
        SpacingGameTests.register(event, environment);
        GroupGameTests.register(event, environment);
        LobbyGameTests.register(event, environment);
        AcousticsGameTests.register(event, environment);
        SoundscapeGameTests.register(event, environment);
        SiteDumpGameTests.register(event, environment);
        BedrockStructures.register(event, environment);
        BedrockTown.register(event, environment);
        MagicGameTests.register(event, environment);
        MageGameTests.register(event, environment);
        OverworldGameTests.register(event, environment);
        AmbienceGameTests.register(event, environment);
        FishingGameTests.register(event, environment);
        WeaponGameTests.register(event, environment);
        RelicGameTests.register(event, environment);
        SkyWardGameTests.register(event, environment);
        VillageGameTests.register(event, environment);
        SiteGameTests.register(event, environment);
        WarGameTests.register(event, environment);
        RealmsGameTests.register(event, environment);
        BorderGameTests.register(event, environment);
        DiplomacyGameTests.register(event, environment);
        LordGameTests.register(event);
        ReignGameTests.register(event);
        TourneyGameTests.register(event);
        CampGameTests.register(event);
        ChainGameTests.register(event);
        RulesGameTests.register(event, environment);
        KawCommandGameTests.register(event, environment);
        BossLootGameTests.register(event, environment);
        ArenaGameTests.register(event, environment);
        SpellGameTests.register(event, environment);
        SiegeGameTests.register(event, environment);
        // eigene Testgruppe: die Felder der Truppentests laden viele Chunks (wie die Schießplätze) – nicht gleichzeitig
        // mit den übrigen Tests, die sonst auf ihre Chunks warten
        TroopGameTests.register(event, event.registerEnvironment(KingdomsAtWar.id("troops")));
        var dragonwar = event.registerEnvironment(KingdomsAtWar.id("dragonwar"));
        DragonWarGameTests.register(event, dragonwar);
        DragonCombatGameTests.register(event, dragonwar);
        ArchitectGameTests.register(event);
        HeroGameTests.register(event, environment);
        VeterancyGameTests.register(event, environment);
        ArmoryGameTests.register(event, environment);
        HeroArmsGameTests.register(event);
        KnightGameTests.register(event, environment);
        BiomeBeastGameTests.register(event, environment);
        WildCompanionGameTests.register(event, environment);
        RiddleGameTests.register(event, environment);
        AuditGameTests.register(event, environment);
        PlanDumpGameTests.register(event, environment);
        TownDesignGameTests.register(event, environment);
        VillageSiteGameTests.register(event, environment);
        DragonAttackGameTests.register(event, environment);
        DragonGearGameTests.register(event, environment);
        WildDragonGameTests.register(event);
        // eigene Gruppe: die Siedlungstests räumen zwischendurch alle Siedlungen weg
        RaidGameTests.register(event, event.registerEnvironment(KingdomsAtWar.id("raids")));
        WarPlanGameTests.register(event, event.registerEnvironment(KingdomsAtWar.id("war_plans")));
        FarmGameTests.register(event, environment);
        WildGameTests.register(event, environment);
        MonsterGameTests.register(event, environment);
        CombatGameTests.register(event, environment);
        FuryGameTests.register(event, environment);
        MiniBossGameTests.register(event, environment);
        DeepLairGameTests.register(event, environment);
        PirateGameTests.register(event, environment);
        CastleGameTests.register(event, environment);
        GardenGameTests.register(event, environment);
        LabyrinthGameTests.register(event, environment);
        MirrorGameTests.register(event, environment);
        SecretGameTests.register(event, environment);
        JailGameTests.register(event, environment);
        DungeonGameTests.register(event, environment);
        DungeonRoomGameTests.register(event, environment);
        DungeonLootGameTests.register(event, environment);
        DungeonMasterGameTests.register(event, environment);
        DungeonTraderGameTests.register(event, environment);
        DungeonCurseGameTests.register(event, environment);
        DungeonMonsterGameTests.register(event, environment);
        InnGameTests.register(event, environment);
        DungeonCollapseGameTests.register(event, environment);
        DungeonSpecialGameTests.register(event, environment);
        CuisineGameTests.register(event, environment);
        BreweryGameTests.register(event, environment);
        PantryGameTests.register(event, environment);
        SmithingGameTests.register(event, environment);
        TailoringGameTests.register(event, environment);
        GlassGameTests.register(event, environment);
        TempleGameTests.register(event, environment);
        NestGameTests.register(event, environment);
        FungalGameTests.register(event, environment);
        ClockworkGameTests.register(event, environment);
        QuicksandGameTests.register(event, environment);
        SandstormGameTests.register(event, environment);
        ArchaeologyGameTests.register(event, environment);
        ExpeditionGameTests.register(event, environment);
        GhostGameTests.register(event, environment);
        BasiliskGameTests.register(event, environment);
        MimicGameTests.register(event, environment);
        KoboldGameTests.register(event, environment);
        YetiGameTests.register(event, environment);
        MammothGameTests.register(event, environment);
        GiantTurtleGameTests.register(event, environment);
        CentaurGameTests.register(event, environment);
        TrufflePigGameTests.register(event, environment);
        BloodhoundGameTests.register(event, environment);
        PigeonGameTests.register(event, environment);
        NecromancerGameTests.register(event, environment);
        CyclopsGameTests.register(event, environment);
        WildHuntGameTests.register(event, environment);
        RuneGameTests.register(event, environment);
        FortuneGameTests.register(event, environment);
        TalentGameTests.register(event, environment);
        JewelGameTests.register(event, environment);
        WishGameTests.register(event, environment);
        KitchenGameTests.register(event, environment);
        CastleKitchenGameTests.register(event, environment);
        KitchenFurnitureGameTests.register(event, environment);
        ServingGameTests.register(event, environment);
        Fix11KuecheGameTests.register(event, environment);
        DeathSleepGameTests.register(event, environment);
        Beta11GameTests.register(event, environment);
        Fix11GameTests.register(event, environment);
        Fix112GameTests.register(event, environment);
        Fix113GameTests.register(event, environment);
        Fix114GameTests.register(event);
        Fix116GameTests.register(event);
        CreeperGameTests.register(event);
        SpiderGameTests.register(event);
        ZombieGameTests.register(event);
        MindGameTests.register(event);
        RulerGameTests.register(event);
        RealmTroopGameTests.register(event);
        CaptainGameTests.register(event);
        FeudGameTests.register(event);
        LeaguerGameTests.register(event);
        HoldingGameTests.register(event);
        HonourGameTests.register(event);
        RuinGameTests.register(event);
        CourtGameTests.register(event);
        NobleGameTests.register(event);
        FairGameTests.register(event);
        MarketGameTests.register(event);
        CrownGameTests.register(event);
        BallGameTests.register(event);
        EmbassyGameTests.register(event);
        FallGameTests.register(event);
        MagpieGameTests.register(event);
        GamesGameTests.register(event);
        TerraceGameTests.register(event);
        IridiaGameTests.register(event);
        IridiaLootGameTests.register(event);
        OwnersGameTests.register(event);
        OwnTroopGameTests.register(event);
        RogueGameTests.register(event);
        CivilGameTests.register(event);
        WhaleGameTests.register(event);
        DeepSeaGameTests.register(event);
        CannonGameTests.register(event);
        DynastyGameTests.register(event);
        Beta12GameTests.register(event, environment);
        Fix11SchlossGameTests.register(event, environment);
        CurseGameTests.register(event, environment);
        Fix11WesenGameTests.register(event, environment);
        ConstellationGameTests.register(event, environment);
        EclipseGameTests.register(event, environment);
        VolcanoGameTests.register(event, environment);
        WildfireGameTests.register(event, environment);
        FletchingGameTests.register(event, environment);
        TrappingGameTests.register(event, environment);
        DisguiseGameTests.register(event, environment);
        ContestGameTests.register(event, environment);
        CampfireGameTests.register(event, environment);
        VoiceGameTests.register(event, environment);
        TradeGameTests.register(event, environment);
        BountyGameTests.register(event, environment);
        BloodMoonGameTests.register(event);
        SeasonGameTests.register(event);
        Fix11WeltGameTests.register(event);
        MeteorGameTests.register(event);
        FestivalGameTests.register(event);
        WonderGameTests.register(event, environment);
        PotionGameTests.register(event, environment);
        BackpackGameTests.register(event, environment);
        AccessoryGameTests.register(event, environment);
        QuestGameTests.register(event, environment);
        RealmLordGameTests.register(event, environment);
        EndRealmGameTests.register(event, environment);
        SettleGameTests.register(event, environment);
        WalkGameTests.register(event, environment);
        CompanionGameTests.register(event, environment);
        AdvancementGameTests.register(event, environment);
        CatalogueGameTests.register(event, environment);
        OutlawGameTests.register(event, environment);
        WaterGameTests.register(event, environment);
        ArmyGameTests.register(event, environment);
        VillageLayoutGameTests.register(event, environment);
        GolemGameTests.register(event, environment);
        RareGameTests.register(event, environment);
        NetherGameTests.register(event, environment);
        EndGameTests.register(event, environment);
        TreeGameTests.register(event, environment);
        IdentityGameTests.register(event, environment);
        PartyGameTests.register(event, environment);
        // eigener Durchgang: Der Netztest packt in einem Tick Tausende Gegenstände ein und aus – das soll keinen anderen Test bremsen
        NetworkGameTests.register(event, event.registerEnvironment(KingdomsAtWar.id("network")));
        // Drachen-Bosse brauchen länger (Erwachen + Todesanimation)
        event.registerTest(DRAGON_BOSS_LIFECYCLE.getId(), new FunctionGameTestInstance(DRAGON_BOSS_LIFECYCLE.key(),
                new TestData<>(environment, Level.OVERWORLD, ARENA, 700, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    // =====================================================================================
    // Tests
    // =====================================================================================

    /** Alle Blöcke mit Gegenstand lassen sich setzen. */
    private static void placeBlocks(GameTestHelper helper) {
        for (DeferredHolder<Block, ? extends Block> holder : ModBlocks.BLOCKS.getEntries()) {
            Block block = holder.value();
            if (block instanceof CropBlock || block.asItem() == Items.AIR) {
                continue; // Feldfrüchte und Blumentöpfe brauchen besonderen Untergrund
            }
            if (block instanceof net.minecraft.world.level.block.FlowerBlock) {
                continue; // Blumen brauchen Erde darunter
            }
            helper.setBlock(TEST_POS, block);
            helper.assertBlockPresent(block, TEST_POS);
        }
        helper.succeed();
    }

    /**
     * Jeder Block hat eine Loot-Table, die vom Server geladen wurde (außer den unzerstörbaren, dem Baugerüst, der Glutkruste, dem
     * Gladiatorennetz, der verborgenen Stufe, dem Waldfeuer und dem gedeckten Tisch).
     */
    private static void lootTables(GameTestHelper helper) {
        var registries = helper.getLevel().getServer().reloadableRegistries();
        for (DeferredHolder<Block, ? extends Block> holder : ModBlocks.BLOCKS.getEntries()) {
            Block block = holder.value();
            if (block.defaultDestroyTime() < 0.0f || block == ModBlocks.BUILDER_SCAFFOLD.get()
                    || block == io.github.sirschrolli.kingdomsatwar.registry.FlameGear.LAVA_CRUST.get()
                    || block == io.github.sirschrolli.kingdomsatwar.registry.ArenaGear.GLADIATOR_NET_BLOCK.get()
                    || block == io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_STEP.get()
                    || block == io.github.sirschrolli.kingdomsatwar.registry.Warfields.BATTLE_RELIC.get()     // (was auf dem Schlachtfeld liegt, gibt seine Beute selbst)
                    || block == io.github.sirschrolli.kingdomsatwar.registry.Warfields.BATTLE_WRECK.get()
                    || block == io.github.sirschrolli.kingdomsatwar.registry.Warfields.WAR_GRAVE.get()
                    || block == io.github.sirschrolli.kingdomsatwar.registry.Wildfire.WILDFIRE.get()
                    || block == io.github.sirschrolli.kingdomsatwar.registry.Kitchen.SERVED_DISH.get()) {
                continue;   // unzerstörbar (Nestkern, Teile des Siegelkreises), Baugerüst, Glutkruste (wird wieder Lava), ein
                            // geworfenes Netz (löst sich von selbst), die Stufe eines Stufensteins (gehört zu ihm), das
                            // Waldfeuer (wie Feuer) oder was auf dem Tisch steht (das fällt selbst herunter): ohne Beute
            }
            ResourceKey<LootTable> key = block.getLootTable().orElseThrow(
                    () -> helper.assertionException("Block ohne Loot-Table: %s", holder.getId()));
            helper.assertTrue(registries.getLootTable(key) != LootTable.EMPTY,
                    "Loot-Table fehlt: " + key.identifier());
        }
        helper.succeed();
    }

    /** Erze lassen beim Abbauen mit einer Spitzhacke ihren Rohstoff fallen. */
    private static void oreDrops(GameTestHelper helper) {
        assertDrops(helper, ModBlocks.CARBON_ORE, ModItems.CARBON.get());
        assertDrops(helper, ModBlocks.DEEPSLATE_GEMSTONE_ORE, ModItems.GEMSTONE.get());
        assertDrops(helper, ModBlocks.KONTERIT_ORE, ModItems.KONTERIT.get());
        assertDrops(helper, ModBlocks.AETHERIT_ORE, ModItems.AETHERIT.get());
        assertDrops(helper, ModBlocks.DRACONIUM_ORE, ModItems.DRACONIUM.get());
        assertDrops(helper, ModBlocks.WYVERNIT_ORE, ModItems.WYVERNIT.get());
        // die Erze von 2.0
        assertDrops(helper, io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.RAW_MITHRIL.get());
        assertDrops(helper, io.github.sirschrolli.kingdomsatwar.registry.Minerals.DEEPSLATE_MITHRIL_ORE,
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.RAW_MITHRIL.get());
        assertDrops(helper, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROCK_SALT_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.SALT.get());
        assertDrops(helper, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ.get());
        assertDrops(helper, io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_ORE,
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.RAW_SEA_SILVER.get());
        assertDrops(helper, io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_ORE,
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.RAW_CHAOS_IRON.get());
        // Mithril baut ab wie Diamant (auch Obsidian), ist schneller als Eisen und hält weniger als Diamant
        ItemStack pick = new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_PICKAXE.get());
        helper.assertTrue(pick.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "Mithrilspitzhacke baut keinen Obsidian ab");
        helper.assertTrue(pick.getDestroySpeed(Blocks.STONE.defaultBlockState()) > new ItemStack(Items.IRON_PICKAXE).getDestroySpeed(Blocks.STONE.defaultBlockState()),
                "Mithril ist nicht schneller als Eisen");
        helper.assertTrue(pick.getMaxDamage() > new ItemStack(Items.IRON_PICKAXE).getMaxDamage()
                && pick.getMaxDamage() < new ItemStack(Items.DIAMOND_PICKAXE).getMaxDamage(), "Mithril hält " + pick.getMaxDamage());
        helper.assertTrue(pick.is(net.minecraft.tags.ItemTags.PICKAXES), "Mithrilspitzhacke ist keine Spitzhacke");
        helper.succeed();
    }

    /** Reife Feldfrüchte lassen ihre Frucht fallen. */
    private static void cropHarvest(GameTestHelper helper) {
        helper.setBlock(TEST_POS.below(), Blocks.FARMLAND);
        assertCropDrops(helper, ModBlocks.TOMATOES, ModItems.TOMATO.get());
        assertCropDrops(helper, ModBlocks.CABBAGES, ModItems.CABBAGE.get());
        assertCropDrops(helper, ModBlocks.ONIONS, ModItems.ONION.get());
        assertCropDrops(helper, ModBlocks.BARLEY, ModItems.BARLEY.get());
        assertCropDrops(helper, ModBlocks.HOPS, ModItems.HOPS.get());
        assertCropDrops(helper, ModBlocks.GRAPES, ModItems.GRAPES.get());
        assertCropDrops(helper, ModBlocks.GARLIC_CROP, ModItems.GARLIC.get());
        helper.succeed();
    }

    /** Einige wichtige Rezepte wurden geladen. */
    private static void recipes(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager().recipeMap();
        for (String name : List.of("steel_blend", "steel_ingot_from_blasting",
                "medieval_stone_stairs", "red_roof_tile_stairs", "konterit_block", "vegetable_stew",
                "medieval_stone_from_stone_stonecutting", "draconium_from_smelting_draconium_ore", "recruitment_table",
                "command_baton", "steel_sword", "steel_pickaxe", "steel_chestplate", "konterit_boots", "draconium_sword",
                "draconium_axe", "fire_dragon_scale_helmet", "water_dragon_scale_boots", "wyvernit_glider", "gemstone_crown",
                "steel_dragon_armor", "draconium_dragon_armor", "cooked_venison", "cooked_venison_from_campfire_cooking",
                "white_plaster", "clay_plaster_stairs", "leaded_glass", "leaded_glass_pane", "castle_door", "green_shutters",
                "steel_lantern", "aetherit_lantern", "chandelier", "medieval_stone_battlement", "brew_kettle", "fermenting_barrel", "still", "smokehouse",
                "roasted_barley",
                "garlic_bread", "feast", "aetherit_staff",
                "medieval_stone_battlement_from_medieval_stone_stonecutting", "oak_chair", "oak_bench", "oak_table", "throne",
                "reinforced_handle", "ancient_planks", "charred_planks", "charred_plank_stairs", "silver_coin_from_bronze_coins",
                "bronze_coins_from_silver_coin", "gold_coin_from_silver_coins", "silver_coins_from_gold_coin")) {
            ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, KingdomsAtWar.id(name));
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.kitchen.HomeCooking.exists(recipes, key), "Rezept fehlt: " + key.identifier());
        }
        // Dracheneier gibt es nur nach dem Sieg über einen Drachen-Boss, Zauber nur aus den Tafeln der Erzmagier – kein Rezept
        for (DragonType type : DragonType.values()) {
            for (String name : List.of(type.id() + "_dragon_egg", type.id() + "_rune", type.id() + "_spell_tablet")) {
                ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, KingdomsAtWar.id(name));
                helper.assertTrue(recipes.byKey(key) == null, "Darf kein Rezept haben: " + key.identifier());
            }
        }
        helper.succeed();
    }

    /**
     * Ein paar Rezepte werden wirklich am Werktisch gelegt: Münzen tauschen 9 zu 1, eigene Stämme werden zu Brettern,
     * und Stahlwerkzeug braucht den beschlagenen Griff (zwei Barren auf einem bloßen Stock ergeben nichts mehr).
     */
    private static void crafting(GameTestHelper helper) {
        ItemStack bronze = new ItemStack(ModItems.BRONZE_COIN.get());
        ItemStack silver = new ItemStack(ModItems.SILVER_COIN.get());
        ItemStack gold = new ItemStack(ModItems.GOLD_COIN.get());
        assertCrafts(helper, 3, 3, List.of(bronze, bronze, bronze, bronze, bronze, bronze, bronze, bronze, bronze),
                ModItems.SILVER_COIN.get(), 1);
        assertCrafts(helper, 3, 3, List.of(silver, silver, silver, silver, silver, silver, silver, silver, silver),
                ModItems.GOLD_COIN.get(), 1);
        assertCrafts(helper, 1, 1, List.of(silver), ModItems.BRONZE_COIN.get(), 9);
        assertCrafts(helper, 1, 1, List.of(gold), ModItems.SILVER_COIN.get(), 9);
        assertCrafts(helper, 1, 1, List.of(new ItemStack(ModBlocks.ANCIENT_LOG.get())), ModBlocks.ANCIENT_PLANKS.base().get().asItem(), 4);
        assertCrafts(helper, 1, 1, List.of(new ItemStack(ModBlocks.CHARRED_LOG.get())), ModBlocks.CHARRED_PLANKS.base().get().asItem(), 4);
        ItemStack steel = new ItemStack(ModItems.STEEL_INGOT.get());
        ItemStack handle = new ItemStack(ModItems.REINFORCED_HANDLE.get());
        assertCrafts(helper, 1, 3, List.of(steel, steel, handle), ModItems.STEEL_SWORD.get(), 1);
        assertCrafts(helper, 1, 3, List.of(steel, steel, new ItemStack(Items.STICK)), Items.AIR, 0);
        assertCrafts(helper, 2, 2, List.of(new ItemStack(Items.STICK), new ItemStack(Items.STICK), new ItemStack(Items.LEATHER),
                new ItemStack(Items.IRON_NUGGET)), ModItems.REINFORCED_HANDLE.get(), 1);
        helper.succeed();
    }

    /**
     * Die logischen Ketten der eigenen Naturstoffe: Gestein gibt Bruchstein (mit Behutsamkeit sich selbst), daraus werden
     * Steinwerkzeuge und Öfen, im Ofen wird er wieder Fels; Abgrundsand schmilzt zu Glas, Blumen geben Farbstoff.
     */
    private static void naturalChains(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(TEST_POS);
        ItemStack pickaxe = new ItemStack(Items.STONE_PICKAXE);
        ItemStack silk = new ItemStack(Items.STONE_PICKAXE);
        silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH), 1);
        for (io.github.sirschrolli.kingdomsatwar.registry.StoneChains.Chain chain : io.github.sirschrolli.kingdomsatwar.registry.StoneChains.all()) {
            Block stone = chain.stone().get();
            Item cobble = chain.cobble().base().get().asItem();
            List<ItemStack> drops = Block.getDrops(stone.defaultBlockState(), level, pos, null, null, pickaxe);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(cobble), stone + " gibt " + drops + " statt " + cobble);
            List<ItemStack> silkDrops = Block.getDrops(stone.defaultBlockState(), level, pos, null, null, silk);
            helper.assertTrue(silkDrops.size() == 1 && silkDrops.getFirst().is(stone.asItem()), stone + " mit Behutsamkeit gibt " + silkDrops);
            ItemStack c = new ItemStack(cobble);
            ItemStack stick = new ItemStack(Items.STICK);
            assertCrafts(helper, 3, 3, List.of(c, c, c, ItemStack.EMPTY, stick, ItemStack.EMPTY, ItemStack.EMPTY, stick, ItemStack.EMPTY),
                    Items.STONE_PICKAXE, 1);
            assertCrafts(helper, 3, 3, List.of(c, c, c, c, ItemStack.EMPTY, c, c, c, c), Items.FURNACE, 1);
            assertSmelts(helper, new ItemStack(cobble), stone.asItem());
        }
        assertSmelts(helper, new ItemStack(ModBlocks.ABYSSAL_SAND.get()), Items.GLASS);
        assertSmelts(helper, new ItemStack(ModBlocks.FULGURITE.get()), Items.GLASS);
        assertCrafts(helper, 1, 1, List.of(new ItemStack(ModBlocks.LAVENDER.get())), Items.DYE.pick(net.minecraft.world.item.DyeColor.PURPLE), 1);
        assertCrafts(helper, 2, 1, List.of(new ItemStack(ModBlocks.STORMSTONE.base().get()), new ItemStack(ModBlocks.STORM_CRYSTAL.get())),
                ModBlocks.CHARGED_STORMSTONE.get().asItem(), 1);
        ItemStack reeds = new ItemStack(ModBlocks.REEDS.get());
        assertCrafts(helper, 3, 1, List.of(reeds, reeds, reeds), Items.PAPER, 3);
        List<ItemStack> rubble = Block.getDrops(ModBlocks.RUBBLE.get().defaultBlockState(), level, pos, null, null, silk);
        helper.assertTrue(rubble.size() == 1 && rubble.getFirst().is(ModBlocks.RUBBLE.get().asItem()), "Geröll mit Behutsamkeit gibt " + rubble);
        helper.succeed();
    }

    private static void assertSmelts(GameTestHelper helper, ItemStack input, Item expected) {
        var single = new net.minecraft.world.item.crafting.SingleRecipeInput(input);
        ItemStack result = helper.getLevel().getServer().getRecipeManager()
                .getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING, single, helper.getLevel())
                .map(holder -> holder.value().assemble(single)).orElse(ItemStack.EMPTY);
        helper.assertTrue(result.is(expected), "Ofen: " + input.getItem() + " ergab " + result + " statt " + expected);
    }

    private static void assertCrafts(GameTestHelper helper, int width, int height, List<ItemStack> grid, Item expected, int count) {
        var input = net.minecraft.world.item.crafting.CraftingInput.of(width, height, grid);
        ItemStack result = helper.getLevel().getServer().getRecipeManager()
                .getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, helper.getLevel())
                .map(holder -> holder.value().assemble(input)).orElse(ItemStack.EMPTY);
        String what = grid.stream().map(stack -> stack.getItem().toString()).toList().toString();
        helper.assertTrue(expected == Items.AIR ? result.isEmpty() : result.is(expected) && result.getCount() == count,
                "Werktisch " + what + " ergab " + result + " statt " + count + "x " + expected);
    }

    /** Die Erzadern und Blumenfelder sind registriert. */
    private static void worldgen(GameTestHelper helper) {
        var placed = helper.getLevel().registryAccess().lookupOrThrow(Registries.PLACED_FEATURE);
        for (ModWorldgen.OreVein vein : ModWorldgen.ORE_VEINS) {
            helper.assertTrue(placed.get(vein.placedKey()).isPresent(), "Erzader fehlt: " + vein.name());
        }
        for (ModWorldgen.FlowerPatch patch : ModWorldgen.FLOWER_PATCHES) {
            helper.assertTrue(placed.get(patch.placedKey()).isPresent(), "Blumenfeld fehlt: " + patch.name());
        }
        helper.succeed();
    }

    /** Jede Erzader setzt in massivem Stein (bzw. Tiefenschiefer) tatsächlich ihr Erz. */
    private static void oreVeins(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        // Erzadern prüfen bei der Weltgenerierung die Oberfläche (OCEAN_FLOOR_WG). In einer fertigen Welt
        // gibt es diese Höhenkarte nicht mehr, darum wird sie für den Testbereich neu berechnet.
        BlockPos center = helper.absolutePos(TEST_POS);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Heightmap.primeHeightmaps(level.getChunk(center.offset(dx * 16, 0, dz * 16)),
                        EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG));
            }
        }
        for (ModWorldgen.OreVein vein : ModWorldgen.ORE_VEINS) {
            Feature feature = features.getOrThrow(vein.featureKey()).value();
            for (Block rock : vein.deepslateOre() == null ? List.of(Blocks.STONE) : List.of(Blocks.STONE, Blocks.DEEPSLATE)) {
                Block expected = rock == Blocks.STONE ? vein.stoneOre().get() : vein.deepslateOre().get();
                boolean found = false;
                for (int seed = 0; seed < 40 && !found; seed++) {
                    fillPlatform(helper, rock);
                    feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed),
                            helper.absolutePos(TEST_POS));
                    found = containsBlock(helper, expected);
                }
                helper.assertTrue(found, "Erzader " + vein.name() + " setzt kein " + expected + " in " + rock);
            }
        }
        helper.succeed();
    }

    /** Die Blumenfelder setzen ihre Blume auf Gras. */
    private static void flowerPatches(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
        for (ModWorldgen.FlowerPatch patch : ModWorldgen.FLOWER_PATCHES) {
            helper.setBlock(TEST_POS.below(), Blocks.GRASS_BLOCK);
            helper.setBlock(TEST_POS, Blocks.AIR);
            features.getOrThrow(patch.featureKey()).value()
                    .place(level, level.getChunkSource().getGenerator(), RandomSource.create(0), helper.absolutePos(TEST_POS));
            helper.assertBlockPresent(patch.flower().get(), TEST_POS);
        }
        helper.succeed();
    }

    /** Jede Zierblume passt in einen leeren Blumentopf (Rechtsklick mit der Blume). */
    private static void flowerPots(GameTestHelper helper) {
        FlowerPotBlock emptyPot = (FlowerPotBlock) Blocks.FLOWER_POT;
        ModBlocks.FLOWERS.forEach((flower, pot) -> helper.assertTrue(emptyPot.getFullPot(flower.get()) == pot.get(),
                flower.getId() + " passt nicht in den Blumentopf"));
        helper.succeed();
    }

    /** Holzblöcke fangen Feuer, Steinblöcke nicht. */
    private static void woodBurns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(TEST_POS);
        for (DeferredBlock<? extends Block> block : ModBlocks.woodenBlocks()) {
            BlockState state = block.get().defaultBlockState();
            helper.assertTrue(state.isFlammable(level, pos, Direction.UP) && state.getFlammability(level, pos, Direction.UP) > 0,
                    block.getId() + " brennt nicht");
        }
        BlockState stone = ModBlocks.MEDIEVAL_STONE.base().get().defaultBlockState();
        helper.assertTrue(!stone.isFlammable(level, pos, Direction.UP), "Mittelalterlicher Stein darf nicht brennen");
        helper.succeed();
    }

    /** Jedes Drachenei brütet nur an seinem passenden Ort. */
    private static void dragonEggIncubation(GameTestHelper helper) {
        arenaFloor(helper);
        java.util.Map<DragonType, BlockPos> spots = new java.util.EnumMap<>(DragonType.class);
        spots.put(DragonType.FIRE, new BlockPos(1, 1, 1));
        spots.put(DragonType.ICE, new BlockPos(4, 1, 1));
        spots.put(DragonType.LIGHTNING, new BlockPos(7, 1, 1));
        spots.put(DragonType.NATURE, new BlockPos(1, 1, 6));
        spots.put(DragonType.EARTH, new BlockPos(4, 1, 6));
        spots.put(DragonType.WATER, new BlockPos(7, 1, 6));
        ServerLevel level = helper.getLevel();
        // Auf blankem Stein unter freiem Himmel brütet keines der Eier (außer bei Gewitter das Blitz-Ei)
        spots.forEach((type, pos) -> {
            helper.setBlock(pos, ModBlocks.DRAGON_EGGS.get(type).get());
            ElementalDragonEggBlock egg = ModBlocks.DRAGON_EGGS.get(type).get();
            if (type != DragonType.LIGHTNING || !level.isThundering()) {
                helper.assertFalse(egg.canIncubate(level, helper.absolutePos(pos), helper.getBlockState(pos)),
                        type.id() + "-Ei brütet auf blankem Stein");
            }
        });
        // Passende Orte herrichten
        helper.setBlock(spots.get(DragonType.FIRE).below(), Blocks.MAGMA_BLOCK);
        helper.setBlock(spots.get(DragonType.ICE).below(), Blocks.PACKED_ICE);
        helper.setBlock(spots.get(DragonType.LIGHTNING).east(), Blocks.LIGHTNING_ROD.weathering().unaffected());
        BlockPos nature = spots.get(DragonType.NATURE);
        helper.setBlock(nature.below(), Blocks.GRASS_BLOCK);
        helper.setBlock(nature.east(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        helper.setBlock(nature.north(), Blocks.GLOWSTONE);
        helper.setBlock(spots.get(DragonType.EARTH).above(2), Blocks.STONE);
        helper.setBlock(spots.get(DragonType.WATER), ModBlocks.DRAGON_EGGS.get(DragonType.WATER).get().defaultBlockState()
                .setValue(ElementalDragonEggBlock.WATERLOGGED, true));
        // Licht breitet sich erst nach ein paar Ticks aus
        helper.succeedWhen(() -> spots.forEach((type, pos) -> {
            ElementalDragonEggBlock egg = ModBlocks.DRAGON_EGGS.get(type).get();
            helper.assertTrue(egg.canIncubate(level, helper.absolutePos(pos), helper.getBlockState(pos)),
                    type.id() + "-Ei brütet nicht am passenden Ort");
            // … aber ohne einen Spieler in der Nähe schlüpft nichts (keine wilden Schlüpflinge)
            helper.assertFalse(egg.canHatchNow(level, helper.absolutePos(pos), helper.getBlockState(pos)),
                    type.id() + "-Ei brütet ohne Zeugen");
        }));
    }

    /** Ein brütendes Ei bekommt Risse, dann schlüpft ein Schlüpfling (ein Spieler ist dabei – allein schlüpft kein Drache). */
    private static void dragonEggHatches(GameTestHelper helper) {
        arenaFloor(helper);
        net.minecraft.server.level.ServerPlayer witness = helper.makeMockServerPlayerInLevel();
        witness.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(7.5, 1.0, 7.5));
        witness.snapTo(near.x, near.y, near.z, 0.0f, 0.0f);
        BlockPos pos = new BlockPos(4, 1, 4);
        ElementalDragonEggBlock egg = ModBlocks.DRAGON_EGGS.get(DragonType.FIRE).get();
        helper.setBlock(pos.below(), Blocks.MAGMA_BLOCK);
        helper.setBlock(pos, egg);
        ServerLevel level = helper.getLevel();
        BlockPos absolute = helper.absolutePos(pos);
        for (int stage = 1; stage <= 3; stage++) {
            egg.advance(level, absolute, level.getBlockState(absolute), 1);
            helper.assertBlockProperty(pos, ElementalDragonEggBlock.HATCH, stage);
        }
        egg.advance(level, absolute, level.getBlockState(absolute), 1);
        witness.discard();
        helper.assertBlockNotPresent(egg, pos);
        DragonEntity dragon = helper.findOneEntity(ModEntities.DRAGONS.get(DragonType.FIRE).get());
        helper.assertTrue(dragon.getStage() == DragonStage.HATCHLING, "Geschlüpfter Drache ist kein Schlüpfling");
        helper.assertTrue(dragon.position().distanceTo(Vec3.atBottomCenterOf(absolute)) < 1.0, "Drache schlüpft nicht am Ei");
        helper.succeed();
    }

    /**
     * Geschlüpfte Drachen sind friedlich: Der Schlüpfling aus dem Ei gehört dem Spieler daneben und folgt ihm, ein Drache aus
     * dem Spawn-Ei ebenso; auch ausgewachsen greift er Spieler nie von sich aus an (auch keinen fremden), den eigenen Herrn
     * nicht einmal nach einem Versehen. Ohne Zeugen schlüpft auch nach einem Blitzschlag nichts.
     */
    private static void dragonHatchlingFriendly(GameTestHelper helper) {
        arenaFloor(helper);
        ServerLevel level = helper.getLevel();
        // Der Spieler lebt nur in diesem einen Augenblick (die Tests laufen nebeneinander – andere Eier sollen ihn nicht sehen)
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(new Vec3(6.5, 1.0, 6.5));
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        // 1) Ei mit einem Spieler daneben
        BlockPos pos = new BlockPos(4, 1, 4);
        ElementalDragonEggBlock egg = ModBlocks.DRAGON_EGGS.get(DragonType.ICE).get();
        helper.setBlock(pos.below(), Blocks.PACKED_ICE);
        helper.setBlock(pos, egg);
        BlockPos absolute = helper.absolutePos(pos);
        for (int i = 0; i < 4; i++) {
            egg.advance(level, absolute, level.getBlockState(absolute), 1);
        }
        // 2) Drache aus dem Spawn-Ei
        DragonEntity fromEgg = ModEntities.DRAGONS.get(DragonType.FIRE).get().spawn(level, helper.absolutePos(new BlockPos(7, 1, 3)),
                net.minecraft.world.entity.EntitySpawnReason.SPAWN_ITEM_USE);
        boolean eggTame = fromEgg != null && fromEgg.isTame() && fromEgg.isOwnedBy(player);
        java.util.List<DragonEntity> hatched = helper.getLevel().getEntitiesOfClass(DragonEntity.class,
                new net.minecraft.world.phys.AABB(absolute).inflate(2.0), d -> d.getType() == ModEntities.DRAGONS.get(DragonType.ICE).get());
        DragonEntity hatchling = hatched.isEmpty() ? null : hatched.get(0);
        boolean owned = hatchling != null && hatchling.isTame() && hatchling.isOwnedBy(player);
        boolean follows = hatchling != null && hatchling.getMode() == DragonEntity.MODE_FOLLOW;
        boolean spares = hatchling != null && !hatchling.canAttack(player);
        player.discard();
        helper.assertBlockNotPresent(egg, pos);
        helper.assertTrue(hatchling != null, "Kein Schlüpfling am Ei");
        helper.assertTrue(owned, "Schlüpfling gehört nicht dem Spieler daneben");
        helper.assertTrue(follows, "Schlüpfling folgt seinem Herrn nicht");
        helper.assertTrue(spares, "Schlüpfling dürfte seinen Herrn angreifen");
        helper.assertTrue(eggTame, "Drache aus dem Spawn-Ei gehört niemandem");
        // 3) Kein Drache sucht sich von sich aus Spieler als Ziel (es gibt keine wilden Drachen mehr)
        DragonEntity adult = helper.spawnWithNoFreeWill(ModEntities.DRAGONS.get(DragonType.EARTH).get(), new BlockPos(2, 1, 7));
        adult.applyStage(DragonStage.ADULT, true);
        boolean hunts = adult.targetSelector.getAvailableGoals().stream()
                .anyMatch(goal -> goal.getGoal() instanceof net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<?>
                        && !(goal.getGoal() instanceof DragonEntity.GuardGoal));
        helper.assertFalse(hunts, "Ein Drache ohne Herrn jagt Spieler");
        // 4) Blitzschlag ohne Zeugen: das Ei wartet kurz vor dem Schlüpfen (sofern wirklich niemand in der Nähe ist)
        BlockPos far = new BlockPos(1, 1, 1);
        ElementalDragonEggBlock storm = ModBlocks.DRAGON_EGGS.get(DragonType.LIGHTNING).get();
        helper.setBlock(far, storm);
        BlockPos stormAt = helper.absolutePos(far);
        boolean anyone = level.getNearestPlayer(stormAt.getX() + 0.5, stormAt.getY() + 0.5, stormAt.getZ() + 0.5,
                ElementalDragonEggBlock.WITNESS_RANGE, net.minecraft.world.entity.EntitySelector.NO_SPECTATORS) != null;
        for (int i = 0; i < 5; i++) {
            storm.advance(level, stormAt, level.getBlockState(stormAt), 1);
        }
        if (!anyone) {
            helper.assertBlockPresent(storm, far);
            helper.assertBlockProperty(far, ElementalDragonEggBlock.HATCH, 3);
        }
        helper.succeed();
    }

    /** Drachen wachsen in fünf Stufen; Größe, Leben und Fähigkeiten passen sich an. */
    private static void dragonGrowth(GameTestHelper helper) {
        arenaFloor(helper);
        DragonEntity dragon = helper.spawnWithNoFreeWill(ModEntities.DRAGONS.get(DragonType.ICE).get(), new BlockPos(4, 1, 4));
        float previousScale = 0;
        for (DragonStage stage : DragonStage.values()) {
            helper.assertTrue(dragon.getStage() == stage, "Erwartet Stufe " + stage + ", ist " + dragon.getStage());
            helper.assertTrue(Math.abs(dragon.getMaxHealth() - stage.maxHealth() * dragon.character().health()) < 0.01, "Leben in Stufe " + stage + ": " + dragon.getMaxHealth());
            helper.assertTrue(dragon.getScale() > previousScale, "Drache wird in Stufe " + stage + " nicht größer");
            helper.assertTrue(stage.rideable() == (stage.number() >= 4), "Reiten ab Stufe 4");
            previousScale = dragon.getScale();
            if (!stage.isLast()) {
                dragon.addGrowth(stage.growthTicks());
            }
        }
        helper.assertTrue(dragon.getHealth() == dragon.getMaxHealth(), "Drache ist nach dem Wachsen nicht geheilt");
        helper.succeed();
    }

    /** Füttern heilt und lässt den Drachen wachsen; Edelsteine zähmen wilde Schlüpflinge (mit etwas Glück). */
    private static void dragonFeeding(GameTestHelper helper) {
        arenaFloor(helper);
        DragonEntity dragon = helper.spawnWithNoFreeWill(ModEntities.DRAGONS.get(DragonType.NATURE).get(), new BlockPos(4, 1, 4));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        dragon.setHealth(4.0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DRAGON_FOOD.get(), 2));
        dragon.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(dragon.getHealth() > 4.0f, "Drachenfutter heilt nicht");
        helper.assertTrue(dragon.getGrowthProgress() > 0.0f, "Drachenfutter lässt den Drachen nicht wachsen");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "Drachenfutter wird nicht verbraucht");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.GEMSTONE.get(), 64));
        for (int i = 0; i < 64 && !dragon.isTame(); i++) {
            dragon.mobInteract(player, InteractionHand.MAIN_HAND);
        }
        helper.assertTrue(dragon.isTame() && dragon.isOwnedBy(player), "Edelsteine zähmen den Schlüpfling nicht");
        helper.succeed();
    }

    /** Der Feuerodem eines ausgewachsenen Drachen verletzt und entzündet ein Ziel vor ihm. */
    private static void dragonBreath(GameTestHelper helper) {
        arenaFloor(helper);
        DragonEntity dragon = helper.spawnWithNoFreeWill(ModEntities.DRAGONS.get(DragonType.FIRE).get(), new BlockPos(1, 1, 4));
        dragon.applyStage(DragonStage.ADOLESCENT, true);                                 // (sein Maul ist gut vier Blöcke vor ihm)
        dragon.snapTo(dragon.getX(), dragon.getY(), dragon.getZ(), -90.0f, 0.0f); // Blick nach +X
        dragon.setYBodyRot(-90.0f);
        dragon.setYHeadRot(-90.0f);
        var target = helper.spawnWithNoFreeWill(io.github.sirschrolli.kingdomsatwar.registry.ModEntities.FARM_PIG.get(), new BlockPos(7, 1, 4));
        helper.assertTrue(dragon.startBreath(null), "Odem startet nicht");
        dragon.setTarget(target);
        helper.succeedWhen(() -> {
            helper.assertTrue(target.getHealth() < target.getMaxHealth() || !target.isAlive(), "Ziel nimmt keinen Schaden");
            helper.assertTrue(target.getRemainingFireTicks() > 0 || !target.isAlive(), "Ziel brennt nicht");
        });
    }

    /**
     * Am Feldherrentisch heilt der Feldscher alle eigenen Verwundeten im Feldlager gegen ein paar Münzen (1 Bronze je 4
     * fehlende Leben, je Soldat aufgerundet) – fremde Soldaten und solche außerhalb des Lagers nicht; ist niemand
     * verwundet oder fehlt das Geld, geschieht nichts. Anwerben kann man am Tisch niemanden mehr.
     */
    private static void soldierRecruit(GameTestHelper helper) {
        arenaFloor(helper);
        BlockPos table = new BlockPos(4, 1, 4);
        helper.setBlock(table, ModBlocks.RECRUITMENT_TABLE.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 stand = helper.absoluteVec(new Vec3(4.5, 1, 1.5));
        player.snapTo(stand.x, stand.y, stand.z, 0.0f, 0.0f);
        BlockPos tablePos = helper.absolutePos(table);
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.army.Training.healAll(player, tablePos) == Recruitment.Result.NOTHING_TO_HEAL,
                "ohne Verwundete gibt es nichts zu heilen");
        SoldierEntity knight = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos(2, 1, 6));
        knight.setOwner(player);
        knight.setHealth(knight.getMaxHealth() - 10.0f);                     // 10 fehlen: 3 Bronze
        knight.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 400));
        SoldierEntity archer = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.ARCHER).get(), new BlockPos(6, 1, 6));
        archer.setOwner(player);
        archer.setHealth(archer.getMaxHealth() - 4.0f);                      // 4 fehlen: 1 Bronze
        SoldierEntity stranger = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get(), new BlockPos(4, 1, 7));
        stranger.setHealth(stranger.getMaxHealth() - 8.0f);                  // gehört niemandem: bleibt verwundet
        helper.assertValueEqual(io.github.sirschrolli.kingdomsatwar.army.Training.healCost(
                io.github.sirschrolli.kingdomsatwar.army.Training.camp(player, tablePos)), 4, "Lohn des Feldschers");
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.army.Training.healAll(player, tablePos) == Recruitment.Result.NOT_ENOUGH,
                "Heilen ohne Münzen muss scheitern");
        player.getInventory().add(new ItemStack(ModItems.SILVER_COIN.get(), 1));
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.army.Training.healAll(player, tablePos) == Recruitment.Result.HEALED,
                "Heilen klappt nicht");
        helper.assertValueEqual(io.github.sirschrolli.kingdomsatwar.economy.Coins.total(player), 9 - 4, "Münzen nach dem Heilen");
        helper.assertTrue(knight.getHealth() >= knight.getMaxHealth() - 0.01f && !knight.hasEffect(net.minecraft.world.effect.MobEffects.POISON),
                "der Ritter ist nicht geheilt");
        helper.assertTrue(archer.getHealth() >= archer.getMaxHealth() - 0.01f, "der Bogenschütze ist nicht geheilt");
        helper.assertTrue(stranger.getHealth() < stranger.getMaxHealth() - 1.0f, "ein fremder Soldat wurde geheilt");
        // zu weit weg
        player.snapTo(stand.x + 30, stand.y, stand.z, 0.0f, 0.0f);
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.army.Training.healAll(player, tablePos) == Recruitment.Result.TOO_FAR,
                "Heilen aus der Ferne muss scheitern");
        helper.succeed();
    }

    /** Ein Ritter besiegt einen Wüstenzombie, der ihm zu nahe kommt. */
    private static void soldierFights(GameTestHelper helper) {
        arenaFloor(helper);
        SoldierEntity knight = helper.spawn(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos(2, 1, 4));
        knight.equip();
        var husk = helper.spawn(io.github.sirschrolli.kingdomsatwar.registry.ModEntities.HUSK.get(), new BlockPos(6, 1, 4));
        helper.succeedWhen(() -> helper.assertTrue(!husk.isAlive(), "Der Zombie lebt noch"));
    }

    /** Soldaten verletzen weder ihren Besitzer noch einander; der Besitzer kann seine Soldaten nicht schlagen. */
    private static void soldierAllies(GameTestHelper helper) {
        arenaFloor(helper);
        ServerLevel level = helper.getLevel();
        Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
        SoldierEntity archer = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.ARCHER).get(), new BlockPos(2, 1, 2));
        SoldierEntity swordsman = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get(), new BlockPos(6, 1, 6));
        archer.setOwner(owner);
        swordsman.setOwner(owner);
        helper.assertTrue(archer.isAlliedTo(swordsman) && swordsman.isAlliedTo(owner), "Soldaten sind nicht verbündet");
        float health = swordsman.getHealth();
        swordsman.hurtServer(level, level.damageSources().mobAttack(archer), 6.0f);
        swordsman.hurtServer(level, level.damageSources().playerAttack(owner), 6.0f);
        helper.assertValueEqual(swordsman.getHealth(), health, "Leben des Schwertkämpfers nach Angriffen von Verbündeten");
        float ownerHealth = owner.getHealth();
        owner.hurtServer(level, level.damageSources().mobAttack(archer), 4.0f);
        helper.assertValueEqual(owner.getHealth(), ownerHealth, "Leben des Besitzers nach einem Treffer des eigenen Soldaten");
        var zombie = helper.spawnWithNoFreeWill(io.github.sirschrolli.kingdomsatwar.registry.ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 6));
        helper.assertTrue(swordsman.canAttack(zombie) && !swordsman.canAttack(archer), "Freund und Feind verwechselt");
        helper.succeed();
    }

    /** Wer Stellung halten soll, geht zu seinem Posten und bleibt dort. */
    private static void soldierHoldsPost(GameTestHelper helper) {
        arenaFloor(helper);
        SoldierEntity soldier = helper.spawn(ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get(), new BlockPos(1, 1, 1));
        BlockPos post = helper.absolutePos(new BlockPos(7, 1, 7));
        soldier.setMode(SoldierEntity.MODE_HOLD, post);
        helper.succeedWhen(() -> helper.assertTrue(soldier.blockPosition().closerThan(post, 1.6),
                "Soldat ist nicht an seinem Posten: " + soldier.blockPosition()));
    }

    /** Banditen haben eine Beute-Tabelle mit Smaragden. */
    private static void banditLoot(GameTestHelper helper) {
        var registries = helper.getLevel().getServer().reloadableRegistries();
        for (var type : List.of(ModEntities.BANDIT.get(), ModEntities.BANDIT_ARCHER.get())) {
            ResourceKey<LootTable> key = type.getDefaultLootTable().orElseThrow();
            helper.assertTrue(registries.getLootTable(key) != LootTable.EMPTY, "Beute fehlt: " + key.identifier());
        }
        helper.succeed();
    }

    /** Konterit-Rüstung macht schneller und federt Stürze ab (je Teil). */
    private static void konteritArmor(GameTestHelper helper) {
        arenaFloor(helper);
        var zombie = helper.spawnWithNoFreeWill(io.github.sirschrolli.kingdomsatwar.registry.ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 4));
        double speed = zombie.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double safeFall = zombie.getAttributeValue(Attributes.SAFE_FALL_DISTANCE);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.KONTERIT_HELMET.get()));
        zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.KONTERIT_CHESTPLATE.get()));
        zombie.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.KONTERIT_LEGGINGS.get()));
        zombie.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.KONTERIT_BOOTS.get()));
        helper.succeedWhen(() -> {
            helper.assertTrue(zombie.getAttributeValue(Attributes.MOVEMENT_SPEED) > speed * 1.15,
                    "Konterit macht nicht schneller: " + zombie.getAttributeValue(Attributes.MOVEMENT_SPEED));
            helper.assertTrue(zombie.getAttributeValue(Attributes.SAFE_FALL_DISTANCE) >= safeFall + 4.0,
                    "Konterit federt Stürze nicht ab");
            helper.assertTrue(zombie.getArmorValue() >= 15, "Konterit-Rüstung schützt zu wenig: " + zombie.getArmorValue());
        });
    }

    /** Der volle Satz Drachenschuppen schenkt die Kraft des Elements, ein unvollständiger nicht. */
    private static void scaleArmorSet(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var fire = ModItems.DRAGON_SCALE_ARMOR.get(DragonType.FIRE);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 3; i++) {
            player.setItemSlot(slots[i], new ItemStack(fire.get(i).get()));
        }
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.DRAGON_SCALE_ARMOR.get(DragonType.ICE).get(3).get()));
        helper.assertTrue(DragonScaleArmorItem.fullSet(player) == null, "Gemischter Satz zählt als voller Satz");
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(fire.get(3).get()));
        helper.assertTrue(DragonScaleArmorItem.fullSet(player) == DragonType.FIRE, "Voller Feuer-Satz nicht erkannt");
        DragonScaleArmorItem.applySetBonus(player, DragonType.FIRE);
        helper.assertTrue(player.hasEffect(MobEffects.FIRE_RESISTANCE), "Kein Feuerschutz durch den Feuer-Satz");
        // Eis-Schuppen schützen schon einzeln vor Pulverschnee-Frost
        var zombie = helper.spawnWithNoFreeWill(io.github.sirschrolli.kingdomsatwar.registry.ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 4));
        zombie.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.DRAGON_SCALE_ARMOR.get(DragonType.ICE).get(3).get()));
        helper.assertFalse(zombie.canFreeze(), "Eis-Schuppen schützen nicht vor Frost");
        helper.succeed();
    }

    /** Draconium-Waffen setzen das Ziel in Brand. */
    private static void draconiumIgnites(GameTestHelper helper) {
        arenaFloor(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var pig = helper.spawnWithNoFreeWill(io.github.sirschrolli.kingdomsatwar.registry.ModEntities.FARM_PIG.get(), new BlockPos(4, 1, 4));
        player.snapTo(pig.getX() - 1.5, pig.getY(), pig.getZ(), -90.0f, 0.0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DRACONIUM_SWORD.get()));
        player.attack(pig);
        helper.assertTrue(pig.getRemainingFireTicks() > 0, "Das Draconiumschwert entzündet nicht");
        helper.succeed();
    }

    /** Ausgewachsene, gezähmte Drachen tragen einen Panzer; Schlüpflinge nicht. */
    private static void dragonArmor(GameTestHelper helper) {
        arenaFloor(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        DragonEntity young = helper.spawnWithNoFreeWill(ModEntities.DRAGONS.get(DragonType.EARTH).get(), new BlockPos(2, 1, 2));
        young.tame(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STEEL_DRAGON_ARMOR.get()));
        young.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(young.getBodyArmorItem().isEmpty(), "Ein Schlüpfling darf keinen Panzer tragen");

        DragonEntity adult = helper.spawnWithNoFreeWill(ModEntities.DRAGONS.get(DragonType.EARTH).get(), new BlockPos(5, 1, 5));
        adult.applyStage(DragonStage.ADULT, false);
        adult.tame(player);
        int armorBefore = adult.getArmorValue();
        adult.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(adult.getBodyArmorItem().is(ModItems.STEEL_DRAGON_ARMOR.get()), "Drache trägt den Panzer nicht");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "Der Panzer wurde nicht aus der Hand genommen");
        helper.succeedWhen(() -> helper.assertTrue(adult.getArmorValue() >= armorBefore + 10,
                "Der Panzer schützt nicht: " + armorBefore + " -> " + adult.getArmorValue()));
    }

    /** Der Wyvernit-Gleiter trägt wie Elytren, die Krone bringt Glück. */
    private static void gliderAndCrown(GameTestHelper helper) {
        ItemStack glider = new ItemStack(ModItems.WYVERNIT_GLIDER.get());
        helper.assertTrue(LivingEntity.canGlideUsing(glider, EquipmentSlot.CHEST), "Mit dem Gleiter kann man nicht gleiten");
        helper.assertFalse(LivingEntity.canGlideUsing(glider, EquipmentSlot.LEGS), "Gleiter funktioniert im falschen Platz");
        ItemStack crown = new ItemStack(ModItems.GEMSTONE_CROWN.get());
        helper.assertTrue(crown.getAttributeModifiers().compute(Attributes.LUCK, 0.0, EquipmentSlot.HEAD) >= 2.0,
                "Die Krone bringt kein Glück");
        helper.assertTrue(crown.getAttributeModifiers().compute(Attributes.ARMOR, 0.0, EquipmentSlot.HEAD) >= 2.0,
                "Die Krone schützt nicht");
        helper.succeed();
    }

    /** Alle wilden Kreaturen erscheinen, leben und haben eine Beute-Tabelle. */
    private static void creaturesSpawn(GameTestHelper helper) {
        arenaFloor(helper);
        var registries = helper.getLevel().getServer().reloadableRegistries();
        List<net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob>> types = List.of(
                ModEntities.WILD_BOAR.get(), ModEntities.DEER.get(), ModEntities.GOOSE.get(), ModEntities.WILL_O_WISP.get(),
                ModEntities.CAVE_TROLL.get(), ModEntities.LINDWORM.get());
        List<net.minecraft.world.entity.Mob> mobs = new java.util.ArrayList<>();
        for (int i = 0; i < types.size(); i++) {
            var type = types.get(i);
            mobs.add(helper.spawnWithNoFreeWill(type, new BlockPos(1 + (i % 3) * 3, 1, 2 + (i / 3) * 4)));
            ResourceKey<LootTable> key = type.getDefaultLootTable().orElseThrow();
            helper.assertTrue(registries.getLootTable(key) != LootTable.EMPTY, "Beute fehlt: " + key.identifier());
        }
        helper.runAfterDelay(10, () -> {
            for (var mob : mobs) {
                helper.assertTrue(mob.isAlive(), mob.getType().getDescriptionId() + " lebt nicht mehr");
                helper.assertValueEqual(mob.getHealth(), mob.getMaxHealth(), "Leben von " + mob.getType().getDescriptionId());
            }
            helper.succeed();
        });
    }

    /** Ein angegriffenes Wildschwein greift den Angreifer an. */
    private static void boarRetaliates(GameTestHelper helper) {
        arenaFloor(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var boar = helper.spawn(ModEntities.WILD_BOAR.get(), new BlockPos(4, 1, 4));
        player.snapTo(boar.getX() + 2, boar.getY(), boar.getZ(), 90.0f, 0.0f);
        // erst nach ein paar Ticks angreifen (HurtByTargetGoal vergleicht den Zeitpunkt des Treffers)
        helper.runAfterDelay(5, () -> boar.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1.0f));
        helper.succeedWhen(() -> {
            helper.assertTrue(boar.getTarget() == player, "Das Wildschwein wehrt sich nicht");
            helper.assertTrue(boar.isCharging(), "Das Wildschwein stürmt nicht los");
        });
    }

    /** Ein Lindwurm jagt Tiere. */
    private static void lindwormHunts(GameTestHelper helper) {
        arenaFloor(helper);
        var lindworm = helper.spawn(ModEntities.LINDWORM.get(), new BlockPos(2, 1, 4));
        var pig = helper.spawnWithNoFreeWill(io.github.sirschrolli.kingdomsatwar.registry.ModEntities.FARM_PIG.get(), new BlockPos(5, 1, 4));
        helper.succeedWhen(() -> helper.assertTrue(pig.getHealth() < pig.getMaxHealth() || !pig.isAlive(),
                "Der Lindwurm greift das Schwein nicht an"));
    }

    /** Höhlentrolle und Soldaten bekämpfen sich. */
    private static void trollFightsSoldiers(GameTestHelper helper) {
        arenaFloor(helper);
        var troll = helper.spawn(ModEntities.CAVE_TROLL.get(), new BlockPos(2, 1, 4));
        SoldierEntity soldier = helper.spawn(ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get(), new BlockPos(6, 1, 4));
        soldier.equip();
        helper.succeedWhen(() -> helper.assertTrue(soldier.getHealth() < soldier.getMaxHealth() || troll.getHealth() < troll.getMaxHealth(),
                "Troll und Soldat kämpfen nicht"));
    }

    /**
     * Drachen-Boss: unverwundbar beim Erwachen, danach kämpfbereit; Schaden von Nicht-Spielern zählt nur zum Teil,
     * Treffer am Kopf zählen mehr; nach dem Todesstoß folgt die Todesanimation, dann liegt das Ei im Nest.
     */
    private static void dragonBossLifecycle(GameTestHelper helper) {
        arenaFloor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos homeRel = new BlockPos(4, 1, 4);
        BlockPos home = helper.absolutePos(homeRel);
        // Der Boss erwacht über den Nestkern unter seinem Nest
        BlockPos corePos = home.below(7);
        level.setBlock(corePos, ModBlocks.DRAGON_LAIR_CORE.get().defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
        var core = (io.github.sirschrolli.kingdomsatwar.block.entity.DragonLairCoreBlockEntity) level.getBlockEntity(corePos);
        helper.assertTrue(core != null, "Nestkern ohne Blockobjekt");
        core.setup(DragonType.FIRE, home);
        var boss = core.awaken(level);
        helper.assertTrue(boss != null, "Boss lässt sich nicht erzeugen");
        helper.assertTrue(corePos.equals(boss.getLairCore()), "Boss kennt seinen Nestkern nicht");
        helper.assertTrue(core.phase() == io.github.sirschrolli.kingdomsatwar.world.LairRecords.Phase.AWAKE, "Nest ist nicht erwacht");
        helper.assertTrue(boss.getBossState() == io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity.State.AWAKENING,
                "Boss erwacht nicht");
        helper.assertFalse(boss.hurtServer(level, level.damageSources().magic(), 10.0f), "Boss ist beim Erwachen verwundbar");
        int awake = boss.awakeningTicks() + 5;
        helper.runAfterDelay(awake, () -> {
            helper.assertTrue(boss.getBossState() == io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity.State.FIGHT,
                    "Boss ist nach dem Erwachen nicht kampfbereit: " + boss.getBossState());
            helper.assertTrue(Math.abs(boss.getY() - home.getY()) < 1.5, "Boss ist nicht aus dem Nest gestiegen: " + boss.getY());
            float before = boss.getHealth();
            boss.hurtServer(level, level.damageSources().magic(), 50.0f);
            float body = before - boss.getHealth();
            // über der Grenze von 1.024 Lebenspunkten (auf „Schwer“ 1.170) zählt jeder Treffer entsprechend weniger
            float expected = 50.0f * io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity.NPC_DAMAGE_FACTOR
                    * io.github.sirschrolli.kingdomsatwar.entity.boss.BossHealth.scale(boss);
            helper.assertTrue(Math.abs(body - expected) < 0.6f, "Schaden ohne Spieler sollte gemindert sein: " + body + " statt " + expected);
            before = boss.getHealth();
            boss.bossParts()[0].hurtServer(level, level.damageSources().magic(), 50.0f);
            float head = before - boss.getHealth();
            helper.assertTrue(head > body * 1.3f, "Kopftreffer zählen nicht mehr: " + head + " / " + body);
            boss.bossParts()[0].discard();
            helper.assertFalse(boss.bossParts()[0].isRemoved(), "Trefferzone lässt sich einzeln entfernen");
            boss.setHealth(1.0f);
            boss.hurtServer(level, level.damageSources().magic(), 50.0f);
            helper.assertTrue(boss.isDeadOrDying(), "Boss stirbt nicht");
        });
        helper.runAfterDelay(awake + io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity.DEATH_TICKS + 10, () -> {
            helper.assertTrue(boss.isRemoved(), "Boss wurde nach der Todesanimation nicht entfernt");
            helper.assertBlockPresent(ModBlocks.DRAGON_EGGS.get(DragonType.FIRE).get(), homeRel);
            helper.assertTrue(core.phase() == io.github.sirschrolli.kingdomsatwar.world.LairRecords.Phase.DEFEATED,
                    "Nest ist nach dem Sieg nicht besiegt: " + core.phase());
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.world.LairRecords.of(level).isDefeated(DragonType.FIRE),
                    "Die Welt weiß nichts vom Sieg");
            core.reset(level);
            helper.assertFalse(io.github.sirschrolli.kingdomsatwar.world.LairRecords.of(level).isDefeated(DragonType.FIRE),
                    "Nest lässt sich nicht zurücksetzen");
            level.setBlock(corePos, Blocks.STONE.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
            helper.succeed();
        });
    }

    /**
     * Drachen-Boss als echter Boss: Nester wecken ihn erst aus nächster Nähe (höchstens fünf Blöcke vom schlafenden
     * Drachen); je mehr Schaden er nimmt, desto härter und schneller schlägt er zu; beim Phasenwechsel bäumt er sich auf
     * und ist dabei kurz unverwundbar.
     */
    private static void dragonBossRage(GameTestHelper helper) {
        arenaFloor(helper);
        ServerLevel level = helper.getLevel();
        // Weckabstand: Rand des schlafenden Drachen + 5 Blöcke
        BlockPos center = helper.absolutePos(new BlockPos(4, 1, 4));
        for (DragonType element : DragonType.values()) {
            double r = io.github.sirschrolli.kingdomsatwar.block.entity.DragonLairCoreBlockEntity.sleepRadius(element)
                    + io.github.sirschrolli.kingdomsatwar.block.entity.DragonLairCoreBlockEntity.WAKE_DISTANCE;
            double cx = center.getX() + 0.5;
            double cz = center.getZ() + 0.5;
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.block.entity.DragonLairCoreBlockEntity.wakes(element, center,
                    cx + r - 0.5, center.getY() + 1, cz), "Weckt nicht in Reichweite: " + element);
            helper.assertFalse(io.github.sirschrolli.kingdomsatwar.block.entity.DragonLairCoreBlockEntity.wakes(element, center,
                    cx + r + 1.0, center.getY() + 1, cz), "Weckt schon im Vorbeigehen: " + element);
        }
        var boss = io.github.sirschrolli.kingdomsatwar.registry.ModEntities.bossType(DragonType.FIRE)
                .create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        helper.assertTrue(boss != null, "Boss lässt sich nicht erzeugen");
        boss.snapTo(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 0.0f, 0.0f);
        level.addFreshEntity(boss);
        boss.devPose(io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity.MoveMode.GROUND);
        helper.assertTrue(Math.abs(boss.damageMultiplier() - 1.0f) < 1e-3, "Ungereizt schon verstärkt: " + boss.damageMultiplier());
        float max = boss.getMaxHealth();
        boss.setHealth(max * 0.5f);
        helper.assertTrue(boss.rage() > 0.45f && boss.damageMultiplier() > 1.25f && boss.tempo() > 1.15f,
                "Wut wirkt nicht: " + boss.rage() + " / " + boss.damageMultiplier() + " / " + boss.tempo());
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(boss.getPhase() == 2, "Phase 2 beginnt nicht: " + boss.getPhase());
            helper.assertTrue(boss.isInTransition(), "Kein Aufbäumen beim Phasenwechsel");
            float before = boss.getHealth();
            helper.assertFalse(boss.hurtServer(level, level.damageSources().magic(), 20.0f), "Im Aufbäumen verwundbar");
            helper.assertTrue(boss.getHealth() == before, "Im Aufbäumen Schaden genommen");
        });
        helper.runAfterDelay(io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity.TRANSITION_TICKS + 10, () -> {
            helper.assertFalse(boss.isInTransition(), "Aufbäumen endet nicht");
            float before = boss.getHealth();
            boss.hurtServer(level, level.damageSources().magic(), 20.0f);
            helper.assertTrue(boss.getHealth() < before, "Nach dem Aufbäumen unverwundbar");
            boss.discard();
            helper.succeed();
        });
    }

    /**
     * Drachenkompass: richtet sich auf ein Nest aus (Nadel über lodestone_tracker, Farbe des Elements, Ziel), und die
     * Abstandsregel der kleinen Bauwerke lässt je Feld genau einen Chunk zu.
     */
    private static void dragonCompass(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack stack = new ItemStack(ModItems.DRAGON_COMPASS.get());
        io.github.sirschrolli.kingdomsatwar.item.DragonCompassItem.aim(stack, level, DragonType.ICE, new net.minecraft.world.level.ChunkPos(20, -5));
        var target = stack.get(io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents.COMPASS_TARGET.get());
        helper.assertTrue(target != null && target.element() == DragonType.ICE && !target.defeated(), "Falsches Ziel: " + target);
        var tracker = stack.get(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER);
        helper.assertTrue(tracker != null && !tracker.tracked() && tracker.target().isPresent(), "Nadel ohne Ziel");
        var pos = tracker.target().get();
        helper.assertTrue(pos.dimension() == Level.OVERWORLD && pos.pos().getX() == 20 * 16 + 8 && pos.pos().getZ() == -5 * 16 + 8,
                "Nadel zeigt woandershin: " + pos);
        var color = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA);
        helper.assertTrue(color != null && Integer.valueOf(DragonType.ICE.color()).equals(color.getColor(0)), "Edelstein nicht in Eisfarbe");
        // Abstandsregel: in einem Feld von 14×14 Chunks genau ein möglicher Chunk, nie in den letzten 6 Reihen
        for (int region = 0; region < 4; region++) {
            int found = 0;
            for (int x = 0; x < 14; x++) {
                for (int z = 0; z < 14; z++) {
                    int cx = region * 14 + x;
                    int cz = -region * 14 + z;
                    if (io.github.sirschrolli.kingdomsatwar.worldgen.SpacedPlacement.isGridChunk(1234L, 99, cx, cz, 14, 6)) {
                        found++;
                        helper.assertTrue(x < 8 && z < 8, "Bauwerks-Chunk zu nah am nächsten Feld: " + x + "/" + z);
                    }
                }
            }
            helper.assertTrue(found == 1, "Feld " + region + " hat " + found + " mögliche Chunks");
        }
        helper.succeed();
    }

    /**
     * Siegelkreis: Der Grundriss passt zusammen (Sockel ↔ Mitte, Monolithen im Sechseck, 25 verschiedene Platten), ein
     * erwachender Monolith lässt nur die Runen seines Elements leuchten und füllt den Sockel, und Siegel, Fortschritt und
     * Chronik überstehen Speichern und Netz unverändert.
     */
    private static void sealCircle(GameTestHelper helper) {
        arenaFloor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos origin = new BlockPos(1000, 64, -2000);
        java.util.Set<BlockPos> monoliths = new java.util.HashSet<>();
        for (DragonType element : DragonType.values()) {
            BlockPos socket = io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLayout.socket(origin, element);
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLayout.centerFromSocket(socket, element).equals(origin),
                    "Mitte aus dem Sockel falsch: " + element);
            BlockPos m = io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLayout.monolith(origin, element);
            double d = Math.sqrt(m.distSqr(origin));
            helper.assertTrue(Math.abs(d - io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLayout.MONOLITH_RADIUS) < 1.0,
                    "Monolith nicht auf dem Kreis: " + element + " " + d);
            Direction in = io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLayout.inward(element);
            helper.assertTrue((origin.getX() - m.getX()) * in.getStepX() + (origin.getZ() - m.getZ()) * in.getStepZ() > 0,
                    "Sockel zeigt nicht zur Mitte: " + element);
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLayout.inlays(origin, element).size() >= 6,
                    "Zu wenige Bodenzeichen: " + element);
            monoliths.add(m);
        }
        helper.assertTrue(monoliths.size() == 6, "Monolithen fallen zusammen");
        java.util.Set<Integer> parts = new java.util.HashSet<>();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                parts.add(io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLayout.platePart(dx, dz));
            }
        }
        helper.assertTrue(parts.size() == 25 && java.util.Collections.min(parts) == 0 && java.util.Collections.max(parts) == 24,
                "Siegelplatten falsch nummeriert");

        // Ein Monolith erwacht (nachgebaut mitten in der Arena)
        DragonType fire = DragonType.FIRE;
        BlockPos m = helper.absolutePos(new BlockPos(5, 0, 5));
        BlockPos center = m.subtract(io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLayout.monolith(BlockPos.ZERO, fire));
        Direction in = io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLayout.inward(fire);
        BlockState rune = ModBlocks.SEAL_RUNE.get().defaultBlockState().setValue(io.github.sirschrolli.kingdomsatwar.block.SealMarkBlock.ELEMENT, fire);
        for (int y = 4; y <= 7; y++) {
            level.setBlock(m.relative(in).above(y), rune, Block.UPDATE_ALL);
        }
        BlockPos foreign = m.above(5);
        level.setBlock(foreign, rune.setValue(io.github.sirschrolli.kingdomsatwar.block.SealMarkBlock.ELEMENT, DragonType.ICE), Block.UPDATE_ALL);
        BlockPos socket = io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLayout.socket(center, fire);
        level.setBlock(socket, ModBlocks.SEAL_SOCKET.get().defaultBlockState()
                .setValue(io.github.sirschrolli.kingdomsatwar.block.SealSocketBlock.ELEMENT, fire)
                .setValue(io.github.sirschrolli.kingdomsatwar.block.SealSocketBlock.FACING, in), Block.UPDATE_ALL);
        io.github.sirschrolli.kingdomsatwar.world.SealCircle.light(level, center, fire);
        for (int y = 4; y <= 7; y++) {
            helper.assertTrue(level.getBlockState(m.relative(in).above(y)).getValue(io.github.sirschrolli.kingdomsatwar.block.SealMarkBlock.LIT),
                    "Rune des Feuers leuchtet nicht (Höhe " + y + ")");
        }
        helper.assertFalse(level.getBlockState(foreign).getValue(io.github.sirschrolli.kingdomsatwar.block.SealMarkBlock.LIT),
                "Fremde Rune leuchtet mit");
        helper.assertTrue(level.getBlockState(socket).getValue(io.github.sirschrolli.kingdomsatwar.block.SealSocketBlock.FILLED),
                "Sockel nicht gefüllt");

        // Speichern und Netz
        io.github.sirschrolli.kingdomsatwar.world.SealState seal = new io.github.sirschrolli.kingdomsatwar.world.SealState();
        seal.insert(fire);
        seal.setCenter(origin);
        var sealTag = io.github.sirschrolli.kingdomsatwar.world.SealState.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, seal).getOrThrow();
        var sealBack = io.github.sirschrolli.kingdomsatwar.world.SealState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, sealTag).getOrThrow();
        helper.assertTrue(sealBack.isInserted(fire) && !sealBack.isInserted(DragonType.ICE) && origin.equals(sealBack.center())
                && !sealBack.isBreaking() && !sealBack.isBroken(), "Siegel falsch gespeichert: " + sealTag);
        io.github.sirschrolli.kingdomsatwar.story.StoryProgress progress = new io.github.sirschrolli.kingdomsatwar.story.StoryProgress();
        progress.set(io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.RECRUITED);
        progress.discover(DragonType.WATER);
        progress.setLastCard(3);
        var progressTag = io.github.sirschrolli.kingdomsatwar.story.StoryProgress.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, progress)
                .getOrThrow();
        var progressBack = io.github.sirschrolli.kingdomsatwar.story.StoryProgress.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, progressTag)
                .getOrThrow();
        helper.assertTrue(progressBack.has(io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.RECRUITED)
                && !progressBack.has(io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag.FOUND_CIRCLE)
                && progressBack.hasDiscovered(DragonType.WATER) && progressBack.lastCard() == 3, "Fortschritt falsch gespeichert: " + progressTag);
        var data = new io.github.sirschrolli.kingdomsatwar.story.ChronicleData(4, progress.flagBits(), 1, false,
                new io.github.sirschrolli.kingdomsatwar.story.ChronicleData.Place(2, 340),
                io.github.sirschrolli.kingdomsatwar.story.ChronicleData.Place.NONE, 0, List.of(
                        new io.github.sirschrolli.kingdomsatwar.story.ChronicleData.Dragon(fire, 2, true, true,
                                new io.github.sirschrolli.kingdomsatwar.story.ChronicleData.Place(
                                        io.github.sirschrolli.kingdomsatwar.story.ChronicleData.HERE, 10)),
                        new io.github.sirschrolli.kingdomsatwar.story.ChronicleData.Dragon(DragonType.ICE, 0, false, false,
                                io.github.sirschrolli.kingdomsatwar.story.ChronicleData.Place.NONE)));
        net.minecraft.network.RegistryFriendlyByteBuf buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),
                level.registryAccess());
        io.github.sirschrolli.kingdomsatwar.story.ChronicleData.STREAM_CODEC.encode(buf, data);
        var copy = io.github.sirschrolli.kingdomsatwar.story.ChronicleData.STREAM_CODEC.decode(buf);
        helper.assertTrue(copy.equals(data), "Chronik übers Netz verändert: " + copy);
        helper.assertTrue(copy.current() == io.github.sirschrolli.kingdomsatwar.story.Chapter.DRAGON_2 && copy.insertedCount() == 1,
                "Kapitel oder Splitterzahl falsch");
        helper.succeed();
    }

    /**
     * Sitzmöbel: Ein Klick setzt den Spieler mit Blick nach vorn auf den Stuhl, ein zweiter findet dort keinen Platz,
     * auf dem Thron sitzt auch ein Ritter. Wird der Stuhl abgebaut, steht der Spieler wieder auf.
     */
    private static void furnitureSeats(GameTestHelper helper) {
        arenaFloor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos chair = new BlockPos(2, 1, 2);
        helper.setBlock(chair, ModBlocks.OAK_CHAIR.get().defaultBlockState().setValue(SeatBlock.FACING, Direction.SOUTH));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.snapTo(helper.absoluteVec(new Vec3(2.5, 1, 4.5)));
        helper.useBlock(chair, player);
        helper.assertTrue(player.getVehicle() instanceof SeatEntity, "Spieler sitzt nicht auf dem Stuhl");
        helper.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(player.getYRot() - Direction.SOUTH.toYRot())) < 1.0f,
                "Spieler schaut nicht nach vorn");
        double seatTop = helper.absolutePos(chair).getY() + 9.0 / 16.0;
        helper.assertTrue(Math.abs(player.getY() + 0.6 - seatTop) < 0.05, "Spieler sitzt nicht auf der Sitzfläche: " + player.getY());

        SoldierEntity knight = helper.spawn(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos(5, 1, 5));
        knight.setNoAi(true);
        helper.assertFalse(SeatEntity.sit(level, helper.absolutePos(chair), 9.0 / 16.0, Direction.SOUTH, knight),
                "Zwei sitzen auf demselben Stuhl");
        BlockPos throne = new BlockPos(6, 1, 2);
        helper.setBlock(throne, ModBlocks.THRONE.get());
        SeatBlock throneBlock = ModBlocks.THRONE.get();
        helper.assertTrue(SeatEntity.sit(level, helper.absolutePos(throne), throneBlock.seatHeight(), Direction.NORTH, knight),
                "Der Ritter kann sich nicht auf den Thron setzen");

        helper.destroyBlock(chair);
        helper.runAfterDelay(3, () -> {
            helper.assertFalse(player.isPassenger(), "Spieler sitzt noch, obwohl der Stuhl abgebaut ist");
            helper.assertTrue(knight.isPassenger(), "Der Ritter ist vom Thron gefallen");
            helper.assertTrue(level.getEntitiesOfClass(SeatEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(chair))).isEmpty(),
                    "Der Sitz des abgebauten Stuhls ist nicht verschwunden");
            helper.succeed();
        });
    }

    /**
     * Einrichtung: Tische verbinden sich zur Tafel, der Kronleuchter fällt ohne Halt herunter, Zinnen bilden
     * Zahn und Scharte quer zur Blickrichtung, Burgtür und Fensterläden lassen sich öffnen.
     */
    private static void decorBlocks(GameTestHelper helper) {
        arenaFloor(helper);
        ServerLevel level = helper.getLevel();
        // Tafel aus zwei Tischen: Beine nur an den äußeren Ecken
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        placeWithHand(helper, player, ModBlocks.OAK_TABLE.get(), new BlockPos(2, 0, 2));
        placeWithHand(helper, player, ModBlocks.OAK_TABLE.get(), new BlockPos(3, 0, 2));
        BlockState west = helper.getBlockState(new BlockPos(2, 1, 2));
        BlockState east = helper.getBlockState(new BlockPos(3, 1, 2));
        helper.assertTrue(west.is(ModBlocks.OAK_TABLE.get()) && west.getValue(TableBlock.EAST) && !west.getValue(TableBlock.WEST),
                "Linker Tisch ist nicht mit dem rechten verbunden: " + west);
        helper.assertTrue(east.getValue(TableBlock.WEST) && !east.getValue(TableBlock.EAST),
                "Rechter Tisch ist nicht mit dem linken verbunden: " + east);

        // Kronleuchter hängt an der Decke und fällt ohne sie herunter
        BlockPos ceiling = new BlockPos(6, 4, 6);
        helper.setBlock(ceiling, Blocks.OAK_PLANKS);
        helper.setBlock(ceiling.below(), ModBlocks.CHANDELIER.get());
        helper.assertTrue(helper.getBlockState(ceiling.below()).canSurvive(level, helper.absolutePos(ceiling.below())),
                "Kronleuchter hält nicht an der Decke");
        helper.setBlock(ceiling, Blocks.AIR);
        helper.assertBlockNotPresent(ModBlocks.CHANDELIER.get(), ceiling.below());

        // Zinnen: Mauerzahn über die volle Tiefe, Scharte an den Seiten
        BlockState battlement = ModBlocks.MEDIEVAL_STONE_BATTLEMENT.get().defaultBlockState().setValue(BattlementBlock.FACING, Direction.NORTH);
        var shape = battlement.getShape(level, BlockPos.ZERO);
        helper.assertTrue(contains(shape, 0.5, 0.75, 0.05) && contains(shape, 0.5, 0.75, 0.95), "Mauerzahn fehlt");
        helper.assertTrue(!contains(shape, 0.1, 0.75, 0.5) && contains(shape, 0.1, 0.25, 0.5), "Scharte fehlt");
        var turned = battlement.setValue(BattlementBlock.FACING, Direction.EAST).getShape(level, BlockPos.ZERO);
        helper.assertTrue(contains(turned, 0.05, 0.75, 0.5) && !contains(turned, 0.5, 0.75, 0.1), "Gedrehte Zinne falsch");

        // Burgtür und Fensterläden öffnen sich per Hand
        Player hand = helper.makeMockPlayer(GameType.SURVIVAL);
        placeWithHand(helper, hand, ModBlocks.CASTLE_DOOR.get(), new BlockPos(1, 0, 6));
        helper.assertBlockPresent(ModBlocks.CASTLE_DOOR.get(), new BlockPos(1, 2, 6));
        helper.useBlock(new BlockPos(1, 1, 6), hand);
        helper.assertTrue(helper.getBlockState(new BlockPos(1, 1, 6)).getValue(net.minecraft.world.level.block.DoorBlock.OPEN),
                "Burgtür öffnet sich nicht");
        helper.setBlock(new BlockPos(3, 1, 6), ModBlocks.GREEN_SHUTTERS.get());
        helper.useBlock(new BlockPos(3, 1, 6), hand);
        helper.assertTrue(helper.getBlockState(new BlockPos(3, 1, 6)).getValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN),
                "Fensterladen öffnet sich nicht");
        helper.succeed();
    }

    /**
     * Festmahl: vier Portionen, dann ist es aufgegessen. Bier, Wein und Met wirken und lassen die Flasche übrig.
     * Die Mondblume leuchtet.
     */
    private static void drinksAndFeast(GameTestHelper helper) {
        arenaFloor(helper);
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getFoodData().setFoodLevel(0);
        BlockPos feast = new BlockPos(2, 1, 2);
        helper.setBlock(feast, ModBlocks.FEAST.get());
        for (int i = 0; i < FeastBlock.SERVINGS; i++) {
            helper.assertBlockPresent(ModBlocks.FEAST.get(), feast);
            helper.useBlock(feast, player);
        }
        helper.assertBlockNotPresent(ModBlocks.FEAST.get(), feast);
        helper.assertTrue(player.getFoodData().getFoodLevel() == 20, "Festmahl macht nicht satt: " + player.getFoodData().getFoodLevel());

        java.util.Map<Item, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> drinks = java.util.Map.of(
                ModItems.ALE.get(), MobEffects.STRENGTH, ModItems.WINE.get(), MobEffects.REGENERATION,
                ModItems.MEAD.get(), MobEffects.ABSORPTION);
        drinks.forEach((drink, effect) -> {
            ItemStack rest = new ItemStack(drink).finishUsingItem(level, player);
            helper.assertTrue(player.hasEffect(effect), drink + " wirkt nicht");
            helper.assertTrue(rest.is(Items.GLASS_BOTTLE), drink + " lässt keine leere Flasche übrig, sondern " + rest);
        });
        helper.assertTrue(ModBlocks.MOONFLOWER.get().defaultBlockState().getLightEmission(level, BlockPos.ZERO) > 0, "Mondblume leuchtet nicht");
        helper.succeed();
    }

    /**
     * Aetherit-Stab: Der Aether-Blitz trifft das anvisierte Ziel, Frost verlangsamt, der Erdstoß verletzt Feinde,
     * aber nicht den eigenen Wolf, Natur heilt, die Woge schenkt Wasseratmung, Feuer und Blitz erscheinen. Höhere
     * Stufen sind stärker. Ein neuer Stab kennt nur den Aether-Blitz; gewählt werden kann nur, was er gelernt hat. Der
     * Stab ist unzerstörbar; der gewählte Zauber hat seine eigene Abklingzeit – ein anderer Zauber ist sofort bereit.
     */
    private static void staffSpells(GameTestHelper helper) {
        arenaFloor(helper);
        ServerLevel level = helper.getLevel();
        Player mage = helper.makeMockPlayer(GameType.SURVIVAL);
        mage.snapTo(helper.absoluteVec(new Vec3(4.5, 1, 1.5)), 0.0f, 8.0f);            // Blick nach Süden
        var golem = helper.spawn(ModEntities.IRON_GOLEM.get(), new BlockPos(4, 1, 5));   // vorn: Blitz und Frost
        golem.setNoAi(true);
        var flank = helper.spawn(ModEntities.IRON_GOLEM.get(), new BlockPos(8, 1, 1));   // seitlich: Erdstoß
        flank.setNoAi(true);
        var wolf = helper.spawn(ModEntities.WOLF.get(), new BlockPos(6, 1, 2));
        wolf.setNoAi(true);
        wolf.tame(mage);

        float health = golem.getHealth();
        helper.assertTrue(Spell.AETHER_BOLT.cast(level, mage) && golem.getHealth() < health, "Der Aether-Blitz trifft nicht");
        helper.assertTrue(flank.getHealth() == flank.getMaxHealth(), "Der Aether-Blitz trifft auch daneben");
        // Stufe III trifft härter als Stufe I (Schaden je Stufe: 100 %, 135 %, 170 %)
        golem.setHealth(golem.getMaxHealth());
        golem.setInvulnerableTime(0);
        Spell.AETHER_BOLT.cast(level, mage, 1);
        float lost1 = golem.getMaxHealth() - golem.getHealth();
        golem.setHealth(golem.getMaxHealth());
        golem.setInvulnerableTime(0);
        Spell.AETHER_BOLT.cast(level, mage, 3);
        float lost3 = golem.getMaxHealth() - golem.getHealth();
        helper.assertTrue(lost3 > lost1 * 1.4f, "Stufe III ist nicht stärker: " + lost1 + " / " + lost3);
        Spell.ICE.cast(level, mage);
        helper.assertTrue(golem.hasEffect(MobEffects.SLOWNESS) && !flank.hasEffect(MobEffects.SLOWNESS),
                "Frosthauch trifft nicht (nur) den Kegel vor dem Zaubernden");
        float wolfHealth = wolf.getHealth();
        Spell.EARTH.cast(level, mage);
        helper.assertTrue(flank.getHealth() < flank.getMaxHealth(), "Erdstoß trifft den Golem nicht");
        helper.assertTrue(wolf.getHealth() == wolfHealth, "Erdstoß verletzt den eigenen Wolf");
        Spell.NATURE.cast(level, mage, 2);
        helper.assertTrue(mage.hasEffect(MobEffects.REGENERATION) && wolf.hasEffect(MobEffects.REGENERATION), "Natur heilt nicht");
        helper.assertTrue(mage.hasEffect(MobEffects.ABSORPTION), "Natur Stufe II gibt keinen Schild");
        Spell.WATER.cast(level, mage);
        helper.assertTrue(mage.hasEffect(MobEffects.WATER_BREATHING), "Woge schenkt keine Wasseratmung");
        Spell.FIRE.cast(level, mage, 2);
        helper.assertTrue(level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.magic.fx.SpellProjectile.class,
                mage.getBoundingBox().inflate(4)).size() == 3, "Feuer Stufe II schießt nicht drei Feuerblitze");

        // Der Stab: zuerst nur der Aether-Blitz; gelernte Zauber lassen sich wählen, ungelernte nicht
        ItemStack staff = new ItemStack(ModItems.AETHERIT_STAFF.get());
        helper.assertTrue(KnownSpells.of(staff).equals(KnownSpells.DEFAULT), "Neuer Stab kennt mehr als den Aether-Blitz");
        AetheritStaffItem.setSpells(staff, KnownSpells.DEFAULT.withLevel(Spell.LIGHTNING, 2));
        helper.assertTrue(!AetheritStaffItem.select(staff, Spell.FIRE), "Ungelernter Zauber lässt sich wählen");
        helper.assertTrue(AetheritStaffItem.select(staff, Spell.LIGHTNING) && KnownSpells.of(staff).selected() == Spell.LIGHTNING,
                "Gelernter Zauber lässt sich nicht wählen");
        var cooldown = staff.get(net.minecraft.core.component.DataComponents.USE_COOLDOWN);
        helper.assertTrue(cooldown != null && cooldown.cooldownGroup().equals(java.util.Optional.of(Spell.LIGHTNING.cooldownGroup()))
                && cooldown.ticks() == Spell.LIGHTNING.cooldown(2), "Abklingzeit des Stabs passt nicht zum gewählten Zauber");
        mage.setItemInHand(InteractionHand.MAIN_HAND, staff);
        helper.assertTrue(AetheritStaffItem.cast(level, mage, staff, 0.0f), "Blitzschlag gelingt nicht");
        helper.assertTrue(!staff.isDamageableItem() && staff.getDamageValue() == 0, "Der unzerstörbare Stab nutzt sich ab");
        helper.assertTrue(mage.getCooldowns().isOnCooldown(staff), "Blitzschlag hat keine Abklingzeit");
        helper.assertTrue(!level.getEntitiesOfClass(net.minecraft.world.entity.LightningBolt.class, golem.getBoundingBox().inflate(3)).isEmpty(),
                "Kein Blitz am Ziel");
        AetheritStaffItem.select(staff, Spell.AETHER_BOLT);
        helper.assertTrue(!mage.getCooldowns().isOnCooldown(staff), "Der Aether-Blitz teilt sich die Abklingzeit mit dem Blitzschlag");
        // Speichern und Laden der gelernten Zauber
        KnownSpells spells = KnownSpells.of(staff);
        var tag = KnownSpells.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, spells).getOrThrow();
        helper.assertTrue(KnownSpells.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow().equals(spells),
                "Gelernte Zauber gehen beim Speichern verloren");
        helper.succeed();
    }

    /**
     * Bauwerke: In der Mitte von Pyrrhons Vulkankrater liegt der Lavasee mit dem Nestkern darunter; eine Burgruine hat
     * Mauern aus Mod-Steinen und eine Truhe mit Beute. Banditen werden für den Test gleich entfernt.
     */
    private static void structuresGenerate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var generator = level.getChunkSource().getGenerator();
        BlockPos center = helper.absolutePos(new BlockPos(4, 1, 4));
        flatGround(helper);
        // Mitte des Vulkankraters (nur der Teil über der Arena wird gebaut): Lavasee, Basalt, Nestkern darunter
        var lairCenter = center.below(1);
        var area = new net.minecraft.world.level.levelgen.structure.BoundingBox(center.getX() - 4, center.getY() - 10, center.getZ() - 4,
                center.getX() + 4, center.getY() + 12, center.getZ() + 4);
        new io.github.sirschrolli.kingdomsatwar.worldgen.lair.DragonLairPiece(DragonType.FIRE, lairCenter, 7L)
                .postProcess(level, level.structureManager(), generator, RandomSource.create(7), area,
                        net.minecraft.world.level.ChunkPos.containing(center), lairCenter);
        helper.assertTrue(level.getBlockState(lairCenter.below(2)).is(Blocks.LAVA), "Kein Lavasee in der Kratermitte");
        helper.assertTrue(level.getBlockState(lairCenter.below(7)).is(ModBlocks.DRAGON_LAIR_CORE.get()), "Kein Nestkern unter dem Lavasee");
        helper.assertTrue(level.getBlockEntity(lairCenter.below(7))
                instanceof io.github.sirschrolli.kingdomsatwar.block.entity.DragonLairCoreBlockEntity core && core.element() == DragonType.FIRE,
                "Nestkern ohne Feuer-Element");
        for (var pos : BlockPos.betweenClosed(area.minX(), lairCenter.getY() - 9, area.minZ(), area.maxX(), area.maxY(), area.maxZ())) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }

        flatGround(helper);
        helper.assertTrue(new io.github.sirschrolli.kingdomsatwar.worldgen.CastleRuinFeature()
                .place(level, generator, RandomSource.create(11), center), "Die Burgruine wurde nicht gebaut");
        removeSpawned(helper);
        helper.assertTrue(countInArea(helper, ModBlocks.STONE_PILLAR.get()) >= 4, "Ruine ohne Ecktürme");
        boolean chest = false;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-4, 0, -4), center.offset(4, 0, 4))) {
            if (level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity box
                    && io.github.sirschrolli.kingdomsatwar.loot.ModLootTables.CASTLE_RUIN_CHEST.equals(box.getLootTable())) {
                chest = true;
            }
        }
        helper.assertTrue(chest, "Ruine ohne Beutetruhe");
        flatGround(helper);
        helper.succeed();
    }

    /** Ebener Steinboden (13×13 um die Arena) und darüber freie Luft. */
    private static void flatGround(GameTestHelper helper) {
        for (int x = -2; x <= 10; x++) {
            for (int z = -2; z <= 10; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
                for (int y = 1; y <= 9; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
    }

    private static int countInArea(GameTestHelper helper, Block block) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(-2, -1, -2)), helper.absolutePos(new BlockPos(10, 9, 10)))) {
            if (helper.getLevel().getBlockState(pos).is(block)) {
                count++;
            }
        }
        return count;
    }

    /** Vom Bauwerk erzeugte Drachen und Banditen entfernen (sie sollen keine anderen Tests stören). */
    private static void removeSpawned(GameTestHelper helper) {
        net.minecraft.world.phys.AABB area = new net.minecraft.world.phys.AABB(Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(-3, -1, -3))),
                Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(11, 10, 11))));
        helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, area,
                mob -> mob instanceof DragonEntity || mob instanceof io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity)
                .forEach(net.minecraft.world.entity.Entity::discard);
    }

    /** Setzt den Block wie ein Spieler mit dem Gegenstand in der Hand oben auf {@code below}. */
    private static void placeWithHand(GameTestHelper helper, Player player, Block block, BlockPos below) {
        ItemStack stack = new ItemStack(block);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.placeAt(player, stack, below, Direction.UP);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static boolean contains(net.minecraft.world.phys.shapes.VoxelShape shape, double x, double y, double z) {
        return shape.toAabbs().stream().anyMatch(box -> box.contains(x, y, z));
    }

    // =====================================================================================
    // Hilfsmethoden
    // =====================================================================================

    /** Steinboden der Test-Arena (die Struktur wird beim Teststart nicht zuverlässig mit Boden gesetzt). */
    private static void arenaFloor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
    }

    private static void fillPlatform(GameTestHelper helper, Block block) {
        for (int x = 0; x < 5; x++) {
            for (int y = 0; y < 3; y++) {
                for (int z = 0; z < 5; z++) {
                    helper.setBlock(x, y, z, block);
                }
            }
        }
    }

    private static boolean containsBlock(GameTestHelper helper, Block block) {
        for (int x = 0; x < 5; x++) {
            for (int y = 0; y < 3; y++) {
                for (int z = 0; z < 5; z++) {
                    if (helper.getBlockState(new BlockPos(x, y, z)).is(block)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void assertDrops(GameTestHelper helper, DeferredBlock<? extends Block> block, Item expected) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(TEST_POS);
        BlockState state = block.get().defaultBlockState();
        List<ItemStack> drops = Block.getDrops(state, level, pos, null, null, new ItemStack(Items.NETHERITE_PICKAXE));
        helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(expected)),
                block.getId() + " lässt nicht " + expected + " fallen, sondern " + drops);
    }

    private static void assertCropDrops(GameTestHelper helper, DeferredBlock<? extends CropBlock> crop, Item expected) {
        BlockState ripe = crop.get().getStateForAge(crop.get().getMaxAge());
        helper.setBlock(TEST_POS, ripe);
        helper.assertBlockProperty(TEST_POS, CropBlock.AGE, CropBlock.MAX_AGE);
        List<ItemStack> drops = Block.getDrops(ripe, helper.getLevel(), helper.absolutePos(TEST_POS), null);
        helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(expected)),
                crop.getId() + " lässt nicht " + expected + " fallen, sondern " + drops);
    }
}
