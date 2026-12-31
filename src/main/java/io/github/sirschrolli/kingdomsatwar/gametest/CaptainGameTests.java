package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.CaptainMind;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopOrder;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.war.Courage;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.war.captain.Captain;
import io.github.sirschrolli.kingdomsatwar.war.captain.CaptainBadge;
import io.github.sirschrolli.kingdomsatwar.war.captain.CaptainDeals;
import io.github.sirschrolli.kingdomsatwar.war.captain.CaptainKit;
import io.github.sirschrolli.kingdomsatwar.war.captain.CaptainTestAccess;
import io.github.sirschrolli.kingdomsatwar.war.captain.Captains;
import io.github.sirschrolli.kingdomsatwar.war.captain.Flaw;
import io.github.sirschrolli.kingdomsatwar.war.captain.Quirk;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Hauptleute mit Namen, Mut und Angst (seit 2.0, Teil 10): Jede Schwäche wirkt, jeder entkommt und kehrt zurück, jeder lässt sich anwerben – und ohne Hauptmann laufen sie. */
final class CaptainGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROSTER = test("captain_roster", CaptainGameTests::roster);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KITS = test("captain_kits", CaptainGameTests::kits);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FLIGHT = test("captain_flight", CaptainGameTests::flight);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WOUNDS = test("captain_flaw_wounds", CaptainGameTests::wounds);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GREED = test("captain_flaw_gold", CaptainGameTests::greed);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TEMPER = test("captain_flaw_temper", CaptainGameTests::temper);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DUEL = test("captain_duel", CaptainGameTests::duel);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HIRED = test("captain_hired", CaptainGameTests::hired);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROUT = test("courage_rout", CaptainGameTests::rout);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BANNER = test("courage_banner", CaptainGameTests::banner);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OWN = test("courage_own", CaptainGameTests::own);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DRUM = test("courage_drum", CaptainGameTests::drum);

    private CaptainGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> run) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> run);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, ROSTER, "captain_roster", 100);
        TownGameTests.own(event, KITS, "captain_kits", 60);
        TownGameTests.own(event, FLIGHT, "captain_flight", 500);
        TownGameTests.own(event, WOUNDS, "captain_flaw_wounds", 100);
        TownGameTests.own(event, GREED, "captain_flaw_gold", 300);
        TownGameTests.own(event, TEMPER, "captain_flaw_temper", 200);
        TownGameTests.own(event, DUEL, "captain_duel", 400);
        TownGameTests.own(event, HIRED, "captain_hired", 200);
        TownGameTests.own(event, ROUT, "courage_rout", 300);
        TownGameTests.own(event, BANNER, "courage_banner", 200);
        TownGameTests.own(event, OWN, "courage_own", 200);
        TownGameTests.own(event, DRUM, "courage_drum", 200);
    }

    private static Vec3 at(GameTestHelper helper, double x, double z) {
        return helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
    }

    private static RealmWarriorEntity man(GameTestHelper helper, WarriorRole role, Vec3 at) {
        ServerLevel level = helper.getLevel();
        RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(role).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        man.setRealm(Realm.SILBERAU);
        RealmState.of(level).hush(Realm.SILBERAU, 0L);
        man.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        man.finalizeSpawn(level, level.getCurrentDifficultyAt(man.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
        man.setPersistenceRequired();
        man.confine(24.0);
        level.addFreshEntity(man);
        return man;
    }

    private static Captain put(GameTestHelper helper, RealmWarriorEntity man, Quirk quirk, Flaw flaw, CaptainKit kit, int rank) {
        return CaptainTestAccess.put(helper.getLevel(), man, "Probe" + man.getId(), false, quirk, flaw, kit, rank, 0, 7);
    }

    /** Er hält viel aus (unverwundbar darf er nicht sein: Wen man nicht treffen kann, den greift niemand an). */
    private static void tough(ServerPlayer player) {
        player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000.0);
        player.setHealth(1000.0f);
    }

    private static void clear(GameTestHelper helper, Captain captain, ServerPlayer player) {
        CaptainTestAccess.forget(helper.getLevel(), captain);
        if (player != null) {
            Fix11WesenGameTests.leave(player);
        }
    }

    private static float hit(ServerLevel level, Mob victim, DamageSource source, float amount) {
        float before = victim.getHealth();
        victim.damageCooldownTime = 0;
        victim.setInvulnerableTime(0);
        victim.hurtServer(level, source, amount);
        return before - victim.getHealth();
    }

    /** Jedes Reich hat seine Hauptleute, alle verschieden; wer am Tor steht, bekommt einen Namen und behält ihn über das Speichern. */
    private static void roster(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        CaptainTestAccess.fill(level, Realm.SILBERAU);
        List<Captain> men = Captains.serving(level, Realm.SILBERAU);
        helper.assertTrue(men.size() == Captains.size(Realm.SILBERAU), men.size() + " Hauptleute statt " + Captains.size(Realm.SILBERAU));
        helper.assertTrue(men.stream().map(Captain::quirk).distinct().count() == men.size(), "Zwei haben dieselbe Eigenart");
        helper.assertTrue(men.stream().map(Captain::name).distinct().count() == men.size(), "Zwei heißen gleich");
        RealmWarriorEntity guard = man(helper, WarriorRole.CAPTAIN, at(helper, 24.5, 24.5));
        guard.setPost(guard.blockPosition(), guard.blockPosition());
        ModGameTests.await(helper, () -> guard.captainId() != null, 40, () -> "Der Hauptmann am Tor hat keinen Namen", () -> {
            Captain captain = Captains.byId(level, guard.captainId());
            helper.assertTrue(captain != null && captain.status() == Captain.Status.FIELD && captain.isBorneBy(guard.getUUID()), "Das Verzeichnis kennt ihn nicht");
            CaptainBadge badge = guard.badge();
            helper.assertTrue(badge != null && badge.name().equals(captain.name()) && guard.mind() != null, "Man sieht ihm seinen Namen nicht an");
            float want = 130.0f * (1.0f + 0.1f * (captain.level() - 1) + (captain.quirk() == Quirk.BEAR ? 0.35f : 0.0f));
            helper.assertTrue(Math.abs(guard.getMaxHealth() - want) < 0.5f, "Leben " + guard.getMaxHealth() + " statt " + want);
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            guard.saveWithoutId(out);
            CompoundTag tag = out.buildResult();
            RealmWarriorEntity again = ModEntities.REALM_WARRIORS.get(WarriorRole.CAPTAIN).get().create(level, EntitySpawnReason.LOAD);
            again.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
            helper.assertTrue(captain.id().equals(again.captainId()) && again.badge() != null && again.mind() != null, "Nach dem Laden ist er namenlos");
            helper.assertTrue(Math.abs(again.getMaxHealth() - want) < 0.5f && Math.abs(again.getHealth() - guard.getHealth()) < 0.5f, "Nach dem Laden stimmt sein Leben nicht: " + again.getHealth());
            guard.discard();
            helper.assertTrue(captain.status() == Captain.Status.READY, "Zieht er ab, ist er nicht wieder auf der Burg: " + captain.status());
            helper.succeed();
        });
    }

    /** Jede Waffe: Er kann seine Hiebe, den Befehl – und wer eine Hand frei hat, das Horn. */
    private static void kits(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        List<Captain> made = new ArrayList<>();
        for (CaptainKit kit : CaptainKit.values()) {
            RealmWarriorEntity man = man(helper, WarriorRole.CAPTAIN, at(helper, 12.5 + kit.ordinal() * 5, 24.5));
            made.add(put(helper, man, Quirk.IRON, Flaw.REAR, kit, 1 + kit.ordinal() * 2));
            helper.assertTrue(man.fighter() != null && man.fighter().command() != null, kit + ": führt niemanden");
            helper.assertTrue(man.fighter().knows("befehl") && man.fighter().knows("flieht") && man.fighter().knows("jubelt"), kit + ": Es fehlt eine Bewegung");
            helper.assertTrue(man.fighter().knows("blaest") == kit.horn(), kit + ": Horn");
            helper.assertTrue(man.fighter().start(level, "befehl"), kit + ": gibt keinen Befehl");
            helper.assertTrue(!man.getMainHandItem().isEmpty(), kit + ": keine Waffe");
        }
        made.forEach(captain -> CaptainTestAccess.forget(level, captain));
        helper.succeed();
    }

    /** Schwer verwundet läuft er; wer ihn laufen lässt, trifft ihn stärker wieder, mit einer Narbe. */
    private static void flight(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        RealmWarriorEntity man = man(helper, WarriorRole.CAPTAIN, at(helper, 24.5, 24.5));
        Captain captain = put(helper, man, Quirk.WALL, Flaw.REAR, CaptainKit.LONG, 2);
        ServerPlayer player = Fix11WesenGameTests.player(helper, "kaw-hauptmann1", at(helper, 24.5, 21.0), 0.0f);
        tough(player);
        man.setHealth(man.getMaxHealth() * 0.2f);
        man.mind().flee(level, player);
        Vec3 from = man.position();
        helper.runAfterDelay(30, () -> helper.assertTrue(man.isRemoved() || man.mind().flees() && man.position().distanceTo(from) > 3.0,
                "Er läuft nicht: " + man.position().distanceTo(from) + ", Befehl " + (man.fighter().order() == null ? "keiner" : man.fighter().order().kind())));
        helper.runAfterDelay(60, () -> player.teleportTo(player.getX() - 40.0, player.getY(), player.getZ()));
        ModGameTests.await(helper, man::isRemoved, 300, () -> "Er verschwindet nicht", () -> {
            helper.assertTrue(captain.status() == Captain.Status.HEALING && captain.scars() != 0, "Er heilt nicht: " + captain.status() + ", Narben " + captain.scars());
            helper.assertTrue(captain.remembers(player.getUUID()) != null && captain.remembers(player.getUUID()).grudge(), "Er hat ihn vergessen");
            CaptainTestAccess.heal(level, captain);
            helper.assertTrue(captain.status() == Captain.Status.READY && captain.level() == 3, "Er kommt nicht stärker zurück: " + captain.status() + ", Stufe " + captain.level());
            clear(helper, captain, player);
            helper.succeed();
        });
    }

    /** Rückenwunde und Angst vor Feuer: Dort trifft es ihn härter, und wer es merkt, weiß Bescheid. */
    private static void wounds(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = Fix11WesenGameTests.player(helper, "kaw-hauptmann2", at(helper, 24.5, 22.5), 0.0f);
        tough(player);
        RealmWarriorEntity rear = man(helper, WarriorRole.CAPTAIN, at(helper, 24.5, 24.5));
        rear.setNoAi(true);
        Captain one = put(helper, rear, Quirk.WALL, Flaw.REAR, CaptainKit.LONG, 1);
        rear.setYRot(180.0f);                                                               // (er blickt zum Spieler)
        rear.setYBodyRot(180.0f);
        DamageSource blade = level.damageSources().playerAttack(player);
        float front = rear.mind().harm(level, blade, 10.0f);
        rear.setYRot(0.0f);
        rear.setYBodyRot(0.0f);
        float back = rear.mind().harm(level, blade, 10.0f);
        helper.assertTrue(front == 10.0f && back > 17.0f, "Von vorn " + front + ", von hinten " + back);
        helper.assertTrue(one.remembers(player.getUUID()) != null && one.remembers(player.getUUID()).flaw(), "Der Spieler hat es nicht gemerkt");
        RealmWarriorEntity fire = man(helper, WarriorRole.CAPTAIN, at(helper, 28.5, 24.5));
        Captain two = put(helper, fire, Quirk.WALL, Flaw.FIRE, CaptainKit.LONG, 1);
        float burns = fire.mind().harm(level, level.damageSources().onFire(), 10.0f);
        float cuts = fire.mind().harm(level, blade, 10.0f);
        helper.assertTrue(burns > 15.0f && cuts == 10.0f, "Feuer " + burns + ", Klinge " + cuts);
        fire.setTarget(player);
        fire.igniteForSeconds(5.0f);
        ModGameTests.await(helper, () -> fire.fighter().plays("taumelt"), 40, () -> "Er brennt und bleibt ruhig: " + fire.fighter().moveName(), () -> {
            CaptainTestAccess.forget(level, two);
            clear(helper, one, player);
            helper.succeed();
        });
    }

    /** Goldgier: Mitten im Kampf bückt er sich nach einer Münze. */
    private static void greed(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = Fix11WesenGameTests.player(helper, "kaw-hauptmann3", at(helper, 24.5, 18.5), 0.0f);
        tough(player);
        RealmWarriorEntity man = man(helper, WarriorRole.CAPTAIN, at(helper, 24.5, 26.5));
        Captain captain = put(helper, man, Quirk.WALL, Flaw.GOLD, CaptainKit.LONG, 1);
        man.setTarget(player);
        Vec3 spot = at(helper, 28.5, 28.5);
        ItemEntity coin = new ItemEntity(level, spot.x, spot.y + 0.2, spot.z, new ItemStack(ModItems.GOLD_COIN.get()));
        coin.setThrower(player);
        coin.setPickUpDelay(200);
        coin.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(coin);
        ModGameTests.await(helper, () -> !coin.isAlive(), 200, () -> "Er lässt die Münze liegen (Abstand " + man.distanceTo(coin) + ", Befehl "
                + (man.fighter().order() == null ? "keiner" : man.fighter().order().kind()) + ", " + man.fighter().moveName() + ")", () -> {
            helper.assertTrue(captain.remembers(player.getUUID()) != null && captain.remembers(player.getUUID()).flaw(), "Der Spieler kennt seine Schwäche nicht");
            clear(helper, captain, player);
            helper.succeed();
        });
    }

    /** Jähzorn: Ein Pfeil, und er rennt dem Schützen allein hinterher. */
    private static void temper(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = Fix11WesenGameTests.player(helper, "kaw-hauptmann4", at(helper, 24.5, 14.5), 0.0f);
        tough(player);
        RealmWarriorEntity man = man(helper, WarriorRole.CAPTAIN, at(helper, 24.5, 30.5));
        Captain captain = put(helper, man, Quirk.WALL, Flaw.TEMPER, CaptainKit.GREAT, 1);
        Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
        arrow.setPos(man.getX(), man.getEyeY(), man.getZ() - 2.0);
        helper.assertTrue(hit(level, man, level.damageSources().arrow(arrow, player), 4.0f) >= 0.0f, "");
        helper.assertTrue(man.getTarget() == player, "Er sieht den Schützen nicht");
        double off = man.distanceTo(player);
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(man.distanceTo(player) < off - 4.0, "Er läuft ihm nicht nach: " + man.distanceTo(player) + " statt " + off + "; Ziel " + man.getTarget()
                    + ", Bewegung " + man.fighter().moveName() + ", Befehl " + (man.fighter().order() == null ? "keiner" : man.fighter().order().kind()) + ", rast " + man.mind().rages() + ", Weg "
                    + man.getNavigation().isInProgress() + ", Krieg " + RealmState.of(level).atWar(Realm.SILBERAU, player.getUUID()));
            helper.assertTrue(captain.remembers(player.getUUID()).flaw(), "Der Spieler kennt seine Schwäche nicht");
            clear(helper, captain, player);
            helper.succeed();
        });
    }

    /** Zweikampf: Seine Leute bilden den Kreis und halten still; wer davonläuft, hat sie alle am Hals; wer gewinnt, vor dem kniet er. */
    private static void duel(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = Fix11WesenGameTests.player(helper, "kaw-hauptmann5", at(helper, 24.5, 20.5), 0.0f);
        tough(player);
        RealmWarriorEntity man = man(helper, WarriorRole.CAPTAIN, at(helper, 24.5, 27.5));
        Captain captain = put(helper, man, Quirk.DUEL, Flaw.REAR, CaptainKit.LONG, 1);
        List<RealmWarriorEntity> men = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            men.add(man(helper, WarriorRole.FOOTMAN, at(helper, 20.5 + i * 2, 31.5)));
        }
        man.setTarget(player);
        men.forEach(m -> m.setTarget(player));
        man.mind().duelWith(level, player);
        helper.runAfterDelay(90, () -> {
            helper.assertTrue(man.mind().duels(), "Der Zweikampf ist schon vorbei");
            long ring = men.stream().filter(m -> m.fighter().order() != null && m.fighter().order().kind() == TroopOrder.Kind.RING).count();
            double nearest = men.stream().mapToDouble(m -> m.position().subtract(man.mind().ring()).horizontalDistance()).min().orElse(0.0);
            helper.assertTrue(ring == 5 && nearest > CaptainMind.RING - 3.0, ring + " stehen im Kreis, der nächste " + nearest + " Blöcke von der Mitte");
            man.setHealth(man.getMaxHealth() * 0.1f);
        });
        ModGameTests.await(helper, man::hasYielded, 160, () -> "Er ergibt sich nicht (Leben " + man.getHealth() + ")", () -> {
            helper.assertTrue(player.getUUID().equals(man.victor()), "Er kniet vor dem Falschen");
            helper.assertTrue(men.stream().filter(m -> m.courage().panics()).count() >= 4, "Seine Leute kämpfen weiter");
            clear(helper, captain, player);
            helper.succeed();
        });
    }

    /** In Dienst genommen: Er kostet, was er sagt, behält Namen und Eigenart und dient dem Spieler. */
    private static void hired(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = Fix11WesenGameTests.player(helper, "kaw-hauptmann6", at(helper, 24.5, 22.5), 0.0f);
        RealmWarriorEntity man = man(helper, WarriorRole.CAPTAIN, at(helper, 24.5, 25.5));
        Captain captain = put(helper, man, Quirk.WALL, Flaw.REAR, CaptainKit.LONG, 3);
        man.yieldTo(level, player);
        helper.assertTrue(man.hasYielded() && !player.getInventory().contains(new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.Envoys.PAROLE.get())), "Er gibt sein Ehrenwort ungefragt");
        helper.assertTrue(CaptainDeals.hire(level, player, man, captain) == null && man.hasYielded(), "Er dient umsonst");
        Coins.give(player, captain.price() + 5);
        int before = Coins.total(player);
        SoldierEntity soldier = CaptainDeals.hire(level, player, man, captain);
        helper.assertTrue(soldier != null && man.isRemoved(), "Er tritt nicht in Dienst");
        helper.assertTrue(before - Coins.total(player) == captain.price(), "Er kostet " + (before - Coins.total(player)) + " statt " + captain.price());
        helper.assertTrue(soldier.getSoldierType() == SoldierType.CAPTAIN && soldier.quirk() == Quirk.WALL && soldier.isOwnedBy(player), "Er ist nicht mehr er selbst");
        helper.assertTrue(captain.status() == Captain.Status.HIRED && player.getUUID().equals(captain.lord()), "Das Verzeichnis weiß nichts davon");
        SoldierEntity mate = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        Vec3 by = at(helper, 26.5, 25.5);
        mate.snapTo(by.x, by.y, by.z, 0.0f, 0.0f);
        mate.setOwner(player);
        level.addFreshEntity(mate);
        ModGameTests.await(helper, () -> mate.ledBy().contains(Quirk.WALL), 60, () -> "Seine Eigenart hilft den anderen nicht", () -> {
            soldier.discard();
            mate.discard();
            clear(helper, captain, player);
            helper.succeed();
        });
    }

    /** Fällt der Hauptmann, laufen die meisten davon. */
    private static void rout(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = Fix11WesenGameTests.player(helper, "kaw-hauptmann7", at(helper, 24.5, 18.5), 0.0f);
        tough(player);
        RealmWarriorEntity man = man(helper, WarriorRole.CAPTAIN, at(helper, 24.5, 28.5));
        List<RealmWarriorEntity> men = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            men.add(man(helper, i % 2 == 0 ? WarriorRole.FOOTMAN : WarriorRole.ARCHER, at(helper, 18.5 + i * 2, 27.5)));
        }
        men.forEach(m -> m.setTarget(player));
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(men.stream().noneMatch(m -> m.courage().panics()), "Sie laufen schon vorher");
            man.setHealth(1.0f);
            hit(level, man, level.damageSources().genericKill(), 1000.0f);
        });
        double[] first = new double[6];
        helper.runAfterDelay(28, () -> {
            helper.assertTrue(!man.isAlive(), "Der Hauptmann lebt noch");
            long run = men.stream().filter(m -> m.courage().panics()).count();
            helper.assertTrue(run >= 4, "Nur " + run + " von 6 laufen davon, Mut " + men.stream().map(m -> Math.round(m.courage().value())).toList());
            for (int i = 0; i < 6; i++) {
                first[i] = men.get(i).distanceTo(player);
            }
        });
        helper.runAfterDelay(70, () -> {
            int away = 0;
            for (int i = 0; i < 6; i++) {
                away += men.get(i).isRemoved() || men.get(i).distanceTo(player) > first[i] + 3.0 ? 1 : 0;
            }
            helper.assertTrue(away >= 4 && men.stream().filter(m -> !m.isRemoved() && m.isPanicking()).count() >= 3, "Nur " + away + " kommen vom Fleck");
            Fix11WesenGameTests.leave(player);
            helper.succeed();
        });
    }

    /** Wo ein Banner weht, weicht keiner. */
    private static void banner(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = Fix11WesenGameTests.player(helper, "kaw-hauptmann8", at(helper, 24.5, 16.5), 0.0f);
        tough(player);
        RealmWarriorEntity banner = man(helper, WarriorRole.BANNERMAN, at(helper, 24.5, 30.5));
        RealmWarriorEntity man = man(helper, WarriorRole.FOOTMAN, at(helper, 26.5, 28.5));
        man.setTarget(player);
        banner.setTarget(player);
        ModGameTests.await(helper, () -> man.fighter().inspired(level), 120, () -> "Das Banner macht ihm keinen Mut", () -> helper.runAfterDelay(22, () -> {
            man.courage().lose(level, 500.0f, player.position());
            helper.assertTrue(man.courage().value() < Courage.BREAKS && !man.courage().panics(), "Er läuft trotz Banner (Mut " + man.courage().value() + ")");
            Fix11WesenGameTests.leave(player);
            helper.succeed();
        }));
    }

    /** Die Kriegstrommel: Ein Schlag, und sie stehen wieder; solange sie wirkt, läuft keiner. */
    private static void drum(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = Fix11WesenGameTests.player(helper, "kaw-hauptmann10", at(helper, 24.5, 12.5), 0.0f);
        List<SoldierEntity> men = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            SoldierEntity soldier = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(level, EntitySpawnReason.MOB_SUMMONED);
            Vec3 stand = at(helper, 20.5 + i * 3, 24.5);
            soldier.snapTo(stand.x, stand.y, stand.z, 0.0f, 0.0f);
            soldier.setOwner(player);
            soldier.setMode(SoldierEntity.MODE_HOLD, soldier.blockPosition());
            level.addFreshEntity(soldier);
            men.add(soldier);
        }
        net.minecraft.core.BlockPos spot = net.minecraft.core.BlockPos.containing(at(helper, 24.5, 16.5));
        var drum = io.github.sirschrolli.kingdomsatwar.registry.Camps.WAR_DRUM.get();
        level.setBlockAndUpdate(spot, drum.defaultBlockState());
        helper.runAfterDelay(5, () -> {
            men.forEach(man -> man.courage().lose(level, 500.0f, man.position().add(3.0, 0.0, 0.0)));
            helper.assertTrue(men.stream().allMatch(man -> man.courage().panics()), "Sie haben keine Angst");
            int heard = io.github.sirschrolli.kingdomsatwar.war.WarDrumBlock.beat(level, spot, level.getBlockState(spot), player);
            helper.assertTrue(heard == 3 && men.stream().noneMatch(man -> man.courage().panics()), heard + " hören die Trommel, es laufen noch "
                    + men.stream().filter(man -> man.courage().panics()).count());
            helper.assertTrue(!men.getFirst().courage().lose(level, 500.0f, player.position()), "Er läuft trotz Trommel");
            helper.assertTrue(level.getBlockState(spot).getValue(io.github.sirschrolli.kingdomsatwar.war.WarDrumBlock.SOUNDS), "Sie klingt nicht nach");
        });
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(!level.getBlockState(spot).getValue(io.github.sirschrolli.kingdomsatwar.war.WarDrumBlock.SOUNDS), "Sie verklingt nicht");
            men.forEach(SoldierEntity::discard);
            Fix11WesenGameTests.leave(player);
            helper.succeed();
        });
    }

    /** Auch die eigenen Soldaten haben Angst; der Ruf ihres Herrn holt sie zurück. */
    private static void own(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = Fix11WesenGameTests.player(helper, "kaw-hauptmann9", at(helper, 24.5, 12.5), 0.0f);
        SoldierEntity soldier = ModEntities.SOLDIERS.get(SoldierType.SWORDSMAN).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        Vec3 stand = at(helper, 24.5, 32.5);
        soldier.snapTo(stand.x, stand.y, stand.z, 0.0f, 0.0f);
        soldier.setOwner(player);
        soldier.setMode(SoldierEntity.MODE_HOLD, soldier.blockPosition());
        level.addFreshEntity(soldier);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(soldier.courage().lose(level, 500.0f, stand.add(3.0, 0.0, 0.0)) && soldier.courage().panics(), "Er hat keine Angst");
        });
        helper.runAfterDelay(35, () -> {
            helper.assertTrue(soldier.position().distanceTo(stand) > 2.5, "Er läuft nicht: " + soldier.position().distanceTo(stand));
            helper.assertTrue(Courage.rally(level, player, 60.0, 45.0f) == 1 && !soldier.courage().panics(), "Der Ruf erreicht ihn nicht");
            soldier.discard();
            Fix11WesenGameTests.leave(player);
            helper.succeed();
        });
    }
}
