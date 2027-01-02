package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.campfire.Campfires;
import io.github.sirschrolli.kingdomsatwar.campfire.Sagas;
import io.github.sirschrolli.kingdomsatwar.campfire.WandererEntity;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Lagerfeuer-Geschichten (3.7.9): die Lagerfeuernächte (etwa jede dritte); ein Platz für ein Lager nur auf ebenem, festem Boden;
 * das Lager (Feuer, Bank, Decke, der Wanderer sitzt) – und am Morgen ist alles fort; eine Sage gibt die Sagenkarte und „Am Lagerfeuer“, am
 * Ort selbst „Ein Körnchen Wahrheit“, sieben machen „Sagenkundig“; jedem erzählt der Wanderer nur eine.
 */
final class CampfireGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NIGHTS =
            ModGameTests.TEST_FUNCTIONS.register("campfire_nights", () -> CampfireGameTests::nights);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CAMP =
            ModGameTests.TEST_FUNCTIONS.register("campfire_camp", () -> CampfireGameTests::camp);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEGEND =
            ModGameTests.TEST_FUNCTIONS.register("campfire_legend", () -> CampfireGameTests::legend);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ONCE =
            ModGameTests.TEST_FUNCTIONS.register("campfire_once", () -> CampfireGameTests::once);

    private CampfireGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(NIGHTS, CAMP, LEGEND, ONCE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein ebener Boden aus Gras (statt des Steins der Testfläche). */
    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.GRASS_BLOCK.defaultBlockState());
            }
        }
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    /** Etwa jede dritte Nacht ist eine Lagerfeuernacht – nicht jede und nicht keine; für denselben Spieler und Tag immer gleich. */
    private static void nights(GameTestHelper helper) {
        RandomSource random = RandomSource.create(379L);
        int yes = 0;
        int total = 0;
        for (int p = 0; p < 20; p++) {
            UUID player = new UUID(random.nextLong(), random.nextLong());
            for (long day = 0; day < 30; day++) {
                boolean night = Campfires.night(player, day);
                helper.assertTrue(night == Campfires.night(player, day), "Dieselbe Nacht einmal so, einmal so");
                yes += night ? 1 : 0;
                total++;
            }
        }
        helper.assertTrue(yes > total / 5 && yes < total / 2, "Lagerfeuernächte: " + yes + " von " + total);
        helper.succeed();
    }

    /**
     * Ein Platz auf ebenem Gras ja, mitten im Wasser nein; das Lager: das Feuer brennt, die Bank und die Decke liegen, der Wanderer sitzt
     * nördlich vom Feuer; am Morgen räumt er alles fort und ist weg.
     */
    private static void camp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        BlockPos fire = helper.absolutePos(new BlockPos(4, 1, 4));
        helper.assertTrue(isFlat(level, fire), "Kein Platz auf ebenem Gras");
        helper.setBlock(new BlockPos(5, 0, 5), Blocks.WATER.defaultBlockState());
        helper.assertFalse(isFlat(level, fire), "Ein Platz am Wasser");
        helper.setBlock(new BlockPos(5, 0, 5), Blocks.GRASS_BLOCK.defaultBlockState());
        WandererEntity wanderer = Campfires.camp(level, fire, RandomSource.create(7L), 0);
        BlockState state = level.getBlockState(fire);
        helper.assertTrue(state.is(Blocks.CAMPFIRE) && state.getValue(CampfireBlock.LIT), "Das Feuer brennt nicht");
        helper.assertTrue(level.getBlockState(fire.offset(0, 0, 2)).is(Blocks.STRIPPED_SPRUCE_LOG), "Keine Bank");
        helper.assertTrue(level.getBlockState(fire.offset(-2, 0, -1)).is(Blocks.CARPET.pick(net.minecraft.world.item.DyeColor.BROWN)), "Keine Decke");
        helper.assertTrue(wanderer.isSitting() && wanderer.getZ() < fire.getZ() + 0.5, "Der Wanderer sitzt nicht nördlich vom Feuer");
        helper.assertTrue(wanderer.placed().size() == 5, "Gesetzt: " + wanderer.placed().size());
        wanderer.packUp();
        helper.assertTrue(level.getBlockState(fire).isAir() && level.getBlockState(fire.offset(0, 0, 2)).isAir()
                && level.getBlockState(fire.offset(-2, 0, -1)).isAir(), "Das Lager ist nicht geräumt");
        helper.assertTrue(wanderer.isRemoved(), "Der Wanderer ist noch da");
        helper.succeed();
    }

    private static boolean isFlat(ServerLevel level, BlockPos fire) {
        return Campfires.flat(level, fire);
    }

    /**
     * Eine Sage (vom Hexenbaum): die Sagenkarte, „Am Lagerfeuer“; fern vom Ort noch nicht gefunden, am Ort „Ein Körnchen Wahrheit“; sieben
     * verschiedene Sagen: „Sagenkundig“.
     */
    private static void legend(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(2, 1, 2), 0.0f);
        try {
            player.getInventory().clearContent();
            BlockPos from = player.blockPosition();
            BlockPos target = from.offset(60, 0, -80);
            Sagas.Legend legend = Sagas.tell(player, Component.literal("Ansgar"), "hexenbaum", target, from);
            helper.assertTrue(legend.site().equals("hexenbaum") && !legend.found(), "Keine Sage vom Hexenbaum");
            ItemStack map = ItemStack.EMPTY;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (player.getInventory().getItem(i).is(Items.FILLED_MAP)) {
                    map = player.getInventory().getItem(i);
                }
            }
            helper.assertTrue(!map.isEmpty() && map.get(DataComponents.LORE) != null, "Keine Sagenkarte");
            helper.assertTrue(done(player, "adventure/campfire_tale"), "Kein „Am Lagerfeuer“");
            Sagas.check(player);
            helper.assertFalse(Sagas.legends(player).getFirst().found(), "Fern vom Ort schon gefunden");
            player.setPos(target.getX() + 10.5, player.getY(), target.getZ() - 5.5);
            Sagas.check(player);
            helper.assertTrue(Sagas.legends(player).getFirst().found(), "Am Ort nicht gefunden");
            helper.assertTrue(done(player, "adventure/legend_true"), "Kein „Ein Körnchen Wahrheit“");
            helper.assertFalse(done(player, "adventure/legend_keeper"), "Schon sagenkundig");
            for (String site : List.of("sternensturz", "trollhoehle", "gruft", "labyrinth", "frostgrotte", "totenacker")) {
                Sagas.tell(player, Component.literal("Ansgar"), site, target.offset(50, 0, 50), from);
            }
            helper.assertTrue(Sagas.legends(player).size() == 7, "Sagen: " + Sagas.legends(player).size());
            helper.assertTrue(done(player, "adventure/legend_keeper"), "Nicht sagenkundig");
            helper.succeed();
        } finally {
            leave(player);
        }
    }

    /** Jedem Spieler erzählt der Wanderer nur eine Sage; ein zweiter Spieler bekommt seine eigene. */
    private static void once(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper);
        BlockPos fire = helper.absolutePos(new BlockPos(4, 1, 4));
        WandererEntity wanderer = Campfires.camp(level, fire, RandomSource.create(9L), 1);
        ServerPlayer first = BiomeBeastGameTests.survivor(helper, new BlockPos(4, 1, 7), 180.0f);
        ServerPlayer second = BiomeBeastGameTests.survivor(helper, new BlockPos(5, 1, 7), 180.0f);
        try {
            helper.assertTrue(wanderer.listen(first), "Er erzählt nichts");
            helper.assertTrue(wanderer.told(first), "Er merkt sich nicht, wem er erzählt hat");
            helper.assertFalse(wanderer.listen(first), "Er erzählt demselben zweimal");
            helper.assertFalse(wanderer.told(second), "Er hat dem zweiten schon erzählt");
            helper.assertTrue(wanderer.listen(second), "Der zweite bekommt keine Sage");
            helper.succeed();
        } finally {
            wanderer.packUp();
            leave(first);
            leave(second);
        }
    }
}
