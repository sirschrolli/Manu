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
 * Schlackengolem (Schmiede): ein Koloss aus erkalteter Schlacke mit glühendem Kern – langsam, schwer, kaum zu erschüttern, feuerfest.
 * Seine Fäuste sind heiß: wen sie treffen, der brennt. Hammerfaust: er reißt beide Fäuste hoch und schmettert sie auf den Boden –
 * eine Welle aus Glut läuft ringsum, wer am Boden steht, wird hochgeschleudert und brennt. Aus der Ferne bricht er glühende Brocken aus
 * seiner Brust und schleudert sie im Bogen.
 */
public class SlagGolem extends DungeonMonster {
    public static final double SLAM_RADIUS = 4.5;
    private static final List<Skill> SKILLS = List.of(
            new Skill("ground_slam", 120, 0.0, 4.0, 18, 14, false, true, (self, level, target) -> ((SlagGolem) self).slam(level)),
            new Skill("magma_lob", 160, 6.0, 14.0, 20, 8, true, true, (self, level, target) -> ((SlagGolem) self).lob(level, target)));

    public SlagGolem(EntityType<? extends SlagGolem> type, Level level) {
        super(type, level);
        this.xpReward = 20;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 70.0)
                .add(Attributes.MOVEMENT_SPEED, 0.18)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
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

    @Override
    protected void onMeleeHit(ServerLevel level, LivingEntity target) {
        target.igniteForSeconds(2.0f);
    }

    /** Hammerfaust: die Glutwelle läuft ringsum. */
    void slam(ServerLevel level) {
        BlockParticleOption slag = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MAGMA_BLOCK.defaultBlockState());
        for (int k = 0; k < 36; k++) {
            double angle = k * Math.PI / 18.0;
            for (double r = 1.5; r <= SLAM_RADIUS; r += 1.5) {
                double x = this.getX() + Math.cos(angle) * r;
                double z = this.getZ() + Math.sin(angle) * r;
                level.sendParticles(ParticleTypes.FLAME, x, this.getY() + 0.15, z, 1, 0.05, 0.05, 0.05, 0.02);
                if (k % 3 == 0) {
                    level.sendParticles(slag, x, this.getY() + 0.1, z, 3, 0.1, 0.05, 0.1, 0.1);
                }
            }
        }
        level.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY() + 0.3, this.getZ(), 12, 1.0, 0.2, 1.0, 0.0);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(SLAM_RADIUS, 1.5, SLAM_RADIUS),
                e -> this.foe(e) && e.onGround() && e.distanceTo(this) <= SLAM_RADIUS + 0.5)) {
            if (entity.hurtServer(level, this.damageSources().mobAttack(this), 8.0f)) {
                Vec3 away = entity.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
                Vec3 dir = away.lengthSqr() < 1.0e-4 ? Vec3.ZERO : away.normalize();
                entity.push(dir.x * 0.5, 0.55, dir.z * 0.5);
                entity.needsSync = true;
                entity.igniteForSeconds(3.0f);
            }
        }
        this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.0f, 0.6f);
        this.playSound(SoundEvents.ANVIL_LAND, 1.2f, 0.5f);
        this.playSound(SoundEvents.LAVA_POP, 1.5f, 0.8f);
    }

    /** Glutbrocken im Bogen. */
    void lob(ServerLevel level, LivingEntity target) {
        Vec3 from = this.position().add(0.0, this.getBbHeight() * 0.85, 0.0).add(this.toward(target).scale(0.8));
        int ticks = (int) Math.max(14, this.distanceTo(target) * 2.0);
        Vec3 v = MonsterShot.lob(from, target.position().add(0.0, 0.4, 0.0), ticks, 0.04);
        MonsterShot.shoot(level, this, MonsterShot.Kind.MAGMA, from, v, 6.0f);
        this.playSound(SoundEvents.BLAZE_SHOOT, 1.2f, 0.5f);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() && this.random.nextInt(5) == 0) {
            // aus den Rissen steigt Glut
            this.level().addParticle(this.random.nextInt(3) == 0 ? ParticleTypes.LAVA : ParticleTypes.SMOKE, this.getRandomX(0.6),
                    this.getY() + 0.5 + this.random.nextDouble() * 2.0, this.getRandomZ(0.6), 0.0, 0.02, 0.0);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SLAG_GOLEM.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SLAG_GOLEM.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SLAG_GOLEM.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.SLAG_GOLEM.step().get(), 0.8f, 1.0f);
    }
}
