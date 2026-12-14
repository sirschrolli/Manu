package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.hero.CharacterScreen;
import io.github.sirschrolli.kingdomsatwar.client.hero.TalentTreeScreen;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Vorführung ({@code talent}, seit 3.6.2): der Talentbaum. Ein frischer Held (alle Punkte frei, nur die Anfänge der Äste offen),
 * ein Held auf Stufe 330 mit halb gewachsenem Baum (Kampf und Handwerk), der Hinweis eines Knotens, ein Punkt, der die Meisterschaft
 * der Zauberkunst öffnet, und das Charakterfenster mit dem Weg in den Baum.
 */
final class TalentShowcase {
    private TalentShowcase() {}

    /** Der Held der Vorführung: Stufe 330, ein halb gewachsener Baum; ein paar Punkte sind noch frei. */
    private static HeroLevel.Hero grown() {
        Map<HeroSkill, Integer> ranks = new java.util.EnumMap<>(HeroSkill.class);
        ranks.put(HeroSkill.STRENGTH, 20);
        ranks.put(HeroSkill.STRENGTH_MASTERY, 8);
        ranks.put(HeroSkill.CRITICAL, 10);
        ranks.put(HeroSkill.BLOODLUST, 3);
        ranks.put(HeroSkill.VITALITY, 20);
        ranks.put(HeroSkill.VITALITY_MASTERY, 5);
        ranks.put(HeroSkill.TOUGHNESS, 12);
        ranks.put(HeroSkill.STEADFAST, 4);
        ranks.put(HeroSkill.AGILITY, 10);
        ranks.put(HeroSkill.ARCHERY, 6);
        ranks.put(HeroSkill.ARCANA, 19);
        ranks.put(HeroSkill.MANA_FLOW, 5);
        ranks.put(HeroSkill.RUNE_LORE, 1);
        ranks.put(HeroSkill.FORTUNE, 12);
        ranks.put(HeroSkill.BLESSED, 5);
        ranks.put(HeroSkill.HAGGLER, 2);
        ranks.put(HeroSkill.FISHING, 20);
        ranks.put(HeroSkill.FISHING_MASTERY, 2);
        ranks.put(HeroSkill.SEAFARER, 2);
        ranks.put(HeroSkill.MINING, 20);
        ranks.put(HeroSkill.MINING_MASTERY, 2);
        ranks.put(HeroSkill.SMITHING, 10);
        ranks.put(HeroSkill.MASTER_SMITH, 4);
        ranks.put(HeroSkill.WOODCUTTING, 11);
        ranks.put(HeroSkill.FORESTER, 3);
        ranks.put(HeroSkill.FARMING, 6);
        HeroLevel.Hero hero = new HeroLevel.Hero(HeroLevel.total(330) + 5000, List.of(), 41);
        for (Map.Entry<HeroSkill, Integer> entry : ranks.entrySet()) {
            hero = hero.with(entry.getKey(), entry.getValue());
        }
        return hero;
    }

    static void talent(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(6);
            minecraft.options.gamma().set(1.0);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            minecraft.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "gamerule advance_weather false",
                "difficulty peaceful", "time set 9800", "weather clear", "gamemode survival", "effect give @s minecraft:resistance infinite 4 true",
                "clear @s"}) {
            steps.add(Step.command(command));
        }
        // eine Wiese am Waldrand als Hintergrund
        steps.add(Step.command("tp @s -26790 140 18830 200 4"));
        steps.add(Step.waitForChunks(1200));
        steps.add(Step.command("item replace entity @s weapon.mainhand with minecraft:diamond_sword"));
        steps.add(Step.command("item replace entity @s armor.chest with minecraft:iron_chestplate"));
        steps.add(Step.command("item replace entity @s armor.head with minecraft:iron_helmet"));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
        }));
        steps.add(Step.waitTicks(20));

        // ---- ein frischer Held auf Stufe 120: alle Punkte frei, nur die Anfänge der Äste offen – der ganze Baum
        if (Step.wanted("baum_neu")) {
            steps.add(Step.server(level -> HeroLevel.set(self(level), new HeroLevel.Hero(HeroLevel.total(120), List.of(), 12))));
            steps.add(Step.waitTicks(5));
            steps.add(Step.screen(minecraft -> new TalentTreeScreen()));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(50));
            steps.add(clear());
            steps.add(Step.screenshot("baum_neu"));
            steps.add(Step.screen(minecraft -> null));
        }
        // ---- der gewachsene Baum, ganz
        steps.add(Step.server(level -> HeroLevel.set(self(level), grown())));
        steps.add(Step.waitTicks(5));
        if (Step.wanted("baum_ganz")) {
            steps.add(Step.screen(minecraft -> new TalentTreeScreen()));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(50));
            steps.add(clear());
            steps.add(Step.screenshot("baum_ganz"));
        }
        // ---- näher heran: die Krone des Kampfs
        if (Step.wanted("baum_kampf")) {
            steps.add(Step.screen(minecraft -> new TalentTreeScreen()));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(45));
            steps.add(dev(screen -> {
                float[] a = TalentTreeScreen.devPos(HeroSkill.VITALITY);
                float[] b = TalentTreeScreen.devPos(HeroSkill.ARCANA);
                screen.devView(1.05f, (a[0] + b[0]) / 2.0f, a[1] - 62.0f);
            }));
            steps.add(Step.waitTicks(8));
            steps.add(clear());
            steps.add(Step.screenshot("baum_kampf"));
        }
        // ---- der Hinweis eines Knotens: Segensglück
        if (Step.wanted("baum_knoten")) {
            steps.add(Step.screen(minecraft -> new TalentTreeScreen()));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(45));
            steps.add(dev(screen -> {
                float[] p = TalentTreeScreen.devPos(HeroSkill.BLESSED);
                screen.devView(1.3f, p[0] - 60.0f, p[1] - 10.0f);
                screen.devHover(HeroSkill.BLESSED);
            }));
            steps.add(Step.waitTicks(10));
            steps.add(clear());
            steps.add(Step.screenshot("baum_knoten"));
            steps.add(dev(screen -> screen.devHover(null)));
        }
        // ---- der zwanzigste Punkt Zauberkunst öffnet die Meisterschaft: der Ast füllt sich, ein Lichtring
        if (Step.wanted("baum_offen")) {
            steps.add(Step.screen(minecraft -> new TalentTreeScreen()));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(45));
            steps.add(dev(screen -> {
                float[] p = TalentTreeScreen.devPos(HeroSkill.ARCANA);
                screen.devView(1.25f, p[0], p[1] - 56.0f);
            }));
            steps.add(Step.waitTicks(5));
            steps.add(Step.server(level -> HeroLevel.spend(self(level), HeroSkill.ARCANA)));
            steps.add(Step.waitTicks(13));
            steps.add(clear());
            steps.add(Step.screenshot("baum_offen"));
        }
        // ---- die Krone des Handwerks: Schmied, Holzfäller, Bauer, Angler – mit dem Hinweis des Meisterschmieds
        if (Step.wanted("baum_handwerk")) {
            steps.add(Step.screen(minecraft -> new TalentTreeScreen()));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(45));
            steps.add(dev(screen -> {
                float[] a = TalentTreeScreen.devPos(HeroSkill.MINING);
                float[] b = TalentTreeScreen.devPos(HeroSkill.FISHING);
                screen.devView(1.05f, (a[0] + b[0]) / 2.0f, a[1] - 58.0f);
            }));
            steps.add(Step.waitTicks(8));
            steps.add(clear());
            steps.add(Step.screenshot("baum_handwerk"));
        }
        if (Step.wanted("baum_schmied")) {
            steps.add(Step.screen(minecraft -> new TalentTreeScreen(HeroSkill.MASTER_SMITH)));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(45));
            steps.add(dev(screen -> {
                float[] p = TalentTreeScreen.devPos(HeroSkill.MASTER_SMITH);
                screen.devView(1.3f, p[0] + 70.0f, p[1] + 52.0f);
                screen.devHover(HeroSkill.MASTER_SMITH);
            }));
            steps.add(Step.waitTicks(10));
            steps.add(clear());
            steps.add(Step.screenshot("baum_schmied"));
        }
        // ---- das Charakterfenster: der Knopf in den Baum
        if (Step.wanted("baum_charakter")) {
            steps.add(Step.screen(minecraft -> new CharacterScreen()));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(40));
            steps.add(clear());
            steps.add(Step.screenshot("baum_charakter"));
        }
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
        steps.add(Step.quit());
    }

    private static ServerPlayer self(net.minecraft.server.level.ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static Step dev(java.util.function.Consumer<TalentTreeScreen> action) {
        return Step.once(minecraft -> {
            if (minecraft.gui.screen() instanceof TalentTreeScreen screen) {
                action.accept(screen);
            }
        });
    }

    private static Step clear() {
        return Step.once(minecraft -> {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.clearTitles();
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }
}
