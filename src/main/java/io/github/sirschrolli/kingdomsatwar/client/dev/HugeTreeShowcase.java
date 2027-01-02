package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.hero.CharacterScreen;
import io.github.sirschrolli.kingdomsatwar.client.hero.TalentTreeScreen;
import io.github.sirschrolli.kingdomsatwar.hero.HeroCrowns;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung ({@code riesiger_baum}, seit 3.9.0): der riesige Talentbaum. Ein Held auf Stufe 820 mit weit gewachsenem Baum und sechs
 * Kronen (der Verzauberer ganz voll und golden): der ganze Baum, die Mitte mit den acht Wegen, der Schrägweg der Zauberklinge, der
 * goldene Ast, die Hinweise einer Krone und eines Knotens der Lage, eine Krone, die eben errungen wird, das Charakterfenster mit den
 * acht Wegen – und draußen auf der Wiese die Feier einer Krone mit der Aura des Helden.
 */
final class HugeTreeShowcase {
    private HugeTreeShowcase() {}

    /**
     * Ein Held mit diesen Punkten – was davor nötig ist, kommt von selbst dazu: jeder Vorgänger mit genug Punkten, und für eine Krone so
     * viele Punkte in ihrem Ast, wie sie braucht (Knoten für Knoten, so weit die Stufe reicht).
     */
    static HeroLevel.Hero hero(int level, Map<HeroSkill, Integer> ranks) {
        HeroSkill[] all = HeroSkill.values();
        int[] r = new int[all.length];
        for (Map.Entry<HeroSkill, Integer> entry : ranks.entrySet()) {
            r[entry.getKey().ordinal()] = Math.max(r[entry.getKey().ordinal()], entry.getValue());
        }
        raise(all, r);
        for (HeroSkill crown : HeroSkill.crowns()) {
            if (r[crown.ordinal()] <= 0) {
                continue;
            }
            while (points(all, r, crown.branch()) < HeroSkill.CROWN_POINTS) {
                boolean added = false;
                for (HeroSkill skill : all) {
                    HeroSkill parent = skill.parent();
                    if (skill.branch() != crown.branch() || skill.crown() || r[skill.ordinal()] >= skill.max() || skill.level() > level
                            || parent != null && r[parent.ordinal()] < skill.need()) {
                        continue;
                    }
                    r[skill.ordinal()]++;
                    added = true;
                    break;
                }
                if (!added) {
                    break;
                }
            }
            raise(all, r);
        }
        List<Integer> list = new ArrayList<>();
        for (int value : r) {
            list.add(value);
        }
        HeroLevel.Hero hero = new HeroLevel.Hero(HeroLevel.total(level) + (HeroLevel.total(level + 1) - HeroLevel.total(level)) * 2 / 5, list, 38);
        if (!hero.valid() || hero.spent() > hero.earned()) {
            throw new IllegalStateException("Der Held der Vorführung ist nicht richtig verteilt: " + hero.spent() + " von " + hero.earned());
        }
        return hero;
    }

    /** Jeder Vorgänger eines Knotens mit Punkten bekommt so viele, wie der Knoten braucht (von außen nach innen). */
    private static void raise(HeroSkill[] all, int[] r) {
        for (int i = all.length - 1; i >= 0; i--) {
            HeroSkill parent = all[i].parent();
            if (r[i] > 0 && parent != null) {
                r[parent.ordinal()] = Math.max(r[parent.ordinal()], all[i].need());
            }
        }
    }

    private static int points(HeroSkill[] all, int[] r, HeroSkill.Branch branch) {
        int sum = 0;
        for (HeroSkill skill : all) {
            sum += skill.branch() == branch && !skill.crown() ? r[skill.ordinal()] : 0;
        }
        return sum;
    }

    /**
     * Der Held: Stufe 820, sechs Kronen, der Verzauberer ganz voll – und der Seelenquell wartet darauf, errungen zu werden (auch für die
     * Taste K, {@link KeyTreeShowcase}).
     */
    static HeroLevel.Hero grown() {
        return hero(820, grownRanks());
    }

    /** Die Punkte des gewachsenen Helden (auch für die Kleinode, {@link JewelShowcase}). */
    static Map<HeroSkill, Integer> grownRanks() {
        Map<HeroSkill, Integer> ranks = new EnumMap<>(HeroSkill.class);
        // Kampf: Krieger mit der Flammenklinge, Wächter, Waldläufer
        ranks.put(HeroSkill.STRENGTH, 20);
        ranks.put(HeroSkill.STRENGTH_MASTERY, 20);
        ranks.put(HeroSkill.CRITICAL, 10);
        ranks.put(HeroSkill.BLOODLUST, 5);
        ranks.put(HeroSkill.FRENZY, 10);
        ranks.put(HeroSkill.HERO_MIGHT, 30);
        ranks.put(HeroSkill.WHIRLWIND, 3);
        ranks.put(HeroSkill.DRAGONSLAYER, 12);
        ranks.put(HeroSkill.BERSERKER, 10);
        ranks.put(HeroSkill.FLAME_BLADE, 1);
        ranks.put(HeroSkill.VITALITY, 20);
        ranks.put(HeroSkill.TOUGHNESS, 20);
        ranks.put(HeroSkill.IRON_SKIN, 2);
        ranks.put(HeroSkill.HERO_HEART, 20);
        ranks.put(HeroSkill.IMMORTAL, 1);
        ranks.put(HeroSkill.AGILITY, 20);
        ranks.put(HeroSkill.ARCHERY, 20);
        ranks.put(HeroSkill.SPRINT, 3);
        ranks.put(HeroSkill.ARCHERY_MASTERY, 10);
        // Zauberklinge: Sturmrufer mit dem Kettenblitz, Runenritter
        ranks.put(HeroSkill.SPELL_POWER, 10);
        ranks.put(HeroSkill.LIGHTNING_ROD, 5);
        ranks.put(HeroSkill.CHAIN_LIGHTNING, 1);
        ranks.put(HeroSkill.MANA_STRIKE, 6);
        ranks.put(HeroSkill.RUNE_GUARD, 3);
        // Mystik: Mystiker (der Seelenquell wartet), Sterndeuter mit der Sternschnuppe, Glücksritter
        ranks.put(HeroSkill.ARCANA, 20);
        ranks.put(HeroSkill.MANA_FLOW, 10);
        ranks.put(HeroSkill.CLARITY, 5);
        ranks.put(HeroSkill.HERO_SPIRIT, 10);
        HeroSkill well = HeroSkill.SOUL_WELL;
        ranks.put(java.util.Objects.requireNonNull(well.parent()), well.need());
        ranks.put(HeroSkill.STAR_LUCK, 5);
        ranks.put(HeroSkill.STARSIGHT, 1);
        ranks.put(HeroSkill.SHOOTING_STAR, 1);
        ranks.put(HeroSkill.FORTUNE, 20);
        ranks.put(HeroSkill.LEARNER, 5);
        ranks.put(HeroSkill.TREASURE_HUNTER, 5);
        // Alchemie: der Verzauberer ganz voll, Alchemist
        for (HeroSkill skill : HeroSkill.values()) {
            if (skill.branch() == HeroSkill.Branch.ENCHANTER) {
                ranks.put(skill, skill.max());
            }
        }
        ranks.put(HeroSkill.POTION_TIME, 10);
        ranks.put(HeroSkill.HEALING_POWER, 5);
        // Handwerk, Siedlung, Natur, Jagd
        ranks.put(HeroSkill.SMITHING, 10);
        ranks.put(HeroSkill.MASTER_SMITH, 5);
        ranks.put(HeroSkill.MINING, 20);
        ranks.put(HeroSkill.MINING_MASTERY, 10);
        ranks.put(HeroSkill.TOOLCRAFT, 5);
        ranks.put(HeroSkill.ORE_VEIN, 1);
        ranks.put(HeroSkill.WOODCUTTING, 10);
        ranks.put(HeroSkill.COOKING, 5);
        ranks.put(HeroSkill.HERDER, 5);
        ranks.put(HeroSkill.FARMING, 20);
        ranks.put(HeroSkill.FARMING_MASTERY, 10);
        ranks.put(HeroSkill.HARVEST, 1);
        ranks.put(HeroSkill.GROWTH, 5);
        ranks.put(HeroSkill.FISHING, 10);
        ranks.put(HeroSkill.PACK_DAMAGE, 5);
        ranks.put(HeroSkill.PAT, 1);
        ranks.put(HeroSkill.HUNT_TRACK, 3);
        return ranks;
    }

    static void tree(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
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
        steps.add(Step.command("item replace entity @s armor.chest with minecraft:iron_chestplate"));
        steps.add(Step.command("item replace entity @s armor.head with minecraft:iron_helmet"));
        steps.add(Step.server(level -> HeroLevel.set(GreatTreeShowcase.self(level), grown())));
        steps.add(Step.waitTicks(40));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(2);
            minecraft.resizeGui();
        }));
        steps.add(Step.waitTicks(5));

        // ---- der ganze Baum, die Mitte, der Schrägweg der Zauberklinge, der goldene Ast
        shot(steps, "rb_ganz", TalentTreeScreen::devWhole, null);
        shot(steps, "rb_mitte", screen -> screen.devView(0.72f, 0.0f, 0.0f), null);
        shot(steps, "rb_zauberklinge", screen -> {
            float[] p = TalentTreeScreen.devPos(HeroSkill.RUNE_GUARD);
            screen.devView(0.78f, p[0] + 20.0f, p[1] + 10.0f);
        }, null);
        shot(steps, "rb_gold", screen -> {
            float[] p = TalentTreeScreen.devPos(HeroSkill.SPELL_WARD);
            screen.devView(0.8f, p[0] + 20.0f, p[1] + 30.0f);
        }, null);
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
        }));
        // ---- die Hinweise: eine Krone, ein Knoten der Lage
        shot(steps, "rb_krone", screen -> {
            float[] p = TalentTreeScreen.devPos(HeroSkill.CHAIN_LIGHTNING);
            screen.devView(1.15f, p[0] + 75.0f, p[1] + 45.0f);
        }, HeroSkill.CHAIN_LIGHTNING);
        shot(steps, "rb_lage", screen -> {
            float[] p = TalentTreeScreen.devPos(HeroSkill.W_CROWD);
            screen.devView(1.15f, p[0] + 75.0f, p[1] + 45.0f);
        }, HeroSkill.W_CROWD);
        // ---- eine Krone wird errungen: der Seelenquell, während der Baum offen ist
        if (Step.wanted("rb_feier")) {
            steps.add(Step.screen(minecraft -> new TalentTreeScreen()));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(60));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(GreatTreeShowcase.dev(screen -> {
                float[] p = TalentTreeScreen.devPos(HeroSkill.SOUL_WELL);
                screen.devView(0.95f, p[0] - 40.0f, p[1] + 10.0f);
            }));
            steps.add(Step.waitTicks(10));
            steps.add(Step.server(level -> HeroLevel.spend(GreatTreeShowcase.self(level), HeroSkill.SOUL_WELL)));
            steps.add(Step.waitTicks(9));
            steps.add(GreatTreeShowcase.clear());
            steps.add(Step.screenshot("rb_feier"));
            steps.add(Step.screen(minecraft -> null));
        }
        // ---- das Charakterfenster mit den acht Wegen und dem Knopf der Aura
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(2);
            minecraft.resizeGui();
        }));
        if (Step.wanted("rb_charakter")) {
            steps.add(Step.screen(minecraft -> new CharacterScreen()));
            steps.add(Step.waitTicks(4));
            steps.add(Step.once(minecraft -> {
                if (minecraft.gui.screen() instanceof CharacterScreen screen) {
                    screen.devTab(0);
                }
            }));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(45));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(2));
            steps.add(GreatTreeShowcase.clear());
            steps.add(Step.screenshot("rb_charakter"));
            steps.add(Step.screen(minecraft -> null));
        }
        // ---- draußen: eine Krone wird errungen – die Feier und die Aura, von vorn gesehen (wie die anderen sie sehen)
        if (Step.wanted("rb_aura")) {
            steps.add(Step.command("time set 11600"));
            steps.add(Showcase.tp(0.5, 0.0, 0.5, 200.0f, 8.0f));
            steps.add(Step.server(level -> {
                HeroCrowns.devSelf = true;
                ServerPlayer player = GreatTreeShowcase.self(level);
                HeroLevel.Hero hero = HeroLevel.of(player);
                // der Seelenquell noch einmal frei (falls er im Baum schon errungen wurde), um ihn draußen zu erringen
                HeroLevel.set(player, hero.with(HeroSkill.SOUL_WELL, 0));
            }));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT)));
            steps.add(Step.waitTicks(60));
            steps.add(Step.server(level -> HeroLevel.spend(GreatTreeShowcase.self(level), HeroSkill.SOUL_WELL)));
            steps.add(Step.waitTicks(8));
            steps.add(GreatTreeShowcase.clear());
            steps.add(Step.screenshot("rb_aura"));
            steps.add(Step.waitTicks(90));
            steps.add(GreatTreeShowcase.clear());
            steps.add(Step.screenshot("rb_aura_ruhe"));
            steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
            steps.add(Step.server(level -> HeroCrowns.devSelf = false));
        }
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
        steps.add(Step.quit());
    }

    /** Ein Bild des Baums: geöffnet, gewachsen, dann die Ansicht und der Hinweis eines Knotens. */
    private static void shot(Deque<Step> steps, String name, Consumer<TalentTreeScreen> view, @Nullable HeroSkill hover) {
        if (!Step.wanted(name)) {
            return;
        }
        steps.add(Step.screen(minecraft -> new TalentTreeScreen()));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(60));
        // das Schließen und Öffnen der Fenster stellt die Maus in die Mitte (das Ereignis kommt einen Moment später): noch einmal in die Ecke
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(GreatTreeShowcase.dev(view));
        if (hover != null) {
            steps.add(GreatTreeShowcase.dev(screen -> screen.devHover(hover)));
        }
        steps.add(Step.waitTicks(8));
        steps.add(GreatTreeShowcase.clear());
        steps.add(Step.screenshot(name));
        steps.add(Step.screen(minecraft -> null));
    }
}
