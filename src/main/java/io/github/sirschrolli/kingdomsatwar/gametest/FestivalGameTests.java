package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerGoals;
import io.github.sirschrolli.kingdomsatwar.festival.Festival;
import io.github.sirschrolli.kingdomsatwar.festival.FestivalEntity;
import io.github.sirschrolli.kingdomsatwar.festival.Festivals;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import io.github.sirschrolli.kingdomsatwar.season.Season;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Dorffeste (2.4.3): der Kalender (alle acht Tage, von sieben Uhr früh bis kurz vor Mitternacht), der
 * Schmuck des Platzes (Masten nur, wo sie frei stehen, Ketten nur, wo sie frei hängen), der Festtag der Bewohner, die Leckereien
 * bei Bäcker und Wirt und das Feuerwerk. In einem eigenen Durchgang: Alle Tests feiern dasselbe Fest (das Maifest, nur für die
 * Feste – Wetter und Felder merken davon nichts); wer anderes prüft, stellt es im selben Augenblick wieder zurück, und das
 * Feuerwerk (der letzte Test) räumt am Ende auf.
 */
final class FestivalGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");
    /** Der Festtag aller Tests: das Maifest im ersten Jahr. */
    private static final long DAY = Festivals.DAY;
    private static final long NIGHT = 14000L;

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CALENDAR =
            ModGameTests.TEST_FUNCTIONS.register("festival_calendar", () -> FestivalGameTests::calendar);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TREATS =
            ModGameTests.TEST_FUNCTIONS.register("festival_treats", () -> FestivalGameTests::treats);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VILLAGERS =
            ModGameTests.TEST_FUNCTIONS.register("festival_villagers", () -> FestivalGameTests::villagers);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SQUARE =
            ModGameTests.TEST_FUNCTIONS.register("festival_square", () -> FestivalGameTests::square);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FIREWORKS =
            ModGameTests.TEST_FUNCTIONS.register("festival_fireworks", () -> FestivalGameTests::fireworks);

    private FestivalGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(KingdomsAtWar.id("festivals"));
        for (var test : List.of(CALENDAR, TREATS, VILLAGERS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        for (var test : List.of(SQUARE, FIREWORKS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Alle Tests dieses Durchgangs: heute ist Maifest, und es ist Nacht (es wird noch gefeiert). */
    private static void festive() {
        Festivals.testDay = DAY;
        Festivals.testTime = NIGHT;
    }

    /** Alle acht Tage, drei Tage nach Vollmond – das Fest der Jahreszeit; gefeiert wird von sieben Uhr früh bis halb zwölf in der Nacht. */
    private static void calendar(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        try {
            Map<Season, Festival> expected = Map.of(Season.SPRING, Festival.MAY, Season.SUMMER, Festival.MIDSUMMER, Season.AUTUMN, Festival.HARVEST,
                    Season.WINTER, Festival.LIGHTS);
            int festivals = 0;
            for (long day = 0; day < Seasons.days() * 4; day++) {
                Festivals.testDay = day;
                Festivals.testTime = 6000L;
                Festival today = Festivals.today(level);
                boolean due = day % Seasons.MOON == Festivals.DAY;
                helper.assertTrue((today != null) == due, "Tag " + day + ": Fest " + today);
                if (today != null) {
                    festivals++;
                    helper.assertTrue(today == expected.get(Seasons.of(day)), "Tag " + day + ": " + today + " im " + Seasons.of(day));
                    helper.assertTrue(Festivals.active(level) == today, "Mittags wird nicht gefeiert");
                    Festivals.testTime = Festivals.FROM - 1;
                    helper.assertTrue(Festivals.active(level) == null, "Vor sieben wird schon gefeiert");
                    Festivals.testTime = Festivals.UNTIL;
                    helper.assertTrue(Festivals.active(level) == null, "Um Mitternacht wird noch gefeiert");
                    Festivals.testTime = Festivals.UNTIL - 1;
                    helper.assertTrue(Festivals.active(level) == today, "Am späten Abend wird nicht mehr gefeiert");
                }
                long until = Festivals.daysUntil(day);
                helper.assertTrue(until >= 0 && until < Seasons.MOON && Festivals.festivalDay(day + until), "Das nächste Fest von Tag " + day);
            }
            int expectedCount = Seasons.days() * 4 / Seasons.MOON;
            helper.assertTrue(festivals == expectedCount, "In einem Jahr " + festivals + " statt " + expectedCount + " Feste");
            // außer der Reihe (Befehl): heute feiern
            Festivals.testDay = DAY + 2;
            helper.assertTrue(Festivals.today(level) == null, "Zwei Tage nach dem Fest wird gefeiert");
            Festivals.force(level, true);
            helper.assertTrue(Festivals.today(level) == Festival.MAY, "Das herbeigerufene Fest fehlt");
            Festivals.force(level, false);
            helper.assertTrue(Festivals.today(level) == null, "Das herbeigerufene Fest bleibt");
        } finally {
            festive();
        }
        helper.succeed();
    }

    private static VillagerEntity villager(GameTestHelper helper, VillageProfession profession, BlockPos center) {
        VillagerEntity villager = ModEntities.VILLAGER.get().create(helper.getLevel(), EntitySpawnReason.COMMAND);
        villager.setup(profession, 0, "Testbewohner", center, "Testdorf", null, null, 7L);
        villager.snapTo(Vec3.atBottomCenterOf(center.above()));
        villager.setNoAi(true);
        helper.getLevel().addFreshEntity(villager);
        return villager;
    }

    /** Am Festtag verkaufen Bäcker und Wirt die Leckerei des Fests (nur dann, nur die eine); Vampire nicht. Was sie bewirken. */
    private static void treats(GameTestHelper helper) {
        festive();
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(4, 1, 4));
        VillagerEntity baker = villager(helper, VillageProfession.BAKER, center);
        VillagerEntity innkeeper = villager(helper, VillageProfession.INNKEEPER, center);
        VillagerEntity farmer = villager(helper, VillageProfession.FARMER, center);
        Map<Festival, Item> treats = Map.of(Festival.MAY, Sky.MAY_PUNCH.get(), Festival.MIDSUMMER, Sky.STICK_BREAD.get(), Festival.HARVEST,
                Sky.CANDY_APPLE.get(), Festival.LIGHTS, Sky.CANDIED_ALMONDS.get());
        try {
            for (Festival festival : Festival.values()) {
                Festivals.testDay = Festivals.next(0L, festival);
                Festivals.testTime = 6000L;
                for (VillagerEntity seller : List.of(baker, innkeeper)) {
                    for (Map.Entry<Festival, Item> treat : treats.entrySet()) {
                        boolean sold = sells(seller, treat.getValue());
                        helper.assertTrue(sold == (treat.getKey() == festival), seller.getProfession() + " zum " + festival + ": " + treat.getValue()
                                + (sold ? " im Angebot" : " fehlt"));
                    }
                }
                helper.assertFalse(sells(farmer, treats.get(festival)), "Der Bauer verkauft " + treats.get(festival));
                // nach dem Fest nicht mehr
                Festivals.testTime = Festivals.UNTIL + 10;
                helper.assertFalse(sells(baker, treats.get(festival)), "Nach dem " + festival + " gibt es noch " + treats.get(festival));
            }
            Festivals.testDay = DAY + 1;
            Festivals.testTime = 6000L;
            for (Item treat : treats.values()) {
                helper.assertFalse(sells(baker, treat), "Am Tag nach dem Fest gibt es " + treat);
            }
            festive();
            baker.setVampire(true);
            helper.assertFalse(sells(baker, Sky.MAY_PUNCH.get()), "Ein Vampir verkauft Maibowle");
        } finally {
            festive();
        }
        // was sie bewirken und was übrig bleibt
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        Map<Item, Item> rests = Map.of(Sky.MAY_PUNCH.get(), Items.GLASS_BOTTLE, Sky.STICK_BREAD.get(), Items.STICK, Sky.CANDY_APPLE.get(), Items.STICK);
        for (Item treat : treats.values()) {
            player.removeAllEffects();
            player.getFoodData().setFoodLevel(0);
            ItemStack rest = new ItemStack(treat).finishUsingItem(level, player);
            helper.assertTrue(player.getFoodData().getFoodLevel() > 0, treat + " sättigt nicht");
            Item expected = rests.get(treat);
            helper.assertTrue(expected == null ? rest.isEmpty() : rest.is(expected), treat + " lässt " + rest + " übrig");
        }
        player.removeAllEffects();
        new ItemStack(Sky.MAY_PUNCH.get()).finishUsingItem(level, player);
        helper.assertTrue(player.hasEffect(MobEffects.SPEED) && player.hasEffect(MobEffects.JUMP_BOOST), "Die Maibowle beschwingt nicht");
        new ItemStack(Sky.CANDY_APPLE.get()).finishUsingItem(level, player);
        helper.assertTrue(player.hasEffect(MobEffects.LUCK), "Der Liebesapfel bringt kein Glück");
        new ItemStack(Sky.CANDIED_ALMONDS.get()).finishUsingItem(level, player);
        helper.assertTrue(player.hasEffect(MobEffects.REGENERATION), "Die gebrannten Mandeln wärmen nicht");
        for (VillagerEntity villager : List.of(baker, innkeeper, farmer)) {
            villager.discard();
        }
        helper.succeed();
    }

    private static boolean sells(VillagerEntity villager, Item item) {
        for (Trading.Offer offer : villager.baseOffers()) {
            if (offer.get().is(item)) {
                return true;
            }
        }
        return false;
    }

    /** Am Festtag ruht die Arbeit: Die Bewohner feiern auf dem Platz bis kurz vor Mitternacht, dann geht es heim; Vampire nicht. */
    private static void villagers(GameTestHelper helper) {
        festive();
        BlockPos center = helper.absolutePos(new BlockPos(4, 1, 4));
        VillagerEntity villager = villager(helper, VillageProfession.FARMER, center);
        try {
            helper.assertTrue(VillagerGoals.festive(villager), "Der Bewohner feiert nicht");
            villager.setTimeOverride(4000L);
            helper.assertFalse(VillagerGoals.workHours(villager), "Am Festtag wird gearbeitet");
            helper.assertTrue(VillagerGoals.gatherHours(villager), "Am Festtag trifft man sich nicht am Vormittag");
            villager.setTimeOverride(15000L);
            helper.assertTrue(VillagerGoals.gatherHours(villager) && !VillagerGoals.evening(villager), "Am Festabend geht er schon heim");
            villager.setTimeOverride(Festivals.UNTIL + 100);
            helper.assertTrue(VillagerGoals.evening(villager) && !VillagerGoals.gatherHours(villager), "Nach dem Fest geht er nicht heim");
            // am Tag danach wird wieder gearbeitet
            Festivals.testDay = DAY + 1;
            villager.setTimeOverride(4000L);
            helper.assertTrue(VillagerGoals.workHours(villager) && !VillagerGoals.festive(villager), "Am Tag nach dem Fest wird nicht gearbeitet");
            festive();
            villager.setVampire(true);
            helper.assertFalse(VillagerGoals.festive(villager), "Ein Vampir feiert mit");
        } finally {
            festive();
            villager.discard();
        }
        helper.succeed();
    }

    /** Ein ebener, gepflasterter Platz (Mitte bei 24, 1, 24), darüber Luft. */
    private static BlockPos square(GameTestHelper helper, int from, int to) {
        for (int x = from; x <= to; x++) {
            for (int z = from; z <= to; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE_BRICKS);
                for (int y = 2; y <= 14; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
        return helper.absolutePos(new BlockPos(24, 1, 24));
    }

    /**
     * Auf einem freien Platz stehen alle acht Masten und hängen alle acht Ketten; wo ein Haus steht, steht kein Mast darin und
     * hängt keine Kette hindurch.
     */
    private static void square(GameTestHelper helper) {
        festive();
        ServerLevel level = helper.getLevel();
        BlockPos center = square(helper, 10, 38);
        FestivalEntity open = FestivalEntity.place(level, center, Festival.MAY, "Testdorf");
        int poles = 0;
        int garlands = 0;
        for (int i = 0; i < open.count(); i++) {
            poles += open.pole(i) ? 1 : 0;
            garlands += open.garland(i) ? 1 : 0;
        }
        helper.assertTrue(open.count() == FestivalEntity.POLES && poles == FestivalEntity.POLES && garlands == FestivalEntity.POLES,
                "Auf freiem Platz " + poles + " Masten, " + garlands + " Ketten");
        open.discard();
        // ein Haus am Rand des Platzes (Nordosten), hoch wie ein Dach
        for (int x = 28; x <= 34; x++) {
            for (int z = 14; z <= 20; z++) {
                for (int y = 2; y <= 9; y++) {
                    helper.setBlock(x, y, z, Blocks.OAK_PLANKS);
                }
            }
        }
        FestivalEntity square = FestivalEntity.place(level, center, Festival.MAY, "Testdorf");
        Vec3 origin = square.position();
        int standing = 0;
        for (int i = 0; i < square.count(); i++) {
            if (!square.pole(i)) {
                helper.assertFalse(square.garland(i), "Eine Kette an einem fehlenden Mast " + i);
                continue;
            }
            standing++;
            Vec3 base = origin.add(square.poleBase(i));
            for (int h = 0; h <= (int) FestivalEntity.POLE_HEIGHT; h++) {
                BlockPos pos = BlockPos.containing(base.x, base.y + h, base.z);
                helper.assertTrue(level.getBlockState(pos).isAir(), "Mast " + i + " steht im Haus bei " + pos);
            }
            if (square.garland(i)) {
                int mask = 0;
                for (int k = 0; k < square.count(); k++) {
                    mask |= square.pole(k) ? 1 << k : 0;
                }
                int j = FestivalEntity.next(mask, square.count(), i);
                Vec3 a = base.add(0.0, FestivalEntity.HANG, 0.0);
                Vec3 b = origin.add(square.poleBase(j)).add(0.0, FestivalEntity.HANG, 0.0);
                double sag = FestivalEntity.sag(a.distanceTo(b));
                for (int k = 1; k < 20; k++) {
                    double s = k / 20.0;
                    Vec3 p = a.lerp(b, s).subtract(0.0, sag * 4.0 * s * (1.0 - s), 0.0);
                    helper.assertTrue(level.getBlockState(BlockPos.containing(p)).isAir(), "Die Kette von " + i + " nach " + j + " hängt durchs Haus");
                }
            }
        }
        helper.assertTrue(standing >= 5, "Neben dem Haus stehen nur " + standing + " Masten");
        square.discard();
        helper.succeed();
    }

    /** In der Festnacht steigt Feuerwerk auf; ist das Fest vorbei (oder der Tag), verschwindet der Festplatz. */
    private static void fireworks(GameTestHelper helper) {
        festive();
        ServerLevel level = helper.getLevel();
        BlockPos center = square(helper, 10, 38);
        FestivalEntity square = FestivalEntity.place(level, center, Festival.MAY, "Testdorf");
        AABB area = new AABB(center).inflate(16.0, 60.0, 16.0);
        helper.succeedWhen(() -> {
            festive();
            helper.assertTrue(!level.getEntitiesOfClass(FireworkRocketEntity.class, area).isEmpty(), "Kein Feuerwerk");
            helper.assertTrue(square.isAlive(), "Der Festplatz ist vor dem Ende des Fests verschwunden");
            Festivals.testTime = Festivals.UNTIL + 5;
            boolean over = square.over(level);
            Festivals.testTime = NIGHT;
            Festivals.testDay = DAY + 1;
            boolean nextDay = square.over(level);
            festive();
            helper.assertTrue(over && nextDay && !square.over(level), "Der Festplatz weiß nicht, wann das Fest vorbei ist");
            square.discard();
            for (FireworkRocketEntity rocket : level.getEntitiesOfClass(FireworkRocketEntity.class, area)) {
                rocket.discard();
            }
            // der letzte Test des Durchgangs (die anderen sind im ersten Tick fertig): wieder ein gewöhnlicher Tag
            Festivals.reset();
        });
    }
}
