package io.github.sirschrolli.kingdomsatwar.advancement;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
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
 * Verleiht die Fortschritte, die das Spiel selbst vergibt (seit 2.0): die Ränge und Titel des Heldenwegs, das Leben als Vampir
 * und die Aufträge. Beim Betreten der Welt wird nachgeholt, was ein Held schon erreicht hat (auch in älteren Welten).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Achievements {
    private Achievements() {}

    /** Verleiht {@code kingdomsatwar:<path>} ganz (wenn es ihn gibt und er noch fehlt). */
    public static void grant(ServerPlayer player, String path) {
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

    /** Alle Ränge und Titel bis zur Heldenstufe {@code level}. */
    public static void heroLevel(ServerPlayer player, int level) {
        for (HeroLevel.Rank rank : HeroLevel.Rank.values()) {
            if (rank != HeroLevel.Rank.SQUIRE && level >= rank.minLevel()) {
                grant(player, "hero/rank_" + rank.getSerializedName());
            }
        }
        for (HeroLevel.Title title : HeroLevel.Title.values()) {
            if (level >= title.minLevel()) {
                grant(player, "hero/title_" + title.getSerializedName());
            }
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            heroLevel(player, HeroLevel.of(player).level());
            if (Vampirism.isVampire(player)) {
                grant(player, "hero/vampire");
            }
        }
    }
}
