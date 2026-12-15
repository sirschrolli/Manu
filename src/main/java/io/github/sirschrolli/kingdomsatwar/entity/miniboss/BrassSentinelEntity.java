package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ClockTower;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Der Messingwächter (seit 3.3.6): der Wächter des Uhrwerks – ein Automat aus Messing, breit wie ein Schrank, auf zwei stämmigen
 * Kolbenbeinen; in seiner Brust tickt hinter Glas ein Zifferblatt, auf den Schultern sitzen zwei Schlote, aus denen Dampf steigt, und
 * seine Arme enden in schweren Hämmern aus Bronze. Er bewacht eine Ebene des Uhrwerks. Seine Künste:
 * <ul>
 *     <li><b>Dampfstoß</b> – aus allen Ventilen bricht kochender Dampf: Schaden und Rückstoß ringsum;</li>
 *     <li><b>Sägespur</b> – in einer Linie brechen Zahnräder wie Sägeblätter aus dem Boden;</li>
 *     <li><b>Dampfschlote</b> – unter seinem Ziel und ringsum schießen Säulen aus Dampf empor;</li>
 *     <li><b>Zahnradroller</b> – aus seinem Rücken rollen Zahnradroller;</li>
 *     <li><b>Magnetsog</b> (nur in Rage) – sein Zifferblatt glüht blau, ein Sog zieht alle zu ihm, dann ein Schlag, der lähmt.</li>
 * </ul>
 */
public class BrassSentinelEntity extends ClockworkBossEntity {
    public static final float MAX_HEALTH = 210.0f;
    public static final float SCALE = 1.4f;
    public static final int BRASS = 0xC8A050;
    public static final int STEAM = 0xE8E4DC;
    public static final int SPARK = 0x8AD8FF;

    public BrassSentinelEntity(EntityType<? extends BrassSentinelEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW);
    }

    @Override
    protected void arts(MiniBossCore core) {
        RealmArts.Look steam = new RealmArts.Look(STEAM, ParticleTypes.CLOUD, SoundEvents.LAVA_EXTINGUISH, SoundEvents.PISTON_EXTEND, 0.6f);
        RealmArts.Look gears = new RealmArts.Look(BRASS, new BlockParticleOption(ParticleTypes.BLOCK, ClockTower.CLOCKWORK.get().defaultBlockState()),
                ModSounds.HOUR_WARDEN_GEARS.get(), ModSounds.HOUR_WARDEN_GEAR_HIT.get(), 0.8f);
        RealmArts.Look spark = new RealmArts.Look(SPARK, ParticleTypes.ELECTRIC_SPARK, SoundEvents.BEACON_POWER_SELECT, SoundEvents.LIGHTNING_BOLT_IMPACT,
                1.2f);
        core.special(new RealmArts.Nova("steam_burst", this, steam, 5.0, 20, 8.0f, 1.0, 4, 130, 40, false,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 40, 0)))
                .special(new RealmArts.Rift("saw_rift", this, gears, SpellFxEntity.Kind.COG, BRASS, 1.0f, 7, 7.0f, 4, 140, 40, false,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 40, 1)))
                .special(new RealmArts.Barrage("steam_vents", this, steam, SpellFxEntity.Kind.PILLAR, 4, 4.0, 1.6, 22, 7.0f, 4, 120, 40, false,
                        RealmArts.OnHit.effect(MobEffects.WEAKNESS, 60, 0)))
                .special(new RealmArts.Summon("rollers", this, gears, ModEntities.GEAR_ROLLER::get, 2, 4, 24, 3, 300, 80, false, minion -> {}))
                .special(new RealmArts.Vortex("magnet_pull", this, spark, 8.5, 20, 0.17, 8.0f, 4, 170, 40, true,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 60, 2)));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ARMOR_TOUGHNESS, 3.0)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.SCALE, SCALE);
    }

    @Override
    protected double steamHeight() {
        return 0.95;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            // die Hämmer: in Rage lähmt der Schlag dazu
            this.playSound(SoundEvents.ANVIL_LAND, 0.6f, 0.8f);
            if (this.isEnraged()) {
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), this);
            }
        }
        return hit;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.BRASS_SENTINEL.ambient().get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.BRASS_SENTINEL.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.BRASS_SENTINEL.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.06f;
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(ModSounds.BRASS_SENTINEL.step().get(), 0.9f, 1.0f);
        if (this.random.nextInt(3) == 0) {
            this.playSound(SoundEvents.PISTON_CONTRACT, 0.3f, 1.4f);
        }
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(SoundEvents.ANVIL_LAND, 1.6f, 0.5f);
        this.core.sound(SoundEvents.LAVA_EXTINGUISH, 2.0f, 0.5f);
        this.core.sound(ModSounds.BRASS_SENTINEL.ambient().get(), 2.2f, 0.9f);
        level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY(0.9), this.getZ(), 60, 1.0, 0.6, 1.0, 0.08);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(0.5), this.getZ(), 30, 0.8, 0.8, 0.8, 0.2);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(SoundEvents.BEACON_ACTIVATE, 2.0f, 0.6f);
        this.core.sound(SoundEvents.LAVA_EXTINGUISH, 2.4f, 0.4f);
        this.core.sound(ModSounds.BRASS_SENTINEL.hurt().get(), 2.2f, 0.8f);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(0.6), this.getZ(), 80, 1.4, 1.2, 1.4, 0.3);
        level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY(0.9), this.getZ(), 80, 1.4, 0.8, 1.4, 0.1);
        this.speed(0.28);
    }

    @Override
    public void onSleep(ServerLevel level) {
        this.speed(0.24);
    }
}
