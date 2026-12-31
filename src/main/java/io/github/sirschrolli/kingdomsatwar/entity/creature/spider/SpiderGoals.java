package io.github.sirschrolli.kingdomsatwar.entity.creature.spider;

import io.github.sirschrolli.kingdomsatwar.entity.crawl.SpiderAct;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Was die Spinnenarten tun, wenn sie nichts zu tun haben (seit 2.0): in die Röhre unter der Falltür, zwischen die Blumen, ein Netz quer durch den Gang. */
public final class SpiderGoals {
    private SpiderGoals() {}

    /** Die Vogelspinne gräbt sich ein, die Krabbenspinne setzt sich zu den Blumen – und wartet. */
    public static final class Hide extends Goal {
        private final CrawlingSpider mob;
        private @Nullable BlockPos spot;
        private int walks;

        public Hide(CrawlingSpider mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            SpiderKind kind = this.mob.kind();
            if (kind != SpiderKind.WUESTE && kind != SpiderKind.BLUETE) {
                return false;
            }
            SpiderMotor motor = this.mob.motor();
            if (motor.hidden()) {
                this.spot = null;
                return true;                                                               // (sie saß schon so da, als die Welt geladen wurde)
            }
            if (!motor.mayRest() || this.mob.getTarget() != null || !motor.ready() || this.mob.getRandom().nextInt(reducedTickDelay(60)) != 0) {
                return false;
            }
            this.spot = this.find((ServerLevel) this.mob.level(), motor, kind);
            return this.spot != null;
        }

        private @Nullable BlockPos find(ServerLevel level, SpiderMotor motor, SpiderKind kind) {
            BlockPos here = this.mob.blockPosition();
            if (motor.canHide()) {
                return here;
            }
            for (int i = 0; i < 14; i++) {
                BlockPos at = here.offset(this.mob.getRandom().nextInt(15) - 7, this.mob.getRandom().nextInt(5) - 2, this.mob.getRandom().nextInt(15) - 7);
                if (kind == SpiderKind.WUESTE ? motor.soft(at) : level.getBlockState(at).is(BlockTags.FLOWERS)) {
                    return at;
                }
            }
            return null;
        }

        @Override
        public void start() {
            this.walks = 0;
            if (this.spot != null && this.spot.equals(this.mob.blockPosition())) {
                this.mob.motor().hide(false);
            } else if (this.spot != null) {
                this.mob.getNavigation().moveTo(this.spot.getX() + 0.5, this.spot.getY(), this.spot.getZ() + 0.5, 0.8);
            }
        }

        @Override
        public boolean canContinueToUse() {
            if (this.mob.getTarget() != null) {
                return false;
            }
            return this.mob.motor().hidden() ? !this.mob.motor().bored() : this.spot != null && this.walks < 260;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            SpiderMotor motor = this.mob.motor();
            if (!motor.hidden()) {
                this.walks++;
                if (this.mob.getNavigation().isDone() || Vec3.atBottomCenterOf(this.spot).distanceToSqr(this.mob.position()) < 1.4) {
                    if (motor.canHide()) {
                        motor.hide(false);
                    } else {
                        this.walks = 1000;
                    }
                }
                return;
            }
            this.mob.getNavigation().stop();
            if (motor.act() != SpiderAct.HIDDEN) {
                return;
            }
            Player prey = motor.prey();
            if (prey != null) {
                motor.rise(prey);
            } else if (this.mob.kind() == SpiderKind.BLUETE) {
                // sie dreht sich lautlos mit
                Player near = ((ServerLevel) this.mob.level()).getNearestPlayer(this.mob, 9.0);
                if (near != null) {
                    this.mob.getLookControl().setLookAt(near, 2.0f, 10.0f);
                }
            }
        }

        @Override
        public void stop() {
            if (this.mob.motor().hidden()) {
                this.mob.motor().rise(this.mob.getTarget());
            }
            this.mob.getNavigation().stop();
        }
    }

    /** Wespenspinnen, Schwarze Witwen und Höhlenspinnen verhängen Gänge mit Netzen. */
    public static final class Weave extends Goal {
        private final CrawlingSpider mob;
        private OrbWeb.@Nullable Gap gap;
        private @Nullable OrbWeb web;
        private int walks;
        private int spins;
        private int rest = 100;

        public Weave(CrawlingSpider mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        private static boolean weaves(SpiderKind kind) {
            return kind == SpiderKind.WIESE || kind == SpiderKind.WITWE || kind == SpiderKind.HOEHLE;
        }

        @Override
        public boolean canUse() {
            if (!weaves(this.mob.kind()) || this.mob.getTarget() != null || !this.mob.motor().ready()) {
                return false;
            }
            if (this.rest > 0) {
                this.rest -= 2;                                                            // (gefragt wird jeden zweiten Tick)
                return false;
            }
            this.rest = 60 + this.mob.getRandom().nextInt(80);
            if (this.web != null && this.web.isAlive()) {
                return false;
            }
            ServerLevel level = (ServerLevel) this.mob.level();
            if (level.getEntitiesOfClass(OrbWeb.class, new AABB(this.mob.blockPosition()).inflate(12.0)).size() >= 3) {
                this.rest = 400;
                return false;
            }
            BlockPos here = this.mob.blockPosition();
            for (int i = 0; i < 10; i++) {
                BlockPos at = here.offset(this.mob.getRandom().nextInt(13) - 6, this.mob.getRandom().nextInt(5) - 2, this.mob.getRandom().nextInt(13) - 6);
                this.gap = OrbWeb.gap(level, at);
                if (this.gap != null && level.getEntitiesOfClass(OrbWeb.class, new AABB(this.gap.cell()).inflate(5.0)).isEmpty() && this.unseen(level, this.gap)) {
                    return true;
                }
            }
            this.gap = null;
            return false;
        }

        /** Nicht vor aller Augen und nicht über jemandem. */
        private boolean unseen(ServerLevel level, OrbWeb.Gap gap) {
            Vec3 at = gap.middle();
            return level.getNearestPlayer(at.x, at.y, at.z, 4.0, false) == null;
        }

        @Override
        public void start() {
            this.walks = 0;
            this.spins = 0;
            Vec3 at = this.gap.middle();
            this.mob.getNavigation().moveTo(at.x, at.y, at.z, 0.9);
        }

        @Override
        public boolean canContinueToUse() {
            return this.gap != null && this.mob.getTarget() == null && this.walks < 220 && this.spins < 40;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Vec3 at = this.gap.middle();
            if (this.spins == 0 && this.mob.position().distanceToSqr(at) > 2.2 * 2.2) {
                if (++this.walks % 20 == 0 && this.mob.getNavigation().isDone()) {
                    this.mob.getNavigation().moveTo(at.x, at.y, at.z, 0.9);
                }
                return;
            }
            this.mob.getNavigation().stop();
            this.mob.getLookControl().setLookAt(at.x, at.y + 1.0, at.z);
            if (++this.spins == 30) {
                ServerLevel level = (ServerLevel) this.mob.level();
                OrbWeb.Gap still = OrbWeb.gap(level, this.gap.cell());
                if (still != null && this.unseen(level, still)) {
                    this.web = OrbWeb.spin(level, still);
                }
            }
        }

        @Override
        public void stop() {
            this.gap = null;
            this.rest = 500 + this.mob.getRandom().nextInt(900);
        }
    }

    /** Ist dieses Ziel gerade wehrlos (eingesponnen, im Netz)? Dann eilt sie hin. */
    static boolean helpless(@Nullable LivingEntity target) {
        return target != null && Webbing.kind(target) != null && Webbing.kind(target).roots();
    }
}
