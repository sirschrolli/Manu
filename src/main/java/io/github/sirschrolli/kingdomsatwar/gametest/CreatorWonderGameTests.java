package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorWorkEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creator.SchrolliEntity.Attack;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Die großen Künste Schrollis und seine Tricks (seit 2.0, SchrolliWonders): jede läuft durch, trifft, und nichts bleibt zurück. */
final class CreatorWonderGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = List.of(
            ModGameTests.TEST_FUNCTIONS.register("schrolli_hands", () -> CreatorWonderGameTests::hands),
            ModGameTests.TEST_FUNCTIONS.register("schrolli_world", () -> CreatorWonderGameTests::world),
            ModGameTests.TEST_FUNCTIONS.register("schrolli_elements", () -> CreatorWonderGameTests::elements),
            ModGameTests.TEST_FUNCTIONS.register("schrolli_rewind", () -> CreatorWonderGameTests::rewind),
            ModGameTests.TEST_FUNCTIONS.register("schrolli_echoes", () -> CreatorWonderGameTests::echoes),
            ModGameTests.TEST_FUNCTIONS.register("schrolli_copy", () -> CreatorWonderGameTests::copy),
            ModGameTests.TEST_FUNCTIONS.register("schrolli_dark", () -> CreatorWonderGameTests::dark));

    private CreatorWonderGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 2400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static List<CreatorWorkEntity> works(SchrolliGameTests.Field field, CreatorWorkEntity.Kind... kinds) {
        return field.level().getEntitiesOfClass(CreatorWorkEntity.class, field.area(), w -> !w.isRemoved() && List.of(kinds).contains(w.kind()));
    }

    /** Ein Opfer, das steht, wo man es hinstellt, aber getragen und gestoßen werden kann. */
    private static LivingEntity victim(ServerLevel level, SchrolliGameTests.Field field, double x, double z) {
        LivingEntity knight = SchrolliGameTests.dummy(level, field.origin().offset((int) x, 0, (int) z));
        ((Mob) knight).setNoAi(false);
        ((Mob) knight).goalSelector.removeAllGoals(goal -> true);
        ((Mob) knight).targetSelector.removeAllGoals(goal -> true);
        return knight;
    }

    private static void finish(GameTestHelper helper, SchrolliGameTests.Field field, String what, List<String> problems) {
        field.close();
        helper.assertTrue(problems.isEmpty(), what + ": " + problems);
        helper.succeed();
    }

    /** Hände aus Licht: Sie packen ihr Opfer und heben es hoch, lassen es wieder los, klatschen, schlagen – und vergehen. */
    private static void hands(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 24, 30);
        SchrolliEntity boss = SchrolliGameTests.schrolli(level, field.origin());
        LivingEntity knight = victim(level, field, 0, 9);
        List<String> problems = new ArrayList<>();
        boss.setTarget(knight);
        boss.forceAttack(Attack.LIGHT_HANDS);
        IntSupplier many = () -> works(field, CreatorWorkEntity.Kind.HAND_LEFT, CreatorWorkEntity.Kind.HAND_RIGHT).size();
        helper.runAfterDelay(20, () -> {
            if (many.getAsInt() != 1) {
                problems.add(many.getAsInt() + " Hände statt einer über einem Gegner");
            }
            helper.runAfterDelay(28, () -> {
                if (!(knight.getVehicle() instanceof CreatorWorkEntity)) {
                    problems.add("Sie hat ihn nicht gepackt");
                }
                if (knight.getY() < field.origin().getY() + 4.0) {
                    problems.add(String.format("nur %.1f hoch gehoben", knight.getY() - field.origin().getY()));
                }
                helper.runAfterDelay(20, () -> {
                    if (knight.getVehicle() != null) {
                        problems.add("Sie hält ihn noch");
                    }
                    if (many.getAsInt() < 2) {
                        problems.add("keine zwei Hände zum Klatschen");
                    }
                    helper.runAfterDelay(14, () -> {
                        float hp = knight.getHealth();
                        helper.runAfterDelay(40, () -> {
                            if (knight.getHealth() >= hp) {
                                problems.add("Die Faust traf den Stehenden nicht");
                            }
                            helper.runAfterDelay(34, () -> {
                                if (many.getAsInt() != 0) {
                                    problems.add(many.getAsInt() + " Hände sind geblieben");
                                }
                                finish(helper, field, "Hände aus Licht", problems);
                            });
                        });
                    });
                });
            });
        });
    }

    /** Weltenwurf: Die Kugel wächst, schlägt ein, rollt, prallt ab und zerbirst; danach hat er wieder eine in der Hand. */
    private static void world(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 25, 50);
        SchrolliEntity boss = SchrolliGameTests.schrolli(level, field.origin());
        LivingEntity knight = victim(level, field, 0, 12);
        List<String> problems = new ArrayList<>();
        boss.setTarget(knight);
        boss.forceAttack(Attack.WORLD_THROW);
        float[] hp = {knight.getHealth()};
        helper.runAfterDelay(70, () -> {
            List<CreatorWorkEntity> balls = works(field, CreatorWorkEntity.Kind.WORLD);
            if (balls.size() != 1 || balls.getFirst().wantedSize() < 5.0f) {
                problems.add("Die Welt ist nicht gewachsen: " + balls.size());
            }
            if (!boss.hasFlag(SchrolliEntity.FLAG_ORB)) {
                problems.add("Er hält die kleine Kugel noch in der Hand");
            }
            helper.runAfterDelay(40, () -> {
                if (knight.getHealth() >= hp[0]) {
                    problems.add("Der Einschlag traf ihn nicht");
                }
                List<CreatorWorkEntity> rolling = works(field, CreatorWorkEntity.Kind.WORLD);
                if (rolling.isEmpty()) {
                    problems.add("Sie rollt nicht");
                    finish(helper, field, "Weltenwurf", problems);
                    return;
                }
                CreatorWorkEntity ball = rolling.getFirst();
                Vec3 from = ball.position();
                double[] most = {0.0};
                helper.onEachTick(() -> most[0] = Math.max(most[0], ball.isRemoved() ? 0.0 : Math.hypot(ball.getX() - field.origin().getX(), ball.getZ() - field.origin().getZ())));
                helper.runAfterDelay(50, () -> {
                    if (!ball.isRemoved() && ball.position().distanceTo(from) < 8.0) {
                        problems.add(String.format("Sie kam nur %.1f Blöcke weit", ball.position().distanceTo(from)));
                    }
                    if (boss.hasFlag(SchrolliEntity.FLAG_ORB)) {
                        problems.add("Er hat keine neue Weltkugel");
                    }
                    helper.runAfterDelay(380, () -> {
                        if (!ball.isRemoved()) {
                            problems.add("Sie rollt nach zwanzig Sekunden noch immer");
                        }
                        if (most[0] > 62.0) {
                            problems.add(String.format("Sie rollte %.0f Blöcke weit hinaus", most[0]));
                        }
                        finish(helper, field, "Weltenwurf", problems);
                    });
                });
            });
        });
    }

    /** Sturm der Elemente: Jede der vier Gewalten trifft den, der stehen bleibt. */
    private static void elements(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 26, 40);
        SchrolliEntity boss = SchrolliGameTests.schrolli(level, field.origin());
        LivingEntity knight = SchrolliGameTests.dummy(level, field.origin().offset(0, 0, 9));
        List<String> problems = new ArrayList<>();
        boss.setTarget(knight);
        boss.forceAttack(Attack.ELEMENTS);
        float[] hp = {knight.getHealth()};
        helper.runAfterDelay(98, () -> {
            if (knight.getHealth() >= hp[0]) {
                problems.add("Flut und Feuer trafen ihn nicht");
            }
            hp[0] = knight.getHealth();
            helper.runAfterDelay(38, () -> {
                if (knight.getHealth() >= hp[0]) {
                    problems.add("Das Eis traf ihn nicht");
                }
                hp[0] = knight.getHealth();
                helper.runAfterDelay(54, () -> {
                    if (knight.getHealth() >= hp[0]) {
                        problems.add("Die Blitze trafen ihn nicht");
                    }
                    finish(helper, field, "Sturm der Elemente", problems);
                });
            });
        });
    }

    /** Zeitumkehr: Wer fünf Sekunden lang gewandert ist, steht danach wieder am Anfang. */
    private static void rewind(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 27, 30);
        SchrolliEntity boss = SchrolliGameTests.schrolli(level, field.origin());
        LivingEntity knight = victim(level, field, -12, 8);
        List<String> problems = new ArrayList<>();
        boss.forceTrueForm();
        boss.setTarget(knight);
        boss.forceAttack(Attack.GUARD);
        boolean[] walks = {true};
        List<Vec3> path = new ArrayList<>();
        helper.onEachTick(() -> {
            if (walks[0]) {
                knight.setPos(knight.getX() + 0.12, knight.getY(), knight.getZ());
                path.add(knight.position());
            }
        });
        helper.runAfterDelay(62, () -> {
            boss.forceAttack(Attack.REWIND);
            helper.runAfterDelay(50, () -> {
                walks[0] = false;
                helper.runAfterDelay(16, () -> {
                    Vec3 then = path.get(Math.max(0, path.size() - 100));
                    double off = Math.hypot(knight.getX() - then.x, knight.getZ() - then.z);
                    if (off > 2.0) {
                        problems.add(String.format("Er steht %.1f Blöcke von dort, wo er vor fünf Sekunden war (ging %.1f)", off, path.getLast().distanceTo(then)));
                    }
                    float hp = knight.getHealth();
                    helper.runAfterDelay(20, () -> {
                        if (knight.getHealth() >= hp) {
                            problems.add("Aus dem Kreis brach kein Licht");
                        }
                        finish(helper, field, "Zeitumkehr", problems);
                    });
                });
            });
        });
    }

    /** Alte Bosse rufen: Abbilder erscheinen (es gibt die Wesen wirklich), schlagen zu und vergehen. */
    private static void echoes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 28, 44);
        SchrolliEntity boss = SchrolliGameTests.schrolli(level, field.origin());
        LivingEntity knight = SchrolliGameTests.dummy(level, field.origin().offset(0, 0, 8));
        List<String> problems = new ArrayList<>();
        boss.forceTrueForm();
        boss.setTarget(knight);
        boss.forceAttack(Attack.ECHOES);
        float hp = knight.getHealth();
        helper.runAfterDelay(52, () -> {
            List<CreatorWorkEntity> images = works(field, CreatorWorkEntity.Kind.ECHO);
            if (images.size() != 5) {
                problems.add(images.size() + " Abbilder statt fünf");
            }
            for (CreatorWorkEntity image : images) {
                if (!BuiltInRegistries.ENTITY_TYPE.containsKey(Identifier.parse(image.what()))) {
                    problems.add("Es gibt kein Wesen " + image.what());
                }
            }
            helper.runAfterDelay(130, () -> {
                if (knight.getHealth() >= hp - 20.0f) {
                    problems.add(String.format("Sie taten ihm kaum etwas (%.0f)", hp - knight.getHealth()));
                }
                if (!works(field, CreatorWorkEntity.Kind.ECHO).isEmpty()) {
                    problems.add("Abbilder sind geblieben");
                }
                finish(helper, field, "Alte Bosse", problems);
            });
        });
    }

    /** Deine Waffe kopieren: Er hält sie, ficht damit, und am Ende ist sie fort; mit leeren Händen gibt es nichts zu holen. */
    private static void copy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 29, 30);
        SchrolliEntity boss = SchrolliGameTests.schrolli(level, field.origin());
        LivingEntity knight = SchrolliGameTests.dummy(level, field.origin().offset(0, 0, 7));
        List<String> problems = new ArrayList<>();
        knight.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_AXE));
        boss.setTarget(knight);
        boss.forceAttack(Attack.GUARD);
        boss.forceAttack(Attack.COPY_WEAPON);
        float hp = knight.getHealth();
        helper.runAfterDelay(30, () -> {
            if (!boss.copied().is(Items.NETHERITE_AXE)) {
                problems.add("Er hält " + boss.copied());
            }
            helper.runAfterDelay(114, () -> {
                if (!boss.copied().isEmpty()) {
                    problems.add("Die Waffe ist geblieben");
                }
                if (knight.getHealth() >= hp) {
                    problems.add("Kein Hieb traf");
                }
                knight.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                boss.setTarget(knight);
                boss.forceAttack(Attack.COPY_WEAPON);
                helper.runAfterDelay(4, () -> {
                    if (boss.currentAttack() == Attack.COPY_WEAPON) {
                        problems.add("Er kopiert leere Hände");
                    }
                    finish(helper, field, "Waffe kopieren", problems);
                });
            });
        });
    }

    /** Die Sonne verschlingen: Er jagt aus dem Dunkeln, trifft den Stehenden und bleibt dabei in seinem Hof. */
    private static void dark(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SchrolliGameTests.Field field = SchrolliGameTests.field(helper, 30, 44);
        SchrolliEntity boss = SchrolliGameTests.schrolli(level, field.origin());
        LivingEntity knight = SchrolliGameTests.dummy(level, field.origin().offset(0, 0, 8));
        List<String> problems = new ArrayList<>();
        boss.forceTrueForm();
        boss.setTarget(knight);
        boss.forceAttack(Attack.SUN_EATER);
        double[] most = {0.0};
        float[] last = {knight.getHealth()};
        int[] hits = {0};
        helper.onEachTick(() -> {
            most[0] = Math.max(most[0], Math.hypot(boss.getX() - field.origin().getX(), boss.getZ() - field.origin().getZ()));
            hits[0] += knight.getHealth() < last[0] - 1.0f ? 1 : 0;
            last[0] = knight.getHealth();
        });
        helper.runAfterDelay(148, () -> {
            if (boss.currentAttack() != Attack.SUN_EATER) {
                problems.add("Die Kunst brach ab: " + boss.currentAttack());
            }
            if (hits[0] < 3) {
                problems.add("Vier Mal gejagt, nur " + hits[0] + " Mal getroffen");
            }
            if (most[0] > 62.0) {
                problems.add(String.format("Er jagte %.0f Blöcke weit hinaus", most[0]));
            }
            finish(helper, field, "Die Sonne verschlingen", problems);
        });
    }
}
