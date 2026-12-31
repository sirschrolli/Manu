package io.github.sirschrolli.kingdomsatwar.entity.combat.moves;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Motion;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Move;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.SpiderAct;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.Aftermath;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.CrawlingSpider;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SpiderClips;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SpiderMotor;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.WebShot;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbed;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Die Attacken der Spinnen (seit 2.0): jede Art hat genau eine, und keine zwei haben dieselbe. Die Bewegungen dazu stehen in tools/wesen/spinne_angriff.py, ihre
 * Zeiten in SpiderClips.
 */
public final class SpiderMoves {
    private SpiderMoves() {}

    private abstract static class Performed extends Move {
        static SpiderMotor motor(Fight f) {
            return ((CrawlingSpider) f.mob).motor();
        }

        static boolean able(Fight f) {
            return f.mob instanceof CrawlingSpider && motor(f).ready() && f.target != null && f.mob.onGround() && MeleeMoves.sees(f, f.target);
        }

        static SpiderClips.Time clip(Fight f) {
            return motor(f).clip(SpiderAct.ATTACK);
        }

        /** Wann (Tick der Bewegung) sie trifft. */
        String mark() {
            return "treffer";
        }

        static Vec3 above(LivingEntity mob, double share) {
            return mob.position().add(0.0, mob.getBbHeight() * share, 0.0);
        }

        /** Wo die Seide aus ihr kommt: der Hinterleib, unter dem Leib nach vorn gebogen. */
        static Vec3 spinner(Fight f) {
            return f.mob.position().add(f.forward().scale(f.mob.getBbWidth() * 0.4)).add(0.0, f.mob.getBbHeight() * 0.55, 0.0);
        }

        /** Sie schaut dorthin – auch mitten im Angriff. */
        static void turn(Fight f, float yaw, float most) {
            Mob mob = f.mob;
            f.yaw = Mth.approachDegrees(mob.getYRot(), yaw, most);
            mob.setYRot(f.yaw);
            mob.setYBodyRot(f.yaw);
            mob.setYHeadRot(f.yaw);
        }

        /** Hält sie jemanden gepackt: Er kommt mit, und nach und nach beißt sie zu. False: Er ist frei. */
        static boolean grips(Fight f, int since, int longest, double reach, float bite) {
            if (!(f.held instanceof LivingEntity victim) || !victim.isAlive() || !Webbing.bound(victim) || since > longest || f.taken > f.mob.getMaxHealth() * 0.16f
                    || victim.distanceTo(f.mob) > reach + 2.6) {
                letGo(f);                                                              // (sofort, nicht erst, wenn sie sich erholt hat)
                if (f.mob instanceof CrawlingSpider spider && spider.motor().act() == SpiderAct.HOLD) {
                    spider.motor().halt();
                }
                return false;
            }
            turn(f, Fight.yawTo(f.mob.position(), victim.position()), 12.0f);
            Vec3 hold = f.mob.position().add(f.forward().scale(reach));
            Vec3 pull = hold.subtract(victim.position()).scale(0.4);
            victim.setDeltaMovement(Mth.clamp(pull.x, -0.45, 0.45), Mth.clamp(pull.y, -0.3, 0.3), Mth.clamp(pull.z, -0.45, 0.45));
            victim.needsSync = true;
            victim.resetFallDistance();
            if (since % 14 == 12) {
                f.strike(victim, bite, 0.0, 2.0f);
                f.sound(SoundEvents.SPIDER_STEP, 1.0f, 0.6f);
            }
            return true;
        }

        static void letGo(Fight f) {
            if (f.held instanceof LivingEntity victim && Webbing.kind(victim) == Webbed.Kind.GRIP) {
                Webbing.free(victim);
            }
        }

        @Override
        public int windup(Fight f) {
            return clip(f).at(this.mark());
        }

        @Override
        public void begin(Fight f) {
            motor(f).play(SpiderAct.ATTACK);
            f.sound(SoundEvents.SPIDER_AMBIENT, 1.2f, 1.25f);
        }

        @Override
        public int recover(Fight f) {
            return motor(f).act() == SpiderAct.ATTACK ? Math.max(4, clip(f).ticks() - motor(f).time()) : 12;
        }

        @Override
        public void end(Fight f) {
            letGo(f);
            if (f.mob instanceof CrawlingSpider spider && spider.isAlive() && !spider.motor().hidden()) {
                spider.motor().halt();
            }
        }

        @Override
        public int cooldown(RandomSource random) {
            return 130 + random.nextInt(90);
        }
    }

    // =====================================================================================

    /** Wolfsspinne: Sie bäumt den Hinterleib auf und schüttelt ihre Brut ab; die Jungen fallen über den Gegner her. */
    public static final class Brood extends Performed {
        @Override
        String mark() {
            return "los";
        }

        @Override
        public boolean ready(Fight f, double dist) {
            return dist <= 9.0 && able(f) && motor(f).carries();
        }

        @Override
        public boolean act(Fight f, int t) {
            motor(f).scatter(f.target, SpiderMotor.BROOD);
            return false;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 240 + random.nextInt(120);
        }
    }

    // =====================================================================================

    /** Vogelspinne: Sie gräbt sich ein, läuft unter der Erde auf ihn zu – die Erde wirft sich auf – und bricht unter ihrem Deckel hervor. */
    public static final class Trapdoor extends Performed {
        private static final int DIGS = 44;
        /** So lange bebt der Boden, ehe sie kommt. */
        private static final int RUMBLES = 11;

        @Override
        String mark() {
            return "weg";
        }

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 2.6 && dist <= 13.0 && able(f) && f.target.onGround() && Math.abs(f.target.getY() - f.mob.getY()) < 2.5 && motor(f).soft(f.mob.blockPosition());
        }

        @Override
        public void warn(Fight f, int t) {
            if (t % 3 == 0) {
                motor(f).dig(12);
            }
        }

        @Override
        public boolean act(Fight f, int t) {
            SpiderMotor motor = motor(f);
            if (t == 0) {
                motor.play(SpiderAct.UNDER);
                f.n = -1;
            }
            if (motor.act() == SpiderAct.EMERGE) {
                return motor.time() < motor.clip(SpiderAct.EMERGE).ticks() - 1;
            }
            if (motor.act() != SpiderAct.UNDER) {
                return false;
            }
            Mob mob = f.mob;
            if (f.n < 0) {
                Vec3 way = f.target == null ? Vec3.ZERO : Motion.ahead(f.target, 5.0).subtract(mob.position()).multiply(1.0, 0.0, 1.0);
                boolean there = way.lengthSqr() < 1.1 || t > DIGS || f.target == null || t > 4 && mob.horizontalCollision || !mob.onGround() && t > 4 && mob.getDeltaMovement().y < -0.4;
                if (there) {
                    f.n = t;
                    mob.setDeltaMovement(0.0, mob.getDeltaMovement().y, 0.0);
                } else {
                    Vec3 step = way.normalize().scale(Math.min(0.44, Math.sqrt(way.lengthSqr())));
                    mob.setDeltaMovement(step.x, mob.getDeltaMovement().y, step.z);
                    turn(f, Fight.yawTo(mob.position(), mob.position().add(way)), 20.0f);
                }
                MeleeMoves.groundDust(f, mob.position(), 9, 0.25, 0.08);
                if (t % 4 == 0) {
                    f.sound(SoundEvents.ROOTED_DIRT_BREAK, 1.0f, 0.6f);
                }
                return true;
            }
            // der Boden bebt: noch ist Zeit, fortzulaufen
            mob.setDeltaMovement(0.0, mob.getDeltaMovement().y, 0.0);
            MeleeMoves.groundDust(f, mob.position(), 14, 0.55, 0.14);
            if (t - f.n >= RUMBLES) {
                if (f.target != null) {
                    turn(f, Fight.yawTo(mob.position(), f.target.position()), 180.0f);
                }
                motor.play(SpiderAct.EMERGE);
                motor.dig(50);
                f.sound(SoundEvents.WOODEN_TRAPDOOR_OPEN, 1.3f, 0.6f);
            }
            return true;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 170 + random.nextInt(100);
        }
    }

    // =====================================================================================

    /** Springspinne: ein Satz nach links, einer nach rechts, der dritte auf ihn. */
    public static final class TripleLeap extends Performed {
        /** So lange (Ticks) fliegt sie, so lange dauert ein Satz samt Landung. */
        private static final int FLIES = 9;
        private static final int LEAP = 13;

        @Override
        String mark() {
            return "los";
        }

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 2.6 && dist <= 12.0 && able(f) && Math.abs(f.target.getY() - f.mob.getY()) < 4.0;
        }

        @Override
        public boolean act(Fight f, int t) {
            int nr = t / LEAP;
            int k = t % LEAP;
            if (nr > 2 || f.target == null) {
                return false;
            }
            Mob mob = f.mob;
            if (k == 0) {
                Vec3 goal = Motion.ahead(f.target, nr == 2 ? 6.0 : 4.0);
                if (nr == 0) {
                    // die Seiten merkt sie sich: So springt sie wirklich hin und her
                    Vec3 way = goal.subtract(mob.position()).multiply(1.0, 0.0, 1.0);
                    f.b = way.lengthSqr() < 0.01 ? f.forward() : way.normalize();
                    f.a = new Vec3(-f.b.z, 0.0, f.b.x).scale(f.random().nextBoolean() ? 2.8 : -2.8);
                }
                if (nr < 2) {
                    goal = goal.add(nr == 0 ? f.a : f.a.scale(-1.0)).add(f.b.scale(-0.6));
                }
                turn(f, Fight.yawTo(mob.position(), goal), 180.0f);
                leap(f, goal);
                f.hit.clear();
                motor(f).play(SpiderAct.NONE);
                motor(f).play(SpiderAct.LEAP);
                f.sound(SoundEvents.SPIDER_AMBIENT, 1.0f, 1.6f + 0.15f * nr);
                MeleeMoves.groundDust(f, mob.position(), 12, 0.35, 0.1);
                return true;
            }
            if (k > 2 && mob.onGround() && motor(f).act() == SpiderAct.LEAP) {
                motor(f).play(SpiderAct.LAND);
                turn(f, Fight.yawTo(mob.position(), f.target.position()), 180.0f);
            }
            if (k > 1 && k <= FLIES + 1) {
                for (LivingEntity victim : f.victims(mob.getBoundingBox().inflate(0.3, 0.2, 0.3))) {
                    if (f.hit.add(victim.getId())) {
                        f.strike(victim, nr == 2 ? 1.3f : 0.75f, 0.35, 4.0f);
                    }
                }
            }
            return true;
        }

        /** In {@link #FLIES} Ticks an diesen Ort (Luft bremst waagerecht auf 0,91 je Tick). */
        private static void leap(Fight f, Vec3 goal) {
            Vec3 d = goal.subtract(f.mob.position());
            double share = 0.09 / (1.0 - Math.pow(0.91, FLIES));
            f.mob.setDeltaMovement(Mth.clamp(d.x * share, -1.5, 1.5), Mth.clamp(d.y / FLIES + 0.039 * FLIES, 0.24, 0.85), Mth.clamp(d.z * share, -1.5, 1.5));
            f.mob.needsSync = true;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 120 + random.nextInt(80);
        }
    }

    // =====================================================================================

    /** Schneespinne: ein Fangball aus kalter Seide; wen er trifft, der friert und kommt kaum voran. */
    public static final class FrostWeb extends Performed {
        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 3.5 && dist <= 16.0 && able(f);
        }

        @Override
        public boolean tracks(Fight f, int t) {
            return t < 11;
        }

        @Override
        public boolean act(Fight f, int t) {
            if (f.target != null) {
                Vec3 from = spinner(f);
                Vec3 to = Motion.ahead(f.target, from.distanceTo(f.target.position()) / 0.95).add(0.0, f.target.getBbHeight() * 0.5, 0.0);
                WebShot.lob(f.level(), f.mob, WebShot.Kind.FROST, from, to, 0.95, 4.0f, 80);
                f.sound(SoundEvents.LLAMA_SPIT, 1.2f, 0.7f);
                f.particles(ParticleTypes.SNOWFLAKE, from, 14, 0.2, 0.08);
            }
            return false;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 105 + random.nextInt(70);
        }
    }

    // =====================================================================================

    /** Jagdspinne: Sie schießt flach über den Boden (oder das Wasser), packt zu und schleppt ihre Beute fort. */
    public static final class Snatch extends Performed {
        private static final int RUNS = 13;
        private static final int DRAGS = 46;

        @Override
        String mark() {
            return "los";
        }

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 3.4 && dist <= 10.5 && able(f) && Math.abs(f.target.getY() - f.mob.getY()) < 1.6;
        }

        @Override
        public boolean tracks(Fight f, int t) {
            return t < 9;
        }

        @Override
        public boolean act(Fight f, int t) {
            Mob mob = f.mob;
            if (t == 0) {
                f.a = f.forward();
                motor(f).play(SpiderAct.RUSH);
                f.sound(SoundEvents.SPIDER_HURT, 1.2f, 0.7f);
            }
            if (f.held != null) {
                int since = t - f.n;
                if (!grips(f, since, DRAGS, 1.35, 0.4f)) {
                    return false;
                }
                mob.setDeltaMovement(f.b.x * 0.2, mob.getDeltaMovement().y, f.b.z * 0.2);
                return true;
            }
            if (t > RUNS || t > 2 && mob.horizontalCollision) {
                return false;
            }
            mob.setDeltaMovement(f.a.x * 0.84, Math.min(mob.getDeltaMovement().y, 0.1), f.a.z * 0.84);
            if (mob.isInWater() || !f.level().getFluidState(mob.blockPosition().below()).isEmpty() || !f.level().getFluidState(mob.blockPosition()).isEmpty()) {
                f.particles(ParticleTypes.SPLASH, mob.position().add(0.0, 0.3, 0.0), 14, 0.4, 0.2);
            } else {
                MeleeMoves.groundDust(f, mob.position(), 8, 0.35, 0.1);
            }
            for (LivingEntity victim : f.victims(mob.getBoundingBox().inflate(0.35, 0.3, 0.35).move(f.a.scale(0.5)))) {
                if (victim.isBlocking()) {
                    // am Schild abgeprallt: Sie taumelt
                    MeleeMoves.breakShield(f, victim, 1.5f);
                    f.sound(SoundEvents.SHIELD_BLOCK, 1.0f, 0.8f);
                    mob.setDeltaMovement(f.a.x * -0.4, 0.2, f.a.z * -0.4);
                    f.parried = true;
                    return false;
                }
                f.strike(victim, 1.0f, 0.0, 5.0f);
                if (Webbing.wrap(victim, Webbed.Kind.GRIP, DRAGS + 10, mob)) {
                    f.held = victim;
                    f.n = t;
                    f.taken = 0.0f;
                    f.b = home(f);
                    motor(f).play(SpiderAct.HOLD);
                    f.sound(SoundEvents.SPIDER_AMBIENT, 1.4f, 0.6f);
                    return true;
                }
                return false;
            }
            return true;
        }

        /** Wohin sie ihn schleppt: zum nächsten Wasser, sonst dorthin, woher sie kam. */
        private static Vec3 home(Fight f) {
            BlockPos at = f.mob.blockPosition();
            for (int r = 2; r <= 9; r++) {
                for (int i = 0; i < 12; i++) {
                    double w = Math.PI * 2.0 * i / 12.0;
                    BlockPos p = at.offset((int) Math.round(Math.cos(w) * r), 0, (int) Math.round(Math.sin(w) * r));
                    if (f.level().getFluidState(p).is(FluidTags.WATER) || f.level().getFluidState(p.below()).is(FluidTags.WATER)) {
                        return Vec3.atCenterOf(p).subtract(f.mob.position()).multiply(1.0, 0.0, 1.0).normalize();
                    }
                }
            }
            return f.a.scale(-1.0);
        }

        @Override
        public int recover(Fight f) {
            return f.parried ? 30 : 10;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 150 + random.nextInt(90);
        }
    }

    // =====================================================================================

    /** Wespenspinne: Zwischen den Vorderbeinen spannt sie ein Netz und wirft es über ihn. */
    public static final class CastNet extends Performed {
        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 2.0 && dist <= 8.0 && able(f) && Webbing.kind(f.target) == null;
        }

        @Override
        public boolean tracks(Fight f, int t) {
            return t < 14;
        }

        @Override
        public void warn(Fight f, int t) {
            if (t == 3) {
                f.sound(SoundEvents.COBWEB_PLACE, 1.0f, 1.3f);
            }
        }

        @Override
        public boolean act(Fight f, int t) {
            Vec3 from = f.mob.position().add(f.forward().scale(1.1)).add(0.0, f.mob.getBbHeight() * 0.8, 0.0);
            Vec3 to = f.target == null ? from.add(f.forward().scale(5.0)) : Motion.ahead(f.target, from.distanceTo(f.target.position()) / 0.85).add(0.0, f.target.getBbHeight() * 0.45, 0.0);
            WebShot.lob(f.level(), f.mob, WebShot.Kind.NET, from, to, 0.85, 1.0f, 75);
            f.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.7f);
            return false;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 150 + random.nextInt(80);
        }
    }

    // =====================================================================================

    /** Krabbenspinne: Die weit offenen Vorderbeine schnappen zu; sie hält fest und pumpt Gift. */
    public static final class Grapple extends Performed {
        private static final int HOLDS = 58;

        @Override
        public boolean ready(Fight f, double dist) {
            return dist <= 2.9 && able(f);
        }

        @Override
        public boolean tracks(Fight f, int t) {
            return t < 7;
        }

        @Override
        public boolean act(Fight f, int t) {
            if (t == 0) {
                f.sound(SoundEvents.SHEARS_SNIP, 1.4f, 0.6f);
                for (LivingEntity victim : f.victims(f.mob.getBoundingBox().inflate(1.7, 0.6, 1.7))) {
                    Vec3 to = victim.position().subtract(f.mob.position()).multiply(1.0, 0.0, 1.0);
                    if (to.lengthSqr() > 0.2 && to.normalize().dot(f.forward()) < 0.35 || f.held != null) {
                        continue;
                    }
                    f.strike(victim, 0.9f, 0.0, 4.0f);
                    if (!victim.isBlocking() && Webbing.wrap(victim, Webbed.Kind.GRIP, HOLDS + 10, f.mob)) {
                        f.held = victim;
                        f.taken = 0.0f;
                        motor(f).play(SpiderAct.HOLD);
                    }
                }
                return f.held != null;
            }
            if (!grips(f, t, HOLDS, 0.95, 0.35f)) {
                return false;
            }
            if (t % 14 == 12 && f.held instanceof LivingEntity victim) {
                MobEffectInstance now = victim.getEffect(MobEffects.POISON);
                if (now == null || now.getDuration() < 26) {
                    victim.addEffect(new MobEffectInstance(MobEffects.POISON, 90, 0), f.mob);
                }
                f.particles(new DustParticleOptions(0x8FD83A, 1.0f), above(victim, 0.6), 8, 0.2, 0.0);
            }
            return true;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 130 + random.nextInt(80);
        }
    }

    // =====================================================================================

    /** Weberknecht: Hoch aufgerichtet sticht er fünfmal mit den langen Vorderbeinen zu; ein Ring am Boden zeigt, wohin. */
    public static final class Stilts extends Performed {
        private static final int STABS = 5;

        @Override
        String mark() {
            return "stich1";
        }

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 0.8 && dist <= 3.7 && able(f);
        }

        /** Wohin der Stich mit dieser Nummer geht. */
        private static Vec3 spot(Fight f, int nr) {
            SpiderClips.Time clip = clip(f);
            double side = clip.at("x" + nr) / 16.0;
            double far = clip.at("z" + nr) / 16.0;
            Vec3 ahead = f.forward();
            Vec3 left = new Vec3(ahead.z, 0.0, -ahead.x);
            return Aftermath.floor(f.level(), f.mob.position().add(ahead.scale(far)).add(left.scale(side)));
        }

        /** Der Stich, der als Nächster kommt, und wie viele Ticks bis dahin ({@code time}: seit Beginn der Bewegung). */
        private static void mark(Fight f, int time) {
            for (int nr = 1; nr <= STABS; nr++) {
                int left = clip(f).at("stich" + nr) - time;
                if (left >= 1 && left <= 8 && left % 2 == 0) {
                    MeleeMoves.ring(f, spot(f, nr), 0.7, 14, new DustParticleOptions(0xFF8A3C, 0.8f));
                }
            }
        }

        private static boolean aims(Fight f, int time) {
            for (int nr = 1; nr <= STABS; nr++) {
                int left = clip(f).at("stich" + nr) - time;
                if (left >= 0 && left <= 5) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public boolean tracks(Fight f, int t) {
            return aims(f, t);
        }

        @Override
        public void warn(Fight f, int t) {
            mark(f, t);
        }

        @Override
        public boolean act(Fight f, int t) {
            int time = t + this.windup(f);
            if (f.target != null && aims(f, time)) {
                turn(f, Fight.yawTo(f.mob.position(), f.target.position()), 11.0f);
            }
            mark(f, time);
            for (int nr = 1; nr <= STABS; nr++) {
                if (clip(f).at("stich" + nr) == time) {
                    Vec3 at = spot(f, nr);
                    MeleeMoves.groundDust(f, at, 16, 0.15, 0.12);
                    f.level().playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_HIT_GROUND, net.minecraft.sounds.SoundSource.HOSTILE, 1.0f, 0.8f + 0.08f * nr);
                    for (LivingEntity victim : f.victims(new AABB(at, at).inflate(0.72, 1.6, 0.72))) {
                        f.strike(victim, 0.85f, 0.25, 4.0f);
                    }
                }
            }
            return time < clip(f).at("stich" + STABS);
        }

        @Override
        public int cooldown(RandomSource random) {
            return 100 + random.nextInt(70);
        }
    }

    // =====================================================================================

    /** Schwarze Witwe: Sie bäumt sich auf und schleudert dreimal Seide; trifft sie, ist er eingesponnen – freistrampeln oder losschneiden lassen. */
    public static final class Cocoon extends Performed {
        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 1.8 && dist <= 9.0 && able(f) && Webbing.kind(f.target) == null;
        }

        @Override
        public boolean act(Fight f, int t) {
            if (f.target != null && t % 5 == 0) {
                turn(f, Fight.yawTo(f.mob.position(), f.target.position()), 25.0f);
                if (Webbing.kind(f.target) != Webbed.Kind.COCOON) {
                    Vec3 from = spinner(f);
                    Vec3 to = Motion.ahead(f.target, from.distanceTo(f.target.position()) / 1.15).add(0.0, f.target.getBbHeight() * 0.5, 0.0);
                    WebShot.lob(f.level(), f.mob, WebShot.Kind.COCOON, from, to, 1.15, 0.0f, 170);
                    f.sound(SoundEvents.FISHING_BOBBER_THROW, 1.0f, 0.6f);
                }
            }
            return t < 10;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 230 + random.nextInt(110);
        }
    }

    // =====================================================================================

    /** Geißelspinne: zwei Hiebe mit den langen Fühlern, erst von links, dann von rechts; sie reißen den Schild beiseite. */
    public static final class Whip extends Performed {
        private static final double REACH = 5.4;

        @Override
        String mark() {
            return "eins";
        }

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 1.2 && dist <= REACH && able(f);
        }

        @Override
        public boolean act(Fight f, int t) {
            int second = clip(f).at("zwei") - clip(f).at("eins");
            if (f.target != null && t > 2 && t < second - 5) {
                turn(f, Fight.yawTo(f.mob.position(), f.target.position()), 10.0f);
            }
            if (t == 0 || t == second) {
                this.lash(f, t == 0 ? 1.0 : -1.0);
            }
            return t < second;
        }

        private void lash(Fight f, double from) {
            f.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.3f, 0.55f);
            f.sound(SoundEvents.LEAD_BREAK, 1.2f, 0.6f);
            Vec3 ahead = f.forward();
            Vec3 left = new Vec3(ahead.z, 0.0, -ahead.x);
            for (int i = -3; i <= 3; i++) {
                double w = i * 0.36;
                Vec3 p = f.mob.position().add(ahead.scale(Math.cos(w) * REACH * 0.85)).add(left.scale(Math.sin(w) * REACH * 0.85)).add(0.0, 0.7, 0.0);
                f.particles(ParticleTypes.CRIT, p, 2, 0.12, 0.02);
            }
            for (LivingEntity victim : f.victims(f.mob.getBoundingBox().inflate(REACH, 1.2, REACH))) {
                Vec3 to = victim.position().subtract(f.mob.position()).multiply(1.0, 0.0, 1.0);
                if (to.length() > REACH + victim.getBbWidth() * 0.5 || to.lengthSqr() > 0.3 && to.normalize().dot(ahead) < 0.12) {
                    continue;
                }
                if (victim.isBlocking()) {
                    MeleeMoves.breakShield(f, victim, 3.0f);
                    f.sound(SoundEvents.SHIELD_BLOCK, 1.0f, 0.7f);
                }
                if (f.strike(victim, 0.8f, 0.0, 5.0f)) {
                    Vec3 side = left.scale(-from * 0.42);
                    victim.setDeltaMovement(victim.getDeltaMovement().add(side.x, 0.16, side.z));
                    victim.needsSync = true;
                }
            }
        }

        @Override
        public int cooldown(RandomSource random) {
            return 105 + random.nextInt(70);
        }
    }

    // =====================================================================================

    /** Höhlenspinne: Sie reißt die Kiefer auf und spritzt Gift. */
    public static final class VenomSpray extends Performed {
        private static final double REACH = 4.6;

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 1.3 && dist <= REACH && able(f);
        }

        @Override
        public boolean tracks(Fight f, int t) {
            return t < 7;
        }

        @Override
        public boolean act(Fight f, int t) {
            if (t == 0) {
                f.sound(SoundEvents.LLAMA_SPIT, 1.0f, 1.4f);
            }
            Vec3 mouth = above(f.mob, 0.5).add(f.forward().scale(f.mob.getBbWidth() * 0.5));
            double far = Math.min(REACH, 1.2 + t * 0.95);
            for (int i = 0; i < 9; i++) {
                double w = (f.random().nextDouble() - 0.5) * 0.9;
                Vec3 dir = f.forward().yRot((float) w);
                Vec3 p = mouth.add(dir.scale(far * (0.75 + f.random().nextDouble() * 0.3))).add(0.0, 0.25 - 0.09 * t, 0.0);
                f.particles(new DustParticleOptions(i % 3 == 0 ? 0xC8F060 : 0x7CC832, 1.0f), p, 1, 0.08, 0.0);
            }
            for (LivingEntity victim : f.victims(f.mob.getBoundingBox().inflate(far, 0.9, far))) {
                Vec3 to = victim.position().subtract(f.mob.position()).multiply(1.0, 0.0, 1.0);
                if (to.length() > far + 0.5 || to.lengthSqr() > 0.2 && to.normalize().dot(f.forward()) < 0.82 || !f.hit.add(victim.getId())) {
                    continue;
                }
                if (victim.isBlocking()) {
                    f.sound(SoundEvents.SHIELD_BLOCK, 0.8f, 1.2f);
                    continue;
                }
                victim.hurtServer(f.level(), f.mob.damageSources().mobAttack(f.mob), (float) f.mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * 0.6f);
                victim.addEffect(new MobEffectInstance(MobEffects.POISON, 130, 0), f.mob);
            }
            return t < 4;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 110 + random.nextInt(70);
        }
    }
}
