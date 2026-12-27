package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.sky.BloodMoon;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Tests zu Version 1.1: seltenere Blutmondsplitter, das Leere verzauberte Buch, das Fassschloss. */
final class Fix11SchlossGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARDS =
            ModGameTests.TEST_FUNCTIONS.register("fix11_blood_moon_shards", () -> Fix11SchlossGameTests::shards);

    private Fix11SchlossGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SHARDS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein Splitter ist selten, aber zu finden: Für das Amulett (vier Stück) genügen ein paar hundert Monster. */
    private static void shards(GameTestHelper helper) {
        helper.assertTrue(BloodMoon.SHARD_CHANCE > 0.005f && BloodMoon.SHARD_CHANCE < 0.025f, "Blutmondsplitter: " + BloodMoon.SHARD_CHANCE);
        helper.succeed();
    }
}
