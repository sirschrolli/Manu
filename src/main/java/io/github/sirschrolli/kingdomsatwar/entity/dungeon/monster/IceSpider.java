package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.WebShot;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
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
 * Eisspinne (Eis): eine große Spinne, gepanzert mit Platten und Zacken aus klarem Eis; seit 2.0 lauert sie auch unter der Decke der Eishöhlen. Aus der Ferne schießt sie
 * ein Frostnetz: Wen es trifft, den hält eisige Seide fest, bis er sich losstrampelt, und am Boden bleibt ein klebriger Fleck. Ihr Biss ist eisig und macht langsam.
 */
public class IceSpider extends DungeonSpider {
    /** So lange (Ticks) hält ihr Frostnetz, wenn man nicht strampelt. */
    private static final int HOLDS = 70;
    private static final List<Skill> SKILLS = List.of(
            new Skill("frost_web", 100, 3.0, 12.0, 12, 6, true, true, (self, level, target) -> ((IceSpider) self).web(level, target)));

    public IceSpider(EntityType<? extends IceSpider> type, Level level) {
        super(type, level);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.ARMOR, 3.0)
                .add(Attributes.FOLLOW_RANGE, 28.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    @Override
    protected double chaseSpeed() {
        return 1.1;
    }

    @Override
    public float climbs() {
        return 0.55f;
    }

    @Override
    public float threads() {
        return 0.35f;
    }

    /** Frostnetz: ein Netz, das festhält. */
    void web(ServerLevel level, LivingEntity target) {
        Vec3 from = this.spinnerets(target);
        WebShot.lob(level, this, WebShot.Kind.FROST, from, target.position().add(0.0, target.getBbHeight() * 0.45, 0.0), 0.8, 2.0f, HOLDS);
        level.sendParticles(ParticleTypes.SNOWFLAKE, from.x, from.y, from.z, 8, 0.2, 0.2, 0.2, 0.05);
        this.playSound(ModSounds.ICE_SPIDER.ambient().get(), 1.2f, 0.9f);
        this.playSound(SoundEvents.POWDER_SNOW_PLACE, 1.0f, 1.2f);
    }

    @Override
    protected void onMeleeHit(ServerLevel level, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0), this);
        target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze() + 40, target.getTicksFrozen() + 50));
        level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(0.6), target.getZ(), 8, 0.25, 0.25, 0.25, 0.02);
    }

    @Override
    public boolean canFreeze() {
        return false;
    }


    /** Ihre eigene Stimme (seit 4.0.3): Zischen und Kieferklappern zwischen knackendem Eis. */
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.ICE_SPIDER.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.ICE_SPIDER.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.ICE_SPIDER.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.ICE_SPIDER.step().get(), 0.4f, 1.0f);
    }
}
