package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorVistaEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorWorkEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity.Attack;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Schrolli der Ewige, das Sternenwesen (seit 2.0, SchrolliStars): Jede seiner vier Künste läuft durch, trifft, und nichts bleibt zurück. */
final class CreatorStarGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = List.of(
            ModGameTests.TEST_FUNCTIONS.register("schrolli_serpent", () -> CreatorStarGameTests::serpent),
            ModGameTests.TEST_FUNCTIONS.register("schrolli_stare", () -> CreatorStarGameTests::stare),
            ModGameTests.TEST_FUNCTIONS.register("schrolli_weightless", () -> CreatorStarGameTests::weightless),
            ModGameTests.TEST_FUNCTIONS.register("schrolli_orbit", () -> CreatorStarGameTests::orbit));

    private CreatorStarGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 2400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static LivingEntity victim(ServerLevel level, SchrolliGameTests.Field field, int x, int z) {
        LivingEntity knight = SchrolliGameTests.dummy(level, field.origin().offset(x, 0, z));
        ((Mob) knight).setNoAi(false);
        ((Mob) knight).goalSelector.removeAllGoals(goal -> true);
        ((Mob) knight).targetSelector.removeAllGoals(goal -> true);
        return knight;
    }

    private static SchrolliEntity star(ServerLevel level, SchrolliGameTests.Field field, LivingEntity target, Attack attack) {
        SchrolliEntity boss = SchrolliGameTests.schrolli(level, field.origin());
        boss.forceEternal();
        boss.setTarget(target);
        boss.forceAttack(attack);
        return boss;
    }

    private static List<CreatorVistaEntity> vistas(SchrolliGameTests.Field field) {
        return field.level().getEntitiesOfClass(CreatorVistaEntity.class, field.area(), v -> !v.isRemoved());
    }

    private static void finish(GameTestHelper helper, SchrolliGameTests.Field field, String what, List<String> problems) {
        field.close();
        helper.assertTrue(problems.isEmpty(), what + ": " + problems);
        helper.succeed();
    }

    /** Zählt, wie oft {@code e} Leben verliert. */
    private static int[] hits(GameTestHelper helper, LivingEntity e) {
        int[] count = {0};
        float[] last = {e.getHealth()};
        helper.onEachTick(() -> {
            if (e.getHealth() < last[0] - 0.5f) {
                count[0]++;
            }
            last[0] = e.getHealth();
        });
        return count;
    }

    /** Die Schlange stößt zu: Sie taucht ab, bricht über den Rand, trifft den, der in ihrer Bahn steht – und nicht den am Rand des Hofs. */
    private static void serpent(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 31, 52);
        LivingEntity knight = victim(level, field, 0, 8);
        SchrolliEntity boss = star(level, field, knight, Attack.SERPENT);
        List<String> problems = new ArrayList<>();
        int[] hits = hits(helper, knight);
        float full = knight.getHealth();
        double[] most = {0.0};
        helper.onEachTick(() -> most[0] = Math.max(most[0], Math.hypot(knight.getX() - field.origin().getX(), knight.getZ() - field.origin().getZ() - 8.0)));
        helper.runAfterDelay(60, () -> {
            if (vistas(field).size() != 1) {
                problems.add(vistas(field).size() + " Himmel statt einem");
            } else if (vistas(field).getFirst().diving(0.0f) < 0.0f) {
                problems.add("Die Schlange taucht nicht");
            }
            if (knight.getHealth() < full) {
                problems.add("Getroffen, ehe sie da ist");
            }
            helper.runAfterDelay(50, () -> {
                if (hits[0] < 1 || most[0] < 3.0) {
                    problems.add(String.format("Sie traf ihn nicht (%d Treffer, %.1f Blöcke weit geschleudert)", hits[0], most[0]));
                }
                helper.runAfterDelay(Attack.SERPENT.duration - 104, () -> {
                    if (boss.currentAttack() == Attack.SERPENT) {
                        problems.add("Die Kunst endet nicht");
                    }
                    finish(helper, field, "Die Schlange stößt zu", problems);
                });
            });
        });
    }

    /** Der Blick: fünf Strahlen, die den Stehenden finden; danach schauen die Augen wieder fort. */
    private static void stare(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 32, 52);
        LivingEntity knight = victim(level, field, 0, 0);
        SchrolliEntity boss = star(level, field, knight, Attack.STARE);
        List<String> problems = new ArrayList<>();
        int[] hits = hits(helper, knight);
        helper.runAfterDelay(44, () -> {
            if (vistas(field).size() != 1 || !vistas(field).getFirst().staring()) {
                problems.add("Die Augen starren nicht");
            }
            int beams = level.getEntitiesOfClass(SpellFxEntity.class, field.area().inflate(80.0, 120.0, 80.0), fx -> fx.kind() == SpellFxEntity.Kind.BEAM).size();
            if (beams < 4) {                                                             // (einer kann schon über dem Nachbarfeld stehen)
                problems.add(beams + " Strahlen statt fünf");
            }
            helper.runAfterDelay(114, () -> {
                if (hits[0] < 2) {
                    problems.add("Der Stehende wurde nur " + hits[0] + " Mal getroffen");
                }
                if (vistas(field).isEmpty() || vistas(field).getFirst().staring()) {
                    problems.add("Die Augen starren noch immer");
                }
                if (boss.currentAttack() == Attack.STARE) {
                    problems.add("Die Kunst endet nicht");
                }
                finish(helper, field, "Der Blick", problems);
            });
        });
    }

    /** Schwerelos: Die Schwere schwindet und kehrt zurück; dreimal brennt, wer am Boden steht. */
    private static void weightless(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 33, 52);
        LivingEntity knight = victim(level, field, 0, 12);
        SchrolliEntity boss = star(level, field, knight, Attack.WEIGHTLESS);
        List<String> problems = new ArrayList<>();
        double normal = knight.getAttributeValue(Attributes.GRAVITY);
        int[] hits = hits(helper, knight);
        double[] most = {0.0};
        helper.onEachTick(() -> most[0] = Math.max(most[0], knight.getY() - field.origin().getY()));
        helper.runAfterDelay(50, () -> {
            if (knight.getAttributeValue(Attributes.GRAVITY) > normal * 0.3) {
                problems.add("Er wiegt noch " + knight.getAttributeValue(Attributes.GRAVITY));
            }
            if (most[0] < 1.5) {
                problems.add(String.format("Er schwebt nicht, nur %.1f hoch", most[0]));
            }
            // am Boden bleiben: dann brennt er
            knight.teleportTo(knight.getX(), field.origin().getY(), knight.getZ());
            knight.setDeltaMovement(0.0, 0.0, 0.0);
            int before = hits[0];
            helper.runAfterDelay(20, () -> {
                if (hits[0] <= before) {
                    problems.add("Der Boden brennt nicht");
                }
                helper.runAfterDelay(Attack.WEIGHTLESS.duration - 66, () -> {
                    if (Math.abs(knight.getAttributeValue(Attributes.GRAVITY) - normal) > 1.0e-6) {
                        problems.add("Die Schwere kehrt nicht zurück: " + knight.getAttributeValue(Attributes.GRAVITY));
                    }
                    if (boss.currentAttack() == Attack.WEIGHTLESS) {
                        problems.add("Die Kunst endet nicht");
                    }
                    finish(helper, field, "Schwerelos", problems);
                });
            });
        });
    }

    /** Umlaufbahn: neun Welten auf drei Bahnen; wer auf einer steht, wird überrollt; am Ende sind sie fort. */
    private static void orbit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 34, 54);
        LivingEntity knight = victim(level, field, 31, 0);
        ((Mob) knight).setNoAi(true);                                                    // (er hält stand, wo er steht)
        SchrolliEntity boss = star(level, field, knight, Attack.ORBIT);
        List<String> problems = new ArrayList<>();
        int[] hits = hits(helper, knight);
        java.util.function.IntSupplier worlds = () -> level.getEntitiesOfClass(CreatorWorkEntity.class, field.area(), w -> !w.isRemoved() && w.kind() == CreatorWorkEntity.Kind.PLANET).size();
        helper.runAfterDelay(50, () -> {
            if (worlds.getAsInt() != 9) {
                problems.add(worlds.getAsInt() + " Welten statt neun");
            }
            helper.runAfterDelay(120, () -> {
                if (hits[0] < 1) {
                    problems.add("Keine Welt hat ihn überrollt");
                }
                helper.runAfterDelay(56, () -> {
                    if (worlds.getAsInt() != 0) {
                        problems.add(worlds.getAsInt() + " Welten sind geblieben");
                    }
                    if (boss.currentAttack() == Attack.ORBIT) {
                        problems.add("Die Kunst endet nicht");
                    }
                    finish(helper, field, "Umlaufbahn", problems);
                });
            });
        });
    }
}
