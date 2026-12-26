package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.dungeon.DungeonMasterScreen;
import io.github.sirschrolli.kingdomsatwar.client.hero.TalentTreeScreen;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterEntity;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung ({@code spaet}, seit 1.0 Beta 6): Der große Schaden kommt spät, und Manuel macht es härter. Im Talentbaum ein Krieger auf
 * Stufe 240, der alles in den Krieger gesteckt hat (die Meisterschaft der Stärke versiegelt „ab 300“, die Heldenhand „ab 500“), derselbe
 * auf Stufe 799 (die Großmeisterschaft und der Berserker versiegelt „ab 800“) und auf Stufe 800; dazu Manuels Spieltisch mit den
 * neuen Stufen.
 */
final class LateShowcase {
    /** Manuel für den Spieltisch (die Kennung auf dem Server – im Einzelspiel dieselbe wie im Spiel). */
    private static volatile int manuel = -1;

    private LateShowcase() {}

    /** Ein Held dieser Stufe, der alles, was er lernen kann, in diese Äste steckt – Knoten für Knoten in der Reihenfolge des Baums. */
    static HeroLevel.Hero greedy(int level, HeroSkill.Branch... branches) {
        HeroLevel.Hero hero = new HeroLevel.Hero(HeroLevel.total(level), List.of(), 0);
        Set<HeroSkill.Branch> wanted = Set.of(branches);
        for (HeroSkill.Branch branch : branches) {
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.branch() == branch && wanted.contains(branch)) {
                    while (HeroLevel.blocked(hero, skill) == null) {
                        hero = hero.with(skill, hero.rank(skill) + 1);
                    }
                }
            }
        }
        return hero;
    }

    /** Der Krieger: erst der Stamm des Kampfes und der Krieger, was übrig ist in den Waldläufer und den Wächter. */
    private static HeroLevel.Hero warrior(int level) {
        return greedy(level, HeroSkill.Branch.TRUNK_COMBAT, HeroSkill.Branch.WARRIOR, HeroSkill.Branch.RANGER, HeroSkill.Branch.GUARDIAN);
    }

    static void late(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
            minecraft.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "gamerule advance_weather false",
                "difficulty normal", "time set 1200", "weather clear", "gamemode survival", "effect give @s minecraft:resistance infinite 4 true",
                "clear @s"}) {
            steps.add(Step.command(command));
        }
        steps.add(Showcase.tp(0.5, 0.0, 0.5, 200.0f, -4.0f));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.server(GreatTreeShowcase::meadow));
        steps.add(Step.waitTicks(30));
        steps.add(Showcase.tp(0.5, 0.0, 0.5, 200.0f, -4.0f));
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
        }));
        steps.add(Step.waitTicks(5));

        // ---- der Krieger auf Stufe 240: die Meisterschaft „ab 300“, die Heldenhand „ab 500“
        tree(steps, "sp_240", 240, screen -> view(screen, HeroSkill.STRENGTH_MASTERY, HeroSkill.HERO_MIGHT, 0.85f), null);
        tree(steps, "sp_240_siegel", 240, screen -> view(screen, HeroSkill.STRENGTH_MASTERY, HeroSkill.STRENGTH_MASTERY, 1.3f),
                HeroSkill.STRENGTH_MASTERY);
        // ---- auf Stufe 799: die Großmeisterschaft und der Berserker „ab 800“ – und auf Stufe 800 offen
        tree(steps, "sp_799", 799, screen -> view(screen, HeroSkill.STRENGTH_GRAND, HeroSkill.BERSERKER, 1.0f), null);
        tree(steps, "sp_800", 800, screen -> view(screen, HeroSkill.STRENGTH_GRAND, HeroSkill.BERSERKER, 1.0f), null);

        // ---- Manuels Spieltisch: die neuen Stufen (gewählt die höchste)
        if (Step.wanted("sp_manuel")) {
            steps.add(Step.server(level -> {
                DungeonMasterEntity master = ModEntities.DUNGEON_MASTER.get().create(level, EntitySpawnReason.COMMAND);
                if (master != null) {
                    master.snapTo(0.5 - 2.6 * Math.sin(Math.toRadians(200.0)), Showcase.ground, 0.5 + 2.6 * Math.cos(Math.toRadians(200.0)), 20.0f,
                            0.0f);
                    master.setYHeadRot(20.0f);
                    master.setYBodyRot(20.0f);
                    master.setNoAi(true);
                    level.addFreshEntity(master);
                    manuel = master.getId();
                }
            }));
            steps.add(Step.until(() -> manuel >= 0, 200));
            steps.add(Step.waitTicks(30));
            steps.add(Step.once(minecraft -> {
                minecraft.options.guiScale().set(2);
                minecraft.resizeGui();
            }));
            steps.add(Step.screen(minecraft -> new DungeonMasterScreen(manuel, 3, DungeonTheme.CRYPT.id())));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(30));
            steps.add(GreatTreeShowcase.clear());
            steps.add(Step.screenshot("sp_manuel"));
            steps.add(Step.screen(minecraft -> null));
            steps.add(Step.server(LateShowcase::dismiss));
        }
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
        steps.add(Step.quit());
    }

    private static void dismiss(ServerLevel level) {
        if (level.getEntity(manuel) instanceof DungeonMasterEntity master) {
            master.discard();
        }
    }

    /** Die Ansicht zwischen zwei Knoten (die Mitte), mit diesem Zoom. */
    private static void view(TalentTreeScreen screen, HeroSkill from, HeroSkill to, float zoom) {
        float[] a = TalentTreeScreen.devPos(from);
        float[] b = TalentTreeScreen.devPos(to);
        screen.devView(zoom, (a[0] + b[0]) * 0.5f, (a[1] + b[1]) * 0.5f);
    }

    /** Ein Bild des Baums für den Krieger dieser Stufe: geöffnet, gewachsen, dann die Ansicht und der Hinweis eines Knotens. */
    private static void tree(Deque<Step> steps, String name, int level, Consumer<TalentTreeScreen> view, @Nullable HeroSkill hover) {
        if (!Step.wanted(name)) {
            return;
        }
        steps.add(Step.server(world -> HeroLevel.set(GreatTreeShowcase.self(world), warrior(level))));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screen(minecraft -> new TalentTreeScreen()));
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.waitTicks(60));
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
