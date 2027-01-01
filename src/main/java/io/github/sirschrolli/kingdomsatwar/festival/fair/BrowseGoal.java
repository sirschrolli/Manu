package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.court.ListenGoal;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;

import org.jspecify.annotations.Nullable;

/** Am Markttag geht, wer Zeit hat, einmal zu den Buden (seit 2.0): Er stellt sich vor eine Theke, schaut eine Weile und geht wieder – Dorfbewohner wie Bürger. */
public class BrowseGoal<T extends PathfinderMob & ListenGoal.Listener> extends Goal {
    /** So viele stehen höchstens gleichzeitig an (mit den Besuchern von außerhalb). */
    private static final int CROWD = 14;
    private final T who;
    private final double pace;
    private @Nullable Market market;
    private Market.@Nullable Place place;
    private int ticks;
    private int repath;
    private long next;

    public BrowseGoal(T who, double pace) {
        this.who = who;
        this.pace = pace;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        long now = this.who.level().getGameTime();
        if (now < this.next || !(this.who.level() instanceof ServerLevel level) || !this.who.listens()) {
            return false;
        }
        this.next = now + 120 + this.who.getRandom().nextInt(240);
        Market market = Markets.near(level, this.who.blockPosition(), 44.0);
        if (market == null || market.visitors() >= CROWD) {
            return false;
        }
        this.market = market;
        this.place = market.claim(this.who.getUUID(), this.who.getRandom());
        return this.place != null;
    }

    @Override
    public boolean canContinueToUse() {
        return this.place != null && --this.ticks > 0 && this.who.listens() && !this.place.booth().prop().isRemoved();
    }

    @Override
    public void start() {
        this.who.stopRiding();
        this.ticks = 300 + this.who.getRandom().nextInt(260);
        this.repath = 0;
    }

    @Override
    public void tick() {
        if (this.place == null) {
            return;
        }
        var at = this.place.at();
        if (this.who.position().distanceToSqr(at) > 1.1 * 1.1) {
            if (--this.repath <= 0 || this.who.getNavigation().isDone()) {
                this.repath = 15;
                var path = this.who.getNavigation().createPath(net.minecraft.core.BlockPos.containing(at), 0);
                if (path != null) {
                    this.who.getNavigation().moveTo(path, this.pace);
                }
            }
            return;
        }
        this.who.getNavigation().stop();
        var look = this.place.look();
        this.who.getLookControl().setLookAt(look.x, look.y, look.z, 30.0f, 30.0f);
        float yaw = (float) Math.toDegrees(Math.atan2(look.z - this.who.getZ(), look.x - this.who.getX())) - 90.0f;
        this.who.setYBodyRot(Mth.approachDegrees(this.who.yBodyRot, yaw, 12.0f));
    }

    @Override
    public void stop() {
        if (this.market != null) {
            this.market.release(this.who.getUUID());
        }
        this.market = null;
        this.place = null;
        // (danach erst wieder an die Arbeit: Sonst stünde den ganzen Tag das halbe Dorf an den Buden)
        this.next = this.who.level().getGameTime() + 500 + this.who.getRandom().nextInt(1500);
        this.who.getNavigation().stop();
    }
}
