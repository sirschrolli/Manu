package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerAttack;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerAttacks;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerLook;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerTimes;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Herrscher (seit 2.0): Jede ihrer Attacken trifft, jede Marke darin gehört zu ihrer Bewegung, ein ganzer Kampf läuft bis in die
 * zweite Phase, Abwehr und Ausweichen bleiben selten und nur von vorn, und auf dem Thron sitzt man ruhig.
 */
final class RulerGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DATA =
            ModGameTests.TEST_FUNCTIONS.register("ruler_data", () -> RulerGameTests::data);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HARALD =
            ModGameTests.TEST_FUNCTIONS.register("ruler_attacks_harald", () -> helper -> attacks(helper, RulerLook.HARALD));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MORWEN =
            ModGameTests.TEST_FUNCTIONS.register("ruler_attacks_morwen", () -> helper -> attacks(helper, RulerLook.MORWEN));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KASIMIR =
            ModGameTests.TEST_FUNCTIONS.register("ruler_attacks_kasimir", () -> helper -> attacks(helper, RulerLook.KASIMIR));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ANSGAR =
            ModGameTests.TEST_FUNCTIONS.register("ruler_attacks_ansgar", () -> helper -> attacks(helper, RulerLook.ANSGAR));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KNIGHT =
            ModGameTests.TEST_FUNCTIONS.register("ruler_attacks_knight", () -> helper -> attacks(helper, RulerLook.KNIGHT));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BRUTE =
            ModGameTests.TEST_FUNCTIONS.register("ruler_attacks_brute", () -> helper -> attacks(helper, RulerLook.BRUTE));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FENCER =
            ModGameTests.TEST_FUNCTIONS.register("ruler_attacks_fencer", () -> helper -> attacks(helper, RulerLook.FENCER));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FOX =
            ModGameTests.TEST_FUNCTIONS.register("ruler_attacks_fox", () -> helper -> attacks(helper, RulerLook.FOX));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FIGHT =
            ModGameTests.TEST_FUNCTIONS.register("ruler_fight", () -> helper -> fight(helper, List.of(RulerLook.HARALD, RulerLook.MORWEN, RulerLook.KASIMIR, RulerLook.ANSGAR)));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LORDS =
            ModGameTests.TEST_FUNCTIONS.register("lord_fight", () -> helper -> fight(helper, List.of(RulerLook.KNIGHT, RulerLook.BRUTE, RulerLook.FENCER, RulerLook.FOX)));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GUARD =
            ModGameTests.TEST_FUNCTIONS.register("ruler_guard", () -> RulerGameTests::guard);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> THRONE =
            ModGameTests.TEST_FUNCTIONS.register("ruler_throne", () -> RulerGameTests::throne);

    private RulerGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, DATA, "ruler_data", 40);
        TownGameTests.own(event, HARALD, "ruler_attacks_harald", 4200);
        TownGameTests.own(event, MORWEN, "ruler_attacks_morwen", 4200);
        TownGameTests.own(event, KASIMIR, "ruler_attacks_kasimir", 4200);
        TownGameTests.own(event, ANSGAR, "ruler_attacks_ansgar", 4200);
        TownGameTests.own(event, KNIGHT, "ruler_attacks_knight", 4200);
        TownGameTests.own(event, BRUTE, "ruler_attacks_brute", 4200);
        TownGameTests.own(event, FENCER, "ruler_attacks_fencer", 4200);
        TownGameTests.own(event, FOX, "ruler_attacks_fox", 4200);
        TownGameTests.own(event, FIGHT, "ruler_fight", 7000);
        TownGameTests.own(event, LORDS, "lord_fight", 7000);
        TownGameTests.own(event, GUARD, "ruler_guard", 60);
        TownGameTests.own(event, THRONE, "ruler_throne", 400);
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static Realm realm(RulerLook look) {
        for (Realm realm : Realm.values()) {
            if (realm.great() && RulerLook.of(realm) == look) {
                return realm;
            }
        }
        for (int i = 0; i < 4000; i++) {                                                     // sonst ein erzeugtes, dessen Herrscher so kämpft
            Realm realm = Realm.lesser(i % 61 - 30, i / 61 - 25, 0x5DEECE66DL + i);
            if (RulerLook.of(realm) == look) {
                return realm;
            }
        }
        throw new IllegalStateException("kein Reich für " + look);
    }

    private static RealmLordEntity lord(GameTestHelper helper, RulerLook look, Vec3 at, float yaw) {
        ServerLevel level = helper.getLevel();
        RealmLordEntity lord = (RealmLordEntity) ModEntities.REALM_WARRIORS.get(WarriorRole.LORD).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        lord.setRealm(realm(look));
        lord.setPersistenceRequired();
        turn(lord, at, yaw);
        level.addFreshEntity(lord);
        return lord;
    }

    private static void turn(Mob mob, Vec3 at, float yaw) {
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setDeltaMovement(Vec3.ZERO);
    }

    /** Ein Ritter, der sich nicht rührt und viel aushält. */
    private static Mob dummy(GameTestHelper helper, Vec3 at, double life) {
        ServerLevel level = helper.getLevel();
        Mob knight = ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(life);
        knight.setHealth((float) life);
        knight.setNoAi(true);
        knight.setPersistenceRequired();
        turn(knight, at, 90.0f);
        level.addFreshEntity(knight);
        return knight;
    }

    // =====================================================================================
    // Die Daten
    // =====================================================================================

    /** Hier trifft er unterwegs (wen er streift), nicht in einem bestimmten Augenblick. */
    private static final Set<String> RUNS = Set.of("rabenflug", "pfeilschritt", "rabenzug", "schildstoss", "sprungwirbel", "ansturm", "rempler", "fleche", "schattenschritt");

    /** Jede Attacke zeigt eine Bewegung, die es gibt; jede Wirkung hängt an einer Marke darin; jede Folge und jede Regung gibt es. */
    private static void data(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        for (RulerLook look : RulerLook.values()) {
            RulerTimes.Table table = look.moves();
            Set<String> names = new TreeSet<>();
            int[] count = new int[3];
            for (RulerAttack attack : RulerAttacks.of(look)) {
                String at = look.id() + "/" + attack.clip();
                if (!names.add(attack.clip())) {
                    problems.add(at + " doppelt");
                }
                if (!table.has(attack.clip())) {
                    problems.add(at + ": keine Bewegung");
                    continue;
                }
                RulerTimes.Move move = table.get(attack.clip());
                for (String mark : attack.marks()) {
                    if (move.at(mark).length == 0) {
                        problems.add(at + ": Marke " + mark + " fehlt in der Bewegung");
                    }
                }
                for (String mark : List.of("hit", "hook", "pull", "throw", "jump", "shoot", "smoke", "vanish")) {
                    if (move.at(mark).length > 0 && attack.effect(mark) == null && !RUNS.contains(attack.clip())) {
                        problems.add(at + ": Marke " + mark + " bewirkt nichts");
                    }
                    for (float time : move.at(mark)) {
                        if (time < 0.0f || time > move.ticks()) {
                            problems.add(at + ": Marke " + mark + " bei " + time + " außerhalb");
                        }
                    }
                }
                for (RulerAttack.Follow follow : attack.follows()) {
                    if (RulerAttacks.of(look).stream().noneMatch(a -> a.clip().equals(follow.clip()))) {
                        problems.add(at + ": Folge " + follow.clip() + " unbekannt");
                    }
                    if (follow.at() >= move.length()) {
                        problems.add(at + ": Folge " + follow.clip() + " nach dem Ende");
                    }
                }
                count[1] += attack.in(1) ? 1 : 0;
                count[2] += attack.in(2) ? 1 : 0;
            }
            if (look.great() ? names.size() < 19 || count[1] < 10 || count[2] < 10 : names.size() < 14 || count[1] < 8 || count[2] < 6) {
                problems.add(look.id() + ": nur " + names.size() + " Attacken (" + count[1] + " / " + count[2] + ")");
            }
            for (String clip : List.of("steht", "geht", "taumelt", "bruch", "faellt", "sitzt", "erhebt", "kniet", "droht", "siegt", "waffenspiel", "blockt",
                    "getroffen_vorn", "getroffen_hinten", "getroffen_links", "getroffen_rechts")) {
                if (!table.has(clip)) {
                    problems.add(look.id() + ": " + clip + " fehlt");
                }
            }
            if (look.evade() > 0.0f && !(table.has("ausweichen_l") && table.has("ausweichen_r2") && table.has("ausweichen_h"))) {
                problems.add(look.id() + ": weicht aus, kann es aber nicht zeigen");
            }
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    // =====================================================================================
    // Jede Attacke trifft
    // =====================================================================================

    /** Eine nach der anderen, gegen einen Ritter in dem Abstand, für den sie gedacht ist: Jede verletzt ihn, und danach kommt er wieder zur Ruhe. */
    private static void attacks(GameTestHelper helper, RulerLook look) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int y = TownGameTests.ground(helper);
        Vec3 stand = helper.absoluteVec(new Vec3(20.5, y, 24.5));
        float east = -90.0f;
        RealmLordEntity lord = lord(helper, look, stand, east);
        lord.confine(14.0);
        Mob foe = dummy(helper, stand.add(2.6, 0.0, 0.0), 1000.0);
        List<RulerAttack> all = RulerAttacks.of(look);
        List<String> problems = new ArrayList<>();
        int[] state = {-1, 0};
        helper.onEachTick(() -> {
            if (state[0] >= all.size()) {
                return;
            }
            boolean over = state[0] < 0;
            if (!over) {
                state[1]++;
                String clip = all.get(state[0]).clip();
                over = lord.moveName() == null || state[1] > 130;
                if (over) {
                    boolean quiet = clip.equals("wall") || clip.equals("parade") || clip.equals("sand");
                    if (!quiet && foe.getHealth() >= foe.getMaxHealth()) {
                        problems.add(clip + " trifft nicht (Abstand am Ende " + Math.round(lord.flat(foe) * 10.0) / 10.0 + ")");
                    }
                    if (state[1] > 130) {
                        problems.add(clip + " endet nicht: " + lord.moveName());
                    }
                }
            }
            if (!over) {
                return;
            }
            state[0]++;
            state[1] = 0;
            if (state[0] >= all.size()) {
                helper.assertTrue(problems.isEmpty(), look.id() + ": " + String.join("; ", problems));
                helper.succeed();
                return;
            }
            RulerAttack next = all.get(state[0]);
            lord.interrupt(400);                                                     // er wählt nichts selbst
            lord.forcePhase(next.in(1) ? 1 : 2);
            lord.setHealth(lord.getMaxHealth());
            turn(lord, stand, east);
            foe.setHealth(foe.getMaxHealth());
            foe.removeAllEffects();
            turn(foe, stand.add(distance(next), 0.0, 0.0), 90.0f);
            lord.setTarget(foe);
            lord.start(level, next);
        });
    }

    /** Ein guter Abstand für diese Attacke: der, in dem er sie am liebsten beginnt. */
    private static double distance(RulerAttack attack) {
        for (double d : new double[] {2.6, 3.4, 5.0, 7.0, 9.0}) {
            if (attack.wish(RulerAttacks.calm(d), 1) > 0.0 || attack.wish(RulerAttacks.calm(d), 2) > 0.0) {
                return d;
            }
        }
        return attack.clip().equals("kopfstoss") ? 1.6 : 2.4;
    }

    // =====================================================================================
    // Ein ganzer Kampf
    // =====================================================================================

    /** Gegen einen zähen Ritter: Er nutzt viele verschiedene Attacken, die Rüstung bricht, er taumelt – und er bleibt bei seinem Gegner. */
    private static void fight(GameTestHelper helper, List<RulerLook> looks) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int y = TownGameTests.ground(helper);
        RealmLordEntity[] lord = {null};
        Mob[] foe = {null};
        int[] state = {-1, 0};
        Set<String> seen = new TreeSet<>();
        boolean[] broke = {false, false};
        List<String> problems = new ArrayList<>();
        helper.onEachTick(() -> {
            if (state[0] >= looks.size()) {
                return;
            }
            state[1]++;
            if (lord[0] != null) {
                String move = lord[0].moveName();
                if (move != null) {
                    seen.add(move);
                }
                broke[0] |= lord[0].isBroken();
                broke[1] |= lord[0].isStaggered();
                foe[0].setHealth(foe[0].getMaxHealth());
                // der Ritter steht still, also schlägt der Test für ihn zu
                if (state[1] % 12 == 0 && lord[0].flat(foe[0]) < 5.0) {
                    lord[0].hurtServer(level, level.damageSources().mobAttack(foe[0]), 14.0f);
                }
                if (state[1] == 700) {
                    lord[0].setHealth(lord[0].getMaxHealth() * 0.45f);
                }
                if (state[1] < 1600) {
                    return;
                }
                String who = lord[0].look().id();
                Set<String> strikes = new TreeSet<>(seen);
                strikes.removeIf(clip -> RulerAttacks.of(lord[0].look()).stream().noneMatch(a -> a.clip().equals(clip)));
                if (strikes.size() < (lord[0].look().great() ? 10 : 8)) {
                    problems.add(who + " nutzt nur " + strikes);
                }
                if (!broke[0]) {
                    problems.add(who + ": die Rüstung bricht nicht");
                }
                if (!broke[1]) {
                    problems.add(who + " taumelt nie");
                }
                if (seen.stream().noneMatch(clip -> clip.startsWith("getroffen_"))) {
                    problems.add(who + " zuckt nie zusammen");
                }
                if (lord[0].flat(foe[0]) > 9.0) {
                    problems.add(who + " verliert seinen Gegner (" + Math.round(lord[0].flat(foe[0])) + " Blöcke)");
                }
                lord[0].discard();
                foe[0].discard();
            }
            state[0]++;
            state[1] = 0;
            seen.clear();
            broke[0] = false;
            broke[1] = false;
            if (state[0] >= looks.size()) {
                helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                helper.succeed();
                return;
            }
            Vec3 stand = helper.absoluteVec(new Vec3(24.5, y, 24.5));
            lord[0] = lord(helper, looks.get(state[0]), stand, -90.0f);
            lord[0].confine(20.0);
            foe[0] = dummy(helper, stand.add(4.0, 0.0, 0.0), 1000.0);
            lord[0].setTarget(foe[0]);
        });
    }

    // =====================================================================================
    // Abfangen und ausweichen
    // =====================================================================================

    /** Von vorn gelingt es ihm manchmal, von hinten nie, und nie zweimal kurz hintereinander. */
    private static void guard(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int y = TownGameTests.ground(helper);
        Vec3 stand = helper.absoluteVec(new Vec3(24.5, y, 24.5));
        Mob foe = dummy(helper, stand.add(2.4, 0.0, 0.0), 1000.0);
        List<String> problems = new ArrayList<>();
        for (RulerLook look : RulerLook.values()) {
            RealmLordEntity lord = lord(helper, look, stand, -90.0f);
            lord.setNoAi(true);
            int front = strikes(level, lord, foe, stand, -90.0f, 120, 200);
            int rear = strikes(level, lord, foe, stand, 90.0f, 60, 200);
            int quick = strikes(level, lord, foe, stand, -90.0f, 60, 5);
            double expected = 120.0 * (look.guard() + look.evade());
            if (front < expected * 0.35 || front > expected * 1.5 + 10.0) {
                problems.add(look.id() + " wehrt von vorn " + front + " von 120 ab");
            }
            if (rear > 0) {
                problems.add(look.id() + " wehrt von hinten " + rear + " ab");
            }
            if (quick > 60 * 5 / 44 + 60 * 5 / 95 + 3) {
                problems.add(look.id() + " wehrt zu oft hintereinander ab: " + quick);
            }
            lord.discard();
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /** So viele von {@code count} Schlägen (alle {@code gap} Ticks einer) fängt er ab. */
    private static int strikes(ServerLevel level, RealmLordEntity lord, Mob foe, Vec3 stand, float yaw, int count, int gap) {
        int avoided = 0;
        for (int i = 0; i < count; i++) {
            lord.tickCount += gap;
            lord.interrupt(0);
            lord.setHealth(lord.getMaxHealth());
            lord.damageCooldownTime = 0;
            turn(lord, stand, yaw);
            lord.setTarget(foe);
            float before = lord.getHealth();
            lord.hurtServer(level, level.damageSources().mobAttack(foe), 2.0f);
            avoided += lord.getHealth() >= before ? 1 : 0;
        }
        return avoided;
    }

    // =====================================================================================
    // Der Thron
    // =====================================================================================

    /** Er sitzt still auf der Treppe, auch wenn man ihn anstößt; kommt ein Feind, erhebt er sich und steht dann vor dem Thron. */
    private static void throne(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        int y = TownGameTests.ground(helper);
        BlockPos seat = helper.absolutePos(new BlockPos(24, y, 24));
        level.setBlock(seat, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        RealmLordEntity lord = lord(helper, RulerLook.MORWEN, Vec3.atBottomCenterOf(seat.south()), 0.0f);
        helper.assertTrue(lord.sitOn(level, seat, Direction.SOUTH), "setzt sich nicht");
        Vec3 at = lord.position();
        LivingEntity[] foe = {null};
        helper.startSequence().thenIdle(60).thenExecute(() -> {
            helper.assertTrue(lord.isSeated() && "sitzt".equals(lord.moveName()), "sitzt nicht mehr: " + lord.moveName());
            helper.assertTrue(lord.position().distanceTo(at) < 0.05, "rutscht vom Thron: " + lord.position().subtract(at));
            foe[0] = dummy(helper, Vec3.atBottomCenterOf(seat.south(6)), 1000.0);
            lord.setTarget(foe[0]);
        }).thenIdle(60).thenExecute(() -> {
            helper.assertTrue(!lord.isSeated(), "bleibt sitzen");
            helper.assertTrue(lord.getZ() > at.z + 0.4 && Math.abs(lord.getY() - seat.getY()) < 0.6, "steht nicht vor dem Thron: " + lord.position().subtract(at));
        }).thenSucceed();
    }
}
