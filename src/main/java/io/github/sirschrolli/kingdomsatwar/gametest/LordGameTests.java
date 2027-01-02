package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownActions;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownView;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.LandWatch;
import io.github.sirschrolli.kingdomsatwar.war.LordBonds;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Relation;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Standing;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests zu den Reichen der Spieler (3.0.3): ein Bündnis wird angeboten und angenommen (die Heere werden Verbündete) und wieder gelöst;
 * eine Fehde (die Soldaten greifen einander an, auch wenn Spieler gegen Spieler aus ist – die Spieler selbst nicht; die Wachen melden
 * den Feind), Frieden mit Waffenruhe; der Lehnseid (der Vasall folgt den Fehden seines Herrn, verhandelt nicht selbst, zahlt Tribut),
 * Freilassen und Lossagen; das Stadtfenster zeigt die Reiche und was der Herr tun kann.
 */
final class LordGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ALLIANCE =
            ModGameTests.TEST_FUNCTIONS.register("lords_alliance", () -> LordGameTests::alliance);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FEUD =
            ModGameTests.TEST_FUNCTIONS.register("lords_feud", () -> LordGameTests::feud);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FEALTY =
            ModGameTests.TEST_FUNCTIONS.register("lords_fealty", () -> LordGameTests::fealty);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VIEW =
            ModGameTests.TEST_FUNCTIONS.register("lords_view", () -> LordGameTests::view);

    private LordGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        for (var test : List.of(ALLIANCE, FEUD, FEALTY, VIEW)) {
            Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(KingdomsAtWar.id(test.getId().getPath()));
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TownGameTests.TOWN, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Zwei oder drei Herren, jeder mit seiner Siedlung (Banner nebeneinander auf der Testfläche). */
    private record Lords(ServerPlayer[] players, Town[] towns) {}

    private static Lords lords(GameTestHelper helper, String... names) {
        MinecraftServer server = helper.getLevel().getServer();
        TownGameTests.clearTowns(server);
        PlayerRealms.clearOffers();
        LordBonds bonds = LordBonds.of(server);
        for (LordBonds.Bond bond : bonds.bonds()) {
            bonds.set(bond.a(), bond.b(), null, 0L);
        }
        for (LordBonds.Fealty fealty : bonds.fealties()) {
            bonds.release(fealty.vassal());
        }
        bonds.save(server);
        io.netty.channel.embedded.EmbeddedChannel[] channels = new io.netty.channel.embedded.EmbeddedChannel[names.length];
        ServerPlayer[] players = new ServerPlayer[names.length];
        Town[] towns = new Town[names.length];
        Towns all = Towns.of(server);
        for (int i = 0; i < names.length; i++) {
            players[i] = MageGameTests.survivalPlayer(helper, names[i], channels, i);
            // wirklich im Überlebensmodus: verwundbar, bezahlt mit Münzen
            players[i].getAbilities().invulnerable = false;
            players[i].getAbilities().instabuild = false;
            players[i].getAbilities().mayfly = false;
            players[i].getAbilities().flying = false;
            Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(3 + i * 5, 1, 4)));
            players[i].teleportTo(helper.getLevel(), at.x, at.y, at.z, java.util.Set.of(), 0.0f, 0.0f, true);
            // die Siedlungen gleich anlegen (am Banner gegründet stünden sie zu dicht beieinander)
            towns[i] = Town.found(players[i].getUUID(), names[i], "Testheim " + (char) ('A' + i), Level.OVERWORLD,
                    helper.absolutePos(new BlockPos(2 + i * 5, 1, 2)), helper.getLevel().getGameTime());
            all.add(towns[i]);
        }
        all.save(server);
        return new Lords(players, towns);
    }

    private static void cleanup(GameTestHelper helper, Lords lords) {
        MinecraftServer server = helper.getLevel().getServer();
        for (Town town : lords.towns()) {
            if (town != null) {
                PlayerRealms.forget(server, town.id());
            }
        }
        PlayerRealms.clearOffers();
        TownGameTests.clearTowns(server);
        for (ServerPlayer player : lords.players()) {
            if (server.getPlayerList().getPlayer(player.getUUID()) != null) {
                server.getPlayerList().remove(player);
            }
        }
    }

    private static SoldierEntity soldier(GameTestHelper helper, ServerPlayer owner, int x, int z) {
        SoldierEntity soldier = helper.spawn(ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get(), new BlockPos(x, 1, z));
        soldier.setOwner(owner);
        soldier.setMode(SoldierEntity.MODE_HOLD, soldier.blockPosition());
        return soldier;
    }

    private static Relation relation(GameTestHelper helper, ServerPlayer a, ServerPlayer b) {
        return PlayerRealms.relation(helper.getLevel().getServer(), a.getUUID(), b.getUUID());
    }

    // =====================================================================================
    // Bündnis
    // =====================================================================================

    /** Anbieten, annehmen (im Chat wie im Fenster), die Heere sind Verbündete; eine Fehde gegen den Verbündeten geht nicht; lösen. */
    private static void alliance(GameTestHelper helper) {
        Lords lords = lords(helper, "lords-anna", "lords-bero");
        try {
            MinecraftServer server = helper.getLevel().getServer();
            ServerPlayer anna = lords.players()[0];
            ServerPlayer bero = lords.players()[1];
            Town a = lords.towns()[0];
            Town b = lords.towns()[1];
            SoldierEntity sa = soldier(helper, anna, 4, 7);
            SoldierEntity sb = soldier(helper, bero, 9, 7);
            helper.assertValueEqual(relation(helper, anna, bero), Relation.NEUTRAL, "Zu Beginn");
            helper.assertTrue(!sa.isAlliedTo(sb), "Fremde Heere sind Verbündete");
            // nur der Herr verhandelt – über sein eigenes Reich
            helper.assertTrue(!PlayerRealms.act(bero, a, b.id(), Action.ALLIANCE).success(), "Ein Fremder verhandelt für Annas Reich");
            // Anna bietet am Banner ein Bündnis an (wie aus dem Stadtfenster)
            TownActions.handle(anna, a.banner(), TownActions.REALM, Action.ALLIANCE.ordinal(), b.id().toString());
            helper.assertValueEqual(relation(helper, anna, bero), Relation.NEUTRAL, "Bündnis schon vor der Annahme");
            helper.assertValueEqual(PlayerRealms.actions(server, b, a, bero.getUUID()), Action.ACCEPT.bit() | Action.DECLINE.bit(),
                    "Bero kann annehmen oder ablehnen");
            helper.assertValueEqual(PlayerRealms.actions(server, a, b, anna.getUUID()), 0, "Anna wartet auf Antwort");
            // Bero nimmt an
            helper.assertTrue(PlayerRealms.act(bero, b, a.id(), Action.ACCEPT).success(), "Annehmen");
            helper.assertValueEqual(relation(helper, anna, bero), Relation.ALLIED, "Nach der Annahme");
            helper.assertTrue(sa.isAlliedTo(sb) && sb.isAlliedTo(anna) && sa.isAlliedTo(bero), "Die Heere sind keine Verbündeten");
            helper.assertTrue(!sa.canAttack(sb) && !sb.canAttack(anna), "Ein Soldat greift Verbündete an");
            // ein zweites Mal annehmen geht nicht
            helper.assertTrue(!PlayerRealms.act(bero, b, a.id(), Action.ACCEPT).success(), "Zweimal angenommen");
            // gegen einen Verbündeten keine Fehde – erst lösen
            helper.assertTrue(!PlayerRealms.act(anna, a, b.id(), Action.WAR).success(), "Fehde gegen einen Verbündeten");
            helper.assertTrue(PlayerRealms.act(bero, b, a.id(), Action.DISSOLVE).success(), "Lösen");
            helper.assertValueEqual(relation(helper, anna, bero), Relation.NEUTRAL, "Nach dem Lösen");
            // Ablehnen
            helper.assertTrue(PlayerRealms.act(anna, a, b.id(), Action.ALLIANCE).success(), "Noch einmal anbieten");
            helper.assertTrue(PlayerRealms.act(bero, b, a.id(), Action.DECLINE).success(), "Ablehnen");
            helper.assertTrue(!PlayerRealms.act(bero, b, a.id(), Action.ACCEPT).success(), "Abgelehnt und doch angenommen");
            // bieten beide einander dasselbe an, gilt es gleich
            PlayerRealms.act(anna, a, b.id(), Action.ALLIANCE);
            PlayerRealms.act(bero, b, a.id(), Action.ALLIANCE);
            helper.assertValueEqual(relation(helper, anna, bero), Relation.ALLIED, "Beide boten an");
            sa.discard();
            sb.discard();
            helper.succeed();
        } finally {
            cleanup(helper, lords);
        }
    }

    // =====================================================================================
    // Fehde und Frieden
    // =====================================================================================

    /**
     * Fehde: Die Soldaten greifen einander an – auch ohne PvP (dann aber nicht die Spieler selbst), die Wache meldet den Feind; Frieden
     * mit drei Tagen Waffenruhe (keine neue Fehde).
     */
    private static void feud(GameTestHelper helper) {
        Lords lords = lords(helper, "lords-anna", "lords-bero");
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        var rules = level.getGameRules();
        boolean pvp = rules.get(GameRules.PVP);
        SoldierEntity sa;
        SoldierEntity sb;
        try {
            ServerPlayer anna = lords.players()[0];
            ServerPlayer bero = lords.players()[1];
            Town a = lords.towns()[0];
            Town b = lords.towns()[1];
            sa = soldier(helper, anna, 4, 7);
            sb = soldier(helper, bero, 7, 7);
            rules.set(GameRules.PVP, false, server);
            helper.assertTrue(!sa.canAttack(sb), "Ohne Fehde und ohne PvP greift ein Soldat fremde Soldaten an");
            helper.assertTrue(PlayerRealms.act(anna, a, b.id(), Action.WAR).success(), "Fehde ansagen");
            helper.assertValueEqual(relation(helper, anna, bero), Relation.ENEMY, "In der Fehde");
            helper.assertTrue(sa.canAttack(sb) && sb.canAttack(sa), "In der Fehde verschonen sich die Heere");
            helper.assertTrue(!sa.canAttack(bero), "Ohne PvP greift ein Soldat den feindlichen Herrn an");
            helper.assertTrue(LandWatch.intruder(server, a, sb) && LandWatch.intruder(server, a, bero), "Die Wache meldet den Feind nicht");
            helper.assertTrue(!LandWatch.intruder(server, a, sa), "Die Wache meldet die eigenen Leute");
            rules.set(GameRules.PVP, true, server);
            helper.assertTrue(sa.canAttack(bero), "Mit PvP verschont ein Soldat den feindlichen Herrn");
            // Frieden: Bero bittet darum, Anna nimmt an – drei Tage Waffenruhe
            helper.assertTrue(PlayerRealms.act(bero, b, a.id(), Action.PEACE).success(), "Um Frieden bitten");
            helper.assertTrue(PlayerRealms.act(anna, a, b.id(), Action.ACCEPT).success(), "Frieden annehmen");
            helper.assertValueEqual(relation(helper, anna, bero), Relation.NEUTRAL, "Nach dem Frieden");
            long now = server.overworld().getGameTime();
            helper.assertValueEqual(PlayerRealms.standing(LordBonds.of(server), a.id(), b.id(), now), Standing.TRUCE, "Waffenruhe");
            helper.assertTrue((PlayerRealms.actions(server, a, b, anna.getUUID()) & Action.WAR.bit()) == 0, "Fehde in der Waffenruhe möglich");
            helper.assertTrue(!PlayerRealms.act(anna, a, b.id(), Action.WAR).success(), "Fehde in der Waffenruhe");
            // nach der Waffenruhe wieder
            LordBonds.of(server).truce(a.id(), b.id(), now - 1);
            helper.assertTrue((PlayerRealms.actions(server, a, b, anna.getUUID()) & Action.WAR.bit()) != 0, "Keine Fehde nach der Waffenruhe");
            helper.assertTrue(PlayerRealms.act(anna, a, b.id(), Action.WAR).success(), "Wieder Fehde");
        } catch (RuntimeException e) {
            rules.set(GameRules.PVP, pvp, server);
            cleanup(helper, lords);
            throw e;
        }
        rules.set(GameRules.PVP, pvp, server);
        // die Soldaten gehen in der Fehde von selbst aufeinander los (aufgeräumt wird, wenn es so weit ist – oder kurz vor Schluss)
        SoldierEntity mine = sa;
        SoldierEntity theirs = sb;
        helper.runBeforeTestEnd(() -> cleanup(helper, lords));
        helper.succeedWhen(() -> {
            helper.assertTrue(mine.getTarget() == theirs || theirs.getTarget() == mine, "Die Heere gehen nicht aufeinander los");
            cleanup(helper, lords);
        });
    }

    // =====================================================================================
    // Lehnseid
    // =====================================================================================

    /**
     * Bero leistet Anna den Lehnseid: Annas Fehde gegen Cora gilt auch für ihn, selbst verhandelt er nicht, mit ihm verhandelt man über
     * Anna; er zahlt Tribut (nach Tagen, aus seinem Geldbeutel an Anna); Anna lässt ihn frei; sagt er sich los, ist es Fehde. Alles
     * übersteht das Speichern.
     */
    private static void fealty(GameTestHelper helper) {
        Lords lords = lords(helper, "lords-anna", "lords-bero", "lords-cora");
        try {
            MinecraftServer server = helper.getLevel().getServer();
            ServerPlayer anna = lords.players()[0];
            ServerPlayer bero = lords.players()[1];
            ServerPlayer cora = lords.players()[2];
            Town a = lords.towns()[0];
            Town b = lords.towns()[1];
            Town c = lords.towns()[2];
            helper.assertTrue(PlayerRealms.act(bero, b, a.id(), Action.FEALTY).success(), "Lehnseid anbieten");
            helper.assertTrue(PlayerRealms.act(anna, a, b.id(), Action.ACCEPT).success(), "Lehnseid annehmen");
            LordBonds bonds = LordBonds.of(server);
            long now = server.overworld().getGameTime();
            helper.assertValueEqual(PlayerRealms.standing(bonds, a.id(), b.id(), now), Standing.VASSAL, "Für Anna");
            helper.assertValueEqual(PlayerRealms.standing(bonds, b.id(), a.id(), now), Standing.LIEGE, "Für Bero");
            helper.assertValueEqual(relation(helper, anna, bero), Relation.SAME, "Herr und Vasall");
            // Cora sagt Anna die Fehde an – Bero folgt seiner Herrin
            helper.assertTrue(PlayerRealms.act(cora, c, a.id(), Action.WAR).success(), "Fehde gegen Anna");
            helper.assertValueEqual(relation(helper, cora, bero), Relation.ENEMY, "Der Vasall folgt der Fehde nicht");
            helper.assertTrue(!PlayerRealms.act(bero, b, c.id(), Action.PEACE).success(), "Der Vasall schließt selbst Frieden");
            helper.assertTrue(!PlayerRealms.act(cora, c, b.id(), Action.ALLIANCE).success(), "Bündnis mit einem Vasallen an seinem Herrn vorbei");
            helper.assertTrue(!PlayerRealms.act(anna, a, c.id(), Action.FEALTY).success() || bonds.vassalsOf(a.id()).isEmpty(),
                    "Wer Vasallen hat, leistet selbst den Lehnseid");
            // Tribut: zwei Tage stehen aus, Bero hat Geld
            int tribute = PlayerRealms.tribute(b);
            LordBonds.Fealty fealty = bonds.fealty(b.id());
            fealty.setDay(PlayerRealms.day(server) - 2);
            Coins.give(bero, 50);
            int before = Coins.total(anna);
            PlayerRealms.tick(server.overworld());
            helper.assertValueEqual(Coins.total(bero), 50 - 2 * tribute, "Was Bero zahlt");
            helper.assertValueEqual(Coins.total(anna) - before, 2 * tribute, "Was Anna bekommt");
            helper.assertValueEqual(bonds.fealty(b.id()).owed(), 0, "Offener Tribut");
            // Speichern
            LordBonds copy = LordBonds.CODEC.parse(NbtOps.INSTANCE, LordBonds.CODEC.encodeStart(NbtOps.INSTANCE, bonds).getOrThrow()).getOrThrow();
            helper.assertTrue(copy.fealty(b.id()) != null && copy.fealty(b.id()).liege().equals(a.id())
                    && copy.kind(c.id(), a.id()) == LordBonds.Kind.WAR, "Lehen und Fehde gehen beim Speichern verloren");
            // Anna lässt Bero frei: Coras Fehde gilt nur noch ihr
            helper.assertTrue(PlayerRealms.act(anna, a, b.id(), Action.RELEASE).success(), "Freilassen");
            helper.assertValueEqual(relation(helper, cora, bero), Relation.NEUTRAL, "Nach dem Freilassen");
            // noch einmal Vasall – und Bero sagt sich los: Lehnsbruch heißt Fehde
            helper.assertTrue(PlayerRealms.act(bero, b, a.id(), Action.FEALTY).success() && PlayerRealms.act(anna, a, b.id(), Action.ACCEPT).success(),
                    "Zweiter Lehnseid");
            helper.assertTrue(PlayerRealms.act(bero, b, a.id(), Action.RENOUNCE).success(), "Lossagen");
            helper.assertValueEqual(relation(helper, anna, bero), Relation.ENEMY, "Lehnsbruch ohne Fehde");
            helper.succeed();
        } finally {
            cleanup(helper, lords);
        }
    }

    // =====================================================================================
    // Fenster
    // =====================================================================================

    /** Das Stadtfenster zeigt die anderen Reiche, ihren Stand, offene Angebote und was der Herr tun kann; Mitregenten nichts. */
    private static void view(GameTestHelper helper) {
        Lords lords = lords(helper, "lords-anna", "lords-bero");
        try {
            ServerPlayer anna = lords.players()[0];
            ServerPlayer bero = lords.players()[1];
            Town a = lords.towns()[0];
            Town b = lords.towns()[1];
            List<TownView.LordView> rows = TownView.of(anna, a).lords();
            helper.assertValueEqual(rows.size(), 1, "Reiche im Fenster");
            TownView.LordView row = rows.getFirst();
            helper.assertTrue(row.id().equals(b.id().toString()) && row.lord().equals(b.ownerName()) && row.online(), "Zeile: " + row);
            helper.assertValueEqual(row.standing(), Standing.PEACE.ordinal(), "Stand");
            helper.assertValueEqual(row.actions(), Action.ALLIANCE.bit() | Action.WAR.bit() | Action.FEALTY.bit(), "Was Anna tun kann");
            PlayerRealms.act(bero, b, a.id(), Action.ALLIANCE);
            row = TownView.of(anna, a).lords().getFirst();
            helper.assertTrue(row.incoming() == PlayerRealms.Proposal.ALLIANCE.ordinal()
                    && row.actions() == (Action.ACCEPT.bit() | Action.DECLINE.bit()), "Angebot an Anna: " + row);
            TownView.LordView theirs = TownView.of(bero, b).lords().getFirst();
            helper.assertTrue(theirs.outgoing() == PlayerRealms.Proposal.ALLIANCE.ordinal() && theirs.actions() == 0, "Beros Angebot: " + theirs);
            helper.succeed();
        } finally {
            cleanup(helper, lords);
        }
    }
}
