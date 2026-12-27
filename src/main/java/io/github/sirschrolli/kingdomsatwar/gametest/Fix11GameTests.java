package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.RealmTidings;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Tests zu Version 1.1: Das Banner der Reiche kommt erst, wenn jemand auch bleibt; Krieger eines vergangenen Heerhaufens ziehen ab. */
final class Fix11GameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TIDINGS =
            ModGameTests.TEST_FUNCTIONS.register("fix11_realm_tidings", () -> Fix11GameTests::tidings);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STRAYS =
            ModGameTests.TEST_FUNCTIONS.register("fix11_lost_raiders", () -> Fix11GameTests::lostRaiders);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NORTH =
            ModGameTests.TEST_FUNCTIONS.register("fix11_compass_north", () -> Fix11GameTests::compassNorth);

    private Fix11GameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(TIDINGS, STRAYS, NORTH)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Krieger, deren Heerhaufen es nicht mehr gibt, verschwinden; wer zu keinem gehört oder auf Streife ist, bleibt. */
    private static void lostRaiders(GameTestHelper helper) {
        RealmWarriorEntity stray = helper.spawn(ModEntities.REALM_WARRIORS.get(WarriorRole.FOOTMAN).get(), 3, 2, 3);
        stray.joinRaid(java.util.UUID.randomUUID(), helper.absolutePos(new BlockPos(6, 2, 6)));
        stray.setPersistenceRequired();
        RealmWarriorEntity settled = helper.spawn(ModEntities.REALM_WARRIORS.get(WarriorRole.FOOTMAN).get(), 5, 2, 3);
        settled.setPersistenceRequired();
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(stray.isRemoved(), "der Krieger eines vergangenen Heerhaufens steht noch da");
            helper.assertTrue(settled.isAlive() && !settled.isRemoved(), "ein Krieger ohne Heerhaufen ist verschwunden");
            helper.succeed();
        });
    }

    /** Der Wegkompass ohne Ziel: Wer nach Norden blickt, hat ihn vor sich, nach Westen rechts, nach Süden hinter sich, nach Osten links. */
    private static void compassNorth(GameTestHelper helper) {
        float[][] looks = {{180.0f, 0.0f}, {-180.0f, 0.0f}, {90.0f, 0.25f}, {0.0f, 0.5f}, {360.0f, 0.5f}, {-90.0f, 0.75f}, {270.0f, 0.75f}, {135.0f, 0.125f}};
        for (float[] look : looks) {
            float north = io.github.sirschrolli.kingdomsatwar.waystone.WaystoneCompass.north(look[0]);
            helper.assertTrue(Math.abs(north - look[1]) < 1.0e-4f, "Blick " + look[0] + ": Norden bei " + north + " statt " + look[1]);
            // dieselbe Richtung, wie Minecraft sie rechnet: der Winkel zu einem Ort weit im Norden, gegen die Blickrichtung des Spielers
            double yaw = Math.toRadians(look[0]);
            double toNorth = Math.atan2(-1000.0, 0.0) - Math.atan2(Math.cos(yaw), -Math.sin(yaw));
            double turn = toNorth / (2.0 * Math.PI);
            helper.assertTrue(Math.abs(turn - north - Math.rint(turn - north)) < 1.0e-4, "Blick " + look[0] + ": anders als im Fenster");
        }
        helper.succeed();
    }

    /** Ein Reisender, alle zwei Sekunden angesehen (wie {@code RealmWar.discover}). */
    private static final class Walk {
        final RealmTidings tidings = new RealmTidings();
        final List<String> heard = new ArrayList<>();
        long now = 100_000L;
        double x;

        /** So viele Blicke lang in diesem Reich; {@code speed}: Blöcke je Sekunde. */
        void in(String realm, int looks, double speed, boolean isNew) {
            for (int i = 0; i < looks; i++) {
                this.now += 40;
                this.x += speed * 2.0;
                RealmTidings.News news = this.tidings.look(realm, this.x, 0.0, this.now, isNew && i == 0);
                if (news != RealmTidings.News.NONE) {
                    this.heard.add(realm + ":" + news);
                }
            }
        }
    }

    private static void tidings(GameTestHelper helper) {
        // zu Fuß durch lauter bekannte Reiche: je eine Zeile, beim Ankommen in der Welt keine
        Walk known = new Walk();
        known.in("a", 10, 4.0, false);
        known.in("b", 10, 4.0, false);
        known.in("a", 10, 4.0, false);
        known.in("b", 10, 4.0, false);
        helper.assertValueEqual(known.heard, List.of("b:LINE", "a:LINE"), "bekannte Reiche zu Fuß (dieselbe Zeile höchstens alle drei Minuten)");
        // im Flug über zehn neue Grafschaften: Stille; wo er bleibt, stellt sich das Reich vor
        Walk flight = new Walk();
        for (int i = 0; i < 10; i++) {
            flight.in("neu" + i, 4, 26.0, true);
        }
        helper.assertTrue(flight.heard.isEmpty(), "im Flug: " + flight.heard);
        flight.in("neu9", 4, 0.0, false);
        helper.assertValueEqual(flight.heard, List.of("neu9:BIG"), "gelandet");
        // an der Grenze hin und her: nichts
        Walk border = new Walk();
        for (int i = 0; i < 20; i++) {
            border.in(i % 2 == 0 ? "a" : "b", 1, 1.0, true);
        }
        helper.assertTrue(border.heard.isEmpty(), "an der Grenze: " + border.heard);
        // zwei neue in derselben Minute: das zweite nur als Zeile, groß erst beim nächsten Mal
        Walk two = new Walk();
        two.in("a", 5, 3.0, true);
        two.in("b", 5, 3.0, true);
        two.in("a", 40, 3.0, false);
        two.in("b", 5, 3.0, false);
        helper.assertValueEqual(two.heard, List.of("a:BIG", "b:LINE", "a:LINE", "b:BIG"), "zwei neue Reiche kurz nacheinander");
        helper.succeed();
    }
}
