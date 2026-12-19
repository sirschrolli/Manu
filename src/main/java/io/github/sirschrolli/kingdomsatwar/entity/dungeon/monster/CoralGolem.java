package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.entity.monster.MonsterShot;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Korallengolem (Versunken): ein gebeugter Riese aus Korallenstein mit einem Riff auf dem Buckel – langsam, schwer, atmet unter Wasser.
 * Aus der Ferne lässt er Korallensplitter aus seinem Riff brechen und schleudert sie im Fächer; wer ihm zu nahe kommt, den wirft seine
 * Flutwelle zurück.
 */
public class CoralGolem extends DungeonMonster {
    public static final double WAVE_RADIUS = 3.5;
    private static final List<Skill> SKILLS = List.of(
            new Skill("coral_burst", 70, 4.0, 14.0, 14, 8, true, true, (self, level, target) -> ((CoralGolem) self).burst(level, target)),
            new Skill("tide_slam", 140, 0.0, 4.0, 18, 14, false, true, (self, level, target) -> ((CoralGolem) self).slam(level)));

    public CoralGolem(EntityType<? extends CoralGolem> type, Level level) {
        super(type, level);
        this.xpReward = 18;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 55.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.ATTACK_KNOCKBACK, 0.8)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    @Override
    protected double chaseSpeed() {
        return 1.15;
    }

    /** Korallenhagel: drei Splitter im Fächer. */
    void burst(ServerLevel level, LivingEntity target) {
        Vec3 from = this.position().add(0.0, this.getBbHeight() * 0.95, 0.0);
        Vec3 to = target.getEyePosition().subtract(0.0, 0.4, 0.0);
        int ticks = (int) Math.max(10, this.distanceTo(target) * 1.4);
        Vec3 v = MonsterShot.lob(from, to, ticks, 0.03);
        for (int k = -1; k <= 1; k++) {
            MonsterShot.shoot(level, this, MonsterShot.Kind.CORAL, from, v.yRot((float) Math.toRadians(k * 10.0)), 4.0f);
        }
        BlockParticleOption coral = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BRAIN_CORAL_BLOCK.defaultBlockState());
        level.sendParticles(coral, from.x, from.y, from.z, 14, 0.5, 0.3, 0.5, 0.1);
        this.playSound(SoundEvents.CORAL_BLOCK_BREAK, 1.5f, 0.6f);
    }

    /** Flutwelle: ein Schlag auf den Boden, eine Welle läuft ringsum und wirft zurück. */
    void slam(ServerLevel level) {
        for (int k = 0; k < 36; k++) {
            double angle = k * Math.PI / 18.0;
            for (double r = 1.2; r <= WAVE_RADIUS; r += 1.15) {
                double x = this.getX() + Math.cos(angle) * r;
                double z = this.getZ() + Math.sin(angle) * r;
                level.sendParticles(ParticleTypes.SPLASH, x, this.getY() + 0.2, z, 3, 0.1, 0.1, 0.1, 0.1);
                if (k % 3 == 0) {
                    level.sendParticles(ParticleTypes.BUBBLE_POP, x, this.getY() + 0.3, z, 1, 0.05, 0.05, 0.05, 0.02);
                }
            }
        }
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(WAVE_RADIUS, 1.5, WAVE_RADIUS),
                e -> this.foe(e) && e.distanceTo(this) <= WAVE_RADIUS + 0.5)) {
            if (entity.hurtServer(level, this.damageSources().mobAttack(this), 6.0f)) {
                Vec3 away = entity.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
                Vec3 dir = away.lengthSqr() < 1.0e-4 ? Vec3.ZERO : away.normalize();
                entity.push(dir.x * 1.2, 0.35, dir.z * 1.2);
                entity.needsSync = true;
                entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0), this);
            }
        }
        this.playSound(SoundEvents.GENERIC_SPLASH, 2.0f, 0.5f);
        this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.7f);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.random.nextInt(4) == 0) {
            // aus dem Riff steigen Bläschen (oder es tropft)
            this.level().addParticle(this.isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.DRIPPING_WATER, this.getRandomX(0.7),
                    this.getY() + 1.6 + this.random.nextDouble() * 0.6, this.getRandomZ(0.7), 0.0, 0.0, 0.0);
        }
    }

    /** Seine eigene Stimme (seit 4.0.3): ein tiefes Brummen aus dem Riff, mahlender Korallenstein, Blasen. */
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.CORAL_GOLEM.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.CORAL_GOLEM.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.CORAL_GOLEM.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.CORAL_GOLEM.step().get(), 0.8f, 1.0f);
    }
}
