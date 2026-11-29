package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import io.github.sirschrolli.kingdomsatwar.trade.MarketPrices;
import io.github.sirschrolli.kingdomsatwar.trade.MarketStallBlock;
import io.github.sirschrolli.kingdomsatwar.trade.MarketStallBlockEntity;
import io.github.sirschrolli.kingdomsatwar.trade.MarketStallMenu;
import io.github.sirschrolli.kingdomsatwar.trade.MarketVisitGoal;
import java.util.List;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Handels (2.3): die Marktpreise (Posten, Härte, Sterne, was der Markt nicht nimmt), der Marktstand mit zwei Hälften
 * (aufstellen, umfärben, abbauen), die Kasse (Münzen werden gewechselt), das Fenster (nur Marktwaren in die Auslage), der Verkauf
 * an einen Dorfbewohner, der selbst hinübergeht, und die Nacht (geschlossen). Die Tests mit Tageszeit laufen in eigenen
 * Durchgängen (sie stellen die Uhr der Welt).
 */
final class TradeGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRICES =
            ModGameTests.TEST_FUNCTIONS.register("market_prices", () -> TradeGameTests::prices);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STALL =
            ModGameTests.TEST_FUNCTIONS.register("market_stall_place", () -> TradeGameTests::place);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TILL =
            ModGameTests.TEST_FUNCTIONS.register("market_stall_till", () -> TradeGameTests::till);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MENU =
            ModGameTests.TEST_FUNCTIONS.register("market_stall_menu", () -> TradeGameTests::menu);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SALE =
            ModGameTests.TEST_FUNCTIONS.register("market_stall_sale", () -> TradeGameTests::sale);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NIGHT =
            ModGameTests.TEST_FUNCTIONS.register("market_stall_night", () -> TradeGameTests::night);

    private TradeGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(PRICES, STALL, TILL, MENU)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        Holder<TestEnvironmentDefinition<?>> day = event.registerEnvironment(KingdomsAtWar.id("market_day"));
        event.registerTest(SALE.getId(), new FunctionGameTestInstance(SALE.key(),
                new TestData<>(day, Level.OVERWORLD, ARENA, 500, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        Holder<TestEnvironmentDefinition<?>> night = event.registerEnvironment(KingdomsAtWar.id("market_night"));
        event.registerTest(NIGHT.getId(), new FunctionGameTestInstance(NIGHT.key(),
                new TestData<>(night, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static void time(GameTestHelper helper, int ticks) {
        ServerLevel level = helper.getLevel();
        level.dimensionType().defaultClock().ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, ticks));
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
    }

    /** Stellt einen Marktstand auf (Blick nach Norden, beide Hälften) und gibt ihn {@code owner}. */
    private static MarketStallBlockEntity stall(GameTestHelper helper, BlockPos pos, ServerPlayer owner) {
        BlockState state = Trade.MARKET_STALL.get().defaultBlockState().setValue(MarketStallBlock.FACING, Direction.NORTH);
        helper.setBlock(pos, state);
        BlockPos abs = helper.absolutePos(pos);
        state.getBlock().setPlacedBy(helper.getLevel(), abs, helper.getLevel().getBlockState(abs), owner, new ItemStack(Trade.MARKET_STALL.get()));
        if (!(helper.getLevel().getBlockEntity(abs) instanceof MarketStallBlockEntity stall)) {
            throw helper.assertionException("Kein Marktstand bei " + pos);
        }
        return stall;
    }

    // =====================================================================================
    // Preise
    // =====================================================================================

    /** Posten wie bei den Dorfbewohnern, unter Härte 70 %, Sterne bei Getränken; Erze, Waffen und Goldäpfel nimmt der Markt nicht. */
    private static void prices(GameTestHelper helper) {
        MarketPrices.Lot wheat = MarketPrices.lot(new ItemStack(Items.WHEAT));
        helper.assertTrue(wheat != null && wheat.count() == 20 && wheat.bronze() == 5, "Weizen: 20 für 5 Bronze");
        helper.assertTrue(Math.abs(MarketPrices.value(new ItemStack(Items.WHEAT, 64), 20, false) - 5.0) < 1.0e-6, "20 Weizen bringen 5 Bronze");
        helper.assertTrue(Math.abs(MarketPrices.value(new ItemStack(Items.WHEAT, 64), 20, true) - 3.5) < 1.0e-6, "Unter Härte 3,5 Bronze");
        helper.assertTrue(MarketPrices.sellable(new ItemStack(Items.WOOL.pick(DyeColor.BLUE))), "Blaue Wolle nimmt der Markt nicht");
        helper.assertTrue(MarketPrices.sellable(new ItemStack(ModItems.MEAT_PIE.get())), "Fleischpastete nimmt der Markt nicht");
        for (var item : List.of(Items.DIAMOND, Items.IRON_INGOT, Items.IRON_SWORD, Items.GOLDEN_APPLE, Items.EMERALD)) {
            helper.assertFalse(MarketPrices.sellable(new ItemStack(item)), item + " lässt sich auf dem Markt verkaufen");
        }
        // Getränke: drei Sterne sind der Preis, fünf Sterne mehr
        ItemStack ale = new ItemStack(ModItems.ALE.get());
        double three = MarketPrices.value(ale, 1, false);
        ItemStack fine = ale.copy();
        fine.set(io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents.BREW.get(),
                new io.github.sirschrolli.kingdomsatwar.brewing.Brew(java.util.Optional.empty(), 5, 0, 0));
        helper.assertTrue(MarketPrices.value(fine, 1, false) > three * 1.5, "Fünf Sterne bringen nicht mehr");
        // Braten bringt mehr als roh, aber nicht das Vielfache
        double raw = MarketPrices.value(new ItemStack(Items.BEEF), 1, false);
        double cooked = MarketPrices.value(new ItemStack(Items.COOKED_BEEF), 1, false);
        helper.assertTrue(cooked > raw && cooked < raw * 2.0, "Braten: roh " + raw + ", gebraten " + cooked);
        helper.succeed();
    }

    // =====================================================================================
    // Der Stand
    // =====================================================================================

    /** Zwei Hälften, der Besitzer, umfärben (beide Hälften), die obere abbauen nimmt die untere mit (ein Stand fällt heraus). */
    private static void place(GameTestHelper helper) {
        floor(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);   // im Kreativmodus verbraucht sich kein Farbstoff
        BlockPos pos = new BlockPos(4, 1, 4);
        MarketStallBlockEntity stall = stall(helper, pos, owner);
        helper.assertBlockPresent(Trade.MARKET_STALL.get(), pos.above());
        helper.assertTrue(helper.getBlockState(pos.above()).getValue(MarketStallBlock.HALF) == DoubleBlockHalf.UPPER, "Oben keine Markise");
        helper.assertTrue(owner.getUUID().equals(stall.owner()), "Der Stand gehört nicht dem, der ihn aufstellt");
        // umfärben mit Farbstoff (oben angeklickt)
        ItemStack dye = new ItemStack(Items.DYE.pick(DyeColor.BLUE), 2);
        owner.setItemInHand(InteractionHand.MAIN_HAND, dye);
        BlockPos top = helper.absolutePos(pos.above());
        helper.getBlockState(pos.above()).useItemOn(dye, helper.getLevel(), owner, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(top), Direction.NORTH, top, false));
        helper.assertTrue(helper.getBlockState(pos).getValue(MarketStallBlock.COLOR) == DyeColor.BLUE, "Unten nicht umgefärbt");
        helper.assertTrue(helper.getBlockState(pos.above()).getValue(MarketStallBlock.COLOR) == DyeColor.BLUE, "Oben nicht umgefärbt");
        helper.assertTrue(dye.getCount() == 1, "Der Farbstoff wird nicht verbraucht");
        // die obere Hälfte fort: die untere geht mit, ein Stand und die Waren fallen heraus
        stall.setItem(0, new ItemStack(Items.WHEAT, 10));
        helper.getLevel().destroyBlock(top, true);
        helper.runAfterDelay(2, () -> {
            helper.assertBlockNotPresent(Trade.MARKET_STALL.get(), pos);
            helper.assertItemEntityPresent(Trade.MARKET_STALL.get().asItem(), pos, 3.0);
            helper.assertItemEntityPresent(Items.WHEAT, pos, 3.0);
            helper.succeed();
        });
    }

    /** Die Kasse wechselt in große Münzen; was nicht mehr hineinpasst, wartet (und fällt beim Abbau mit heraus). */
    private static void till(GameTestHelper helper) {
        floor(helper);
        MarketStallBlockEntity stall = stall(helper, new BlockPos(4, 1, 4), helper.makeMockServerPlayerInLevel());
        helper.assertTrue(stall.till() == 0, "Neue Kasse nicht leer");
        // 100 Bronze = 1 Gold 2 Silber 1 Bronze
        for (int i = 0; i < 100; i++) {
            stallDeposit(stall, 1);
        }
        helper.assertTrue(stall.till() == 100, "Kasse: " + stall.till());
        helper.assertTrue(stall.getItem(MarketStallBlockEntity.GOLD).is(Coin.GOLD.item()) && stall.getItem(MarketStallBlockEntity.GOLD).getCount() == 1,
                "Kein Gold in der Kasse");
        helper.assertTrue(stall.getItem(MarketStallBlockEntity.SILVER).getCount() == 2 && stall.getItem(MarketStallBlockEntity.BRONZE).getCount() == 1,
                "Silber und Bronze falsch gewechselt");
        // in die Kasse legt man nichts, in die Auslage nur Marktwaren
        helper.assertFalse(stall.canPlaceItem(MarketStallBlockEntity.BRONZE, new ItemStack(Coin.BRONZE.item())), "Münzen lassen sich hineinlegen");
        helper.assertFalse(stall.canPlaceItem(0, new ItemStack(Items.DIAMOND)), "Diamanten in der Auslage");
        helper.assertTrue(stall.canPlaceItem(0, new ItemStack(Items.CARROT)), "Karotten nicht in der Auslage");
        // ein Trichter darunter holt nur Münzen
        helper.assertTrue(stall.canTakeItemThroughFace(MarketStallBlockEntity.GOLD, stall.getItem(MarketStallBlockEntity.GOLD), Direction.DOWN),
                "Ein Trichter holt keine Münzen");
        helper.assertFalse(stall.canTakeItemThroughFace(0, new ItemStack(Items.CARROT), Direction.DOWN), "Ein Trichter holt die Ware");
        helper.succeed();
    }

    private static void stallDeposit(MarketStallBlockEntity stall, int bronze) {
        try {
            var method = MarketStallBlockEntity.class.getDeclaredMethod("deposit", int.class);
            method.setAccessible(true);
            method.invoke(stall, bronze);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Das Fenster: Marktwaren in die Auslage (auch mit Umschalt), anderes nicht; aus der Kasse nur heraus. */
    private static void menu(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        MarketStallBlockEntity stall = stall(helper, new BlockPos(4, 1, 4), player);
        MarketStallMenu menu = (MarketStallMenu) stall.createMenu(1, player.getInventory(), player);
        helper.assertTrue(menu != null, "Kein Fenster");
        helper.assertFalse(menu.getSlot(0).mayPlace(new ItemStack(Items.IRON_INGOT)), "Eisen in der Auslage");
        helper.assertTrue(menu.getSlot(0).mayPlace(new ItemStack(Items.POTATO)), "Kartoffeln nicht in der Auslage");
        helper.assertFalse(menu.getSlot(MarketStallBlockEntity.BRONZE).mayPlace(new ItemStack(Coin.BRONZE.item())), "Münzen in die Kasse gelegt");
        // mit Umschalt aus dem Inventar in die Auslage
        player.getInventory().setItem(9, new ItemStack(Items.POTATO, 30));
        player.getInventory().setItem(10, new ItemStack(Items.DIAMOND, 3));
        int potatoSlot = MarketStallBlockEntity.SLOTS + 0;   // das erste Feld des Inventars (oben links) ist Platz 9 des Inventars
        menu.quickMoveStack(player, potatoSlot);
        menu.quickMoveStack(player, potatoSlot + 1);
        helper.assertTrue(stall.getItem(0).is(Items.POTATO) && stall.getItem(0).getCount() == 30, "Die Kartoffeln liegen nicht in der Auslage");
        helper.assertTrue(player.getInventory().getItem(10).is(Items.DIAMOND), "Die Diamanten wanderten mit");
        helper.succeed();
    }

    /** Am Tag geht ein Dorfbewohner von selbst zum Stand und kauft einen Posten: Ware fort, Münzen in der Kasse. */
    private static void sale(GameTestHelper helper) {
        time(helper, 6000);
        floor(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos pos = new BlockPos(4, 1, 6);
        MarketStallBlockEntity stall = stall(helper, pos, owner);
        stall.setItem(0, new ItemStack(Items.WHEAT, 40));
        VillagerEntity villager = ModEntities.VILLAGER.get().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        if (villager == null) {
            throw helper.assertionException("Kein Dorfbewohner");
        }
        Vec3 start = helper.absoluteVec(new Vec3(4.5, 1, 1.5));
        villager.snapTo(start.x, start.y, start.z, 0.0f, 0.0f);
        helper.getLevel().addFreshEntity(villager);
        stall.hurry();
        helper.succeedWhen(() -> {
            helper.assertTrue(stall.till() > 0, "Noch nichts verkauft");
            helper.assertTrue(stall.getItem(0).getCount() == 20, "Nicht ein Posten verkauft: " + stall.getItem(0).getCount());
            helper.assertTrue(stall.till() == 5, "20 Weizen bringen 5 Bronze, nicht " + stall.till());
            helper.assertFalse(MarketVisitGoal.invited(villager), "Der Kunde bleibt eingeladen");
            helper.assertTrue(villager.distanceToSqr(Vec3.atCenterOf(helper.absolutePos(pos))) < 3.5 * 3.5,
                    "Der Kunde kaufte aus der Ferne");
        });
    }

    /** In der Nacht ist der Markt geschlossen: Es kommt niemand, und auch ein Kunde vor der Theke kauft nichts. */
    private static void night(GameTestHelper helper) {
        time(helper, 18000);
        floor(helper);
        MarketStallBlockEntity stall = stall(helper, new BlockPos(4, 1, 4), helper.makeMockServerPlayerInLevel());
        stall.setItem(0, new ItemStack(Items.CARROT, 22));
        helper.runAfterDelay(2, () -> {
            helper.assertFalse(MarketStallBlockEntity.open(helper.getLevel()), "Um Mitternacht ist Markt");
            helper.assertFalse(stall.sellTo(helper.getLevel(), null), "In der Nacht wird verkauft");
            helper.assertTrue(stall.getItem(0).getCount() == 22 && stall.till() == 0, "Die Ware ist weg");
            helper.succeed();
        });
    }
}
