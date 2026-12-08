package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import io.github.sirschrolli.kingdomsatwar.trade.Caravan;
import io.github.sirschrolli.kingdomsatwar.trade.CaravanLeader;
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
 * Durchgängen (sie stellen die Uhr der Welt). Seit 2.3.1 der Kartentisch: die Rechnung der Karawane (Weite, Nachfrage, Sättigung,
 * Proviant, Gefahr, Dauer), der Tisch selbst, der Aufbruch (Kosten, Ladung, Lamas, die niemand anfassen kann, der Tisch hält),
 * die Heimkehr mit dem Erlös (nach einem Überfall die Hälfte) und die Landkarte.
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
    // Kartentisch und Karawane (2.3.1)
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CARAVAN =
            ModGameTests.TEST_FUNCTIONS.register("caravan_math", () -> TradeGameTests::caravanMath);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MAP_TABLE =
            ModGameTests.TEST_FUNCTIONS.register("map_table_place", () -> TradeGameTests::mapTablePlace);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DISPATCH =
            ModGameTests.TEST_FUNCTIONS.register("map_table_dispatch", () -> TradeGameTests::dispatch);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HOMECOMING =
            ModGameTests.TEST_FUNCTIONS.register("map_table_homecoming", () -> TradeGameTests::homecoming);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TERRAIN =
            ModGameTests.TEST_FUNCTIONS.register("map_table_terrain", () -> TradeGameTests::terrain);

    private TradeGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(PRICES, STALL, TILL, MENU, CARAVAN, MAP_TABLE, DISPATCH, HOMECOMING, TERRAIN)) {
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

    // =====================================================================================
    // Kartentisch und Karawane (2.3.1)
    // =====================================================================================

    /** Stellt einen Kartentisch auf (Blick nach Norden) und gibt ihn {@code owner} (oder niemandem). */
    private static io.github.sirschrolli.kingdomsatwar.trade.MapTableBlockEntity mapTable(GameTestHelper helper, BlockPos pos,
            @org.jspecify.annotations.Nullable ServerPlayer owner) {
        helper.setBlock(pos, Trade.MAP_TABLE.get().defaultBlockState());
        BlockPos abs = helper.absolutePos(pos);
        if (owner != null) {
            Trade.MAP_TABLE.get().setPlacedBy(helper.getLevel(), abs, helper.getLevel().getBlockState(abs), owner, new ItemStack(Trade.MAP_TABLE.get()));
        }
        if (!(helper.getLevel().getBlockEntity(abs) instanceof io.github.sirschrolli.kingdomsatwar.trade.MapTableBlockEntity table)) {
            throw helper.assertionException("Kein Kartentisch bei " + pos);
        }
        return table;
    }

    /**
     * Die Rechnung der Karawane: Weite (je 100 Blöcke 1,5 %, höchstens 40 %), Proviant und Geleit, Gefahr (mit Geleit zwei Fünftel),
     * Dauer, Nachfrage (+20 %), Sättigung (das zweite Bündel derselben Ware bringt 15 % weniger – Aufteilen hilft nicht, Mischen
     * schon), die Hälfte nach einem Überfall, was ein Dorf sucht (fest für drei Tage) und eine Fahrt, die gespeichert wird.
     */
    private static void caravanMath(GameTestHelper helper) {
        helper.assertTrue(Caravan.distanceBonus(0) == 0.0 && Math.abs(Caravan.distanceBonus(400) - 0.06) < 1.0e-9
                && Caravan.distanceBonus(50000) == 0.40, "Weite");
        helper.assertTrue(Caravan.fee(150) == 2 && Caravan.fee(600) == 5 && Caravan.escortFee(600) == 13, "Proviant und Geleit");
        helper.assertTrue(Math.abs(Caravan.risk(600, false) - 0.08) < 1.0e-9 && Math.abs(Caravan.risk(600, true) - 0.032) < 1.0e-9
                && Caravan.risk(100000, false) == 0.25, "Gefahr");
        helper.assertTrue(Caravan.duration(600) == 5200, "Dauer: " + Caravan.duration(600));
        List<ItemStack> one = List.of(new ItemStack(Items.WHEAT, 64));
        double full = Caravan.revenue(one, 0, List.of(), false);
        helper.assertTrue(Math.abs(full - 16.0) < 1.0e-9, "64 Weizen: " + full);
        double two = Caravan.revenue(List.of(new ItemStack(Items.WHEAT, 64), new ItemStack(Items.WHEAT, 64)), 0, List.of(), false);
        helper.assertTrue(Math.abs(two - 16.0 * 1.85) < 1.0e-9, "Das zweite Bündel ist nicht weniger wert: " + two);
        double split = Caravan.revenue(List.of(new ItemStack(Items.WHEAT, 32), new ItemStack(Items.WHEAT, 32), new ItemStack(Items.WHEAT, 32),
                new ItemStack(Items.WHEAT, 32)), 0, List.of(), false);
        helper.assertTrue(Math.abs(split - two) < 1.0e-9, "Aufteilen umgeht die Sättigung: " + split);
        double mixed = Caravan.revenue(List.of(new ItemStack(Items.WHEAT, 64), new ItemStack(Items.CARROT, 64)), 0, List.of(), false);
        helper.assertTrue(mixed > two, "Gemischte Ladung bringt nicht mehr");
        double many = Caravan.revenue(java.util.Collections.nCopies(9, new ItemStack(Items.WHEAT, 64)), 0, List.of(), false);
        helper.assertTrue(Math.abs(many - 16.0 * (1 + 0.85 + 0.7 + 0.55 + 0.4 * 5)) < 1.0e-9, "Neun Stapel Weizen: " + many);
        double wanted = Caravan.revenue(one, 0, List.of(MarketPrices.Category.GRAIN), false);
        helper.assertTrue(Math.abs(wanted - 16.0 * 1.2) < 1.0e-9, "Gesuchtes bringt nicht 20 % mehr: " + wanted);
        double far = Caravan.revenue(one, 400, List.of(), true);
        helper.assertTrue(Math.abs(far - 16.0 * 0.7 * 1.06) < 1.0e-6, "Weite und Härte: " + far);
        helper.assertTrue(Caravan.revenue(List.of(new ItemStack(Items.DIAMOND, 10)), 400, List.of(), false) == 0.0, "Diamanten verkauft");
        BlockPos village = new BlockPos(812, 70, -340);
        Caravan.Trip trip = new Caravan.Trip(village, "Eichenfurt", one, 100L, 9300L, true, 31, true, List.of(0, 3));
        helper.assertTrue(trip.payout() == 15, "Nach dem Überfall nicht die Hälfte");
        helper.assertTrue(trip.leg(100L) == 0 && trip.leg(4100L) == 1 && trip.leg(9000L) == 2, "Wegstücke");
        var saved = Caravan.Trip.CODEC.encodeStart(helper.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), trip)
                .getOrThrow();
        Caravan.Trip loaded = Caravan.Trip.CODEC.parse(helper.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), saved)
                .getOrThrow();
        helper.assertTrue(loaded.target().equals(village) && loaded.name().equals("Eichenfurt") && loaded.revenue() == 31 && loaded.robbed()
                && loaded.escort() && loaded.back() == 9300L && loaded.cargo().size() == 1 && loaded.cargo().get(0).getCount() == 64
                && loaded.demanded().equals(List.of(0, 3)), "Die Fahrt übersteht das Speichern nicht");
        // was ein Dorf sucht: zwei verschiedene Gruppen, drei Tage lang dieselben, irgendwann andere
        List<MarketPrices.Category> first = Caravan.demand(village, 0);
        helper.assertTrue(first.size() == 2 && first.get(0) != first.get(1), "Nicht zwei verschiedene Gruppen gesucht");
        helper.assertTrue(first.equals(Caravan.demand(village, 2)), "Die Nachfrage wechselt vor dem dritten Tag");
        boolean changes = false;
        for (long day = 3; day < 90 && !changes; day += 3) {
            changes = !Caravan.demand(village, day).equals(first);
        }
        helper.assertTrue(changes, "Die Nachfrage wechselt nie");
        helper.succeed();
    }

    /** Der Tisch: Besitzer, Ladung nur aus Marktwaren, die Kasse wechselt, beim Abbau fällt alles heraus. */
    private static void mapTablePlace(GameTestHelper helper) {
        floor(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        BlockPos pos = new BlockPos(4, 1, 4);
        var table = mapTable(helper, pos, owner);
        helper.assertTrue(table.mayOpen(owner) && table.ownerName().equals(owner.getName().getString()), "Der Tisch gehört nicht dem, der ihn aufstellt");
        helper.assertTrue(table.canPlaceItem(0, new ItemStack(Items.WHEAT)), "Weizen lässt sich nicht laden");
        helper.assertFalse(table.canPlaceItem(0, new ItemStack(Items.DIAMOND)), "Diamanten als Ladung");
        helper.assertFalse(table.canPlaceItem(io.github.sirschrolli.kingdomsatwar.trade.MapTableBlockEntity.BRONZE, new ItemStack(Coin.BRONZE.item())),
                "Münzen in die Kasse gelegt");
        var menu = (io.github.sirschrolli.kingdomsatwar.trade.MapTableMenu) table.createMenu(1, owner.getInventory(), owner);
        helper.assertTrue(menu != null && !menu.getSlot(0).mayPlace(new ItemStack(Items.IRON_INGOT)) && menu.getSlot(8).mayPlace(new ItemStack(Items.BEEF)),
                "Das Fenster nimmt die falschen Waren");
        table.deposit(100);
        helper.assertTrue(table.till() == 100 && table.getItem(io.github.sirschrolli.kingdomsatwar.trade.MapTableBlockEntity.GOLD).getCount() == 1,
                "Die Kasse wechselt nicht: " + table.till());
        table.setItem(0, new ItemStack(Items.WHEAT, 10));
        helper.assertFalse(table.away(), "Ohne Fahrt unterwegs");
        helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
        helper.runAfterDelay(2, () -> {
            helper.assertItemEntityPresent(Trade.MAP_TABLE.get().asItem(), pos, 3.0);
            helper.assertItemEntityPresent(Items.WHEAT, pos, 3.0);
            helper.assertItemEntityPresent(Coin.GOLD.item(), pos, 3.0);
            helper.succeed();
        });
    }

    /**
     * Der Aufbruch: Das nahe Dorf lässt sich nicht wählen, das ferne schon; die Karawane nimmt nur Marktwaren mit, der Proviant
     * wird bezahlt, eine zweite Fahrt und der Geleitschutz lassen sich nicht mehr ändern, und der Tisch hält. Der Führer zieht mit
     * zwei Packlamas los – an die sich niemand heranmachen kann.
     */
    private static void dispatch(GameTestHelper helper) {
        floor(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        owner.getInventory().clearContent();
        owner.getInventory().setItem(5, new ItemStack(Coin.SILVER.item(), 2));
        BlockPos pos = new BlockPos(4, 1, 4);
        var table = mapTable(helper, pos, owner);
        BlockPos abs = helper.absolutePos(pos);
        table.setVillages(List.of(new io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator.Found(abs.offset(400, 0, 0), "Eichenfurt",
                        io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle.TIMBER),
                new io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLocator.Found(abs.offset(60, 0, 30), "Nahdorf",
                        io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle.CLAY)));
        helper.assertFalse(table.select(0), "Ein Dorf um die Ecke lässt sich wählen");
        helper.assertTrue(table.select(1), "Das ferne Dorf lässt sich nicht wählen");
        helper.assertFalse(table.dispatch(owner), "Ohne Ladung aufgebrochen");
        table.setItem(0, new ItemStack(Items.WHEAT, 64));
        table.setItem(2, new ItemStack(Items.DIAMOND, 3));
        helper.assertTrue(table.cost() == 4, "Proviant für 400 Blöcke: " + table.cost());
        helper.assertTrue(table.dispatch(owner), "Die Karawane bricht nicht auf");
        helper.assertTrue(table.trip() != null && table.trip().name().equals("Eichenfurt") && table.getItem(0).isEmpty(), "Die Ladung ist nicht fort");
        helper.assertTrue(table.getItem(2).is(Items.DIAMOND), "Die Diamanten gingen mit");
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.economy.Coins.total(owner) == 14, "Proviant nicht bezahlt: "
                + io.github.sirschrolli.kingdomsatwar.economy.Coins.total(owner));
        long day = Math.floorDiv(helper.getLevel().getOverworldClockTime(), 24000L);
        boolean grain = Caravan.demand(abs.offset(400, 0, 0), day).contains(MarketPrices.Category.GRAIN);
        int expected = (int) Math.floor(16.0 * (1.06 + (grain ? Caravan.DEMAND_BONUS : 0.0)));
        helper.assertTrue(table.trip().revenue() == expected, "Erlös für 64 Weizen über 400 Blöcke: " + table.trip().revenue() + " statt " + expected);
        // eine zweite Fahrt, der Geleitschutz während der Fahrt, Abbauen: alles nicht
        table.setItem(0, new ItemStack(Items.CARROT, 20));
        helper.assertFalse(table.dispatch(owner), "Zwei Karawanen zugleich");
        var menu = (io.github.sirschrolli.kingdomsatwar.trade.MapTableMenu) table.createMenu(1, owner.getInventory(), owner);
        menu.clickMenuButton(owner, io.github.sirschrolli.kingdomsatwar.trade.MapTableMenu.ESCORT);
        helper.assertFalse(table.escort(), "Geleitschutz während der Fahrt gebucht");
        helper.assertTrue(table.away(), "Der Tisch weiß nicht, dass die Karawane fort ist");
        helper.assertTrue(helper.getLevel().getBlockState(abs).getDestroyProgress(owner, helper.getLevel(), abs) == 0.0f, "Der Tisch lässt sich abbauen");
        helper.runAfterDelay(3, () -> {
            List<CaravanLeader> leaders = helper.getLevel().getEntitiesOfClass(CaravanLeader.class, new net.minecraft.world.phys.AABB(abs).inflate(10),
                    leader -> !leader.delivering());
            helper.assertTrue(leaders.size() == 1, "Kein aufbrechender Karawanenführer: " + leaders.size());
            CaravanLeader leader = leaders.get(0);
            helper.assertTrue(leader.pack().size() == 2, "Nicht zwei Packlamas");
            for (var llama : leader.pack()) {
                helper.assertTrue(llama.entityTags().contains(CaravanLeader.PACK_TAG) && llama.isLeashed() && llama.isInvulnerable() && llama.hasChest(),
                        "Ein Packlama ohne Schlagwort, Strick, Kisten oder Schutz");
                owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                owner.interactOn(llama, InteractionHand.MAIN_HAND, llama.position());
                helper.assertTrue(llama.isLeashed() && !llama.isVehicle(), "Am Packlama lässt sich etwas machen");
            }
            leader.discard();
            helper.runAfterDelay(1, () -> {
                for (var llama : leader.pack()) {
                    helper.assertTrue(llama.isRemoved(), "Die Lamas bleiben, wenn der Führer geht");
                }
                helper.succeed();
            });
        });
    }

    /**
     * Die Heimkehr: Ist die Fahrt um und jemand in der Nähe, kommt die Karawane aus der Richtung des Dorfs und legt den Erlös in die
     * Kasse, sobald sie am Tisch ist; nach einem Überfall ist es nur die Hälfte. Danach lässt sich der Tisch wieder abbauen.
     */
    private static void homecoming(GameTestHelper helper) {
        floor(helper);
        BlockPos pos = new BlockPos(4, 1, 4);
        var table = mapTable(helper, pos, null);
        BlockPos abs = helper.absolutePos(pos);
        long now = helper.getLevel().getGameTime();
        // die Fahrt ist noch nicht um (sonst legte der Tisch selbst den Erlös hin, weil niemand zusieht) – die Heimkehr lösen wir selbst aus
        table.setTrip(new Caravan.Trip(abs.offset(0, 0, 500), "Eichenfurt", List.of(new ItemStack(Items.WHEAT, 64)), now - 1000L, now + 100000L,
                false, 100, false, List.of()));
        helper.assertTrue(table.away(), "Während der Fahrt nicht unterwegs");
        // im Spiel erscheint sie 34 Blöcke vor dem Tisch; im Test läuft die Welt nur rund um den Tisch – hier also näher
        helper.assertTrue(table.homecoming(helper.getLevel(), 4.0), "Die Karawane kommt nicht heim");
        // (nur die heimkehrende Karawane dieses Tischs – die Tests laufen nebeneinander)
        List<CaravanLeader> leaders = helper.getLevel().getEntitiesOfClass(CaravanLeader.class, new net.minecraft.world.phys.AABB(abs).inflate(8),
                CaravanLeader::delivering);
        helper.assertTrue(leaders.size() == 1, "Kein heimkehrender Karawanenführer: " + leaders.size());
        CaravanLeader leader = leaders.get(0);
        helper.assertTrue(leader.getZ() > abs.getZ() + 3, "Die Karawane kommt nicht aus der Richtung des Dorfs");
        // ein Stück weiter ist er am Tisch
        leader.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 2.5, 180.0f, 0.0f);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(table.trip() == null && table.till() == 100 && table.lastPayout() == 100 && !table.lastRobbed(),
                    "Der Erlös ist nicht in der Kasse: " + table.till());
            helper.assertFalse(table.away(), "Nach der Heimkehr noch unterwegs");
            helper.assertFalse(leader.delivering(), "Der Führer liefert zweimal");
            // ein Überfall: nur die Hälfte
            long later = helper.getLevel().getGameTime();
            table.setTrip(new Caravan.Trip(abs.offset(500, 0, 0), "Eichenfurt", List.of(new ItemStack(Items.WHEAT, 64)), later - 1000L, later - 1L,
                    false, 31, true, List.of()));
            table.arrive(helper.getLevel());
            helper.assertTrue(table.till() == 115 && table.lastPayout() == 15 && table.lastRobbed() && table.trips() == 2,
                    "Nach dem Überfall: " + table.till());
            leader.discard();
            helper.succeed();
        });
    }

    /** Die Landkarte: 168 × 168 Punkte, jede Landschaft bekannt, die Schummerung in drei Stufen. */
    private static void terrain(GameTestHelper helper) {
        byte[] map = io.github.sirschrolli.kingdomsatwar.trade.TerrainMap.renderNow(helper.getLevel(), 0, 0);
        int size = io.github.sirschrolli.kingdomsatwar.trade.TerrainMap.SIZE;
        helper.assertTrue(map.length == size * size, "Die Karte hat " + map.length + " Punkte");
        for (byte b : map) {
            int kind = b & 31;
            int shade = (b >> 5) & 3;
            helper.assertTrue(kind <= io.github.sirschrolli.kingdomsatwar.trade.TerrainMap.MAGIC && shade <= 2, "Unbekannter Punkt " + b);
        }
        helper.succeed();
    }
}
