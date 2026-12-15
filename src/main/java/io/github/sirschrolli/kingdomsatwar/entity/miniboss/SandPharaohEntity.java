package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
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
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

/**
 * Der Sandpharao (seit 3.3.3): der König, der sich weigerte zu sterben – Endgegner des Sandgrabs. Eine Mumie in vergilbten Binden unter
 * all dem Prunk seines Grabes: Totenmaske aus Gold mit türkis glühenden Augen, das Kopftuch in Gold und Lapis, Krummstab und Wedel.
 * Seine Künste:
 * <ul>
 *     <li><b>Sandsäulen</b> – Warnkreise rings um sein Ziel, dann schießen Säulen aus Sand empor;</li>
 *     <li><b>Fluch des Pharaos</b> – ein Kreis unter dem Ziel: wer nicht hinaustritt, sitzt in einem goldenen Kerker, und der Fluch zehrt;</li>
 *     <li><b>Diener des Grabes</b> – Male im Sand, dann erheben sich Mumien;</li>
 *     <li><b>Spalt der Wüste</b> – ein Riss läuft auf das Ziel zu, Stück für Stück brechen Spitzen aus Sandstein hervor;</li>
 *     <li><b>Sandsturm</b> (nur in Rage) – ein Sog zieht alle zu ihm, dann ein Stoß, der blendet.</li>
 * </ul>
 */
public class SandPharaohEntity extends TombBossEntity {
    public static final float MAX_HEALTH = 200.0f;
    public static final float SCALE = 1.5f;
    public static final int SAND_COLOR = 0xD8B070;
    public static final int TURQUOISE = 0x7AF0E0;
    private static final RealmArts.Look SAND = new RealmArts.Look(SAND_COLOR, new BlockParticleOption(ParticleTypes.BLOCK,
            Blocks.SAND.defaultBlockState()), SoundEvents.SAND_FALL, SoundEvents.SAND_BREAK, 0.6f);

    public SandPharaohEntity(EntityType<? extends SandPharaohEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW);
    }

    @Override
    protected void arts(MiniBossCore core) {
        // Fluch und Beschwörung seit 4.0.9 mit seiner eigenen Stimme (bis dahin Großer Wächter und Illager-Magier); erst hier, wenn
        // die Klänge sicher angemeldet sind
        RealmArts.Look curse = new RealmArts.Look(0xF2C14A, ParticleTypes.WAX_ON, ModSounds.SAND_PHARAOH_CHANT.get(),
                ModSounds.SAND_PHARAOH_CAST.get(), 1.0f);
        RealmArts.Look soul = new RealmArts.Look(TURQUOISE, ParticleTypes.SOUL, ModSounds.SAND_PHARAOH_CHANT.get(),
                SoundEvents.SOUL_ESCAPE.value(), 1.0f);
        core.special(new RealmArts.Barrage("sand_pillars", this, SAND, SpellFxEntity.Kind.PILLAR, 5, 4.5, 1.6, 22, 8.0f, 5, 100, 40, false,
                        RealmArts.OnHit.effect(MobEffects.SLOWNESS, 40, 1)))
                .special(new RealmArts.Bind("curse", this, curse, SpellFxEntity.Kind.PRISON, 18, 50, 5.0f, 4, 150, 50, false,
                        RealmArts.OnHit.effect(MobEffects.WITHER, 80, 0)))
                .special(new RealmArts.Summon("servants", this, soul, ModEntities.HUSK::get, 2, 4, 26, 3, 320, 80, false, minion -> {}))
                .special(new RealmArts.Rift("desert_rift", this, SAND, SpellFxEntity.Kind.SPIKE, SAND_COLOR, 1.0f, 6, 9.0f, 4, 120, 40, false,
                        RealmArts.OnHit.NONE))
                .special(new RealmArts.Vortex("sandstorm", this, SAND, 10.0, 24, 0.2, 10.0f, 5, 160, 40, true,
                        RealmArts.OnHit.effect(MobEffects.BLINDNESS, 60, 0)));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.SCALE, SCALE);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && this.random.nextInt(this.isAwake() ? 2 : 6) == 0) {
            // Sand rieselt aus den Binden; wach umschweben ihn Seelenlichter
            this.level().addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()), this.getRandomX(0.9),
                    this.getY(0.3 + this.random.nextDouble() * 0.7), this.getRandomZ(0.9), 0.0, 0.0, 0.0);
            if (this.isAwake() && this.random.nextInt(4) == 0) {
                this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, this.getRandomX(1.2), this.getY(0.4 + this.random.nextDouble() * 0.6),
                        this.getRandomZ(1.2), 0.0, 0.02, 0.0);
            }
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            // der Fluch der Mumien: hungrig, in Rage auch schwach
            living.addEffect(new MobEffectInstance(MobEffects.HUNGER, 120, 1), this);
            if (this.isEnraged()) {
                living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), this);
            }
        }
        return hit;
    }

    /** Seine eigene Stimme (seit 4.0.3): ein trockenes Raunen, rasselnde Binden, rieselnder Sand. */
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.SAND_PHARAOH.ambient().get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SAND_PHARAOH.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SAND_PHARAOH.death().get();
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(ModSounds.SAND_PHARAOH.step().get(), 0.6f, 1.0f);
    }

    @Override
    public float getVoicePitch() {
        return 0.97f + this.random.nextFloat() * 0.06f;
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(ModSounds.SAND_PHARAOH_CHANT.get(), 2.4f, 0.95f);
        this.core.sound(SoundEvents.SAND_BREAK, 2.4f, 0.5f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY(0.5), this.getZ(),
                120, 1.4, 1.2, 1.4, 0.2);
        level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY(0.8), this.getZ(), 30, 1.0, 1.0, 1.0, 0.05);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.SAND_PHARAOH_CAST.get(), 2.6f, 0.9f);
        this.core.sound(ModSounds.SAND_PHARAOH.hurt().get(), 2.4f, 0.75f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY(0.5), this.getZ(),
                200, 2.0, 1.4, 2.0, 0.3);
        this.speed(0.3);
    }

    @Override
    public void onSleep(ServerLevel level) {
        this.speed(0.26);
    }
}
