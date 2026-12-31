package io.github.sirschrolli.kingdomsatwar.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.WarChariotEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.WarHoundEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerTimes;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopAct;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopArts;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopCommand;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopFighter;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopOrder;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopStyle;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopTimes;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Muster;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarLessons;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Truppen (seit 2.0): Jede Rolle hat ihre Bewegungen, jeder Angriff trifft, Schützen treffen aus der Ferne, der Schildwall hält nur
 * von vorn, der Heiler heilt, der Reiter kämpft zu Fuß weiter, und der Hauptmann lässt seine Leute antreten, vorrücken und stürmen.
 */
final class RealmTroopGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DATA =
            ModGameTests.TEST_FUNCTIONS.register("realm_troop_data", () -> RealmTroopGameTests::data);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLADES =
            ModGameTests.TEST_FUNCTIONS.register("realm_troop_blades", () -> helper -> attacks(helper, List.of(WarriorRole.FOOTMAN, WarriorRole.CAPTAIN, WarriorRole.GREATSWORD, WarriorRole.BERSERKER)));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> POLES =
            ModGameTests.TEST_FUNCTIONS.register("realm_troop_poles", () -> helper -> attacks(helper, List.of(WarriorRole.PIKEMAN, WarriorRole.HALBERDIER, WarriorRole.ASSASSIN, WarriorRole.SCOUT,
                    WarriorRole.BANNERMAN)));
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FAR =
            ModGameTests.TEST_FUNCTIONS.register("realm_troop_far", () -> RealmTroopGameTests::far);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FIGHT =
            ModGameTests.TEST_FUNCTIONS.register("realm_troop_fight", () -> RealmTroopGameTests::fight);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WALL =
            ModGameTests.TEST_FUNCTIONS.register("realm_troop_wall", () -> RealmTroopGameTests::wall);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HEALER =
            ModGameTests.TEST_FUNCTIONS.register("realm_troop_healer", () -> RealmTroopGameTests::healer);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RIDER =
            ModGameTests.TEST_FUNCTIONS.register("realm_troop_rider", () -> RealmTroopGameTests::rider);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CAPTAIN =
            ModGameTests.TEST_FUNCTIONS.register("realm_troop_captain", () -> RealmTroopGameTests::captain);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MUSTER =
            ModGameTests.TEST_FUNCTIONS.register("realm_troop_muster", () -> RealmTroopGameTests::muster);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HOUND =
            ModGameTests.TEST_FUNCTIONS.register("realm_troop_hound", () -> RealmTroopGameTests::hound);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHARIOT =
            ModGameTests.TEST_FUNCTIONS.register("realm_troop_chariot", () -> RealmTroopGameTests::chariot);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BEFORE =
            ModGameTests.TEST_FUNCTIONS.register("realm_troop_old_world", () -> RealmTroopGameTests::oldWorld);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ENVOY =
            ModGameTests.TEST_FUNCTIONS.register("realm_envoy_manners", () -> RealmTroopGameTests::envoy);

    private RealmTroopGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        TownGameTests.own(event, DATA, "realm_troop_data", 40);
        TownGameTests.own(event, BLADES, "realm_troop_blades", 5000);
        TownGameTests.own(event, POLES, "realm_troop_poles", 5000);
        TownGameTests.own(event, FAR, "realm_troop_far", 5000);
        TownGameTests.own(event, FIGHT, "realm_troop_fight", 9000);
        TownGameTests.own(event, WALL, "realm_troop_wall", 80);
        TownGameTests.own(event, HEALER, "realm_troop_healer", 400);
        TownGameTests.own(event, RIDER, "realm_troop_rider", 900);
        TownGameTests.own(event, CAPTAIN, "realm_troop_captain", 900);
        TownGameTests.own(event, MUSTER, "realm_troop_muster", 40);
        TownGameTests.own(event, HOUND, "realm_troop_hound", 1200);
        TownGameTests.own(event, CHARIOT, "realm_troop_chariot", 1800);
        TownGameTests.own(event, BEFORE, "realm_troop_old_world", 100);
        TownGameTests.own(event, ENVOY, "realm_envoy_manners", 2400);
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static RealmWarriorEntity troop(GameTestHelper helper, WarriorRole role, Vec3 at, float yaw) {
        ServerLevel level = helper.getLevel();
        RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(role).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        man.setRealm(Realm.EISENMARK);
        // (kniete in einem früheren Test der Herrscher von Eisenmark, ruhten hier noch die Waffen seiner Leute)
        io.github.sirschrolli.kingdomsatwar.war.RealmState.of(level).hush(Realm.EISENMARK, 0L);
        turn(man, at, yaw);
        man.finalizeSpawn(level, level.getCurrentDifficultyAt(man.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
        man.setPersistenceRequired();
        man.confine(26.0);
        level.addFreshEntityWithPassengers(man);
        return man;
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
    // Der Kriegshund
    // =====================================================================================

    /** Er springt seinen Gegner an, verbeißt sich und hält ihn fest; ein kräftiger Schlag schüttelt ihn ab; allein auf dem Posten legt er sich hin. */
    private static void hound(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        Vec3 stand = helper.absoluteVec(new Vec3(20.5, TownGameTests.ground(helper), 24.5));
        Mob foe = dummy(helper, stand.add(5.0, 0.0, 0.0), 1000.0);
        WarHoundEntity hound = (WarHoundEntity) troop(helper, WarriorRole.HOUND, stand, -90.0f);
        boolean[] seen = new boolean[4];
        helper.onEachTick(() -> {
            seen[0] |= hound.isLeaping();
            seen[1] |= hound.isHolding();
            if (foe.isAlive() && hound.getTarget() == null && !seen[2]) {
                hound.setTarget(foe);
            }
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(seen[0] && seen[1], "gesprungen " + seen[0] + ", verbissen " + seen[1]))
                .thenExecute(() -> {
                    helper.assertTrue(foe.getHealth() < 1000.0f, "der Biss tut nicht weh");
                    helper.assertTrue(foe.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS) || !hound.isHolding(), "wer ihn am Bein hat, läuft wie immer");
                    if (!hound.isHolding()) {
                        return;
                    }
                    hound.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(foe), 8.0f);
                    helper.assertFalse(hound.isHolding(), "ein kräftiger Schlag schüttelt ihn nicht ab");
                })
                .thenExecute(() -> {
                    seen[2] = true;
                    foe.discard();
                    hound.setTarget(null);
                    hound.setPost(net.minecraft.core.BlockPos.containing(stand), null);
                })
                .thenWaitUntil(() -> helper.assertTrue(hound.isLying(), "er legt sich auf dem Posten nicht hin"))
                .thenSucceed();
    }

    // =====================================================================================
    // Der Streitwagen
    // =====================================================================================

    /**
     * Lenker und Schütze steigen auf, die Rosse steigen, dann überrennt er seinen Gegner und rollt durch. Fällt der Lenker, greift der
     * Schütze nach den Zügeln; bricht der Wagen, kämpft er zu Fuß weiter. Ohne Besatzung gehen die Rosse durch, bis er zerbricht.
     */
    private static void chariot(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        Vec3 stand = helper.absoluteVec(new Vec3(8.5, TownGameTests.ground(helper), 24.5));
        WarChariotEntity wagon = (WarChariotEntity) troop(helper, WarriorRole.CHARIOT, stand, -90.0f);
        Mob foe = dummy(helper, stand.add(16.0, 0.0, 0.0), 4000.0);
        wagon.setTarget(foe);
        double[] best = {0.0, -100.0, 0.0};
        boolean[] saw = new boolean[2];
        RealmWarriorEntity[] crew = new RealmWarriorEntity[2];
        WarChariotEntity[] loose = new WarChariotEntity[1];
        helper.onEachTick(() -> {
            if (loose[0] != null && loose[0].getPassengers().isEmpty()) {
                best[2] = Math.max(best[2], loose[0].pace());
            }
            if (wagon.isAlive() && wagon.driver() != null) {
                best[0] = Math.max(best[0], wagon.pace());
                best[1] = Math.max(best[1], wagon.getX() - foe.getX());
                saw[0] |= wagon.actNumber() == WarChariotEntity.REAR;
                saw[1] |= wagon.overrun() > 0 && foe.getHealth() < foe.getMaxHealth();
            }
        });
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(wagon.getPassengers().size(), 2, "Leute auf dem Wagen");
                    for (int i = 0; i < 2; i++) {
                        crew[i] = (RealmWarriorEntity) wagon.getPassengers().get(i);
                        crew[i].confine(26.0);
                        helper.assertTrue(crew[i].realm() == Realm.EISENMARK && crew[i].getY() > wagon.getY() + 0.8, "er steht nicht auf dem Wagen: " + crew[i].role());
                    }
                    helper.assertTrue(wagon.driver() == crew[0] && crew[0].drives() && crew[1].role().archer() && !crew[1].drives(), "Lenker und Schütze sind vertauscht");
                })
                .thenWaitUntil(() -> helper.assertTrue(saw[0] && saw[1] && best[0] > 0.3 && best[1] > 3.0, "gestiegen " + saw[0] + ", überrannt " + saw[1] + ", höchstes Tempo "
                        + Math.round(best[0] * 100.0) / 100.0 + ", weiteste Fahrt hinter den Gegner " + Math.round(best[1] * 10.0) / 10.0 + ", steht bei " + helper.relativePos(wagon.blockPosition())))
                .thenExecute(() -> crew[0].kill(level))
                .thenWaitUntil(() -> helper.assertTrue(wagon.driver() == crew[1] && crew[1].drives(), "der Schütze greift nicht nach den Zügeln"))
                .thenExecuteAfter(20, () -> {
                    helper.assertTrue(wagon.isAlive(), "der Wagen bricht, obwohl noch einer die Zügel hält");
                    wagon.hurtServer(level, level.damageSources().generic(), 100000.0f);
                })
                .thenWaitUntil(() -> helper.assertTrue(wagon.isRemoved() && crew[1].isAlive() && !crew[1].isPassenger(), "nach dem Bruch: Wagen " + (wagon.isRemoved() ? "fort" : "noch da")
                        + ", Schütze " + (crew[1].isAlive() ? "lebt" : "tot")))
                .thenExecute(() -> {
                    helper.assertTrue(crew[1].getTarget() == foe || crew[1].getTarget() == null, "er greift einen anderen an");
                    crew[1].discard();
                    loose[0] = (WarChariotEntity) troop(helper, WarriorRole.CHARIOT, stand, -90.0f);
                    helper.runAfterDelay(5, () -> List.copyOf(loose[0].getPassengers()).forEach(Entity::discard));
                    helper.runAfterDelay(200, () -> {
                        helper.assertTrue(best[2] > 0.1, "ohne Lenker gehen die Rosse nicht durch (Tempo " + best[2] + ")");
                        helper.assertTrue(!loose[0].isAlive(), "ohne Lenker fährt er ewig weiter");
                        helper.succeed();
                    });
                });
    }

    // =====================================================================================
    // Der Gesandte
    // =====================================================================================

    /** Er verneigt sich vor dem, der hereinkommt, redet mit dem, der ihn anspricht, liest, wenn niemand etwas will, und erschrickt, wenn man ihn schlägt. */
    private static void envoy(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        Vec3 at = helper.absoluteVec(new Vec3(8.5, TownGameTests.ground(helper), 24.5));
        RealmEnvoyEntity envoy = io.github.sirschrolli.kingdomsatwar.registry.Envoys.REALM_ENVOY.get().create(level, EntitySpawnReason.COMMAND);
        envoy.setRealm(Realm.SILBERAU);
        envoy.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        envoy.setHome(BlockPos.containing(at));
        level.addFreshEntity(envoy);
        net.minecraft.server.level.ServerPlayer guest = helper.makeMockServerPlayerInLevel();
        guest.getAbilities().instabuild = false;
        guest.snapTo(at.x, at.y, at.z + 3.0, 180.0f, 0.0f);
        Set<Integer> seen = new TreeSet<>();
        int[] step = new int[1];
        helper.onEachTick(() -> seen.add(envoy.gesture()));
        helper.succeedWhen(() -> {
            if (step[0] == 0) {
                helper.assertTrue(seen.contains(RealmEnvoyEntity.BOWS), "er begrüßt niemanden");
                helper.assertTrue(envoy.gesture() == RealmEnvoyEntity.NONE, "er verneigt sich noch");
                seen.clear();
                envoy.interact(guest, net.minecraft.world.InteractionHand.MAIN_HAND, envoy.position());
                helper.assertTrue(envoy.gesture() >= RealmEnvoyEntity.TALKS && envoy.gesture() < RealmEnvoyEntity.READS, "er sagt nichts, wenn man ihn anspricht");
                step[0] = 1;
            }
            if (step[0] == 1) {
                helper.assertTrue(seen.size() >= 3 && !seen.contains(RealmEnvoyEntity.BOWS), "er redet nicht weiter: " + seen);
                guest.snapTo(at.x, at.y, at.z + 16.0, 180.0f, 0.0f);
                step[0] = 2;
            }
            helper.assertTrue(seen.contains(RealmEnvoyEntity.READS), "er liest nie in seiner Urkunde: " + seen);
            envoy.hurtServer(level, level.damageSources().generic(), 1.0f);
            helper.assertTrue(envoy.gesture() == RealmEnvoyEntity.STARTLED, "er erschrickt nicht");
            envoy.discard();
            guest.discard();
        });
    }

    // =====================================================================================
    // Welten von früher
    // =====================================================================================

    /** Burgwachen, wie sie 1.1.4 in die Welt schrieb: Sie bekommen die Werte von heute, und auf manchen Posten stehen gleich neue Truppen. */
    private static void oldWorld(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        Vec3 stand = helper.absoluteVec(new Vec3(8.5, TownGameTests.ground(helper), 24.5));
        BlockPos castle = BlockPos.containing(stand.add(10.0, 0.0, 0.0));
        Set<BlockPos> posts = new HashSet<>();
        for (int i = 0; i < 16; i++) {
            Vec3 at = stand.add(i % 4 * 2.0, 0.0, i / 4 * 2.0 - 4.0);
            RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(WarriorRole.FOOTMAN).get().create(level, EntitySpawnReason.MOB_SUMMONED);
            man.setRealm(Realm.RABENSTEIN);
            turn(man, at, 0.0f);
            man.setPost(BlockPos.containing(at), castle);
            man.finalizeSpawn(level, level.getCurrentDifficultyAt(man.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
            man.setPersistenceRequired();
            posts.add(BlockPos.containing(at));
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            man.saveWithoutId(out);
            CompoundTag tag = out.buildResult();
            tag.remove("Era");
            for (var entry : tag.getListOrEmpty("attributes")) {
                if (entry instanceof CompoundTag attribute && attribute.getStringOr("id", "").equals("minecraft:max_health")) {
                    attribute.putDouble("base", 30.0);
                }
            }
            tag.putFloat("Health", 30.0f);
            RealmWarriorEntity old = ModEntities.REALM_WARRIORS.get(WarriorRole.FOOTMAN).get().create(level, EntitySpawnReason.LOAD);
            old.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
            helper.assertTrue(Math.abs(old.getMaxHealth() - WarriorRole.FOOTMAN.health()) < 0.01 && old.getHealth() == old.getMaxHealth(),
                    "ein alter Fußknecht hat " + old.getHealth() + " von " + old.getMaxHealth() + " Leben");
            helper.assertTrue(old.realm() == Realm.RABENSTEIN && posts.contains(old.post()), "er vergisst sein Reich oder seinen Posten");
            old.setUUID(java.util.UUID.randomUUID());
            level.addFreshEntity(old);
        }
        helper.runAfterDelay(20, () -> {
            List<RealmWarriorEntity> men = level.getEntitiesOfClass(RealmWarriorEntity.class, new net.minecraft.world.phys.AABB(stand, stand).inflate(20.0), w -> w.isAlive());
            Set<WarriorRole> roles = new HashSet<>();
            for (RealmWarriorEntity man : men) {
                roles.add(man.role());
                helper.assertTrue(man.realm() == Realm.RABENSTEIN && posts.contains(man.post()) && castle.equals(man.castle()), man.role().id() + " steht ohne Posten da");
            }
            helper.assertValueEqual(men.size(), 16, "Wachen nach dem Laden");
            helper.assertTrue(roles.size() >= 2, "auf der alten Burg stehen nur " + roles);
            helper.succeed();
        });
    }

    // =====================================================================================
    // Die Daten
    // =====================================================================================

    /** Diese Marken sagen nur etwas über das Bild oder den Klang. */
    private static final Set<String> SILENT = Set.of("dash", "land", "reach", "ready", "clang", "pull");

    /** Jede Rolle kämpft mit den Bewegungen, die auch der Zeichner für sie kennt; jede Bewegung und jede Marke gibt es. */
    private static void data(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        JsonObject roles;
        try (var raw = RealmTroopGameTests.class.getResourceAsStream("/assets/kingdomsatwar/troop/troops.json")) {
            roles = JsonParser.parseReader(new InputStreamReader(raw, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("roles");
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
        for (WarriorRole role : WarriorRole.values()) {
            // jeder hat sein Ei im Kreativmodus und steht im Bestiarium und auf der Jagdliste
            if (!net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id(role.entityId() + "_spawn_egg"))) {
                problems.add(role.id() + ": kein Spawn-Ei");
            }
            for (String entry : List.of("bestiary/seen_", "hunt/kill_")) {
                if (io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.index().entry(entry + role.entityId()) == null) {
                    problems.add(role.id() + ": kein Fortschritt " + entry + role.entityId());
                }
            }
        }
        for (WarriorRole role : WarriorRole.values()) {
            if (role == WarriorRole.LORD || role.beast()) {
                continue;
            }
            TroopStyle style = TroopStyle.of(role);
            if (!roles.has(role.id()) || !roles.getAsJsonObject(role.id()).get("moves").getAsString().equals(style.kind())) {
                problems.add(role.id() + ": der Zeichner kennt die Rolle nicht oder nimmt andere Bewegungen als " + style.kind());
            }
            RulerTimes.Table table = TroopTimes.of(style.kind());
            Set<String> names = new TreeSet<>();
            for (TroopAct act : TroopArts.arts(role)) {
                String at = role.id() + "/" + act.clip();
                if (!names.add(act.clip())) {
                    problems.add(at + " doppelt");
                }
                if (!table.has(act.clip())) {
                    problems.add(at + ": keine Bewegung");
                    continue;
                }
                RulerTimes.Move move = table.get(act.clip());
                for (String mark : act.marks()) {
                    if (move.at(mark).length == 0) {
                        problems.add(at + ": Marke " + mark + " fehlt in der Bewegung");
                    }
                }
                for (String mark : List.of("hit", "hook", "throw", "jump", "shoot", "cast", "order", "beat", "roar", "heal", "horn", "plant", "click")) {
                    if (move.at(mark).length > 0 && !act.marks().contains(mark) && !SILENT.contains(mark)) {
                        problems.add(at + ": Marke " + mark + " bewirkt nichts");
                    }
                }
                for (TroopAct.Follow follow : act.follows()) {
                    if (TroopArts.arts(role).stream().noneMatch(a -> a.clip().equals(follow.clip()))) {
                        problems.add(at + ": Folge " + follow.clip() + " unbekannt");
                    }
                }
            }
            for (String clip : List.of("steht", "steht2", "geht", "geht2", "weicht2", "links2", "rechts2", "rennt", "taumelt", "faellt", "jubelt")) {
                if (!table.has(clip)) {
                    problems.add(role.id() + ": " + clip + " fehlt");
                }
            }
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    // =====================================================================================
    // Jeder Angriff trifft
    // =====================================================================================

    private record Try(WarriorRole role, TroopAct act) {}

    /** Einer nach dem anderen gegen einen Ritter in dem Abstand, für den er gedacht ist: Jeder verletzt ihn, und danach steht der Krieger wieder ruhig. */
    private static void attacks(GameTestHelper helper, List<WarriorRole> roles) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        Vec3 stand = helper.absoluteVec(new Vec3(20.5, TownGameTests.ground(helper), 24.5));
        List<Try> all = new ArrayList<>();
        for (WarriorRole role : roles) {
            for (TroopAct act : TroopArts.arts(role)) {
                if (TroopTimes.of(TroopStyle.of(role).kind()).get(act.clip()).at("hit").length > 0) {
                    all.add(new Try(role, act));
                }
            }
        }
        List<String> problems = new ArrayList<>();
        RealmWarriorEntity[] man = {null};
        Mob foe = dummy(helper, stand.add(2.0, 0.0, 0.0), 1000.0);
        int[] state = {-1, 0};
        helper.onEachTick(() -> {
            if (state[0] >= all.size()) {
                return;
            }
            boolean over = state[0] < 0;
            if (!over) {
                state[1]++;
                Try now = all.get(state[0]);
                TroopFighter fighter = man[0].fighter();
                over = fighter.moveName() == null || !fighter.moveName().equals(now.act.clip()) || state[1] > 90;
                if (over) {
                    if (foe.getHealth() >= foe.getMaxHealth()) {
                        problems.add(now.role.id() + "/" + now.act.clip() + " trifft nicht (Abstand am Ende " + Math.round(fighter.flat(foe) * 10.0) / 10.0 + ")");
                    }
                    if (state[1] > 90) {
                        problems.add(now.role.id() + "/" + now.act.clip() + " endet nicht");
                    }
                    man[0].discard();
                }
            }
            if (!over) {
                return;
            }
            state[0]++;
            state[1] = 0;
            if (state[0] >= all.size()) {
                helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                helper.succeed();
                return;
            }
            Try next = all.get(state[0]);
            foe.setHealth(foe.getMaxHealth());
            foe.removeAllEffects();
            foe.damageCooldownTime = 0;
            boolean brace = next.act.clip().equals("stemmt");
            double distance = next.act.clip().equals("wallstich") || next.act.clip().equals("konter") ? 1.7 : next.act.favourite();
            turn(foe, stand.add(distance, 0.0, 0.0), 90.0f);
            man[0] = troop(helper, next.role, stand, -90.0f);
            man[0].setTarget(foe);
            helper.assertTrue(brace || man[0].fighter().start(level, next.act.clip()), next.role.id() + "/" + next.act.clip() + " beginnt nicht");
        });
    }

    /** Schützen, Werfer und Kampfmagier aus zwölf Blöcken Entfernung: Jeder verletzt den Ritter in seiner Zeit. */
    private static void far(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        Vec3 stand = helper.absoluteVec(new Vec3(14.5, TownGameTests.ground(helper), 24.5));
        List<WarriorRole> roles = List.of(WarriorRole.ARCHER, WarriorRole.LONGBOWMAN, WarriorRole.CROSSBOWMAN, WarriorRole.PAVISIER, WarriorRole.DRAGONHUNTER, WarriorRole.FIREPOT,
                WarriorRole.BATTLEMAGE);
        List<String> problems = new ArrayList<>();
        RealmWarriorEntity[] man = {null};
        Mob foe = dummy(helper, stand.add(12.0, 0.0, 0.0), 1000.0);
        int[] state = {-1, 0};
        helper.onEachTick(() -> {
            if (state[0] >= roles.size()) {
                return;
            }
            boolean over = state[0] < 0;
            if (!over) {
                state[1]++;
                boolean hurt = foe.getHealth() < foe.getMaxHealth();
                over = hurt || state[1] > 420;
                if (over && !hurt) {
                    problems.add(roles.get(state[0]).id() + " trifft nicht aus der Ferne (Abstand " + Math.round(man[0].distanceTo(foe)) + ", tut gerade " + man[0].fighter().moveName() + ")");
                }
                if (over) {
                    man[0].takePavise(helper.getLevel());
                    man[0].discard();
                }
            }
            if (!over) {
                return;
            }
            state[0]++;
            state[1] = 0;
            if (state[0] >= roles.size()) {
                helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                helper.succeed();
                return;
            }
            foe.clearFire();
            foe.setHealth(foe.getMaxHealth());
            foe.removeAllEffects();
            man[0] = troop(helper, roles.get(state[0]), stand, -90.0f);
            man[0].setTarget(foe);
        });
    }

    // =====================================================================================
    // Ein ganzer Kampf
    // =====================================================================================

    /** Jede Rolle kämpft eine halbe Minute allein: Sie nutzt mehrere Angriffe, verletzt den Ritter und bleibt bei ihm. */
    private static void fight(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        Vec3 stand = helper.absoluteVec(new Vec3(18.5, TownGameTests.ground(helper), 24.5));
        List<WarriorRole> roles = List.of(WarriorRole.FOOTMAN, WarriorRole.KNIGHT, WarriorRole.CAPTAIN, WarriorRole.PIKEMAN, WarriorRole.GREATSWORD, WarriorRole.HALBERDIER, WarriorRole.BERSERKER,
                WarriorRole.GUARD, WarriorRole.SCOUT, WarriorRole.ASSASSIN);
        List<String> problems = new ArrayList<>();
        RealmWarriorEntity[] man = {null};
        Mob foe = dummy(helper, stand.add(6.0, 0.0, 0.0), 1000.0);
        Set<String> seen = new TreeSet<>();
        float[] damage = {0.0f};
        int[] state = {-1, 0};
        helper.onEachTick(() -> {
            if (state[0] >= roles.size()) {
                return;
            }
            boolean over = state[0] < 0;
            if (!over) {
                state[1]++;
                String clip = man[0].fighter().moveName();
                WarriorRole role = roles.get(state[0]);
                if (clip != null && TroopArts.arts(role).stream().anyMatch(a -> a.clip().equals(clip))) {
                    seen.add(clip);
                }
                if (state[1] <= 600) {
                    damage[0] += foe.getMaxHealth() - foe.getHealth();
                }
                foe.setHealth(foe.getMaxHealth());
                man[0].setHealth(man[0].getMaxHealth());
                int least = role == WarriorRole.SCOUT ? 2 : role == WarriorRole.PIKEMAN ? 3 : 4;
                over = state[1] >= (seen.size() < least ? 1100 : 600);             // (er wählt zufällig: Fehlt noch einer, bekommt er etwas mehr Zeit)
                if (over) {
                    if (seen.size() < least) {
                        problems.add(role.id() + " nutzt nur " + seen);
                    }
                    if (damage[0] < (role == WarriorRole.FOOTMAN || role == WarriorRole.SCOUT ? 40.0f : 60.0f) || damage[0] > 520.0f) {
                        problems.add(role.id() + " richtet in einer halben Minute " + Math.round(damage[0]) + " Schaden an");
                    }
                    if (man[0].distanceTo(foe) > 12.0f) {
                        problems.add(role.id() + " verliert seinen Gegner (" + Math.round(man[0].distanceTo(foe)) + " Blöcke)");
                    }
                    man[0].discard();
                }
            }
            if (!over) {
                return;
            }
            state[0]++;
            state[1] = 0;
            seen.clear();
            damage[0] = 0.0f;
            if (state[0] >= roles.size()) {
                helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                helper.succeed();
                return;
            }
            turn(foe, stand.add(6.0, 0.0, 0.0), 90.0f);
            foe.removeAllEffects();
            man[0] = troop(helper, roles.get(state[0]), stand, -90.0f);
            man[0].setTarget(foe);
        });
    }

    // =====================================================================================
    // Schildwall, Heiler, Reiter, Hauptmann
    // =====================================================================================

    /** Hinter dem Schildwall hält von vorn alles, von hinten nichts; eine Axt reißt den Schild herunter. */
    private static void wall(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        Vec3 stand = helper.absoluteVec(new Vec3(20.5, TownGameTests.ground(helper), 24.5));
        RealmWarriorEntity man = troop(helper, WarriorRole.FOOTMAN, stand, -90.0f);
        Mob front = dummy(helper, stand.add(1.8, 0.0, 0.0), 200.0);
        Mob back = dummy(helper, stand.add(-1.8, 0.0, 0.0), 200.0);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(man.fighter().start(level, "schildwall"), "der Schildwall beginnt nicht");
            float whole = man.getHealth();
            // in den ersten Ticks sieht er sich manchmal schon um: Hier zählt nur, was von vorn und was von hinten kommt
            turn(man, man.position(), -90.0f);
            helper.assertTrue(!man.hurtServer(level, level.damageSources().mobAttack(front), 6.0f) && man.getHealth() == whole, "von vorn geht ein Hieb durch den Schildwall");
            helper.assertTrue(man.hurtServer(level, level.damageSources().mobAttack(back), 6.0f) && man.getHealth() < whole, "auch von hinten hält der Schildwall");
            helper.assertTrue(man.fighter().shielded(), "der Schildwall endet nach einem Treffer von hinten");
            front.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_AXE));
        });
        helper.runAfterDelay(20, () -> {
            float before = man.getHealth();
            // (nach dem Hieb von hinten hat er sich vielleicht umgedreht: Die Axt soll aber von vorn auf den Schild treffen)
            turn(man, man.position(), -90.0f);
            helper.assertTrue(man.hurtServer(level, level.damageSources().mobAttack(front), 6.0f) && man.getHealth() < before, "die Axt schlägt den Schild nicht herunter");
            helper.assertTrue(!man.fighter().shielded(), "der Schild bleibt nach der Axt oben");
            helper.succeed();
        });
    }

    private static void healer(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        Vec3 stand = helper.absoluteVec(new Vec3(20.5, TownGameTests.ground(helper), 24.5));
        troop(helper, WarriorRole.HEALER, stand, -90.0f);
        RealmWarriorEntity hurt = troop(helper, WarriorRole.KNIGHT, stand.add(7.0, 0.0, 0.0), 90.0f);
        hurt.setHealth(hurt.getMaxHealth() * 0.3f);
        helper.succeedWhen(() -> helper.assertTrue(hurt.getHealth() > hurt.getMaxHealth() * 0.75f, "der Verwundete hat erst " + Math.round(hurt.getHealth()) + " von " + Math.round(hurt.getMaxHealth())));
    }

    /** Der Lanzenreiter reitet an und trifft; fällt sein Ross, kämpft an seiner Stelle ein Ritter zu Fuß weiter. */
    private static void rider(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        ServerLevel level = helper.getLevel();
        Vec3 stand = helper.absoluteVec(new Vec3(8.5, TownGameTests.ground(helper), 24.5));
        RealmWarriorEntity lancer = troop(helper, WarriorRole.LANCER, stand, -90.0f);
        Mob foe = dummy(helper, stand.add(16.0, 0.0, 0.0), 1000.0);
        lancer.setTarget(foe);
        helper.startSequence()
                .thenExecuteAfter(5, () -> helper.assertTrue(lancer.getVehicle() instanceof Mob, "der Lanzenreiter sitzt nicht im Sattel"))
                .thenWaitUntil(() -> helper.assertTrue(foe.getHealth() < foe.getMaxHealth(), "die Lanze trifft nicht (Abstand " + Math.round(lancer.distanceTo(foe)) + ")"))
                .thenExecute(() -> {
                    if (lancer.getVehicle() instanceof LivingEntity horse) {
                        horse.kill(level);
                    }
                })
                .thenWaitUntil(() -> {
                    List<RealmWarriorEntity> knights = level.getEntitiesOfClass(RealmWarriorEntity.class, foe.getBoundingBox().inflate(40.0), w -> w.role() == WarriorRole.KNIGHT);
                    helper.assertTrue(lancer.isRemoved() && knights.size() == 1, "aus dem Sattel: " + knights.size() + " Ritter, der Reiter ist " + (lancer.isRemoved() ? "fort" : "noch da"));
                    helper.assertTrue(knights.getFirst().getTarget() == foe, "der Ritter hat seinen Gegner vergessen");
                }).thenSucceed();
    }

    /** Ein Hauptmann mit zehn Leuten: Sie treten an (vorn die Schilde), rücken vor und stürmen erst aus der Nähe los. */
    private static void captain(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        Vec3 stand = helper.absoluteVec(new Vec3(8.5, TownGameTests.ground(helper), 24.5));
        RealmWarriorEntity captain = troop(helper, WarriorRole.CAPTAIN, stand, -90.0f);
        List<WarriorRole> roles = List.of(WarriorRole.FOOTMAN, WarriorRole.FOOTMAN, WarriorRole.FOOTMAN, WarriorRole.FOOTMAN, WarriorRole.PIKEMAN, WarriorRole.PIKEMAN, WarriorRole.ARCHER,
                WarriorRole.ARCHER, WarriorRole.HEALER, WarriorRole.BANNERMAN);
        List<RealmWarriorEntity> men = new ArrayList<>();
        for (int i = 0; i < roles.size(); i++) {
            men.add(troop(helper, roles.get(i), stand.add(-3.0 + i % 3 * 1.3, 0.0, i - 5.0), -90.0f));
        }
        Mob foe = dummy(helper, stand.add(27.0, 0.0, 0.0), 1000.0);
        captain.setTarget(foe);
        men.forEach(man -> man.setTarget(foe));
        boolean[] saw = new boolean[3];
        long[] best = {0, 0};
        String[] late = {""};
        helper.onEachTick(() -> {
            TroopCommand command = captain.fighter().command();
            if (command.plan() == TroopCommand.Plan.FORM) {
                saw[0] = true;
                StringBuilder off = new StringBuilder();
                for (RealmWarriorEntity m : men) {
                    TroopOrder order = m.fighter().order();
                    double far = order == null ? -1.0 : m.position().subtract(order.place()).horizontalDistance();
                    if (far < 0.0 || far > 1.5) {
                        off.append(' ').append(m.role().id()).append(' ').append(Math.round(far * 10.0) / 10.0).append(' ').append(m.fighter().moveName());
                    }
                }
                late[0] = off.toString();
                long walls = men.stream().filter(m -> m.fighter().order() != null && m.fighter().order().wall()).count();
                long lined = men.stream().filter(m -> m.fighter().order() != null && m.fighter().order().kind() == TroopOrder.Kind.FORM
                        && m.position().subtract(m.fighter().order().place()).horizontalDistance() < 1.5).count();
                best[0] = Math.max(best[0], walls);
                best[1] = Math.max(best[1], lined);
                saw[1] |= walls == 4 && lined >= 8;
            }
            saw[2] |= command.plan() == TroopCommand.Plan.ADVANCE && men.stream().filter(m -> m.fighter().plays("schildwall")).count() >= 3;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(saw[0], "der Hauptmann lässt nicht antreten (Plan " + captain.fighter().command().plan() + ", " + captain.fighter().command().men().size() + " Leute)");
            helper.assertTrue(saw[1], "die Reihe steht nicht (höchstens " + best[1] + " auf ihrem Platz, " + best[0] + " Schilde; zuletzt fehlen" + late[0] + "; Plan "
                    + captain.fighter().command().plan() + ")");
            helper.assertTrue(saw[2], "sie rücken nicht hinter ihren Schilden vor");
            helper.assertTrue(captain.fighter().command().plan() == TroopCommand.Plan.CHARGE, "sie stürmen nicht (Plan " + captain.fighter().command().plan() + ")");
            helper.assertTrue(foe.getHealth() < foe.getMaxHealth(), "der Sturm trifft niemanden");
        });
    }

    /** Die Heere: Jedes große Reich hat seine Lieblingstruppen, und gegen einen Bogenschützen kommen mehr Schilde und Reiter, gegen Drachen Drachenjäger. */
    private static void muster(GameTestHelper helper) {
        List<String> problems = new ArrayList<>();
        RandomSource random = RandomSource.create(11);
        for (Realm realm : List.of(Realm.EISENMARK, Realm.RABENSTEIN, Realm.DORNFELS, Realm.SILBERAU)) {
            List<WarriorRole> army = Muster.troop(realm, 80, 4, WarLessons.Lesson.NONE, random);
            if (army.size() != 80 || army.stream().filter(r -> r == WarriorRole.CAPTAIN).count() != 5 || !army.contains(WarriorRole.BANNERMAN) || !army.contains(WarriorRole.HEALER)) {
                problems.add(realm.id() + ": ein Heer aus " + army.size() + " Leuten ohne Hauptleute, Banner oder Heiler");
            }
            for (WarriorRole liked : Muster.favourites(realm)) {
                if (army.stream().filter(r -> r == liked).count() < 4) {
                    problems.add(realm.id() + " stellt kaum " + liked.id());
                }
            }
            if (army.contains(WarriorRole.LORD)) {
                problems.add(realm.id() + ": ein Herrscher im gewöhnlichen Heer");
            }
        }
        WarLessons.Lesson dragons = new WarLessons.Lesson(0.0f, 0.0f, 0.0f, 0.0f, 1.0f, 0.0f);
        long without = Muster.troop(Realm.EISENMARK, 80, 4, WarLessons.Lesson.NONE, random).stream().filter(r -> r == WarriorRole.DRAGONHUNTER).count();
        long with = Muster.troop(Realm.EISENMARK, 80, 4, dragons, random).stream().filter(r -> r == WarriorRole.DRAGONHUNTER).count();
        if (without != 0 || with < 4) {
            problems.add("gegen Drachen: " + with + " Drachenjäger (ohne Drachen " + without + ")");
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    static BlockPos at(Vec3 pos) {
        return BlockPos.containing(pos);
    }
}
