package io.github.sirschrolli.kingdomsatwar.entity.dragon.wild;

import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Das Leben eines wilden Drachen zwischen den Kämpfen (seit 2.0): Er schläft auf seinem Gold, morgens und abends kreist er über seinem Felsen, holt sich ein Schaf
 * oder ein Rind, trägt es in den Klauen heim und frisst es dort. Wer genug hat – ein Räuber, ein geschlagener Rivale –, fliegt davon.
 */
public final class WildLifeGoal extends Goal {
    /** So weit sucht er nach Vieh. */
    private static final double HUNTS = 44.0;

    private final DragonEntity dragon;
    private float orbit;
    private double radius = 40.0;
    private double height = 22.0;
    private int rest = 200;
    private int patrol = 1000;
    private boolean fed;

    public WildLifeGoal(DragonEntity dragon) {
        this.dragon = dragon;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
    }

    /** (Die Ziele stehen schon fest, bevor der Drache fertig ist: darum erst hier fragen.) */
    private WildDragon wild() {
        return this.dragon.wild();
    }

    @Override
    public boolean canUse() {
        return (this.dragon.isWild() || this.wild().mood() == WildDragon.Mood.LEAVE && this.dragon.isFeral()) && !this.dragon.isAsleep() && this.dragon.getTarget() == null && !this.dragon.onWarOrder() && !this.dragon.isInSittingPose();
    }

    @Override
    public void stop() {
        this.dragon.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (!(this.dragon.level() instanceof ServerLevel level)) {
            return;
        }
        BlockPos nest = this.wild().nest();
        if (nest == null && this.wild().mood() != WildDragon.Mood.LEAVE && this.wild().mood() != WildDragon.Mood.HUNT) {
            this.wild().flee();
            return;
        }
        switch (this.wild().mood()) {
            case NEST -> this.rest(level, nest);
            case PATROL -> this.patrol(level, nest);
            case HUNT -> this.hunt(level);
            case HOME -> this.home(level, nest);
            case LEAVE -> this.leave(level);
        }
    }

    private void flyTo(double x, double y, double z, double speed) {
        if (!this.dragon.isFlying()) {
            this.dragon.takeOff();
        }
        this.dragon.getMoveControl().setWantedPosition(x, Math.max(y, this.dragon.groundAt(x, z) + 2.5), z, speed);
    }

    // =====================================================================================
    // Daheim
    // =====================================================================================

    private void rest(ServerLevel level, BlockPos nest) {
        if (WildDragon.horizontal(this.dragon.position(), nest) > 4.5 || Math.abs(this.dragon.getY() - nest.getY()) > 5.0) {
            this.wild().mood(WildDragon.Mood.HOME);
            return;
        }
        float body = Mth.approachDegrees(this.dragon.getYRot(), this.wild().faces(), 4.0f);
        this.dragon.setYRot(body);
        this.dragon.yBodyRot = body;
        if (this.wild().moodTicks < this.rest) {
            return;
        }
        this.rest = 160 + this.dragon.getRandom().nextInt(200);
        long time = Math.floorMod(level.getOverworldClockTime(), 24000L);
        boolean lively = (time < 4200L || time > 9200L && time < 12600L) && !level.isRaining();
        if (lively && !this.fed && this.dragon.getRandom().nextInt(WildDragon.lazy(this.dragon) ? 4 : 2) == 0) {
            this.orbit = this.dragon.getRandom().nextFloat() * Mth.TWO_PI;
            this.radius = 30.0 + this.dragon.getRandom().nextInt(16);
            this.height = 18.0 + this.dragon.getRandom().nextInt(10);
            this.patrol = 800 + this.dragon.getRandom().nextInt(700);
            this.wild().mood(WildDragon.Mood.PATROL);
            this.dragon.roar();
            if (this.dragon.getRandom().nextInt(5) == 0 && this.dragon.getHealth() > this.dragon.getMaxHealth() * 0.8f) {
                WildDragon.challenge(level, this.dragon);
            }
            return;
        }
        this.wild().moodTicks = 0;
        Player near = level.getNearestPlayer(this.dragon, 24.0);
        if (near == null || !WildDragon.fair(near)) {
            this.fed = false;
            this.wild().lieDown();
        }
    }

    // =====================================================================================
    // Über dem Felsen
    // =====================================================================================

    private void patrol(ServerLevel level, BlockPos nest) {
        this.orbit += 0.021f;
        double r = this.radius + 8.0 * Mth.sin(this.orbit * 0.37f);
        this.flyTo(nest.getX() + 0.5 + Mth.cos(this.orbit) * r, nest.getY() + this.height + 4.0 * Mth.sin(this.orbit * 1.7f),
                nest.getZ() + 0.5 + Mth.sin(this.orbit) * r, 1.0);
        if (this.wild().moodTicks % 100 == 60 && this.dragon.getRandom().nextInt(3) == 0) {
            LivingEntity prey = livestock(level, this.dragon, this.dragon.position(), HUNTS);
            if (prey != null) {
                this.wild().prey(prey);
                this.wild().mood(WildDragon.Mood.HUNT);
                this.dragon.roar();
                return;
            }
        }
        if (this.wild().moodTicks > this.patrol) {
            this.wild().mood(WildDragon.Mood.HOME);
        }
    }

    /** Ein Tier, das er sich holen kann: kein zahmes, keins mit Namen, keins unter einem Dach. */
    public static @Nullable LivingEntity livestock(ServerLevel level, DragonEntity dragon, Vec3 around, double radius) {
        return level.getEntitiesOfClass(Animal.class, new net.minecraft.world.phys.AABB(around, around).inflate(radius, 48.0, radius),
                        a -> a.isAlive() && !a.isBaby() && !(a instanceof TamableAnimal) && a.getCustomName() == null && !a.isLeashed() && !a.isPassenger() && !a.isVehicle()
                                && a.getBbWidth() > 0.6f && a.getBbWidth() < 1.6f && a.getBbHeight() < 2.2f && level.canSeeSky(a.blockPosition()))
                .stream().min(Comparator.comparingDouble(a -> a.distanceToSqr(dragon))).orElse(null);
    }

    private void hunt(ServerLevel level) {
        LivingEntity prey = this.wild().prey();
        if (prey == null || !prey.isAlive() || prey.level() != level || this.wild().moodTicks > 360) {
            this.wild().prey(null);
            this.wild().mood(WildDragon.Mood.HOME);
            return;
        }
        this.dragon.getLookControl().setLookAt(prey, 30.0f, 40.0f);
        this.flyTo(prey.getX(), prey.getY() + 0.6, prey.getZ(), 1.35);
        double reach = 2.4 * this.dragon.size() + 1.0;
        if (this.dragon.position().distanceToSqr(prey.position()) < reach * reach) {
            this.wild().grip(level, prey, false);
            prey.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 0.7f);
            this.wild().prey(null);
            this.wild().mood(WildDragon.Mood.HOME);                                          // (wer kein Nest in der Nähe hat, fliegt davon)
        }
    }

    // =====================================================================================
    // Heim
    // =====================================================================================

    private void home(ServerLevel level, BlockPos nest) {
        double far = WildDragon.horizontal(this.dragon.position(), nest);
        if (this.dragon.isFlying()) {
            if (far > 3.0) {
                this.flyTo(nest.getX() + 0.5, nest.getY() + Mth.clamp(far * 0.45, 2.5, 16.0), nest.getZ() + 0.5, 1.1);
            } else {
                this.dragon.getMoveControl().setWantedPosition(nest.getX() + 0.5, nest.getY(), nest.getZ() + 0.5, 0.7);
                if (this.dragon.onGround() || this.dragon.getY() < nest.getY() + 0.6) {
                    this.dragon.setFlying(false);
                }
            }
            return;
        }
        if (far > 26.0 || far > 2.2 && this.wild().moodTicks > 260) {
            this.wild().moodTicks = 0;
            this.dragon.takeOff();
        } else if (far > 1.6) {
            if (this.wild().moodTicks % 10 == 0) {
                this.dragon.getNavigation().moveTo(nest.getX() + 0.5, nest.getY(), nest.getZ() + 0.5, 0.9);
            }
        } else {
            this.dragon.getNavigation().stop();
            this.feast(level);
            this.wild().mood(WildDragon.Mood.NEST);
        }
    }

    /** Daheim frisst er, was er in den Klauen hat. */
    private void feast(ServerLevel level) {
        Entity held = this.wild().release();
        if (held instanceof Animal prey && prey.isAlive()) {
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, prey.getX(), prey.getY(0.6), prey.getZ(), 10, 0.3, 0.3, 0.3, 0.1);
            this.dragon.doHurtTarget(level, prey);
            prey.hurtServer(level, this.dragon.damageSources().mobAttack(this.dragon), 1000.0f);
            this.dragon.playSound(SoundEvents.GENERIC_EAT.value(), 2.0f, 0.5f);
            this.dragon.heal(this.dragon.getMaxHealth() * 0.1f);
            this.fed = true;
        }
    }

    // =====================================================================================
    // Davon
    // =====================================================================================

    private void leave(ServerLevel level) {
        Vec3 to = this.wild().away();
        if (to == null) {
            to = this.dragon.position().add(Vec3.directionFromRotation(0.0f, this.dragon.getYRot()).scale(200.0));
        }
        this.flyTo(to.x, Math.max(to.y, this.dragon.groundAt(this.dragon.getX(), this.dragon.getZ()) + 26.0), to.z, 1.35);
        boolean seen = level.getNearestPlayer(this.dragon, 84.0) != null;
        if (this.wild().moodTicks > 420 || this.wild().moodTicks > 100 && !seen) {
            this.wild().vanish(level);
        }
    }
}
