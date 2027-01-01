package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.festival.Festivals;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairProp;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairPropEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Fairs;
import io.github.sirschrolli.kingdomsatwar.festival.fair.KeeperEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Market;
import io.github.sirschrolli.kingdomsatwar.festival.fair.MarketEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Markets;
import io.github.sirschrolli.kingdomsatwar.festival.fair.PuppetPlay;
import io.github.sirschrolli.kingdomsatwar.fishing.FishingContest;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Der Jahrmarkt (seit 2.0): Alle Buden finden Platz, ohne etwas zu verändern, jeder Händler hat etwas zu verkaufen, ein gekauftes Tier gehört einem, und das Puppenspiel läuft bis zum Ende. */
final class MarketGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LAYOUT = test("market_layout", MarketGameTests::layout);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TRADE = test("market_trade", MarketGameTests::trade);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PUPPETS = test("market_puppets", MarketGameTests::puppets);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CALENDAR = test("market_calendar", MarketGameTests::calendar);

    private MarketGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, LAYOUT, "market_layout", 500);
        TownGameTests.own(event, TRADE, "market_trade", 400);
        TownGameTests.own(event, PUPPETS, "market_puppets", 1200);
        TownGameTests.own(event, CALENDAR, "market_calendar", 60);
    }

    private static MarketEntity square(GameTestHelper helper) {
        Festivals.testTime = 6000L;
        Markets.force(helper.getLevel(), true);
        Fairs.testing = true;
        return MarketEntity.place(helper.getLevel(), helper.absolutePos(new BlockPos(24, TownGameTests.ground(helper) - 1, 24)), "Prüfdorf");
    }

    private static void over(MarketEntity square, ServerPlayer... players) {
        square.discard();
        Markets.reset();
        Festivals.reset();
        Fairs.testing = false;
        for (ServerPlayer player : players) {
            Fix11WesenGameTests.leave(player);
        }
    }

    private static ServerPlayer guest(GameTestHelper helper, String name) {
        return Fix11WesenGameTests.player(helper, name, helper.absoluteVec(new Vec3(24.5, TownGameTests.ground(helper), 24.5)), 0.0f);
    }

    private static void open(GameTestHelper helper, MarketEntity square, Consumer<Market> then) {
        ServerLevel level = helper.getLevel();
        ModGameTests.await(helper, () -> Markets.at(level, square.position()) != null && Markets.stalls(Markets.at(level, square.position())).size() == FairProp.STALLS.size(), 100,
                () -> "Nicht alle Buden finden Platz: " + (Markets.at(level, square.position()) == null ? "kein Markt" : Markets.stalls(Markets.at(level, square.position())).toString()),
                () -> then.accept(Markets.at(level, square.position())));
    }

    private static void layout(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int ground = TownGameTests.ground(helper);
        for (int x = 30; x < 40; x++) {
            for (int z = 18; z < 30; z++) {
                for (int y = 0; y < 4; y++) {
                    helper.setBlock(new BlockPos(x, ground + y, z), Blocks.OAK_PLANKS);
                }
            }
        }
        ServerPlayer player = guest(helper, "Marktbesucher");
        MarketEntity square = square(helper);
        open(helper, square, market -> {
            for (FairProp kind : FairProp.STALLS) {
                FairPropEntity prop = Markets.prop(market, kind);
                Vec3 at = helper.relativeVec(prop.position());
                helper.assertFalse(at.x > 30.0 && at.x < 40.0 && at.z > 18.0 && at.z < 30.0, kind + " steht im Haus");
                for (FairProp other : FairProp.STALLS) {
                    helper.assertFalse(other != kind && Markets.prop(market, other).getBoundingBox().intersects(prop.getBoundingBox()), kind + " steht in " + other);
                }
                KeeperEntity keeper = Markets.keeper(market, kind);
                helper.assertTrue(keeper != null, "Niemand steht an " + kind);
                helper.assertTrue(keeper.canTrade() == kind.stall(), kind + ": verkauft " + keeper.canTrade());
                for (Trading.Offer offer : keeper.baseOffers()) {
                    helper.assertFalse(offer.selling() ? offer.getCoins() <= 0 : offer.get().isEmpty() || offer.giveCoins() <= 0, kind + ": seltsames Angebot " + offer);
                }
                helper.assertTrue(keeper.baseOffers().size() <= 16, kind + " hat " + keeper.baseOffers().size() + " Angebote, da verliert man den Überblick");
            }
            helper.assertTrue(Markets.artists(market).size() == 6, "Vier Gaukler und zwei Spielleute sollten da sein, es sind " + Markets.artists(market).size());
            helper.assertTrue(Markets.children(market).size() == 4, "Vor dem Puppentheater sollten vier Kinder stehen, es sind " + Markets.children(market).size());
            Map<Integer, Vec3> before = new HashMap<>();
            Markets.visitors(market).forEach(who -> before.put(who.getId(), who.position()));
            helper.assertTrue(before.size() >= 4, "Es kommen nur " + before.size() + " Besucher");
            helper.runAfterDelay(160, () -> {
                long moved = Markets.visitors(market).stream().filter(who -> who.position().distanceTo(before.getOrDefault(who.getId(), who.position())) > 1.0).count();
                helper.assertTrue(moved >= 3, "Nur " + moved + " Besucher schlendern herum");
                over(square, player);
                helper.runAfterDelay(5, () -> {
                    helper.assertTrue(level.getEntities(Fairground.REVELLER.get(), helper.getBounds().inflate(8.0), who -> true).isEmpty(), "Nach dem Markt sind noch Besucher da");
                    helper.assertTrue(level.getEntities(Fairground.KEEPER.get(), helper.getBounds().inflate(8.0), who -> true).isEmpty(), "Nach dem Markt sind noch Händler da");
                    helper.assertTrue(level.getEntities(Fairground.PROP.get(), helper.getBounds().inflate(8.0), who -> true).isEmpty(), "Nach dem Markt stehen noch Buden da");
                    helper.succeed();
                });
            });
        });
    }

    private static int find(GameTestHelper helper, ServerPlayer player, KeeperEntity keeper, java.util.function.Predicate<Trading.Offer> which, String what) {
        List<Trading.Offer> offers = Trading.offers(player, keeper);
        for (int i = 0; i < offers.size(); i++) {
            if (which.test(offers.get(i))) {
                return i;
            }
        }
        helper.fail(what + " gibt es nicht");
        return -1;
    }

    private static void before(ServerPlayer player, FairPropEntity prop) {
        Vec3 at = prop.position().add(prop.front().scale(1.9));
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
    }

    private static void trade(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = guest(helper, "Käuferin");
        Coins.give(player, 81 * 40);
        MarketEntity square = square(helper);
        open(helper, square, market -> {
            // ein Hund und ein Pferd: zahm, und sie gehören ihr
            KeeperEntity dealer = Markets.keeper(market, FairProp.ANIMALS);
            before(player, Markets.prop(market, FairProp.ANIMALS));
            int purse = Coins.total(player);
            int dog = find(helper, player, dealer, offer -> offer.special().equals("pet:dog"), "Ein Hund");
            int price = Trading.offers(player, dealer).get(dog).giveCoins();
            Trading.Result result = Trading.trade(player, dealer.getId(), dog);
            helper.assertTrue(result == Trading.Result.DONE, "Der Hund lässt sich nicht kaufen: " + result);
            helper.assertTrue(Coins.total(player) == purse - price, "Der Hund kostet " + (purse - Coins.total(player)) + " statt " + price);
            List<TamableAnimal> dogs = level.getEntitiesOfClass(TamableAnimal.class, player.getBoundingBox().inflate(6.0));
            helper.assertTrue(dogs.size() == 1 && dogs.getFirst().isTame() && dogs.getFirst().isOwnedBy(player), "Der Hund gehört ihr nicht: " + dogs);
            helper.assertTrue(Trading.trade(player, dealer.getId(), find(helper, player, dealer, offer -> offer.special().equals("pet:horse"), "Ein Pferd")) == Trading.Result.DONE, "Das Pferd lässt sich nicht kaufen");
            List<AbstractHorse> horses = level.getEntitiesOfClass(AbstractHorse.class, player.getBoundingBox().inflate(6.0));
            helper.assertTrue(horses.size() == 1 && horses.getFirst().isTamed() && !horses.getFirst().isBaby() && !horses.getFirst().getItemBySlot(EquipmentSlot.SADDLE).isEmpty(), "Das Pferd ist nicht zahm und gesattelt: " + horses);
            // das Meisterstück: verzaubert und mit Namen
            KeeperEntity smith = Markets.keeper(market, FairProp.ARMS);
            before(player, Markets.prop(market, FairProp.ARMS));
            int blade = find(helper, player, smith, offer -> offer.get().has(DataComponents.CUSTOM_NAME), "Ein Meisterstück");
            helper.assertTrue(Trading.trade(player, smith.getId(), blade) == Trading.Result.DONE, "Das Meisterstück lässt sich nicht kaufen");
            ItemStack bought = ItemStack.EMPTY;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (player.getInventory().getItem(i).has(DataComponents.CUSTOM_NAME)) {
                    bought = player.getInventory().getItem(i);
                }
            }
            helper.assertTrue(bought.isEnchanted(), "Das Meisterstück ist nicht verzaubert: " + bought);
            // die Wahrsagerin: Der Blick nach vorn kostet, der Nebel nicht
            KeeperEntity teller = Markets.keeper(market, FairProp.FORTUNE);
            before(player, Markets.prop(market, FairProp.FORTUNE));
            int before = Coins.total(player);
            teller.answered(player, 2);
            helper.assertTrue(Coins.total(player) == before - 9, "Der Blick nach vorn kostet " + (before - Coins.total(player)));
            teller.answered(player, 3);
            helper.assertTrue(Coins.total(player) == before - 36, "Der Blick in die Herzen kostet " + (before - 9 - Coins.total(player)));
            teller.answered(player, 7);
            helper.assertTrue(Coins.total(player) == before - 36, "Eine Antwort, die es nicht gibt, kostet etwas");
            dogs.forEach(net.minecraft.world.entity.Entity::discard);
            horses.forEach(net.minecraft.world.entity.Entity::discard);
            over(square, player);
            helper.succeed();
        });
    }

    private static boolean has(ServerPlayer player, String path) {
        var holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static void puppets(GameTestHelper helper) {
        // das Stück selbst: Keine Puppe springt, keine verlässt die Bühne
        for (boolean knight : new boolean[] {true, false}) {
            PuppetPlay.Pose last = null;
            for (float t = 0.0f; t <= PuppetPlay.LENGTH; t += 0.5f) {
                PuppetPlay.Pose pose = knight ? PuppetPlay.knight(t) : PuppetPlay.dragon(t);
                helper.assertTrue(pose != null && Math.abs(pose.x()) < 8.0f && pose.y() < 7.0f, (knight ? "Der Ritter" : "Der Drache") + " verlässt die Bühne bei " + t + ": " + pose);
                helper.assertTrue(last == null || last.y() < -12.0f || Math.abs(pose.x() - last.x()) < 2.0f && Math.abs(pose.y() - last.y()) < 2.0f && Math.abs(pose.tilt() - last.tilt()) < 14.0f,
                        (knight ? "Der Ritter" : "Der Drache") + " springt bei " + t + ": " + last + " → " + pose);
                last = pose;
            }
        }
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer fan = guest(helper, "Zuschauerin");
        ServerPlayer late = guest(helper, "Zuspätkommer");
        MarketEntity square = square(helper);
        open(helper, square, market -> {
            FairPropEntity stage = Markets.prop(market, FairProp.STAGE);
            Vec3 front = stage.position().add(stage.front().scale(5.0));
            fan.snapTo(front.x, front.y, front.z, 0.0f, 0.0f);
            late.snapTo(front.x + 30.0, front.y, front.z, 0.0f, 0.0f);
            Markets.play(level, market, 0);
            helper.runAfterDelay(500, () -> {
                helper.assertFalse(has(fan, "adventure/puppet_play"), "Der Beifall kommt vor dem Schluss");
                late.snapTo(front.x, front.y, front.z + 0.5, 0.0f, 0.0f);
                helper.runAfterDelay(260, () -> {
                    helper.assertTrue(has(fan, "adventure/puppet_play"), "Wer alles gesehen hat, bekommt den Fortschritt nicht");
                    helper.assertFalse(has(late, "adventure/puppet_play"), "Wer zu spät kam, bekommt ihn auch");
                    over(square, fan, late);
                    helper.succeed();
                });
            });
        });
    }

    private static void calendar(GameTestHelper helper) {
        int markets = 0;
        for (long day = 0; day < 400; day++) {
            if (!Markets.marketDay(day)) {
                continue;
            }
            markets++;
            helper.assertFalse(Festivals.festivalDay(day), "Am Tag " + day + " sind Jahrmarkt und Dorffest zugleich");
            helper.assertFalse(FishingContest.daysUntil(day) == 0, "Am Tag " + day + " sind Jahrmarkt und Angelwettbewerb zugleich");
        }
        helper.assertTrue(markets >= 40, "In 400 Tagen ist nur " + markets + " Mal Jahrmarkt");
        helper.assertTrue(new HashSet<>(FairProp.STALLS).size() == 8, "Eine Bude steht doppelt auf der Liste");
        helper.succeed();
    }
}
