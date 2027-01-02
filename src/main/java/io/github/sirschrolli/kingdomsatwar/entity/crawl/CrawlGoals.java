package io.github.sirschrolli.kingdomsatwar.entity.crawl;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Was Spinnen an Wänden und Decken wollen (seit 2.0): lauern, sich anschleichen, fallen lassen, abseilen – und wen sie jagen, dem folgen sie auch über die Decke. */
public final class CrawlGoals {
    /** So hoch darf die Decke höchstens sein, von der es sich fallen lässt. */
    private static final int HIGH = 9;

    private CrawlGoals() {}

    /** Wie viele freie Blöcke unter diesem liegen, bis fester Grund kommt (−1: mehr als {@link #HIGH} oder kein Grund). */
    static int below(ServerLevel level, BlockPos cell) {
        BlockPos.MutableBlockPos p = cell.mutable();
        for (int i = 0; i <= HIGH; i++) {
            p.move(Direction.DOWN);
            if (!CrawlPath.open(level, p)) {
                return CrawlPath.firm(level, p, Direction.UP) ? i : -1;
            }
        }
        return -1;
    }

    /** Hängt über diesem Ort eine Decke, an der es sich halten kann? */
    static boolean roofed(ServerLevel level, BlockPos from) {
        BlockPos.MutableBlockPos p = from.mutable();
        for (int i = 0; i <= HIGH; i++) {
            if (!CrawlPath.open(level, p)) {
                return i >= 2 && CrawlPath.firm(level, p, Direction.DOWN);
            }
            p.move(Direction.UP);
        }
        return false;
    }

    /** Ist zwischen den beiden Orten nichts im Weg? */
    static boolean clear(Mob mob, Vec3 a, Vec3 b) {
        return mob.level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS;
    }

    static double flat(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    /** Steht dieses Opfer genau unter ihm? */
    static boolean under(Mob mob, Crawler crawler, LivingEntity prey, double wide) {
        Vec3 c = crawler.center();
        double deep = c.y - prey.getEyeY();
        return deep > 0.5 && deep < HIGH + 1 && flat(c, prey.position()) < wide && clear(mob, c, new Vec3(c.x, prey.getEyeY() + 0.3, c.z));
    }

    /** Ein Weg an die Decke über diesem Opfer. */
    static @Nullable List<CrawlPath.Spot> above(ServerLevel level, CrawlPath.Spot from, LivingEntity prey, int budget) {
        Vec3 at = prey.position().add(prey.getDeltaMovement().multiply(8.0, 0.0, 8.0));
        if (!roofed(level, BlockPos.containing(at.x, prey.getEyeY() + 0.2, at.z))) {
            return null;
        }
        double high = prey.getEyeY();
        return CrawlPath.find(level, from, at.add(0.0, 4.0, 0.0), s -> s.face() == Direction.UP && s.cell().getY() > high && s.cell().getY() < high + HIGH
                && Math.hypot(s.cell().getX() + 0.5 - at.x, s.cell().getZ() + 0.5 - at.z) < 1.05, budget);
    }

    static double pace(Mob mob, double factor) {
        return Mth.clamp(mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * factor, 0.05, 0.34);
    }

    // =====================================================================================

    /** Hat sie nichts zu tun, klettert sie an die Decke und wartet dort, bis jemand unter ihr steht. */
    public static final class Lurk extends Goal {
        private final Mob mob;
        private final Crawler crawler;
        private @Nullable List<CrawlPath.Spot> path;
        private int time;
        private int lasts;
        private int plan;
        private boolean leaves;

        public Lurk(Mob mob, Crawler crawler) {
            this.mob = mob;
            this.crawler = crawler;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            if (this.crawler.busy() || !this.crawler.rested() || this.mob.getTarget() != null || this.mob.isPassenger() || this.mob.isVehicle() || !this.mob.onGround()
                    || this.mob.isLeashed() || this.mob.getRandom().nextInt(reducedTickDelay(90)) != 0 || this.mob.getRandom().nextFloat() > ((Crawls) this.mob).climbs()) {
                return false;
            }
            return this.climb((ServerLevel) this.mob.level());
        }

        /** Sucht sich einen Platz an der Decke. */
        public boolean climb(ServerLevel level) {
            // (auch ein Blätterdach ist eine Decke)
            CrawlPath.Spot here = this.crawler.spot(level);
            if (here == null) {
                return false;
            }
            this.path = CrawlPath.find(level, here, this.crawler.center().add(0.0, 4.0, 0.0), s -> s.face() == Direction.UP && below(level, s.cell()) >= 2, 420);
            return this.path != null && this.path.size() > 1;
        }

        @Override
        public void start() {
            this.crawler.follow(this.path, pace(this.mob, 0.42));
            this.crawler.lurk(true);
            this.path = null;
            this.time = 0;
            this.plan = 0;
            this.leaves = false;
            this.lasts = 1600 + this.mob.getRandom().nextInt(2400);
        }

        @Override
        public boolean canContinueToUse() {
            Crawler.Mode mode = this.crawler.mode();
            return mode == Crawler.Mode.FALL || mode == Crawler.Mode.THREAD || this.crawler.holds() && this.mob.getTarget() == null;
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            ServerLevel level = (ServerLevel) this.mob.level();
            this.time++;
            Player prey = this.prey(level);
            switch (this.crawler.mode()) {
                case CLING -> {
                    if (this.crawler.act() != SpiderAct.LURK) {
                        this.crawler.play(SpiderAct.LURK);
                    }
                    if (prey != null) {
                        this.crawler.watch(prey.position());
                        this.sneak(level, prey);
                    } else if (this.time > this.lasts && !this.leaves) {
                        // genug gewartet: am Faden hinab und weiter
                        this.leaves = true;
                        this.crawler.lurk(false);
                        this.crawler.descend(this.floor(level) + 0.55, null);
                    }
                }
                case CRAWL -> {
                    if (prey != null && under(this.mob, this.crawler, prey, 1.15)) {
                        this.strike(prey);
                    }
                }
                case THREAD -> this.hang(prey);
                default -> { }
            }
        }

        private @Nullable Player prey(ServerLevel level) {
            Player near = level.getNearestPlayer(this.mob, 13.0);
            return near != null && this.mob.canAttack(near) && !near.isCreative() && !near.isSpectator() ? near : null;
        }

        private double floor(ServerLevel level) {
            BlockPos cell = BlockPos.containing(this.crawler.center());
            return cell.getY() - Math.max(0, below(level, cell));
        }

        /** Steht jemand darunter, schlägt sie zu; ist jemand in der Nähe, schleicht sie sich über die Decke an. */
        private void sneak(ServerLevel level, Player prey) {
            if (under(this.mob, this.crawler, prey, 1.2)) {
                this.strike(prey);
                return;
            }
            if (--this.plan > 0 || flat(this.crawler.center(), prey.position()) > 10.0 || !clear(this.mob, this.crawler.center(), prey.getEyePosition())) {
                return;
            }
            this.plan = 24 + this.mob.getRandom().nextInt(30);
            CrawlPath.Spot here = this.crawler.spot(level);
            List<CrawlPath.Spot> way = here == null || here.face() != Direction.UP ? null : above(level, here, prey, 260);
            if (way != null && way.size() > 1) {
                this.crawler.follow(way, pace(this.mob, 0.26));
            }
        }

        private void strike(Player prey) {
            boolean calm = prey.getDeltaMovement().horizontalDistanceSqr() < 0.003;
            if (calm && this.crawler.mode() == Crawler.Mode.CLING && this.mob.getRandom().nextFloat() < ((Crawls) this.mob).threads()) {
                this.crawler.descend(prey.getEyeY() + 0.75, prey);
            } else {
                this.pounce(prey);
            }
        }

        private void pounce(Player prey) {
            this.crawler.lurk(false);
            this.mob.setTarget(prey);
            this.crawler.drop(prey);
        }

        private void hang(@Nullable Player prey) {
            if (this.leaves) {
                if (this.crawler.dangles()) {
                    this.crawler.drop(null);
                }
                return;
            }
            if (prey == null || flat(this.crawler.center(), prey.position()) > 3.2) {
                if (this.crawler.dangles() || prey == null) {
                    this.crawler.ascend();                                                  // zu spät: wieder hinauf
                }
                return;
            }
            if (this.crawler.dangles() && this.crawler.actTicks() > 10) {
                this.pounce(prey);
            }
        }

        @Override
        public void stop() {
            this.crawler.lurk(false);
            this.crawler.tire(200 + this.mob.getRandom().nextInt(400));
            if (this.crawler.holds() && this.mob.getTarget() == null) {
                this.crawler.drop(null);
            }
        }
    }

    // =====================================================================================

    /** Wen sie jagt, dem folgt sie über Wände und Decke, bis sie genau über ihm ist – dann lässt sie sich fallen. */
    public static final class Stalk extends Goal {
        private final Mob mob;
        private final Crawler crawler;
        private @Nullable List<CrawlPath.Spot> path;
        private Vec3 aimed = Vec3.ZERO;
        private int plan;
        private int time;

        public Stalk(Mob mob, Crawler crawler) {
            this.mob = mob;
            this.crawler = crawler;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.mob.getTarget();
            boolean holds = this.crawler.mode() == Crawler.Mode.CLING;
            if (target == null || !target.isAlive() || this.mob.isVehicle() || this.mob.isPassenger()
                    || !holds && (this.crawler.busy() || !this.crawler.rested() || !this.mob.onGround() || this.mob.getRandom().nextInt(reducedTickDelay(26)) != 0)) {
                return false;
            }
            double far = this.mob.distanceTo(target);
            if (far > 20.0 || !holds && (far < 3.0 || this.mob.getRandom().nextFloat() > ((Crawls) this.mob).climbs())) {
                return false;
            }
            this.path = this.way((ServerLevel) this.mob.level(), target);
            if (this.path == null) {
                this.crawler.tire(30);
            }
            return this.path != null;
        }

        private @Nullable List<CrawlPath.Spot> way(ServerLevel level, LivingEntity target) {
            CrawlPath.Spot here = this.crawler.spot(level);
            this.aimed = target.position();
            return here == null ? null : above(level, here, target, 620);
        }

        @Override
        public void start() {
            this.crawler.follow(this.path, pace(this.mob, 0.78));
            this.path = null;
            this.plan = 14;
            this.time = 0;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = this.mob.getTarget();
            return this.crawler.mode() == Crawler.Mode.FALL || this.crawler.holds() && target != null && target.isAlive() && this.time < 400;
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.time++;
            LivingEntity target = this.mob.getTarget();
            if (target == null || !this.crawler.holds()) {
                return;
            }
            if (this.crawler.face() == Direction.UP && under(this.mob, this.crawler, target, 1.25)) {
                this.crawler.drop(target);
                return;
            }
            // er ist weitergelaufen: neuer Weg, von da, wo sie gerade ist
            if (--this.plan <= 0 && (!this.crawler.underway() || this.aimed.distanceToSqr(target.position()) > 4.0)) {
                this.plan = 12;
                List<CrawlPath.Spot> way = this.way((ServerLevel) this.mob.level(), target);
                if (way != null) {
                    this.crawler.follow(way, pace(this.mob, 0.78));
                } else if (!this.crawler.underway()) {
                    this.crawler.drop(this.mob.distanceTo(target) < 6.0 ? target : null);
                }
            }
        }

        @Override
        public void stop() {
            this.crawler.tire(80 + this.mob.getRandom().nextInt(160));
            if (this.crawler.holds()) {
                this.crawler.drop(this.mob.getTarget());
            }
        }
    }

    // =====================================================================================

    /** Solange sie fällt oder auf dem Rücken liegt, tut sie nichts anderes. */
    public static final class Helpless extends Goal {
        private final Crawler crawler;

        public Helpless(Crawler crawler) {
            this.crawler = crawler;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return this.crawler.dazed() || this.crawler.mode() == Crawler.Mode.FALL;
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }
    }
}
