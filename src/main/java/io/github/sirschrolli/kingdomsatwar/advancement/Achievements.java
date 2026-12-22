package io.github.sirschrolli.kingdomsatwar.advancement;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.hero.HeroAbility;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import io.github.sirschrolli.kingdomsatwar.vampire.Vampirism;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Verleiht die Fortschritte, die das Spiel selbst vergibt (seit 2.0): das Leben als Vampir, die Aufträge, den Talentbaum und was die
 * Teile der Mod sonst feiern (bis 3.7 auch die Ränge und Titel des Heldenwegs – seit dem großen Talentbaum gibt es sie nicht mehr). Beim
 * Betreten der Welt wird nachgeholt, was ein Held schon erreicht hat (auch in älteren Welten).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Achievements {
    private Achievements() {}

    /**
     * Verleiht {@code kingdomsatwar:<path>} ganz (wenn es ihn gibt und er noch fehlt). Jeder Ruf zählt außerdem auf der Strichliste, wenn
     * es dort etwas zu erreichen gibt (seit 1.0 Beta 19, {@link Tally}).
     */
    public static void grant(ServerPlayer player, String path) {
        Tally.add(player, path);
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        if (holder == null) {
            return;
        }
        AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
        if (progress.isDone()) {
            return;
        }
        List<String> remaining = new ArrayList<>();
        progress.getRemainingCriteria().forEach(remaining::add);
        for (String criterion : remaining) {
            player.getAdvancements().award(holder, criterion);
        }
    }

    /** Verleiht ein einzelnes Kriterium von {@code kingdomsatwar:<path>} (seit 3.6.4, z. B. ein Sternbild von allen). */
    public static void grantCriterion(ServerPlayer player, String path, String criterion) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        if (holder != null) {
            player.getAdvancements().award(holder, criterion);
        }
    }

    /**
     * Die Fortschritte des Talentbaums (seit 3.8.0): der erste Punkt, die erste Fähigkeit, das Streicheln, eine volle Meisterschaft,
     * ein Punkt in einer Großmeisterschaft und das Licht der Unsterblichkeit.
     */
    public static void tree(ServerPlayer player) {
        HeroLevel.Hero hero = HeroLevel.of(player);
        if (hero.spent() <= 0) {
            return;
        }
        grant(player, "hero/first_talent");
        if (HeroAbility.count(hero) > 0) {
            grant(player, "hero/ability");
        }
        if (hero.rank(HeroSkill.PAT) > 0) {
            grant(player, "hero/pat");
        }
        if (hero.rank(HeroSkill.IMMORTAL) > 0) {
            grant(player, "hero/immortal");
        }
        // seit 1.0 Beta 7: die Legende in der Mitte
        if (hero.rank(HeroSkill.LEGEND) > 0) {
            grant(player, "hero/legend");
        }
        if (hero.rank(HeroSkill.LEGEND) >= HeroSkill.LEGEND.max()) {
            grant(player, "hero/living_legend");
        }
        int crowns = 0;
        for (HeroSkill skill : HeroSkill.values()) {
            if (skill.mastery() && hero.rank(skill) >= skill.max()) {
                grant(player, "hero/mastery");
            }
            if (skill.grand() && hero.rank(skill) > 0) {
                grant(player, "hero/grand");
            }
            if (skill.crown() && hero.rank(skill) > 0) {
                crowns++;
            }
        }
        // seit 3.9.0: die Kronen und die vollendeten Äste
        if (crowns > 0) {
            grant(player, "hero/crown");
        }
        if (crowns >= 5) {
            grant(player, "hero/crowns");
        }
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            if (!branch.trunk() && HeroLevel.full(hero, branch)) {
                grant(player, "hero/full_branch");
                break;
            }
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (Vampirism.isVampire(player)) {
                grant(player, "hero/vampire");
            }
            tree(player);
        }
    }
}
