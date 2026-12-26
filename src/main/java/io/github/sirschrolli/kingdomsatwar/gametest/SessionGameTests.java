package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTraps;
import io.github.sirschrolli.kingdomsatwar.world.SessionState;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Beim Wechsel der Welt bleibt nichts zurück (seit 1.0 Beta 16): Alles, was sich die Mod nur für die laufende Welt merkt, steht in
 * {@link SessionState} und wird beim Schließen geleert – und was sich in der Welt nur für kurze Zeit ändert, wird vorher zurückgenommen.
 */
final class SessionGameTests {
    private static final Identifier PLATFORM = KingdomsAtWar.id("test_platform");
    private static final String BASE = "io.github.sirschrolli.kingdomsatwar.";
    /** Pakete ohne Zustand einer Welt: nur Client, Datenerzeugung, Tests, Register und Eingriffe in Minecraft. */
    private static final List<String> SKIP = List.of("client.", "datagen.", "gametest.", "registry.", "mixin.");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STATE = test("session_state", SessionGameTests::state);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PLATE = test("session_crumbled_plate", SessionGameTests::plate);

    private SessionGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> function) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> function);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(STATE, PLATE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, PLATFORM, 200, 0, true, Rotation.NONE, false, 1, 1, false, 0)));
        }
    }

    /** Nur für den Test: So leert {@link SessionState} eine Sammlung. */
    private static final List<String> SOMETHING = new ArrayList<>();

    /** Jede Sammlung und jeder Wert aus {@link SessionState} gibt es wirklich – und keine veränderliche Sammlung der Mod fehlt darin. */
    private static void state(GameTestHelper helper) {
        Set<String> known = new HashSet<>(SessionState.names());
        List<String> wrong = new ArrayList<>();
        for (String name : known) {
            Field field = SessionState.field(name.substring(0, name.indexOf('#')), name.substring(name.indexOf('#') + 1));
            if (field == null) {
                wrong.add(name + " gibt es nicht");
            }
        }
        for (Field field : SessionState.fields()) {
            try {
                Object value = field.get(null);
                if (!(value instanceof Map<?, ?>) && !(value instanceof Collection<?>)) {
                    wrong.add(field + " ist keine Sammlung");
                }
            } catch (IllegalAccessException e) {
                wrong.add(field + ": " + e);
            }
        }
        helper.assertTrue(wrong.isEmpty(), "Zustand der Welt: " + wrong);
        int classes = 0;
        List<String> missing = new ArrayList<>();
        for (var data : ModList.get().getModFileById(KingdomsAtWar.MODID).getFile().getScanResult().getClasses()) {
            String name = data.clazz().getClassName();
            if (!name.startsWith(BASE) || SKIP.stream().anyMatch(name.substring(BASE.length())::startsWith)) {
                continue;
            }
            classes++;
            try {
                Class<?> type = Class.forName(name, false, SessionState.class.getClassLoader());
                for (Field field : type.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers())
                            || !Map.class.isAssignableFrom(field.getType()) && !Collection.class.isAssignableFrom(field.getType())) {
                        continue;
                    }
                    String id = name.substring(BASE.length()) + "#" + field.getName();
                    if (known.contains(id) || SessionState.SAME_EVERYWHERE.contains(id)) {
                        continue;
                    }
                    field.setAccessible(true);
                    Object value = field.get(null);
                    // was noch leer ist, füllt sich vielleicht später (sonst hinge das Ergebnis davon ab, welcher Test vorher lief)
                    if (value == null || mutable(value)) {
                        missing.add(id + " (" + (value == null ? "noch leer" : value.getClass().getSimpleName()) + ")");
                    }
                }
            } catch (ReflectiveOperationException | LinkageError e) {
                missing.add(name + ": " + e);
            }
        }
        helper.assertTrue(classes > 500, "nur " + classes + " Klassen gefunden");
        helper.assertTrue(missing.isEmpty(), "Sammlungen, die beim Wechsel der Welt nicht geleert werden: " + missing);
        // und das Leeren selbst
        SOMETHING.add("etwas");
        try {
            Field something = SessionGameTests.class.getDeclaredField("SOMETHING");
            something.setAccessible(true);
            SessionState.clear(something);
        } catch (NoSuchFieldException e) {
            helper.fail("SOMETHING fehlt");
        }
        helper.assertTrue(SOMETHING.isEmpty(), "Leeren hinterlässt " + SOMETHING);
        helper.succeed();
    }

    /** Merkt sich diese Sammlung etwas über die Zeit? (Unveränderliche nicht, und was an seinen Wesen und Welten hängt, vergeht mit ihnen.) */
    private static boolean mutable(Object value) {
        String type = value.getClass().getName();
        if (type.startsWith("java.util.ImmutableCollections") || type.startsWith("java.util.Collections$Unmodifiable")
                || type.startsWith("java.util.Collections$Empty") || type.startsWith("java.util.Collections$Singleton")
                || type.startsWith("com.google.common.collect.") || type.startsWith("java.util.Arrays$")) {
            return false;
        }
        if (value instanceof WeakHashMap<?, ?> || type.startsWith("java.util.Collections$Synchronized")
                || type.startsWith("java.util.Collections$SetFromMap")) {
            return false;
        }
        // Tabellen über alle Werte eines Aufzählungstyps und Mengen davon sind Nachschlagewerke
        return !(value instanceof EnumMap<?, ?>) && !(value instanceof java.util.EnumSet<?>);
    }

    /** Eine weggebrochene Bodenplatte kommt beim Schließen der Welt wieder; wer in der Grube steht, steht danach auf ihr. */
    private static void plate(GameTestHelper helper) {
        BlockPos hole = new BlockPos(2, 2, 2);
        var before = Blocks.STONE_BRICKS.defaultBlockState();
        helper.setBlock(hole.below(), Blocks.STONE);
        helper.setBlock(hole, Blocks.AIR);
        var stand = helper.spawn(EntityTypes.ARMOR_STAND, hole);
        stand.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2.1, 2.5)));
        DungeonTraps.putBack(helper.getLevel(), helper.absolutePos(hole), before);
        helper.assertValueEqual(helper.getBlockState(hole), before, "Platte");
        helper.assertTrue(stand.getY() >= helper.absolutePos(hole).getY() + 1.0, "Wer in der Grube stand, ist eingemauert");
        stand.discard();
        helper.succeed();
    }
}
