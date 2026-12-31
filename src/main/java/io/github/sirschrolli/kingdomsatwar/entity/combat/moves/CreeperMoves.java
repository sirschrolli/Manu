package io.github.sirschrolli.kingdomsatwar.entity.combat.moves;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Motion;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Move;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.Aftermath;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperAct;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperEffects;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperMotor;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperShot;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CrystalSpear;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.Detonation;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.GasCloud;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.KelpRope;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.RootSnare;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Die Attacken der Kriecher (seit 2.0): jede Art hat genau eine, und keine zwei haben dieselbe. Sie alle bringen ihr Opfer in Reichweite der Explosion – oder
 * bestrafen es dafür, dass es davonläuft. Die Bewegungen dazu stehen in tools/wesen/creeper_clips.py, ihre Zeiten in CreeperClips.
 */
public final class CreeperMoves {
    private CreeperMoves() {}

    private abstract static class Performed extends Move {
        static CreeperMotor motor(Fight f) {
            return ((PlantCreeper) f.mob).motor();
        }

        static boolean able(Fight f) {
            return f.mob instanceof PlantCreeper && motor(f).ready() && f.target != null && MeleeMoves.sees(f, f.target);
        }

        /** Wann (Tick der Bewegung) sie trifft. */
        static int at(Fight f, String mark) {
            return motor(f).clip(CreeperAct.ATTACK).at(mark);
        }

        static Vec3 above(LivingEntity mob, double share) {
            return mob.position().add(0.0, mob.getBbHeight() * share, 0.0);
        }

        /** Wo das Ziel in so vielen Ticks ist, wenn es weiterläuft. */
        static Vec3 ahead(LivingEntity target, double ticks) {
            return Motion.ahead(target, ticks);
        }

        @Override
        public int windup(Fight f) {
            return at(f, "treffer");
        }

        @Override
        public void begin(Fight f) {
            motor(f).play(CreeperAct.ATTACK);
            f.sound(((PlantCreeper) f.mob).getLook().call(), 1.4f, 1.1f);
        }

        @Override
        public int recover(Fight f) {
            return Math.max(4, motor(f).clip(CreeperAct.ATTACK).ticks() - motor(f).time());
        }

        @Override
        public void end(Fight f) {
            if (f.mob instanceof PlantCreeper creeper && creeper.isAlive() && !f.finished() && creeper.motor().act() != CreeperAct.FINISH) {
                creeper.motor().halt();
            }
        }

        @Override
        public int cooldown(RandomSource random) {
            return 130 + random.nextInt(90);
        }
    }

    // =====================================================================================

    /** Waldkriecher: Er rammt die Vorderbeine in den Boden; unter dem Ziel brechen Wurzeln heraus und halten es fest. */
    public static final class Roots extends Performed {
        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 2.6 && dist <= 11.0 && able(f) && f.mob.onGround() && Math.abs(f.target.getY() - f.mob.getY()) < 4.0;
        }

        @Override
        public boolean act(Fight f, int t) {
            if (t == 0) {
                f.sound(SoundEvents.ROOTED_DIRT_BREAK, 1.5f, 0.5f);
                MeleeMoves.groundDust(f, f.mob.position().add(f.forward().scale(0.7)), 26, 0.4, 0.14);
                if (f.target != null) {
                    f.a = ahead(f.target, 5.0);
                    RootSnare.rise(f.level(), f.mob, f.a, 1.0f, 1.0f);
                }
            }
            // die Wurzeln laufen unter der Erde auf ihn zu
            if (t < 8) {
                Vec3 p = f.mob.position().lerp(f.a, (t + 1) / 8.0);
                MeleeMoves.groundDust(f, p, 9, 0.18, 0.1);
            }
            return t < 12;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 150 + random.nextInt(80);
        }
    }

    // =====================================================================================

    /** Wüstenkriecher: Er zieht sich zusammen, dann fliegen die Stacheln in einem breiten Fächer. */
    public static final class Spines extends Performed {
        public static final float DAMAGE = 2.4f;

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 2.8 && dist <= 13.0 && able(f);
        }

        @Override
        public boolean tracks(Fight f, int t) {
            return t < 9;
        }

        @Override
        public boolean act(Fight f, int t) {
            if (t % 3 != 0) {
                return true;
            }
            int wave = t / 3;
            Vec3 from = above(f.mob, 0.62);
            Vec3 to = f.target == null ? from.add(f.forward().scale(6.0)) : ahead(f.target, 3.0).add(0.0, f.target.getBbHeight() * 0.5, 0.0);
            double pitch = Mth.atan2(to.y - from.y, Math.max(0.5, to.subtract(from).horizontalDistance()));
            for (int i = -3; i <= 3; i++) {
                double yaw = Math.toRadians(f.yaw + i * 7.5 + (wave == 1 ? 3.7 : 0.0));
                Vec3 dir = new Vec3(-Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch) + 0.012 * wave, Math.cos(yaw) * Math.cos(pitch));
                CreeperShot.spine(f.level(), f.mob, from.add(dir.scale(0.5)), dir, 1.15, DAMAGE);
            }
            f.sound(SoundEvents.CROSSBOW_SHOOT, 1.0f, 1.5f - wave * 0.15f);
            f.particles(CreeperEffects.bits(PlantCreeper.Look.WUESTE), from, 14, 0.35, 0.1);
            return wave < 1;
        }
    }

    // =====================================================================================

    /** Schneekriecher: Er scharrt, senkt den Kopf wie ein Widder und stürmt los wie eine Lawine; wen er trifft, den wirft er hoch. */
    public static final class Avalanche extends Performed {
        private static final int RUN = 34;

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 4.0 && dist <= 17.0 && able(f) && f.mob.onGround() && Math.abs(f.target.getY() - f.mob.getY()) < 2.5;
        }

        @Override
        public int windup(Fight f) {
            return at(f, "los");
        }

        @Override
        public boolean tracks(Fight f, int t) {
            return t < 18;
        }

        @Override
        public void warn(Fight f, int t) {
            if (t % 5 == 3) {
                MeleeMoves.groundDust(f, f.mob.position().add(f.forward().scale(0.6)), 12, 0.25, 0.14);
                f.sound(SoundEvents.SNOW_BREAK, 1.0f, 0.7f);
            }
        }

        @Override
        public boolean act(Fight f, int t) {
            if (t == 0) {
                motor(f).play(CreeperAct.RUSH);
                f.sound(SoundEvents.RAVAGER_ROAR, 0.8f, 1.5f);
            }
            if (!rush(f, t, 0.6, 2.6f)) {
                return false;
            }
            for (LivingEntity victim : f.victims(f.mob.getBoundingBox().inflate(0.5))) {
                MeleeMoves.breakShield(f, victim, 1.5f);
                if (f.strike(victim, 1.6f, 0.0, 6.0f)) {
                    f.knock(victim, 1.35, 0.42);
                    f.sound(SoundEvents.GOAT_RAM_IMPACT, 1.2f, 0.7f);
                    f.particles(ParticleTypes.SNOWFLAKE, above(victim, 0.5), 40, 0.5, 0.15);
                    victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), 100));
                    f.n = 1;
                    return false;
                }
            }
            return t < RUN;
        }

        @Override
        public int recover(Fight f) {
            motor(f).play(CreeperAct.FINISH);
            return motor(f).clip(CreeperAct.FINISH).ticks();
        }

        @Override
        public int cooldown(RandomSource random) {
            return 150 + random.nextInt(90);
        }
    }

    /** Geradeaus, nur ein klein wenig lenkend; {@code false}: Etwas war im Weg. */
    private static boolean rush(Fight f, int t, double speed, float steer) {
        Mob mob = f.mob;
        if (f.target != null && f.target.isAlive()) {
            f.yaw = Mth.approachDegrees(f.yaw, Fight.yawTo(mob.position(), f.target.position()), steer);
        }
        Vec3 dir = f.forward();
        Vec3 v = mob.getDeltaMovement();
        double pace = speed * Math.min(1.0, 0.45 + t * 0.12);
        mob.setDeltaMovement(dir.x * pace, v.y, dir.z * pace);
        mob.setYRot(f.yaw);
        mob.setYBodyRot(f.yaw);
        mob.setYHeadRot(f.yaw);
        if (t % 5 == 0) {
            f.sound(SoundEvents.RAVAGER_STEP, 0.8f, 1.1f);
        }
        return t <= 2 || !mob.horizontalCollision;
    }

    // =====================================================================================

    /** Höhlenkriecher: Er presst sich zusammen und stößt zweimal eine Wolke Sporen aus, in der man nichts mehr sieht. */
    public static final class Spores extends Performed {
        public static final double REACH = 4.6;

        @Override
        public boolean ready(Fight f, double dist) {
            return dist <= REACH && able(f);
        }

        @Override
        public boolean act(Fight f, int t) {
            int again = at(f, "nochmal") - at(f, "treffer");
            if (t == 0 || t == again) {
                Vec3 at = above(f.mob, 0.75);
                f.sound(SoundEvents.PUFFER_FISH_BLOW_OUT, 1.5f, 0.6f);
                f.particles(ParticleTypes.WARPED_SPORE, at, 150, 1.8, 0.1);
                CreeperEffects.splash(f.level(), at, CreeperEffects.color(PlantCreeper.Look.HOEHLE), 70, 1.7);
                for (LivingEntity victim : f.victims(new AABB(at, at).inflate(REACH, 2.5, REACH))) {
                    if (victim.distanceToSqr(f.mob) > REACH * REACH) {
                        continue;
                    }
                    victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 70, 0, false, true), f.mob);
                    victim.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0, false, true), f.mob);
                    victim.hurtServer(f.level(), f.mob.damageSources().indirectMagic(f.mob, f.mob), 2.0f);
                }
            }
            return t < again;
        }
    }

    // =====================================================================================

    /** Dschungelkriecher: Er biegt sich zurück wie ein Katapult und schleudert eine Samenkapsel von seinem Rücken; sie springt einmal auf, glüht und geht hoch. */
    public static final class Seeds extends Performed {
        public static final float DAMAGE = 6.0f;

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 3.6 && dist <= 19.0 && able(f);
        }

        @Override
        public void warn(Fight f, int t) {
            if (t == at(f, "pfluecken")) {
                f.sound(SoundEvents.CAVE_VINES_PICK_BERRIES, 1.4f, 0.7f);
            }
        }

        @Override
        public boolean act(Fight f, int t) {
            if (f.target != null) {
                Vec3 from = above(f.mob, 1.0).add(f.forward().scale(0.7));
                double far = f.target.distanceTo(f.mob);
                Vec3 to = ahead(f.target, Math.min(22.0, far / 0.62)).add(0.0, 0.1, 0.0);
                CreeperShot.lob(f.level(), f.mob, CreeperShot.Kind.SEED, from, to, DAMAGE, 2.7);
                f.sound(SoundEvents.WITCH_THROW, 1.2f, 0.7f);
            }
            return false;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 62 + random.nextInt(46);
        }
    }

    // =====================================================================================

    /** Sumpfkriecher: Er bläht sich auf und bläst Faulgas vor sich her, das sich gleich darauf entzündet. */
    public static final class Gas extends Performed {
        public static final float DAMAGE = 6.5f;

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 1.6 && dist <= 8.0 && able(f);
        }

        @Override
        public boolean act(Fight f, int t) {
            int blows = at(f, "ende") - at(f, "treffer");
            Vec3 mouth = above(f.mob, 0.72).add(f.forward().scale(0.9));
            if (t == 0) {
                f.sound(SoundEvents.PUFFER_FISH_BLOW_OUT, 1.6f, 0.5f);
                double far = f.target == null ? 4.0 : Mth.clamp(f.target.distanceTo(f.mob) - 0.6, 1.5, 6.5);
                // sie treibt genau bis zu ihm (jeder Tick bremst sie ein wenig)
                double sum = (1.0 - Math.pow(0.93, GasCloud.DRIFTS)) / (1.0 - 0.93);
                Vec3 drift = f.forward().scale(far / sum).add(0.0, 0.004, 0.0);
                GasCloud.breathe(f.level(), f.mob, mouth, drift, DAMAGE);
            }
            if (t % 2 == 0) {
                f.level().sendParticles(new net.minecraft.core.particles.DustParticleOptions(0xB8D03A, 1.8f), mouth.x, mouth.y, mouth.z, 5, 0.2, 0.15, 0.2, 0.0);
            }
            return t < blows;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 110 + random.nextInt(70);
        }
    }

    // =====================================================================================

    /** Küstenkriecher: Er wirft den Tangarm aus und zieht heran, was hängen bleibt. */
    public static final class Rope extends Performed {
        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 3.2 && dist <= 11.5 && able(f);
        }

        @Override
        public boolean tracks(Fight f, int t) {
            return t < 11;
        }

        @Override
        public boolean act(Fight f, int t) {
            if (t == 0 && f.target != null) {
                Vec3 from = above(f.mob, 0.62).add(f.forward().scale(0.6));
                Vec3 to = ahead(f.target, f.target.distanceTo(f.mob) / KelpRope.SPEED).add(0.0, f.target.getBbHeight() * 0.55, 0.0);
                f.held = KelpRope.cast(f.level(), f.mob, from, to);
                f.sound(SoundEvents.FISHING_BOBBER_THROW, 1.4f, 0.6f);
            }
            if (f.held instanceof KelpRope rope && f.taken >= 8.0f) {
                rope.snap();                                                           // ein kräftiger Hieb, und er lässt los
            }
            return f.held != null && !f.held.isRemoved() && t < 34;
        }

        @Override
        public void end(Fight f) {
            if (f.held instanceof KelpRope rope && !rope.isRemoved()) {
                rope.snap();
            }
            super.end(f);
        }
    }

    // =====================================================================================

    /** Bergkriecher: Er rollt sich zu einem Felsblock zusammen und walzt alles nieder; Pfeile prallen dabei ab. Trifft er eine Wand, prallt er einmal zurück. */
    public static final class Roll extends Performed {
        private static final int RUN = 46;

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 3.4 && dist <= 17.0 && able(f) && f.mob.onGround() && Math.abs(f.target.getY() - f.mob.getY()) < 3.0;
        }

        @Override
        public int windup(Fight f) {
            return at(f, "los");
        }

        @Override
        public boolean act(Fight f, int t) {
            if (t == 0) {
                motor(f).play(CreeperAct.RUSH);
                f.d = 0.0;
            }
            if (!rush(f, t - (int) f.d, 0.66, 3.4f)) {
                f.sound(SoundEvents.STONE_BREAK, 1.6f, 0.5f);
                MeleeMoves.groundDust(f, above(f.mob, 0.4), 40, 0.5, 0.2);
                if (f.n++ > 0) {
                    return false;
                }
                f.yaw = Mth.wrapDegrees(f.yaw + 180.0f);
                f.d = t;
                f.hit.clear();
                f.mob.setDeltaMovement(f.forward().x * 0.4, 0.26, f.forward().z * 0.4);
            }
            if (t % 3 == 0) {
                f.sound(SoundEvents.STONE_HIT, 1.1f, 0.55f);
            }
            for (LivingEntity victim : f.victims(f.mob.getBoundingBox().inflate(0.4))) {
                if (!f.hit.add(victim.getId())) {
                    continue;
                }
                MeleeMoves.breakShield(f, victim, 2.0f);
                if (f.strike(victim, 1.7f, 0.0, 6.0f)) {
                    f.knock(victim, 1.1, 0.3);
                    f.sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.6f);
                }
            }
            return t < RUN;
        }

        @Override
        public int recover(Fight f) {
            motor(f).play(CreeperAct.FINISH);
            return motor(f).clip(CreeperAct.FINISH).ticks() + (f.n > 1 ? 14 : 2);
        }

        @Override
        public int cooldown(RandomSource random) {
            return 140 + random.nextInt(90);
        }
    }

    // =====================================================================================

    /** Kristallkriecher: Er springt und schlägt mit allen vieren in den Stein; auf das Ziel zu schießt ein Kristallspeer nach dem anderen aus dem Boden. */
    public static final class Spears extends Performed {
        public static final float DAMAGE = 5.0f;
        private static final int COUNT = 9;

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 2.4 && dist <= 11.5 && able(f) && f.mob.onGround() && Math.abs(f.target.getY() - f.mob.getY()) < 3.0;
        }

        @Override
        public boolean tracks(Fight f, int t) {
            return t < 12;
        }

        @Override
        public boolean act(Fight f, int t) {
            if (t == 0) {
                f.sound(SoundEvents.AMETHYST_BLOCK_BREAK, 1.6f, 0.5f);
                MeleeMoves.groundDust(f, f.mob.position().add(f.forward().scale(0.8)), 26, 0.4, 0.14);
                f.a = f.mob.position();
            }
            Vec3 at = f.a.add(f.forward().scale(1.7 + t * 1.25));
            Vec3 ground = Aftermath.floor(f.level(), at.add(0.0, 1.2, 0.0));
            if (Math.abs(ground.y - f.a.y) > 3.5) {
                return false;
            }
            f.a = new Vec3(f.a.x, ground.y, f.a.z);
            CrystalSpear.rise(f.level(), f.mob, at.add(0.0, ground.y - at.y + 0.2, 0.0), DAMAGE);
            return t < COUNT - 1;
        }
    }

    // =====================================================================================

    /** Glutkriecher: Er brüllt, die Flamme schießt hoch, dann rennt er mitten hindurch – hinter ihm brennt der Boden. */
    public static final class Embers extends Performed {
        private static final int RUN = 40;

        @Override
        public boolean ready(Fight f, double dist) {
            return dist >= 3.4 && dist <= 15.0 && able(f) && f.mob.onGround() && Math.abs(f.target.getY() - f.mob.getY()) < 3.0;
        }

        @Override
        public int windup(Fight f) {
            return at(f, "los");
        }

        @Override
        public void warn(Fight f, int t) {
            if (t == 8) {
                f.sound(SoundEvents.BLAZE_SHOOT, 1.2f, 0.6f);
                f.particles(ParticleTypes.FLAME, above(f.mob, 1.1), 40, 0.25, 0.08);
            }
        }

        @Override
        public boolean act(Fight f, int t) {
            if (t == 0) {
                motor(f).play(CreeperAct.RUSH);
                f.b = f.mob.position();
            }
            // erst auf ihn zu, dann geradeaus weiter
            boolean past = f.target == null || f.target.position().subtract(f.mob.position()).dot(f.forward()) < 0.4;
            if (!rush(f, t, 0.56, past ? 0.0f : 6.0f)) {
                return false;
            }
            if (f.b.distanceToSqr(f.mob.position()) > 1.3 * 1.3) {
                f.b = f.mob.position();
                Aftermath.leave(f.level(), PlantCreeper.Look.GLUT, f.b, 0.34f, 130);
            }
            for (LivingEntity victim : f.victims(f.mob.getBoundingBox().inflate(0.45))) {
                if (f.hit.add(victim.getId()) && f.strike(victim, 1.0f, 0.5, 4.0f)) {
                    victim.igniteForSeconds(4.0f);
                }
            }
            return t < RUN;
        }

        @Override
        public int recover(Fight f) {
            motor(f).halt();
            return 6;
        }
    }

    // =====================================================================================

    /** Leerenkriecher: Seine Stücke gehen auseinander, dazwischen klafft die Leere und zieht alles heran; dann schlagen sie wieder zusammen. */
    public static final class Pull extends Performed {
        public static final double REACH = 8.5;

        @Override
        public boolean ready(Fight f, double dist) {
            return dist <= REACH - 0.5 && dist >= 1.5 && able(f);
        }

        @Override
        public boolean act(Fight f, int t) {
            int shuts = at(f, "schluss") - at(f, "treffer");
            if (t == 0) {
                f.sound(SoundEvents.PORTAL_TRIGGER, 0.5f, 1.7f);
            }
            if (t % 8 == 0 && t < shuts) {
                f.sound(SoundEvents.BEACON_AMBIENT, 1.6f, 0.5f + t * 0.012f);
            }
            Vec3 heart = above(f.mob, 0.5);
            if (t < shuts) {
                for (LivingEntity victim : f.victims(new AABB(heart, heart).inflate(REACH, 5.0, REACH))) {
                    Vec3 in = heart.subtract(victim.position().add(0.0, victim.getBbHeight() * 0.4, 0.0));
                    double far = in.length();
                    if (far > REACH || far < 1.0 || !f.mob.hasLineOfSight(victim)) {
                        continue;
                    }
                    double hold = 1.0 - 0.7 * victim.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
                    double power = (0.045 + 0.055 * (1.0 - far / REACH)) * hold * (victim.isSteppingCarefully() ? 0.65 : 1.0);
                    Vec3 pull = in.normalize().scale(power);
                    victim.push(pull.x, pull.y * 0.4, pull.z);
                    victim.needsSync = true;
                }
                return true;
            }
            // zu!
            Detonation.of(f.level(), f.mob, heart, 3.0, 6.0f).knock(0.0).quiet().go();
            f.sound(SoundEvents.END_PORTAL_FRAME_FILL, 1.6f, 0.5f);
            f.sound(SoundEvents.ANVIL_LAND, 0.5f, 0.7f);
            f.particles(ParticleTypes.REVERSE_PORTAL, heart, 90, 0.6, 0.2);
            motor(f).settle(60);
            return false;
        }

        @Override
        public int cooldown(RandomSource random) {
            return 170 + random.nextInt(90);
        }
    }
}
