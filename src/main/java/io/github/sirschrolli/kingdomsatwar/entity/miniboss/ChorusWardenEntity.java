package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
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
 * Der Gartenhüter (seit 2.0): ein Leerwandler, der den Chorusgarten pflegt – violett schimmernd, mit Chorusblüten in den
 * Rissen seines Leibs. Er schläft am Brunnen unter dem Pavillon; wer seine Beete betritt, weckt ihn. Seine Künste:
 * <ul>
 *     <li><b>Phasenschritt</b> – er vergeht und steht im Rücken seines Ziels, dann ein Hieb, der schweben lässt;</li>
 *     <li><b>Chorushecke</b> – ein Riss läuft auf das Ziel zu, aus dem violette Kristalle brechen;</li>
 *     <li><b>Blütenregen</b> – Chorusblüten platzen rings um das Ziel;</li>
 *     <li><b>Gartengeziefer</b> (nur in Rage) – Leermilben kriechen aus den Beeten.</li>
 * </ul>
 */
public class ChorusWardenEntity extends RealmBossEntity {
    public static final float MAX_HEALTH = 180.0f;
    public static final float SCALE = 1.2f;
    public static final int CHORUS = 0xC77DFF;
    private static final RealmArts.Look BLOOM = new RealmArts.Look(0xE07AFF, ParticleTypes.PORTAL, SoundEvents.CHORUS_FLOWER_GROW,
            SoundEvents.CHORUS_FRUIT_TELEPORT, 0.7f);

    public ChorusWardenEntity(EntityType<? extends ChorusWardenEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE);
    }

    @Override
    protected void arts(MiniBossCore core) {
        // vor dem Sprung seit 4.0.9 sein eigener Schrei (bis dahin das Starren der Endermen); erst hier, wenn die Klänge sicher
        // angemeldet sind
        RealmArts.Look phase = new RealmArts.Look(CHORUS, ParticleTypes.REVERSE_PORTAL, ModSounds.CHORUS_WARDEN_SCREAM.get(),
                SoundEvents.ENDERMAN_TELEPORT, 0.9f);
        core.special(new RealmArts.Blink("phase", this, phase, 10.0f, 5, 90, 40, false, RealmArts.OnHit.effect(MobEffects.LEVITATION, 30, 1)))
                .special(new RealmArts.Rift("hedge", this, BLOOM, SpellFxEntity.Kind.CRYSTAL, CHORUS, 0.9f, 7, 8.0f, 4, 130, 40, false,
                        RealmArts.OnHit.effect(MobEffects.LEVITATION, 25, 0)))
                .special(new RealmArts.Barrage("blossoms", this, BLOOM, SpellFxEntity.Kind.PILLAR, 4, 4.0, 1.8, 22, 7.0f, 4, 120, 40, false,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 50, 1)))
                .special(new RealmArts.Summon("vermin", this, BLOOM, ModEntities.ENDERMITE::get, 2, 4, 24, 3, 300, 80, true, minion -> {}));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 9.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.SCALE, SCALE);
    }

    /** Gereizt (wach und kämpfend): der Kiefer klafft wie beim Enderman. */
    public boolean isCreepy() {
        return this.isAwake() && this.getTarget() != null;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            int n = this.isAwake() ? (this.isEnraged() ? 3 : 2) : 1;
            for (int i = 0; i < n; i++) {
                if (this.random.nextInt(3) == 0) {
                    this.level().addParticle(ParticleTypes.PORTAL, this.getRandomX(0.6), this.getRandomY() - 0.25, this.getRandomZ(0.6),
                            (this.random.nextDouble() - 0.5) * 2.0, -this.random.nextDouble(), (this.random.nextDouble() - 0.5) * 2.0);
                }
            }
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && this.isEnraged() && target instanceof LivingEntity living) {
            living.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.LEVITATION, 20, 1), this);
        }
        return hit;
    }

    /** Seine eigene Stimme (seit 4.0.3): ein schwankendes Raunen, knackender Chorus, ein Schrei, wenn er erwacht. */
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.CHORUS_WARDEN.ambient().get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.CHORUS_WARDEN.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.CHORUS_WARDEN.death().get();
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(ModSounds.CHORUS_WARDEN.step().get(), 0.5f, 1.0f);
    }

    @Override
    public float getVoicePitch() {
        return 0.97f + this.random.nextFloat() * 0.06f;
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(ModSounds.CHORUS_WARDEN_SCREAM.get(), 2.4f, 1.0f);
        this.core.sound(SoundEvents.CHORUS_FLOWER_GROW, 2.0f, 0.5f);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY(0.5), this.getZ(), 60, 0.8, 1.2, 0.8, 0.08);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.CHORUS_WARDEN_SCREAM.get(), 2.4f, 0.8f);
        level.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY(0.5), this.getZ(), 120, 1.0, 1.4, 1.0, 0.6);
        this.speed(0.36);
    }

    @Override
    public void onSleep(ServerLevel level) {
        this.speed(0.32);
    }
}
