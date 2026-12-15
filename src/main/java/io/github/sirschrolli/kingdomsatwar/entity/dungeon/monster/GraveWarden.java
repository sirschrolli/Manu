package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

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
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Grabwächter (Gruft): ein untoter Ritter in rostiger Rüstung, mit einem Grabstein als Schild und einem Streitkolben. Langsam und zäh;
 * Pfeile und andere Geschosse prallen von vorn an seinem Grabstein ab. Schildstoß: er rammt seinen Grabstein vor – wer davor steht,
 * fliegt zurück und taumelt. Grabesruf: er stampft auf, und rings um ihn greifen Knochenhände aus dem Boden und halten fest.
 */
public class GraveWarden extends DungeonMonster {
    /** Bis zu diesem Winkel zur Blickrichtung fängt der Grabstein Geschosse ab. */
    public static final double SHIELD_ANGLE = 70.0;
    public static final double CALL_RADIUS = 4.0;
    private static final List<Skill> SKILLS = List.of(
            new Skill("shield_bash", 100, 0.0, 3.2, 10, 10, false, true, (self, level, target) -> ((GraveWarden) self).bash(level, target)),
            new Skill("grave_call", 260, 0.0, 6.0, 18, 14, false, true, (self, level, target) -> ((GraveWarden) self).call(level)));

    public GraveWarden(EntityType<? extends GraveWarden> type, Level level) {
        super(type, level);
        this.xpReward = 14;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.21)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.ATTACK_KNOCKBACK, 0.5)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    @Override
    protected double chaseSpeed() {
        return 1.1;
    }

    /** Schildstoß: Wucht, Rückstoß, ein paar Sekunden Taumeln. */
    void bash(ServerLevel level, LivingEntity target) {
        Vec3 dir = this.toward(target);
        if (this.distanceTo(target) <= 3.4 && this.inFront(target.position(), 80.0)
                && target.hurtServer(level, this.damageSources().mobAttack(this), 4.0f)) {
            target.push(dir.x * 1.4, 0.4, dir.z * 1.4);
            target.needsSync = true;
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1), this);
            target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 60, 0), this);
        }
        Vec3 at = this.position().add(dir.scale(1.2)).add(0.0, 1.2, 0.0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), at.x, at.y, at.z, 16, 0.3, 0.4, 0.3, 0.1);
        this.playSound(SoundEvents.SHIELD_BLOCK.value(), 1.4f, 0.6f);
        this.playSound(SoundEvents.STONE_BREAK, 1.2f, 0.6f);
    }

    /** Grabesruf: Knochenhände halten fest, wer ringsum am Boden steht. */
    void call(ServerLevel level) {
        BlockParticleOption bone = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());
        for (int k = 0; k < 24; k++) {
            double angle = k * Math.PI / 12.0;
            double r = 1.2 + (k % 3) * 1.0;
            level.sendParticles(bone, this.getX() + Math.cos(angle) * r, this.getY() + 0.1, this.getZ() + Math.sin(angle) * r, 3, 0.15, 0.05, 0.15, 0.1);
        }
        level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 0.3, this.getZ(), 20, CALL_RADIUS * 0.5, 0.2, CALL_RADIUS * 0.5, 0.02);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(CALL_RADIUS, 1.5, CALL_RADIUS),
                e -> this.foe(e) && e.onGround() && e.distanceTo(this) <= CALL_RADIUS + 0.5)) {
            entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 34, 6), this);
            entity.setDeltaMovement(entity.getDeltaMovement().multiply(0.0, 1.0, 0.0));
            entity.needsSync = true;
            level.sendParticles(bone, entity.getX(), entity.getY() + 0.2, entity.getZ(), 24, 0.3, 0.15, 0.3, 0.1);
        }
        this.playSound(ModSounds.GRAVE_WARDEN.ambient().get(), 1.6f, 0.85f);
        this.playSound(SoundEvents.BONE_BLOCK_BREAK, 1.4f, 0.6f);
        this.playSound(SoundEvents.ANVIL_LAND, 0.6f, 0.5f);
    }

    /** Geschosse von vorn prallen am Grabstein ab. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof Projectile projectile && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)
                && this.inFront(projectile.position().subtract(projectile.getDeltaMovement().scale(3.0)), SHIELD_ANGLE)) {
            this.playSound(SoundEvents.SHIELD_BLOCK.value(), 1.0f, 0.7f + this.random.nextFloat() * 0.2f);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), projectile.getX(), projectile.getY(),
                    projectile.getZ(), 8, 0.1, 0.1, 0.1, 0.05);
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.GRAVE_WARDEN.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.GRAVE_WARDEN.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.GRAVE_WARDEN.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.GRAVE_WARDEN.step().get(), 0.6f, 1.0f);
    }
}
