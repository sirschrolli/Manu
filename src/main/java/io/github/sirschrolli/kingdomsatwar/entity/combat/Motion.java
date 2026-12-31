package io.github.sirschrolli.kingdomsatwar.entity.combat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Wie sich jemand gerade wirklich bewegt (seit 2.0). Bei Monstern sagt es der Unterschied zum letzten Tick – bei Spielern steht dort auf dem Server immer null,
 * denn ihren Ort bestimmt der eigene Rechner: Dort gilt, was er zuletzt gemeldet hat.
 */
public final class Motion {
    private Motion() {}

    /** Blöcke je Tick. */
    public static Vec3 of(Entity entity) {
        return entity.isClientAuthoritative() ? entity.getKnownMovement() : entity.position().subtract(entity.oldPosition());
    }

    /** Wie schnell über den Boden (Blöcke je Tick; ein Spieler geht 0,216 und rennt 0,28). */
    public static double pace(Entity entity) {
        return of(entity).horizontalDistance();
    }

    /** Wo es in so vielen Ticks ist, wenn es weiterläuft (in der Ebene). */
    public static Vec3 ahead(Entity entity, double ticks) {
        Vec3 way = of(entity);
        return entity.position().add(way.x * ticks, 0.0, way.z * ticks);
    }
}
