package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.festival.Festival;
import io.github.sirschrolli.kingdomsatwar.festival.FestivalEntity;
import io.github.sirschrolli.kingdomsatwar.festival.Festivals;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Choreography;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Fair;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairProp;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Fairs;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Revel;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Das Dorffest mit Tanz und Spielen (seit 2.0): Es findet Platz, ohne etwas zu verändern, wer mittanzt, wird eingereiht und wieder freigelassen, und jedes Spiel lässt sich gewinnen. */
final class FairGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LAYOUT = test("fair_layout", FairGameTests::layout);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DANCE = test("fair_dance", FairGameTests::dance);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GAMES = test("fair_games", FairGameTests::games);

    private FairGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, LAYOUT, "fair_layout", 300);
        TownGameTests.own(event, DANCE, "fair_dance", 900);
        TownGameTests.own(event, GAMES, "fair_games", 1400);
    }

    private static FestivalEntity square(GameTestHelper helper) {
        Festivals.force(helper.getLevel(), true);
        Festivals.testTime = 6000L;
        Fairs.testing = true;
        return FestivalEntity.place(helper.getLevel(), helper.absolutePos(new BlockPos(24, TownGameTests.ground(helper) - 1, 24)), Festivals.active(helper.getLevel()), "Prüfdorf");
    }

    private static void over(FestivalEntity square, ServerPlayer... players) {
        square.discard();
        Festivals.reset();
        Fairs.testing = false;
        for (ServerPlayer player : players) {
            Fix11WesenGameTests.leave(player);
        }
    }

    private static ServerPlayer guest(GameTestHelper helper, String name) {
        return Fix11WesenGameTests.player(helper, name, helper.absoluteVec(new Vec3(24.5, TownGameTests.ground(helper), 24.5)), 0.0f);
    }

    private static void layout(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        // ein Haus mitten auf der einen Seite: Dort steht nichts
        int ground = TownGameTests.ground(helper);
        for (int x = 28; x < 40; x++) {
            for (int z = 16; z < 32; z++) {
                for (int y = 0; y < 4; y++) {
                    helper.setBlock(new BlockPos(x, ground + y, z), Blocks.OAK_PLANKS);
                }
            }
        }
        ServerPlayer player = guest(helper, "Festgast");
        FestivalEntity square = square(helper);
        ModGameTests.await(helper, () -> Fairs.at(level, square.position()) != null && Fairs.games(Fairs.at(level, square.position())).size() == 4, 100,
                () -> "Nicht alle Spiele finden Platz: " + (Fairs.at(level, square.position()) == null ? "kein Fest" : Fairs.games(Fairs.at(level, square.position())).toString()), () -> {
                    Fair fair = Fairs.at(level, square.position());
                    helper.assertTrue(Fairs.floor(fair) != null, "Es gibt keinen Tanzboden");
                    helper.assertTrue(Fairs.dancers(fair).size() == 8, "Acht Tänzer sollten da sein, es sind " + Fairs.dancers(fair).size());
                    helper.assertTrue(Fairs.minstrels(fair).size() == 3, "Drei Spielleute sollten da sein, es sind " + Fairs.minstrels(fair).size());
                    helper.assertTrue(Fairs.artists(fair).size() == 2, "Zwei Gaukler sollten da sein, es sind " + Fairs.artists(fair).size());
                    for (FairProp kind : FairProp.GAMES) {
                        Vec3 at = helper.relativeVec(Fairs.prop(fair, kind).position());
                        helper.assertFalse(at.x > 28.0 && at.x < 40.0 && at.z > 16.0 && at.z < 32.0, kind + " steht im Haus");
                    }
                    over(square, player);
                    helper.runAfterDelay(5, () -> {
                        helper.assertTrue(level.getEntities(Fairground.REVELLER.get(), helper.getBounds().inflate(8.0), who -> true).isEmpty(), "Nach dem Fest sind noch Festgäste da");
                        helper.assertTrue(level.getEntities(Fairground.PROP.get(), helper.getBounds().inflate(8.0), who -> true).isEmpty(), "Nach dem Fest stehen noch Spiele da");
                        helper.succeed();
                    });
                });
    }

    private static void dance(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = guest(helper, "Tänzerin");
        ServerPlayer shy = guest(helper, "Schüchterner");
        FestivalEntity square = square(helper);
        ModGameTests.await(helper, () -> Fairs.at(level, square.position()) != null && Fairs.floor(Fairs.at(level, square.position())) != null, 100, () -> "Kein Tanzboden", () -> {
            Fair fair = Fairs.at(level, square.position());
            Vec3 floor = Fairs.floor(fair);
            player.snapTo(floor.x, floor.y, floor.z, 0.0f, 0.0f);
            shy.snapTo(floor.x + 0.5, floor.y, floor.z, 0.0f, 0.0f);
            Fairs.dance(level, fair, 150.0, player, shy);
            Revel one = Revel.of(player);
            Revel two = Revel.of(shy);
            helper.assertTrue(one.is(Revel.Kind.DANCE) && two.is(Revel.Kind.DANCE), "Sie tanzen nicht mit: " + one.kind() + ", " + two.kind());
            helper.assertTrue(one.slot() != two.slot(), "Beide stehen auf demselben Platz");
            double apart = Choreography.spot(floor, one.radius(), 0, one.count(), 20.0).distanceTo(Choreography.spot(floor, one.radius(), 1, one.count(), 20.0));
            helper.assertTrue(apart > 1.3 && apart < 1.7, "Zwei Nachbarn stehen " + apart + " Blöcke auseinander, ihre Hände treffen sich nicht");
            shy.setShiftKeyDown(true);                                                         // er will nicht mehr
            ModGameTests.await(helper, () -> Revel.of(shy).is(Revel.Kind.NONE), 20, () -> "Schleichen hört nicht auf", () -> {
                helper.assertTrue(Revel.of(player).is(Revel.Kind.DANCE), "Sie tanzt nicht mehr, obwohl sie will");
                ModGameTests.await(helper, () -> Revel.of(player).is(Revel.Kind.NONE), 360, () -> "Der Tanz endet nicht", () -> {
                    helper.assertTrue(player.hasEffect(MobEffects.SPEED), "Nach dem Tanz fühlt sie sich nicht leichter");
                    helper.assertFalse(shy.hasEffect(MobEffects.SPEED), "Wer aufhört, bekommt nichts");
                    helper.assertTrue(Fairs.phase(fair).equals("REST"), "Der Kreis löst sich nicht auf: " + Fairs.phase(fair));
                    over(square, player, shy);
                    helper.succeed();
                });
            });
        });
    }

    private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
        return player.getInventory().countItem(item);
    }

    private static void games(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = guest(helper, "Festkönig");
        FestivalEntity square = square(helper);
        ModGameTests.await(helper, () -> Fairs.at(level, square.position()) != null && Fairs.games(Fairs.at(level, square.position())).size() == 4, 100, () -> "Nicht alle Spiele finden Platz", () -> {
            Fair fair = Fairs.at(level, square.position());
            // der Lukas: knapp daneben, dann die Glocke
            Fairs.strike(level, fair, player, 0.80f);
            helper.runAfterDelay(40, () -> {
                helper.assertTrue(count(player, Fairground.GINGERBREAD_HEART.get()) == 0, "Ein Preis ohne Glocke");
                int purse = Coins.total(player);
                Fairs.strike(level, fair, player, 0.99f);
                helper.runAfterDelay(40, () -> {
                    helper.assertTrue(count(player, Fairground.GINGERBREAD_HEART.get()) == 1, "Kein Lebkuchenherz für die Glocke");
                    helper.assertTrue(Coins.total(player) > purse, "Keine Münzen für die Glocke");
                    Fairs.strike(level, fair, player, 0.99f);
                    helper.runAfterDelay(40, () -> {
                        helper.assertTrue(count(player, Fairground.GINGERBREAD_HEART.get()) == 1, "Am selben Tag gibt es zweimal denselben Preis");
                        horseshoes(helper, level, fair, square, player);
                    });
                });
            });
        });
    }

    private static void horseshoes(GameTestHelper helper, ServerLevel level, Fair fair, FestivalEntity square, ServerPlayer player) {
        Vec3 rack = Fairs.prop(fair, FairProp.HORSESHOES).position();
        Vec3 ahead = Fairs.prop(fair, FairProp.HORSESHOES).front();
        Vec3 line = rack.add(ahead.z, 0.0, -ahead.x).subtract(ahead.scale(-0.1));
        float yaw = (float) Math.toDegrees(Math.atan2(ahead.x, -ahead.z));
        player.snapTo(line.x, line.y, line.z, yaw, 9.0f);
        Fairs.play(player, fair, FairProp.HORSESHOES);
        helper.assertTrue(count(player, Fairground.HORSESHOE.get()) == 3, "Drei Hufeisen sollte er bekommen, er hat " + count(player, Fairground.HORSESHOE.get()));
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(Fairground.HORSESHOE.get())) {
                stack.releaseUsing(level, player, 72000 - 15);
                break;
            }
        }
        helper.assertTrue(count(player, Fairground.HORSESHOE.get()) == 2, "Ein Wurf kostet ein Hufeisen, er hat noch " + count(player, Fairground.HORSESHOE.get()));
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(level.getEntities(Fairground.THROWN_HORSESHOE.get(), helper.getBounds().inflate(8.0), shoe -> shoe.lies()).size() == 1, "Das Hufeisen liegt nirgends");
            // die beiden anderen legt er genau an den Pflock
            Fairs.land(level, player, 3);
            Fairs.land(level, player, 3);
            helper.assertTrue(count(player, Fairground.HORSESHOE.get()) == 3, "Nach zwei Treffern am Pflock gehören ihm drei Hufeisen, er hat " + count(player, Fairground.HORSESHOE.get()));
            pies(helper, level, fair, square, player);
        });
    }

    /** Ein echter Spieler steht neben dem Spiel, das er anklickt. */
    private static void beside(Fair fair, FairProp kind, ServerPlayer player) {
        var prop = Fairs.prop(fair, kind);
        if (prop != null) {
            Vec3 at = prop.position().add(prop.front().scale(1.6));
            player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        }
    }

    private static void pies(GameTestHelper helper, ServerLevel level, Fair fair, FestivalEntity square, ServerPlayer player) {
        beside(fair, FairProp.PIES, player);
        Fairs.play(player, fair, FairProp.PIES);
        Fairs.play(player, fair, FairProp.PIES);
        int hearts = count(player, Fairground.GINGERBREAD_HEART.get());
        ModGameTests.await(helper, () -> Revel.of(player).is(Revel.Kind.PIES), 20, () -> "Er sitzt nicht am Tisch", () -> {
            int[] clicks = {0};
            ModGameTests.await(helper, () -> {
                if (clicks[0]++ % 3 == 0) {
                    Fairs.play(player, fair, FairProp.PIES);
                }
                return Revel.of(player).is(Revel.Kind.NONE);
            }, 260, () -> "Das Wettessen endet nicht: " + Fairs.state(fair, FairProp.PIES), () -> {
                helper.assertTrue(count(player, Fairground.GINGERBREAD_HEART.get()) == hearts + 1, "Wer am schnellsten isst, gewinnt: " + clicks[0] + " Ticks");
                sacks(helper, level, fair, square, player);
            });
        });
    }

    private static void sacks(GameTestHelper helper, ServerLevel level, Fair fair, FestivalEntity square, ServerPlayer player) {
        beside(fair, FairProp.SACKS, player);
        Fairs.play(player, fair, FairProp.SACKS);
        Fairs.play(player, fair, FairProp.SACKS);
        ModGameTests.await(helper, () -> Revel.of(player).is(Revel.Kind.SACK), 20, () -> "Er steckt nicht im Sack", () -> {
            Revel revel = Revel.of(player);
            helper.assertTrue(player.position().distanceTo(revel.center()) < 0.3, "Er steht nicht an der Startlinie");
            helper.runAfterDelay(70, () -> {
                Vec3 goal = revel.center().add(revel.ahead().scale(revel.radius() + 0.1));
                player.snapTo(goal.x, goal.y, goal.z, 0.0f, 0.0f);
                ModGameTests.await(helper, () -> Revel.of(player).is(Revel.Kind.NONE), 10, () -> "Im Ziel steckt er noch im Sack", () -> {
                    helper.assertTrue(count(player, Fairground.FLOWER_WREATH.get()) == 1, "Kein Blumenkranz für den Ersten");
                    over(square, player);
                    helper.succeed();
                });
            });
        });
    }
}
