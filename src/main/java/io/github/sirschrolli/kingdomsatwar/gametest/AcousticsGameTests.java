package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.world.ambience.RoomAcoustics;
import io.github.sirschrolli.kingdomsatwar.world.ambience.RoomAcoustics.Room;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Der Raumklang (seit 1.0 Beta 17): Ein Raum aus Stein hallt, einer aus Wolle kaum, ohne Dach fast gar nicht; Wände machen dumpf. */
final class AcousticsGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROOMS =
            ModGameTests.TEST_FUNCTIONS.register("acoustics_rooms", () -> AcousticsGameTests::rooms);
    private static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WALLS =
            ModGameTests.TEST_FUNCTIONS.register("acoustics_walls", () -> AcousticsGameTests::walls);

    private AcousticsGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(ROOMS, WALLS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.getKey(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 60, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein hohler Kasten von 9 × 6 × 9 Blöcken, wahlweise ohne Dach. */
    private static Room box(GameTestHelper helper, Block wall, boolean roof) {
        for (int x = 0; x <= 8; x++) {
            for (int y = 0; y <= 6; y++) {
                for (int z = 0; z <= 8; z++) {
                    boolean edge = x == 0 || x == 8 || z == 0 || z == 8 || y == 0 || y == 6;
                    boolean air = !edge || y == 6 && !roof;
                    helper.setBlock(new BlockPos(x, y, z), air ? Blocks.AIR : wall);
                }
            }
        }
        RoomAcoustics acoustics = new RoomAcoustics();
        acoustics.sample(helper.getLevel(), helper.absoluteVec(new Vec3(4.5, 2.6, 4.5)), RoomAcoustics.RAYS);
        return acoustics.room();
    }

    private static void rooms(GameTestHelper helper) {
        Room stone = box(helper, Blocks.STONE, true);
        Room wool = box(helper, Blocks.WOOL.pick(DyeColor.RED), true);
        Room open = box(helper, Blocks.STONE, false);
        helper.assertTrue(stone.openness() == 0.0f && stone.size() > 2.0f && stone.size() < 6.0f, "Der steinerne Raum: " + stone);
        helper.assertTrue(stone.decay() > 0.7f && stone.decay() < 3.0f && stone.strength() > 0.8f, "Der steinerne Raum hallt falsch: " + stone);
        helper.assertTrue(wool.decay() < stone.decay() * 0.4f && wool.strength() < stone.strength() * 0.5f, "Wolle hallt wie Stein: " + wool);
        helper.assertTrue(open.openness() > 0.1f && open.decay() < stone.decay() * 0.7f && open.strength() < stone.strength(),
                "Ohne Dach hallt es genauso: " + open);
        RoomAcoustics nothing = new RoomAcoustics();
        helper.assertTrue(nothing.room().strength() == 0.0f, "Ohne einen Strahl hallt es schon");
        helper.succeed();
    }

    private static void walls(GameTestHelper helper) {
        box(helper, Blocks.STONE, true);
        Level level = helper.getLevel();
        Vec3 ear = helper.absoluteVec(new Vec3(2.0, 1.6, 4.5));
        Vec3 source = helper.absoluteVec(new Vec3(7.0, 1.6, 4.5));
        helper.assertTrue(RoomAcoustics.muffling(level, ear, source) == 0.0f, "Bei freier Sicht klingt es dumpf");
        // eine Säule: Man hört drum herum
        helper.setBlock(new BlockPos(4, 1, 4), Blocks.STONE);
        float pillar = RoomAcoustics.muffling(level, ear, source);
        // eine Wand quer durch den Raum
        for (int y = 1; y <= 5; y++) {
            for (int z = 1; z <= 7; z++) {
                helper.setBlock(new BlockPos(4, y, z), Blocks.STONE);
            }
        }
        float wall = RoomAcoustics.muffling(level, ear, source);
        helper.assertTrue(pillar > 0.0f && pillar < wall && wall > 0.3f && wall < 0.8f, "Säule " + pillar + ", Wand " + wall);
        // ein Geräusch, das aus dem Block selbst kommt (eine Truhe, ein Amboss), ist nicht verdeckt
        helper.assertTrue(RoomAcoustics.muffling(level, ear, helper.absoluteVec(new Vec3(4.5, 1.5, 4.5))) == 0.0f, "Der Block verdeckt sich selbst");
        helper.succeed();
    }
}
