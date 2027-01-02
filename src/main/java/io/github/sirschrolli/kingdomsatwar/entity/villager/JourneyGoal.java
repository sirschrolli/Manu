package io.github.sirschrolli.kingdomsatwar.entity.villager;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Er geht seinen Weg, auch wenn er lang ist: in Abschnitten, und wo es nicht weitergeht, sucht er sich ein Stück daneben (Flüchtlinge, Gäste der Audienz, der Herold). Kommt er gar nicht durch,
 * erspart ihm das Spiel am Ende das letzte Stück.
 */
public final class JourneyGoal<T extends PathfinderMob & JourneyGoal.Traveller> extends Goal {
    /** Einer, dem gesagt wird, wohin er gehen soll. */
    public interface Traveller {
        /** Wohin er will ({@code null}: nirgendwohin). */
        @Nullable Vec3 way();

        double pace();
    }

    private final T who;
    private int wait;
    /** So oft kam er seitdem dem Ziel nicht näher als {@code best}. */
    private int stuck;
    private double best;
    private @Nullable Vec3 to;

    public JourneyGoal(T who) {
        this.who = who;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Ist er angekommen (oder will er nirgendwohin)? */
    public static <M extends PathfinderMob & Traveller> boolean there(M who, double near) {
        Vec3 way = who.way();
        return way == null || way.distanceToSqr(who.getX(), way.y, who.getZ()) < near * near && Math.abs(way.y - who.getY()) < 4.0;
    }

    @Override
    public boolean canUse() {
        return !there(this.who, 0.9);
    }

    @Override
    public boolean canContinueToUse() {
        return this.canUse();
    }

    @Override
    public void start() {
        this.wait = 0;
        this.to = null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        Vec3 to = this.who.way();
        if (to == null) {
            return;
        }
        if (--this.wait > 0 && (this.wait > 20 || !this.who.getNavigation().isDone())) {
            return;
        }
        this.wait = 30 + this.who.getRandom().nextInt(10);
        Vec3 away = to.subtract(this.who.position());
        double far = Math.hypot(away.x, away.z);
        if (!to.equals(this.to)) {
            this.to = to;
            this.best = Double.MAX_VALUE;
            this.stuck = 0;
        }
        if (far < this.best - 0.8) {
            this.best = far;
            this.stuck = 0;
        } else {
            this.stuck++;
        }
        Vec3 next = to;
        if (far > 20.0 || this.stuck > 2) {
            double step = Math.min(16.0, far);
            double turn = this.stuck < 2 ? 0.0 : (this.who.getRandom().nextDouble() - 0.5) * Math.min(2.8, 0.7 * this.stuck);
            double a = Math.atan2(away.z, away.x) + turn;
            next = this.who.position().add(Math.cos(a) * step, 0.0, Math.sin(a) * step);
            next = new Vec3(next.x, this.who.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(next.x), Mth.floor(next.z)), next.z);
        }
        Path path = this.who.getNavigation().createPath(BlockPos.containing(next), far > 20.0 ? 2 : 0);
        if (path != null) {
            this.who.getNavigation().moveTo(path, this.who.pace());
        }
        if (this.stuck > 11 && far < 90.0) {
            // er kommt einfach nicht durch: dann eben ohne ihn zu quälen das letzte Stück
            this.who.teleportTo(to.x, to.y, to.z);
            this.stuck = 0;
        }
    }

    @Override
    public void stop() {
        this.who.getNavigation().stop();
    }
}
