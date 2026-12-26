package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Zahnradroller (Uhrwerk, seit 3.3.6): eine Kugel aus ineinandergreifenden Zahnrädern, so groß wie ein Fass, mit einem glühenden Auge in
 * der Mitte. Er rollt auf seinen Kränzen heran; aus der Ferne dreht er sich auf der Stelle schneller und schneller und <b>rollt an</b> –
 * geradeaus, bis er etwas trifft oder gegen eine Wand prallt –, und wer ihm zu nahe kommt, den trifft ein <b>Funkenschlag</b> aus
 * seinen Kränzen, der kurz lähmt.
 */
public class GearRoller extends DungeonMonster {
    /** Wie weit der Funkenschlag reicht (Blöcke). */
    public static final double SPARK_RADIUS = 3.0;
    /** So lange rollt er an (Ticks). */
    public static final int ROLL_TICKS = 22;
    private static final List<Skill> SKILLS = List.of(
            new Skill("roll_charge", 110, 3.5, 12.0, 16, ROLL_TICKS, true, true, (self, level, target) -> ((GearRoller) self).roll(target)),
            new Skill("spark_burst", 100, 0.0, 3.0, 12, 8, false, true, (self, level, target) -> ((GearRoller) self).sparks(level)));
    private final IntSet struck = new IntOpenHashSet();
    private Vec3 rollDir = Vec3.ZERO;

    public GearRoller(EntityType<? extends GearRoller> type, Level level) {
        super(type, level);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 22.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    /** Rollt er gerade an (für die Tests)? */
    public boolean rolling() {
        return this.flag();
    }

    @Override
    protected void onSkillStart(int index, LivingEntity target) {
        if (index == 0) {
            // er dreht sich auf der Stelle schneller und schneller
            this.playSound(ModSounds.HOUR_WARDEN_GEARS.get(), 1.0f, 1.6f);
        }
    }

    /** Das Anrollen: geradeaus auf das Ziel zu. */
    void roll(LivingEntity target) {
        this.rollDir = this.toward(target);
        this.struck.clear();
        this.setFlag(true);
        this.playSound(SoundEvents.PISTON_EXTEND, 1.2f, 0.7f);
    }

    @Override
    protected void channel(int index, ServerLevel level, LivingEntity target, int tick) {
        if (index != 0 || !this.rolling()) {
            return;
        }
        if (tick >= ROLL_TICKS - 1 || this.horizontalCollision && tick > 2) {
            this.stopRolling(level, this.horizontalCollision);
            return;
        }
        Vec3 v = this.getDeltaMovement();
        this.setDeltaMovement(this.rollDir.x * 0.62, v.y, this.rollDir.z * 0.62);
        this.needsSync = true;
        if (tick % 2 == 0) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 0.1, this.getZ(), 4, 0.3, 0.05, 0.3, 0.1);
        }
        if (tick % 5 == 0) {
            this.playSound(ModSounds.GEAR_ROLLER.step().get(), 0.8f, 1.2f);
        }
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.4),
                e -> this.foe(e) && !this.struck.contains(e.getId()))) {
            this.struck.add(entity.getId());
            if (entity.hurtServer(level, this.damageSources().mobAttack(this), 6.0f)) {
                entity.push(this.rollDir.x * 1.0, 0.35, this.rollDir.z * 1.0);
                entity.needsSync = true;
                level.broadcastEntityEvent(this, EVENT_ATTACK);
                this.playSound(ModSounds.HOUR_WARDEN_GEAR_HIT.get(), 1.0f, 1.3f);
            }
        }
    }

    /** Er hält an (gegen eine Wand geprallt: ein Funkenregen, und er ist kurz benommen). */
    private void stopRolling(ServerLevel level, boolean crashed) {
        this.setFlag(false);
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.2, 1.0, 0.2));
        if (crashed) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX() + this.rollDir.x * 0.5, this.getY(0.5), this.getZ() + this.rollDir.z * 0.5,
                    16, 0.3, 0.3, 0.3, 0.2);
            this.playSound(SoundEvents.ANVIL_LAND, 0.7f, 1.5f);
            this.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 3));
        }
    }

    /** Der Funkenschlag: Funken springen aus seinen Kränzen auf alle ringsum – Schaden und kurz gelähmt. */
    void sparks(ServerLevel level) {
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(0.5), this.getZ(), 40, SPARK_RADIUS * 0.4, 0.4,
                SPARK_RADIUS * 0.4, 0.3);
        level.sendParticles(ParticleTypes.WAX_OFF, this.getX(), this.getY(0.5), this.getZ(), 12, SPARK_RADIUS * 0.3, 0.3, SPARK_RADIUS * 0.3, 0.5);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(SPARK_RADIUS, 1.0, SPARK_RADIUS),
                e -> this.foe(e) && e.distanceTo(this) <= SPARK_RADIUS + 0.4)) {
            if (entity.hurtServer(level, this.damageSources().lightningBolt(), 4.0f)) {
                entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 2), this);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, entity.getX(), entity.getY(0.5), entity.getZ(), 10, 0.3, 0.5, 0.3, 0.1);
            }
        }
        this.playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.6f, 1.8f);
        this.playSound(SoundEvents.COPPER_BULB_TURN_ON, 1.2f, 0.8f);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.rolling() && !this.busy()) {
            this.setFlag(false);
        }
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        // (ein Uhrwerk kennt kein Gift)
        return !effect.is(MobEffects.POISON) && super.canBeAffected(effect);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.GEAR_ROLLER.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.GEAR_ROLLER.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.GEAR_ROLLER.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected float getSoundVolume() {
        return 0.7f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.GEAR_ROLLER.step().get(), 0.4f, 1.0f);
    }
}
