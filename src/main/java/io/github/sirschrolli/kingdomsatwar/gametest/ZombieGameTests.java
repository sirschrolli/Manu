package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Family;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Floored;
import io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Style;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Temper;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.BilePuddle;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.GraveHands;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.SeveredLimb;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.Shambler;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieBody;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieClip;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieMotor;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Zombies von 2.0: ihre Werte (auch bei denen aus älteren Spielständen), das Tempo, das Ausholen, Taumeln, verlorene Glieder und Kriechen, die
 * fünf Attacken, die nur sie haben, und wie sie fallen.
 */
final class ZombieGameTests {
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();
    private static final List<String> NAMES = new ArrayList<>();
    private static final List<Integer> TICKS = new ArrayList<>();

    static {
        add("zombie_values", 200, ZombieGameTests::values);
        add("zombie_pace", 400, ZombieGameTests::pace);
        add("zombie_blow", 400, ZombieGameTests::blow);
        add("zombie_stagger", 300, ZombieGameTests::stagger);
        add("zombie_limbs", 600, ZombieGameTests::limbs);
        add("zombie_topple", 400, ZombieGameTests::topple);
        add("zombie_bile", 400, ZombieGameTests::bile);
        add("zombie_arm_throw", 400, ZombieGameTests::armThrow);
        add("zombie_grave_hands", 500, ZombieGameTests::graveHands);
        add("zombie_horde", 300, ZombieGameTests::horde);
        add("zombie_death", 300, ZombieGameTests::death);
    }

    private ZombieGameTests() {}

    private static void add(String name, int ticks, Consumer<GameTestHelper> test) {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register(name, () -> test));
        NAMES.add(name);
        TICKS.add(ticks);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        for (int i = 0; i < TESTS.size(); i++) {
            TownGameTests.own(event, TESTS.get(i), NAMES.get(i), TICKS.get(i));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static int floor(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        return TownGameTests.ground(helper);
    }

    /** Ein Zombie mit Helm gegen die Sonne, der keine Attacke von selbst beginnt; {@code id}: seine Kennung (danach richtet sich, was ihm abfällt). */
    private static <T extends Zombie> T zombie(GameTestHelper helper, EntityType<T> type, double x, double z, float yaw, long id) {
        Vec3 at = helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
        T zombie = type.create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        helper.assertTrue(zombie != null, "kein " + type);
        zombie.setUUID(new UUID(0L, id));
        zombie.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        zombie.setYBodyRot(yaw);
        zombie.setYHeadRot(yaw);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        zombie.setPersistenceRequired();
        helper.assertTrue(helper.getLevel().addFreshEntity(zombie), "die Welt nimmt ihn nicht an");
        Combat.pause(zombie, 100000);
        return zombie;
    }

    private static long lastId = 1000L;

    /** Eine Kennung, mit der ihm der Arm und/oder die Beine abfallen (oder nichts davon) – jedes Mal eine neue: Zwei mit derselben lässt die Welt nicht zu. */
    private static long fate(boolean arm, boolean legs) {
        while (true) {
            long id = ++lastId;
            int fate = new UUID(0L, id).hashCode() * 0x9E3779B1;
            if ((fate >>> 8 & 255) < 132 == arm && (fate >>> 16 & 255) < 118 == legs) {
                return id;
            }
        }
    }

    private static LivingEntity knight(GameTestHelper helper, double x, double z) {
        LivingEntity knight = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos(1, TownGameTests.ground(helper), 1));
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(600.0);
        knight.setHealth(600.0f);
        knight.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
        Vec3 at = helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
        knight.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
        return knight;
    }

    private static float hurt(LivingEntity victim) {
        return victim.getMaxHealth() - victim.getHealth();
    }

    private static ZombieMotor motor(Zombie zombie) {
        return ((Shambler) zombie).motor();
    }

    private static boolean near(double a, double b, double by) {
        return Math.abs(a - b) <= by;
    }

    private static void force(GameTestHelper helper, Zombie zombie, MoveKind kind, LivingEntity target) {
        Combat.setStyle(zombie, new Style(Temper.ZAEH, List.of(kind), 1.0f));
        zombie.setTarget(target);
        helper.assertTrue(Combat.force(zombie, kind, target), "kein Kampf für " + kind);
    }

    private static <T extends Entity> List<T> around(GameTestHelper helper, Class<T> type) {
        Vec3 low = helper.absoluteVec(new Vec3(0.0, -4.0, 0.0));
        return helper.getLevel().getEntitiesOfClass(type, new AABB(low, low.add(48.0, 30.0, 48.0)));
    }

    // =====================================================================================

    /** Alle fünf Arten: 40 Leben im Grundwert (im Spiel verdoppelt), das neue Tempo; Kinder die Hälfte; Alte aus dem Spielstand bekommen es auch. */
    private static void values(GameTestHelper helper) {
        int y = floor(helper);
        ServerLevel level = helper.getLevel();
        List<EntityType<? extends Zombie>> types = List.of(ModEntities.ZOMBIE.get(), ModEntities.HUSK.get(), ModEntities.DROWNED.get(), ModEntities.ZOMBIE_VILLAGER.get(),
                ModEntities.ZOMBIFIED_PIGLIN.get());
        for (int i = 0; i < types.size(); i++) {
            Zombie grown = zombie(helper, types.get(i), 6 + i * 3, 6, 0.0f, 500 + i);
            String name = grown.getType().toString();
            helper.assertTrue(near(grown.getMaxHealth(), 40.0, 0.01) && near(grown.getHealth(), 40.0, 0.01), name + ": Leben " + grown.getHealth() + " von " + grown.getMaxHealth());
            helper.assertTrue(near(grown.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), ZombieMotor.SPEED, 1.0e-4), name + ": Tempo " + grown.getAttributeBaseValue(Attributes.MOVEMENT_SPEED));
            helper.assertTrue(grown instanceof Shambler && Combat.fight(grown) != null && Combat.fight(grown).family == Family.UNTOTE, name + " gehört nicht zu den Zombies");
            Zombie child = types.get(i).create(level, EntitySpawnReason.MOB_SUMMONED);
            child.setBaby(true);
            child.snapTo(helper.absoluteVec(new Vec3(6 + i * 3, y, 10)));
            level.addFreshEntity(child);
            helper.assertTrue(near(child.getMaxHealth(), 20.0, 0.01) && near(child.getHealth(), 20.0, 0.01), name + ", Kind: Leben " + child.getHealth() + " von " + child.getMaxHealth());
            child.discard();
            // so steht einer aus 1.1 im Spielstand: alte Grundwerte, halb tot
            grown.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20.0);
            grown.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.23000000417232513);
            grown.setHealth(10.0f);
            Zombie old = reload(level, grown);
            helper.assertTrue(near(old.getMaxHealth(), 40.0, 0.01) && near(old.getHealth(), 20.0, 0.01), name + ", von früher: Leben " + old.getHealth() + " von " + old.getMaxHealth());
            helper.assertTrue(near(old.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), ZombieMotor.SPEED, 1.0e-4), name + ", von früher: Tempo " + old.getAttributeBaseValue(Attributes.MOVEMENT_SPEED));
            old.discard();
        }
        // aus einem Zombie von Minecraft (Spawner, Spawn-Ei, alte Welt) wird einer von uns mit vollem Leben, aus einem verwundeten ein ebenso verwundeter
        for (float share : new float[] {1.0f, 0.5f}) {
            Zombie vanilla = net.minecraft.world.entity.EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
            vanilla.setHealth(vanilla.getMaxHealth() * share);
            net.minecraft.world.entity.Mob ours = io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmAnimalConversion.convert(level, vanilla);
            helper.assertTrue(ours instanceof Shambler && near(ours.getMaxHealth(), 40.0, 0.01) && near(ours.getHealth(), 40.0 * share, 0.01), "umgewandelt: " + ours);
            vanilla.discard();
            ours.discard();
        }
        // keine andere Familie kann, was die Zombies können
        List<MoveKind> own = List.of(MoveKind.TOPPLE, MoveKind.BILE, MoveKind.ARM_THROW, MoveKind.GRAVE_HANDS, MoveKind.HORDE);
        helper.assertTrue(Family.UNTOTE.pool(false).size() == own.size() && Family.UNTOTE.pool(false).containsAll(own), "Attacken der Zombies: " + Family.UNTOTE.pool(false));
        for (Family family : Family.values()) {
            for (boolean ranged : new boolean[] {false, true}) {
                helper.assertTrue(family == Family.UNTOTE || family.pool(ranged).stream().noneMatch(own::contains), family + " beherrscht eine Attacke der Zombies");
            }
        }
        helper.succeed();
    }

    /** Speichert ihn und lädt ihn neu. */
    @SuppressWarnings("unchecked")
    private static <T extends Zombie> T reload(ServerLevel level, T zombie) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        zombie.saveWithoutId(out);
        CompoundTag tag = out.buildResult();
        Entity loaded = zombie.getType().create(level, EntitySpawnReason.LOAD);
        zombie.discard();
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        loaded.setUUID(UUID.randomUUID());
        level.addFreshEntity(loaded);
        return (T) loaded;
    }

    /** Er geht drei Viertel so schnell wie einer mit dem alten Tempo, und wer kriecht, noch einmal deutlich langsamer. */
    private static void pace(GameTestHelper helper) {
        floor(helper);
        LivingEntity[] goals = {knight(helper, 6.5, 44.5), knight(helper, 16.5, 44.5), knight(helper, 26.5, 44.5)};
        Zombie now = zombie(helper, ModEntities.ZOMBIE.get(), 6.5, 6.5, 0.0f, fate(false, false));
        Zombie before = zombie(helper, ModEntities.ZOMBIE.get(), 16.5, 6.5, 0.0f, fate(false, false));
        before.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.23);
        Zombie crawler = zombie(helper, ModEntities.ZOMBIE.get(), 26.5, 6.5, 0.0f, fate(false, false));
        motor(crawler).lose(helper.getLevel(), ZombieBody.LEGS, null);
        Zombie[] all = {now, before, crawler};
        double[] start = new double[3];
        helper.onEachTick(() -> {
            for (int i = 0; i < 3; i++) {
                all[i].setTarget(goals[i]);
            }
        });
        helper.runAfterDelay(60, () -> {
            for (int i = 0; i < 3; i++) {
                start[i] = all[i].getZ();
            }
        });
        helper.runAfterDelay(140, () -> {
            double a = (all[0].getZ() - start[0]) / 4.0;
            double b = (all[1].getZ() - start[1]) / 4.0;
            double c = (all[2].getZ() - start[2]) / 4.0;
            String text = String.format(java.util.Locale.ROOT, "neu %.2f, alt %.2f, kriechend %.2f Blöcke je Sekunde", a, b, c);
            helper.assertTrue(b > 1.8 && near(a / b, 0.75, 0.04), "Tempo: " + text);
            helper.assertTrue(c > 0.55 && c < 1.2, "Kriechen: " + text);
            helper.succeed();
        });
    }

    /** Er holt erst aus: Der Treffer kommt ein paar Ticks nach dem Beginn, und wer rechtzeitig zurückweicht, den verfehlt er. */
    private static void blow(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 10.5, 11.7);
        Zombie zombie = zombie(helper, ModEntities.ZOMBIE.get(), 10.5, 10.5, 0.0f, fate(false, false));
        zombie.setTarget(knight);
        long[] began = {-1L};
        ZombieClip[] clip = {null};
        ModGameTests.await(helper, () -> {
            helper.assertTrue(began[0] >= 0 || hurt(knight) == 0.0f, "getroffen, ohne auszuholen");
            if (began[0] < 0 && motor(zombie).clip() != null) {
                began[0] = helper.getLevel().getGameTime();
                clip[0] = motor(zombie).clip();
            }
            return hurt(knight) > 0.0f;
        }, 80, () -> "kein Treffer", () -> {
            long after = helper.getLevel().getGameTime() - began[0];
            helper.assertTrue(clip[0] != null && Math.abs(after - clip[0].first("hit")) <= 2, clip[0] + " traf nach " + after + " Ticks");
            // beim nächsten Schlag weicht er aus
            ModGameTests.await(helper, () -> motor(zombie).clip() == null, 40, () -> "der Schlag endet nicht", () -> {
                float before = hurt(knight);
                ModGameTests.await(helper, () -> motor(zombie).clip() != null, 60, () -> "kein zweiter Schlag", () -> {
                    zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
                    Vec3 away = helper.absoluteVec(new Vec3(10.5, TownGameTests.ground(helper), 15.5));
                    knight.snapTo(away.x, away.y, away.z, 180.0f, 0.0f);
                    helper.runAfterDelay(16, () -> {
                        helper.assertTrue(hurt(knight) <= before, "trifft, obwohl er ausgewichen ist: " + hurt(knight) + " statt " + before);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** Ein harter Schlag lässt ihn taumeln: Er steht still, und gleich danach taumelt er nicht noch einmal. */
    private static void stagger(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        LivingEntity front = knight(helper, 10.5, 13.5);
        LivingEntity right = knight(helper, 7.5, 10.5);
        Zombie zombie = zombie(helper, ModEntities.ZOMBIE.get(), 10.5, 10.5, 0.0f, fate(false, false));
        helper.runAfterDelay(2, () -> {
            zombie.hurtServer(level, level.damageSources().mobAttack(front), 6.0f);
            helper.assertTrue(motor(zombie).clip() == ZombieClip.TAUMELT_VORN, "von vorn: " + motor(zombie).clip());
            helper.assertTrue(zombie.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1.0e-4, "er läuft weiter");
        });
        helper.runAfterDelay(26, () -> {
            helper.assertTrue(zombie.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.1, "er steht noch still");
            zombie.hurtServer(level, level.damageSources().mobAttack(front), 6.0f);
            helper.assertTrue(motor(zombie).clip() == null, "er taumelt schon wieder: " + motor(zombie).clip());
        });
        helper.runAfterDelay(ZombieMotor.STAGGER_REST + 20, () -> {
            zombie.setYBodyRot(0.0f);
            zombie.yBodyRot = 0.0f;
            zombie.hurtServer(level, level.damageSources().mobAttack(right), 6.0f);
            helper.assertTrue(motor(zombie).clip() == ZombieClip.TAUMELT_LINKS || motor(zombie).clip() == ZombieClip.TAUMELT_RECHTS, "von der Seite: " + motor(zombie).clip());
            helper.succeed();
        });
    }

    /** Unter sechzig Prozent fällt ihm ein Arm ab, unter fünfunddreißig die Beine: Dann ist er flach, kriecht weiter und bleibt auch nach dem Laden so. */
    private static void limbs(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        LivingEntity front = knight(helper, 10.5, 24.5);
        Zombie zombie = zombie(helper, ModEntities.ZOMBIE.get(), 10.5, 10.5, 0.0f, fate(true, true));
        Zombie sturdy = zombie(helper, ModEntities.ZOMBIE.get(), 30.5, 10.5, 0.0f, fate(false, false));
        helper.runAfterDelay(2, () -> {
            zombie.setHealth(28.0f);
            zombie.hurtServer(level, level.damageSources().mobAttack(front), 10.0f);
            ZombieBody body = ZombieMotor.body(zombie);
            helper.assertTrue(body.lacks(ZombieBody.LEFT_ARM) != body.lacks(ZombieBody.RIGHT_ARM) && !body.lacks(ZombieBody.LEGS), "unter 60 Prozent fehlt: " + body);
            helper.assertTrue(around(helper, SeveredLimb.class).size() == 1, "abgefallene Glieder: " + around(helper, SeveredLimb.class).size());
            sturdy.setHealth(6.0f);
            sturdy.hurtServer(level, level.damageSources().mobAttack(front), 3.0f);
            helper.assertTrue(ZombieMotor.body(sturdy).isWhole(), "dem fällt sonst nichts ab: " + ZombieMotor.body(sturdy));
        });
        helper.runAfterDelay(30, () -> {
            zombie.setHealth(16.0f);
            zombie.hurtServer(level, level.damageSources().mobAttack(front), 6.0f);
            helper.assertTrue(ZombieMotor.crawls(zombie), "unter 35 Prozent kriecht er nicht");
            helper.assertTrue(zombie.getBbHeight() < 0.8f, "Höhe " + zombie.getBbHeight());
            helper.assertTrue(around(helper, SeveredLimb.class).size() == 3, "abgefallene Glieder: " + around(helper, SeveredLimb.class).size());
            helper.assertTrue(!motor(zombie).ready(), "ohne Beine will er noch Attacken ausführen");
        });
        helper.runAfterDelay(70, () -> {
            Zombie back = reload(level, zombie);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(ZombieMotor.crawls(back) && ZombieMotor.body(back).lacks(ZombieBody.LEFT_ARM | ZombieBody.RIGHT_ARM), "nach dem Laden: " + ZombieMotor.body(back));
                helper.assertTrue(back.getBbHeight() < 0.8f, "nach dem Laden steht er wieder: " + back.getBbHeight());
                Combat.pause(back, 100000);
                double from = back.getZ();
                back.setTarget(front);
                helper.runAfterDelay(80, () -> {
                    helper.assertTrue(back.getZ() - from > 1.5, "er kriecht nicht weiter: " + (back.getZ() - from));
                    helper.succeed();
                });
            });
        });
    }

    // =====================================================================================
    // Die Attacken
    // =====================================================================================

    /** Er lässt sich auf einen Spieler fallen: Der liegt gut eine Sekunde am Boden, steht dann wieder auf, und der Zombie liegt länger. */
    private static void topple(GameTestHelper helper) {
        int y = floor(helper);
        ServerPlayer player = Fix11WesenGameTests.player(helper, "test-zombie-topple", helper.absoluteVec(new Vec3(10.5, y, 12.7)), 180.0f);
        Zombie zombie = zombie(helper, ModEntities.ZOMBIE.get(), 10.5, 10.5, 0.0f, fate(false, false));
        helper.onEachTick(player::doTick);                                        // (die Verbindung des Testspielers tickt ihn sonst nicht)
        helper.runAfterDelay(4, () -> force(helper, zombie, MoveKind.TOPPLE, player));
        ModGameTests.await(helper, () -> Floored.is(player), 60, () -> "er wird nicht umgeworfen (Leben " + player.getHealth() + ")", () -> {
            helper.assertTrue(hurt(player) > 0.0f, "umgeworfen, aber unverletzt");
            helper.assertTrue(player.getForcedPose() == net.minecraft.world.entity.Pose.SWIMMING, "er liegt nicht");
            helper.runAfterDelay(2, () -> helper.assertTrue(zombie.getBbHeight() < 0.8f, "der Zombie liegt nicht: " + zombie.getBbHeight()));
            helper.runAfterDelay(34, () -> {
                helper.assertTrue(!Floored.is(player) && player.getForcedPose() == null && player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.05, "er kommt nicht wieder hoch");
                ModGameTests.await(helper, () -> Combat.current(zombie) == null && zombie.getBbHeight() > 1.5f, 40, () -> "der Zombie steht nicht wieder auf", () -> {
                    Fix11WesenGameTests.leave(player);
                    helper.succeed();
                });
            });
        });
    }

    /** Die Galle trifft, und wo sie landet, bleibt eine Pfütze, die ätzt und bremst – einen anderen Zombie nicht. */
    private static void bile(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 10.5, 15.5);
        Zombie zombie = zombie(helper, ModEntities.HUSK.get(), 10.5, 10.5, 0.0f, fate(false, false));
        helper.runAfterDelay(2, () -> force(helper, zombie, MoveKind.BILE, knight));
        ModGameTests.await(helper, () -> !around(helper, BilePuddle.class).isEmpty(), 60, () -> "keine Pfütze", () -> {
            BilePuddle puddle = around(helper, BilePuddle.class).getFirst();
            helper.assertTrue(puddle.color() == Shambler.Kind.MUMMY.bile, "falsche Farbe");
            float first = hurt(knight);
            Zombie other = zombie(helper, ModEntities.ZOMBIE.get(), 10.5, 15.9, 0.0f, fate(false, false));
            other.setNoAi(true);
            Vec3 middle = puddle.position();
            knight.snapTo(middle.x, middle.y, middle.z, 180.0f, 0.0f);
            helper.runAfterDelay(50, () -> {
                helper.assertTrue(hurt(knight) > first + 1.0f, "sie ätzt nicht: " + first + " -> " + hurt(knight));
                helper.assertTrue(knight.hasEffect(MobEffects.SLOWNESS), "sie bremst nicht");
                helper.assertTrue(other.getHealth() == other.getMaxHealth() && !other.hasEffect(MobEffects.SLOWNESS), "sie macht auch Zombies etwas aus");
                ModGameTests.await(helper, puddle::isRemoved, BilePuddle.LIFE, () -> "sie trocknet nicht ein", helper::succeed);
            });
        });
    }

    /** Er wirft seinen linken Arm: Der trifft, liegt dann am Boden, ihm fehlt er danach, und er hat eine andere Attacke gelernt. */
    private static void armThrow(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 10.5, 18.5);
        Zombie zombie = zombie(helper, ModEntities.ZOMBIE.get(), 10.5, 10.5, 0.0f, fate(false, false));
        helper.runAfterDelay(2, () -> force(helper, zombie, MoveKind.ARM_THROW, knight));
        ModGameTests.await(helper, () -> hurt(knight) > 0.0f, 80, () -> "der Arm trifft nicht (" + around(helper, SeveredLimb.class).size() + " Glieder)", () -> {
            helper.assertTrue(ZombieMotor.body(zombie).lacks(ZombieBody.LEFT_ARM), "er hat noch beide Arme");
            helper.assertTrue(hurt(knight) >= 1.0f && hurt(knight) <= 7.0f, "Schaden " + hurt(knight));
            ModGameTests.await(helper, () -> Combat.current(zombie) == null, 40, () -> "der Wurf endet nicht", () -> {
                Style style = Combat.style(zombie);
                helper.assertTrue(style.moves().size() == 1 && !style.moves().contains(MoveKind.ARM_THROW), "er will noch einmal werfen: " + style.moves());
                List<SeveredLimb> limbs = around(helper, SeveredLimb.class);
                helper.assertTrue(limbs.size() == 1 && limbs.getFirst().part() == SeveredLimb.Part.LEFT_ARM, "der Arm liegt nicht da");
                helper.succeed();
            });
        });
    }

    /** Hände greifen nach dem, der stehen bleibt, und halten ihn fest, bis er sich freischlägt; wer rechtzeitig weggeht, entkommt. */
    private static void graveHands(GameTestHelper helper) {
        int y = floor(helper);
        ServerLevel level = helper.getLevel();
        LivingEntity knight = knight(helper, 10.5, 16.5);
        Zombie zombie = zombie(helper, ModEntities.ZOMBIE.get(), 10.5, 10.5, 0.0f, fate(false, false));
        helper.runAfterDelay(2, () -> force(helper, zombie, MoveKind.GRAVE_HANDS, knight));
        ModGameTests.await(helper, () -> around(helper, GraveHands.class).stream().anyMatch(h -> h.holds(knight)), 80, () -> "sie greifen nicht zu", () -> {
            GraveHands hands = around(helper, GraveHands.class).getFirst();
            helper.assertTrue(knight.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1.0e-4, "er kann noch laufen");
            helper.runAfterDelay(3, () -> {
                hands.hurtServer(level, level.damageSources().mobAttack(knight), GraveHands.HEALTH + 1.0f);
                helper.assertTrue(!hands.holds(knight) && knight.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.01, "er kommt nicht los");
                ModGameTests.await(helper, () -> hands.isRemoved() && Combat.current(zombie) == null, 80, () -> "sie verschwinden nicht", () -> {
                    float before = hurt(knight);
                    force(helper, zombie, MoveKind.GRAVE_HANDS, knight);
                    ModGameTests.await(helper, () -> !around(helper, GraveHands.class).isEmpty(), 40, () -> "keine zweiten Hände", () -> {
                        Vec3 away = helper.absoluteVec(new Vec3(14.5, y, 16.5));
                        knight.snapTo(away.x, away.y, away.z, 180.0f, 0.0f);
                        helper.runAfterDelay(GraveHands.WARNS + 20, () -> {
                            helper.assertTrue(hurt(knight) <= before && knight.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.01, "gepackt, obwohl er weggegangen ist");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** Der Ruf holt die anderen Zombies herbei, schneller als sonst; ein Moderborstling hört nicht darauf. */
    private static void horde(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 10.5, 15.5);
        Zombie caller = zombie(helper, ModEntities.ZOMBIE.get(), 10.5, 10.5, 0.0f, fate(false, false));
        Zombie far = zombie(helper, ModEntities.HUSK.get(), 30.5, 24.5, 90.0f, fate(false, false));
        Zombie dead = zombie(helper, ModEntities.ZOMBIE_VILLAGER.get(), 4.5, 30.5, 180.0f, fate(false, false));
        Zombie piglin = zombie(helper, ModEntities.ZOMBIFIED_PIGLIN.get(), 20.5, 10.5, 90.0f, fate(false, false));
        double usual = far.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.runAfterDelay(2, () -> force(helper, caller, MoveKind.HORDE, knight));
        ModGameTests.await(helper, () -> far.getTarget() == knight && dead.getTarget() == knight, 60, () -> "sie kommen nicht: " + far.getTarget() + ", " + dead.getTarget(), () -> {
            helper.assertTrue(far.getAttributeValue(Attributes.MOVEMENT_SPEED) > usual * 1.1, "sie haben es nicht eilig");
            helper.assertTrue(piglin.getTarget() == null, "auch der Moderborstling kommt");
            helper.succeed();
        });
    }

    // =====================================================================================

    /** Er fällt langsamer um als sonst, liegt noch da, durch ihn schlägt man hindurch, dann ist er fort. */
    private static void death(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        LivingEntity front = knight(helper, 10.5, 13.5);
        Zombie zombie = zombie(helper, ModEntities.ZOMBIE.get(), 10.5, 10.5, 0.0f, fate(false, false));
        helper.runAfterDelay(2, () -> {
            zombie.hurtServer(level, level.damageSources().mobAttack(front), 500.0f);
            helper.assertTrue(zombie.isDeadOrDying() && motor(zombie).clip() != null && motor(zombie).clip().name().startsWith("TOD"), "er fällt nicht: " + motor(zombie).clip());
            helper.assertTrue(!zombie.isPickable(), "man trifft noch den Toten");
            int lies = motor(zombie).corpseTicks();
            helper.assertTrue(lies >= 36 && lies <= 60, "liegt " + lies + " Ticks");
            helper.runAfterDelay(24, () -> helper.assertTrue(!zombie.isRemoved(), "er ist schon fort"));
            helper.runAfterDelay(lies + 4, () -> {
                helper.assertTrue(zombie.isRemoved(), "er liegt immer noch da");
                helper.succeed();
            });
        });
    }
}
