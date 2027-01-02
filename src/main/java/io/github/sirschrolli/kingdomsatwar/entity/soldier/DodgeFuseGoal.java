package io.github.sirschrolli.kingdomsatwar.entity.soldier;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Seit 1.1.4 kämpfen Soldaten und Söldner auch gegen Creeper (die Krieger der Reiche taten es schon) – und lassen sich nicht mit ihnen in die Luft
 * jagen: Zischt einer in der Nähe, springen sie nach ihrem Hieb zurück, bis die Lunte wieder aus ist (dafür muss sein Ziel sieben Blöcke fort
 * sein), und kommen dann wieder. So steht auch das Haus noch, vor dem gekämpft wird. Wer im Sattel sitzt oder auf einer Belagerungswaffe, weicht
 * nicht.
 */
public class DodgeFuseGoal extends Goal {
    /** So nahe (Blöcke) muss ein Creeper sein, damit seine Lunte kümmert; so weit springt man zurück; und weiter weg ist es vorbei. */
    private static final double ALARM = 5.0;
    private static final double SAFE = 8.5;
    private static final double GONE = 16.0;
    /** Wer getroffen hat (in den letzten Ticks), springt gleich zurück; sonst erst, wenn die Lunte so weit (Anteil) brennt: So kommt jeder zum Hieb. */
    private static final int STRUCK = 10;
    private static final float FUSE = 0.33f;
    /** So schnell springt jeder, ob leicht oder schwer gerüstet: gut zehn Ticks, dann ist er weit genug fort (dreißig brennt die Lunte). */
    private static final double LEAP = 0.5;

    private final PathfinderMob mob;
    private @Nullable Creeper creeper;
    private int repath;

    public DodgeFuseGoal(PathfinderMob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        // (wer gerade nicht gegen einen Creeper kämpft, sieht sich nur jedes zweite Mal um)
        if (this.mob.isPassenger() || !(this.mob.getTarget() instanceof Creeper) && (this.mob.tickCount + this.mob.getId()) % 4 > 1) {
            return false;
        }
        this.creeper = null;
        for (Creeper near : this.mob.level().getEntitiesOfClass(Creeper.class, this.mob.getBoundingBox().inflate(ALARM), this::hisses)) {
            if (this.creeper == null || this.mob.distanceToSqr(near) < this.mob.distanceToSqr(this.creeper)) {
                this.creeper = near;
            }
        }
        return this.creeper != null;
    }

    private boolean hisses(Creeper near) {
        boolean struck = near == this.mob.getLastHurtMob() && this.mob.tickCount - this.mob.getLastHurtMobTimestamp() < STRUCK;
        return near.isAlive() && (near.isIgnited() || near.getSwellDir() > 0) && near.getSwelling(1.0f) > (struck ? 0.0f : FUSE);
    }

    /** Bis die Lunte ganz aus ist; wer weit genug weg ist, wartet dort. */
    @Override
    public boolean canContinueToUse() {
        return this.creeper != null && this.creeper.isAlive() && this.creeper.getSwelling(1.0f) > 0.0f && !this.mob.isPassenger()
                && this.mob.distanceToSqr(this.creeper) < GONE * GONE;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.repath = 0;
    }

    @Override
    public void stop() {
        this.creeper = null;
        this.mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        Creeper from = this.creeper;
        if (from == null) {
            return;
        }
        double safe = from.isPowered() ? SAFE * 1.5 : SAFE;
        if (this.mob.distanceToSqr(from) >= safe * safe) {
            this.mob.getNavigation().stop();
            this.mob.getLookControl().setLookAt(from, 30.0f, 30.0f);
            this.waiting();
        } else if (--this.repath <= 0 || this.mob.getNavigation().isDone()) {
            this.repath = 10;
            this.leap(from, safe);
        }
    }

    /** In sicherem Abstand, die Augen auf dem Creeper (wer einen Schild hat, hebt ihn). */
    protected void waiting() {}

    /** Am liebsten geradewegs fort; steht dort eine Wand, dorthin, wo er am weitesten wegkommt. */
    private void leap(Creeper from, double safe) {
        Vec3 here = this.mob.position();
        Vec3 away = here.subtract(from.position()).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0f, this.mob.getYRot() + 180.0f) : away.normalize();
        Path best = null;
        double farthest = here.distanceToSqr(from.position());
        for (int i = 0; i < 4 && (best == null || farthest < 7.5 * 7.5); i++) {
            Vec3 spot = i == 0 ? here.add(away.scale(safe)) : DefaultRandomPos.getPosAway(this.mob, 10, 5, from.position());
            Path path = spot == null ? null : this.mob.getNavigation().createPath(BlockPos.containing(spot), 1);
            if (path == null || path.getEndNode() == null) {
                continue;
            }
            double distance = Vec3.atBottomCenterOf(path.getEndNode().asBlockPos()).distanceToSqr(from.position());
            if (distance > farthest) {
                farthest = distance;
                best = path;
            }
        }
        if (best != null) {
            this.mob.getNavigation().moveTo(best, Math.max(1.0, LEAP / Math.max(0.1, this.mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED))));
        }
    }
}
