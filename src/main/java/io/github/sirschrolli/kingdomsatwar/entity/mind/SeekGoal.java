package io.github.sirschrolli.kingdomsatwar.entity.mind;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Laufen und Blicken eines Monsters ohne Ziel, solange es etwas im Kopf hat (seit 2.0): Es horcht, geht nachsehen, folgt einer Spur, sucht, lauert – siehe
 * {@link Mind#seek()}. Es drängt sich nur vor das Umherstreifen; was das Monster Eigenes tut (Flucht vor der Sonne, Marschieren, Schlafen …), geht vor.
 */
public final class SeekGoal extends Goal {
    private final Mind mind;

    SeekGoal(Mind mind) {
        this.mind = mind;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return this.mind.seeking() && !this.mind.busy() && Combat.free(this.mind.mob(), this);
    }

    @Override
    public boolean canContinueToUse() {
        return this.mind.seeking() && !this.mind.busy();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        this.mind.seek();
    }

    @Override
    public void stop() {
        if (this.mind.mob().getTarget() == null) {
            this.mind.mob().getNavigation().stop();
        }
    }
}
