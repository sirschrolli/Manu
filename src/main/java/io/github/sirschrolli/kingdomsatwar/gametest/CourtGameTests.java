package io.github.sirschrolli.kingdomsatwar.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.sirschrolli.kingdomsatwar.block.SeatBlock;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.court.CourtierEntity;
import io.github.sirschrolli.kingdomsatwar.court.Heralds;
import io.github.sirschrolli.kingdomsatwar.court.Trials;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Hof halten (seit 2.0): Wer auf seinem Thron sitzt, bekommt Besuch; Antworten und Urteile ändern die Stimmung, manches erst am nächsten Tag; und der Herold lockt die Leute an. */
final class CourtGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLEA = test("court_plea", CourtGameTests::plea);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TRIAL = test("court_trial", CourtGameTests::trial);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TEXTS = test("court_texts", CourtGameTests::texts);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HERALD = test("court_herald", CourtGameTests::herald);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DOOR = test("court_door", CourtGameTests::door);

    private CourtGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, PLEA, "court_plea", 3200);
        TownGameTests.own(event, TRIAL, "court_trial", 2000);
        TownGameTests.own(event, TEXTS, "court_texts", 100);
        TownGameTests.own(event, HERALD, "court_herald", 2200);
        TownGameTests.own(event, DOOR, "court_door", 2600);
    }

    /** Ein Thron mit Blick nach Süden, und der Spieler sitzt darauf. */
    private static BlockPos enthrone(GameTestHelper helper, ServerPlayer lord, int x, int z) {
        ServerLevel level = helper.getLevel();
        BlockPos throne = helper.absolutePos(new BlockPos(x, TownGameTests.ground(helper), z));
        BlockState state = ModBlocks.THRONE.get().defaultBlockState().setValue(SeatBlock.FACING, Direction.SOUTH);
        level.setBlockAndUpdate(throne, state);
        lord.stopRiding();
        helper.assertTrue(SeatEntity.sit(level, throne, ModBlocks.THRONE.get().seatHeight(), Direction.SOUTH, lord), "Er kann sich nicht setzen");
        Court.onSit(lord, throne, Direction.SOUTH);
        return throne;
    }

    /** Die Siedlung verschwindet wieder (sonst steht sie der nächsten Prüfung im Weg), und der Spieler geht. */
    private static void over(MinecraftServer server, ServerPlayer lord, Town town) {
        Court.reset(server, lord.getUUID());
        Heralds.reset(server, lord.getUUID());
        TownManager.disband(server, town);
        Fix11WesenGameTests.leave(lord);
    }

    private static int mood(MinecraftServer server, Town town) {
        return Reign.rule(server, town.id()).mood();
    }

    private static void plea(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ServerPlayer lord = Fix11WesenGameTests.player(helper, "Hofherr", helper.absoluteVec(new Vec3(24.5, TownGameTests.ground(helper), 12.5)), 0.0f);
        Town town = TownGameTests.found(helper, lord, new BlockPos(30, TownGameTests.ground(helper), 30));
        Court.reset(server, lord.getUUID());
        Reign.rule(server, town.id()).setMood(50);
        Coins.give(lord, 60);
        // ein Kind mit einer Katze, danach die Ratten
        Court.renew(server, lord.getUUID(), "plea:cat", "plea:rats");
        BlockPos throne = enthrone(helper, lord, 24, 10);
        CourtierEntity[] guest = {null};
        ModGameTests.await(helper, () -> Court.stage(lord.getUUID()).startsWith("ASKS"), 1100, () -> "Niemand kommt vor den Thron: " + Court.stage(lord.getUUID()), () -> {
            guest[0] = Court.first(lord.getUUID());
            double far = Math.sqrt(guest[0].distanceToSqr(Vec3.atBottomCenterOf(throne)));
            helper.assertTrue(guest[0].trade().equals("child") && guest[0].isFeminine() && guest[0].asks(), "Es ist nicht das Mädchen mit der Katze: " + guest[0].trade());
            helper.assertTrue(far > 1.6 && far < 4.4, "Sie steht " + far + " Blöcke vor dem Thron");
            helper.assertTrue(guest[0].getZ() > throne.getZ() + 1.0, "Sie steht nicht vor dem Thron, sondern dahinter");
            Court.answer(lord, Court.CHOOSE, 0);
            helper.assertTrue(mood(server, town) == 56, "Die Katze ist Ritterin, aber die Stimmung ist " + mood(server, town) + " statt 56");
            helper.assertTrue("jubelt".equals(guest[0].posture()), "Das Mädchen freut sich nicht: " + guest[0].posture());
            Court.answer(lord, Court.CHOOSE, 1);
            helper.assertTrue(mood(server, town) == 56, "Eine zweite Antwort zählt noch einmal");
            Court.answer(lord, Court.NEXT, 0);
            ModGameTests.await(helper, () -> Court.stage(lord.getUUID()).equals("ASKS plea:rats"), 1100, () -> "Der Nächste rückt nicht auf: " + Court.stage(lord.getUUID()), () -> {
                int before = Coins.total(lord);
                Court.answer(lord, Court.CHOOSE, 2);                                           // „Versprecht ihm Geld …“
                helper.assertTrue(Coins.total(lord) == before && Court.promises(server, lord.getUUID()) == 1, "Der Flötenspieler bekam Geld, oder niemand merkt sich das Versprechen");
                helper.assertTrue(Court.heard(server, lord.getUUID()) == 2, "Zwei waren da, gezählt wurden " + Court.heard(server, lord.getUUID()));
                Court.answer(lord, Court.NEXT, 0);
                // am nächsten Tag kommen die Ratten zurück
                Court.renew(server, lord.getUUID());
                ModGameTests.await(helper, () -> Court.promises(server, lord.getUUID()) == 0, 300, () -> "Die Ratten kommen nicht zurück", () -> {
                    helper.assertTrue(mood(server, town) == 52, "Die Ratten sind zurück, aber die Stimmung ist " + mood(server, town) + " statt 52");
                    ModGameTests.await(helper, () -> guest[0].isRemoved(), 900, () -> "Das Mädchen geht nicht heim", () -> {
                        over(server, lord, town);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** Im richtigen Thronsaal: Drei Erwachsene kommen nacheinander durch das Tor, ohne darin hängen zu bleiben. */
    private static void door(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        int y = TownGameTests.ground(helper);
        ServerPlayer lord = Fix11WesenGameTests.player(helper, "Burgherr", helper.absoluteVec(new Vec3(24.5, y, 12.5)), 0.0f);
        Town town = TownGameTests.found(helper, lord, new BlockPos(10, y, 10));
        TownManager.buildInstantly(level, town, io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType.THRONE_HALL, helper.absolutePos(new BlockPos(24, y - 1, 30)), net.minecraft.world.level.block.Rotation.NONE);
        BlockPos throne = null;
        for (BlockPos p : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(18, y, 20)), helper.absolutePos(new BlockPos(30, y + 7, 41)))) {
            if (level.getBlockState(p).is(ModBlocks.THRONE.get())) {
                throne = p.immutable();
            }
        }
        helper.assertTrue(throne != null, "Im Thronsaal steht kein Thron");
        BlockPos seat = throne;
        Court.reset(server, lord.getUUID());
        Court.renew(server, lord.getUUID(), "plea:road", "plea:fence", "plea:school");
        Direction facing = level.getBlockState(seat).getValue(SeatBlock.FACING);
        helper.assertTrue(SeatEntity.sit(level, seat, ModBlocks.THRONE.get().seatHeight(), facing, lord), "Er kann sich nicht setzen");
        Court.onSit(lord, seat, facing);
        int[] ticks = {0, 0, 0};
        StringBuilder track = new StringBuilder();
        helper.onEachTick(() -> {
            CourtierEntity first = Court.first(lord.getUUID());
            String stage = Court.stage(lord.getUUID());
            if (first != null && stage.startsWith("COMES") && ticks[2] < 3) {
                ticks[0]++;
                if (ticks[0] % 10 == 1) {
                    track.append(String.format(java.util.Locale.ROOT, "%.1f/%.1f/%.1f%s ", first.getX() - seat.getX(), first.getY() - seat.getY(), first.getZ() - seat.getZ(), first.horizontalCollision ? "!" : ""));
                }
            }
        });
        arrives(helper, server, lord, town, ticks, track, 0);
    }

    private static void arrives(GameTestHelper helper, MinecraftServer server, ServerPlayer lord, Town town, int[] ticks, StringBuilder track, int number) {
        ticks[0] = 0;
        track.setLength(0);
        ModGameTests.await(helper, () -> Court.stage(lord.getUUID()).startsWith("ASKS"), 800, () -> number + " kommt nicht: " + Court.stage(lord.getUUID()) + " " + track, () -> {
            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Thronsaal] Gast {} brauchte {} Ticks: {}", number, ticks[0], track);
            helper.assertTrue(ticks[0] < 600, "Gast " + number + " hängt " + ticks[0] + " Ticks fest: " + track);
            Court.answer(lord, Court.CHOOSE, 1);
            Court.answer(lord, Court.NEXT, 0);
            if (number < 2) {
                arrives(helper, server, lord, town, ticks, track, number + 1);
            } else {
                over(server, lord, town);
                helper.succeed();
            }
        });
    }

    private static void trial(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ServerPlayer lord = Fix11WesenGameTests.player(helper, "Richter", helper.absoluteVec(new Vec3(24.5, TownGameTests.ground(helper), 12.5)), 0.0f);
        Town town = TownGameTests.found(helper, lord, new BlockPos(30, TownGameTests.ground(helper), 30));
        Court.reset(server, lord.getUUID());
        Reign.rule(server, town.id()).setMood(50);
        Court.renew(server, lord.getUUID(), "trial:hens");
        enthrone(helper, lord, 24, 10);
        ModGameTests.await(helper, () -> Court.stage(lord.getUUID()).startsWith("ASKS"), 1100, () -> "Kläger und Angeklagter kommen nicht: " + Court.stage(lord.getUUID()), () -> {
            CourtierEntity accuser = Court.first(lord.getUUID());
            CourtierEntity accused = Court.second(lord.getUUID());
            helper.assertTrue(accuser != accused && accuser.distanceToSqr(accused) > 1.0, "Sie stehen ineinander");
            helper.assertTrue("angeklagt".equals(accused.posture()) && accuser.posture() == null, "Man sieht nicht, wer der Angeklagte ist: " + accused.posture() + ", " + accuser.posture());
            Court.answer(lord, Court.CHOOSE, 0);
            helper.assertTrue(Court.stage(lord.getUUID()).startsWith("ASKS"), "Ein Streit lässt sich wie eine Bitte beantworten");
            Court.answer(lord, Court.JUDGE, Trials.ACQUIT);
            helper.assertTrue(mood(server, town) == 55, "Unschuldig freigesprochen, aber die Stimmung ist " + mood(server, town) + " statt 55");
            helper.assertTrue(accused.posture() == null || accused.posture().equals("jubelt"), "Der Freigesprochene steht noch da wie ein Angeklagter: " + accused.posture());
            // steht er auf, warten sie eine Weile und gehen dann
            lord.stopRiding();
            Court.answer(lord, Court.NEXT, 0);
            ModGameTests.await(helper, () -> Court.stage(lord.getUUID()).equals("zu"), 900, () -> "Die Audienz endet nicht: " + Court.stage(lord.getUUID()), () -> {
                helper.assertTrue(accuser.isRemoved() && accused.isRemoved(), "Sie sind noch da, obwohl die Audienz vorbei ist");
                over(server, lord, town);
                helper.succeed();
            });
        });
    }

    /** Zu jeder Bitte und jedem Streit gibt es alle Texte, auf Deutsch und auf Englisch, und keiner ist zu lang für das Fenster. */
    private static void texts(GameTestHelper helper) {
        for (String language : new String[] {"de_de", "en_us"}) {
            JsonObject texts;
            try (var in = CourtGameTests.class.getResourceAsStream("/assets/kingdomsatwar/lang/" + language + ".json")) {
                helper.assertTrue(in != null, "Keine Sprachdatei " + language);
                texts = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            List<String> wrong = new ArrayList<>();
            List<String> ids = new ArrayList<>(Court.pleas());
            ids.addAll(io.github.sirschrolli.kingdomsatwar.court.Nobles.demands());
            for (String id : ids) {
                String key = "court.kingdomsatwar.plea." + id;
                check(texts, wrong, key, 175);
                for (int i = 1; i <= Court.options(id); i++) {
                    check(texts, wrong, key + "." + i, 48);
                    check(texts, wrong, key + "." + i + ".then", 150);
                    for (String later : Court.later(id, i - 1)) {
                        check(texts, wrong, key + "." + i + ".later" + later, 200);
                    }
                }
                helper.assertTrue(Court.options(id) >= 2 && Court.options(id) <= 3, id + ": " + Court.options(id) + " Antworten");
            }
            for (Trials.Trial trial : Trials.ALL) {
                String key = "court.kingdomsatwar.trial." + trial.id();
                check(texts, wrong, key, 30);
                for (String part : new String[] {".accuse", ".defend"}) {
                    check(texts, wrong, key + part, 100);
                }
                check(texts, wrong, key + ".truth", 170);
                helper.assertTrue(trial.witnesses().size() == 3, trial.id() + ": nicht drei Zeugen");
                for (int i = 1; i <= 3; i++) {
                    check(texts, wrong, key + ".w" + i + ".who", 24);
                    check(texts, wrong, key + ".w" + i, 125);
                }
            }
            helper.assertTrue(wrong.isEmpty(), language + ": " + wrong);
        }
        helper.succeed();
    }

    private static void check(JsonObject texts, List<String> wrong, String key, int most) {
        if (!texts.has(key)) {
            wrong.add(key + " fehlt");
        } else if (texts.get(key).getAsString().length() > most) {
            wrong.add(key + " ist " + texts.get(key).getAsString().length() + " Zeichen lang");
        }
    }

    private static void herald(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ServerPlayer lord = Fix11WesenGameTests.player(helper, "Held", helper.absoluteVec(new Vec3(20.5, TownGameTests.ground(helper), 20.5)), 0.0f);
        Town town = TownGameTests.found(helper, lord, new BlockPos(24, TownGameTests.ground(helper), 24));
        Heralds.reset(server, lord.getUUID());
        Reign.rule(server, town.id()).setMood(50);
        for (int i = 0; i < 4; i++) {
            TownManager.spawnCitizen(level, town, i % 2 == 0 ? Profession.FARMER : Profession.BUILDER,
                    helper.absoluteVec(new Vec3(14.5 + i * 4, TownGameTests.ground(helper), 34.5)), null, null);
        }
        Heralds.tell(server, lord.getUUID(), "castle", Realm.RABENSTEIN.shortName());
        Heralds.tell(server, lord.getUUID(), "victory", Realm.RABENSTEIN.shortName());
        helper.assertTrue(Heralds.news(server, lord.getUUID()) == 1, "Burg und Sieg über dasselbe Reich werden zweimal ausgerufen: " + Heralds.news(server, lord.getUUID()));
        Heralds.force(level, lord, town.banner(), Component.literal(town.name()), "castle", Realm.RABENSTEIN.shortName());
        boolean[] cheered = {false};
        ModGameTests.await(helper, () -> Heralds.stage(lord.getUUID()).startsWith("CHEERS"), 1700, () -> "Der Herold kommt nicht zu Wort: " + Heralds.stage(lord.getUUID()), () -> {
            helper.assertTrue(mood(server, town) == 53, "Alle jubeln, aber die Stimmung ist " + mood(server, town) + " statt 53");
            ModGameTests.await(helper, () -> {
                for (var citizen : level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity.class, new net.minecraft.world.phys.AABB(town.banner()).inflate(14.0))) {
                    cheered[0] |= citizen.festive() > 0;
                }
                return cheered[0];
            }, 110, () -> "Niemand jubelt", () -> ModGameTests.await(helper, () -> Heralds.stage(lord.getUUID()).equals("-"), 900, () -> "Der Herold geht nicht: " + Heralds.stage(lord.getUUID()), () -> {
                over(server, lord, town);
                helper.succeed();
            }));
        });
    }
}
