package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.SeatBlock;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopTimes;
import io.github.sirschrolli.kingdomsatwar.festival.ball.BallDance;
import io.github.sirschrolli.kingdomsatwar.festival.ball.BallFloor;
import io.github.sirschrolli.kingdomsatwar.festival.ball.BallProbe;
import io.github.sirschrolli.kingdomsatwar.festival.ball.Ballroom;
import io.github.sirschrolli.kingdomsatwar.festival.ball.Balls;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Hall;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairProp;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Revel;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Der Hofball (seit 2.0): Der Tanz geht ohne Rempeln auf, der Abend läuft vom Einzug bis zum Abschied, Gespräche und Zwischenfälle tun, was sie sollen, und die Reiche merken es sich. */
final class BallGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STEPS = test("ball_steps", BallGameTests::steps);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EVENING = test("ball_evening", BallGameTests::evening);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TALKS = test("ball_talks", BallGameTests::talks);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CUP = test("ball_cup", BallGameTests::cup);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUARREL = test("ball_quarrel", BallGameTests::quarrel);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GOODWILL = test("ball_goodwill", BallGameTests::goodwill);

    private BallGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, STEPS, "ball_steps", 60);
        TownGameTests.own(event, EVENING, "ball_evening", 3600);
        TownGameTests.own(event, TALKS, "ball_talks", 400);
        TownGameTests.own(event, CUP, "ball_cup", 900);
        TownGameTests.own(event, QUARREL, "ball_quarrel", 900);
        TownGameTests.own(event, GOODWILL, "ball_goodwill", 60);
    }

    // =====================================================================================
    // Der Tanz
    // =====================================================================================

    private static void steps(GameTestHelper helper) {
        for (double[] size : new double[][] {{9.5, 1.25, 6}, {5.0, 1.25, 4}, {4.0, 2.25, 6}, {6.0, 2.75, 6}, {3.0, 1.75, 4}, {0.0, 2.5, 5}, {2.0, 1.75, 3}}) {
            for (Direction ahead : Direction.Plane.HORIZONTAL) {
                BallFloor floor = new BallFloor(new Vec3(100.5, 64.0, -40.5), ahead, size[0], size[1], (int) size[2]);
                BallFloor copy = BallFloor.of(floor.center(), floor.code());
                helper.assertTrue(copy.equals(floor), "Die Tanzfläche kommt anders an: " + copy + " statt " + floor);
                if (ahead == Direction.NORTH || ahead == Direction.EAST) {
                    steps(helper, floor);
                }
            }
        }
        for (String clip : List.of("schreitet_m", "schreitet_f", "schreitet_m_steht", "schreitet_f_steht", "umkreist_m", "umkreist_f", "springt_m", "springt_f", "serviert", "serviert_geht", "haelt_kelch",
                "stoesst_an", "bietet_an", "fordert_auf", "verneigt", "knickst")) {
            helper.assertTrue(TroopTimes.of("alltag").get(clip) != null && TroopTimes.of("alltag").get(clip).ticks() > 5.0f, "Die Bewegung " + clip + " fehlt");
        }
        helper.succeed();
    }

    private static void steps(GameTestHelper helper, BallFloor floor) {
        int pairs = floor.pairs();
        Vec3[] last = new Vec3[pairs * 2];
        float[] turned = new float[pairs * 2];
        for (int t = -20; t < BallDance.BEATS * BallDance.EIGHTH; t++) {
            double beat = BallDance.beat(t);
            BallDance.Step[] now = new BallDance.Step[pairs * 2];
            for (int i = 0; i < now.length; i++) {
                now[i] = BallDance.step(floor, i >> 1, (i & 1) != 0, beat);
                if (last[i] != null) {
                    double way = now[i].at().distanceTo(last[i]);
                    helper.assertTrue(way < 0.14, "Bei Achtel " + beat + " springt Tänzer " + i + " " + way + " Blöcke weit (" + floor + ")");
                    float turn = Math.abs(net.minecraft.util.Mth.wrapDegrees(now[i].yaw() - turned[i]));
                    helper.assertTrue(turn < 28.0f, "Bei Achtel " + beat + " dreht sich Tänzer " + i + " um " + turn + " Grad auf einmal (" + floor + ")");
                }
                last[i] = now[i].at();
                turned[i] = now[i].yaw();
            }
            for (int i = 0; i < pairs; i++) {
                double apart = now[2 * i].at().distanceTo(now[2 * i + 1].at());
                helper.assertTrue(apart > 1.3 && apart < 2.05, "Bei Achtel " + beat + " sind Herr und Dame " + apart + " Blöcke auseinander");
                for (int k = 0; k < 2 * i; k++) {
                    for (int m = 2 * i; m < 2 * i + 2; m++) {
                        double near = now[k].at().distanceTo(now[m].at());
                        helper.assertTrue(near > 0.6, "Bei Achtel " + beat + " stoßen " + k + " und " + m + " zusammen: " + near + " (" + floor + ")");
                    }
                }
                if (BallDance.figure(beat) == BallDance.Figure.LEAP && (beat - 256.0) % 29.76 > 8.0) {
                    Vec3 to = now[2 * i + 1].at().subtract(now[2 * i].at()).normalize();
                    helper.assertTrue(to.dot(Vec3.directionFromRotation(0.0f, now[2 * i].yaw())) > 0.95, "Beim Springtanz schaut er sie nicht an");
                }
            }
        }
    }

    // =====================================================================================
    // Der Abend
    // =====================================================================================

    private record Evening(ServerPlayer host, Town town, Hall hall) {}

    /** Ein Ball in diesem Thronsaal (0: der schlichte aus den ersten Fassungen, 1: die Königshalle). */
    private static Evening open(GameTestHelper helper, int design) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        int ground = TownGameTests.ground(helper);
        ServerPlayer host = TownGameTests.player(helper, new BlockPos(24, ground, 14));
        TownGameTests.clearTowns(server);
        Balls.reset(server);
        for (Realm realm : RealmState.of(server.overworld()).known()) {
            Goodwill.set(level, realm, host.getUUID(), 0);
        }
        Town town = TownGameTests.found(helper, host, new BlockPos(24, ground, 6));
        BlockPos origin = TownGameTests.originFor(helper, BuildingType.THRONE_HALL, 24, 33);
        TownManager.buildInstantly(level, town, BuildingType.THRONE_HALL, design, origin, Rotation.NONE);
        BlockPos throne = Blueprint.world(origin, Rotation.NONE, BuildingType.THRONE_HALL.blueprint(design).marks().getFirst());
        helper.assertTrue(level.getBlockState(throne).is(ModBlocks.THRONE.get()), "Der Thron steht nicht an seinem Platz");
        Direction facing = level.getBlockState(throne).getValue(SeatBlock.FACING);
        helper.assertTrue(SeatEntity.sit(level, throne, ((SeatBlock) ModBlocks.THRONE.get()).seatHeight(), facing, host), "Er kann sich nicht auf den Thron setzen");
        Hall hall = Hall.measure(level, throne, facing);
        StringBuilder map = new StringBuilder();
        for (int d = 1; d < hall.length(); d++) {
            map.append('\n');
            for (int s = -10; s <= 10; s++) {
                Vec3 at = hall.stand(level, d, s);
                map.append(at == null ? '#' : Math.abs(at.y - hall.floor()) < 0.3 ? '.' : '^');
            }
        }
        KingdomsAtWar.LOGGER.info("[Hofball] Saal {} lang:{}", hall.length(), map);
        Ballroom room = Ballroom.measure(level, hall, 6);
        helper.assertTrue(room != null, "Im Thronsaal kann niemand tanzen" + map);
        helper.assertTrue(room.places().size() >= 16, "Im Saal ist kaum Platz zum Herumstehen: " + room.places().size() + map);
        helper.assertTrue(room.aside().size() >= 6, "Neben der Tanzfläche ist kaum Platz: " + room.aside().size() + map);
        Component why = Balls.invite(host, true);
        helper.assertTrue(why == null, "Der Ball beginnt nicht: " + (why == null ? "" : why.getString()));
        // der Festschmuck: Leuchter auf beiden Seiten, Girlanden von Säule zu Säule, und es ist hell
        helper.assertTrue(room.candles().size() >= 6 && Balls.decor(host.getUUID(), FairProp.CANDLES) >= 6, "Es stehen nur " + room.candles().size() + " Leuchter im Saal" + map);
        helper.assertTrue(Balls.decor(host.getUUID(), FairProp.ROSES) >= 6, "Es hängen nur " + Balls.decor(host.getUUID(), FairProp.ROSES) + " Girlanden");
        helper.assertTrue(Balls.lit(server).size() >= 9, "Im Saal ist es nicht hell: " + Balls.lit(server).size());
        for (Vec3 candle : room.candles()) {
            helper.assertTrue(room.places().stream().noneMatch(at -> at.distanceTo(candle) < 0.85), "Ein Gast stünde im Leuchter");
        }
        return new Evening(host, town, hall);
    }

    private static void over(GameTestHelper helper, Evening evening) {
        MinecraftServer server = helper.getLevel().getServer();
        List<GlobalPos> lights = Balls.lit(server);
        Balls.reset(server);
        helper.assertTrue(Balls.lit(server).isEmpty() && lights.stream().noneMatch(light -> helper.getLevel().getBlockState(light.pos()).is(Blocks.LIGHT)), "Nach dem Ball brennt noch Licht");
        TownManager.disband(server, evening.town);
        TownGameTests.leave(helper, evening.host);
    }

    private static void evening(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Evening evening = open(helper, 1);
        ServerPlayer host = evening.host;
        UUID id = host.getUUID();
        int known = (int) RealmState.of(level.getServer().overworld()).known().stream().filter(Realm::great).count();
        helper.assertTrue(BallProbe.guests(id).size() >= 2 * Math.min(4, known), "Es kommen nur " + BallProbe.guests(id).size() + " Gäste");
        helper.assertTrue(BallProbe.guests(id).stream().anyMatch(who -> who.garb().equals("eisenmark|r") || who.garb().startsWith("eisenmark#")), "König Harald ist nicht dabei");
        // der Einzug: Das erste Paar geht nebeneinander, sie zu seiner Rechten
        helper.runAfterDelay(200, () -> {
            RevellerEntity lord = BallProbe.guests(id).getFirst();
            RevellerEntity lady = BallProbe.guests(id).get(1);
            helper.assertTrue(lord.loop().equals(RevellerEntity.ESCORT) && lady.loop().equals(RevellerEntity.ESCORTED), "Das erste Paar schreitet nicht herein: " + lord.loop() + " " + lady.loop());
            double apart = lord.position().distanceTo(lady.position());
            helper.assertTrue(apart > 1.3 && apart < 1.7, "Sie gehen " + apart + " Blöcke auseinander");
            Vec3 ahead = Vec3.directionFromRotation(0.0f, lord.getYRot());
            Vec3 right = new Vec3(-ahead.z, 0.0, ahead.x);
            helper.assertTrue(lady.position().subtract(lord.position()).dot(right) > 1.2, "Die Dame geht nicht zu seiner Rechten");
        });
        for (int t = 90; t < 900; t += 6) {
            helper.runAfterDelay(t, () -> {
                for (RevellerEntity who : Balls.stage(id).equals("ENTRY") ? BallProbe.guests(id) : List.<RevellerEntity>of()) {
                    helper.assertTrue(who.getY() < evening.hall.floor() + 1.4, who.getDisplayName().getString() + " schwebt beim Einzug " + (who.getY() - evening.hall.floor()) + " über dem Boden, "
                            + evening.hall.depth(who.position()) + " vor dem Thron");
                }
            });
        }
        ModGameTests.await(helper, () -> Balls.stage(id).equals("MINGLE"), 1700, () -> "Der Einzug hört nicht auf: " + Balls.stage(id), () -> {
            helper.runAfterDelay(160, () -> {
                for (RevellerEntity who : BallProbe.guests(id)) {
                    helper.assertTrue(evening.hall.depth(who.position()) < evening.hall.length() + 0.5 && evening.hall.depth(who.position()) > 1.0, who.getDisplayName().getString() + " ist nicht im Saal: "
                            + evening.hall.depth(who.position()));
                }
                helper.assertTrue(BallProbe.ask(host, BallProbe.guests(id).get(1)), "Die Dame will nicht tanzen");
                host.stopRiding();
                BallFloor floor = Balls.floor(id);
                host.snapTo(floor.center().x, floor.center().y, floor.center().z, 0.0f, 0.0f);
                ModGameTests.await(helper, () -> Balls.stage(id).equals("DANCE"), 700, () -> "Es wird nicht getanzt: " + Balls.stage(id), () -> dances(helper, evening));
            });
        });
    }

    /** Der Gastgeber tanzt mit der Dame des ersten Paars; ihr Herr schaut zu. */
    private static void dances(GameTestHelper helper, Evening evening) {
        ServerPlayer host = evening.host;
        UUID id = host.getUUID();
        int before = Goodwill.of(helper.getLevel(), BallProbe.realm(BallProbe.guests(id).get(1)), id);
        helper.assertTrue(Revel.of(host).is(Revel.Kind.BALL), "Er tanzt nicht mit");
        helper.assertValueEqual(Revel.of(host).slot(), BallProbe.guests(id).get(1).slot() ^ 1, "sein Platz neben ihr");
        follow(helper, host, 120, () -> {
            for (RevellerEntity who : BallProbe.guests(id)) {
                if (who.loop().equals(RevellerEntity.BALL)) {
                    double off = who.position().distanceTo(who.step(Balls.floor(id), helper.getLevel().getGameTime() - who.since()).at());
                    helper.assertTrue(off < 0.3, who.getDisplayName().getString() + " ist " + off + " Blöcke neben seinem Platz");
                    helper.assertFalse(who.isInWall(), who.getDisplayName().getString() + " steckt beim Tanzen in der Wand");
                }
            }
            helper.assertFalse(BallProbe.guests(id).getFirst().loop().equals(RevellerEntity.BALL), "Ihr Herr tanzt an derselben Stelle weiter");
            // gleich zum Schluss
            BallProbe.skip(host, BallDance.END - 6.0);
            follow(helper, host, 150, () -> {
                helper.assertTrue(Balls.stage(id).equals("MINGLE"), "Nach dem Tanz wird nicht geredet: " + Balls.stage(id));
                helper.assertTrue(Revel.of(host).is(Revel.Kind.NONE), "Er tanzt immer noch");
                helper.assertTrue(Goodwill.of(helper.getLevel(), BallProbe.realm(BallProbe.guests(id).get(1)), id) >= before + 10, "Der Tanz hat ihr nicht gefallen");
                BallProbe.bye(id);
                ModGameTests.await(helper, () -> Balls.stage(id).equals("LEAVES") || Balls.stage(id).isEmpty(), 200, () -> "Niemand geht: " + Balls.stage(id), () -> {
                    helper.assertTrue(Balls.wait(helper.getLevel().getServer(), id) == Balls.EVERY, "Er dürfte gleich wieder einladen");
                    helper.assertTrue(Goodwill.of(helper.getLevel(), Realm.byId("eisenmark"), id) >= 5, "Die Einladung hat niemanden gefreut");
                    ModGameTests.await(helper, () -> Balls.stage(id).isEmpty(), 500, () -> "Die Gäste gehen nicht nach Hause", () -> {
                        over(helper, evening);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** So viele Ticks lang bleibt der Spieler auf seinem Platz im Tanz (das macht sonst sein Spiel). */
    private static void follow(GameTestHelper helper, ServerPlayer host, int ticks, Runnable then) {
        Revel revel = Revel.of(host);
        if (revel.is(Revel.Kind.BALL)) {
            Vec3 at = revel.step(helper.getLevel().getGameTime() - revel.since()).at();
            host.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        }
        if (ticks <= 0) {
            then.run();
        } else {
            helper.runAfterDelay(1, () -> follow(helper, host, ticks - 1, then));
        }
    }

    // =====================================================================================
    // Gespräche
    // =====================================================================================

    private static void talks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Evening evening = open(helper, 0);
        ServerPlayer host = evening.host;
        UUID id = host.getUUID();
        Balls.hurry(host, -1.0);
        Coins.give(host, 2000);
        RevellerEntity king = BallProbe.guests(id).stream().filter(who -> who.garb().equals("eisenmark|r")).findFirst().orElseThrow();
        RevellerEntity other = BallProbe.guests(id).stream().filter(who -> who.garb().equals("dornfels|r")).findFirst().orElseThrow();
        Realm eisenmark = Realm.byId("eisenmark");
        Realm dornfels = Realm.byId("dornfels");
        host.stopRiding();
        host.snapTo(king.getX() + 1.0, king.getY(), king.getZ(), 0.0f, 0.0f);
        // das richtige Lob
        helper.assertTrue(Balls.talk(host, king), "Der König redet nicht mit ihm");
        Balls.answered(host, king, 0);
        List<Realm.Trait> praise = BallProbe.praise(king);
        helper.assertTrue(praise.size() == 3 && praise.contains(eisenmark.strength()) && praise.contains(eisenmark.weakness()), "Die Komplimente passen nicht: " + praise);
        Balls.answered(host, king, praise.indexOf(eisenmark.strength()));
        helper.assertValueEqual(Goodwill.of(level, eisenmark, id), 12, "nach dem richtigen Lob");
        // und ausgerechnet das falsche
        Balls.talk(host, other);
        Balls.answered(host, other, 0);
        Balls.answered(host, other, BallProbe.praise(other).indexOf(dornfels.weakness()));
        helper.assertValueEqual(Goodwill.of(level, dornfels, id), -10, "nach dem peinlichen Lob");
        // ein Geschenk (jetzt: Neuigkeiten, Geschenk, Vertrag, Tanz)
        int purse = Coins.total(host);
        Balls.talk(host, king);
        Balls.answered(host, king, 1);
        helper.assertTrue(Coins.total(host) < purse, "Das Geschenk hat nichts gekostet");
        helper.assertTrue(Goodwill.of(level, eisenmark, id) >= 22, "Das Geschenk hat ihn nicht gefreut");
        // wer ihm freundlich gesinnt ist, handelt billiger
        int plain = Diplomacy.tradePrice(eisenmark);
        int cheap = Goodwill.price(level, eisenmark, id, plain);
        helper.assertTrue(cheap < plain, "Der Vertrag wird nicht billiger: " + cheap + " statt " + plain);
        Balls.talk(host, king);
        Balls.answered(host, king, 1);                                                      // (Neuigkeiten, Vertrag, Tanz)
        int before = Coins.total(host);
        Balls.answered(host, king, 0);
        helper.assertTrue(Diplomacy.standing(level.getServer().overworld(), eisenmark, id) == Diplomacy.Standing.TRADE, "Es gibt keinen Handelsvertrag");
        helper.assertValueEqual(before - Coins.total(host), cheap, "Preis des Vertrags");
        // der Herold lässt aufspielen
        RevellerEntity herald = Balls.cast(id).stream().filter(who -> who.trade().equals("crier")).findFirst().orElseThrow();
        Balls.talk(host, herald);
        Balls.answered(host, herald, 0);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(Balls.stage(id).equals("CALL"), "Der Herold lässt nicht aufspielen: " + Balls.stage(id));
            RealmState.of(level.getServer().overworld()).pact(eisenmark, id).setTreaty(RealmState.Treaty.NONE);
            over(helper, evening);
            helper.succeed();
        });
    }

    // =====================================================================================
    // Zwischenfälle
    // =====================================================================================

    private static void cup(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Evening evening = open(helper, 1);
        ServerPlayer host = evening.host;
        UUID id = host.getUUID();
        Balls.hurry(host, -1.0);
        host.stopRiding();
        BallFloor floor = Balls.floor(id);
        host.snapTo(floor.center().x, floor.center().y, floor.center().z, evening.hall.toDoor(), 0.0f);
        Realm rabenstein = Realm.byId("rabenstein");
        Goodwill.set(level, rabenstein, id, -60);
        helper.assertTrue(Balls.trouble(host, "gift"), "Es kommt kein falscher Mundschenk");
        RevellerEntity stranger = BallProbe.stranger(id);
        helper.assertTrue(stranger != null && stranger.trade().equals("false_cupbearer"), "Der Mundschenk ist echt");
        ModGameTests.await(helper, () -> BallProbe.offering(id), 420, () -> "Der Mundschenk kommt nicht bis zum Gastgeber: " + stranger.position().distanceTo(host.position()), () -> {
            helper.assertTrue(stranger.distanceTo(host) < 3.0, "Er steht zu weit weg");
            helper.assertTrue(Balls.talk(host, stranger), "Er antwortet nicht");
            Balls.answered(host, stranger, 1);                                              // „Trink du zuerst.“
            helper.assertTrue(stranger.loop().equals("ergeben"), "Er ergibt sich nicht");
            helper.assertTrue(Balls.cast(id).stream().filter(who -> who.trade().equals("royal_guard")).count() == 2, "Keine Wachen kommen");
            helper.assertTrue(Goodwill.of(level, Realm.byId("eisenmark"), id) >= 4, "Niemand atmet auf");
            helper.assertTrue(Goodwill.of(level, rabenstein, id) <= -60, "Wer ihn schickte, freut sich auch noch");
            ModGameTests.await(helper, () -> BallProbe.calm(id), 300, () -> "Der Zwischenfall hört nicht auf", () -> {
                over(helper, evening);
                helper.succeed();
            });
        });
    }

    private static void quarrel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Evening evening = open(helper, 0);
        ServerPlayer host = evening.host;
        UUID id = host.getUUID();
        Balls.hurry(host, -1.0);
        Coins.give(host, 200);
        helper.assertTrue(Balls.trouble(host, "streit"), "Niemand streitet");
        List<RevellerEntity> both = BallProbe.quarrellers(id);
        helper.assertTrue(both.size() == 2 && both.getFirst() != both.getLast(), "Es streiten nicht zwei");
        ModGameTests.await(helper, () -> BallProbe.offering(id), 300, () -> "Sie finden nicht zueinander: " + both.getFirst().distanceTo(both.getLast()), () -> {
            helper.assertTrue(both.stream().allMatch(who -> who.loop().equals("droht")), "Sie drohen sich nicht");
            helper.assertTrue(both.getFirst().distanceTo(both.getLast()) < 4.0, "Sie brüllen quer durch den Saal");
            helper.assertTrue(Balls.talk(host, both.getFirst()), "Er hört nicht zu");
            Balls.answered(host, both.getFirst(), 2);                                       // „Darauf trinken wir!“
            for (RevellerEntity who : both) {
                helper.assertTrue(Goodwill.of(level, BallProbe.realm(who), id) >= 5, "Die Versöhnung bringt kein Wohlwollen");
                helper.assertFalse(who.loop().equals("droht"), "Er droht immer noch");
            }
            ModGameTests.await(helper, () -> BallProbe.calm(id), 200, () -> "Der Streit hört nicht auf", () -> {
                over(helper, evening);
                helper.succeed();
            });
        });
    }

    // =====================================================================================
    // Wohlwollen
    // =====================================================================================

    private static void goodwill(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel home = level.getServer().overworld();
        UUID id = UUID.randomUUID();
        Realm realm = Realm.byId("silberau");
        helper.assertValueEqual(Goodwill.of(level, realm, id), 0, "Wohlwollen zu Anfang");
        helper.assertValueEqual(Goodwill.mood(level, realm, id), Goodwill.Mood.POLITE, "Stimmung zu Anfang");
        Goodwill.add(level, realm, id, 300);
        helper.assertValueEqual(Goodwill.of(level, realm, id), 100, "mehr geht nicht");
        helper.assertValueEqual(Goodwill.price(level, realm, id, 200), 120, "höchstens vierzig Prozent billiger");
        helper.assertTrue(Goodwill.warm(level, realm, id) && Goodwill.friendly(level, realm, id), "herzlich ist auch freundlich");
        Goodwill.set(level, realm, id, -100);
        helper.assertValueEqual(Goodwill.price(level, realm, id, 200), 260, "höchstens dreißig Prozent teurer");
        helper.assertValueEqual(Goodwill.mood(level, realm, id), Goodwill.Mood.ANGRY, "Stimmung ganz unten");
        // jeden Tag verblasst es
        Goodwill.set(level, realm, id, 30);
        helper.assertValueEqual(BallProbe.later(home, realm, id, 7), 23, "nach sieben Tagen");
        Goodwill.set(level, realm, id, -3);
        helper.assertValueEqual(BallProbe.later(home, realm, id, 9), 0, "nach neun Tagen");
        helper.succeed();
    }
}
