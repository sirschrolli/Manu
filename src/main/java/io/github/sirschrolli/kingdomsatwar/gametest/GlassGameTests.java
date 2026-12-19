package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.glass.GlassBenchBlock;
import io.github.sirschrolli.kingdomsatwar.glass.GlassBenchMenu;
import io.github.sirschrolli.kingdomsatwar.glass.StainedWindowBlock;
import io.github.sirschrolli.kingdomsatwar.glass.StainedWindowItem;
import io.github.sirschrolli.kingdomsatwar.glass.WindowPattern;
import io.github.sirschrolli.kingdomsatwar.registry.Glassworks;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Glasbläserei (3.2.14): Am Glasbläsertisch werden aus Scheiben und zwei Farbstoffen bis zu vier Fenster im gewählten
 * Muster (jedes Fenster eine Scheibe, jedes Nehmen je einen Farbstoff); gesetzt behält das Fenster Muster und Farben, abgebaut gibt
 * es sie zurück, gedreht dreht sich die Scheibe; die Glashütte hat Tisch, Ofen, Bett und Fenster in allen Mustern, der Glasbläser
 * arbeitet dort und handelt mit Fenstern.
 */
final class GlassGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BENCH =
            ModGameTests.TEST_FUNCTIONS.register("glass_bench", () -> GlassGameTests::bench);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WINDOW =
            ModGameTests.TEST_FUNCTIONS.register("glass_window", () -> GlassGameTests::window);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GLASSWORKS =
            ModGameTests.TEST_FUNCTIONS.register("glass_glassworks", () -> GlassGameTests::glassworks);

    private GlassGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(BENCH, WINDOW)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        event.registerTest(GLASSWORKS.getId(), new FunctionGameTestInstance(GLASSWORKS.key(),
                new TestData<>(environment, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    /** Der Tisch: Muster wählen, Fenster nehmen kostet Scheiben und je einen Farbstoff; was nicht passt, bleibt draußen. */
    private static void bench(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(GlassBenchMenu.craft(new ItemStack(Items.GLASS_PANE, 6), new ItemStack(Items.DYE.red()), new ItemStack(Items.DYE.blue()),
                null).isEmpty(), "Ohne Muster entsteht ein Fenster");
        helper.assertTrue(GlassBenchMenu.craft(new ItemStack(Items.GLASS, 6), new ItemStack(Items.DYE.red()), new ItemStack(Items.DYE.blue()),
                WindowPattern.ROSE).isEmpty(), "Aus Glasblöcken entsteht ein Fenster");
        helper.assertTrue(GlassBenchMenu.craft(new ItemStack(Items.GLASS_PANE, 6), new ItemStack(Items.REDSTONE), new ItemStack(Items.DYE.blue()),
                WindowPattern.ROSE).isEmpty(), "Redstone taugt als Farbstoff");
        ItemStack leaded = GlassBenchMenu.craft(new ItemStack(ModBlocks.LEADED_GLASS_PANE.get(), 2), new ItemStack(Items.DYE.green()),
                new ItemStack(Items.DYE.yellow()), WindowPattern.STAR);
        helper.assertTrue(leaded.getCount() == 2 && StainedWindowItem.pattern(leaded) == WindowPattern.STAR, "Aus Bleiglasscheiben werden keine Fenster: " + leaded);

        helper.setBlock(4, 1, 4, Glassworks.GLASS_BENCH.get());
        ServerPlayer player = VampireGameTests.survivor(helper, new Vec3(4.5, 1, 3.0));
        try {
            GlassBenchMenu menu = new GlassBenchMenu(1, player.getInventory(), ContainerLevelAccess.create(level, helper.absolutePos(new BlockPos(4, 1, 4))));
            helper.assertFalse(menu.getSlot(GlassBenchMenu.GLASS).mayPlace(new ItemStack(Items.STONE)), "Stein passt in den Scheibenplatz");
            helper.assertFalse(menu.getSlot(GlassBenchMenu.GROUND).mayPlace(new ItemStack(Items.GLASS_PANE)), "Eine Scheibe passt in den Farbplatz");
            menu.getSlot(GlassBenchMenu.GLASS).set(new ItemStack(Items.GLASS_PANE, 6));
            menu.getSlot(GlassBenchMenu.GROUND).set(new ItemStack(Items.DYE.red(), 2));
            menu.getSlot(GlassBenchMenu.FIGURE).set(new ItemStack(Items.DYE.blue(), 2));
            helper.assertTrue(menu.getSlot(GlassBenchMenu.RESULT).getItem().isEmpty(), "Ohne gewähltes Muster liegt schon ein Fenster bereit");
            helper.assertTrue(menu.clickMenuButton(player, WindowPattern.LILY.ordinal()), "Die Lilie lässt sich nicht wählen");
            helper.assertFalse(menu.clickMenuButton(player, 99), "Ein Muster, das es nicht gibt, lässt sich wählen");
            ItemStack result = menu.getSlot(GlassBenchMenu.RESULT).getItem();
            helper.assertTrue(result.is(Glassworks.STAINED_WINDOW_ITEM.get()) && result.getCount() == GlassBenchMenu.BATCH
                    && StainedWindowItem.pattern(result) == WindowPattern.LILY && StainedWindowItem.ground(result) == DyeColor.RED
                    && StainedWindowItem.figure(result) == DyeColor.BLUE, "Am Tisch entstehen nicht vier Lilienfenster Rot auf Blau: " + result);
            ItemStack taken = menu.getSlot(GlassBenchMenu.RESULT).remove(result.getCount());
            menu.getSlot(GlassBenchMenu.RESULT).onTake(player, taken);
            helper.assertTrue(menu.getSlot(GlassBenchMenu.GLASS).getItem().getCount() == 2, "Vier Fenster kosten nicht vier Scheiben: "
                    + menu.getSlot(GlassBenchMenu.GLASS).getItem());
            helper.assertTrue(menu.getSlot(GlassBenchMenu.GROUND).getItem().getCount() == 1 && menu.getSlot(GlassBenchMenu.FIGURE).getItem().getCount() == 1,
                    "Das Nehmen kostet nicht je einen Farbstoff");
            ItemStack rest = menu.getSlot(GlassBenchMenu.RESULT).getItem();
            helper.assertTrue(rest.getCount() == 2 && StainedWindowItem.pattern(rest) == WindowPattern.LILY,
                    "Aus den letzten zwei Scheiben werden nicht zwei Fenster: " + rest);
            // mit Umschalt ins Inventar: die letzten zwei Fenster, dann ist der letzte Farbstoff fort
            menu.quickMoveStack(player, GlassBenchMenu.RESULT);
            helper.assertTrue(menu.getSlot(GlassBenchMenu.GLASS).getItem().isEmpty() && menu.getSlot(GlassBenchMenu.GROUND).getItem().isEmpty(),
                    "Umschalt-Klick verbraucht die Zutaten nicht");
            int windows = 0;
            for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
                if (stack.is(Glassworks.STAINED_WINDOW_ITEM.get())) {
                    windows += stack.getCount();
                }
            }
            helper.assertTrue(windows == 2, "Mit Umschalt-Klick landen nicht zwei Fenster im Inventar: " + windows);
            helper.assertTrue(menu.getSlot(GlassBenchMenu.RESULT).getItem().isEmpty(), "Ohne Zutaten liegt noch ein Fenster bereit");
            // ein Farbstoff aus dem Inventar geht erst in den Grund, der nächste ins Motiv
            player.getInventory().setItem(0, new ItemStack(Items.DYE.white(), 3));
            int slot = menu.slots.size() - 9;
            menu.quickMoveStack(player, slot);
            helper.assertTrue(menu.getSlot(GlassBenchMenu.GROUND).getItem().is(Items.DYE.white()), "Der Farbstoff landet nicht im Grundplatz");
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /** Das Fenster: gesetzt quer zum Blick, mit Muster und Farben; abgebaut fällt es mit ihnen; gedreht dreht sich die Scheibe. */
    private static void window(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        ServerPlayer player = VampireGameTests.survivor(helper, new Vec3(4.5, 1, 1.5));
        try {
            player.setYRot(0.0f);   // nach Süden
            ItemStack stack = StainedWindowItem.of(WindowPattern.DRAGON, DyeColor.GREEN, DyeColor.RED, 3);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            helper.placeAt(player, stack, new BlockPos(4, 0, 4), Direction.UP);
            BlockState placed = level.getBlockState(helper.absolutePos(new BlockPos(4, 1, 4)));
            helper.assertTrue(placed.getBlock() instanceof StainedWindowBlock, "Das Fenster lässt sich nicht setzen: " + placed);
            helper.assertTrue(placed.getValue(StainedWindowBlock.PATTERN) == WindowPattern.DRAGON && placed.getValue(StainedWindowBlock.GROUND) == DyeColor.GREEN
                    && placed.getValue(StainedWindowBlock.FIGURE) == DyeColor.RED, "Das gesetzte Fenster hat nicht Muster und Farben des Gegenstands: " + placed);
            helper.assertTrue(placed.getValue(StainedWindowBlock.AXIS) == Direction.Axis.X, "Die Scheibe steht nicht quer zum Blick: " + placed);
            helper.assertTrue(placed.rotate(Rotation.CLOCKWISE_90).getValue(StainedWindowBlock.AXIS) == Direction.Axis.Z, "Gedreht dreht sich die Scheibe nicht");
            ItemStack clone = placed.getBlock() instanceof StainedWindowBlock block
                    ? placed.getCloneItemStack(level, helper.absolutePos(new BlockPos(4, 1, 4)), false) : ItemStack.EMPTY;
            helper.assertTrue(StainedWindowItem.pattern(clone) == WindowPattern.DRAGON && StainedWindowItem.ground(clone) == DyeColor.GREEN,
                    "Mittelklick gibt nicht dasselbe Fenster: " + clone);
            // abbauen: das Fenster fällt mit Muster und Farben
            level.destroyBlock(helper.absolutePos(new BlockPos(4, 1, 4)), true, player);
            List<ItemEntity> drops = helper.getEntities(EntityTypes.ITEM, new BlockPos(4, 1, 4), 2.0);
            helper.assertTrue(drops.size() == 1, "Abgebaut fällt nicht genau ein Fenster: " + drops.size());
            ItemStack drop = drops.get(0).getItem();
            helper.assertTrue(StainedWindowItem.pattern(drop) == WindowPattern.DRAGON && StainedWindowItem.ground(drop) == DyeColor.GREEN
                    && StainedWindowItem.figure(drop) == DyeColor.RED, "Das abgebaute Fenster verliert Muster oder Farben: " + drop);
            drops.forEach(e -> e.discard());
            // im Kreativ-Tab je Muster ein Fenster
            Set<WindowPattern> shown = EnumSet.noneOf(WindowPattern.class);
            for (ItemStack window : Glassworks.windows()) {
                shown.add(StainedWindowItem.pattern(window));
            }
            helper.assertTrue(shown.size() == WindowPattern.values().length, "Nicht jedes Muster liegt im Kreativ-Tab: " + shown);
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /** Die Glashütte: Tisch vor dem Ofen, ein Bett, Fenster in allen Mustern; der Glasbläser arbeitet dort und handelt mit Fenstern. */
    private static void glassworks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(Profession.GLASSBLOWER.workplace() == BuildingType.GLASSWORKS && Profession.GLASSBLOWER.trader(),
                "Der Glasbläser arbeitet nicht in der Glashütte oder handelt nicht");
        helper.assertTrue(Profession.GLASSBLOWER.workItem().is(Glassworks.GLASS_PIPE.get()), "Der Glasbläser hält bei der Arbeit nicht die Pfeife");
        long windowOffers = Trading.baseOffers(Profession.GLASSBLOWER).stream().filter(o -> o.get().is(Glassworks.STAINED_WINDOW_ITEM.get())).count();
        helper.assertTrue(windowOffers >= 4, "Der Glasbläser verkauft kaum Fenster: " + windowOffers);
        Blueprint plan = BuildingType.GLASSWORKS.blueprint();
        helper.assertTrue(plan.beds().size() == 1 && BuildingType.GLASSWORKS.beds() == 1, "Die Glashütte hat nicht genau ein Bett");
        helper.assertTrue(plan.workSpot() != null, "Die Glashütte hat keinen Arbeitsplatz");
        BlockPos origin = helper.absolutePos(new BlockPos(7, 2, 7));
        plan.placeAll(level, origin, Rotation.NONE);
        BlockState bench = level.getBlockState(origin.offset(plan.anchor("bench", BlockPos.ZERO)));
        helper.assertTrue(bench.is(Glassworks.GLASS_BENCH.get()) && bench.getValue(GlassBenchBlock.FACING) == Direction.NORTH,
                "Der Glasbläsertisch steht nicht an seinem Platz: " + bench);
        helper.assertTrue(level.getBlockState(origin.offset(plan.anchor("furnace", BlockPos.ZERO))).is(Blocks.CAMPFIRE), "Im Glasofen brennt kein Feuer");
        Set<WindowPattern> patterns = EnumSet.noneOf(WindowPattern.class);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-5, 0, -5), origin.offset(5, 12, 6))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof StainedWindowBlock) {
                patterns.add(state.getValue(StainedWindowBlock.PATTERN));
            }
        }
        helper.assertTrue(patterns.size() == WindowPattern.values().length, "In den Wänden der Glashütte fehlen Muster: " + patterns);
        helper.succeed();
    }
}
