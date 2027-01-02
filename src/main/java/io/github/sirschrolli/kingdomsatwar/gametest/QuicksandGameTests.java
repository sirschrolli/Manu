package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes;
import io.github.sirschrolli.kingdomsatwar.registry.TempleGear;
import io.github.sirschrolli.kingdomsatwar.worldgen.overworld.OverworldFeatures;
import io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.QuicksandFeature;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Treibsand in freier Natur (3.3.7): Das Treibsandloch der Wüste und der Morast der Sümpfe entstehen bündig mit dem Boden, höchstens
 * drei Blöcke tief, mit festem Grund darunter und nur in ihrer Reichweite – nie im Wasser. Im Morast sinkt man ein wie im Treibsand,
 * und wer darin erstickt, „versank im Morast“.
 */
final class QuicksandGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WILD =
            ModGameTests.TEST_FUNCTIONS.register("quicksand_wild", () -> QuicksandGameTests::wild);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUAGMIRE =
            ModGameTests.TEST_FUNCTIONS.register("quicksand_quagmire", () -> QuicksandGameTests::quagmire);

    private QuicksandGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(WILD, QUAGMIRE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein Stück Land fern der anderen Tests: Stein, darüber fünf Lagen {@code ground} (obenauf {@code top}), darüber Luft. */
    private static void land(ServerLevel level, BlockPos origin, BlockState ground, BlockState top) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                for (int dy = -7; dy <= 6; dy++) {
                    pos.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    BlockState state = dy >= 0 ? Blocks.AIR.defaultBlockState() : dy == -7 ? Blocks.STONE.defaultBlockState()
                            : dy == -1 ? top : ground;
                    level.setBlock(pos, state, 2);
                }
            }
        }
    }

    private static Feature feature(ServerLevel level, String name) {
        var features = level.getServer().registryAccess().lookupOrThrow(Registries.FEATURE);
        OverworldFeatures.Entry entry = OverworldFeatures.entries().stream().filter(e -> e.name().equals(name)).findFirst().orElseThrow();
        return features.getOrThrow(entry.featureKey()).value();
    }

    /** Setzt das Feature (ein paar Versuche) und prüft die Fläche; was nicht stimmt, kommt in {@code problems}. */
    private static void check(ServerLevel level, String name, BlockPos origin, Block sink, BlockState ground, BlockState top, List<String> problems) {
        Feature feature = feature(level, name);
        boolean placed = false;
        for (int attempt = 0; attempt < 8 && !placed; attempt++) {
            land(level, origin, ground, top);
            placed = feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(3307L + attempt * 977L), origin);
        }
        if (!placed) {
            problems.add(name + ": entstand nicht");
            return;
        }
        int count = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                int deepest = Integer.MAX_VALUE;
                for (int dy = -7; dy <= 6; dy++) {
                    pos.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    if (!level.getBlockState(pos).is(sink)) {
                        continue;
                    }
                    count++;
                    deepest = Math.min(deepest, dy);
                    if (dy > -1) {
                        problems.add(name + ": ragt über den Boden bei " + dx + "/" + dy + "/" + dz);
                    }
                    if (dy < -QuicksandFeature.DEPTH) {
                        problems.add(name + ": tiefer als " + QuicksandFeature.DEPTH + " bei " + dx + "/" + dy + "/" + dz);
                    }
                    if (Math.abs(dx) > QuicksandFeature.REACH || Math.abs(dz) > QuicksandFeature.REACH) {
                        problems.add(name + ": reicht zu weit bei " + dx + "/" + dz);
                    }
                }
                if (deepest != Integer.MAX_VALUE) {
                    BlockState below = level.getBlockState(origin.offset(dx, deepest - 1, dz));
                    if (below.isAir() || below.is(sink)) {
                        problems.add(name + ": kein fester Grund unter " + dx + "/" + dz);
                    }
                    if (!level.getBlockState(origin.offset(dx, 0, dz)).isAir()) {
                        problems.add(name + ": über der Fläche steht noch " + level.getBlockState(origin.offset(dx, 0, dz)));
                    }
                }
            }
        }
        if (count < 5) {
            problems.add(name + ": nur " + count + " Blöcke");
        }
        // nie im Wasser
        land(level, origin, ground, top);
        level.setBlock(origin, Blocks.WATER.defaultBlockState(), 2);
        if (feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(1L), origin)) {
            problems.add(name + ": entstand im Wasser");
        }
        level.setBlock(origin, Blocks.AIR.defaultBlockState(), 2);
    }

    private static void wild(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        check(level, "standard/desert/quicksand", new BlockPos(64_000, 120, 64_000), TempleGear.QUICKSAND.get(), Blocks.SAND.defaultBlockState(),
                Blocks.SAND.defaultBlockState(), problems);
        check(level, "standard/swamp/quagmire", new BlockPos(64_000, 120, 64_080), TempleGear.QUAGMIRE.get(), Blocks.DIRT.defaultBlockState(),
                Blocks.GRASS_BLOCK.defaultBlockState(), problems);
        check(level, "mist_moor/quagmire", new BlockPos(64_000, 120, 64_160), TempleGear.QUAGMIRE.get(), Blocks.MUD.defaultBlockState(),
                Blocks.MUD.defaultBlockState(), problems);
        if (problems.isEmpty()) {
            helper.succeed();
        } else {
            helper.fail(String.join("; ", problems.subList(0, Math.min(6, problems.size()))));
        }
    }

    /** Im Morast sinkt ein Rüstungsständer ein (und fällt nicht hindurch); wem er über dem Kopf steht, der versinkt im Morast. */
    private static void quagmire(GameTestHelper helper) {
        BlockState mire = TempleGear.QUAGMIRE.get().defaultBlockState();
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                for (int y = 1; y <= 6; y++) {
                    boolean basin = y <= 3 && x >= 1 && x <= 7 && z >= 1 && z <= 7;
                    boolean pool = basin && (x >= 2 && x <= 3 || x >= 5 && x <= 6) && z >= 2 && z <= 6;
                    helper.setBlock(new BlockPos(x, y, z), pool ? mire : basin ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }
        ServerLevel level = helper.getLevel();
        net.minecraft.world.entity.decoration.ArmorStand stand = helper.spawn(EntityTypes.ARMOR_STAND, new Vec3(2.5, 4.0, 4.5));
        double start = stand.getY();
        Mob spawned = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new Vec3(6.0, 1.0, 4.5));
        java.util.UUID buriedId = spawned.getUUID();
        float health = spawned.getHealth();
        helper.runAfterDelay(60, () -> {
            double sunk = start - stand.getY();
            helper.assertTrue(sunk > 0.3 && stand.getY() > helper.absolutePos(new BlockPos(0, 1, 0)).getY(),
                    "Der Rüstungsständer sank " + sunk + " Blöcke in den Morast (erwartet: mehr als 0,3, aber nicht hindurch)");
            net.minecraft.world.entity.Entity found = level.getEntity(buriedId);
            helper.assertTrue(found instanceof Mob, "Der Begrabene ist fort");
            Mob buried = (Mob) found;
            helper.assertTrue(buried.getHealth() < health && buried.getLastDamageSource() != null
                    && buried.getLastDamageSource().is(ModDamageTypes.QUAGMIRE),
                    "Der Begrabene versinkt nicht im Morast (" + buried.getHealth() + " von " + health + ", " + buried.getLastDamageSource() + ")");
            stand.discard();
            buried.discard();
            helper.succeed();
        });
    }
}
