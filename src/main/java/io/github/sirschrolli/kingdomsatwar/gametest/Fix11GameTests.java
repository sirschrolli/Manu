package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.war.RealmTidings;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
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

/** Tests zu Version 1.1: Das Banner der Reiche kommt erst, wenn jemand auch bleibt. */
final class Fix11GameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TIDINGS =
            ModGameTests.TEST_FUNCTIONS.register("fix11_realm_tidings", () -> Fix11GameTests::tidings);

    private Fix11GameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(TIDINGS)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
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
