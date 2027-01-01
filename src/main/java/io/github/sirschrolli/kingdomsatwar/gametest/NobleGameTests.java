package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.army.Recruitment;
import io.github.sirschrolli.kingdomsatwar.block.SeatBlock;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.court.CourtierEntity;
import io.github.sirschrolli.kingdomsatwar.court.Heralds;
import io.github.sirschrolli.kingdomsatwar.court.Nobles;
import io.github.sirschrolli.kingdomsatwar.court.Plots;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Adel und Verrat (seit 2.0): Ein Haus schwört Treue und bringt Truppen, seine Forderungen ändern die Treue, und der Verräter lässt sich aus den Hinweisen eindeutig erschließen. */
final class NobleGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OATH = test("noble_oath", NobleGameTests::oath);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLOT = test("noble_plot", NobleGameTests::plot);

    private NobleGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, OATH, "noble_oath", 2600);
        TownGameTests.own(event, PLOT, "noble_plot", 1200);
    }

    private static Town town(GameTestHelper helper, ServerPlayer lord, int residents) {
        Town town = TownGameTests.found(helper, lord, new BlockPos(30, TownGameTests.ground(helper), 30));
        for (int i = 0; i < residents; i++) {
            TownManager.spawnCitizen(helper.getLevel(), town, i % 2 == 0 ? Profession.FARMER : Profession.BUILDER,
                    helper.absoluteVec(new Vec3(12.5 + (i % 6) * 4, TownGameTests.ground(helper), 36.5 + (i / 6) * 3)), null, null);
        }
        return town;
    }

    private static void enthrone(GameTestHelper helper, ServerPlayer lord) {
        ServerLevel level = helper.getLevel();
        BlockPos throne = helper.absolutePos(new BlockPos(24, TownGameTests.ground(helper), 10));
        level.setBlockAndUpdate(throne, ModBlocks.THRONE.get().defaultBlockState().setValue(SeatBlock.FACING, Direction.SOUTH));
        lord.stopRiding();
        SeatEntity.sit(level, throne, ModBlocks.THRONE.get().seatHeight(), Direction.SOUTH, lord);
        Court.onSit(lord, throne, Direction.SOUTH);
    }

    private static void over(MinecraftServer server, ServerPlayer lord, Town town) {
        for (SoldierEntity man : SoldierEntity.soldiersOf(lord, 64.0)) {
            man.discard();
        }
        Court.reset(server, lord.getUUID());
        Heralds.reset(server, lord.getUUID());
        Plots.reset(lord.getUUID());
        Nobles.reset(server, lord.getUUID());
        TownManager.disband(server, town);
        Fix11WesenGameTests.leave(lord);
    }

    private static void oath(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ServerPlayer lord = Fix11WesenGameTests.player(helper, "Lehnsherr", helper.absoluteVec(new Vec3(24.5, TownGameTests.ground(helper), 13.5)), 0.0f);
        Town town = town(helper, lord, 9);
        Nobles.reset(server, lord.getUUID());
        Court.reset(server, lord.getUUID());
        Coins.give(lord, 200);
        int before = Recruitment.armySize(level, lord.getUUID());
        Court.renew(server, lord.getUUID(), "noble:noble_oath@falkenstein");
        enthrone(helper, lord);
        ModGameTests.await(helper, () -> Court.stage(lord.getUUID()).startsWith("ASKS"), 1100, () -> "Der Adlige kommt nicht: " + Court.stage(lord.getUUID()), () -> {
            int purse = Coins.total(lord);
            Court.answer(lord, Court.CHOOSE, 0);
            Nobles.House house = Nobles.house("falkenstein");
            helper.assertTrue(Coins.total(lord) == purse - house.price(), "Der Eid kostet " + house.price() + ", bezahlt wurden " + (purse - Coins.total(lord)));
            helper.assertTrue(Nobles.loyalty(server, lord.getUUID(), "falkenstein") == 60, "Ein neues Haus ist zu 60 treu, nicht zu " + Nobles.loyalty(server, lord.getUUID(), "falkenstein"));
            helper.assertTrue(Nobles.men(server, lord.getUUID()) == house.men().size(), house.men().size() + " Soldaten sollten kommen, es sind " + Nobles.men(server, lord.getUUID()));
            helper.assertTrue(Recruitment.armySize(level, lord.getUUID()) == before, "Die Leute des Hauses zählen gegen die Grenze des Heers");
            Nobles.swear(lord, "goldbach", null);
            Court.answer(lord, Court.NEXT, 0);
            // das andere Haus beleidigen
            Court.reset(server, lord.getUUID());
            Court.renew(server, lord.getUUID(), "noble:noble_crest@falkenstein@goldbach");
            enthrone(helper, lord);
            ModGameTests.await(helper, () -> Court.stage(lord.getUUID()).startsWith("ASKS"), 1100, () -> "Die Forderung wird nicht gestellt: " + Court.stage(lord.getUUID()), () -> {
                Court.answer(lord, Court.CHOOSE, 0);
                helper.assertTrue(Nobles.loyalty(server, lord.getUUID(), "falkenstein") == 72 && Nobles.loyalty(server, lord.getUUID(), "goldbach") == 48,
                        "Partei ergriffen, aber die Treue ist " + Nobles.loyalty(server, lord.getUUID(), "falkenstein") + " und " + Nobles.loyalty(server, lord.getUUID(), "goldbach"));
                over(server, lord, town);
                helper.succeed();
            });
        });
    }

    private static void plot(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        ServerPlayer lord = Fix11WesenGameTests.player(helper, "Zielscheibe", helper.absoluteVec(new Vec3(24.5, TownGameTests.ground(helper), 13.5)), 0.0f);
        Town town = town(helper, lord, 9);
        Nobles.reset(server, lord.getUUID());
        // fünfzigmal: immer drei verschiedene Leute, und die drei Hinweise passen zusammen auf genau einen
        for (int round = 0; round < 50; round++) {
            Nobles.reset(server, lord.getUUID());
            Nobles.swear(lord, "nebelhain", null);
            Nobles.loyalty(server, lord.getUUID(), "nebelhain", round % 2 == 0 ? 20 : 80);
            helper.assertTrue(Plots.force(lord), "Die Verschwörung beginnt nicht");
            List<Plots.Suspect> three = Plots.suspects(server, lord.getUUID());
            int traitor = Plots.traitor(server, lord.getUUID());
            helper.assertTrue(three.size() == 3 && traitor >= 0, "Es sind " + three.size() + " Verdächtige");
            Plots.Suspect who = three.get(traitor);
            int hits = 0;
            int[] alone = new int[3];
            Set<String> names = new HashSet<>();
            for (Plots.Suspect one : three) {
                names.add(one.office() + one.house());
                hits += one.hand() == who.hand() && one.scent() == who.scent() && one.wax() == who.wax() ? 1 : 0;
                alone[0] += one.hand() == who.hand() ? 1 : 0;
                alone[1] += one.scent() == who.scent() ? 1 : 0;
                alone[2] += one.wax() == who.wax() ? 1 : 0;
            }
            helper.assertTrue(names.size() == 3, "Zwei Verdächtige haben dasselbe Amt: " + names);
            helper.assertTrue(hits == 1, "Die Hinweise passen auf " + hits + " Leute");
            helper.assertTrue(alone[0] > 1 && alone[1] > 1 && alone[2] > 1, "Ein Hinweis allein verrät ihn schon");
            helper.assertTrue(round % 2 != 0 || who.house().equals("nebelhain"), "Das unzufriedene Haus steckt nicht dahinter");
        }
        int traitor = Plots.traitor(server, lord.getUUID());
        Plots.accuse(lord, traitor);
        helper.assertTrue(Plots.traitor(server, lord.getUUID()) == traitor, "Angeklagt wird nur auf dem Thron");
        // das Treffen belauschen
        helper.assertTrue(Plots.forceWhisper(lord), "Niemand trifft sich");
        CourtierEntity one = Plots.whisperers(lord.getUUID()).getFirst();
        Vec3 near = one.position().add(0.0, 0.0, one.getZ() > lord.getZ() ? -6.0 : 6.0);
        lord.teleportTo(level, near.x, near.y, near.z, Set.of(), 0.0f, 0.0f, true);
        ModGameTests.await(helper, () -> Plots.clues(server, lord.getUUID()) == 5, 400, () -> "Er hört nichts: Hinweise " + Plots.clues(server, lord.getUUID()), () -> {
            lord.teleportTo(level, helper.absoluteVec(new Vec3(24.5, 0, 0)).x, helper.absolutePos(new BlockPos(0, TownGameTests.ground(helper), 0)).getY(), helper.absoluteVec(new Vec3(0, 0, 13.5)).z, Set.of(), 0.0f, 0.0f, true);
            enthrone(helper, lord);
            int purse = Coins.total(lord);
            Plots.accuse(lord, traitor);
            helper.assertTrue(Plots.traitor(server, lord.getUUID()) < 0, "Der Verräter ist gefunden, aber es geht weiter");
            helper.assertTrue(Coins.total(lord) > purse, "In der Truhe des Verräters war nichts");
            over(server, lord, town);
            helper.succeed();
        });
    }
}
