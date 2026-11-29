package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der eigenen Fortschritte (2.0): Es gibt nur noch die sechs Reiter der Mod (jeder mit Wurzel, Bild und Hintergrund,
 * keiner leer) und keinen Fortschritt von Minecraft mehr außer den unsichtbaren Rezepten; die Ränge des Heldenwegs verleiht
 * die Mod selbst – ohne dass sie Heldenerfahrung bringen.
 */
final class AdvancementGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();
    private static final List<String> TABS = List.of("kingdoms", "dragons", "hero", "worlds", "bosses", "adventure");

    static {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("advancements_tabs", () -> AdvancementGameTests::tabs));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("advancements_ranks", () -> AdvancementGameTests::ranks));
    }

    private AdvancementGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 100, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void tabs(GameTestHelper helper) {
        var manager = helper.getLevel().getServer().getAdvancements();
        Map<String, Integer> perTab = new HashMap<>();
        for (AdvancementHolder holder : manager.getAllAdvancements()) {
            Identifier id = holder.id();
            if (id.getNamespace().equals("minecraft")) {
                helper.assertTrue(id.getPath().startsWith("recipes/"), "Fortschritt von Minecraft ist noch da: " + id);
                continue;
            }
            if (!id.getNamespace().equals(KingdomsAtWar.MODID) || id.getPath().startsWith("recipes/")) {
                continue;
            }
            String tab = id.getPath().substring(0, id.getPath().indexOf('/'));
            helper.assertTrue(TABS.contains(tab), "Fortschritt außerhalb der Reiter: " + id);
            helper.assertTrue(holder.value().display().isPresent(), "Fortschritt ohne Anzeige: " + id);
            if (holder.value().parent().isEmpty()) {
                helper.assertTrue(id.getPath().endsWith("/root") && holder.value().display().get().background().isPresent(),
                        "Wurzel ohne Hintergrund (oder eine zweite Wurzel): " + id);
            }
            perTab.merge(tab, 1, Integer::sum);
        }
        for (String tab : TABS) {
            helper.assertTrue(manager.get(KingdomsAtWar.id(tab + "/root")) != null, "Reiter fehlt: " + tab);
            helper.assertTrue(perTab.getOrDefault(tab, 0) >= 10, "Reiter " + tab + " hat nur " + perTab.getOrDefault(tab, 0) + " Fortschritte");
        }
        helper.succeed();
    }

    @SuppressWarnings("removal")
    private static void ranks(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            int before = HeroLevel.of(player).experience();
            Achievements.heroLevel(player, 100);
            var manager = helper.getLevel().getServer().getAdvancements();
            for (String done : List.of("hero/rank_warrior", "hero/rank_knight", "hero/rank_hero", "hero/rank_legend")) {
                helper.assertTrue(player.getAdvancements().getOrStartProgress(manager.get(KingdomsAtWar.id(done))).isDone(), done + " fehlt");
            }
            helper.assertTrue(!player.getAdvancements().getOrStartProgress(manager.get(KingdomsAtWar.id("hero/rank_myth"))).isDone(),
                    "Mythos (120) schon auf Stufe 100");
            helper.assertValueEqual(HeroLevel.of(player).experience(), before, "Heldenerfahrung durch verliehene Ränge");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
        helper.succeed();
    }
}
