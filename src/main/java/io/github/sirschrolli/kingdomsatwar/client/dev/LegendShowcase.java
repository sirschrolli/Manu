package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.hero.TalentTreeScreen;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/**
 * Vorführung ({@code legende}, seit 1.0 Beta 7): die Legende in der Mitte des Talentbaums. Auf Stufe 799 versiegelt („ab 800“, mit
 * Hinweis), auf Stufe 800 der erste Punkt (die Feier), auf Stufe 850 mit 51 Punkten (mit Hinweis), auf Stufe 1000 mit allen 200.
 */
final class LegendShowcase {
    /** Die Äste, in die der Held der Bilder seine Punkte steckt – erst die acht Stämme, dann Kampf, Mystik und Handwerk. */
    private static final HeroSkill.Branch[] BRANCHES = {HeroSkill.Branch.TRUNK_COMBAT, HeroSkill.Branch.TRUNK_SPELLBLADE,
            HeroSkill.Branch.TRUNK_MYSTIC, HeroSkill.Branch.TRUNK_ALCHEMY, HeroSkill.Branch.TRUNK_CRAFT, HeroSkill.Branch.TRUNK_SETTLER,
            HeroSkill.Branch.TRUNK_NATURE, HeroSkill.Branch.TRUNK_HUNT, HeroSkill.Branch.WARRIOR, HeroSkill.Branch.GUARDIAN,
            HeroSkill.Branch.RANGER, HeroSkill.Branch.MYSTIC, HeroSkill.Branch.STARGAZER, HeroSkill.Branch.MINER, HeroSkill.Branch.SMITH};

    private LegendShowcase() {}

    /**
     * Ein Held dieser Stufe, der alles, was er lernen kann, in die Äste oben steckt – mit {@code legend} auch in die Legende (sie steht
     * beim Stamm des Kampfes, also gleich zu Anfang), sonst bleibt sie leer.
     */
    static HeroLevel.Hero hero(int level, boolean legend) {
        HeroLevel.Hero hero = new HeroLevel.Hero(HeroLevel.total(level), List.of(), 0);
        for (HeroSkill.Branch branch : BRANCHES) {
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.branch() != branch || skill.legend() && !legend) {
                    continue;
                }
                while (HeroLevel.blocked(hero, skill) == null) {
                    hero = hero.with(skill, hero.rank(skill) + 1);
                }
            }
        }
        return hero;
    }

    static void legend(Deque<Step> steps) {
        steps.add(Step.hud(false));
        steps.add(Step.once(minecraft -> {
            minecraft.options.renderDistance().set(8);
            minecraft.options.gamma().set(1.0);
            minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY);
            minecraft.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            ShowcaseRunner.hideHand = true;
        }));
        for (String command : new String[] {"gamerule spawn_monsters false", "gamerule advance_time false", "gamerule advance_weather false",
                "difficulty normal", "time set 1200", "weather clear", "gamemode survival", "clear @s"}) {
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

        Consumer<TalentTreeScreen> middle = screen -> screen.devView(1.0f, 0.0f, 6.0f);
        // ---- Stufe 799: versiegelt, „ab 800“ – und der Hinweis
        tree(steps, "le_799", hero(799, true), middle, null);
        tree(steps, "le_799_hinweis", hero(799, true), screen -> screen.devView(1.0f, 60.0f, 30.0f), HeroSkill.LEGEND);
        // ---- Stufe 800: der erste Punkt, während der Baum offen ist
        if (Step.wanted("le_feier")) {
            steps.add(Step.server(level -> HeroLevel.set(GreatTreeShowcase.self(level), partial(800))));
            steps.add(Step.waitTicks(10));
            steps.add(Step.screen(minecraft -> new TalentTreeScreen()));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(Step.waitTicks(60));
            steps.add(Step.once(Showcase::parkMouse));
            steps.add(GreatTreeShowcase.dev(middle));
            steps.add(Step.waitTicks(10));
            steps.add(Step.server(level -> HeroLevel.spend(GreatTreeShowcase.self(level), HeroSkill.LEGEND)));
            steps.add(Step.waitTicks(10));
            steps.add(GreatTreeShowcase.clear());
            steps.add(Step.screenshot("le_feier"));
            steps.add(Step.screen(minecraft -> null));
        }
        // ---- Stufe 850 mit 51 Punkten (und dem Hinweis), Stufe 1000 mit allen 200
        tree(steps, "le_850", hero(850, true), middle, null);
        tree(steps, "le_850_hinweis", hero(850, true), screen -> screen.devView(1.0f, 60.0f, 30.0f), HeroSkill.LEGEND);
        tree(steps, "le_1000", hero(HeroLevel.MAX_LEVEL, true), middle, null);
        steps.add(Step.once(minecraft -> {
            minecraft.options.guiScale().set(0);
            minecraft.resizeGui();
        }));
        steps.add(Step.quit());
    }

    /** Ein Held dieser Stufe mit leerer Legende und noch freien Punkten (nur Stämme, Krieger und Wächter gefüllt). */
    private static HeroLevel.Hero partial(int level) {
        HeroLevel.Hero hero = new HeroLevel.Hero(HeroLevel.total(level), List.of(), 0);
        for (HeroSkill.Branch branch : List.of(BRANCHES).subList(0, 10)) {
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.branch() == branch && !skill.legend()) {
                    while (HeroLevel.blocked(hero, skill) == null) {
                        hero = hero.with(skill, hero.rank(skill) + 1);
                    }
                }
            }
        }
        return hero;
    }

    /** Ein Bild des Baums für diesen Helden: geöffnet, gewachsen, dann die Ansicht und der Hinweis eines Knotens. */
    private static void tree(Deque<Step> steps, String name, HeroLevel.Hero hero, Consumer<TalentTreeScreen> view, @Nullable HeroSkill hover) {
        if (!Step.wanted(name)) {
            return;
        }
        steps.add(Step.server(world -> HeroLevel.set(GreatTreeShowcase.self(world), hero)));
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
