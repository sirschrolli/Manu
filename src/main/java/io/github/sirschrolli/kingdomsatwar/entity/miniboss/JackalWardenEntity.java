package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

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
 * Der Schakalwächter (seit 3.3.3): der Hüter der Toten im Sandgrab – ein Krieger mit dem Kopf eines Schakals, schwarz wie die Nacht,
 * mit goldenem Kragen, weißem Schurz, dem Sichelschwert in der Rechten und dem Stab mit dem goldenen Schakalkopf in der Linken. Er
 * bewacht eine Ebene des Sandgrabs. Seine Künste:
 * <ul>
 *     <li><b>Schattensprung</b> – er vergeht in einer Sandwolke und steht im Rücken seines Ziels, dann ein Hieb;</li>
 *     <li><b>Skarabäenruf</b> – Male im Sand, dann krabbeln Skarabäen heraus;</li>
 *     <li><b>Waage des Gerichts</b> – ein goldener Kreis um ihn füllt sich, dann wird gewogen: ein Stoß, der schwächt;</li>
 *     <li><b>Sandsturm</b> (nur in Rage) – ein Sog aus Sand zieht alle zu ihm, dann ein Stoß, der blendet.</li>
 * </ul>
 */
public class JackalWardenEntity extends TombBossEntity {
    public static final float MAX_HEALTH = 190.0f;
    public static final float SCALE = 1.3f;
    public static final int GOLD = 0xF2C14A;
    private static final RealmArts.Look JUDGE = new RealmArts.Look(GOLD, ParticleTypes.WAX_ON, SoundEvents.BELL_RESONATE, SoundEvents.BELL_BLOCK,
            0.6f);
    private static final RealmArts.Look SAND = new RealmArts.Look(0xD8B070, new BlockParticleOption(ParticleTypes.BLOCK,
            Blocks.SAND.defaultBlockState()), SoundEvents.SAND_FALL, SoundEvents.SAND_BREAK, 0.6f);

    public JackalWardenEntity(EntityType<? extends JackalWardenEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW);
    }

    @Override
    protected void arts(MiniBossCore core) {
        core.special(new RealmArts.Blink("shadow_leap", this, SAND, 9.0f, 5, 90, 40, false, RealmArts.OnHit.effect(MobEffects.SLOWNESS, 40, 1)))
                .special(new RealmArts.Summon("scarabs", this, SAND, ModEntities.SCARAB::get, 3, 6, 24, 3, 300, 80, false, minion -> {}))
                .special(new RealmArts.Nova("judgement", this, JUDGE, 5.5, 20, 9.0f, 1.0, 4, 130, 40, false,
                        RealmArts.OnHit.effect(MobEffects.WEAKNESS, 80, 0)))
                .special(new RealmArts.Vortex("sandstorm", this, SAND, 9.0, 20, 0.18, 8.0f, 4, 170, 40, true,
                        RealmArts.OnHit.effect(MobEffects.BLINDNESS, 50, 0)));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.29)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.SCALE, SCALE);
    }

    @Override
    public void tick() {
        super.tick();
        // wach rieselt Sand von ihm, und um seinen Stab glimmt Gold
        if (this.level().isClientSide() && this.isAwake() && this.random.nextInt(3) == 0) {
            this.level().addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()), this.getRandomX(0.8),
                    this.getY(0.2 + this.random.nextDouble() * 0.8), this.getRandomZ(0.8), 0.0, 0.0, 0.0);
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living && this.isEnraged()) {
            living.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0), this);
        }
        return hit;
    }

    /** Seine eigene Stimme (seit 4.0.3): Hecheln und Fauchen, Jaulen, Winseln und ein Heulen, wenn er erwacht. */
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isAwake() ? ModSounds.JACKAL_WARDEN.ambient().get() : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.JACKAL_WARDEN.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.JACKAL_WARDEN.death().get();
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(ModSounds.JACKAL_WARDEN.step().get(), 0.5f, 1.0f);
    }

    @Override
    public float getVoicePitch() {
        return 0.97f + this.random.nextFloat() * 0.06f;
    }

    @Override
    public void onWake(ServerLevel level, @Nullable LivingEntity cause) {
        this.core.sound(ModSounds.JACKAL_WARDEN_HOWL.get(), 2.6f, 1.0f);
        this.core.sound(SoundEvents.BELL_RESONATE, 2.0f, 0.6f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY(0.4), this.getZ(),
                80, 1.2, 0.8, 1.2, 0.15);
        level.sendParticles(ParticleTypes.WAX_ON, this.getX(), this.getY(0.8), this.getZ(), 30, 0.8, 0.8, 0.8, 0.2);
    }

    @Override
    public void onEnrage(ServerLevel level) {
        this.core.sound(ModSounds.JACKAL_WARDEN_HOWL.get(), 2.6f, 0.9f);
        this.core.sound(ModSounds.JACKAL_WARDEN.ambient().get(), 2.4f, 0.9f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY(0.5), this.getZ(),
                140, 1.6, 1.2, 1.6, 0.25);
        this.speed(0.33);
    }

    @Override
    public void onSleep(ServerLevel level) {
        this.speed(0.29);
    }
}
