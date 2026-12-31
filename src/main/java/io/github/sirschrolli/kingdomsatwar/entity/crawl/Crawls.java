package io.github.sirschrolli.kingdomsatwar.entity.crawl;

import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;

/** Ein Wesen, das über Wände und Decken krabbelt (seit 2.0). Seine Klasse reicht dem {@link Crawler} ein paar Fragen und jeden Tick weiter. */
public interface Crawls {
    /** Seine Klettermaschine (nur auf dem Server; auf dem Bildschirm {@code null}). */
    @Nullable Crawler crawler();

    /** Wie gern es über Wände und Decke geht (0 bis 1). */
    default float climbs() {
        return 0.5f;
    }

    /** Wie gern es sich am Faden herablässt, statt sich fallen zu lassen (0 bis 1). */
    default float threads() {
        return 0.4f;
    }

    /** Hält es sich gerade an einer Wand, an der Decke oder an seinem Faden (Server und Bildschirm)? */
    static boolean holds(Mob mob) {
        if (mob instanceof Crawls crawls && crawls.crawler() != null) {
            return crawls.crawler().holds();
        }
        Cling cling = mob.getExistingDataOrNull(ModAttachments.CLING.get());
        return cling != null && (cling.face() != net.minecraft.core.Direction.DOWN || cling.thread() > 0.0f);
    }

    /** Was tut es gerade (Server und Bildschirm)? */
    static SpiderAct act(Mob mob) {
        if (mob instanceof Crawls crawls && crawls.crawler() != null) {
            return crawls.crawler().act();
        }
        Cling cling = mob.getExistingDataOrNull(ModAttachments.CLING.get());
        return cling == null ? SpiderAct.NONE : cling.act();
    }

    /** Lauert es reglos auf Beute (und beachtet deshalb niemanden, der ihm nicht nahe genug kommt)? */
    static boolean lurks(Mob mob) {
        return mob instanceof Crawls crawls && crawls.crawler() != null && crawls.crawler().lurking();
    }
}
