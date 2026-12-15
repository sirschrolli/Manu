package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Sporenbläser (Pilzhöhle, seit 3.3.5): ein watschelnder Bovist auf zwei Stummelbeinen, weiß und voller Warzen, mit einem dunklen Loch
 * oben, aus dem es stäubt. Er pufft eine <b>Sporenwolke</b>, die eine Weile liegen bleibt (wer darin steht, dem wird schwindelig und
 * übel), und wer ihm zu nahe kommt, den stößt ein <b>Sporenstoß</b> zurück und blendet ihn kurz. Stirbt er, platzt er ein letztes Mal.
 */
public class SporePuffer extends DungeonMonster {
    /** Die Farbe der Sporen. */
    public static final int SPORES = 0x9A7A4A;
    /** Wie weit die Sporenwolke reicht (Blöcke). */
    public static final float CLOUD_RADIUS = 3.0f;
    private static final List<Skill> SKILLS = List.of(
            new Skill("spore_cloud", 140, 0.0, 6.0, 14, 8, true, true, (self, level, target) -> ((SporePuffer) self).cloud(level, target)),
            new Skill("spore_burst", 70, 0.0, 3.5, 10, 6, true, true, (self, level, target) -> ((SporePuffer) self).burst(level, target)));

    public SporePuffer(EntityType<? extends SporePuffer> type, Level level) {
        super(type, level);
        this.xpReward = 8;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 18.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.2);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    /** Die Sporenwolke: um ihn herum, sie liegt ein paar Sekunden (Übelkeit, ein wenig Gift). */
    void cloud(ServerLevel level, LivingEntity target) {
        Vec3 at = this.position().add(this.toward(target).scale(0.8));
        spores(level, this, at, CLOUD_RADIUS, 100);
        this.playSound(SoundEvents.PUFFER_FISH_BLOW_OUT, 1.4f, 0.6f);
    }

    /** Eine liegende Sporenwolke an dieser Stelle (Übelkeit und ein wenig Gift für alle darin, die keine Pilze sind). */
    public static void spores(ServerLevel level, LivingEntity owner, Vec3 at, float radius, int duration) {
        AreaEffectCloud cloud = new AreaEffectCloud(level, at.x, at.y, at.z);
        cloud.setOwner(owner);
        cloud.setRadius(radius);
        cloud.setRadiusOnUse(0.0f);
        cloud.setDuration(duration);
        cloud.setWaitTime(4);
        cloud.setRadiusPerTick(-radius / (duration * 2.0f));
        cloud.setCustomParticle(new DustParticleOptions(SPORES, 1.4f));
        cloud.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0));
        cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 40, 0));
        level.addFreshEntity(cloud);
        level.sendParticles(new DustParticleOptions(SPORES, 2.0f), at.x, at.y + 0.6, at.z, 40, radius * 0.4, 0.4, radius * 0.4, 0.02);
        level.sendParticles(ParticleTypes.WHITE_ASH, at.x, at.y + 0.8, at.z, 30, radius * 0.4, 0.5, radius * 0.4, 0.02);
    }

    /** Der Sporenstoß: ein Puff ins Gesicht – zurück, kurz blind, ein wenig Schaden. */
    void burst(ServerLevel level, LivingEntity target) {
        Vec3 dir = this.toward(target);
        level.sendParticles(new DustParticleOptions(SPORES, 2.2f), this.getX() + dir.x, this.getY(0.6), this.getZ() + dir.z, 30, 0.4, 0.3, 0.4,
                0.05);
        level.sendParticles(ParticleTypes.POOF, this.getX() + dir.x, this.getY(0.6), this.getZ() + dir.z, 8, 0.2, 0.2, 0.2, 0.05);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(3.0, 1.5, 3.0),
                e -> this.foe(e) && e.distanceTo(this) <= 3.5)) {
            if (entity.hurtServer(level, this.damageSources().mobAttack(this), 3.0f)) {
                Vec3 away = entity.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
                Vec3 push = away.lengthSqr() < 1.0e-4 ? dir : away.normalize();
                entity.push(push.x * 1.1, 0.3, push.z * 1.1);
                entity.needsSync = true;
                entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0), this);
            }
        }
        this.playSound(SoundEvents.PUFFER_FISH_BLOW_OUT, 1.2f, 0.9f);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        // ein letzter Puff (kleiner)
        if (this.level() instanceof ServerLevel level) {
            spores(level, this, this.position(), 2.0f, 60);
            this.playSound(SoundEvents.PUFFER_FISH_BLOW_OUT, 1.0f, 1.2f);
        }
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        // (Pilzen schaden ihre Sporen nicht)
        return !effect.is(MobEffects.POISON) && !effect.is(MobEffects.NAUSEA) && super.canBeAffected(effect);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SPORE_PUFFER.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SPORE_PUFFER.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SPORE_PUFFER.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.SPORE_PUFFER.step().get(), 0.3f, 1.0f);
    }
}
