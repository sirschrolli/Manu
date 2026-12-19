package io.github.sirschrolli.kingdomsatwar.gametest;

import com.mojang.authlib.GameProfile;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBane;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonCollapse;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonLoot;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWatch;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Einsturz und Zusehen (seit 3.2.13): Die Uhr eines Dungeons mit Einsturz läuft, solange jemand (nicht im Kreativmodus) darin ist; ist
 * sie um, begräbt er alle darin, sein Schlund wird verschüttet, und niemand kommt mehr hinein. Die Sanduhr wirft hinaus – ohne die Beute
 * des Dungeons – und auch ihr Dungeon stürzt ein. Wer im Dungeon fällt, sieht nach dem Wiederbeleben den anderen zu – nur aus ihrer
 * Sicht –, wechselt zum Nächsten, und wenn niemand mehr drin ist, steht er wieder vor dem Schlund. Jeder Test hat seinen eigenen
 * Dungeon weit draußen (780 und mehr).
 */
final class DungeonCollapseGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COLLAPSE = test("dungeon_collapse", DungeonCollapseGameTests::collapse);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HOURGLASS = test("dungeon_collapse_hourglass",
            DungeonCollapseGameTests::hourglass);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONQUERED = test("dungeon_collapse_conquered",
            DungeonCollapseGameTests::conquered);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WATCH = test("dungeon_watch", DungeonCollapseGameTests::watch);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHRINE = test("dungeon_shrine", DungeonCollapseGameTests::shrine);

    private DungeonCollapseGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> function) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> function);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(COLLAPSE, HOURGLASS, CONQUERED, WATCH, SHRINE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 1200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Dungeon mit fester Nummer und festem Fluch hinter dem Schlund bei {@code gate}, seine oberste Ebene gebaut. */
    private static DungeonWorlds.Dungeon dungeon(ServerLevel level, int index, long seed, BlockPos gate, DungeonBane bane) {
        DungeonWorlds.standIn(Level.OVERWORLD);
        DungeonWorlds worlds = DungeonWorlds.of(level.getServer());
        DungeonWorlds.Dungeon dungeon = worlds.createAt(index, level.dimension(), gate, DungeonTheme.CRYPT, seed, bane);
        DungeonWorlds.build(level, dungeon, 0);
        worlds.save(level.getServer());
        return dungeon;
    }

    /** Ein Schlund wie an einer Dungeonstätte: drei breit, fünf hoch, mit Schwelle, Pfeilern und Sturz ({@code gate}: unten in der Mitte). */
    private static List<BlockPos> maw(ServerLevel level, BlockPos gate) {
        BlockState portal = Dungeons.DUNGEON_GATE.get().defaultBlockState().setValue(DungeonGateBlock.AXIS, Direction.Axis.X)
                .setValue(DungeonGateBlock.THEME, DungeonTheme.CRYPT);
        List<BlockPos> blocks = new ArrayList<>();
        for (int x = -2; x <= 2; x++) {
            level.setBlock(gate.offset(x, -1, 0), Blocks.STONE_BRICKS.defaultBlockState(), 3);
            level.setBlock(gate.offset(x, 5, 0), Blocks.STONE_BRICKS.defaultBlockState(), 3);
        }
        for (int y = 0; y <= 4; y++) {
            level.setBlock(gate.offset(-2, y, 0), Blocks.STONE_BRICKS.defaultBlockState(), 3);
            level.setBlock(gate.offset(2, y, 0), Blocks.STONE_BRICKS.defaultBlockState(), 3);
            for (int x = -1; x <= 1; x++) {
                level.setBlock(gate.offset(x, y, 0), portal, 3);
                blocks.add(gate.offset(x, y, 0));
            }
        }
        return blocks;
    }

    /** Ein Testspieler, der wirklich die Spielart wechseln kann (Zuschauer werden), verwundbar im Überlebensmodus. */
    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        DungeonGameTests.vulnerable(player);
        return player;
    }

    /** Er tritt vor den Schlund und hinein. */
    private static void enter(ServerLevel level, ServerPlayer player, BlockPos gate) {
        DungeonGameTests.teleport(player, gate.south(2));
        DungeonWorlds.enter(player, level, gate);
    }

    /** Aufräumen: die Spieler fort, der Schlund (oder sein Geröll) mit. */
    private static Runnable cleanup(ServerLevel level, BlockPos gate, ServerPlayer[] players) {
        boolean[] done = {false};
        return () -> {
            if (done[0]) {
                return;
            }
            done[0] = true;
            for (ServerPlayer player : players) {
                if (DungeonWatch.watching(player)) {
                    DungeonWatch.stop(player, null, "watch_end");
                }
                DungeonBane.leaveAll(player);
                level.getServer().getPlayerList().remove(player);
            }
            for (BlockPos pos : BlockPos.betweenClosed(gate.offset(-2, -1, 0), gate.offset(2, 5, 0))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        };
    }

    private static int count(ServerPlayer player, Item item) {
        int n = 0;
        for (int k = 0; k < player.getInventory().getContainerSize(); k++) {
            if (player.getInventory().getItem(k).is(item)) {
                n += player.getInventory().getItem(k).getCount();
            }
        }
        return n;
    }

    /** Wiederbeleben wie nach dem Klick auf dem Todesbildschirm: derselbe Befehl an den Server (die Verbindung gehört dann dem neuen). */
    private static ServerPlayer respawn(ServerLevel level, ServerPlayer dead) {
        var connection = dead.connection;
        connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
        ServerPlayer back = connection.player;
        // (sonst gälte er noch eine Weile als einer, der die Welt erst lädt – und wäre unverwundbar)
        back.connection.markClientLoaded();
        return back;
    }

    private static boolean inside(ServerPlayer player, DungeonWorlds.Dungeon dungeon) {
        return DungeonWorlds.isRealm(player.level()) && DungeonRealm.index(player.getX()) == dungeon.index();
    }

    // =====================================================================================
    // Einsturz
    // =====================================================================================

    /**
     * Einsturz: Die Uhr läuft, solange er drin ist (im Kreativmodus nicht). Ist sie um, begräbt ihn der Dungeon – durch alles hindurch –,
     * der Schlund ist verschüttet, wer ihm zusah, steht wieder draußen, und wer jetzt kommt, kommt nicht mehr hinein.
     */
    private static void collapse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos gate = helper.absolutePos(new BlockPos(24, 2, 24));
        List<BlockPos> maw = maw(level, gate);
        DungeonWorlds.Dungeon dungeon = dungeon(level, 780, DungeonGameTests.seed(9800L, plan -> true), gate, DungeonBane.COLLAPSE);
        ServerPlayer hero = player(helper, "test-einsturz");
        ServerPlayer watcher = player(helper, "test-einsturz-zuschauer");
        ServerPlayer late = player(helper, "test-einsturz-spaet");
        Runnable cleanup = cleanup(level, gate, new ServerPlayer[] {hero, watcher, late});
        enter(level, hero, gate);
        DungeonGameTests.check(helper, cleanup, inside(hero, dungeon), "nicht in den Dungeon gekommen, sondern nach " + hero.blockPosition().toShortString());
        DungeonGameTests.check(helper, cleanup, DungeonCollapse.limit(dungeon) == DungeonCollapse.COLLAPSE_TICKS && dungeon.clock() < 20,
                "Einsturz: die Frist ist " + DungeonCollapse.limit(dungeon) + ", die Uhr steht schon bei " + dungeon.clock());
        long[] mark = new long[1];
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    DungeonGameTests.check(helper, cleanup, dungeon.clock() >= 20 && dungeon.clock() <= 60, "die Uhr läuft nicht mit: " + dungeon.clock());
                    hero.setGameMode(GameType.CREATIVE);
                    mark[0] = dungeon.clock();
                })
                .thenIdle(30)
                .thenExecute(() -> {
                    DungeonGameTests.check(helper, cleanup, dungeon.clock() == mark[0], "im Kreativmodus läuft die Uhr weiter: " + mark[0] + " → "
                            + dungeon.clock());
                    DungeonGameTests.vulnerable(hero);
                    DungeonGameTests.check(helper, cleanup, DungeonWatch.begin(watcher, dungeon) && watcher.isSpectator()
                            && DungeonWatch.target(watcher) == hero, "der Zuschauer sieht dem Helden nicht zu");
                    // die letzten Augenblicke – die Steine, die jetzt fallen, prallen an ihm ab (Widerstand V), der Einsturz nicht
                    hero.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 600, 4));
                    dungeon.setClock(DungeonCollapse.COLLAPSE_TICKS - 25);
                })
                .thenWaitUntil(() -> helper.assertTrue(dungeon.collapsed() || !hero.isAlive(), "der Dungeon stürzt nicht ein (Uhr " + dungeon.clock()
                        + ")"))
                .thenExecute(() -> {
                    DamageSource source = hero.getLastDamageSource();
                    DungeonGameTests.check(helper, cleanup, dungeon.collapsed(), "der Held fällt schon vor dem Einsturz: "
                            + (source == null ? "?" : source.getMsgId()));
                    DungeonGameTests.check(helper, cleanup, !hero.isAlive(), "der Held überlebt den Einsturz");
                    DungeonGameTests.check(helper, cleanup, source != null && source.is(ModDamageTypes.DUNGEON_COLLAPSE),
                            "nicht vom einstürzenden Dungeon begraben, sondern: " + (source == null ? "nichts" : source.getMsgId()));
                    DungeonGameTests.check(helper, cleanup, dungeon.gateBuried(), "der Schlund ist nicht verschüttet");
                    for (BlockPos pos : maw) {
                        BlockState state = level.getBlockState(pos);
                        DungeonGameTests.check(helper, cleanup, !(state.getBlock() instanceof DungeonGateBlock) && !state.isAir(),
                                "im Schlund steht bei " + pos.toShortString() + " noch " + state);
                    }
                    // wer jetzt kommt, kommt nicht mehr hinein
                    enter(level, late, gate);
                    DungeonGameTests.check(helper, cleanup, !inside(late, dungeon) && late.blockPosition().distManhattan(gate) <= 5,
                            "in den eingestürzten Dungeon kommt man noch hinein: " + late.blockPosition().toShortString());
                })
                .thenWaitUntil(() -> helper.assertTrue(!DungeonWatch.watching(watcher), "der Zuschauer sieht weiter zu"))
                .thenExecute(() -> {
                    DungeonGameTests.check(helper, cleanup, !watcher.isSpectator() && watcher.getCamera() == watcher,
                            "der Zuschauer ist noch Zuschauer (" + watcher.gameMode() + ")");
                    DungeonGameTests.check(helper, cleanup, !inside(watcher, dungeon), "der Zuschauer steht noch im Dungeon");
                    cleanup.run();
                })
                .thenSucceed();
    }

    /** Sanduhr: Ist ihre Frist um, wirft sie ihn hinaus – vor den Schlund, ohne die Beute des Dungeons –, und auch ihr Dungeon stürzt ein. */
    private static void hourglass(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos gate = helper.absolutePos(new BlockPos(24, 2, 24));
        maw(level, gate);
        DungeonWorlds.Dungeon dungeon = dungeon(level, 781, DungeonGameTests.seed(9810L, plan -> true), gate, DungeonBane.HOURGLASS);
        ServerPlayer hero = player(helper, "test-sanduhr");
        Runnable cleanup = cleanup(level, gate, new ServerPlayer[] {hero});
        enter(level, hero, gate);
        DungeonGameTests.check(helper, cleanup, inside(hero, dungeon), "nicht in den Dungeon gekommen");
        DungeonGameTests.check(helper, cleanup, DungeonCollapse.limit(dungeon) == DungeonCollapse.HOURGLASS_TICKS, "Sanduhr: die Frist ist "
                + DungeonCollapse.limit(dungeon));
        ItemStack loot = new ItemStack(Items.DIAMOND, 2);
        DungeonLoot.mark(loot);
        hero.getInventory().add(loot);
        hero.getInventory().add(new ItemStack(Items.APPLE, 3));
        dungeon.setClock(DungeonCollapse.HOURGLASS_TICKS - 25);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(dungeon.collapsed(), "die Sanduhr läuft nicht ab (Uhr " + dungeon.clock() + ")"))
                .thenExecute(() -> {
                    DungeonGameTests.check(helper, cleanup, hero.isAlive(), "die Sanduhr tötet");
                    DungeonGameTests.check(helper, cleanup, !inside(hero, dungeon) && hero.blockPosition().distManhattan(gate) <= 5,
                            "nicht vor den Schlund geworfen, sondern nach " + hero.blockPosition().toShortString());
                    DungeonGameTests.check(helper, cleanup, count(hero, Items.DIAMOND) == 0 && count(hero, Items.APPLE) == 3,
                            "Sanduhr: " + count(hero, Items.DIAMOND) + " Diamanten, " + count(hero, Items.APPLE) + " Äpfel nach dem Hinauswurf");
                    DungeonGameTests.check(helper, cleanup, dungeon.gateBuried(), "der Schlund ist nicht verschüttet");
                    cleanup.run();
                })
                .thenSucceed();
    }

    /**
     * Bezwungen: Fällt der Endgegner, steht der Dungeon noch zehn Minuten (ein zweiter Sieg verlängert nichts); dann stürzt er ein und
     * begräbt, wer noch darin ist. Ein bezwungener Dungeon, in dem niemand mehr ist, stürzt ebenso ein, und sein Schlund ist verschüttet.
     */
    private static void conquered(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos gate = helper.absolutePos(new BlockPos(24, 2, 24));
        BlockPos empty = helper.absolutePos(new BlockPos(10, 2, 10));
        maw(level, gate);
        maw(level, empty);
        DungeonWorlds.Dungeon dungeon = dungeon(level, 783, DungeonGameTests.seed(9830L, plan -> true), gate, DungeonBane.CAT_EYES);
        DungeonWorlds.Dungeon abandoned = dungeon(level, 784, DungeonGameTests.seed(9840L, plan -> true), empty, DungeonBane.CAT_EYES);
        ServerPlayer hero = player(helper, "test-bezwungen");
        Runnable cleanup = () -> {
            cleanup(level, gate, new ServerPlayer[] {hero}).run();
            for (BlockPos pos : BlockPos.betweenClosed(empty.offset(-2, -1, 0), empty.offset(2, 5, 0))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        };
        enter(level, hero, gate);
        DungeonGameTests.check(helper, cleanup, inside(hero, dungeon), "nicht in den Dungeon gekommen");
        DungeonGameTests.check(helper, cleanup, DungeonCollapse.left(level.getServer(), dungeon) < 0, "ohne Fluch und Sieg hat er eine Frist");
        long now = level.getServer().overworld().getGameTime();
        DungeonCollapse.conquered(level, dungeon);
        long left = DungeonCollapse.left(level.getServer(), dungeon);
        DungeonGameTests.check(helper, cleanup, left > DungeonCollapse.CONQUERED_TICKS - 20 && left <= DungeonCollapse.CONQUERED_TICKS,
                "bezwungen: noch " + left + " Ticks statt zehn Minuten");
        DungeonGameTests.check(helper, cleanup, DungeonCollapse.CONQUERED_TICKS == 12000L, "nach dem Sieg nicht zehn Minuten");
        dungeon.setDoom(now + 100);
        DungeonCollapse.conquered(level, dungeon);
        DungeonGameTests.check(helper, cleanup, dungeon.doom() == now + 100, "ein zweiter Sieg verlängert die Frist");
        // die letzten Augenblicke (die Steine prallen ab, der Einsturz nicht); der leere stürzt gleich mit ein
        hero.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 600, 4));
        dungeon.setDoom(now + 25);
        abandoned.setDoom(now + 5);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(dungeon.collapsed() && abandoned.collapsed(), "die bezwungenen Dungeons stürzen nicht ein ("
                        + dungeon.collapsed() + ", " + abandoned.collapsed() + ")"))
                .thenExecute(() -> {
                    DamageSource source = hero.getLastDamageSource();
                    DungeonGameTests.check(helper, cleanup, !hero.isAlive() && source != null && source.is(ModDamageTypes.DUNGEON_COLLAPSE),
                            "wer im bezwungenen Dungeon bleibt, ist nicht begraben: " + (source == null ? "lebt" : source.getMsgId()));
                    DungeonGameTests.check(helper, cleanup, !dungeon.sanded(), "der bezwungene Dungeon wirft hinaus, statt zu begraben");
                })
                .thenWaitUntil(() -> helper.assertTrue(dungeon.gateBuried() && abandoned.gateBuried(), "die Schlünde sind nicht verschüttet"))
                .thenExecute(cleanup)
                .thenSucceed();
    }

    // =====================================================================================
    // Zusehen
    // =====================================================================================

    /**
     * Wer im Dungeon fällt, während andere noch drin sind, wählt: „Wiederbeleben“ – dann sieht er nicht zu –, oder „Den Gefährten
     * zusehen“ – dann sieht er ihnen nach dem Wiederbeleben zu, als Zuschauer an einem von ihnen. Schleichen wechselt zum Nächsten; fällt
     * der, dem er zusieht, hängt er am anderen. Geht der Letzte hinaus, steht er wieder vor dem Schlund – in seiner Spielart, sein
     * Rückweg vergessen –, und zusehen kann er nicht mehr.
     */
    private static void watch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos gate = helper.absolutePos(new BlockPos(24, 2, 24));
        maw(level, gate);
        DungeonWorlds.Dungeon dungeon = dungeon(level, 782, DungeonGameTests.seed(9820L, plan -> true), gate, DungeonBane.CAT_EYES);
        ServerPlayer fallen = player(helper, "test-zusehen");
        ServerPlayer first = player(helper, "test-zusehen-a");
        ServerPlayer second = player(helper, "test-zusehen-b");
        ServerPlayer[] players = {fallen, first, second};
        Runnable cleanup = cleanup(level, gate, players);
        for (ServerPlayer player : players) {
            // (Gegner, die sich herumtreiben, sollen niemanden vorzeitig fällen)
            player.getAbilities().invulnerable = true;
            enter(level, player, gate);
            DungeonGameTests.check(helper, cleanup, inside(player, dungeon), player.getScoreboardName() + " ist nicht im Dungeon");
        }
        // er fällt und wählt „Wiederbeleben“: einfach wiederbelebt, kein Zusehen
        fallen.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
        DungeonGameTests.check(helper, cleanup, !fallen.isAlive(), "er fällt nicht");
        ServerPlayer revived = respawn(level, fallen);
        players[0] = revived;
        ServerPlayer[] seen = new ServerPlayer[1];
        helper.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    DungeonGameTests.check(helper, cleanup, !DungeonWatch.watching(revived) && !revived.isSpectator(),
                            "er sieht zu, obwohl er „Wiederbeleben“ gewählt hat");
                    // wieder hinein, er fällt noch einmal – und wählt „Den Gefährten zusehen“
                    DungeonGameTests.teleport(revived, io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder.arrival(dungeon.index(), dungeon.plan()));
                    boolean hurt = revived.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
                    DungeonGameTests.check(helper, cleanup, !revived.isAlive(), "er fällt nicht noch einmal (getroffen " + hurt + ", unverwundbar "
                            + revived.isInvulnerableTo(level, level.damageSources().genericKill()) + ", geladen " + revived.connection.hasClientLoaded()
                            + ", Weltwechsel " + revived.isChangingDimension() + ", entfernt " + revived.isRemoved() + ", Leben " + revived.getHealth()
                            + ", Welt " + revived.level().dimension().identifier() + ")");
                    DungeonWatch.chooseWatching(revived);
                    players[0] = respawn(level, revived);
                })
                .thenWaitUntil(() -> helper.assertTrue(DungeonWatch.watching(players[0]) && players[0].isSpectator(),
                        "er sieht nach dem Wiederbeleben nicht zu"))
                .thenExecute(() -> {
                    ServerPlayer back = players[0];
                    ServerPlayer target = DungeonWatch.target(back);
                    DungeonGameTests.check(helper, cleanup, target == first || target == second, "er sieht niemandem aus dem Dungeon zu: " + target);
                    DungeonGameTests.check(helper, cleanup, back.distanceToSqr(target) < 1.0, "er ist nicht dort, wo der ist, dem er zusieht");
                    // Schleichen: der Nächste
                    DungeonWatch.switchNext(back);
                    DungeonWatch.update(back);
                    ServerPlayer next = DungeonWatch.target(back);
                    DungeonGameTests.check(helper, cleanup, next != null && next != target && (next == first || next == second),
                            "Schleichen wechselt nicht zum Nächsten: " + next);
                    // fällt der, dem er zusieht, sieht er dem anderen zu
                    next.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
                    DungeonWatch.update(back);
                    DungeonGameTests.check(helper, cleanup, DungeonWatch.target(back) == target, "nach dessen Fall sieht er nicht dem anderen zu");
                    DungeonGameTests.check(helper, cleanup, DungeonWatch.watching(back) && back.isSpectator(), "das Zusehen endet zu früh");
                    seen[0] = target;
                })
                // (durch den hellen Schlund nicht gleich wieder: kurz warten)
                .thenIdle(45)
                .thenExecute(() -> {
                    ServerPlayer back = players[0];
                    // der Letzte geht heim – niemand ist mehr drin
                    DungeonWorlds.leave(seen[0]);
                    DungeonGameTests.check(helper, cleanup, !inside(seen[0], dungeon), "der Letzte kommt nicht hinaus");
                    DungeonWatch.update(back);
                    DungeonGameTests.check(helper, cleanup, !DungeonWatch.watching(back) && !back.isSpectator() && back.getCamera() == back,
                            "das Zusehen endet nicht, obwohl niemand mehr drin ist (" + back.gameMode() + ")");
                    DungeonGameTests.check(helper, cleanup, back.gameMode() == GameType.SURVIVAL, "nicht wieder in seiner Spielart: " + back.gameMode());
                    DungeonGameTests.check(helper, cleanup, back.blockPosition().distManhattan(gate) <= 5, "nicht vor den Schlund zurück, sondern nach "
                            + back.blockPosition().toShortString());
                    DungeonGameTests.check(helper, cleanup, dungeon.returnOf(back.getUUID()) == null, "sein Rückweg ist nicht vergessen");
                    DungeonGameTests.check(helper, cleanup, !DungeonWatch.begin(back, dungeon), "er kann zusehen, obwohl niemand mehr drin ist");
                    cleanup.run();
                })
                .thenSucceed();
    }

    // =====================================================================================
    // Der Wiederbelebungsschrein (seit 3.3.0)
    // =====================================================================================

    /**
     * Der Wiederbelebungsschrein steht in der Ankunft. Sieht niemand zu, holt er niemanden zurück und leuchtet weiter. Wer zusieht, kommt
     * zurück – vor den Schrein, in seiner Spielart, mit halber Gesundheit –; wer einfach „Wiederbeleben“ gewählt hat, nicht. Danach ist
     * der Schrein erloschen und holt niemanden mehr.
     */
    private static void shrine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos gate = helper.absolutePos(new BlockPos(24, 2, 24));
        maw(level, gate);
        DungeonWorlds.Dungeon dungeon = dungeon(level, 785, DungeonGameTests.seed(9850L, plan -> true), gate, DungeonBane.CAT_EYES);
        ServerPlayer hero = player(helper, "test-schrein");
        ServerPlayer fallen = player(helper, "test-schrein-zuschauer");
        ServerPlayer plain = player(helper, "test-schrein-einfach");
        ServerPlayer[] players = {hero, fallen, plain};
        Runnable cleanup = cleanup(level, gate, players);
        for (ServerPlayer player : players) {
            player.getAbilities().invulnerable = true;
            enter(level, player, gate);
            DungeonGameTests.check(helper, cleanup, inside(player, dungeon), player.getScoreboardName() + " ist nicht im Dungeon");
        }
        ServerLevel realm = (ServerLevel) hero.level();
        // der Schrein in der Ankunft
        BlockPos arrival = io.github.sirschrolli.kingdomsatwar.dungeon.DungeonBuilder.arrival(dungeon.index(), dungeon.plan());
        BlockPos found = null;
        for (BlockPos pos : BlockPos.betweenClosed(arrival.offset(-7, -1, -4), arrival.offset(7, 2, 10))) {
            if (realm.getBlockState(pos).is(Dungeons.REVIVE_SHRINE.get())) {
                found = pos.immutable();
            }
        }
        DungeonGameTests.check(helper, cleanup, found != null, "kein Wiederbelebungsschrein in der Ankunft");
        BlockPos shrine = found;
        BlockState lit = realm.getBlockState(shrine);
        DungeonGameTests.check(helper, cleanup, lit.getValue(io.github.sirschrolli.kingdomsatwar.block.dungeon.ReviveShrineBlock.LIT),
                "der Schrein leuchtet nicht");
        // niemand sieht zu: nichts geschieht, er leuchtet weiter
        int none = io.github.sirschrolli.kingdomsatwar.block.dungeon.ReviveShrineBlock.activate(realm, shrine, lit, hero);
        DungeonGameTests.check(helper, cleanup, none == 0 && realm.getBlockState(shrine).getValue(
                io.github.sirschrolli.kingdomsatwar.block.dungeon.ReviveShrineBlock.LIT), "ohne Zuschauer holt der Schrein " + none + " zurück");
        // der eine fällt und wählt „Wiederbeleben“, der andere fällt (mit Gepäck, Beute und Erfahrung) und sieht zu
        plain.hurtServer(realm, realm.damageSources().genericKill(), Float.MAX_VALUE);
        players[2] = respawn(level, plain);
        fallen.getInventory().clearContent();
        fallen.getInventory().add(new ItemStack(Items.APPLE, 12));
        fallen.getInventory().add(new ItemStack(Items.IRON_SWORD));
        ItemStack loot = new ItemStack(Items.DIAMOND, 3);
        DungeonLoot.mark(loot);
        fallen.getInventory().add(loot);
        fallen.setExperienceLevels(9);
        fallen.hurtServer(realm, realm.damageSources().genericKill(), Float.MAX_VALUE);
        DungeonGameTests.check(helper, cleanup, !fallen.isAlive(), "er fällt nicht");
        DungeonWatch.chooseWatching(fallen);
        players[1] = respawn(level, fallen);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(DungeonWatch.watching(players[1]) && players[1].isSpectator(), "er sieht nicht zu"))
                .thenExecute(() -> {
                    ServerPlayer watcher = players[1];
                    ServerPlayer outside = players[2];
                    DungeonGameTests.check(helper, cleanup, !DungeonWatch.watching(outside) && !inside(outside, dungeon),
                            "wer „Wiederbeleben“ gewählt hat, ist noch im Dungeon oder sieht zu");
                    int back = io.github.sirschrolli.kingdomsatwar.block.dungeon.ReviveShrineBlock.activate(realm, shrine,
                            realm.getBlockState(shrine), hero);
                    DungeonGameTests.check(helper, cleanup, back == 1, "der Schrein holt " + back + " statt einen zurück");
                    DungeonGameTests.check(helper, cleanup, !DungeonWatch.watching(watcher) && !watcher.isSpectator()
                            && watcher.gameMode() == GameType.SURVIVAL && watcher.getCamera() == watcher,
                            "der Zuschauer ist nicht zurück (" + watcher.gameMode() + ")");
                    DungeonGameTests.check(helper, cleanup, watcher.level() == realm && watcher.position().distanceTo(
                            net.minecraft.world.phys.Vec3.atBottomCenterOf(shrine)) < 2.5, "nicht vor dem Schrein, sondern bei "
                            + watcher.blockPosition().toShortString() + " (Schrein " + shrine.toShortString() + ")");
                    DungeonGameTests.check(helper, cleanup, Math.abs(watcher.getHealth() - watcher.getMaxHealth() / 2.0f) < 0.01f,
                            "nicht mit halber Gesundheit zurück: " + watcher.getHealth());
                    DungeonGameTests.check(helper, cleanup, count(watcher, Items.APPLE) == 12 && count(watcher, Items.IRON_SWORD) == 1
                            && count(watcher, Items.DIAMOND) == 3 && watcher.experienceLevel == 9, "nicht alles zurück: " + count(watcher, Items.APPLE)
                            + " Äpfel, " + count(watcher, Items.IRON_SWORD) + " Schwert, " + count(watcher, Items.DIAMOND) + " Diamanten (Beute), Stufe "
                            + watcher.experienceLevel);
                    DungeonGameTests.check(helper, cleanup, !inside(outside, dungeon) && !outside.isSpectator(),
                            "wer „Wiederbeleben“ gewählt hat, kommt am Schrein zurück");
                    DungeonGameTests.check(helper, cleanup, !realm.getBlockState(shrine).getValue(
                            io.github.sirschrolli.kingdomsatwar.block.dungeon.ReviveShrineBlock.LIT), "der Schrein ist nicht erloschen");
                    // erloschen: er holt niemanden mehr (auch wer jetzt zusieht, bleibt Zuschauer)
                    DungeonWatch.begin(outside, dungeon);
                    int again = io.github.sirschrolli.kingdomsatwar.block.dungeon.ReviveShrineBlock.activate(realm, shrine,
                            realm.getBlockState(shrine), hero);
                    DungeonGameTests.check(helper, cleanup, again == 0, "der erloschene Schrein holt noch " + again + " zurück");
                    DungeonWatch.stop(outside, null, "watch_left");
                })
                // (durch den Schlund nicht gleich wieder: kurz warten)
                .thenIdle(45)
                .thenExecute(() -> {
                    // wer gestorben ist, kommt nicht wieder hinein, solange noch andere drin sind
                    ServerPlayer outside = players[2];
                    enter(level, outside, gate);
                    DungeonGameTests.check(helper, cleanup, !inside(outside, dungeon), "der Gestorbene kommt wieder hinein, obwohl andere drin sind");
                    DungeonWorlds.leave(hero);
                    DungeonWorlds.leave(players[1]);
                    DungeonGameTests.check(helper, cleanup, !inside(hero, dungeon) && !inside(players[1], dungeon), "die beiden kommen nicht hinaus");
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    // jetzt ist er leer: alle dürfen wieder hinein
                    ServerPlayer outside = players[2];
                    enter(level, outside, gate);
                    DungeonGameTests.check(helper, cleanup, inside(outside, dungeon), "in den leeren Dungeon kommt der Gestorbene nicht hinein");
                    cleanup.run();
                })
                .thenSucceed();
    }
}
