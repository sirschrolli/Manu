package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.sea.GiantTubeWormsBlock;
import io.github.sirschrolli.kingdomsatwar.block.sea.LanternKelpPlantBlock;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.DeepAct;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.GulperEntity;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.StormEelEntity;
import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.DeepFish;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import io.github.sirschrolli.kingdomsatwar.urmeer.OldUrmeer;
import io.github.sirschrolli.kingdomsatwar.urmeer.TideGateState;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerBiomes;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerFeatures;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerTerrain;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.BlackSmokerFeature;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.CrystalSpireFeature;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.LanternForestFeature;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.SeaArchFeature;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.WhaleFallFeature;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Das sechshundert Blöcke tiefe Urmeer (seit 2.0): Gelände, Landschaften ganz unten, die beiden bösen Fische und der Umzug alter Welten. */
final class DeepSeaGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TERRAIN = test("deep_sea_terrain", DeepSeaGameTests::terrain);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LANDMARKS = test("deep_sea_landmarks", DeepSeaGameTests::landmarks);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLANTS = test("deep_sea_plants", DeepSeaGameTests::plants);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GULPER = test("deep_sea_gulper", DeepSeaGameTests::gulper);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EEL = test("deep_sea_eel", DeepSeaGameTests::eel);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OLD_WORLDS = test("deep_sea_old_worlds", DeepSeaGameTests::oldWorlds);

    private DeepSeaGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, TERRAIN, "deep_sea_terrain", 40);
        TownGameTests.own(event, LANDMARKS, "deep_sea_landmarks", 60);
        TownGameTests.own(event, PLANTS, "deep_sea_plants", 400);
        TownGameTests.own(event, GULPER, "deep_sea_gulper", 1400);
        TownGameTests.own(event, EEL, "deep_sea_eel", 1400);
        TownGameTests.own(event, OLD_WORLDS, "deep_sea_old_worlds", 40);
    }

    /** Ein Becken in der Testfläche, {@code up} Blöcke über den Boden hinaus voll Wasser; gibt die Höhe des Grunds zurück. */
    private static int basin(GameTestHelper helper, int up, BlockState bed) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int ground = TownGameTests.ground(helper);
        for (int x = 2; x < 47; x++) {
            for (int z = 2; z < 47; z++) {
                for (int y = ground - 14; y < ground + up; y++) {
                    level.setBlock(helper.absolutePos(new BlockPos(x, y, z)), y < ground - 11 ? bed : Blocks.WATER.defaultBlockState(),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
        return ground - 11;
    }

    private static int count(GameTestHelper helper, int floor, Predicate<BlockState> what) {
        int n = 0;
        for (int x = 2; x < 47; x++) {
            for (int z = 2; z < 47; z++) {
                for (int y = floor - 3; y < floor + 38; y++) {
                    if (what.test(helper.getBlockState(new BlockPos(x, y, z)))) {
                        n++;
                    }
                }
            }
        }
        return n;
    }

    /**
     * Das Gelände: knapp die Hälfte Schelf, dann Ebene und Abgrund bis fast sechshundert Blöcke unter dem Spiegel; bis ganz unten Wasser (Minecraft füllte es sonst
     * mit Lava); jedes Biom liegt in seiner Tiefe, jede Landschaft ganz unten hat ihre Bauten und ihre bösen Fische.
     */
    private static void terrain(GameTestHelper helper) {
        var registries = helper.getLevel().getServer().registryAccess();
        var biomes = registries.lookupOrThrow(Registries.BIOME);
        var settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(UrmeerTerrain.SETTINGS);
        var generator = new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromList(UrmeerBiomes.parameters(biomes)), settings);
        RandomState random = RandomState.create(registries.lookupOrThrow(Registries.NOISE), 77_001L, settings.value());
        LevelHeightAccessor heights = LevelHeightAccessor.create(UrmeerTerrain.MIN_Y, UrmeerTerrain.HEIGHT);
        var resolver = generator.getBiomeSource().createUncachedResolver(random);
        int[] found = new int[UrmeerBiomes.ALL.size()];
        int shelf = 0;
        int abyss = 0;
        int deepest = UrmeerTerrain.SEA_LEVEL;
        int n = 0;
        BlockPos pit = BlockPos.ZERO;
        for (int gx = -16; gx < 16; gx++) {
            for (int gz = -16; gz < 16; gz++) {
                int x = gx * 128 + 13;
                int z = gz * 128 + 7;
                int h = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, random);
                n++;
                shelf += h > 0 ? 1 : 0;
                abyss += h < UrmeerBiomes.MIDNIGHT - 30 ? 1 : 0;
                if (h < deepest) {
                    deepest = h;
                    pit = new BlockPos(x, h, z);
                }
                for (int y : new int[] {UrmeerTerrain.SEA_LEVEL - 2, -120, -200, h}) {
                    if (y < h) {
                        continue;
                    }
                    var biome = resolver.getNoiseBiome(x >> 2, y >> 2, z >> 2);
                    for (int i = 0; i < found.length; i++) {
                        found[i] += biome.is(UrmeerBiomes.ALL.get(i)) ? 1 : 0;
                    }
                    boolean bottom = UrmeerBiomes.BOTTOM.stream().anyMatch(biome::is);
                    helper.assertTrue(y > UrmeerBiomes.MIDNIGHT - 12 || bottom, "Falsches Biom in Höhe " + y + ": " + biome.getRegisteredName());
                    helper.assertTrue(y < UrmeerBiomes.MIDNIGHT + 12 || !bottom, "Landschaft der Tiefe schon in Höhe " + y + ": " + biome.getRegisteredName());
                }
            }
        }
        KingdomsAtWar.LOGGER.info("[Urmeer] Tiefe: {} Proben, Schelf {}, Abgrund {}, tiefster Punkt {} (bei {} {}); Biome {}", n, shelf, abyss, deepest, pit.getX(), pit.getZ(),
                Arrays.toString(found));
        for (int i = 0; i < found.length; i++) {
            helper.assertTrue(found[i] > 0, "Biom nirgends gefunden: " + UrmeerBiomes.ALL.get(i).identifier());
        }
        helper.assertTrue(shelf > n * 0.3 && shelf < n * 0.75, "Schelf: " + shelf + " von " + n);
        helper.assertTrue(abyss > n * 0.06 && abyss < n * 0.5, "Abgrund: " + abyss + " von " + n);
        helper.assertTrue(deepest < -430, "Nirgends wirklich tief: " + deepest);
        var column = generator.getBaseColumn(pit.getX(), pit.getZ(), heights, random);
        for (int y = UrmeerTerrain.SEA_LEVEL - 1; y > pit.getY() + 1; y -= 9) {
            helper.assertTrue(column.getBlock(y).is(Blocks.WATER) || column.getBlock(y).is(SeaBlocks.TIDE_STONE.base().get()), "In Höhe " + y + " steht " + column.getBlock(y));
        }
        helper.assertTrue(column.getBlock(-60).is(Blocks.WATER) && column.getBlock(-300).is(Blocks.WATER), "Unter Höhe −54 kein Wasser");
        // jede Landschaft ganz unten hat ihre Bauten, ihr Gestein und ihre Fische
        var placed = registries.lookupOrThrow(Registries.PLACED_FEATURE);
        record Land(ResourceKey<Biome> biome, List<UrmeerFeatures.Deep> what) {}
        for (Land land : new Land[] {
                new Land(UrmeerBiomes.VENT_FIELDS, List.of(UrmeerFeatures.BLACK_SMOKERS, UrmeerFeatures.WORM_BEDS)),
                new Land(UrmeerBiomes.BONE_FIELDS, List.of(UrmeerFeatures.WHALE_FALLS, UrmeerFeatures.BONE_CORALS)),
                new Land(UrmeerBiomes.LANTERN_GARDENS, List.of(UrmeerFeatures.LANTERN_FORESTS, UrmeerFeatures.LANTERN_MEADOWS)),
                new Land(UrmeerBiomes.CRYSTAL_CHASM, List.of(UrmeerFeatures.CRYSTAL_SPIRES, UrmeerFeatures.WALL_CRYSTALS))}) {
            Biome biome = biomes.getOrThrow(land.biome()).value();
            for (UrmeerFeatures.Deep deep : land.what()) {
                helper.assertTrue(biome.getGenerationSettings().hasFeature(placed.getOrThrow(deep.placed()).value()), land.biome().identifier() + " ohne " + deep.placed().identifier());
            }
        }
        for (ResourceKey<Biome> key : List.of(UrmeerBiomes.TRENCH, UrmeerBiomes.GLOW_DEPTHS, UrmeerBiomes.KELP_FOREST, UrmeerBiomes.VENT_FIELDS, UrmeerBiomes.BONE_FIELDS,
                UrmeerBiomes.LANTERN_GARDENS, UrmeerBiomes.CRYSTAL_CHASM)) {
            var mobs = biomes.getOrThrow(key).value().getModifiedEnvironmentAttributes()
                    .applyModifier(net.minecraft.world.attribute.EnvironmentAttributes.NATURAL_MOB_SPAWNS, net.minecraft.world.level.biome.MobSpawnSettings.EMPTY)
                    .getMobsToSpawn(net.minecraft.world.entity.MobCategory.MONSTER).unwrap();
            helper.assertTrue(mobs.stream().anyMatch(s -> s.value().type() == DeepFish.GULPER.get()) && mobs.stream().anyMatch(s -> s.value().type() == DeepFish.STORM_EEL.get()),
                    "Keine bösen Fische in " + key.identifier());
        }
        helper.succeed();
    }

    /** Die großen Dinge am Grund: schwarze Raucher, Walgerippe, Laternenhaine und Kristalltürme entstehen auf ihrem Grund und bestehen aus dem, was sie sollen. */
    private static void landmarks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var generator = level.getChunkSource().getGenerator();
        int floor = basin(helper, 29, DeepBlocks.PRESSURE_STONE.base().get().defaultBlockState());
        BlockPos middle = helper.absolutePos(new BlockPos(24, floor, 24));
        helper.assertTrue(new BlackSmokerFeature().place(level, generator, RandomSource.create(5L), middle), "Kein schwarzer Raucher");
        int vents = count(helper, floor, s -> s.is(SeaBlocks.HYDROTHERMAL_VENT.get()));
        int rock = count(helper, floor, s -> s.is(SeaBlocks.VENT_ROCK.get()));
        int worms = count(helper, floor, s -> s.is(DeepBlocks.GIANT_TUBE_WORMS.get()));
        helper.assertTrue(vents >= 2 && rock > 150 && worms > 4, "Raucher: " + vents + " Öffnungen, " + rock + " Gestein, " + worms + " Würmer");

        floor = basin(helper, 29, DeepBlocks.BONE_SAND.get().defaultBlockState());
        helper.assertTrue(new WhaleFallFeature().place(level, generator, RandomSource.create(6L), middle), "Kein Walgerippe");
        int bones = count(helper, floor, s -> s.is(Blocks.BONE_BLOCK));
        int corals = count(helper, floor, s -> s.is(DeepBlocks.BONE_CORAL.get()));
        helper.assertTrue(bones > 150 && corals > 3, "Gerippe: " + bones + " Knochen, " + corals + " Korallen");

        floor = basin(helper, 29, DeepBlocks.LANTERN_SILT.get().defaultBlockState());
        helper.assertTrue(new LanternForestFeature().place(level, generator, RandomSource.create(7L), middle), "Kein Laternenhain");
        int lamps = count(helper, floor, s -> s.is(DeepBlocks.LANTERN_KELP_PLANT.get()) && s.getValue(LanternKelpPlantBlock.LAMP));
        int tips = count(helper, floor, s -> s.is(DeepBlocks.LANTERN_KELP.get()));
        helper.assertTrue(lamps >= 4 && tips >= 3, "Laternenhain: " + lamps + " Laternen an " + tips + " Ranken");

        floor = basin(helper, 29, DeepBlocks.PRESSURE_STONE.base().get().defaultBlockState());
        helper.assertTrue(new CrystalSpireFeature().place(level, generator, RandomSource.create(8L), middle), "Kein Kristallturm");
        int crystal = count(helper, floor, s -> s.is(DeepBlocks.DEEP_CRYSTAL.get()));
        int tufts = count(helper, floor, s -> s.is(DeepBlocks.DEEP_CRYSTAL_CLUSTER.get()));
        helper.assertTrue(crystal > 90 && tufts > 0, "Kristallturm: " + crystal + " Blöcke, " + tufts + " Drusen");
        // im Graben: Bögen und Nadeln aus Fels, auf ihren Simsen leuchtet es
        int arches = 0;
        int algae = 0;
        for (long seed = 1L; seed <= 4L; seed++) {
            floor = basin(helper, 29, SeaBlocks.TIDE_STONE.base().get().defaultBlockState());
            BlockState band = io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.ABYSSAL_STONE.base().get().defaultBlockState();
            helper.assertTrue(new SeaArchFeature(Blocks.SMOOTH_BASALT.defaultBlockState(), band).place(level, generator, RandomSource.create(seed), middle), "Kein Fels im Graben");
            int mass = count(helper, floor, s -> s.is(Blocks.SMOOTH_BASALT) || s.is(band.getBlock()));
            helper.assertTrue(mass > 60, "Der Fels ist winzig: " + mass);
            arches += helper.getBlockState(new BlockPos(24, floor + 1, 24)).is(Blocks.WATER) ? 1 : 0;
            algae += count(helper, floor, s -> s.is(SeaBlocks.GLOW_ALGAE.get()));
        }
        helper.assertTrue(arches >= 1 && arches <= 3 && algae > 10, "Felsen: " + arches + " Bögen von 4, " + algae + " Leuchtalgen");
        // auf einem Bauwerk entsteht nichts
        basin(helper, 29, Blocks.STONE_BRICKS.defaultBlockState());
        helper.assertFalse(new BlackSmokerFeature().place(level, generator, RandomSource.create(9L), middle), "Ein Raucher mitten auf einem Bauwerk");
        TownGameTests.clearArea(helper);
        helper.succeed();
    }

    /** Laternentang wächst mit Laternen; Röhrenwürmer fahren ein, wenn man sie streift, und trauen sich wieder heraus. */
    private static void plants(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int floor = basin(helper, -2, DeepBlocks.LANTERN_SILT.get().defaultBlockState());
        BlockPos kelp = helper.absolutePos(new BlockPos(10, floor, 10));
        level.setBlock(kelp, DeepBlocks.LANTERN_KELP.get().defaultBlockState(), Block.UPDATE_ALL);
        for (int i = 0; i < 8; i++) {
            BlockPos top = kelp;
            while (level.getBlockState(top).is(DeepBlocks.LANTERN_KELP_PLANT.get())) {
                top = top.above();
            }
            helper.assertTrue(level.getBlockState(top).is(DeepBlocks.LANTERN_KELP.get()), "Die Ranke hat ihre Spitze verloren");
            DeepBlocks.LANTERN_KELP.get().performBonemeal(level, RandomSource.create(i), top, level.getBlockState(top), null);
        }
        int grown = 0;
        int lamps = 0;
        for (BlockPos at = kelp; level.getBlockState(at).is(DeepBlocks.LANTERN_KELP_PLANT.get()); at = at.above()) {
            grown++;
            lamps += level.getBlockState(at).getValue(LanternKelpPlantBlock.LAMP) ? 1 : 0;
        }
        helper.assertTrue(grown >= 5 && lamps >= 1 && lamps < grown, "Laternentang: " + grown + " Glieder, " + lamps + " Laternen");
        BlockPos worms = helper.absolutePos(new BlockPos(20, floor, 20));
        level.setBlock(worms, DeepBlocks.GIANT_TUBE_WORMS.get().defaultBlockState().setValue(GiantTubeWormsBlock.WATERLOGGED, true), Block.UPDATE_ALL);
        Mannequin guest = swimmer(level, Vec3.atBottomCenterOf(worms).add(0.0, 0.1, 0.0));
        boolean[] hidden = {false};
        helper.onEachTick(() -> {
            boolean now = level.getBlockState(worms).is(DeepBlocks.GIANT_TUBE_WORMS.get()) && level.getBlockState(worms).getValue(GiantTubeWormsBlock.HIDDEN);
            if (!hidden[0]) {
                if (now) {
                    hidden[0] = true;
                    guest.discard();
                }
            } else if (!now) {
                TownGameTests.clearArea(helper);
                helper.succeed();
            }
        });
    }

    private static <T extends Mob> T spawn(GameTestHelper helper, net.minecraft.world.entity.EntityType<T> type, double x, double y, double z, float yaw) {
        ServerLevel level = helper.getLevel();
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    private static ServerPlayer diver(GameTestHelper helper, String name, double x, double y, double z) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);                                // (sonst ist er unverwundbar, und niemand jagt ihn)
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING, 4000));
        Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
        player.teleportTo(at.x, at.y, at.z);
        player.setNoGravity(true);
        return player;
    }

    /** Der Tiefenschlinger lauert, warnt sichtbar, springt, hält fest (auch gegen die Schleichtaste) – und lässt los, wenn man ihn hart trifft. */
    private static void gulper(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int floor = basin(helper, -1, DeepBlocks.PRESSURE_STONE.base().get().defaultBlockState());
        GulperEntity fish = spawn(helper, DeepFish.GULPER.get(), 24.0, floor + 4.0, 32.0, 180.0f);
        ServerPlayer player = diver(helper, "gulper-prey", 24.0, floor + 4.5, 22.0);
        float health = fish.getMaxHealth();
        helper.assertTrue(health == 130.0f && fish.getParts().length == 3, "Falsch angelegt: " + health);
        int[] warned = {0};
        int[] held = {0};
        float[] hurt = {0.0f};
        boolean[] freed = {false};
        StringBuilder story = new StringBuilder();
        DeepAct[] last = {null};
        helper.onEachTick(() -> {
            if (fish.act() != last[0]) {
                last[0] = fish.act();
                story.append(String.format(java.util.Locale.ROOT, " %d:%s(%.1f weit, %.0f Leben%s)", helper.getTick(), last[0], fish.mouth().distanceTo(player.position()),
                        player.getHealth(), player.getVehicle() == fish ? ", im Maul" : ""));
            }
            if (!freed[0] && !player.isAlive()) {
                helper.fail("Der Schlinger hat den Taucher auf einen Streich gefressen;" + story);
            }
            player.doTick();                        // (seine Verbindung tickt ihn sonst nicht)
            player.setAirSupply(player.getMaxAirSupply());
            if (fish.act() == DeepAct.WARN) {
                warned[0]++;
                helper.assertTrue(player.getHealth() == player.getMaxHealth() || hurt[0] > 0.0f, "Schaden schon während der Warnung");
            }
            if (player.getVehicle() == fish) {
                if (held[0]++ == 0) {
                    hurt[0] = player.getMaxHealth() - player.getHealth();
                    helper.assertTrue(warned[0] >= 20, "Ohne Warnung gesprungen: " + warned[0] + " Ticks");
                    helper.assertTrue(hurt[0] > 3.0f && hurt[0] < 16.0f, "Der Sprung macht " + hurt[0] + " Schaden");
                }
                if (held[0] == 5) {
                    player.setShiftKeyDown(true);
                    player.stopRiding();
                    helper.assertTrue(player.getVehicle() == fish, "Ein Tastendruck reicht, um freizukommen");
                    player.setShiftKeyDown(false);
                }
                if (held[0] == 12) {
                    fish.hurtServer(level, level.damageSources().playerAttack(player), 60.0f);
                    fish.setInvulnerableTime(0);
                }
            } else if (held[0] >= 12) {
                freed[0] = true;
                helper.assertTrue(held[0] < GulperEntity.HOLD_TICKS - 20, "Ein harter Treffer befreit nicht (" + held[0] + " Ticks)");
                player.discard();
                fish.discard();
                TownGameTests.clearArea(helper);
                helper.succeed();
            }
        });
    }

    /** Der Blitzaal lädt gut eine Sekunde, dann trifft der Schlag alle im Wasser nahebei und lähmt sie; an Land bleibt man verschont. */
    private static void eel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int floor = basin(helper, -1, DeepBlocks.PRESSURE_STONE.base().get().defaultBlockState());
        StormEelEntity fish = spawn(helper, DeepFish.STORM_EEL.get(), 24.0, floor + 5.0, 30.0, 180.0f);
        ServerPlayer player = diver(helper, "eel-prey", 24.0, floor + 5.0, 22.0);
        int[] charged = {0};
        boolean[] struck = {false};
        helper.onEachTick(() -> {
            player.doTick();
            player.setAirSupply(player.getMaxAirSupply());
            if (fish.act() == DeepAct.CHARGE) {
                charged[0]++;
            }
            if (!struck[0]) {
                // (Bisse zählen hier nicht: Nur der Schlag lähmt)
                player.setHealth(player.getMaxHealth());
                if (player.hasEffect(ModEffects.PARALYZED)) {
                    struck[0] = true;
                    helper.assertTrue(charged[0] >= 24, "Zu wenig Warnung vor dem Schlag: " + charged[0] + " Ticks");
                    // ein zweiter Schlag: nah im Wasser trifft er, weit weg und an der Luft nicht
                    Vec3 c = fish.center();
                    Mannequin near = swimmer(level, c.add(2.0, -0.9, 0.0));
                    Mannequin far = swimmer(level, c.add(0.0, -0.9, StormEelEntity.SHOCK_RANGE + 3.0));
                    fish.shock(level);
                    helper.assertTrue(near.getHealth() < near.getMaxHealth() && near.hasEffect(ModEffects.PARALYZED), "Der Schlag geht an dem vorbei, der danebenschwimmt");
                    helper.assertTrue(far.getHealth() == far.getMaxHealth(), "Der Schlag reicht zu weit");
                    near.discard();
                    far.discard();
                    player.discard();
                    fish.discard();
                    TownGameTests.clearArea(helper);
                    helper.succeed();
                }
            }
        });
    }

    /** Jemand, der still im Wasser schwebt (Kühe taugen dafür nicht: Die Mod tauscht sie gegen ihre eigenen). */
    private static Mannequin swimmer(ServerLevel level, Vec3 at) {
        Mannequin man = Mannequin.create(EntityTypes.MANNEQUIN, level);
        man.setNoGravity(true);
        man.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        level.addFreshEntity(man);
        man.tick();                                 // (ob er im Wasser ist, merkt er erst in seinem ersten Tick)
        return man;
    }

    /** Ein Urmeer aus der Zeit vor 2.0 wandert einmal beiseite (nichts wird gelöscht), ein neues bleibt liegen; die Tore dorthin vergisst die Welt. */
    private static void oldWorlds(GameTestHelper helper) {
        try {
            Path root = Files.createTempDirectory("kaw_urmeer");
            Path folder = root.resolve("dimensions/kingdomsatwar/urmeer");
            Files.createDirectories(folder.resolve("region"));
            Files.writeString(folder.resolve("region/r.0.0.mca"), "alt");
            Path aside = OldUrmeer.renew(root, folder);
            helper.assertTrue(aside != null && aside.startsWith(root.resolve(OldUrmeer.ASIDE)) && Files.readString(aside.resolve("region/r.0.0.mca")).equals("alt"),
                    "Das alte Urmeer liegt nicht beiseite: " + aside);
            helper.assertTrue(Files.exists(folder.resolve(OldUrmeer.NOTE)) && !Files.exists(folder.resolve("region")), "Das neue Urmeer ist nicht leer");
            Files.createDirectories(folder.resolve("region"));
            Files.writeString(folder.resolve("region/r.0.0.mca"), "neu");
            helper.assertTrue(OldUrmeer.renew(root, folder) == null && Files.readString(folder.resolve("region/r.0.0.mca")).equals("neu"), "Das neue Urmeer wandert auch beiseite");
            Path fresh = Files.createTempDirectory("kaw_urmeer");
            helper.assertTrue(OldUrmeer.renew(fresh, fresh.resolve("dimensions/kingdomsatwar/urmeer")) == null && !Files.exists(fresh.resolve(OldUrmeer.ASIDE)),
                    "Eine Welt ohne Urmeer wird umgeräumt");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        ServerLevel level = helper.getLevel();
        TideGateState state = TideGateState.of(level);
        int before = state.gates().size();
        BlockPos far = new BlockPos(900_000, 80, 900_000);
        state.add(new TideGateState.Gate(UrmeerDimension.LEVEL, far, Direction.Axis.X));
        TideGateState.Gate home = new TideGateState.Gate(net.minecraft.world.level.Level.OVERWORLD, far, Direction.Axis.X);
        state.add(home);
        helper.assertTrue(OldUrmeer.forgetGates(level.getServer().overworld()) >= 1, "Kein Tor vergessen");
        helper.assertTrue(state.gates().contains(home) && state.gates().stream().noneMatch(g -> g.dimension().equals(UrmeerDimension.LEVEL)), "Die falschen Tore vergessen");
        state.remove(home);
        helper.assertTrue(state.gates().size() <= before, "Tore übrig");
        helper.succeed();
    }
}
