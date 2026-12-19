package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.ModKeyMappings;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.vampire.BloodPath;
import io.github.sirschrolli.kingdomsatwar.vampire.Vampirism;
import java.lang.reflect.Field;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung ({@code taste_k}, seit 3.9.1): Die Taste K öffnet nur noch den Talentbaum. Der Held von 3.9.0 (Stufe 820, sechs Kronen)
 * drückt K – der Baum geht auf, unten links der Knopf „Charakter“ mit seinem Hinweis; ein Klick darauf öffnet das Charakterfenster, K
 * schließt es. Dann wird er zum Vampir mit freien Blutpunkten: K öffnet auch für ihn den Baum, neben „Charakter“ glüht „Blutpfad“; ein
 * Klick führt zum Blutpfad, K schließt ihn. Was nach jedem Schritt offen ist, steht im Log ({@code [Taste K] …}).
 */
final class KeyTreeShowcase {
    private KeyTreeShowcase() {}

    static void keyTree(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "gamerule advance_weather false",
                "difficulty peaceful", "time set 1200", "weather clear", "gamemode survival", "effect give @s minecraft:resistance infinite 4 true",
                "clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(Showcase.tp(0.5, 0.0, 0.5, 200.0f, -4.0f));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.server(GreatTreeShowcase::meadow));
        steps.add(Step.waitTicks(30));
        steps.add(Showcase.tp(0.5, 0.0, 0.5, 200.0f, -4.0f));
        steps.add(Step.command("item replace entity @s weapon.mainhand with minecraft:diamond_sword"));
        steps.add(Step.server(level -> HeroLevel.set(GreatTreeShowcase.self(level), HugeTreeShowcase.grown())));
        steps.add(Step.waitTicks(40));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(2);
            minecraft.resizeGui();
        }));
        steps.add(Step.waitTicks(5));
        log(steps, "vorher");

        // ---- der Held drückt K: der Baum, unten links „Charakter“
        pressK(steps);
        log(steps, "nach K");
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(60));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(4));
        steps.add(GreatTreeShowcase.clear());
        steps.add(Step.screenshot("k_baum"));
        steps.add(Step.once(minecraft -> hover(minecraft, "gui.kingdomsatwar.tree.character")));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("k_baum_charakter"));
        // ---- ein Klick auf „Charakter“: das Charakterfenster; K schließt es
        steps.add(Step.once(minecraft -> click(minecraft, "gui.kingdomsatwar.tree.character")));
        log(steps, "nach Klick auf Charakter");
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(45));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(2));
        steps.add(Step.screenshot("k_charakter"));
        keyInScreen(steps);
        log(steps, "nach K im Charakterfenster");
        // ---- K bei offenem Baum schließt ihn
        pressK(steps);
        steps.add(Step.waitTicks(10));
        keyInScreen(steps);
        log(steps, "nach K im Baum");

        // ---- als Vampir (nachts, damit die Sonne ihn nicht brennt): K öffnet auch für ihn den Baum, daneben glüht „Blutpfad“
        steps.add(Step.command("time set 18000"));
        steps.add(Step.server(level -> {
            ServerPlayer player = GreatTreeShowcase.self(level);
            player.setData(ModAttachments.VAMPIRE, new Vampirism.State(true, List.of(), false));
            BloodPath.set(player, new BloodPath.Path(BloodPath.total(7) + 18, List.of(2, 1, 1, 0, 0)));
            Vampirism.feed(player, 9);
            Vampirism.update(player);
        }));
        steps.add(Step.waitTicks(30));
        pressK(steps);
        log(steps, "Vampir nach K");
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(60));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(4));
        steps.add(GreatTreeShowcase.clear());
        steps.add(Step.screenshot("k_vampir"));
        steps.add(Step.once(minecraft -> hover(minecraft, "gui.kingdomsatwar.tree.blood_path")));
        steps.add(Step.waitTicks(20));
        steps.add(Step.screenshot("k_vampir_blutpfad"));
        // ---- ein Klick auf „Blutpfad“: der Blutpfad mit dem Knopf zurück zum Baum; K schließt ihn
        steps.add(Step.once(minecraft -> click(minecraft, "gui.kingdomsatwar.tree.blood_path")));
        log(steps, "Vampir nach Klick auf Blutpfad");
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(30));
        steps.add(Step.screenshot("k_blutpfad"));
        steps.add(Step.once(minecraft -> click(minecraft, "gui.kingdomsatwar.blood_path.hero_path")));
        log(steps, "Vampir nach Klick auf Talentbaum");
        keyInScreen(steps);
        log(steps, "Vampir nach K im Baum");
        // ---- der schmalere Baum (größere GUI): passen die Knöpfe unten?
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
        }));
        steps.add(Step.waitTicks(5));
        pressK(steps);
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(60));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(4));
        steps.add(Step.screenshot("k_vampir_klein"));
        steps.add(Step.screen(minecraft -> null));

        // ---- aufräumen: wieder ein Mensch
        steps.add(Step.server(level -> {
            ServerPlayer player = GreatTreeShowcase.self(level);
            player.setData(ModAttachments.VAMPIRE, Vampirism.State.NONE);
            BloodPath.set(player, BloodPath.Path.NONE);
            Vampirism.update(player);
        }));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
        steps.add(Step.quit());
    }

    /** Die Taste K drücken, wie im Spiel (ohne offenes Fenster) – das Spiel liest den Druck im nächsten Tick. */
    private static void pressK(Deque<Step> steps) {
        steps.add(Step.once(minecraft -> KeyMapping.click(ModKeyMappings.CHARACTER.getKey())));
        steps.add(Step.waitTicks(3));
    }

    /** Die Taste K in einem offenen Fenster drücken. */
    private static void keyInScreen(Deque<Step> steps) {
        steps.add(Step.once(minecraft -> {
            Screen screen = minecraft.gui.screen();
            if (screen != null) {
                screen.keyPressed(new KeyEvent(InputConstants.KEY_K, 0, 0));
            }
        }));
        steps.add(Step.waitTicks(3));
    }

    /** Was gerade offen ist, ins Log. */
    private static void log(Deque<Step> steps, String when) {
        steps.add(Step.once(minecraft -> {
            Screen screen = minecraft.gui.screen();
            KingdomsAtWar.LOGGER.info("[Taste K] {}: {}", when, screen == null ? "kein Fenster" : screen.getClass().getSimpleName());
        }));
    }

    /** Der Knopf mit diesem Text im offenen Fenster (oder null). */
    private static @Nullable AbstractWidget button(Minecraft minecraft, String key) {
        Screen screen = minecraft.gui.screen();
        if (screen != null) {
            for (GuiEventListener child : screen.children()) {
                if (child instanceof AbstractWidget widget && widget.visible && widget.getMessage().getContents() instanceof TranslatableContents text
                        && text.getKey().equals(key)) {
                    return widget;
                }
            }
        }
        KingdomsAtWar.LOGGER.warn("[Taste K] Knopf {} fehlt", key);
        return null;
    }

    /** Die Maus auf diesen Knopf stellen (der Hinweis erscheint). */
    private static void hover(Minecraft minecraft, String key) {
        AbstractWidget widget = button(minecraft, key);
        if (widget == null) {
            return;
        }
        double scale = minecraft.getWindow().getGuiScale();
        try {
            for (String name : new String[] {"xpos", "ypos"}) {
                Field field = minecraft.mouseHandler.getClass().getDeclaredField(name);
                field.setAccessible(true);
                field.setDouble(minecraft.mouseHandler, (name.equals("xpos") ? widget.getX() + widget.getWidth() / 2.0
                        : widget.getY() + widget.getHeight() / 2.0) * scale);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Auf diesen Knopf klicken, wie mit der linken Maustaste. */
    private static void click(Minecraft minecraft, String key) {
        AbstractWidget widget = button(minecraft, key);
        Screen screen = minecraft.gui.screen();
        if (widget == null || screen == null) {
            return;
        }
        screen.mouseClicked(new MouseButtonEvent(widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0,
                new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
    }
}
