package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.rules.DeathCounter;
import io.github.sirschrolli.kingdomsatwar.rules.SleepRule;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Wünsche aus dem Test der 1.0 Beta 11: der Todeszähler (jeder Tod zählt, die Zahl steht in der Spielerliste, ein verhinderter
 * Tod zählt nicht) und das Schlafen im Mehrspieler (die Hälfte der Spieler reicht; einmal je Welt gesetzt, danach umstellbar).
 */
final class DeathSleepGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DEATH_COUNTER =
            ModGameTests.TEST_FUNCTIONS.register("death_counter", () -> DeathSleepGameTests::deathCounter);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SLEEP_RULE =
            ModGameTests.TEST_FUNCTIONS.register("sleep_rule", () -> DeathSleepGameTests::sleepRule);

    private DeathSleepGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(DEATH_COUNTER, SLEEP_RULE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static String tab(ServerPlayer player) {
        Component tab = player.getTabListDisplayName();
        return tab == null ? "" : tab.getString();
    }

    /**
     * Ein neuer Spieler hat „☠ 0“ hinter dem Namen; nach einem Tod zählt die Statistik einen, und die Spielerliste zeigt „☠ 1“. Ein
     * Totem verhindert den Tod – das zählt nicht. Die Meldung im Chat nennt Name und Zahl.
     */
    private static void deathCounter(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = MageGameTests.survivalPlayer(helper, "test-death-count", new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        var at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.0, 2.5));
        player.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), 0.0f, 0.0f, true);
        try {
            helper.assertValueEqual(DeathCounter.deaths(player), 0, "Tode eines neuen Spielers");
            helper.assertTrue(tab(player).endsWith("☠ 0") && tab(player).contains("test-death-count"), "Spielerliste: " + tab(player));
            String message = DeathCounter.message(player, 7).getString();
            helper.assertTrue(message.contains("test-death-count") && message.contains("7") && message.startsWith("☠"), "Meldung: " + message);
        } catch (RuntimeException e) {
            leave(player);
            throw e;
        }
        helper.runAfterDelay(5, () -> {
            try {
                // erst wenn der Schutz nach dem Betreten (drei Sekunden) vorbei ist, trifft ihn etwas – die Verbindung des
                // Testspielers tickt ihn nicht, also hier
                player.connection.markClientLoaded();
                player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                for (int i = 0; i < 65; i++) {
                    player.doTick();
                }
                // mit Totem: überlebt, zählt nicht
                player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
                boolean hurt = player.hurtServer(level, level.damageSources().generic(), 1000.0f);
                helper.assertTrue(player.isAlive() && player.getOffhandItem().isEmpty(), "Das Totem hat nicht gerettet (getroffen " + hurt
                        + ", lebt " + player.isAlive() + ", Nebenhand " + player.getOffhandItem() + ", unverwundbar "
                        + player.isInvulnerableTo(level, level.damageSources().generic()) + ")");
                helper.assertValueEqual(DeathCounter.deaths(player), 0, "Ein verhinderter Tod zählt");
                // ohne Totem (und durch alles hindurch): tot, die Statistik zählt einen
                player.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
                helper.assertTrue(!player.isAlive(), "Der Spieler lebt noch");
                helper.assertValueEqual(DeathCounter.deaths(player), 1, "Tode nach einem Tod");
            } catch (RuntimeException e) {
                leave(player);
                throw e;
            }
        });
        // die Spielerliste wird gleich danach neu gebildet
        helper.runAfterDelay(10, () -> {
            String shown = tab(player);
            leave(player);
            helper.assertTrue(shown.endsWith("☠ 1"), "Spielerliste nach dem Tod: " + shown);
            helper.succeed();
        });
    }

    /**
     * Schlafen: Auf dem Server steht der Anteil auf 50 % (beim Start gesetzt und gemerkt); stellt jemand ihn um, bleibt es dabei.
     * Von vier Spielern reichen zwei, von drei auch zwei, einer allein muss schlafen.
     */
    private static void sleepRule(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        helper.assertTrue(server.overworld().getData(ModAttachments.SLEEP_RULE_SET), "Die Welt hat sich den Schlaf-Anteil nicht gemerkt");
        helper.assertValueEqual(server.getGameRules().get(GameRules.PLAYERS_SLEEPING_PERCENTAGE), SleepRule.PERCENT, "Schlaf-Anteil");
        // umgestellt bleibt umgestellt
        server.getGameRules().set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, 80, server);
        SleepRule.settle(server);
        int after = server.getGameRules().get(GameRules.PLAYERS_SLEEPING_PERCENTAGE);
        server.getGameRules().set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, SleepRule.PERCENT, server);
        helper.assertValueEqual(after, 80, "Der umgestellte Anteil springt zurück");
        // wie viele schlafen müssen: zwei von vier, zwei von drei, einer von einem
        List<ServerPlayer> players = new ArrayList<>();
        try {
            for (int i = 0; i < 4; i++) {
                players.add(MageGameTests.survivalPlayer(helper, "test-sleeper-" + i, new io.netty.channel.embedded.EmbeddedChannel[1], 0));
            }
            for (int n : new int[] {4, 3, 1}) {
                SleepStatus status = new SleepStatus();
                status.update(players.subList(0, n));
                int expected = n == 1 ? 1 : 2;
                helper.assertValueEqual(status.sleepersNeeded(SleepRule.PERCENT), expected, "Schlafende nötig bei " + n + " Spielern");
            }
        } finally {
            players.forEach(DeathSleepGameTests::leave);
        }
        helper.succeed();
    }
}
