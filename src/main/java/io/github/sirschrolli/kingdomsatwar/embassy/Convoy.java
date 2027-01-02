package io.github.sirschrolli.kingdomsatwar.embassy;

import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein kleiner Zug (seit 2.0): Vorn geht einer, den sein eigener Kopf führt; die beiden Träger mit der Truhe an ihren Stangen folgen genau seiner Spur – so bleibt keiner an einem Zaun hängen.
 */
final class Convoy {
    /** So weit hinter dem Ersten geht der vordere Träger; so weit ist jeder Träger von der Mitte der Truhe weg (die Stangen sind je zwei Blöcke lang). */
    private static final double GAP = 1.55;
    private static final double REACH = 1.45;
    private static final double LENGTH = GAP + 2.0 * REACH + 0.6;
    /** So dicht liegen die Punkte der Spur. */
    private static final double GRAIN = 0.08;

    final RevellerEntity leader;
    final RevellerEntity front;
    final RevellerEntity back;
    final GiftChestEntity chest;
    /** Die Spur: der neueste Punkt zuerst. */
    private final List<Vec3> trail = new ArrayList<>();
    private boolean carried;
    /** Wie hoch die Truhe über dem Boden ist (sie wird weich gehoben und abgestellt). */
    private double lift;

    Convoy(RevellerEntity leader, RevellerEntity front, RevellerEntity back, GiftChestEntity chest, Vec3 ahead) {
        this.leader = leader;
        this.front = front;
        this.back = back;
        this.chest = chest;
        this.lay(ahead);
    }

    /** Der Zug stellt sich auf: eine gerade Spur hinter dem Ersten, der nach {@code ahead} schaut. */
    private void lay(Vec3 ahead) {
        this.trail.clear();
        Vec3 way = ahead.multiply(1.0, 0.0, 1.0);
        way = way.lengthSqr() < 1.0e-4 ? new Vec3(0.0, 0.0, 1.0) : way.normalize();
        Vec3 from = this.leader.position();
        for (double d = 0.0; d <= LENGTH; d += GRAIN) {
            Vec3 at = from.subtract(way.scale(d));
            Vec3 ground = this.leader.level() instanceof ServerLevel level ? Embassies.ground(level, at) : null;
            this.trail.add(ground != null && Math.abs(ground.y - (this.trail.isEmpty() ? from.y : this.trail.getLast().y)) <= 1.1 ? ground : new Vec3(at.x, this.trail.isEmpty() ? from.y : this.trail.getLast().y, at.z));
        }
    }

    /** Die Träger nehmen die Truhe auf. */
    void lift(ServerLevel level) {
        this.carried = true;
        this.chest.poles(true);
        for (RevellerEntity who : List.of(this.front, this.back)) {
            who.led(true);
            who.loop("trage", level.getGameTime());
        }
    }

    /** Sie stellen sie ab und treten zur Seite (dorthin, wo niemand im Weg steht). */
    void set(ServerLevel level) {
        this.carried = false;
        Vec3 along = Vec3.directionFromRotation(0.0f, this.chest.getYRot());
        Vec3 side = new Vec3(-along.z, 0.0, along.x);
        int i = 0;
        for (RevellerEntity who : List.of(this.front, this.back)) {
            who.led(false);
            who.loop("", 0L);
            Vec3 to = this.chest.position().add(along.scale(i == 0 ? 1.5 : -1.5)).add(side.scale(0.7));
            Vec3 ground = Embassies.ground(level, to);
            who.send(ground == null ? who.position() : ground, 0.4);
            i++;
        }
        this.chest.poles(false);
    }

    /** Sie kehren um: Die Spur beginnt neu, mit der Truhe zwischen ihnen. */
    void turn(ServerLevel level, Vec3 ahead) {
        this.lay(ahead);
        this.lift(level);
    }

    boolean carried() {
        return this.carried;
    }

    /** Die Stelle, an der der Erste vor so vielen Blöcken war. */
    private Vec3 at(double back) {
        double left = back;
        for (int i = 1; i < this.trail.size(); i++) {
            double step = this.trail.get(i - 1).distanceTo(this.trail.get(i));
            if (step >= left && step > 0.0) {
                return this.trail.get(i - 1).lerp(this.trail.get(i), left / step);
            }
            left -= step;
        }
        return this.trail.getLast();
    }

    /** Wohin der Erste gerade will, wie nah er schon war und wie lange er nicht näher kommt. */
    private @Nullable Vec3 goal;
    private double best;
    private int idle;

    /** Kommt er lange nicht näher, hängt er irgendwo fest (an einem Zaun, einer Mauer): Dann steht der Zug ein Stück weiter vorn, hinter dem Hindernis. */
    private void unstick(ServerLevel level) {
        Vec3 to = this.leader.way();
        if (to == null) {
            return;
        }
        Vec3 way = to.subtract(this.leader.position()).multiply(1.0, 0.0, 1.0);
        double left = way.length();
        if (to != this.goal || left < this.best - 0.8) {
            this.goal = to;
            this.best = left;
            this.idle = 0;
            return;
        }
        if (++this.idle < 120 || left < 2.0) {
            return;
        }
        this.idle = 0;
        for (double d = 2.5; d < Math.min(16.0, left); d += 1.0) {
            Vec3 at = Embassies.ground(level, this.leader.position().add(way.normalize().scale(d)));
            if (at != null && Embassies.open(level, at)) {
                this.leader.getNavigation().stop();
                this.leader.snapTo(at.x, at.y, at.z, this.leader.getYRot(), 0.0f);
                this.lay(way);
                this.best = left - d;
                return;
            }
        }
    }

    void tick() {
        if (this.carried) {
            if (this.leader.level() instanceof ServerLevel level) {
                this.unstick(level);
            }
            Vec3 now = this.leader.position();
            if (now.distanceTo(this.trail.getFirst()) >= GRAIN) {
                this.trail.addFirst(now);
                double length = 0.0;
                for (int i = 1; i < this.trail.size(); i++) {
                    length += this.trail.get(i - 1).distanceTo(this.trail.get(i));
                    if (length > LENGTH) {
                        this.trail.subList(i + 1, this.trail.size()).clear();
                        break;
                    }
                }
            }
            Vec3 one = this.at(GAP);
            Vec3 two = this.at(GAP + 2.0 * REACH);
            Vec3 along = one.subtract(two);
            float yaw = along.horizontalDistanceSqr() < 1.0e-4 ? this.chest.getYRot() : (float) (Mth.atan2(along.z, along.x) * Mth.RAD_TO_DEG) - 90.0f;
            this.follow(this.front, one, yaw);
            this.follow(this.back, two, yaw);
            this.lift = Mth.lerp(0.25, this.lift, GiftChestEntity.HANDS - GiftChestEntity.POLES);
            Vec3 middle = this.front.position().add(this.back.position()).scale(0.5);
            this.chest.setPos(middle.x, middle.y + this.lift, middle.z);
            this.chest.setYRot(yaw);
        } else if (this.lift > 0.0) {
            double down = Math.min(this.lift, 0.07);
            this.lift -= down;
            this.chest.setPos(this.chest.getX(), this.chest.getY() - down, this.chest.getZ());
        }
    }

    private void follow(RevellerEntity who, Vec3 to, float yaw) {
        double y = Mth.lerp(0.35, who.getY(), to.y);
        who.lead(new Vec3(to.x, Math.abs(y - to.y) < 0.03 ? to.y : y, to.z), yaw);
    }

    List<RevellerEntity> people() {
        return List.of(this.leader, this.front, this.back);
    }
}
