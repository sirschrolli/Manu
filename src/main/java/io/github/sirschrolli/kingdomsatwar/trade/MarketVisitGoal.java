package io.github.sirschrolli.kingdomsatwar.trade;

import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Dorfbewohner oder Bürger geht zum Marktstand (seit 2.3): Der Stand lädt ihn ein ({@link #invite}), er geht vor die Theke,
 * sieht sich die Waren zwei Sekunden lang an und kauft einen Posten ({@link MarketStallBlockEntity#sellTo}). Wer in
 * {@link MarketStallBlockEntity#VISIT_TICKS} Ticks nicht ankommt (versperrter Weg), lässt es bleiben.
 */
public class MarketVisitGoal extends Goal {
    /** Wohin wer gerade gehen soll (nur auf dem Server; schwache Schlüssel, damit Verschwundene nicht hängen bleiben). */
    private static final Map<PathfinderMob, Visit> VISITS = new WeakHashMap<>();
    /** So lange (Ticks) sieht er sich die Waren an. */
    private static final int BROWSE = 40;
    private static final double REACH = 1.2;
    /** So nah reicht auch, wenn der Weg nicht näher führt. */
    private static final double NEAR = 2.2;

    private record Visit(BlockPos stall, Vec3 spot, long until) {}

    private final PathfinderMob mob;
    private final double speed;
    private @Nullable Visit visit;
    private int repath;
    private int browse;

    public MarketVisitGoal(PathfinderMob mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    /** Der Stand bei {@code stall} lädt {@code mob} ein: vor die Theke nach {@code spot}, bis spätestens {@code until} (Spielzeit). */
    public static void invite(PathfinderMob mob, BlockPos stall, Vec3 spot, long until) {
        synchronized (VISITS) {
            VISITS.put(mob, new Visit(stall.immutable(), spot, until));
        }
    }

    /** Ist er gerade zu einem Stand unterwegs? */
    public static boolean invited(PathfinderMob mob) {
        synchronized (VISITS) {
            return VISITS.containsKey(mob);
        }
    }

    private @Nullable Visit current() {
        synchronized (VISITS) {
            return VISITS.get(this.mob);
        }
    }

    private void forget() {
        synchronized (VISITS) {
            VISITS.remove(this.mob);
        }
    }

    @Override
    public boolean canUse() {
        Visit next = this.current();
        if (next == null || this.mob.isSleeping() || this.mob.isPassenger()) {
            return false;
        }
        if (this.mob.level().getGameTime() > next.until()) {
            this.forget();
            return false;
        }
        this.visit = next;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return this.visit != null && this.current() == this.visit && !this.mob.isSleeping()
                && this.mob.level().getGameTime() <= this.visit.until();
    }

    @Override
    public void start() {
        this.repath = 0;
        this.browse = 0;
    }

    @Override
    public void stop() {
        this.mob.getNavigation().stop();
        if (this.visit != null && this.current() == this.visit && this.mob.level().getGameTime() > this.visit.until()) {
            this.forget();
        }
        this.visit = null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        Visit visit = this.visit;
        if (visit == null) {
            return;
        }
        Vec3 counter = Vec3.atCenterOf(visit.stall()).add(0.0, 0.35, 0.0);
        if (this.browse > 0) {
            this.mob.getLookControl().setLookAt(counter.x, counter.y, counter.z);
            if (--this.browse == 0) {
                this.forget();
                this.visit = null;
                if (this.mob.level() instanceof ServerLevel level && level.getBlockEntity(visit.stall()) instanceof MarketStallBlockEntity stall) {
                    stall.sellTo(level, this.mob);
                }
            }
            return;
        }
        double distance = this.mob.position().distanceToSqr(visit.spot());
        // angekommen – oder so nah, wie der Weg ihn bringt (ein Block daneben reicht auch)
        if (distance <= REACH * REACH || distance <= NEAR * NEAR && this.mob.getNavigation().isDone() && this.repath < 35) {
            this.mob.getNavigation().stop();
            this.browse = BROWSE;
            this.mob.getLookControl().setLookAt(counter.x, counter.y, counter.z);
            return;
        }
        if (--this.repath <= 0 || this.mob.getNavigation().isDone()) {
            this.repath = 40;
            // genau auf den Platz vor der Theke (nicht nur in seine Nähe)
            var path = this.mob.getNavigation().createPath(BlockPos.containing(visit.spot()), 0);
            this.mob.getNavigation().moveTo(path, this.speed);
        }
    }
}
