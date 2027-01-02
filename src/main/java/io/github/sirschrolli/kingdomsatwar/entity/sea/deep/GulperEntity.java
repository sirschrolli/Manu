package io.github.sirschrolli.kingdomsatwar.entity.sea.deep;

import io.github.sirschrolli.kingdomsatwar.entity.SpawnCrowd;
import io.github.sirschrolli.kingdomsatwar.entity.creator.CreatorGrip;
import io.github.sirschrolli.kingdomsatwar.entity.sea.SeaCreatures;
import io.github.sirschrolli.kingdomsatwar.registry.DeepFish;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Tiefenschlinger (seit 2.0, seine Wahl: „Riesiger Tiefseefisch“): neun Blöcke lang, fast nur Maul. Er steht reglos im Dunkeln, allein sein Köder glimmt.
 * Wer näher kommt, sieht gut eine Sekunde lang alle seine Lichter angehen und das Maul aufklappen – dann schießt er vor. Wen er erwischt, den hält er fest,
 * schüttelt ihn und zerrt ihn mit hinab, bis man ihn hart genug trifft.
 */
public class GulperEntity extends DeepFishEntity implements CreatorGrip.Holder {
    private enum Plan { LURK, STALK, STRIKE, HOLD, LEAVE }

    /** Ab hier (Blöcke vom Maul) lohnt sich der Sprung. */
    public static final double STRIKE_RANGE = 8.5;
    /** So lange hält er höchstens fest (Ticks), und so viel Schaden reißt einen los. */
    public static final int HOLD_TICKS = 90;
    public static final float BREAK_FREE = 16.0f;
    /** Ein gewöhnlicher Biss trifft in diesem Tick. */
    private static final int BITE_HIT = 9;

    private Plan plan = Plan.LURK;
    private int planTicks;
    private int snapWait;
    private int biteWait;
    private float torn;
    private boolean opens;
    private @Nullable Vec3 lunge;
    private int still;

    public GulperEntity(EntityType<? extends GulperEntity> type, Level level) {
        super(type, level, 9.0f, new float[][] {{2.6f, 2.2f}, {-2.2f, 1.3f}, {-3.9f, 0.8f}});
        this.xpReward = 30;
        this.still = 300 + this.random.nextInt(500);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 130.0)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 1.0)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    // =====================================================================================
    // Jagen
    // =====================================================================================

    @Override
    protected double notice() {
        return 24.0;
    }

    private void plan(Plan plan) {
        this.plan = plan;
        this.planTicks = 0;
        this.forgetWay();
    }

    @Override
    protected void think(ServerLevel level, DeepAct act) {
        this.planTicks++;
        this.snapWait--;
        this.biteWait--;
        switch (this.plan) {
            case LURK -> this.lurk(level, act);
            case STALK -> this.stalk(level, act);
            case STRIKE -> this.strike(level, act);
            case HOLD -> this.shake(level);
            case LEAVE -> this.leave(level, act);
        }
    }

    /** Er steht im Dunkeln und wartet. Findet er lange nichts, zieht er ein Stück weiter. */
    private void lurk(ServerLevel level, DeepAct act) {
        LivingEntity prey = this.prey;
        if (prey != null) {
            if (this.ready(prey)) {
                this.warn(level);
            } else if (this.planTicks > 30 && this.snapWait < 20) {
                this.plan(Plan.STALK);
            } else {
                this.keepOr(act, DeepAct.LURK);
                this.hover(this.middle(prey), 1.6f);
                this.bite(level, act, prey);
            }
            return;
        }
        if (this.planTicks < this.still) {
            this.keepOr(act, DeepAct.LURK);
            this.hover(null, 1.0f);
        } else {
            this.keepOr(act, DeepAct.NONE);
            this.roam(level, 0.085, true);
            if (this.planTicks > this.still + 320) {
                this.still = 300 + this.random.nextInt(600);
                this.plan(Plan.LURK);
            }
        }
    }

    /** Lautlos schiebt er sich heran. */
    private void stalk(ServerLevel level, DeepAct act) {
        LivingEntity prey = this.prey;
        if (prey == null || this.planTicks > 500) {
            this.plan(Plan.LURK);
            return;
        }
        if (this.ready(prey)) {
            this.warn(level);
            return;
        }
        this.bite(level, act, prey);
        if (act == DeepAct.LURK || act == DeepAct.HUNT) {
            this.act(DeepAct.NONE);
        }
        double far = this.distanceTo(prey);
        this.swimTo(level, this.middle(prey), this.getLastHurtByMob() == prey ? 0.26 : far > 14.0 ? 0.17 : 0.12, 2.6f);
    }

    /** Nah genug, im Blick und das Maul wieder bereit? */
    private boolean ready(LivingEntity prey) {
        return this.snapWait <= 0 && this.act() != DeepAct.BITE && this.mouth().distanceTo(this.middle(prey)) < STRIKE_RANGE && this.off(this.middle(prey)) < 42.0f
                && this.sees(prey);
    }

    private void warn(ServerLevel level) {
        this.plan(Plan.STRIKE);
        this.act(DeepAct.WARN);
        this.lunge = null;
        this.playSound(DeepFish.GULPER_WARN.get(), 2.4f, 0.95f + this.random.nextFloat() * 0.1f);
    }

    /** Erst die Warnung, dann der Sprung: Die Richtung steht fest, sobald er losschießt – zur Seite weg hilft. */
    private void strike(ServerLevel level, DeepAct act) {
        LivingEntity prey = this.prey;
        if (act == DeepAct.WARN) {
            this.hover(prey == null ? null : this.middle(prey), 5.0f);
            if (this.actTicks >= DeepAct.WARN.ticks - 1) {
                Vec3 to = prey == null ? this.point(8.0) : this.middle(prey).add(prey.getDeltaMovement().scale(3.0));
                Vec3 d = to.subtract(this.center());
                this.lunge = d.lengthSqr() < 1.0e-4 ? this.ahead() : d.normalize();
                this.setYRot(yawTo(this.lunge));
                this.setXRot(Mth.clamp(pitchTo(this.lunge), -72.0f, 72.0f));
                this.yBodyRot = this.getYRot();
                this.yHeadRot = this.getYRot();
                this.act(DeepAct.SNAP);
                this.playSound(DeepFish.GULPER_SNAP.get(), 2.2f, 0.95f + this.random.nextFloat() * 0.1f);
            }
            return;
        }
        if (act != DeepAct.SNAP || this.lunge == null) {
            this.after();
            return;
        }
        if (this.actTicks <= DeepAct.SNAP_HIT + 1) {
            this.setDeltaMovement(this.lunge.scale(this.actTicks < 3 ? 0.5 : 1.15));
            level.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY(0.5), this.getZ(), 6, 0.8, 0.6, 0.8, 0.05);
        } else {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.72));
        }
        if (this.actTicks >= 4 && this.actTicks <= DeepAct.SNAP_HIT + 2 && this.getFirstPassenger() == null) {
            Vec3 m = this.mouth();
            AABB jaws = new AABB(m, m).inflate(1.45);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, jaws.minmax(jaws.move(this.lunge.scale(-1.2))), e -> e != this && this.edible(e))) {
                if (this.swallow(level, victim)) {
                    break;
                }
            }
        }
    }

    private boolean swallow(ServerLevel level, LivingEntity victim) {
        this.doHurtTarget(level, victim);
        level.sendParticles(ParticleTypes.BUBBLE_POP, victim.getX(), victim.getY(0.5), victim.getZ(), 24, 0.5, 0.5, 0.5, 0.1);
        if (!victim.isAlive()) {
            return true;
        }
        victim.stopRiding();
        if (!victim.startRiding(this, true, true)) {
            return true;
        }
        this.torn = 0.0f;
        this.prey = victim;
        this.plan(Plan.HOLD);
        this.act(DeepAct.HOLD);
        this.playSound(DeepFish.GULPER_HOLD.get(), 2.0f, 0.9f + this.random.nextFloat() * 0.2f);
        if (victim instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.gulper_holds").withStyle(ChatFormatting.RED));
        }
        return true;
    }

    /** Er hat jemanden im Maul: hinab mit ihm, und immer wieder zubeißen. */
    private void shake(ServerLevel level) {
        if (!(this.getFirstPassenger() instanceof LivingEntity held) || !held.isAlive()) {
            this.after();
            return;
        }
        this.keep(DeepAct.HOLD);
        float yaw = this.getYRot() + Mth.sin(this.planTicks * 0.09f) * 24.0f;
        float pitch = this.room(level, yaw, 38.0f, 6.0) >= 6.0 ? 38.0f : this.room(level, yaw, 0.0f, 6.0) >= 6.0 ? 0.0f : -30.0f;
        this.steer(yaw, pitch, 0.15, 3.0f);
        if (this.planTicks % 18 == 9) {
            held.hurtServer(level, this.damageSources().mobAttack(this), 3.0f);
            level.sendParticles(ParticleTypes.BUBBLE, held.getX(), held.getY(0.6), held.getZ(), 10, 0.4, 0.4, 0.4, 0.05);
        }
        int most = level.getDifficulty() == Difficulty.EASY ? HOLD_TICKS * 2 / 3 : HOLD_TICKS;
        if (this.torn >= BREAK_FREE || this.planTicks >= most) {
            this.loose(held);
        }
    }

    /** Nach dem Sprung (oder wenn ihm jemand entkommt) verschwindet er erst einmal wieder im Dunkeln. */
    private void after() {
        this.snapWait = 170 + this.random.nextInt(120);
        this.plan(Plan.LEAVE);
    }

    private void leave(ServerLevel level, DeepAct act) {
        LivingEntity prey = this.prey;
        if (act == DeepAct.LURK || act == DeepAct.HUNT || act == DeepAct.HOLD) {
            this.act(DeepAct.NONE);
        }
        if (prey != null && this.planTicks < 110) {
            Vec3 away = this.center().subtract(this.middle(prey));
            away = away.lengthSqr() < 1.0e-3 ? this.ahead() : away.normalize();
            this.swimTo(level, this.center().add(away.x * 12.0, away.y * 5.0 - 3.0, away.z * 12.0), 0.24, 3.4f);
        } else if (this.planTicks < 110) {
            this.roam(level, 0.16, true);
        } else {
            this.plan(Plan.LURK);
        }
    }

    /** Wer ihm direkt vor das Maul schwimmt, den beißt er einfach. */
    private void bite(ServerLevel level, DeepAct act, LivingEntity prey) {
        double near = this.mouth().distanceTo(this.middle(prey));
        if (act == DeepAct.BITE) {
            if (this.actTicks == BITE_HIT && near < 2.9) {
                prey.hurtServer(level, this.damageSources().mobAttack(this), 7.0f);
                this.playSound(DeepFish.GULPER_SNAP.get(), 1.1f, 1.3f);
            }
        } else if (this.biteWait <= 0 && near < 2.6 && this.off(this.middle(prey)) < 50.0f) {
            this.act(DeepAct.BITE);
            this.biteWait = 40;
        }
    }

    /** Die ruhige Haltung, solange er nicht gerade beißt. */
    private void keepOr(DeepAct act, DeepAct rest) {
        if (act != DeepAct.BITE && act != DeepAct.LET_GO && act != rest) {
            this.act(rest);
        }
    }

    // =====================================================================================
    // Festhalten
    // =====================================================================================

    @Override
    public boolean holdsOn(Entity passenger) {
        return !this.opens && this.isAlive() && !this.isRemoved() && passenger.isAlive() && this.plan == Plan.HOLD;
    }

    @Override
    public void loose(LivingEntity victim) {
        this.opens = true;
        victim.stopRiding();
        this.opens = false;
        victim.setDeltaMovement(this.ahead().scale(0.5).add(0.0, 0.15, 0.0));
        victim.needsSync = true;
        if (this.isAlive()) {
            this.act(DeepAct.LET_GO);
            this.after();
        }
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    /** Wer drinsteckt, hängt mit der Mitte zwischen den Zähnen. */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction moveFunction) {
        Vec3 m = this.point(this.length * 0.30);
        moveFunction.accept(passenger, m.x, m.y - passenger.getBbHeight() * 0.55, m.z);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().isEmpty();
    }

    /** (Er selbst lenkt, nicht wer in seinem Maul steckt.) */
    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        float before = this.getHealth();
        boolean hit = super.hurtServer(level, source, damage);
        if (hit) {
            this.torn += Math.max(0.0f, before - this.getHealth());
        }
        return hit;
    }

    @Override
    public void die(DamageSource source) {
        if (this.getFirstPassenger() instanceof LivingEntity held) {
            this.loose(held);
        }
        super.die(source);
    }

    // =====================================================================================
    // Laichen und Laute
    // =====================================================================================

    /** Tief, dunkel und mit Platz für neun Blöcke Fisch; höchstens einer in der Gegend, vier in der weiten Umgebung. */
    public static boolean checkSpawnRules(EntityType<? extends Mob> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        if (EntitySpawnReason.isSpawner(reason)) {
            return true;
        }
        if (pos.getY() > level.getSeaLevel() - 18 || level.getRawBrightness(pos, 0) > 6 || random.nextInt(3) != 0) {
            return false;
        }
        for (BlockPos p : new BlockPos[] {pos.above(3), pos.below(2), pos.north(4), pos.south(4), pos.east(4), pos.west(4)}) {
            if (!SeaCreatures.isWater(level, p)) {
                return false;
            }
        }
        return SeaCreatures.openWater(level, pos) && SpawnCrowd.room(level, GulperEntity.class, pos, 48.0, 1, 4);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return DeepFish.GULPER_AMBIENT.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 420;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return DeepFish.GULPER_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return DeepFish.GULPER_DEATH.get();
    }

    @Override
    protected float getSoundVolume() {
        return 1.8f;
    }
}
