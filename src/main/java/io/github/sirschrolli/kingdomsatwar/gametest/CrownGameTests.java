package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories;
import io.github.sirschrolli.kingdomsatwar.block.SeatBlock;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.court.Nobles;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.festival.Festivals;
import io.github.sirschrolli.kingdomsatwar.festival.crown.CanopyEntity;
import io.github.sirschrolli.kingdomsatwar.festival.crown.CrownFeastEntity;
import io.github.sirschrolli.kingdomsatwar.festival.crown.CrownFlightEntity;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Crownings;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Hall;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Rite;
import io.github.sirschrolli.kingdomsatwar.festival.crown.SkyPlan;
import io.github.sirschrolli.kingdomsatwar.festival.crown.SkyShowEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Crowning;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.war.honour.Triumph;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Die Große Krönung (seit 2.0): Die Feier im Saal läuft auf ihren Takten ab, der Zug folgt dem König bis zum Banner, und über allem geht ein Feuerwerk auf, das jedes Spiel gleich rechnet. */
final class CrownGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RITE = test("crown_rite", CrownGameTests::rite);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NIGHT = test("crown_night", CrownGameTests::night);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SKY = test("crown_sky", CrownGameTests::sky);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MANTLE = test("crown_mantle", CrownGameTests::mantle);

    private CrownGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, RITE, "crown_rite", 2600);
        TownGameTests.own(event, NIGHT, "crown_night", 500);
        TownGameTests.own(event, SKY, "crown_sky", 60);
        TownGameTests.own(event, MANTLE, "crown_mantle", 60);
    }

    private static void over(GameTestHelper helper, Town town, ServerPlayer king) {
        MinecraftServer server = helper.getLevel().getServer();
        for (CrownFeastEntity feast : helper.getLevel().getEntitiesOfClass(CrownFeastEntity.class, helper.getBounds().inflate(16.0))) {
            feast.discard();
        }
        for (SkyShowEntity show : helper.getLevel().getEntitiesOfClass(SkyShowEntity.class, helper.getBounds().inflate(16.0))) {
            show.discard();
        }
        Crownings.reset(server);
        Triumph.reset(server);
        Nobles.reset(server, king.getUUID());
        Festivals.reset();
        Festivals.testTime = -1L;
        TownManager.disband(server, town);
        TownGameTests.leave(helper, king);
    }

    private static Town town(GameTestHelper helper, ServerPlayer king, int ground) {
        MinecraftServer server = helper.getLevel().getServer();
        TownGameTests.clearTowns(server);
        Crownings.reset(server);
        Triumph.reset(server);
        Festivals.testTime = 6000L;
        return TownGameTests.found(helper, king, new BlockPos(24, ground, 6));
    }

    // =====================================================================================
    // Saal und Umzug
    // =====================================================================================

    private static void rite(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        int ground = TownGameTests.ground(helper);
        ServerPlayer king = TownGameTests.player(helper, new BlockPos(24, ground, 14));
        UUID id = king.getUUID();
        Town town = town(helper, king, ground);
        BlockPos origin = TownGameTests.originFor(helper, BuildingType.THRONE_HALL, 24, 33);
        TownManager.buildInstantly(level, town, BuildingType.THRONE_HALL, origin, Rotation.NONE);
        for (int i = 0; i < 6; i++) {
            TownManager.spawnCitizen(level, town, Profession.BUILDER);
        }
        Nobles.swear(king, "goldbach", null);
        Nobles.swear(king, "schwanau", null);
        int loyal = Nobles.loyalty(server, id, "goldbach");
        king.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.GEMSTONE_CROWN.get()));
        BlockPos throne = Blueprint.world(origin, Rotation.NONE, BuildingType.THRONE_HALL.blueprint().marks().getFirst());
        helper.assertTrue(level.getBlockState(throne).is(ModBlocks.THRONE.get()), "Der Thron steht nicht an seinem Platz");
        Direction facing = level.getBlockState(throne).getValue(SeatBlock.FACING);
        helper.assertTrue(SeatEntity.sit(level, throne, ((SeatBlock) ModBlocks.THRONE.get()).seatHeight(), facing, king), "Er kann sich nicht auf den Thron setzen");
        Hall hall = Hall.measure(level, throne, facing);
        helper.assertTrue(hall.length() > 9.0 && hall.length() < 26.0, "Der Saal ist angeblich " + hall.length() + " Blöcke lang");
        Component why = Crownings.again(king, true);
        helper.assertTrue(why == null, "Die Krönung beginnt nicht: " + (why == null ? "" : why.getString()));
        helper.runAfterDelay(4, () -> helper.assertTrue(king.getData(Crowning.BARE), "Die Krone liegt noch nicht auf dem Kissen"));
        at(helper, id, Rite.SPEAKS + Rite.BAR + 3, () -> {
            List<RevellerEntity> cast = Crownings.cast(id);
            helper.assertTrue(cast.size() >= 12, "Es sind nur " + cast.size() + " Leute im Saal");
            for (RevellerEntity who : cast) {
                helper.assertTrue(who.trade().equals("page") || hall.depth(who.position()) < hall.length() + 1.0, who.trade() + " steht noch vor der Tür: " + hall.depth(who.position()));
                for (RevellerEntity other : cast) {
                    helper.assertFalse(other != who && other.position().distanceToSqr(who.position()) < 0.3, who.trade() + " steht in " + other.trade());
                }
            }
            helper.assertTrue(count(id, "royal_guard", null) >= 4, "Nur " + count(id, "royal_guard", null) + " Mann Leibwache");
        });
        at(helper, id, Rite.RISES + 30, () -> {
            helper.assertFalse(level.getEntitiesOfClass(CrownFlightEntity.class, king.getBoundingBox().inflate(8.0)).isEmpty(), "Die Krone erhebt sich nicht vom Kissen");
            helper.assertFalse(town.crowned(), "Er ist schon König, ehe die Krone sitzt");
        });
        at(helper, id, Rite.CROWNED + 6, () -> {
            helper.assertTrue(town.crowned(), "Die Krone sitzt, aber er ist kein König");
            helper.assertFalse(king.getData(Crowning.BARE), "Sein Kopf ist noch bloß");
            helper.assertTrue(count(id, null, "kniet_da") >= 4, "Nur " + count(id, null, "kniet_da") + " Gäste knien");
        });
        at(helper, id, Rite.ARCH + 24, () -> helper.assertTrue(count(id, "royal_guard", "spalier") >= 4, "Die Wache bildet kein Dach aus Schwertern"));
        at(helper, id, 10_000, () -> {
            helper.assertFalse(king.isPassenger(), "Er sitzt noch immer auf dem Thron");
            helper.assertTrue(WornAccessories.of(king).get(AccessorySlot.CLOAK.first()).is(Crowning.ROYAL_MANTLE.get()), "Er trägt keinen Krönungsmantel");
            helper.assertTrue(Crownings.canopy(id) != null, "Vor der Tür wartet kein Himmel");
            List<Vec3> route = new ArrayList<>();
            for (double d = 1.0; d < hall.length() + 3.0; d += 1.0) {
                route.add(hall.floor(level, d, 0.0));
            }
            for (double[] corner : new double[][] {{24.5, 17.5}, {39.5, 17.5}, {39.5, 1.5}, {9.5, 1.5}, {9.5, 17.5}, {24.5, 17.5}, {24.5, 9.5}}) {
                route.add(helper.absoluteVec(new Vec3(corner[0], ground, corner[1])));
            }
            walk(helper, king, route, 0.0, () -> arrives(helper, king, town, loyal));
        });
    }

    /** Sobald die Feier so weit ist. */
    private static void at(GameTestHelper helper, UUID king, int progress, Runnable then) {
        ModGameTests.await(helper, () -> Crownings.progress(king) >= progress, 1400, () -> "Die Feier bleibt bei " + Crownings.progress(king) + " stehen (erwartet " + progress + ")", then);
    }

    private static long count(UUID king, String trade, String loop) {
        return Crownings.cast(king).stream().filter(who -> !who.isRemoved() && (trade == null || who.trade().equals(trade)) && (loop == null || who.loop().equals(loop))).count();
    }

    /** Er geht diesen Weg, jeden Tick ein Stück. */
    private static void walk(GameTestHelper helper, ServerPlayer king, List<Vec3> route, double gone, Runnable then) {
        double left = gone;
        int i = 0;
        while (i + 1 < route.size() && left > route.get(i).distanceTo(route.get(i + 1))) {
            left -= route.get(i).distanceTo(route.get(i + 1));
            i++;
        }
        if (i + 1 >= route.size()) {
            then.run();
            return;
        }
        Vec3 from = route.get(i);
        Vec3 to = route.get(i + 1);
        Vec3 at = from.lerp(to, left / Math.max(0.01, from.distanceTo(to)));
        Vec3 ground = Court.ground(helper.getLevel(), at.add(0.0, 0.5, 0.0), 3);
        king.snapTo(at.x, ground == null ? at.y : ground.y, at.z, (float) Math.toDegrees(Math.atan2(from.x - to.x, to.z - from.z)), 0.0f);
        king.setOnGround(true);
        if (gone > 62.0 && gone <= 62.25) {
            CanopyEntity canopy = Crownings.canopy(king.getUUID());
            helper.assertTrue(canopy != null && canopy.king() == king, "Der Himmel folgt ihm nicht");
            helper.assertTrue(canopy.position().distanceTo(king.position()) < 1.2, "Der Himmel ist " + canopy.position().distanceTo(king.position()) + " Blöcke von ihm entfernt");
            long behind = Crownings.cast(king.getUUID()).stream().filter(who -> who.isNoAi() && !who.trade().equals("bearer")).count();
            helper.assertTrue(behind >= 6, "Ihm folgen nur " + behind + " Leute");
            for (RevellerEntity who : Crownings.cast(king.getUUID())) {
                if (who.isNoAi()) {
                    helper.assertTrue(who.distanceTo(king) < 45.0, who.trade() + " ist " + who.distanceTo(king) + " Blöcke zurück");
                    helper.assertFalse(who.isInWall(), who.trade() + " steckt in einer Wand");
                }
            }
        }
        helper.runAfterDelay(1, () -> walk(helper, king, route, gone + 0.25, then));
    }

    private static void arrives(GameTestHelper helper, ServerPlayer king, Town town, int loyal) {
        ServerLevel level = helper.getLevel();
        UUID id = king.getUUID();
        ModGameTests.await(helper, () -> Triumph.progress(id) >= 1000.0, 80, () -> "Am Banner jubelt niemand: " + Triumph.progress(id) + " Blöcke weit", () ->
                ModGameTests.await(helper, () -> Crownings.progress(id) != 10_000, Triumph.FEAST + 60, () -> "Die Feier am Banner hört nicht auf", () -> {
                    helper.assertFalse(level.getEntitiesOfClass(CrownFeastEntity.class, new AABB(town.banner()).inflate(10.0)).isEmpty(), "Rund um das Banner wird nicht gefeiert");
                    helper.assertTrue(Crownings.owed(level.getServer(), id), "Ihm steht kein Feuerwerk zu");
                    helper.assertTrue(Crownings.wait(level.getServer(), id) > 0L, "Er dürfte sich gleich noch einmal krönen lassen");
                    helper.assertTrue(Nobles.loyalty(level.getServer(), id, "goldbach") > loyal, "Der Adel ist nicht stolz auf ihn");
                    helper.assertTrue(Crownings.canopy(id) == null || Crownings.canopy(id).isRemoved(), "Der Himmel steht noch da");
                    over(helper, town, king);
                    helper.runAfterDelay(5, () -> {
                        helper.assertTrue(level.getEntitiesOfClass(CanopyEntity.class, helper.getBounds().inflate(16.0)).isEmpty(), "Nach der Feier steht noch ein Himmel da");
                        helper.assertTrue(level.getEntitiesOfClass(RevellerEntity.class, helper.getBounds().inflate(16.0)).isEmpty(), "Nach der Feier sind noch Gäste da");
                        helper.succeed();
                    });
                }));
    }

    // =====================================================================================
    // Die Nacht
    // =====================================================================================

    private static void night(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int ground = TownGameTests.ground(helper);
        ServerPlayer king = TownGameTests.player(helper, new BlockPos(24, ground, 14));
        Town town = town(helper, king, ground);
        CitizenEntity citizen = TownManager.spawnCitizen(level, town, Profession.BUILDER);
        helper.assertTrue(citizen != null, "Es wohnt niemand hier");
        Crownings.night(level, king, town);
        List<SkyShowEntity> shows = level.getEntitiesOfClass(SkyShowEntity.class, helper.getBounds().inflate(12.0));
        List<SkyShowEntity> big = shows.stream().filter(show -> show.plan() == SkyPlan.CORONATION).toList();
        helper.assertTrue(big.size() == 1, big.size() + " große Feuerwerke auf einmal");
        helper.assertTrue(shows.size() >= 5, "Nur " + (shows.size() - 1) + " Fontänen");
        helper.assertTrue(big.getFirst().age(0.0f) < 0.0, "Es beginnt ohne Vorwarnung");
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(Triumph.spot(citizen) != null, "Der Bürger kommt nicht zum Banner");
            helper.assertTrue(Triumph.sky(citizen) != null && Triumph.sky(citizen).y > king.getY() + 20.0, "Der Bürger schaut nicht in den Himmel");
            helper.runAfterDelay(Crownings.LEAD - 30, () -> {
                helper.assertTrue(big.getFirst().isAlive() && big.getFirst().age(0.0f) >= 0.0, "Das Feuerwerk fängt nicht an");
                over(helper, town, king);
                helper.succeed();
            });
        });
    }

    private static void sky(GameTestHelper helper) {
        for (int seed = 1; seed <= 6; seed++) {
            for (int plan : new int[] {SkyPlan.CORONATION, SkyPlan.VILLAGE}) {
                List<SkyPlan.Shell> shells = SkyPlan.of(plan, seed);
                helper.assertTrue(shells.equals(SkyPlan.of(plan, seed)), "Zwei Spiele sehen verschiedene Himmel");
                helper.assertTrue(plan == SkyPlan.VILLAGE ? shells.size() == 9 : shells.size() > 70, "Nur " + shells.size() + " Raketen");
                for (SkyPlan.Shell shell : shells) {
                    helper.assertTrue(shell.burst() - shell.launch() >= 20, "Eine Rakete steigt in " + (shell.burst() - shell.launch()) + " Ticks");
                    helper.assertTrue(shell.y() > 18.0f && shell.y() < 60.0f, "Eine Rakete platzt " + shell.y() + " Blöcke hoch");
                    helper.assertTrue(shell.burst() < SkyPlan.length(plan), "Eine Rakete platzt erst, wenn schon alles vorbei ist");
                }
                for (int t = 0; t < SkyPlan.length(plan); t += 5) {
                    int now = t;
                    long open = shells.stream().filter(shell -> shell.burst() <= now && shell.end() > now).count();
                    helper.assertTrue(open <= 26, open + " Blüten zugleich am Himmel, das wird zu viel (Tick " + t + ")");
                }
            }
        }
        float[] now = new float[3];
        float[] last = new float[3];
        SkyPlan.dragon(SkyPlan.DRAGON_FROM - 31.0f, last);
        for (int t = SkyPlan.DRAGON_FROM - 30; t <= SkyPlan.DRAGON_TO; t++) {
            SkyPlan.dragon(t, now);
            double way = Math.sqrt((now[0] - last[0]) * (now[0] - last[0]) + (now[1] - last[1]) * (now[1] - last[1]) + (now[2] - last[2]) * (now[2] - last[2]));
            helper.assertTrue(way > 0.15 && way < 2.6, "Der Drache fliegt bei Tick " + t + " " + way + " Blöcke weit");
            helper.assertTrue(now[1] > 12.0f, "Der Drache fliegt bei Tick " + t + " nur " + now[1] + " Blöcke hoch");
            System.arraycopy(now, 0, last, 0, 3);
        }
        SkyPlan.Shell crown = SkyPlan.of(SkyPlan.CORONATION, 1).stream().filter(shell -> shell.kind() == SkyPlan.Burst.CROWN).findFirst().orElseThrow();
        helper.assertTrue(crown.burst() == SkyPlan.DRAGON_TO && Math.abs(crown.x() - now[0]) + Math.abs(crown.y() - now[1]) + Math.abs(crown.z() - now[2]) < 1.0f, "Der Drache endet nicht dort, wo die Krone aufgeht");
        helper.succeed();
    }

    private static void mantle(GameTestHelper helper) {
        ServerPlayer player = TownGameTests.player(helper, new BlockPos(24, TownGameTests.ground(helper), 24));
        ItemStack mantle = new ItemStack(Crowning.ROYAL_MANTLE.get());
        helper.assertTrue(AccessorySlot.of(mantle) == AccessorySlot.CLOAK, "Der Mantel gehört auf den Platz des Umhangs");
        player.setItemInHand(InteractionHand.MAIN_HAND, mantle);
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(WornAccessories.of(player).get(AccessorySlot.CLOAK.first()).is(Crowning.ROYAL_MANTLE.get()), "Der Mantel lässt sich nicht umlegen");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "Der Mantel ist doppelt da");
        TownGameTests.leave(helper, player);
        helper.succeed();
    }
}
