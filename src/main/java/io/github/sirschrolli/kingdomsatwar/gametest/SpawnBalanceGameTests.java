package io.github.sirschrolli.kingdomsatwar.gametest;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.SpawnCrowd;
import io.github.sirschrolli.kingdomsatwar.entity.voidrealm.VoidMawEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.voidrealm.VoidBiomes;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Wie oft Wesen von selbst erscheinen (seit 1.0 Beta 3): die Spawn-Listen aller Biome so, wie das Spiel sie nach allen
 * Biom-Änderungen der Mod sieht. Mit {@code -Dkingdomsatwar.spawndump=<Datei>} schreibt der Test sie als JSON heraus (zum
 * Auswerten mit {@code tools/spawns/auswerten.py}).
 */
final class SpawnBalanceGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPAWN_BALANCE =
            ModGameTests.TEST_FUNCTIONS.register("spawn_balance", () -> SpawnBalanceGameTests::spawnBalance);

    private SpawnBalanceGameTests() {}

    /** Lädt die Klasse (meldet die Testfunktionen an). */
    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        event.registerTest(SPAWN_BALANCE.getId(), new FunctionGameTestInstance(SPAWN_BALANCE.key(),
                new TestData<>(environment, Level.OVERWORLD, ARENA, 100, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    /** Wo ein Wesen aufgestellt werden darf: auf dem Boden, im Wasser, in Lava oder frei (überall, auch in der Luft). */
    static String placement(SpawnPlacementType type) {
        if (type == SpawnPlacementTypes.NO_RESTRICTIONS) {
            return "frei";
        }
        if (type == SpawnPlacementTypes.ON_GROUND) {
            return "boden";
        }
        if (type == SpawnPlacementTypes.IN_WATER) {
            return "wasser";
        }
        if (type == SpawnPlacementTypes.IN_LAVA) {
            return "lava";
        }
        return "eigen";
    }

    /** Die Spawn-Liste eines Bioms, wie der natürliche Spawner sie liest. */
    static MobSpawnSettings spawns(Holder<Biome> biome) {
        return biome.value().getAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY);
    }

    private static void spawnBalance(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        JsonObject all = new JsonObject();
        biomes.listElements().forEach(biome -> {
            MobSpawnSettings settings = spawns(biome);
            JsonObject entry = new JsonObject();
            for (MobCategory category : MobCategory.values()) {
                List<Weighted<MobSpawnSettings.SpawnerData>> list = settings.getMobsToSpawn(category).unwrap();
                if (list.isEmpty()) {
                    continue;
                }
                JsonArray rows = new JsonArray();
                for (Weighted<MobSpawnSettings.SpawnerData> weighted : list) {
                    JsonArray row = new JsonArray();
                    var type = weighted.value().type();
                    row.add(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
                    row.add(weighted.weight());
                    row.add(weighted.value().count().minInclusive());
                    row.add(weighted.value().count().maxInclusive());
                    row.add(placement(SpawnPlacements.getPlacementType(type)));
                    var cost = settings.getMobSpawnCost(type);
                    if (cost != null) {
                        row.add(cost.charge());
                        row.add(cost.energyBudget());
                    }
                    rows.add(row);
                }
                entry.add(category.getName(), rows);
            }
            all.add(biome.key().identifier().toString(), entry);
        });
        String target = System.getProperty("kingdomsatwar.spawndump");
        if (target != null && !target.isBlank()) {
            try {
                Files.writeString(Path.of(target), new GsonBuilder().setPrettyPrinting().create().toJson(all), StandardCharsets.UTF_8);
            } catch (IOException e) {
                helper.fail("Spawn-Listen nicht geschrieben: " + e);
                return;
            }
        }
        helper.assertTrue(all.size() > 60, "zu wenige Biome: " + all.size());
        // Monster, die frei in der Luft erscheinen dürfen, gelingt fast jeder Versuch – nur die mit Obergrenze dürfen das
        var free = java.util.Set.of(ModEntities.VOID_MAW.get(), ModEntities.NIGHT_WING.get());
        biomes.listElements().forEach(biome -> spawns(biome).getMobsToSpawn(MobCategory.MONSTER).unwrap().forEach(weighted -> {
            var type = weighted.value().type();
            helper.assertTrue(SpawnPlacements.getPlacementType(type) != SpawnPlacementTypes.NO_RESTRICTIONS || free.contains(type),
                    BuiltInRegistries.ENTITY_TYPE.getKey(type) + " erscheint frei in der Luft ohne Obergrenze (" + biome.key().identifier() + ")");
        }));
        // der Leerenschlund: weniger Gewicht neben den Zerrlingen und höchstens zwei in der Gegend
        for (var key : List.of(VoidBiomes.CRYSTAL_FOREST, VoidBiomes.STARDUST_FIELDS, VoidBiomes.WORLD_REMNANTS)) {
            List<Weighted<MobSpawnSettings.SpawnerData>> monsters = spawns(biomes.getOrThrow(key)).getMobsToSpawn(MobCategory.MONSTER).unwrap();
            int total = monsters.stream().mapToInt(Weighted::weight).sum();
            int maws = monsters.stream().filter(w -> w.value().type() == ModEntities.VOID_MAW.get()).mapToInt(Weighted::weight).sum();
            helper.assertTrue(maws > 0 && maws * 4 <= total, "Leerenschlünde in " + key.identifier() + ": " + maws + " von " + total);
        }
        var level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(2, 6, 2));
        List<Entity> placed = new java.util.ArrayList<>();
        // Leerenschlünde anderer Tests in der Nähe zählen mit
        int near = level.getEntitiesOfClass(VoidMawEntity.class, new AABB(center).inflate(VoidMawEntity.CROWD_RADIUS)).size();
        int wide = level.getEntitiesOfClass(VoidMawEntity.class, new AABB(center).inflate(SpawnCrowd.AREA_RADIUS)).size();
        try {
            for (int i = 0; i < VoidMawEntity.AREA; i++) {
                // nah: zwei dürfen beieinander treiben, ein dritter nicht …
                helper.assertTrue(SpawnCrowd.room(level, VoidMawEntity.class, center, VoidMawEntity.CROWD_RADIUS, VoidMawEntity.CROWD)
                        == near + i < VoidMawEntity.CROWD, "Platz nah beieinander für den Leerenschlund Nummer " + (near + i + 1));
                // … und in der weiten Umgebung (hier: weiter als drei Blöcke) höchstens AREA
                helper.assertTrue(SpawnCrowd.room(level, VoidMawEntity.class, center, 3.0, 1, VoidMawEntity.AREA) == wide + i < VoidMawEntity.AREA,
                        "Platz in der weiten Umgebung für den Leerenschlund Nummer " + (wide + i + 1));
                VoidMawEntity maw = ModEntities.VOID_MAW.get().create(level, EntitySpawnReason.COMMAND);
                maw.snapTo(center.getX() + 6 + i * 3, center.getY(), center.getZ() + 0.5, 0.0f, 0.0f);
                maw.setNoAi(true);
                level.addFreshEntity(maw);
                placed.add(maw);
            }
            helper.assertFalse(SpawnCrowd.room(level, VoidMawEntity.class, center, 3.0, 1, VoidMawEntity.AREA),
                    "ein Leerenschlund mehr dürfte in der weiten Umgebung erscheinen");
            for (int i = 0; i < 200; i++) {
                helper.assertFalse(VoidMawEntity.checkMawSpawnRules(ModEntities.VOID_MAW.get(), level, EntitySpawnReason.NATURAL,
                        center.above(30), level.getRandom()), "Leerenschlund erscheint trotz der anderen in der Nähe");
            }
        } finally {
            placed.forEach(Entity::discard);
        }
        helper.succeed();
    }
}
