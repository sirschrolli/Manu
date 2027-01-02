package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import java.util.EnumSet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Abstand halten (Schützen und Zauberer der Dungeons): Ist das Ziel näher als {@code near}, weicht es zurück; ist es weiter als
 * {@code far} oder nicht zu sehen, rückt es nach; dazwischen bleibt es stehen und tritt hin und wieder seitwärts.
 */
public class KeepDistanceGoal extends Goal {
    private final DungeonMonster mob;
    private final double near;
    private final double far;
    private final double speed;
    private int repath;

    public KeepDistanceGoal(DungeonMonster mob, double near, double far, double speed) {
        this.mob = mob;
        this.near = near;
        this.far = far;
        this.speed = speed;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = this.mob.getTarget();
        return target != null && target.isAlive() && !this.mob.rooted();
    }

    @Override
    public boolean canContinueToUse() {
        return this.canUse();
    }

    @Override
    public void stop() {
        this.mob.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = this.mob.getTarget();
        if (target == null) {
            return;
        }
        this.mob.getLookControl().setLookAt(target, 30.0f, 30.0f);
        if (--this.repath > 0) {
            return;
        }
        this.repath = 10 + this.mob.getRandom().nextInt(10);
        double d = this.mob.distanceTo(target);
        boolean sees = this.mob.getSensing().hasLineOfSight(target);
        if (d > this.far || !sees) {
            this.mob.getNavigation().moveTo(target, this.speed);
        } else if (d < this.near) {
            Vec3 away = DefaultRandomPos.getPosAway(this.mob, 8, 4, target.position());
            if (away != null) {
                this.mob.getNavigation().moveTo(away.x, away.y, away.z, this.speed * 1.15);
            }
        } else if (this.mob.getRandom().nextInt(3) == 0) {
            Vec3 side = this.sidestep(target);
            if (side != null) {
                this.mob.getNavigation().moveTo(side.x, side.y, side.z, this.speed * 0.8);
            }
        } else {
            this.mob.getNavigation().stop();
        }
    }

    private @Nullable Vec3 sidestep(LivingEntity target) {
        Vec3 to = target.position().subtract(this.mob.position());
        Vec3 side = new Vec3(-to.z, 0.0, to.x).normalize().scale(this.mob.getRandom().nextBoolean() ? 3.0 : -3.0);
        Vec3 at = this.mob.position().add(side);
        return Mth.floor(at.y) == this.mob.getBlockY() ? at : null;
    }
}
