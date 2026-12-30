package io.github.sirschrolli.kingdomsatwar.entity.mind;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

/**
 * Die kleinen Zeichen über den Köpfen (seit 2.0): Ein Fragezeichen heißt „Da war doch etwas“, ein Ausrufezeichen „Da ist er!“, ein Auge „Den Kniff kenne ich
 * jetzt“. Sie folgen dem Kopf und verschwinden nach einem Augenblick. (Wer sie nicht mag, schaltet sie in den Einstellungen ab.)
 */
final class Signs {
    private Signs() {}

    /** Zeigt ein Zeichen über diesem Kopf (alle in der Nähe sehen es, aber nicht zu viele auf einmal). */
    static void show(ServerLevel level, Mob mob, Prey prey, SimpleParticleType sign) {
        long now = level.getGameTime();
        if (now - prey.signed < 3L) {
            return;
        }
        prey.signed = now;
        // Anzahl 0: Die „Richtung“ kommt unverändert beim Client an – dort steht darin, zu wem das Zeichen gehört
        level.sendParticles(sign, mob.getX(), mob.getY() + mob.getBbHeight() + 0.45, mob.getZ(), 0, mob.getId(), 0.0, 0.0, 1.0);
    }
}
