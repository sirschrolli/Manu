package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.group.Groups;
import io.github.sirschrolli.kingdomsatwar.group.Lobby;
import io.github.sirschrolli.kingdomsatwar.group.Lobby.Ask;
import io.github.sirschrolli.kingdomsatwar.group.Lobby.Memory;
import io.github.sirschrolli.kingdomsatwar.network.LobbyActionPayload;
import io.github.sirschrolli.kingdomsatwar.network.LobbyActionPayload.Action;
import io.github.sirschrolli.kingdomsatwar.network.LobbyPayload;
import io.github.sirschrolli.kingdomsatwar.network.LobbyPayload.Phase;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Allein oder gemeinsam (seit 1.0 Beta 17): die Frage beim Betreten, der Schutz beim Warten, Bereit und Start, die Gruppe, das Intro für alle,
 * ein Gastgeber, der geht, wer später kommt, was sich die Welt merkt, und Welten aus der Zeit davor. Jeder Test läuft in einem einzigen Tick
 * ab – den Warteraum gibt es nur einmal je Server, und die anderen Tests nebenan sollen nichts davon merken.
 */
final class LobbyGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();

    static {
        test("lobby_question", LobbyGameTests::question);
        test("lobby_shelter", LobbyGameTests::shelter);
        test("lobby_start", LobbyGameTests::start);
        test("lobby_host_leaves", LobbyGameTests::hostLeaves);
        test("lobby_operator", LobbyGameTests::operator);
        test("lobby_late", LobbyGameTests::late);
        test("lobby_groups", LobbyGameTests::groups);
        test("lobby_clock", LobbyGameTests::clock);
        test("lobby_old_world", LobbyGameTests::oldWorld);
    }

    private LobbyGameTests() {}

    private static void test(String name, Consumer<GameTestHelper> function) {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register(name, () -> function));
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.getKey(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Spieler betritt die Welt (dabei wird er gefragt oder landet im Warteraum). */
    private static ServerPlayer arrive(GameTestHelper helper, String name) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.getAbilities().invulnerable = false;
        Vec3 at = helper.absoluteVec(new Vec3(4.5, 1.0, 4.5));
        player.teleportTo(helper.getLevel(), at.x, at.y, at.z, java.util.Set.of(), 0.0f, 0.0f, true);
        return player;
    }

    private static void act(ServerPlayer player, Action action, boolean on) {
        Lobby.act(player, new LobbyActionPayload(action, on));
    }

    private static Phase phase(ServerPlayer player) {
        return Lobby.view(player).phase();
    }

    private static MinecraftServer server(GameTestHelper helper) {
        return helper.getLevel().getServer();
    }

    private static void remove(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            if (player != null && server(helper).getPlayerList().getPlayer(player.getUUID()) == player) {
                Groups.leave(player);
                server(helper).getPlayerList().remove(player);
            }
        }
    }

    /** Drei, zwei, eins: so viele Ticks, wie der Countdown braucht, und den, in dem es losgeht. */
    private static void countDown(GameTestHelper helper) {
        for (int i = 0; i <= Lobby.COUNTDOWN; i++) {
            helper.assertTrue(Lobby.isOpen(), "Es ging schon nach " + i + " Ticks los");
            Lobby.tick(server(helper));
        }
        helper.assertFalse(Lobby.isOpen(), "Nach drei Sekunden geht es nicht los");
    }

    // =====================================================================================
    // Die Tests
    // =====================================================================================

    /** Die Frage kommt, das Intro wartet auf die Antwort; „merken“ erspart sie beim nächsten Mal, und im Gruppenfenster lässt es sich ändern. */
    private static void question(GameTestHelper helper) {
        Lobby.trial(Ask.WORLD, () -> {
            ServerPlayer a = arrive(helper, "start-a");
            ServerPlayer b = null;
            ServerPlayer c = null;
            try {
                helper.assertValueEqual(phase(a), Phase.ASK_WORLD, "Frage beim Betreten");
                helper.assertTrue(Lobby.waits(a) && Lobby.safe(a), "Er wartet nicht");
                helper.assertFalse(a.getData(ModAttachments.INTRO_SEEN), "Das Intro kam schon vor der Antwort");
                act(a, Action.ALONE, true);
                helper.assertValueEqual(phase(a), Phase.NONE, "Nach der Antwort");
                helper.assertFalse(Lobby.waits(a) || Lobby.safe(a), "Nach der Antwort ist er noch geschützt");
                helper.assertTrue(a.getData(ModAttachments.INTRO_SEEN), "Nach der Antwort kam kein Intro");
                helper.assertValueEqual(Lobby.memory(server(helper)).choice(), Lobby.ALONE, "Gemerkt");
                remove(helper, a);

                b = arrive(helper, "start-b");
                helper.assertValueEqual(phase(b), Phase.NONE, "Trotz „merken“ noch einmal gefragt");
                helper.assertTrue(b.getData(ModAttachments.INTRO_SEEN), "Ohne Frage kommt kein Intro");
                helper.assertValueEqual(Lobby.view(b).remembered(), Lobby.ALONE, "Das Gruppenfenster zeigt es nicht");
                act(b, Action.REMEMBER_TOGETHER, false);
                remove(helper, b);

                c = arrive(helper, "start-c");
                helper.assertValueEqual(phase(c), Phase.ROOM, "„Immer gemeinsam“ öffnet den Warteraum nicht");
                act(c, Action.REMEMBER_NOTHING, false);
                act(c, Action.ALONE, false);
                helper.assertFalse(Lobby.isOpen(), "„Doch allein“ schließt den Warteraum nicht");
                remove(helper, c);

                a = arrive(helper, "start-d");
                helper.assertValueEqual(phase(a), Phase.ASK_WORLD, "Wieder auf „fragen“ gestellt, fragt es nicht");
            } finally {
                act(a, Action.REMEMBER_NOTHING, false);
                remove(helper, a, b, c);
            }
        });
        helper.succeed();
    }

    /** Wer wartet, wird nicht verletzt, nicht hungrig und von niemandem angegriffen – danach schon wieder. */
    private static void shelter(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Lobby.trial(Ask.WORLD, () -> {
            ServerPlayer a = arrive(helper, "schutz-a");
            Mob zombie = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(3, 1, 7));
            try {
                act(a, Action.TOGETHER, false);
                helper.assertValueEqual(phase(a), Phase.ROOM, "Im Warteraum");
                float health = a.getHealth();
                a.hurtServer(level, level.damageSources().mobAttack(zombie), 5.0f);
                a.hurtServer(level, level.damageSources().fall(), 5.0f);
                a.hurtServer(level, level.damageSources().drown(), 5.0f);
                helper.assertTrue(a.getHealth() == health, "Im Warteraum verletzt: " + a.getHealth());
                zombie.setTarget(a);
                helper.assertTrue(zombie.getTarget() == null, "Ein Zombie greift ihn an");
                int food = a.getFoodData().getFoodLevel();
                float full = a.getFoodData().getSaturationLevel();
                a.getFoodData().setSaturation(0.0f);
                a.getFoodData().setFoodLevel(3);
                a.setAirSupply(5);
                Lobby.tick(server(helper));
                helper.assertValueEqual(a.getAirSupply(), a.getMaxAirSupply(), "Luft");
                act(a, Action.ALONE, false);
                helper.assertTrue(a.getFoodData().getFoodLevel() == food && a.getFoodData().getSaturationLevel() == full,
                        "Er ist hungriger als vorher: " + a.getFoodData().getFoodLevel() + "/" + a.getFoodData().getSaturationLevel());

                a.damageCooldownTime = 0;
                a.hurtServer(level, level.damageSources().mobAttack(zombie), 5.0f);
                helper.assertTrue(a.getHealth() < health, "Danach verletzt ihn nichts – der Test prüft nichts");
                zombie.setTarget(a);
                helper.assertTrue(zombie.getTarget() == a, "Danach greift ihn niemand an – der Test prüft nichts");
            } finally {
                zombie.discard();
                remove(helper, a);
            }
        });
        helper.succeed();
    }

    /** Drei am Feuer: bereit, der Gastgeber startet, herunterzählen – alle in einer Gruppe, alle sehen das Intro, und wer es überspringt, spielt. */
    private static void start(GameTestHelper helper) {
        Lobby.trial(Ask.WORLD, () -> {
            ServerPlayer a = arrive(helper, "feuer-a");
            act(a, Action.TOGETHER, false);
            ServerPlayer b = arrive(helper, "feuer-b");
            ServerPlayer c = arrive(helper, "feuer-c");
            try {
                for (ServerPlayer player : List.of(a, b, c)) {
                    LobbyPayload view = Lobby.view(player);
                    helper.assertTrue(view.phase() == Phase.ROOM && view.players().size() == 3 && view.host().equals(a.getUUID()),
                            player.getGameProfile().name() + " sieht nicht alle drei: " + view);
                    helper.assertTrue(view.intro(), "Niemand kennt das Intro, und es ist nicht vorgewählt");
                }
                helper.assertTrue(Lobby.view(b).players().getFirst().ready(), "Der Gastgeber gilt nicht als bereit");
                helper.assertFalse(Lobby.view(b).players().get(1).ready(), "b ist schon bereit");
                act(b, Action.READY, true);
                helper.assertTrue(Lobby.view(c).players().get(1).ready(), "c sieht nicht, dass b bereit ist");
                act(b, Action.INTRO, false);
                helper.assertTrue(Lobby.view(a).intro(), "Ein Gast stellt das Intro ab");
                act(b, Action.START, true);
                Lobby.tick(server(helper));
                helper.assertValueEqual(Lobby.view(a).countdown(), -1, "Ein Gast startet");
                act(a, Action.ALONE, false);
                helper.assertTrue(Lobby.isOpen(), "Der Gastgeber schließt den Raum, obwohl Freunde da sind");
                // c ist nicht bereit – der Gastgeber darf trotzdem
                act(a, Action.START, true);
                countDown(helper);
                for (ServerPlayer player : List.of(a, b, c)) {
                    helper.assertValueEqual(phase(player), Phase.NONE, "Nach dem Start");
                    helper.assertTrue(player.getData(ModAttachments.INTRO_SEEN) && !Lobby.waits(player) && Lobby.safe(player),
                            player.getGameProfile().name() + " sieht das Intro nicht");
                }
                Groups.Party party = Groups.partyOf(a);
                helper.assertTrue(party != null && party.members().size() == 3 && party.leader().equals(a.getUUID()), "Die Gruppe stimmt nicht: " + party);
                act(b, Action.WATCHED, false);
                helper.assertTrue(!Lobby.safe(b) && Lobby.safe(c), "Wer überspringt, ist noch geschützt – oder die anderen nicht mehr");
            } finally {
                remove(helper, a, b, c);
            }
        });
        helper.succeed();
    }

    /** Ein eigener Server: Der Erste landet ohne Frage im Warteraum, wer dazukommt, auch; geht der Gastgeber, übernimmt der Nächste. */
    private static void hostLeaves(GameTestHelper helper) {
        Lobby.trial(Ask.SERVER, () -> {
            ServerPlayer a = arrive(helper, "server-a");
            ServerPlayer b = null;
            ServerPlayer c = null;
            try {
                helper.assertTrue(phase(a) == Phase.ROOM && Lobby.waits(a) && Lobby.view(a).host().equals(a.getUUID()),
                        "Der Erste öffnet den Warteraum nicht: " + phase(a));
                b = arrive(helper, "server-b");
                c = arrive(helper, "server-c");
                helper.assertTrue(phase(a) == Phase.ROOM && phase(b) == Phase.ROOM && Lobby.view(b).host().equals(a.getUUID()),
                        "Der Zweite wartet nicht beim Ersten");
                act(a, Action.START, true);
                Lobby.tick(server(helper));
                remove(helper, a);
                LobbyPayload view = Lobby.view(c);
                helper.assertTrue(view.players().size() == 2 && view.host().equals(b.getUUID()) && view.players().getFirst().ready(),
                        "b übernimmt nicht: " + view);
                helper.assertTrue(view.countdown() > 0, "Der Countdown brach ab");
                act(b, Action.INTRO, false);
                for (int i = 0; i < Lobby.COUNTDOWN && Lobby.isOpen(); i++) {
                    Lobby.tick(server(helper));
                }
                helper.assertFalse(Lobby.isOpen(), "Es geht nicht los");
                helper.assertFalse(Lobby.safe(b) || Lobby.safe(c), "Ohne Intro sind sie noch geschützt");
                helper.assertTrue(Groups.partyOf(c) != null && Groups.partyOf(c).leader().equals(b.getUUID()), "b führt die Gruppe nicht an");
            } finally {
                remove(helper, a, b, c);
            }
            // hier darf auch ein Gast schon loslegen, wenn ihm das Warten zu lang wird; geht der Letzte, ist auch der Raum zu
            ServerPlayer d = arrive(helper, "server-d");
            ServerPlayer e = arrive(helper, "server-e");
            act(e, Action.ALONE, false);
            helper.assertTrue(Lobby.isOpen() && phase(d) == Phase.ROOM && phase(e) == Phase.NONE && !Lobby.waits(e), "e kommt nicht aus dem Warteraum");
            helper.assertTrue(e.getData(ModAttachments.INTRO_SEEN), "e bekommt kein Intro");
            remove(helper, d);
            helper.assertFalse(Lobby.isOpen(), "Der leere Raum bleibt offen");
            remove(helper, e);
        });
        helper.succeed();
    }

    /** Wer den eigenen Server verwaltet, führt auch den Warteraum, wenn andere vor ihm da waren – aber kein Verwalter verdrängt den anderen. */
    private static void operator(GameTestHelper helper) {
        ServerPlayer[] players = new ServerPlayer[5];
        Lobby.trial(Ask.SERVER, () -> {
            try {
                players[0] = arrive(helper, "betreiber-a");
                players[1] = arrive(helper, "betreiber-b");
                helper.assertTrue(Lobby.view(players[1]).host().equals(players[0].getUUID()), "Der Erste führt den Raum nicht");
                server(helper).getPlayerList().op(players[1].nameAndId());
                players[2] = arrive(helper, "betreiber-c");
                LobbyPayload view = Lobby.view(players[2]);
                helper.assertTrue(view.host().equals(players[1].getUUID()), "Der Betreiber führt den Warteraum nicht: " + view);
                helper.assertTrue(view.players().get(1).ready() && !view.players().get(0).ready() && !view.players().get(2).ready(),
                        "Bereit ist nur, wer führt: " + view);
                server(helper).getPlayerList().op(players[2].nameAndId());
                players[3] = arrive(helper, "betreiber-d");
                helper.assertTrue(Lobby.view(players[3]).host().equals(players[1].getUUID()), "Der zweite Verwalter verdrängt den ersten");
                remove(helper, players[1]);
                helper.assertTrue(Lobby.view(players[3]).host().equals(players[2].getUUID()), "Nach dem Betreiber übernimmt nicht der andere Verwalter");
                // läuft der Countdown schon, bleibt es, wie es ist
                act(players[2], Action.START, true);
                server(helper).getPlayerList().deop(players[2].nameAndId());
                server(helper).getPlayerList().op(players[0].nameAndId());
                players[4] = arrive(helper, "betreiber-e");
                helper.assertTrue(Lobby.view(players[0]).host().equals(players[2].getUUID()), "Im Countdown wechselt der Gastgeber");
            } finally {
                for (ServerPlayer player : players) {
                    if (player != null) {
                        server(helper).getPlayerList().deop(player.nameAndId());
                    }
                }
                remove(helper, players);
            }
        });
        helper.succeed();
    }

    /** Wer erst kommt, wenn kein Warteraum mehr offen ist, spielt gleich mit – mit Intro, ohne Gruppe. */
    private static void late(GameTestHelper helper) {
        ServerPlayer[] players = new ServerPlayer[3];
        try {
            Lobby.trial(Ask.WORLD, () -> {
                players[0] = arrive(helper, "spaeter-a");
                act(players[0], Action.TOGETHER, false);
                players[1] = arrive(helper, "spaeter-b");
                act(players[0], Action.START, true);
                countDown(helper);
            });
            Lobby.trial(Ask.NOBODY, () -> {
                players[2] = arrive(helper, "spaeter-c");
                helper.assertTrue(phase(players[2]) == Phase.NONE && !Lobby.waits(players[2]), "Er wartet noch");
                helper.assertTrue(players[2].getData(ModAttachments.INTRO_SEEN), "Er bekommt kein Intro");
                helper.assertTrue(Groups.partyOf(players[2]) == null, "Er ist ungefragt in einer Gruppe");
                helper.assertTrue(Groups.together(players[0], players[1]), "Die anderen sind keine Gruppe");
            });
        } finally {
            remove(helper, players);
        }
        helper.succeed();
    }

    /** Wer schon zu einer anderen Gruppe gehört, bleibt dort; der Gastgeber nimmt nur die Übrigen mit – höchstens acht zusammen. */
    private static void groups(GameTestHelper helper) {
        List<ServerPlayer> all = new ArrayList<>();
        try {
            Lobby.trial(Ask.NOBODY, () -> {
                for (int i = 0; i < 11; i++) {
                    all.add(arrive(helper, "gruppen-" + (char) ('a' + i)));
                }
            });
            ServerPlayer host = all.getFirst();
            helper.assertTrue(Groups.invite(all.get(1), all.get(2)).success() && Groups.accept(all.get(2), all.get(1).getUUID()).success(),
                    "Die andere Gruppe entsteht nicht");
            helper.assertValueEqual(Groups.gather(host, all), 7, "Dazugekommen");
            helper.assertTrue(Groups.partyOf(host).members().size() == Groups.MAX && Groups.partyOf(host).leader().equals(host.getUUID()), "Volle Gruppe");
            helper.assertTrue(Groups.partyOf(all.get(2)).leader().equals(all.get(1).getUUID()), "Er hat seine Gruppe verloren");
            helper.assertTrue(Groups.partyOf(all.get(10)) == null, "Mehr als acht in einer Gruppe");
            helper.assertValueEqual(Groups.gather(host, all), 0, "Noch einmal");
        } finally {
            remove(helper, all.toArray(new ServerPlayer[0]));
        }
        helper.succeed();
    }

    /** Solange gewartet wird, steht die Uhr der Welt; beim Start läuft sie von demselben Stand an weiter. */
    private static void clock(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        var overworld = server.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow();
        ServerClockManager clocks = server.clockManager();
        boolean paused = clocks.getInstance(overworld).isPaused();
        long before = clocks.getInstance(overworld).totalTicks();
        clocks.setPaused(overworld, false);
        Lobby.trial(Ask.WORLD, () -> {
            ServerPlayer a = arrive(helper, "uhr-a");
            try {
                act(a, Action.TOGETHER, false);
                Lobby.tick(server);
                helper.assertTrue(clocks.getInstance(overworld).isPaused(), "Die Uhr läuft weiter");
                helper.assertTrue(Lobby.memory(server).held(), "Die Welt weiß nicht, dass wir sie angehalten haben");
                clocks.addTicks(overworld, 5000);
                act(a, Action.START, true);
                countDown(helper);
                helper.assertFalse(clocks.getInstance(overworld).isPaused(), "Die Uhr steht nach dem Start noch");
                helper.assertFalse(Lobby.memory(server).held(), "Der Vermerk bleibt stehen");
                helper.assertValueEqual(clocks.getInstance(overworld).totalTicks(), before, "Uhrzeit beim Start");
            } finally {
                remove(helper, a);
            }
        });
        clocks.setTotalTicks(overworld, before);
        clocks.setPaused(overworld, paused);
        helper.succeed();
    }

    /** Eine Welt aus älteren Versionen weiß von all dem nichts: Sie lädt, und wo schon jemand gespielt hat, fragt ein Server niemanden mehr. */
    private static void oldWorld(GameTestHelper helper) {
        Memory empty = Memory.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow();
        helper.assertValueEqual(empty, Memory.NONE, "Welt ohne Angaben");
        Memory memory = new Memory(Lobby.TOGETHER, Memory.BEGUN, true);
        helper.assertValueEqual(Memory.CODEC.parse(NbtOps.INSTANCE, Memory.CODEC.encodeStart(NbtOps.INSTANCE, memory).getOrThrow()).getOrThrow(), memory,
                "Speichern und laden");
        UUID self = UUID.randomUUID();
        try {
            Path folder = Files.createTempDirectory("kaw-lobby");
            Path mine = folder.resolve(self + ".dat");
            Path other = folder.resolve(UUID.randomUUID() + ".dat");
            try {
                helper.assertFalse(Lobby.playedBefore(folder.resolve("fehlt"), self), "Ohne Ordner hat schon jemand gespielt");
                helper.assertFalse(Lobby.playedBefore(folder, self), "Im leeren Ordner hat schon jemand gespielt");
                Files.createFile(mine);
                helper.assertFalse(Lobby.playedBefore(folder, self), "Der eigene Spielstand zählt als fremder");
                Files.createFile(other);
                helper.assertTrue(Lobby.playedBefore(folder, self), "Der Spielstand eines anderen fällt nicht auf");
            } finally {
                Files.deleteIfExists(mine);
                Files.deleteIfExists(other);
                Files.deleteIfExists(folder);
            }
        } catch (IOException e) {
            helper.fail("Testordner: " + e);
        }
        helper.succeed();
    }
}
