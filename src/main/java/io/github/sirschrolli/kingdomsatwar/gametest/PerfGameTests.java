package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownStorage;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Leistungsmessung (seit 1.0 Beta 16, nur mit {@code -Dkingdomsatwar.perf=true}): eine belebte Siedlung – Bürger bei der Arbeit,
 * Soldaten, Dorfbewohner, Vieh – unter den Augen ihres Herrn, erst bei Tag, dann bei Nacht mit Ungeheuern, die sie angreifen. Je
 * Abschnitt wird die Rechenzeit je Tick gemessen und (mit {@code -Dkingdomsatwar.perf.out=ORDNER}) mit JFR aufgezeichnet.
 */
final class PerfGameTests {
    static final boolean ENABLED = Boolean.getBoolean("kingdomsatwar.perf");
    /** Ticks je Abschnitt. */
    private static final int PHASE = Integer.getInteger("kingdomsatwar.perf.ticks", 3000);

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> perfTown;

    private PerfGameTests() {}

    static void init() {
        if (ENABLED) {
            perfTown = ModGameTests.TEST_FUNCTIONS.register("perf_town", () -> PerfGameTests::town);
        }
    }

    static void register(RegisterGameTestsEvent event) {
        if (ENABLED) {
            Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(KingdomsAtWar.id("perf_town"));
            event.registerTest(perfTown.getId(), new FunctionGameTestInstance(perfTown.key(),
                    new TestData<>(env, Level.OVERWORLD, TownGameTests.TOWN, PHASE * 2 + 1000, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void town(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        TownGameTests.clearTowns(server);
        TownGameTests.clearArea(helper);
        helper.setTime(1000);
        ServerPlayer owner = TownGameTests.player(helper, new BlockPos(20, 1, 22));
        Town town = TownGameTests.found(helper, owner, new BlockPos(24, 1, 24));
        Coins.give(owner, 10000);
        build(helper, level, town, BuildingType.FIELD, 10, 10);
        build(helper, level, town, BuildingType.LUMBER_HUT, 38, 10);
        build(helper, level, town, BuildingType.MINE, 10, 38);
        build(helper, level, town, BuildingType.HOUSE, 24, 42);
        helper.assertValueEqual(TownManager.placeProject(owner, BuildingType.HOUSE, TownGameTests.originFor(helper,
                BuildingType.HOUSE.blueprint(), 38, 36), Rotation.NONE), TownManager.PlaceResult.PLACED, "Baustelle");
        TownStorage.supply(level, helper.absolutePos(new BlockPos(27, 1, 24)), BuildingType.HOUSE.costs());
        for (Profession p : List.of(Profession.BUILDER, Profession.FARMER, Profession.LUMBERJACK, Profession.MINER, Profession.MERCHANT,
                Profession.FARMER, Profession.MERCHANT, Profession.MINER)) {
            CitizenEntity c = TownManager.spawnCitizen(level, town, p);
            helper.assertTrue(c != null, "Bürger " + p.id());
        }
        for (int i = 0; i < 8; i++) {
            SoldierType type = new SoldierType[] {SoldierType.SWORDSMAN, SoldierType.ARCHER, SoldierType.SPEARMAN, SoldierType.CROSSBOWMAN}[i % 4];
            SoldierEntity soldier = ModEntities.SOLDIERS.get(type).get().create(level, EntitySpawnReason.MOB_SUMMONED);
            soldier.setOwner(owner);
            place(helper, soldier, 18 + i * 2, 18);
        }
        List<Supplier<? extends EntityType<? extends Mob>>> folk = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            folk.add(ModEntities.VILLAGER);
        }
        for (int i = 0; i < 4; i++) {
            folk.add(ModEntities.CATTLE);
            folk.add(ModEntities.FARM_SHEEP);
            folk.add(ModEntities.FARM_CHICKEN);
            folk.add(ModEntities.WOLF);
        }
        spawn(helper, level, folk, 30);
        long[] start = {0};
        jdk.jfr.Recording[] recording = {null};
        helper.startSequence()
                .thenIdle(200)
                .thenExecute(() -> {
                    recording[0] = record("tag");
                    start[0] = System.nanoTime();
                })
                .thenIdle(PHASE)
                .thenExecute(() -> {
                    report("Tag", start[0]);
                    dump(recording[0]);
                    helper.setTime(14000);
                    List<Supplier<? extends EntityType<? extends Mob>>> night = new ArrayList<>();
                    for (int i = 0; i < 5; i++) {
                        night.add(ModEntities.ZOMBIE);
                        night.add(ModEntities.SKELETON);
                        night.add(ModEntities.SPIDER);
                    }
                    spawn(helper, level, night, 44);
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    recording[0] = record("nacht");
                    start[0] = System.nanoTime();
                })
                .thenIdle(PHASE)
                .thenExecute(() -> {
                    report("Nacht", start[0]);
                    dump(recording[0]);
                    TownGameTests.clearTowns(server);
                    TownGameTests.leave(helper, owner);
                })
                .thenSucceed();
    }

    private static void build(GameTestHelper helper, ServerLevel level, Town town, BuildingType type, int x, int z) {
        TownManager.buildInstantly(level, town, type, TownGameTests.originFor(helper, type.blueprint(), x, z), Rotation.NONE);
    }

    private static void spawn(GameTestHelper helper, ServerLevel level, List<Supplier<? extends EntityType<? extends Mob>>> types, int z) {
        for (int i = 0; i < types.size(); i++) {
            Mob mob = types.get(i).get().create(level, EntitySpawnReason.MOB_SUMMONED);
            helper.assertTrue(mob != null, "Wesen " + i);
            place(helper, mob, 4 + (i * 3) % 40, z);
        }
    }

    private static void place(GameTestHelper helper, Entity entity, int x, int z) {
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(x, 1, z)));
        entity.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        helper.getLevel().addFreshEntity(entity);
    }

    private static void report(String phase, long start) {
        double ms = (System.nanoTime() - start) / 1.0e6 / PHASE;
        KingdomsAtWar.LOGGER.info("[Leistung] {}: {} ms je Tick", phase, String.format(java.util.Locale.ROOT, "%.3f", ms));
    }

    private static jdk.jfr.Recording record(String name) {
        String out = System.getProperty("kingdomsatwar.perf.out");
        if (out == null) {
            return null;
        }
        try {
            jdk.jfr.Recording recording = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"));
            recording.setName(name);
            recording.setDestination(Path.of(out, "perf_" + name + ".jfr"));
            recording.start();
            return recording;
        } catch (Exception e) {
            KingdomsAtWar.LOGGER.warn("[Leistung] keine Aufzeichnung: {}", e.toString());
            return null;
        }
    }

    private static void dump(jdk.jfr.Recording recording) {
        if (recording != null) {
            recording.stop();
            recording.close();
        }
    }
}
