package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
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
import net.minecraft.world.phys.Vec3;

/**
 * Skarabäus (Sandgrab, seit 3.3.3): ein Käfer der Gräber, so groß wie ein Hund, mit einem Panzer aus Lapisblau und Gold. Skarabäen
 * kommen nie allein – sie krabbeln zu dritt aus dem Sand. Ihr Biss macht hungrig; zum Flugsprung klappen sie die Deckflügel auf und
 * schwirren auf ihr Opfer zu, und wer einen von ihnen angreift, dem fällt der ganze Schwarm in den Rücken.
 */
public class Scarab extends DungeonMonster {
    /** Wie viele zusammen aus dem Sand krabbeln (der erste und zwei Gefährten). */
    public static final int SWARM = 3;
    private static final List<Skill> SKILLS = List.of(
            new Skill("leap", 70, 2.5, 9.0, 10, 12, true, true, (self, level, target) -> ((Scarab) self).leap(target)),
            new Skill("swarm", 220, 0.0, 12.0, 6, 4, false, false, (self, level, target) -> ((Scarab) self).swarm(level, target)));

    public Scarab(EntityType<? extends Scarab> type, Level level) {
        super(type, level);
        this.xpReward = 4;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    @Override
    protected double chaseSpeed() {
        return 1.15;
    }

    /** Der Flugsprung: die Deckflügel auf, ein Schwirren – und mit einem Satz auf das Ziel. */
    void leap(LivingEntity target) {
        Vec3 to = target.position().subtract(this.position());
        double flat = Math.max(0.1, to.horizontalDistance());
        double reach = Math.min(1.25, 0.35 + flat * 0.13);
        this.setDeltaMovement(to.x / flat * reach, 0.42 + Math.min(0.25, Math.max(0.0, to.y) * 0.12), to.z / flat * reach);
        this.needsSync = true;
        this.playSound(SoundEvents.BEE_LOOP_AGGRESSIVE, 0.9f, 1.4f + this.random.nextFloat() * 0.2f);
    }

    /** Der Ruf: Alle Skarabäen ringsum fallen über dasselbe Ziel her, flinker als sonst. */
    void swarm(ServerLevel level, LivingEntity target) {
        for (Scarab other : level.getEntitiesOfClass(Scarab.class, this.getBoundingBox().inflate(16.0, 6.0, 16.0), s -> s != this && s.isAlive())) {
            other.setTarget(target);
            other.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 0, false, false));
        }
        this.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 0, false, false));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getX(), this.getY() + 0.2,
                this.getZ(), 12, 0.4, 0.1, 0.4, 0.05);
        this.playSound(ModSounds.SCARAB.ambient().get(), 1.4f, 0.85f);
    }

    @Override
    protected void onMeleeHit(ServerLevel level, LivingEntity target) {
        if (this.random.nextInt(3) == 0) {
            target.addEffect(new MobEffectInstance(MobEffects.HUNGER, 100, 0), this);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        // wer einen angreift, dem fällt der Schwarm in den Rücken
        if (hurt && source.getEntity() instanceof LivingEntity attacker && this.foe(attacker)) {
            for (Scarab other : level.getEntitiesOfClass(Scarab.class, this.getBoundingBox().inflate(10.0, 4.0, 10.0),
                    s -> s != this && s.isAlive() && s.getTarget() == null)) {
                other.setTarget(attacker);
            }
        }
        return hurt;
    }

    @Override
    protected void tickDeath() {
        super.tickDeath();
        if (this.deathTime == 2 && this.level().isClientSide()) {
            for (int k = 0; k < 10; k++) {
                this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), this.getRandomX(0.6),
                        this.getY() + 0.2, this.getRandomZ(0.6), 0.0, 0.05, 0.0);
            }
        }
    }

    /** Seine eigene Stimme (seit 4.0.3): Klicken und ein kurzes Zirpen der Deckflügel. */
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SCARAB.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SCARAB.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SCARAB.death().get();
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(ModSounds.SCARAB.step().get(), 0.25f, 1.0f);
    }

    @Override
    public float getVoicePitch() {
        return 0.92f + this.random.nextFloat() * 0.16f;
    }
}
