package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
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
 * Der Uhrmacher (seit 3.3.6): der Endgegner des Uhrwerks – ein hagerer Meister in einem langen, dunklen Kittel mit einer Lederschürze,
 * eine Lupe vor dem einen Auge, die golden glüht; aus seinem Rücken greifen zwei weitere Arme aus Messing mit feinen Zangen, und vor
 * seiner Brust hängt eine große Taschenuhr, deren Zeiger rückwärts laufen. Seine Künste:
 * <ul>
 *     <li><b>Zeitsprung</b> – er ist fort und steht im Rücken seines Ziels, dann ein Stich mit der Zange;</li>
 *     <li><b>Zeitstillstand</b> – ein Kreis unter dem Ziel: wer nicht hinaustritt, bleibt in einer goldenen Blase in der Zeit stehen;</li>
 *     <li><b>Zahnradregen</b> – Zahnräder stürzen herab und bleiben im Boden stecken;</li>
 *     <li><b>Aufziehsoldaten</b> – er zieht Aufziehsoldaten auf, die ihm zu Hilfe eilen;</li>
 *     <li><b>Mitternachtsschlag</b> (nur in Rage) – seine Uhr schlägt zwölf: eine Welle trifft alle ringsum, und die Zeit um sie wird
 *     zäh.</li>
 * </ul>
 */
public class ClockmakerEntity extends ClockworkBossEntity {
    public static final float MAX_HEALTH = 220.0f;
    public static final float SCALE = 1.5f;
    public static final int GOLD = 0xF0C860;
    public static final int BRASS = 0xC8A050;

    public ClockmakerEntity(EntityType<? extends ClockmakerEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW);
    }

    @Override
    protected void arts(MiniBossCore core) {
        RealmArts.Look time = new RealmArts.Look(GOLD, new DustParticleOptions(GOLD, 1.3f), ModSounds.HOUR_WARDEN_BLINK.get(),
                ModSounds.HOUR_WARDEN_STRIKE.get(), 1.0f);
        RealmArts.Look still = new RealmArts.Look(GOLD, new DustParticleOptions(GOLD, 1.1f), ModSounds.HOUR_WARDEN_TIME_STOP.get(),
                ModSounds.HOUR_WARDEN_FROZEN.get(), 1.0f);
        RealmArts.Look gears = new RealmArts.Look(BRASS, ParticleTypes.CRIT, ModSounds.HOUR_WARDEN_GEARS.get(), ModSounds.HOUR_WARDEN_GEAR_HIT.get(),
                0.9f);
        RealmArts.Look wind = new RealmArts.Look(BRASS, ParticleTypes.CLOUD, ModSounds.HOUR_WARDEN_REWIND.get(), SoundEvents.COPPER_GOLEM_SPAWN, 1.0f);
        RealmArts.Look toll = new RealmArts.Look(GOLD, ParticleTypes.END_ROD, ModSounds.HOUR_WARDEN_TOLL.get(), SoundEvents.BELL_BLOCK, 0.6f);
        core.special(new RealmArts.Blink("time_skip", this, time, 9.0f, 4, 120, 40, false, RealmArts.OnHit.effect(MobEffects.SLOWNESS, 40, 1)))
                .special(new RealmArts.Bind("time_stop", this, still, SpellFxEntity.Kind.BUBBLE, 20, 50, 4.0f, 4, 150, 50, false, RealmArts.OnHit.NONE))
                .special(new RealmArts.Barrage("cog_rain", this, gears, SpellFxEntity.Kind.COG, 5, 4.5, 1.6, 22, 8.0f, 4, 110, 40, false,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 40, 0)))
                .special(new RealmArts.Summon("automatons", this, wind, ModEntities.CLOCKWORK_SOLDIER::get, 2, 4, 26, 3, 300, 80, false, minion -> {}))
                .special(new RealmArts.Nova("midnight_toll", this, toll, 7.0, 24, 11.0f, 1.0, 5, 160, 40, true,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 100, 2)));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.SCALE, SCALE);
    }

    @Override
    protected double steamHeight() {
        return 0.7;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            // die Zangen: die Zeit um das Opfer wird zäh, in Rage schwächt es dazu
            living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0), this);
            if (this.isEnraged()) {
                living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), this);
            }
        }
        return hit;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.HOUR_WARDEN_AMBIENT.get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.HOUR_WARDEN_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.HOUR_WARDEN_DEATH.get();
    }

    @Override
    public float getVoicePitch() {
        return 1.1f + this.random.nextFloat() * 0.06f;
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(ModSounds.HOUR_WARDEN_STEP.get(), 0.5f, 1.3f);
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(ModSounds.HOUR_WARDEN_AWAKEN.get(), 2.0f, 1.1f);
        this.core.sound(SoundEvents.BELL_BLOCK, 1.6f, 0.8f);
        level.sendParticles(new DustParticleOptions(GOLD, 1.8f), this.getX(), this.getY(0.7), this.getZ(), 80, 1.2, 1.2, 1.2, 0.05);
        level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(0.7), this.getZ(), 30, 1.0, 1.0, 1.0, 0.04);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.HOUR_WARDEN_FURY.get(), 2.2f, 1.1f);
        this.core.sound(ModSounds.HOUR_WARDEN_TOLL.get(), 2.0f, 0.8f);
        level.sendParticles(new DustParticleOptions(GOLD, 2.4f), this.getX(), this.getY(0.6), this.getZ(), 140, 2.0, 1.4, 2.0, 0.08);
        this.speed(0.31);
    }

    @Override
    public void onSleep(ServerLevel level) {
        this.speed(0.27);
    }
}
