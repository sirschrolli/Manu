package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Coronation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownActions;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownManager;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownView;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import io.github.sirschrolli.kingdomsatwar.war.ReignState;
import io.github.sirschrolli.kingdomsatwar.war.ReignState.Decree;
import io.github.sirschrolli.kingdomsatwar.war.ReignState.Mission;
import io.github.sirschrolli.kingdomsatwar.war.ReignState.Outcome;
import io.github.sirschrolli.kingdomsatwar.war.ReignState.Rule;
import io.github.sirschrolli.kingdomsatwar.war.ReignState.Tax;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests zum Herrschen (3.0.4): Steuern fließen jeden Morgen in die Stadtkasse und drücken auf die Stimmung, die Kasse fasst eine Woche,
 * alles übersteht das Speichern; sinkt die Stimmung, bricht ein Aufstand los – die Aufständischen gehen auf den Herrn los, geben besiegt
 * auf (statt zu sterben), und sind alle besiegt, ist er niedergeschlagen; erlassene Steuern beenden ihn, strenges Recht verhindert ihn.
 * Erlasse nur gekrönt und einmal am Tag; der Heerbann kommt aus den Lehensdörfern und geht nach seinem Tag heim; Spione wirken auf das
 * Reich (Pläne, Sabotage, Gerüchte) – oder werden gefasst, dann ist Krieg.
 */
final class ReignGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAXES =
            ModGameTests.TEST_FUNCTIONS.register("reign_taxes", () -> ReignGameTests::taxes);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> UPRISING =
            ModGameTests.TEST_FUNCTIONS.register("reign_uprising", () -> ReignGameTests::uprising);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DECREES =
            ModGameTests.TEST_FUNCTIONS.register("reign_decrees", () -> ReignGameTests::decrees);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEVY =
            ModGameTests.TEST_FUNCTIONS.register("reign_levy", () -> ReignGameTests::levy);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPIES =
            ModGameTests.TEST_FUNCTIONS.register("reign_spies", () -> ReignGameTests::spies);

    private ReignGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        for (var test : List.of(TAXES, UPRISING, DECREES, LEVY, SPIES)) {
            Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(KingdomsAtWar.id(test.getId().getPath()));
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TownGameTests.TOWN, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Herr (im Überlebensmodus) mit seiner Siedlung und ihren Bürgern. */
    private record Setup(ServerPlayer lord, Town town, List<CitizenEntity> citizens, List<ServerPlayer> others) {}

    private static Setup setup(GameTestHelper helper, String name, Profession... professions) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        TownGameTests.clearTowns(server);
        ServerPlayer lord = player(helper, name);
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(6, 1, 9)));
        lord.teleportTo(level, at.x, at.y, at.z, java.util.Set.of(), 180.0f, 0.0f, true);
        Town town = Town.found(lord.getUUID(), name, "Steuerheim", Level.OVERWORLD, helper.absolutePos(new BlockPos(6, 1, 4)), level.getGameTime());
        Towns.of(server).add(town);
        Towns.of(server).save(server);
        List<CitizenEntity> citizens = new ArrayList<>();
        for (Profession profession : professions) {
            CitizenEntity citizen = TownManager.spawnCitizen(level, town, profession);
            helper.assertTrue(citizen != null, "Bürger nicht erschienen");
            citizens.add(citizen);
        }
        // jeder hat ein Bett (weit draußen, nie geladen): Wer keins hat, murrt seit 1.0 Beta 17 – hier geht es nur um die Herrschaft
        for (int i = 0; i * 2 < professions.length; i++) {
            town.addBuilding(new Town.Building(BuildingType.HOUSE, town.banner().offset(20000 + 100 * i, 0, 0), Rotation.NONE, 0));
        }
        TownManager.assignHomes(level, town);
        return new Setup(lord, town, citizens, new ArrayList<>());
    }

    /** Ein Spieler im Überlebensmodus (verwundbar, bezahlt mit Münzen). */
    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.getAbilities().invulnerable = false;
        player.getAbilities().instabuild = false;
        player.getAbilities().mayfly = false;
        player.getAbilities().flying = false;
        return player;
    }

    private static void cleanup(GameTestHelper helper, Setup setup) {
        MinecraftServer server = helper.getLevel().getServer();
        Reign.forget(server, setup.town().id());
        TownGameTests.clearTowns(server);
        List<ServerPlayer> players = new ArrayList<>(setup.others());
        players.add(setup.lord());
        for (ServerPlayer player : players) {
            if (server.getPlayerList().getPlayer(player.getUUID()) != null) {
                server.getPlayerList().remove(player);
            }
        }
    }

    /** Ein neuer Morgen für die Herrschaft (vor {@code days} Tagen zuletzt abgerechnet). */
    private static void morning(GameTestHelper helper, Rule rule, int days) {
        rule.setDay(Reign.day(helper.getLevel().getServer()) - days);
        Reign.tick(helper.getLevel().getServer().overworld());
    }

    // =====================================================================================
    // Steuern
    // =====================================================================================

    /**
     * Gerechte Steuern bringen jeden Morgen 2 Bronze je Bürger, ohne die Stimmung zu ändern; hohe drücken sie; nur der Herr setzt sie
     * fest (auch aus dem Fenster); einnehmen gibt das Geld; die Kasse fasst eine Woche, nachgerechnet werden höchstens sieben Tage;
     * Speichern und Laden; das Fenster zeigt die Herrschaft nur dem Herrn.
     */
    private static void taxes(GameTestHelper helper) {
        Setup s = setup(helper, "reign-anna", Profession.BUILDER, Profession.BUILDER, Profession.BUILDER, Profession.BUILDER,
                Profession.BUILDER, Profession.BUILDER);
        try {
            MinecraftServer server = helper.getLevel().getServer();
            Town town = s.town();
            ServerPlayer lord = s.lord();
            ServerPlayer guest = player(helper, "reign-gast");
            s.others().add(guest);
            Rule rule = Reign.rule(server, town.id());
            helper.assertValueEqual(rule.tax(), Tax.NONE, "Steuer zu Beginn");
            helper.assertValueEqual(rule.mood(), Reign.START_MOOD, "Stimmung zu Beginn");
            helper.assertTrue(!Reign.setTax(guest, town, Tax.FAIR.ordinal()).success(), "Ein Gast setzt die Steuern fest");
            helper.assertTrue(Reign.setTax(lord, town, Tax.FAIR.ordinal()).success(), "Gerechte Steuern");
            morning(helper, rule, 1);
            helper.assertValueEqual(rule.day(), Reign.day(server), "Der Tag ist nicht abgerechnet");
            helper.assertValueEqual(rule.treasury(), 12, "Gerechte Steuern von sechs Bürgern");
            helper.assertValueEqual(rule.mood(), Reign.START_MOOD, "Gerechte Steuern ändern die Stimmung");
            // derselbe Tag wird nicht zweimal abgerechnet
            Reign.tick(server.overworld());
            helper.assertValueEqual(rule.treasury(), 12, "Zweimal am selben Tag");
            // hohe Steuern: mehr Geld, weniger Stimmung
            helper.assertTrue(Reign.setTax(lord, town, Tax.HIGH.ordinal()).success(), "Hohe Steuern");
            morning(helper, rule, 1);
            helper.assertValueEqual(rule.treasury(), 30, "Hohe Steuern dazu");
            helper.assertValueEqual(rule.mood(), Reign.START_MOOD - 3, "Hohe Steuern drücken die Stimmung");
            // einnehmen
            int before = Coins.total(lord);
            helper.assertTrue(Reign.collect(lord, town).success(), "Einnehmen");
            helper.assertValueEqual(Coins.total(lord), before + 30, "Das Geld ist nicht im Beutel");
            helper.assertValueEqual(rule.treasury(), 0, "Die Kasse ist nicht leer");
            helper.assertTrue(!Reign.collect(lord, town).success(), "Aus der leeren Kasse eingenommen");
            helper.assertTrue(!Reign.collect(guest, town).success(), "Ein Gast nimmt ein");
            // die Kasse fasst eine Woche
            int capacity = Reign.capacity(town, rule);
            helper.assertValueEqual(capacity, Math.max(81, Reign.TREASURY_DAYS * 18), "Was die Kasse fasst");
            rule.setTreasury(capacity - 5);
            morning(helper, rule, 1);
            helper.assertValueEqual(rule.treasury(), capacity, "Die Kasse läuft über");
            // nach langer Zeit: höchstens sieben Tage
            rule.setTreasury(0);
            rule.setMood(Reign.START_MOOD);
            morning(helper, rule, 30);
            helper.assertValueEqual(rule.treasury(), Math.min(capacity, 7 * 18), "Mehr als sieben Tage nachgerechnet");
            helper.assertValueEqual(rule.mood(), Reign.START_MOOD - 7 * 3, "Stimmung nach sieben Tagen");
            // Speichern und Laden
            var tag = ReignState.CODEC.encodeStart(NbtOps.INSTANCE, ReignState.of(server)).getOrThrow();
            ReignState copy = ReignState.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
            Rule loaded = copy.ruleIfPresent(town.id());
            helper.assertTrue(loaded != null && loaded.tax() == Tax.HIGH && loaded.mood() == rule.mood() && loaded.treasury() == rule.treasury()
                    && loaded.day() == rule.day(), "Die Herrschaft geht beim Speichern verloren");
            // das Fenster: der Herr sieht die Herrschaft, ein Gast nicht
            TownView view = TownView.of(lord, town);
            helper.assertTrue(view.reign().isPresent(), "Der Herr sieht die Herrschaft nicht");
            helper.assertValueEqual(view.reign().get().tax(), Tax.HIGH.ordinal(), "Steuer im Fenster");
            helper.assertValueEqual(view.reign().get().taxes(), 18, "Steuern am Tag im Fenster");
            helper.assertValueEqual(view.reign().get().mood(), rule.mood(), "Stimmung im Fenster");
            helper.assertTrue(TownView.of(guest, town).reign().isEmpty(), "Ein Gast sieht die Herrschaft");
            // aus dem Fenster (am Banner)
            TownActions.handle(lord, town.banner(), TownActions.TAX, Tax.LOW.ordinal(), "");
            helper.assertValueEqual(rule.tax(), Tax.LOW, "Steuer aus dem Fenster");
            helper.succeed();
        } finally {
            cleanup(helper, s);
        }
    }

    // =====================================================================================
    // Aufstand
    // =====================================================================================

    /**
     * Erdrückende Steuern bei mieser Stimmung: Am Morgen erheben sich zwei der sechs Bürger mit Werkzeug und Fackel, Steuern fließen
     * keine; sie gehen auf den Herrn los. Besiegt geben sie auf (statt zu sterben), der Herr kann ihnen dann nichts mehr tun; sind beide
     * besiegt, ist der Aufstand niedergeschlagen. Ein neuer Aufstand endet, wenn der Herr die Steuern erlässt; strenges Recht verhindert ihn.
     */
    private static void uprising(GameTestHelper helper) {
        Setup s = setup(helper, "reign-bero", Profession.FARMER, Profession.FARMER, Profession.LUMBERJACK, Profession.MERCHANT,
                Profession.INNKEEPER, Profession.MINER);
        List<CitizenEntity> rebels = new ArrayList<>();
        try {
            ServerLevel level = helper.getLevel();
            MinecraftServer server = level.getServer();
            Town town = s.town();
            ServerPlayer lord = s.lord();
            Rule rule = Reign.rule(server, town.id());
            rule.setTax(Tax.CRUSHING);
            rule.setMood(0);
            morning(helper, rule, 1);
            helper.assertTrue(rule.rising(), "Kein Aufstand bei Stimmung 0");
            helper.assertValueEqual(rule.rebels().size(), 2, "So viele Aufständische");
            for (CitizenEntity citizen : s.citizens()) {
                if (citizen.isRebel()) {
                    rebels.add(citizen);
                    helper.assertTrue(!citizen.getMainHandItem().isEmpty(), "Ein Aufständischer ohne Waffe");
                }
            }
            helper.assertValueEqual(rebels.size(), 2, "Aufständische unter den Bürgern");
            helper.assertValueEqual(Reign.income(town, rule), 0, "Steuern im Aufstand");
            long shown = TownView.of(lord, town).residents().stream().filter(r -> r.state() == 5).count();
            helper.assertValueEqual(shown, 2L, "Im Fenster stehen nicht zwei Aufständische");
            helper.assertTrue(Reign.oppressor(server, rebels.get(0), lord), "Der Herr ist kein Ziel der Aufständischen");
        } catch (RuntimeException e) {
            cleanup(helper, s);
            throw e;
        }
        helper.runBeforeTestEnd(() -> cleanup(helper, s));
        // sie gehen auf den Herrn los – dann wird niedergeschlagen
        helper.succeedWhen(() -> {
            helper.assertTrue(rebels.stream().anyMatch(r -> r.getTarget() == s.lord()), "Die Aufständischen gehen nicht auf den Herrn los");
            quell(helper, s, rebels);
            cleanup(helper, s);
        });
    }

    private static void quell(GameTestHelper helper, Setup s, List<CitizenEntity> rebels) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        Town town = s.town();
        ServerPlayer lord = s.lord();
        Rule rule = Reign.rule(server, town.id());
        // der erste wird besiegt: Er gibt auf und lebt
        CitizenEntity first = rebels.get(0);
        first.hurtServer(level, level.damageSources().playerAttack(lord), 100.0f);
        helper.assertTrue(first.isAlive() && first.hasSurrendered(), "Der Besiegte gibt nicht auf");
        helper.assertTrue(first.getHealth() >= first.getMaxHealth() * 0.3f - 0.01f, "Der Besiegte ist zu schwer verwundet");
        helper.assertTrue(first.getMainHandItem().isEmpty(), "Der Besiegte hält noch seine Waffe");
        float health = first.getHealth();
        helper.assertTrue(!first.hurtServer(level, level.damageSources().playerAttack(lord), 5.0f) && first.getHealth() == health,
                "Der Herr schlägt einen Besiegten");
        helper.assertTrue(rule.rising(), "Der Aufstand endet zu früh");
        // der zweite auch: niedergeschlagen
        rebels.get(1).hurtServer(level, level.damageSources().playerAttack(lord), 100.0f);
        helper.assertTrue(!rule.rising(), "Der Aufstand ist nicht niedergeschlagen");
        helper.assertTrue(rule.mood() >= Reign.QUELLED_MOOD, "Stimmung nach dem Aufstand");
        for (CitizenEntity citizen : s.citizens()) {
            helper.assertValueEqual(citizen.rebelState(), 0, "Ein Bürger ist noch im Aufstand");
            helper.assertTrue(citizen.isAlive() && citizen.getHealth() == citizen.getMaxHealth(), "Ein Bürger ist nicht wieder bei Kräften");
        }
        // ein neuer Aufstand – der Herr erlässt die Steuern
        rule.setMood(5);
        helper.assertTrue(Reign.forceUprising(level, town), "Kein zweiter Aufstand");
        helper.assertTrue(rule.rising(), "Kein zweiter Aufstand");
        helper.assertTrue(Reign.setTax(lord, town, Tax.NONE.ordinal()).success(), "Steuern erlassen");
        helper.assertTrue(!rule.rising(), "Erlassene Steuern beenden den Aufstand nicht");
        helper.assertValueEqual(rule.mood(), 5 + Reign.APPEASED_BONUS, "Stimmung nach dem Erlass der Steuern");
        for (CitizenEntity citizen : s.citizens()) {
            helper.assertValueEqual(citizen.rebelState(), 0, "Ein Bürger legt die Waffen nicht nieder");
        }
        // strenges Recht: kein Aufstand, wie schlecht die Stimmung auch ist
        Coronation.crownForTests(server, town, true);
        rule.setDecree(Decree.HARSH_LAW, Reign.day(server) - 5);
        rule.setTax(Tax.CRUSHING);
        rule.setMood(0);
        helper.assertValueEqual(Reign.uprisingChance(town, rule), 0, "Aufstand trotz strengen Rechts");
        morning(helper, rule, 1);
        helper.assertTrue(!rule.rising(), "Aufstand trotz strengen Rechts");
    }

    // =====================================================================================
    // Erlasse
    // =====================================================================================

    /**
     * Nur gekrönt und nur einmal am Tag; Marktrecht bringt ein Viertel mehr Steuern und Rabatt im eigenen Land; Festtage nur mit Geld in
     * der Kasse (und sie kosten jeden Tag); Wehrpflicht vergrößert den Heerbann; aufheben.
     */
    private static void decrees(GameTestHelper helper) {
        Setup s = setup(helper, "reign-cora", Profession.BUILDER, Profession.BUILDER, Profession.BUILDER, Profession.BUILDER);
        try {
            MinecraftServer server = helper.getLevel().getServer();
            Town town = s.town();
            ServerPlayer lord = s.lord();
            Rule rule = Reign.rule(server, town.id());
            helper.assertTrue(!Reign.setDecree(lord, town, Decree.MARKET.ordinal()).success(), "Ein Erlass ohne Krone");
            Coronation.crownForTests(server, town, true);
            rule.setTax(Tax.FAIR);
            helper.assertValueEqual(Reign.taxes(town, rule), 8, "Steuern ohne Marktrecht");
            helper.assertTrue(Reign.setDecree(lord, town, Decree.MARKET.ordinal()).success(), "Marktrecht");
            helper.assertValueEqual(rule.decree(), Decree.MARKET, "Marktrecht gilt nicht");
            helper.assertValueEqual(Reign.taxes(town, rule), 10, "Marktrecht bringt ein Viertel mehr");
            helper.assertValueEqual(Reign.marketBonus(server, town), Reign.MARKET_RABATT, "Kein Rabatt mit Marktrecht");
            helper.assertTrue(!Reign.setDecree(lord, town, Decree.CORVEE.ordinal()).success(), "Zweimal am Tag ein Erlass");
            // am nächsten Tag: Festtage brauchen Geld in der Kasse
            rule.setDecree(Decree.MARKET, Reign.day(server) - 1);
            helper.assertTrue(!Reign.setDecree(lord, town, Decree.FEAST.ordinal()).success(), "Festtage mit leerer Kasse");
            rule.setTreasury(20);
            helper.assertTrue(Reign.setDecree(lord, town, Decree.FEAST.ordinal()).success(), "Festtage");
            helper.assertValueEqual(Reign.marketBonus(server, town), 0, "Rabatt ohne Marktrecht");
            int mood = rule.mood();
            morning(helper, rule, 1);
            helper.assertValueEqual(rule.mood(), Math.min(100, mood + Decree.FEAST.mood()), "Festtage heben die Stimmung nicht");
            helper.assertValueEqual(rule.treasury(), 20 + 8 - Reign.FEAST_COST, "Was die Festtage kosten");
            // ist die Kasse leer, enden sie
            rule.setTreasury(0);
            rule.setTax(Tax.NONE);
            morning(helper, rule, 1);
            helper.assertValueEqual(rule.decree(), Decree.NONE, "Festtage ohne Geld");
            // Wehrpflicht: drei Mann je Dorf
            rule.setFiefs(2, helper.getLevel().getGameTime());
            helper.assertValueEqual(Reign.levySize(rule), 4, "Heerbann ohne Wehrpflicht");
            rule.setDecree(Decree.CONSCRIPTION, Reign.day(server) - 1);
            helper.assertValueEqual(Reign.levySize(rule), 6, "Heerbann mit Wehrpflicht");
            helper.assertTrue(Reign.corvee(server, town) == false, "Frondienst ohne Erlass");
            // aufheben
            helper.assertTrue(Reign.setDecree(lord, town, Decree.NONE.ordinal()).success(), "Aufheben");
            helper.assertValueEqual(rule.decree(), Decree.NONE, "Nicht aufgehoben");
            // ohne Krone gilt kein Erlass (die Wirkung fragt danach)
            rule.setDecree(Decree.CORVEE, Reign.day(server) - 1);
            helper.assertTrue(Reign.corvee(server, town), "Frondienst gilt nicht");
            Coronation.crownForTests(server, town, false);
            helper.assertTrue(!Reign.corvee(server, town), "Frondienst ohne Krone");
            helper.succeed();
        } finally {
            cleanup(helper, s);
        }
    }

    // =====================================================================================
    // Heerbann
    // =====================================================================================

    /** Aus zwei Lehensdörfern kommen vier Mann, folgen dem Herrn, kommen erst nach drei Tagen wieder und gehen nach ihrem Tag heim. */
    private static void levy(GameTestHelper helper) {
        Setup s = setup(helper, "reign-dirk");
        List<SoldierEntity> came = new ArrayList<>();
        try {
            ServerLevel level = helper.getLevel();
            MinecraftServer server = level.getServer();
            Town town = s.town();
            ServerPlayer lord = s.lord();
            Rule rule = Reign.rule(server, town.id());
            rule.setFiefs(0, level.getGameTime());
            helper.assertTrue(!Reign.levy(lord, town).success(), "Heerbann ohne Lehensdörfer");
            rule.setFiefs(2, level.getGameTime());
            helper.assertTrue(Reign.levy(lord, town).success(), "Heerbann");
            came.addAll(level.getEntitiesOfClass(SoldierEntity.class, new AABB(lord.blockPosition()).inflate(12.0), SoldierEntity::isLevy));
            helper.assertValueEqual(came.size(), 4, "So viele Mann");
            for (SoldierEntity soldier : came) {
                helper.assertTrue(soldier.isOwnedBy(lord), "Ein Mann des Heerbanns gehört nicht dem Herrn");
                helper.assertValueEqual(soldier.getMode(), SoldierEntity.MODE_FOLLOW, "Ein Mann folgt nicht");
            }
            helper.assertTrue(!Reign.levy(lord, town).success(), "Heerbann zweimal");
            helper.assertValueEqual(Reign.levyWait(server, rule), Reign.LEVY_COOLDOWN, "Wartezeit");
            // nach seinem Tag geht der erste heim
            came.get(0).setLevy(level.getGameTime());
        } catch (RuntimeException e) {
            cleanup(helper, s);
            throw e;
        }
        helper.runBeforeTestEnd(() -> {
            dismiss(came);
            cleanup(helper, s);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(came.get(0).isRemoved(), "Der Mann geht nicht heim");
            helper.assertTrue(!came.get(1).isRemoved(), "Ein anderer geht zu früh");
            dismiss(came);
            cleanup(helper, s);
        });
    }

    /** Die übrigen Männer des Heerbanns entlassen (aus dem Heer austragen und fort). */
    private static void dismiss(List<SoldierEntity> soldiers) {
        for (SoldierEntity soldier : soldiers) {
            if (!soldier.isRemoved()) {
                soldier.setOwner(null);
                soldier.discard();
            }
        }
    }

    // =====================================================================================
    // Spione
    // =====================================================================================

    /**
     * In ein bekanntes Reich: Ein Spion kostet 2 Silber, nur einer zur Zeit; Gerüchte machen den Frieden billiger, Pläne die Soldaten
     * stärker, Sabotage die Krieger schwächer; wer gefasst wird, bringt Krieg.
     */
    private static void spies(GameTestHelper helper) {
        Setup s = setup(helper, "reign-elsa");
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        RealmState state = RealmState.of(server.overworld());
        // ein großes Reich, das noch einen Herrscher hat und keinem gehört
        Realm realm = java.util.Arrays.stream(Realm.values()).filter(r -> !state.isConquered(r) && !state.isLordFallen(r)).findFirst()
                .orElse(Realm.values()[0]);
        boolean warBefore = state.atWar(realm, s.lord().getUUID());
        try {
            Town town = s.town();
            ServerPlayer lord = s.lord();
            Rule rule = Reign.rule(server, town.id());
            helper.assertTrue(!Reign.spy(lord, town, realm.id(), Mission.RUMOURS.ordinal()).success(), "Spion in ein unbekanntes Reich");
            lord.setData(ModAttachments.REALMS_SEEN, List.of(realm.id()));
            helper.assertTrue(Reign.spyTargets(lord).contains(realm), "Das Reich ist kein Ziel");
            helper.assertTrue(!Reign.spy(lord, town, realm.id(), Mission.RUMOURS.ordinal()).success(), "Spion ohne Geld");
            Coins.give(lord, Reign.SPY_COST);
            helper.assertTrue(Reign.spy(lord, town, realm.id(), Mission.RUMOURS.ordinal()).success(), "Spion");
            helper.assertValueEqual(Coins.total(lord), 0, "Der Spion war umsonst");
            helper.assertTrue(rule.spy() != null, "Kein Spion unterwegs");
            Coins.give(lord, Reign.SPY_COST);
            helper.assertTrue(!Reign.spy(lord, town, realm.id(), Mission.PLANS.ordinal()).success(), "Zwei Spione zugleich");
            // Gerüchte: Frieden ein Drittel billiger
            int price = Diplomacy.peacePrice(level, realm);
            helper.assertTrue(Reign.finishSpy(server.overworld(), town, Outcome.SUCCESS), "Der Spion kommt nicht zurück");
            helper.assertTrue(Reign.rumoured(level, realm, lord.getUUID()), "Keine Gerüchte");
            helper.assertValueEqual(Reign.peacePrice(level, realm, lord.getUUID()), price - price / 3, "Frieden nicht billiger");
            helper.assertTrue(rule.report() != null && rule.report().outcome() == Outcome.SUCCESS, "Kein Bericht");
            // Pläne: die Soldaten treffen härter
            helper.assertTrue(Reign.spy(lord, town, realm.id(), Mission.PLANS.ordinal()).success(), "Spion für die Pläne");
            Reign.finishSpy(server.overworld(), town, Outcome.SUCCESS);
            helper.assertValueEqual(Reign.intelBonus(level, realm, lord.getUUID()), Reign.INTEL_BONUS, "Pläne wirken nicht");
            // Sabotage: die Krieger schlagen schwächer zu, kein Nachschub
            Coins.give(lord, Reign.SPY_COST);
            helper.assertTrue(Reign.spy(lord, town, realm.id(), Mission.SABOTAGE.ordinal()).success(), "Saboteur");
            Reign.finishSpy(server.overworld(), town, Outcome.SUCCESS);
            helper.assertValueEqual(Reign.sabotage(level, realm), Reign.SABOTAGE_WEAKNESS, "Sabotage wirkt nicht");
            helper.assertTrue(state.sabotaged(realm, level.getGameTime()), "Kein Nachschub-Stopp");
            // gefasst: Krieg
            Coins.give(lord, Reign.SPY_COST);
            helper.assertTrue(!warBefore && !state.atWar(realm, lord.getUUID()), "Schon zu Beginn Krieg");
            helper.assertTrue(Reign.spy(lord, town, realm.id(), Mission.PLANS.ordinal()).success(), "Noch ein Spion");
            Reign.finishSpy(server.overworld(), town, Outcome.CAUGHT);
            helper.assertTrue(state.atWar(realm, lord.getUUID()), "Gefasst und kein Krieg");
            helper.assertValueEqual(rule.report().outcome(), Outcome.CAUGHT, "Bericht vom Gefassten");
            // das Fenster zeigt das Ziel
            TownView view = TownView.of(lord, town);
            helper.assertTrue(view.reign().isPresent() && view.reign().get().targets().contains(realm.id()), "Das Ziel fehlt im Fenster");
            helper.succeed();
        } finally {
            // das Reich wieder wie vorher
            RealmState.Pact pact = state.pactIfPresent(realm, s.lord().getUUID());
            if (pact != null) {
                pact.setIntelUntil(0L);
                pact.setRumourUntil(0L);
            }
            state.setSabotagedUntil(realm, 0L);
            state.makePeace(realm, s.lord().getUUID());
            state.save(server.overworld());
            cleanup(helper, s);
        }
    }
}
