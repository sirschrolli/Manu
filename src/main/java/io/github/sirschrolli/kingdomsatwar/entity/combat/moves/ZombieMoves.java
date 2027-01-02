package io.github.sirschrolli.kingdomsatwar.entity.combat.moves;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Floored;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Move;
import io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.BilePuddle;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.GraveHands;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.SeveredLimb;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.Shambler;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieClip;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieMotor;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Die Attacken, die nur Zombies haben (seit 2.0). Jede hat ihre eigene Bewegung ({@link ZombieClip}), und die sagt auch, wann etwas geschieht. Wer keine
 * Beine mehr hat, ein Kind ist oder im Wasser steht, kann keine davon.
 */
public final class ZombieMoves {
    private ZombieMoves() {}

    /** Hier beginnt jede: mit ihrer Bewegung. Bricht sie vorzeitig ab, blendet auch die Bewegung aus. */
    private abstract static class Performed extends Move {
        abstract ZombieClip clip();

        static ZombieMotor motor(Fight f) {
            return ((Shambler) f.mob).motor();
        }

        static boolean able(Fight f) {
            return f.mob instanceof Shambler && motor(f).ready() && f.target != null && MeleeMoves.sees(f, f.target);
        }

        @Override
        public void begin(Fight f) {
            motor(f).play(this.clip());
            f.mob.playAmbientSound();
        }

        @Override
        public void end(Fight f) {
            if (f.mob instanceof Shambler shambler && shambler.motor().clip() == this.clip() && f.mob.isAlive() && !f.finished()) {
                shambler.motor().halt();
            }
        }
    }

    private static Vec3 mouth(Mob mob, Vec3 forward) {
        return mob.position().add(forward.scale(0.5 * mob.getScale())).add(0.0, mob.getBbHeight() * 0.8, 0.0);
    }

    // =====================================================================================

    /**
     * Umwerfen: Er bäumt sich auf, reißt die Arme hoch und lässt sich mit dem ganzen Körper nach vorn fallen. Wen er unter sich begräbt, der liegt eine
     * gute Sekunde am Boden. Danach muss er sich selbst erst wieder aufrappeln – die beste Gelegenheit, zuzuschlagen.
     */
    public static final class Topple extends Performed {
        /** So lange (Ticks) liegt, wen er umwirft. */
        public static final int FLOORED = 26;
        private static final int LANDS = ZombieClip.UMWERFEN.first("hit");

        @Override
        ZombieClip clip() {
            return ZombieClip.UMWERFEN;
        }

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 0.7 && dist <= 2.8 && able(f) && Math.abs(f.target.getY() - f.mob.getY()) < 1.2;
        }

        @Override
        public int windup(Fight f) {
            return LANDS;
        }

        @Override
        public boolean tracks(Fight f, int t) {
            return t < 11;
        }

        @Override
        public void warn(Fight f, int t) {
            if (t == 9) {
                f.sound(SoundEvents.ZOMBIE_AMBIENT, 1.2f, 0.55f);
            }
            float step = this.clip().step(t);
            if (step > 0.0f) {
                f.mob.move(MoverType.SELF, f.forward().scale(step * f.mob.getScale()));
            }
        }

        @Override
        public boolean act(Fight f, int t) {
            if (t > 0) {
                return false;
            }
            Mob mob = f.mob;
            Vec3 middle = mob.position().add(f.forward().scale(0.55 * mob.getScale()));
            f.sound(SoundEvents.PLAYER_BIG_FALL, 1.3f, 0.6f);
            MeleeMoves.groundDust(f, middle, 26, 0.7, 0.12);
            for (LivingEntity victim : f.victims(new AABB(middle, middle).inflate(1.05, 1.1, 1.05))) {
                if (MeleeMoves.flat(victim.position(), middle) > 1.15 + victim.getBbWidth() * 0.5) {
                    continue;
                }
                MeleeMoves.breakShield(f, victim, 2.0f);
                if (f.strike(victim, 1.4f, 0.12, 4.0f)) {
                    Floored.knock(victim, FLOORED, mob);
                    f.sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 0.6f);
                }
            }
            return false;
        }

        @Override
        public int recover(Fight f) {
            return this.clip().length() - LANDS - 1;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 130 + random.nextInt(90);
        }
    }

    // =====================================================================================

    /** Galle spucken: Er würgt dreimal, dann speit er einen Schwall. Wo er auftrifft, bleibt eine ätzende Pfütze liegen, in der man kaum vorankommt. */
    public static final class Bile extends Performed {
        private static final int SPITS = ZombieClip.GALLE.first("spit");
        private static final int STREAM = ZombieClip.GALLE.first("stop") - SPITS;
        public static final double RANGE = 8.0;

        @Override
        ZombieClip clip() {
            return ZombieClip.GALLE;
        }

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 1.8 && dist <= RANGE + 0.5 && able(f);
        }

        @Override
        public int windup(Fight f) {
            return SPITS;
        }

        @Override
        public boolean tracks(Fight f, int t) {
            return t < SPITS - 3;
        }

        private static int color(Fight f) {
            return f.mob instanceof Shambler shambler ? shambler.limbs().kind().bile : Shambler.Kind.REVENANT.bile;
        }

        @Override
        public void warn(Fight f, int t) {
            if (t % 7 == 2) {
                f.sound(SoundEvents.SLIME_SQUISH, 0.8f, 0.5f + t * 0.01f);
            }
            if (t > 5 && t % 3 == 0) {
                f.particles(new DustParticleOptions(color(f), 0.8f), mouth(f.mob, f.forward()), 2, 0.06, 0.0);
            }
        }

        @Override
        public boolean act(Fight f, int t) {
            Mob mob = f.mob;
            Vec3 from = mouth(mob, f.forward());
            if (t == 0) {
                Vec3 to = f.target == null ? mob.position().add(f.forward().scale(4.0)) : f.target.position().add(f.target.getDeltaMovement().multiply(4.0, 0.0, 4.0));
                Vec3 flat = to.subtract(mob.position()).multiply(1.0, 0.0, 1.0);
                // der Schwall geht, wohin er schaut – nur die Weite richtet sich nach dem Ziel
                double far = Mth.clamp(flat.length(), 1.6, RANGE);
                f.a = new Vec3(mob.getX() + f.forward().x * far, to.y, mob.getZ() + f.forward().z * far);
                f.sound(SoundEvents.LLAMA_SPIT, 1.3f, 0.45f);
                f.sound(SoundEvents.SLIME_SQUISH, 1.2f, 0.5f);
            }
            RandomSource random = f.random();
            double arc = 0.25 + from.distanceTo(f.a) * 0.06;
            for (int i = 0; i < 7; i++) {
                double u = (i + random.nextDouble()) / 7.0;
                if (u > (t + 1) / 4.0) {
                    break;
                }
                Vec3 p = from.lerp(f.a, u).add(0.0, 4.0 * arc * u * (1.0 - u), 0.0);
                f.particles(new DustParticleOptions(color(f), 1.0f + random.nextFloat() * 0.9f), p, 2, 0.05 + u * 0.12, 0.0);
            }
            if (t == 4) {
                BilePuddle.spill(f.level(), mob, f.a, color(f));
                f.level().playSound(null, f.a.x, f.a.y, f.a.z, SoundEvents.SLIME_SQUISH, mob.getSoundSource(), 1.0f, 0.6f);
            }
            if (t >= 2 && t % 2 == 0) {
                for (LivingEntity victim : f.victims(new AABB(from, f.a).inflate(1.0))) {
                    if (f.hit.contains(victim.getId()) || off(victim.position().add(0.0, victim.getBbHeight() * 0.5, 0.0), from, f.a) > 0.75 + victim.getBbWidth() * 0.5) {
                        continue;
                    }
                    f.hit.add(victim.getId());
                    f.strike(victim, 0.8f, 0.1, 2.0f);
                    victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1, false, true), mob);
                }
            }
            return t < STREAM;
        }

        /** Abstand eines Punkts von der Strecke. */
        private static double off(Vec3 p, Vec3 a, Vec3 b) {
            Vec3 d = b.subtract(a);
            double u = Mth.clamp(p.subtract(a).dot(d) / Math.max(1.0e-6, d.lengthSqr()), 0.0, 1.0);
            return a.add(d.scale(u)).distanceTo(p);
        }

        @Override
        public int recover(Fight f) {
            return this.clip().length() - SPITS - STREAM - 1;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 170 + random.nextInt(110);
        }
    }

    // =====================================================================================

    /** Armwurf: Er reißt sich den linken Arm aus und schleudert ihn. Das geht nur einmal – danach hat er nur noch einen und lernt eine andere Attacke. */
    public static final class ArmThrow extends Performed {
        private static final int RIPS = ZombieClip.ARMWURF.first("rip");
        private static final int THROWS = ZombieClip.ARMWURF.first("throw");
        public static final float DAMAGE = 6.0f;

        @Override
        ZombieClip clip() {
            return ZombieClip.ARMWURF;
        }

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 3.0 && dist <= 15.0 && able(f) && motor(f).bothArms() && f.mob.getOffhandItem().isEmpty();
        }

        @Override
        public int windup(Fight f) {
            return THROWS;
        }

        @Override
        public boolean tracks(Fight f, int t) {
            return t < THROWS - 2;
        }

        @Override
        public void warn(Fight f, int t) {
            if (t == RIPS) {
                motor(f).rip(f.level());
                f.sound(SoundEvents.ZOMBIE_AMBIENT, 1.2f, 1.3f);
                f.n = 1;
            }
        }

        private static Vec3 hand(Fight f) {
            return f.mob.position().add(f.forward().scale(0.35 * f.mob.getScale())).add(0.0, f.mob.getBbHeight() * 0.98, 0.0);
        }

        @Override
        public boolean act(Fight f, int t) {
            LivingEntity target = f.target;
            if (f.n == 1 && target != null) {
                Vec3 to = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0).add(target.getDeltaMovement().multiply(6.0, 0.0, 6.0));
                SeveredLimb.hurl(f.level(), f.mob, hand(f), to, DAMAGE);
                f.sound(SoundEvents.WITCH_THROW, 1.2f, 0.55f);
                f.n = 2;
            }
            return false;
        }

        @Override
        public void end(Fight f) {
            super.end(f);
            if (f.n == 1) {
                SeveredLimb.drop(f.level(), f.mob, SeveredLimb.Part.LEFT_ARM, f.forward());      // unterbrochen: Er lässt ihn fallen
            }
            if (f.n > 0) {
                f.relearn(MoveKind.ARM_THROW);
            }
        }

        @Override
        public int recover(Fight f) {
            return this.clip().length() - THROWS - 1;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 60 + random.nextInt(60);
        }
    }

    // =====================================================================================

    /** Hände aus dem Boden: Er rammt die Arme in die Erde. Unter dem Opfer bröckelt der Boden, dann greifen Hände nach den Füßen und halten fest. */
    public static final class HandsFromBelow extends Performed {
        private static final int RAMS = ZombieClip.ERDHAENDE.first("ram");
        private static final int DONE = ZombieClip.ERDHAENDE.first("done");

        @Override
        ZombieClip clip() {
            return ZombieClip.ERDHAENDE;
        }

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 2.0 && dist <= 13.0 && able(f) && f.target.onGround() && !f.target.isPassenger();
        }

        @Override
        public int windup(Fight f) {
            return RAMS;
        }

        @Override
        public boolean act(Fight f, int t) {
            Vec3 at = f.mob.position().add(f.forward().scale(0.6 * f.mob.getScale()));
            if (t == 0) {
                f.sound(SoundEvents.ROOTED_DIRT_BREAK, 1.6f, 0.45f);
                f.sound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.6f, 0.5f);
                MeleeMoves.groundDust(f, at, 24, 0.4, 0.12);
                if (f.target != null) {
                    f.held = GraveHands.rise(f.level(), f.mob, f.target.position().add(f.target.getDeltaMovement().multiply(3.0, 0.0, 3.0)));
                }
            } else if (t % 6 == 0) {
                MeleeMoves.groundDust(f, at, 5, 0.35, 0.05);
            }
            return t < DONE - RAMS;
        }

        @Override
        public int recover(Fight f) {
            return this.clip().length() - DONE - 1;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 230 + random.nextInt(130);
        }
    }

    // =====================================================================================

    /** Die Horde rufen: ein Stöhnen, das weithin zu hören ist. Alle Zombies der Umgebung kommen und haben es eilig. */
    public static final class Horde extends Performed {
        private static final int CALLS = ZombieClip.HORDE.first("call");
        public static final double RANGE = 32.0;
        /** So lange (Ticks) eilen sie. */
        public static final int HURRY = 200;

        @Override
        ZombieClip clip() {
            return ZombieClip.HORDE;
        }

        /** Wer ihn hört und noch nicht mitkämpft. */
        private static List<Zombie> listeners(Fight f) {
            boolean piglin = f.mob instanceof ZombifiedPiglin;
            return f.level().getEntitiesOfClass(Zombie.class, f.mob.getBoundingBox().inflate(RANGE, 12.0, RANGE),
                    z -> z != f.mob && z instanceof Shambler && z.isAlive() && !z.isNoAi() && z instanceof ZombifiedPiglin == piglin && z.getTarget() != f.target);
        }

        @Override
        public boolean ready(Fight f, double dist) {
            return dist <= 24.0 && able(f) && !listeners(f).isEmpty();
        }

        @Override
        public int windup(Fight f) {
            return CALLS;
        }

        @Override
        public boolean act(Fight f, int t) {
            if (t == 0) {
                boolean piglin = f.mob instanceof ZombifiedPiglin;
                f.sound(piglin ? SoundEvents.ZOMBIFIED_PIGLIN_ANGRY : SoundEvents.ZOMBIE_AMBIENT, 4.0f, piglin ? 0.55f : 0.5f);
                f.sound(SoundEvents.RAVAGER_ROAR, 1.2f, 0.55f);
                if (f.target != null) {
                    for (Zombie zombie : listeners(f)) {
                        ((Shambler) zombie).motor().answer(f.target, HURRY);
                    }
                }
            }
            if (t % 5 == 0 && t <= 15) {
                MeleeMoves.ring(f, f.mob.position(), 0.8 + t * 0.22, 18, f.dust(1.3f));
                f.particles(ParticleTypes.NOTE, mouth(f.mob, f.forward()), 1, 0.2, 0.0);
            }
            return t < 27;
        }

        @Override
        public int recover(Fight f) {
            return this.clip().length() - CALLS - 28;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 420 + random.nextInt(200);
        }
    }
}
