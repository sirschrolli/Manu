package io.github.sirschrolli.kingdomsatwar.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

/**
 * Geworfene Waffen (seit 1.1): Dreizack, Sturmdreizack, Wurfmesser, Wurfaxt und Speere sind – anders als Pfeile – Einzelstücke, die ihr
 * Werfer wiederhaben will. Wer ein Geschoss ablenkt, dem gehört danach dessen Flug; eine geworfene Waffe bleibt aber die ihres Werfers.
 * (Vorher kam ein Dreizack mit Treue nach dem Ablenken beim Schildträger an oder verging bei dem Boss, der ihn abwehrte.) Und wo Geschosse
 * verschwinden, fällt sie als Gegenstand heraus.
 */
public final class ThrownGear {
    private ThrownGear() {}

    /** Ist das eine geworfene Waffe, die man wieder aufheben kann (kein Pfeil und keine aus der Hand eines Gegners)? */
    public static boolean isWeapon(Projectile shot) {
        return shot instanceof AbstractArrow arrow && arrow.pickup == AbstractArrow.Pickup.ALLOWED && !arrow.getPickupItemStackOrigin().isEmpty()
                && !arrow.getPickupItemStackOrigin().is(ItemTags.ARROWS);
    }

    /** {@code by} hat das Geschoss abgelenkt: Es gehört jetzt ihm – eine geworfene Waffe bleibt die ihres Werfers. */
    public static void turnedBy(Projectile shot, Entity by) {
        if (!isWeapon(shot)) {
            shot.setOwner(by);
        }
    }

    /** Das Geschoss verschwindet (im Wirbel eines Bosses, am Ende eines Kampfs): Eine geworfene Waffe fällt dort zu Boden. */
    public static void swallow(ServerLevel level, Projectile shot) {
        if (isWeapon(shot)) {
            shot.spawnAtLocation(level, ((AbstractArrow) shot).getPickupItemStackOrigin().copy(), 0.1f);
        }
        shot.discard();
    }
}
