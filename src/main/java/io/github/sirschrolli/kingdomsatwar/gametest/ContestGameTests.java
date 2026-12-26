package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies;
import io.github.sirschrolli.kingdomsatwar.fishing.FishingContest;
import io.github.sirschrolli.kingdomsatwar.registry.Angling;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.season.Season;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Angelwettbewerbs (3.7.8): der Kalender (der siebte Tag jeder Jahreszeit, von sieben Uhr bis Sonnenuntergang); im Dorf angeln
 * der Fischer und die zwei nächsten Nachbarn mit (ihr Fang steht fest nach Dorf und Tag); ein Fang am Wasser des Dorfs zählt, nur ein
 * größerer verbessert, die Rangliste nach Größe; bei Sonnenuntergang Gold für den Sieger („Der größte Fisch“, beschriftet, drei
 * Silbermünzen), Silber für den Zweiten; in allen vier Jahreszeiten gewonnen: „Anglerkönig“.
 */
final class ContestGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CALENDAR =
            ModGameTests.TEST_FUNCTIONS.register("contest_calendar", () -> ContestGameTests::calendar);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RIVALS =
            ModGameTests.TEST_FUNCTIONS.register("contest_rivals", () -> ContestGameTests::rivals);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CATCH =
            ModGameTests.TEST_FUNCTIONS.register("contest_catch", () -> ContestGameTests::catches);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRIZE =
            ModGameTests.TEST_FUNCTIONS.register("contest_prize", () -> ContestGameTests::prize);

    private ContestGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(CALENDAR, RIVALS, CATCH, PRIZE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static VillagerEntity resident(GameTestHelper helper, VillageProfession profession, String name, BlockPos center, BlockPos relative) {
        ServerLevel level = helper.getLevel();
        VillagerEntity villager = ModEntities.VILLAGER.get().create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(villager != null, "Kein Dorfbewohner");
        villager.setup(profession, 0, name, center, "Birkenau", null, null, 7L);
        BlockPos at = helper.absolutePos(relative);
        villager.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        villager.setNoAi(true);
        level.addFreshEntity(villager);
        return villager;
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static ItemStack find(ServerPlayer player, Item item) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(item)) {
                return inventory.getItem(i);
            }
        }
        return ItemStack.EMPTY;
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    // =====================================================================================
    // Tests
    // =====================================================================================

    /** Der Kalender: am siebten Tag jeder Jahreszeit, von sieben Uhr früh bis Sonnenuntergang. */
    private static void calendar(GameTestHelper helper) {
        for (long day = 0; day < 4L * Seasons.DAYS; day++) {
            boolean due = Seasons.dayOf(day) == FishingContest.DAY;
            helper.assertTrue(FishingContest.contestDay(day) == due, "Tag " + day);
            helper.assertFalse(FishingContest.open(day, FishingContest.FROM - 1), "vor sieben Uhr, Tag " + day);
            helper.assertTrue(FishingContest.open(day, FishingContest.FROM) == due, "um sieben Uhr, Tag " + day);
            helper.assertTrue(FishingContest.open(day, FishingContest.UNTIL - 1) == due, "vor Sonnenuntergang, Tag " + day);
            helper.assertFalse(FishingContest.open(day, FishingContest.UNTIL), "bei Sonnenuntergang, Tag " + day);
        }
        helper.assertTrue(FishingContest.daysUntil(0) == FishingContest.DAY, "von Tag 0: " + FishingContest.daysUntil(0));
        helper.assertTrue(FishingContest.daysUntil(FishingContest.DAY) == 0, "am Wettbewerbstag");
        helper.assertTrue(FishingContest.daysUntil(FishingContest.DAY + 1) == Seasons.DAYS - 1, "am Tag danach");
        helper.succeed();
    }

    /**
     * Wer mitangelt: der Fischer zuerst, dann die zwei Nachbarn am nächsten am Dorfplatz (ein dritter, weiter weg, nicht); der Fischer
     * wirft viermal aus; alles zwischen sieben Uhr und Sonnenuntergang – und am selben Tag im selben Dorf immer dasselbe.
     */
    private static void rivals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FishingContest.reset();
        BlockPos center = helper.absolutePos(new BlockPos(4, 1, 4));
        resident(helper, VillageProfession.BAKER, "Agnes", center, new BlockPos(5, 1, 4));
        resident(helper, VillageProfession.FISHER, "Hanno", center, new BlockPos(8, 1, 8));
        resident(helper, VillageProfession.FARMER, "Bert", center, new BlockPos(3, 1, 6));
        resident(helper, VillageProfession.TOOLSMITH, "Clara", center, new BlockPos(1, 1, 9));
        try {
            FishingContest.Contest contest = FishingContest.open(level, center, "Birkenau");
            List<FishingContest.Rival> rivals = contest.rivals();
            helper.assertTrue(rivals.size() == 3, "Mitangler: " + rivals.size());
            helper.assertTrue(rivals.get(0).name().equals("Hanno"), "Der Fischer angelt nicht zuerst: " + rivals.get(0).name());
            helper.assertTrue(rivals.stream().anyMatch(r -> r.name().equals("Agnes")) && rivals.stream().anyMatch(r -> r.name().equals("Bert")),
                    "Nicht die nächsten Nachbarn");
            helper.assertTrue(contest.ranking(FishingContest.FROM).isEmpty(), "Schon um sieben ein Fang");
            List<FishingContest.Entry> all = contest.ranking(FishingContest.UNTIL);
            helper.assertTrue(all.size() == 3, "Am Abend nicht jeder mit einem Fang: " + all.size());
            for (int i = 1; i < all.size(); i++) {
                helper.assertTrue(all.get(i - 1).cm() >= all.get(i).cm(), "Die Rangliste ist nicht nach Größe");
            }
            for (FishingContest.Entry entry : all) {
                helper.assertTrue(entry.time() > FishingContest.FROM && entry.time() < FishingContest.UNTIL, "Fang zur Unzeit: " + entry);
                helper.assertTrue(entry.player() == null, "Ein Bewohner als Spieler");
            }
            FishingContest.Entry best = all.getFirst();
            FishingContest.reset();
            FishingContest.Contest again = FishingContest.open(level, center, "Birkenau");
            helper.assertTrue(again.ranking(FishingContest.UNTIL).getFirst().equals(best), "Am selben Tag ein anderer Fang");
            helper.succeed();
        } finally {
            FishingContest.reset();
        }
    }

    /**
     * Der Fang zählt: der erste (Platz 2 hinter dem Fischer), ein größerer (jetzt vorn), ein kleinerer nicht; über das Angeln selbst nur am
     * Wasser des Dorfs und nur, solange der Wettbewerb läuft.
     */
    private static void catches(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FishingContest.reset();
        BlockPos center = helper.absolutePos(new BlockPos(4, 1, 4));
        resident(helper, VillageProfession.FISHER, "Hanno", center, new BlockPos(8, 1, 8));
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(2, 1, 2), 0.0f);
        try {
            FishingContest.Contest contest = FishingContest.open(level, center, "Birkenau");
            contest.clearRivals();
            contest.plant("Hanno", FishSpecies.PIKE, 90, FishingContest.FROM + 100);
            long time = FishingContest.FROM + 500;
            FishingContest.enter(level, contest, player, FishSpecies.CARP, 60, time);
            helper.assertTrue(contest.place(player.getUUID(), time) == 2, "Der erste Fang: Platz " + contest.place(player.getUUID(), time));
            FishingContest.enter(level, contest, player, FishSpecies.PIKE, 104, time + 100);
            helper.assertTrue(contest.place(player.getUUID(), time + 100) == 1, "Der größere Fang ist nicht vorn");
            FishingContest.enter(level, contest, player, FishSpecies.RIVER_PERCH, 30, time + 200);
            helper.assertTrue(contest.angler(player.getUUID()).cm() == 104, "Ein kleinerer Fang zählt: " + contest.angler(player.getUUID()));
            helper.assertTrue(contest.ranking(time + 200).getFirst().player() != null, "Der Fischer liegt vorn");

            // über das Angeln: nur während des Wettbewerbs und nur am Wasser des Dorfs
            Vec3 water = Vec3.atCenterOf(center.offset(6, 0, 2));
            FishingContest.caught(player, FishSpecies.STURGEON, 180, water);
            helper.assertTrue(contest.angler(player.getUUID()).cm() == 104, "Ein Fang außerhalb des Wettbewerbs zählt");
            FishingContest.force(level, true);
            FishingContest.testTime = FishingContest.FROM + 2000;
            FishingContest.caught(player, FishSpecies.STURGEON, 180, water.add(FishingContest.RADIUS + 10.0, 0.0, 0.0));
            helper.assertTrue(contest.angler(player.getUUID()).cm() == 104, "Ein Fang weit weg vom Dorf zählt");
            FishingContest.caught(player, FishSpecies.STURGEON, 180, water);
            helper.assertTrue(contest.angler(player.getUUID()).cm() == 180, "Ein Fang am Wasser des Dorfs zählt nicht");
            helper.succeed();
        } finally {
            FishingContest.reset();
            leave(player);
        }
    }

    /** Bei Sonnenuntergang: Gold, beschriftet, drei Silbermünzen und „Der größte Fisch“; Silber für den Zweiten; vier Jahreszeiten: König. */
    private static void prize(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FishingContest.reset();
        BlockPos center = helper.absolutePos(new BlockPos(4, 1, 4));
        resident(helper, VillageProfession.FISHER, "Hanno", center, new BlockPos(8, 1, 8));
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(2, 1, 2), 0.0f);
        try {
            player.getInventory().clearContent();
            FishingContest.Contest contest = FishingContest.open(level, center, "Birkenau");
            contest.clearRivals();
            contest.plant("Hanno", FishSpecies.CARP, 70, FishingContest.FROM + 100);
            FishingContest.enter(level, contest, player, FishSpecies.PIKE, 96, FishingContest.FROM + 400);
            FishingContest.finish(level, contest);
            ItemStack gold = find(player, Angling.GOLD_TROPHY.get().asItem());
            helper.assertTrue(!gold.isEmpty(), "Kein goldener Pokal");
            ItemLore lore = gold.get(DataComponents.LORE);
            helper.assertTrue(lore != null && lore.lines().size() == 2, "Der Pokal ist nicht beschriftet");
            helper.assertTrue(player.getInventory().countItem(ModItems.SILVER_COIN.get()) == 3, "Nicht drei Silbermünzen");
            helper.assertTrue(done(player, "adventure/fishing_contest"), "Kein „Der größte Fisch“");
            helper.assertFalse(done(player, "adventure/angler_king"), "Schon Anglerkönig");
            helper.assertTrue(FishingContest.at(center) == null, "Der Wettbewerb ist nicht vorbei");

            // zweiter Platz: Silber und eine Silbermünze
            player.getInventory().clearContent();
            FishingContest.Contest second = FishingContest.open(level, center, "Birkenau");
            second.clearRivals();
            second.plant("Hanno", FishSpecies.STURGEON, 150, FishingContest.FROM + 100);
            FishingContest.enter(level, second, player, FishSpecies.PIKE, 96, FishingContest.FROM + 400);
            FishingContest.finish(level, second);
            helper.assertTrue(!find(player, Angling.SILVER_TROPHY.get().asItem()).isEmpty(), "Kein silberner Pokal");
            helper.assertTrue(find(player, Angling.GOLD_TROPHY.get().asItem()).isEmpty(), "Gold für den Zweiten");
            helper.assertTrue(player.getInventory().countItem(ModItems.SILVER_COIN.get()) == 1, "Nicht eine Silbermünze");

            // in allen vier Jahreszeiten gewonnen
            for (Season season : Season.values()) {
                FishingContest.victory(player, season);
            }
            helper.assertTrue(FishingContest.won(player) == 15, "Jahreszeiten: " + FishingContest.won(player));
            helper.assertTrue(done(player, "adventure/angler_king"), "Kein „Anglerkönig“");
            helper.succeed();
        } finally {
            FishingContest.reset();
            leave(player);
        }
    }
}
