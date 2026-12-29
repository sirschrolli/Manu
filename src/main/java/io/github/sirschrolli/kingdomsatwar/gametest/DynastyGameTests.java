package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.block.SeatBlock;
import io.github.sirschrolli.kingdomsatwar.block.jail.JailLedgerBlock;
import io.github.sirschrolli.kingdomsatwar.bounty.Jail;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossHealth;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerLook;
import io.github.sirschrolli.kingdomsatwar.network.JailLedgerPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Jails;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Dynasty;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RulerHead;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Urteils (seit 2.0): Ein besiegter Herrscher stirbt nicht, er kniet; begnadigt behält er den Thron und zahlt Tribut, abgesetzt
 * geht er und kommt stärker wieder (oder ein Erbe), gefangen folgt er an der Kette in den Kerker, und sein Haus zahlt.
 */
final class DynastyGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KNEELS =
            ModGameTests.TEST_FUNCTIONS.register("dynasty_kneels", () -> DynastyGameTests::kneels);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PARDON =
            ModGameTests.TEST_FUNCTIONS.register("dynasty_pardon", () -> DynastyGameTests::pardon);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DEPOSE =
            ModGameTests.TEST_FUNCTIONS.register("dynasty_depose", () -> DynastyGameTests::depose);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CAPTURE =
            ModGameTests.TEST_FUNCTIONS.register("dynasty_capture", () -> DynastyGameTests::capture);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HEIRS =
            ModGameTests.TEST_FUNCTIONS.register("dynasty_heirs", () -> DynastyGameTests::heirs);

    private DynastyGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, KNEELS, "dynasty_kneels", 200);
        TownGameTests.own(event, PARDON, "dynasty_pardon", 300);
        TownGameTests.own(event, DEPOSE, "dynasty_depose", 400);
        TownGameTests.own(event, CAPTURE, "dynasty_capture", 400);
        TownGameTests.own(event, HEIRS, "dynasty_heirs", 40);
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Jeder Test nimmt ein eigenes Reich, damit sich keiner ins Gehege kommt. */
    private static Realm realm(int number) {
        return Realm.lesser(-770 - number, 660 + number, 0x2D0A5L + number);
    }

    private static ServerPlayer player(GameTestHelper helper, Vec3 at) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getInventory().clearContent();
        player.setGameMode(GameType.SURVIVAL);
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        return player;
    }

    private static RealmLordEntity lord(GameTestHelper helper, Realm realm, Vec3 at) {
        ServerLevel level = helper.getLevel();
        RealmLordEntity lord = (RealmLordEntity) ModEntities.REALM_WARRIORS.get(WarriorRole.LORD).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        lord.setRealm(realm);
        lord.setPersistenceRequired();
        lord.snapTo(at.x, at.y, at.z, 90.0f, 0.0f);
        level.addFreshEntity(lord);
        return lord;
    }

    private static Vec3 stand(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        return helper.absoluteVec(new Vec3(24.5, TownGameTests.ground(helper), 24.5));
    }

    /** Der letzte Hieb kommt vom Spieler. */
    private static void beat(GameTestHelper helper, RealmLordEntity lord, ServerPlayer player) {
        ServerLevel level = helper.getLevel();
        for (int i = 0; i < 60 && lord.fate() == RealmLordEntity.FREE; i++) {
            lord.interrupt(0);
            lord.damageCooldownTime = 0;
            lord.tickCount += 200;                                                                       // (er wehrt nicht jeden Hieb ab)
            lord.hurtServer(level, level.damageSources().playerAttack(player), 100000.0f);
        }
        helper.assertTrue(lord.fate() == RealmLordEntity.KNEELS && lord.isAlive() && !lord.isRemoved(), "Er kniet nicht: " + lord.fate());
    }

    // =====================================================================================

    private static void kneels(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 at = stand(helper);
        Realm realm = realm(1);
        RealmLordEntity lord = lord(helper, realm, at);
        ServerPlayer player = player(helper, at.add(3.0, 0.0, 0.0));
        RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(WarriorRole.FOOTMAN).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        man.setRealm(realm);
        man.snapTo(at.x, at.y, at.z + 4.0, 0.0f, 0.0f);
        level.addFreshEntity(man);
        helper.assertTrue(man.isIntruder(player), "Der Fußknecht hält den Spieler für einen Freund");
        beat(helper, lord, player);
        helper.assertTrue(!level.getEntitiesOfClass(ExperienceOrb.class, new AABB(lord.blockPosition()).inflate(6.0)).isEmpty() || player.totalExperience > 0, "Keine Erfahrung");
        helper.assertTrue(!man.isIntruder(player), "Die Waffen ruhen nicht");
        helper.assertTrue(!lord.hurtServer(level, level.damageSources().playerAttack(player), 50.0f), "Man kann ihn weiter schlagen");
        helper.assertTrue(player.getUUID().equals(lord.victor()) && RealmState.of(level).throne(realm).defeats == 1, "Der Sieger ist nicht vermerkt");
        helper.assertTrue(!RealmState.of(level).isLordFallen(realm), "Er gilt schon als gefallen, bevor das Urteil gesprochen ist");
        // ein Fremder darf nicht richten
        ServerPlayer other = player(helper, at.add(-3.0, 0.0, 0.0));
        helper.assertTrue(!Dynasty.mayJudge(level, other, lord) && Dynasty.mayJudge(level, player, lord), "Falscher Richter");
        helper.assertTrue(lord.interact(player, InteractionHand.MAIN_HAND, lord.position()).consumesAction(), "Kein Fenster");
        helper.runAfterDelay(80, () -> {
            helper.assertTrue("kniet".equals(lord.moveName()), "Er kniet nicht, sondern " + lord.moveName());
            helper.succeed();
        });
    }

    private static void pardon(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 at = stand(helper);
        Realm realm = realm(2);
        RealmLordEntity lord = lord(helper, realm, at);
        lord.setPost(BlockPos.containing(at), BlockPos.containing(at));
        ServerPlayer player = player(helper, at.add(3.0, 0.0, 0.0));
        RealmState state = RealmState.of(level);
        beat(helper, lord, player);
        helper.assertTrue(Dynasty.judge(level, player, lord, Dynasty.Verdict.PARDON), "Das Urteil gilt nicht");
        helper.assertTrue(!Dynasty.judge(level, player, lord, Dynasty.Verdict.DEPOSE), "Zwei Urteile über denselben");
        helper.assertTrue(!state.atWar(realm, player.getUUID()) && state.pact(realm, player.getUUID()).tributary() && !state.isLordFallen(realm), "Kein Friede, kein Tribut");
        helper.runAfterDelay(140, () -> {
            helper.assertTrue(lord.isAlive() && !lord.isRemoved() && lord.fate() == RealmLordEntity.FREE, "Er herrscht nicht weiter: " + lord.fate());
            helper.assertTrue(lord.getTarget() == null, "Er greift gleich wieder an");
            // manchmal bricht einer seinen Schwur
            RealmState.Throne throne = state.throne(realm);
            throne.plan = RealmState.Plan.OATH;
            throne.due = level.getGameTime() + 1000L;
            Dynasty.hasten(level, realm);
            helper.assertTrue(state.atWar(realm, player.getUUID()) && !state.pact(realm, player.getUUID()).tributary() && throne.grudge == 1, "Der Schwur ist nicht gebrochen");
            helper.succeed();
        });
    }

    private static void depose(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 at = stand(helper);
        Realm realm = realm(3);
        RealmLordEntity lord = lord(helper, realm, at);
        ServerPlayer player = player(helper, at.add(3.0, 0.0, 0.0));
        RealmState state = RealmState.of(level);
        beat(helper, lord, player);
        helper.assertTrue(Dynasty.judge(level, player, lord, Dynasty.Verdict.DEPOSE), "Das Urteil gilt nicht");
        RealmState.Throne throne = state.throne(realm);
        long wait = throne.due - level.getGameTime();
        helper.assertTrue(state.isLordFallen(realm) && throne.plan != RealmState.Plan.NONE && wait > 24000L * 3 && wait < 24000L * 8, "Kein Plan: " + throne.plan + " in " + wait);
        helper.runAfterDelay(240, () -> {
            helper.assertTrue(lord.isRemoved(), "Er ist noch da");
            throne.plan = RealmState.Plan.RETURN;
            Dynasty.hasten(level, realm);
            helper.assertTrue(!state.isLordFallen(realm) && throne.vacant && throne.grudge == 1 && throne.reign == 0 && state.atWar(realm, player.getUUID()), "Er kehrt nicht zurück");
            // beim nächsten Mal ein Erbe
            throne.plan = RealmState.Plan.HEIR;
            throne.due = level.getGameTime();
            Dynasty.hasten(level, realm);
            helper.assertTrue(throne.reign == 1 && !state.ruler(realm).equals(realm.ruler()), "Kein Erbe: " + state.ruler(realm).getString());
            // der Stärkere hat mehr Leben
            RealmLordEntity strong = lord(helper, realm, at);
            // (die Leiste fasst nur 1.024; was er wirklich aushält, rechnet BossHealth)
            double life = BossHealth.designed(strong);
            strong.setHead(1, 2);
            helper.assertTrue(Math.abs(BossHealth.designed(strong) - life * 1.3) < 1.0 && strong.getHealth() == strong.getMaxHealth(), "Er ist nicht stärker: " + BossHealth.designed(strong));
            helper.assertTrue(strong.rulerName().equals(state.ruler(realm)), "Falscher Name");
            helper.succeed();
        });
    }

    private static void capture(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 at = stand(helper);
        Realm realm = realm(4);
        RealmLordEntity lord = lord(helper, realm, at);
        ServerPlayer player = player(helper, at.add(3.0, 0.0, 0.0));
        RealmState state = RealmState.of(level);
        beat(helper, lord, player);
        helper.assertTrue(Dynasty.judge(level, player, lord, Dynasty.Verdict.CAPTURE), "Das Urteil gilt nicht");
        helper.assertTrue(lord.fate() == RealmLordEntity.BOUND && lord.isLeashed() && lord.getLeashHolder() == player, "Er ist nicht an der Kette");
        helper.assertTrue(state.throne(realm).fate == RealmState.Fate.CAPTIVE, "Der Thron weiß nichts davon");
        Vec3 away = at.add(8.0, 0.0, 6.0);
        player.snapTo(away.x, away.y, away.z, 0.0f, 0.0f);
        BlockPos ledger = BlockPos.containing(at.add(8.0, 0.0, 9.0));
        BlockPos bunk = BlockPos.containing(at.add(11.0, 0.0, 6.0));
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(lord.distanceTo(player) < 7.0, "Er folgt nicht: " + lord.distanceTo(player));
            level.setBlockAndUpdate(ledger, Jails.JAIL_LEDGER.get().defaultBlockState().setValue(JailLedgerBlock.FACING, Direction.NORTH));
            level.setBlockAndUpdate(bunk, Jails.PRISON_BUNK.get().defaultBlockState().setValue(SeatBlock.FACING, Direction.WEST));
            helper.assertValueEqual(Jail.deliver(player, ledger), 1, "Er kommt nicht in den Kerker");
        });
        helper.runAfterDelay(160, () -> {
            helper.assertTrue(lord.fate() == RealmLordEntity.JAILED && lord.getVehicle() instanceof SeatEntity && "gebunden_sitzt".equals(lord.moveName()),
                    "Er sitzt nicht auf der Pritsche: " + lord.fate() + ", " + lord.moveName());
            JailLedgerPayload book = JailLedgerPayload.of(level, ledger);
            helper.assertTrue(book.prisoners().size() == 1 && book.prisoners().getFirst().kind() == JailLedgerPayload.LORD && !book.prisoners().getFirst().offered()
                    && RulerHead.byKey(book.prisoners().getFirst().lord()).equals(lord.head()), "Das Kerkerbuch stimmt nicht: " + book.prisoners());
            lord.devJailedAt(level.getGameTime() - Jail.OFFER_DELAY);
            helper.assertTrue(JailLedgerPayload.of(level, ledger).prisoners().getFirst().offered(), "Nach einem Tag kein Angebot");
            int coins = Coins.total(player);
            Dynasty.ransomed(level, player, lord);
            helper.assertValueEqual(Coins.total(player) - coins, Dynasty.ransom(realm), "Lösegeld");
            RealmState.Throne throne = state.throne(realm);
            helper.assertTrue(lord.isRemoved() && throne.fate == RealmState.Fate.REIGNS && throne.vacant && !state.isLordFallen(realm) && !state.atWar(realm, player.getUUID()),
                    "Er ist nicht frei: " + throne.fate);
            helper.succeed();
        });
    }

    /** Hundert Erben: jeder heißt anders als sein Vorgänger, und die Kennung findet jeden wieder. */
    private static void heirs(GameTestHelper helper) {
        Set<RulerLook> looks = new HashSet<>();
        for (Realm realm : new Realm[] {Realm.EISENMARK, Realm.RABENSTEIN, Realm.DORNFELS, Realm.SILBERAU, realm(5), realm(6)}) {
            RulerHead before = RulerHead.first(realm);
            helper.assertTrue(before.name().equals(realm.ruler()) && before.look() == RulerLook.of(realm), "Der erste ist nicht der erste: " + realm.id());
            for (int i = 1; i <= RulerHead.LAST; i++) {
                RulerHead heir = new RulerHead(realm, i);
                helper.assertTrue(!heir.name().equals(before.name()), realm.id() + ": zweimal derselbe Name");
                helper.assertTrue(!heir.great() && !heir.look().great(), realm.id() + ": Der Erbe sieht aus wie der große Herrscher");
                helper.assertTrue(RulerHead.byKey(heir.key()).equals(heir), "Kennung " + heir.key());
                looks.add(heir.look());
                before = heir;
            }
        }
        helper.assertValueEqual(looks.size(), 4, "Kampfarten der Erben");
        helper.succeed();
    }
}
