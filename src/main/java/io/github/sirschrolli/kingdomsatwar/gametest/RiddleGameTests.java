package io.github.sirschrolli.kingdomsatwar.gametest;

import static io.github.sirschrolli.kingdomsatwar.gametest.BiomeBeastGameTests.cleanup;
import static io.github.sirschrolli.kingdomsatwar.gametest.BiomeBeastGameTests.feeder;
import static io.github.sirschrolli.kingdomsatwar.gametest.BiomeBeastGameTests.remove;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Riddles;
import io.github.sirschrolli.kingdomsatwar.riddle.Landmark;
import io.github.sirschrolli.kingdomsatwar.riddle.Landmarks;
import io.github.sirschrolli.kingdomsatwar.riddle.RiddleHunt;
import io.github.sirschrolli.kingdomsatwar.riddle.RiddleHunts;
import io.github.sirschrolli.kingdomsatwar.riddle.RiddleSites;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die Rätsel-Schatzsuche (2.6.0): wie eine Jagd entsteht (Schritte, Richtungen, zwei verschiedene Wahrzeichen, der Schatz in einer
 * Hauptrichtung), dass man die Hinweise der Reihe nach löst, wie die Wahrzeichen und der Schatz gebaut werden und dass der Schatz karg
 * bleibt.
 */
public final class RiddleGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HUNT =
            ModGameTests.TEST_FUNCTIONS.register("riddle_hunt", () -> RiddleGameTests::hunt);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> READ =
            ModGameTests.TEST_FUNCTIONS.register("riddle_read", () -> RiddleGameTests::read);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CAIRN =
            ModGameTests.TEST_FUNCTIONS.register("riddle_build_cairn", () -> h -> build(h, Landmark.CAIRN.ordinal()));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CIRCLE =
            ModGameTests.TEST_FUNCTIONS.register("riddle_build_stone_circle", () -> h -> build(h, Landmark.STONE_CIRCLE.ordinal()));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TREE =
            ModGameTests.TEST_FUNCTIONS.register("riddle_build_dead_tree", () -> h -> build(h, Landmark.DEAD_TREE.ordinal()));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CROSS =
            ModGameTests.TEST_FUNCTIONS.register("riddle_build_wayside_cross", () -> h -> build(h, Landmark.WAYSIDE_CROSS.ordinal()));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TREASURE =
            ModGameTests.TEST_FUNCTIONS.register("riddle_build_treasure", () -> RiddleGameTests::treasure);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOOT =
            ModGameTests.TEST_FUNCTIONS.register("riddle_loot", () -> RiddleGameTests::loot);

    private RiddleGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(HUNT, READ, CAIRN, CIRCLE, TREE, CROSS, TREASURE, LOOT)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Die Jagd
    // =====================================================================================

    /** Zwei verschiedene Wahrzeichen, dann der Schatz; die Schritte passen zu den Richtungen; nie geradewegs zurück. */
    private static void hunt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // die Richtungen: 0 = Mitternacht (−Z), 2 = Sonnenaufgang (+X), 4 = Mittag (+Z), 6 = Sonnenuntergang (−X)
        helper.assertTrue(RiddleHunts.step(0, 0, 0, 100).equals(new BlockPos(0, 0, -100)), "Mitternacht ist nicht Norden");
        helper.assertTrue(RiddleHunts.step(0, 0, 2, 100).equals(new BlockPos(100, 0, 0)), "Sonnenaufgang ist nicht Osten");
        helper.assertTrue(RiddleHunts.step(0, 0, 4, 100).equals(new BlockPos(0, 0, 100)), "Mittag ist nicht Süden");
        helper.assertTrue(RiddleHunts.step(0, 0, 6, 100).equals(new BlockPos(-100, 0, 0)), "Sonnenuntergang ist nicht Westen");
        BlockPos start = helper.absolutePos(new BlockPos(4, 1, 4));
        for (int seed = 0; seed < 20; seed++) {
            RiddleHunt hunt = RiddleHunts.create(level, start, RandomSource.create(seed));
            helper.assertTrue(hunt != null, "Keine Jagd (Samen " + seed + ")");
            List<RiddleHunt.Clue> clues = hunt.clues();
            helper.assertTrue(clues.size() == 3 && clues.get(2).treasure() && !clues.get(0).treasure() && !clues.get(1).treasure(),
                    "Nicht zwei Wahrzeichen und dann der Schatz");
            helper.assertTrue(clues.get(0).mark() != clues.get(1).mark(), "Zweimal dasselbe Wahrzeichen");
            helper.assertTrue(clues.get(2).direction() % 2 == 0, "Der Schatz liegt nicht in einer Hauptrichtung");
            BlockPos from = start;
            int[][] range = {{RiddleHunts.FIRST_MIN, RiddleHunts.FIRST_MAX}, {RiddleHunts.NEXT_MIN, RiddleHunts.NEXT_MAX},
                    {RiddleHunts.DIG_MIN, RiddleHunts.DIG_MAX}};
            for (int i = 0; i < 3; i++) {
                RiddleHunt.Clue clue = clues.get(i);
                helper.assertTrue(clue.steps() >= range[i][0] - 10 && clue.steps() <= range[i][1], "Hinweis " + i + ": " + clue.steps() + " Schritte");
                BlockPos expected = RiddleHunts.step(from.getX(), from.getZ(), clue.direction(), clue.steps());
                helper.assertTrue(expected.getX() == clue.pos().getX() && expected.getZ() == clue.pos().getZ(),
                        "Hinweis " + i + " liegt nicht, wo der Vers hinführt");
                if (i > 0) {
                    helper.assertTrue(Math.floorMod(clue.direction() - clues.get(i - 1).direction(), 8) != 4, "Der Weg führt geradewegs zurück");
                }
                from = clue.pos();
            }
        }
        helper.succeed();
    }

    /**
     * Eine leere Karte erwacht beim ersten Lesen (drei Orte werden vorgemerkt); gelesen am Ziel löst man einen Hinweis nach dem anderen
     * – fern davon nicht; am Schatz ist das Rätsel gelöst.
     */
    private static void read(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = feeder(helper, new BlockPos(4, 1, 4), 0.0f);
        ItemStack map = new ItemStack(Riddles.RIDDLE_MAP.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, map);
        int before = RiddleSites.of(level).pending().size();
        int[] found = {-1};
        RiddleHunt hunt = RiddleHunts.read(player, map, found);
        helper.assertTrue(hunt != null && map.get(Riddles.HUNT.get()) != null, "Die Karte erwacht nicht");
        helper.assertTrue(hunt.found() == 0 && found[0] == -1, "Gleich ein Hinweis gelöst");
        helper.assertTrue(RiddleSites.of(level).pending().size() == before + 3, "Die Orte sind nicht vorgemerkt");
        // fern vom Ziel bleibt alles beim Alten
        RiddleHunts.read(player, map, found);
        helper.assertTrue(map.get(Riddles.HUNT.get()).found() == 0 && found[0] == -1, "Fern vom Ziel gelöst");
        for (int i = 0; i < 3; i++) {
            BlockPos at = hunt.clues().get(i).pos();
            player.setPos(at.getX() + 0.5 + (i < 2 ? 3.0 : 1.0), player.getY(), at.getZ() + 0.5);
            RiddleHunt now = RiddleHunts.read(player, map, found);
            helper.assertTrue(now != null && now.found() == i + 1 && found[0] == i, "Hinweis " + i + " nicht gelöst: " + now);
        }
        helper.assertTrue(map.get(Riddles.HUNT.get()).solved(), "Das Rätsel ist nicht gelöst");
        var advancement = level.getServer().getAdvancements().get(KingdomsAtWar.id("adventure/riddle_treasure"));
        helper.assertTrue(advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone(),
                "Kein Fortschritt „Des Rätsels Lösung“");
        // die vorgemerkten Orte dieses Tests wieder fort (sonst entstünden sie irgendwo in der Testwelt)
        RiddleSites sites = RiddleSites.of(level);
        for (RiddleSites.Site site : sites.pending()) {
            if (hunt.clues().stream().anyMatch(c -> c.pos().equals(site.pos()))) {
                sites.remove(site);
            }
        }
        sites.save(level);
        remove(helper, player);
        cleanup(helper);
        helper.succeed();
    }

    // =====================================================================================
    // Die Orte
    // =====================================================================================

    /** Ebener Grasboden in der Arena, darüber frei. */
    private static void ground(GameTestHelper helper) {
        for (int x = -1; x <= 9; x++) {
            for (int z = -1; z <= 9; z++) {
                helper.setBlock(x, 0, z, Blocks.GRASS_BLOCK);
                for (int y = 1; y < 10; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
    }

    /** Jedes Wahrzeichen steht auf dem Boden und trägt einen Rätselstein. */
    private static void build(GameTestHelper helper, int mark) {
        ground(helper);
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(4, 0, 4));
        Landmarks.build(level, new RiddleSites.Site(center, mark, 1234L + mark));
        boolean stone = false;
        Set<BlockPos> placed = new HashSet<>();
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-5, 0, -5), center.offset(5, 8, 5))) {
            if (level.getBlockState(p).is(Riddles.RIDDLE_STONE.get())) {
                stone = true;
            }
            if (p.getY() > center.getY() && !level.getBlockState(p).isAir()) {
                placed.add(p.immutable());
            }
        }
        helper.assertTrue(stone, Landmark.of(mark).id() + ": kein Rätselstein");
        helper.assertTrue(placed.size() >= 4, Landmark.of(mark).id() + ": kaum etwas gebaut (" + placed.size() + ")");
        helper.succeed();
    }

    /** Der Schatz: eine Truhe zwei Spaten tief mit der Beute der Rätselkarten, darüber das Kreuz aus grober Erde. */
    private static void treasure(GameTestHelper helper) {
        ground(helper);
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(4, 0, 4));
        Landmarks.build(level, new RiddleSites.Site(center, RiddleHunt.TREASURE, 99L));
        BlockPos chest = center.below(2);
        helper.assertTrue(level.getBlockEntity(chest) instanceof ChestBlockEntity box && ModLootTables.RIDDLE_TREASURE.equals(box.getLootTable()),
                "Keine Schatztruhe zwei Spaten tief");
        helper.assertTrue(level.getBlockState(center).is(Blocks.COARSE_DIRT) && level.getBlockState(center.offset(1, 0, 1)).is(Blocks.COARSE_DIRT),
                "Kein Kreuz aus grober Erde");
        helper.assertTrue(level.getBlockState(chest.above()).is(Blocks.DIRT), "Über der Truhe keine Erde");
        helper.succeed();
    }

    /**
     * Der Schatz bleibt karg, aber nie leer: immer eine Handvoll Bronzemünzen (4–8), dazu höchstens ein paar Stapel, nie ein
     * Herzkristall gewiss, manchmal eine neue Karte. Die karge Truhe nimmt beim Schatz nichts fort – und auch die Rätselkarten in
     * den anderen Truhen lässt sie liegen (sonst fände man kaum je eine).
     */
    private static void loot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(ModLootTables.RIDDLE_TREASURE);
        helper.assertTrue(table != LootTable.EMPTY, "Keine Schatz-Beute");
        helper.assertTrue(!ModLootTables.RIDDLE_TREASURE.identifier().getPath().startsWith("chests/"), "Der Schatz liegt unter chests/");
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.loot.LeanLootModifier.needed(new ItemStack(Riddles.RIDDLE_MAP.get())),
                "Die karge Truhe nimmt die Rätselkarten fort");
        int hearts = 0;
        int maps = 0;
        int most = 0;
        for (int i = 0; i < 400; i++) {
            LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)))
                    .create(LootContextParamSets.CHEST);
            List<ItemStack> items = table.getRandomItems(params, i);
            most = Math.max(most, items.size());
            int coins = 0;
            for (ItemStack stack : items) {
                hearts += stack.is(ModItems.HEART_CRYSTAL.get()) ? 1 : 0;
                maps += stack.is(Riddles.RIDDLE_MAP.get()) ? 1 : 0;
                coins += stack.is(ModItems.BRONZE_COIN.get()) ? stack.getCount() : 0;
            }
            helper.assertTrue(coins >= 4 && coins <= 8, "Münzen im Schatz: " + coins);
        }
        helper.assertTrue(hearts < 60, "Zu viele Herzkristalle: " + hearts + " von 400");
        helper.assertTrue(maps > 0 && maps < 100, "Neue Karten: " + maps + " von 400");
        helper.assertTrue(most <= 6, "Zu viel auf einmal: " + most + " Stapel");
        helper.succeed();
    }
}
