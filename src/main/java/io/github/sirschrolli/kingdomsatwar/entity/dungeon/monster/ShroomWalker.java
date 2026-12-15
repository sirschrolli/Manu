package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Schreitpilz (Pilzhöhle, seit 3.3.5): ein Pilz, so groß wie ein Mann, der auf zwei Wurzelbeinen geht – ein fahler Stiel mit zerrissenem
 * Ring, zwei Arme aus Wurzelgeflecht und darüber ein breiter, roter Hut mit weißen Tupfen. Er schlägt mit dem Hut zu (der
 * <b>Hutschlag</b> trifft alle vor ihm und macht schwer), lässt <b>Wurzeln</b> unter seinem Ziel aufbrechen, die es festhalten, und wo
 * er auf Myzel, Moos oder Erde steht, wächst er langsam nach.
 */
public class ShroomWalker extends DungeonMonster {
    /** Die Farbe seiner Sporen. */
    public static final int SPORES = 0xC8A878;
    /** Wie weit der Hutschlag reicht (Blöcke). */
    public static final double SLAM_RADIUS = 2.8;
    private static final List<Skill> SKILLS = List.of(
            new Skill("cap_slam", 90, 0.0, 3.0, 14, 10, true, true, (self, level, target) -> ((ShroomWalker) self).slam(level, target)),
            new Skill("root_grab", 180, 3.0, 11.0, 16, 8, true, true, (self, level, target) -> ((ShroomWalker) self).roots(level, target)));

    public ShroomWalker(EntityType<? extends ShroomWalker> type, Level level) {
        super(type, level);
        this.xpReward = 12;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.FOLLOW_RANGE, 26.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    /** Der Hutschlag: alle vor ihm (im Umkreis) – Schaden und schwere Beine, Sporen stieben. */
    void slam(ServerLevel level, LivingEntity target) {
        Vec3 dir = this.toward(target);
        Vec3 at = this.position().add(dir.scale(1.2));
        level.sendParticles(new DustParticleOptions(SPORES, 1.8f), at.x, this.getY() + 0.4, at.z, 40, 1.0, 0.3, 1.0, 0.03);
        level.sendParticles(ParticleTypes.POOF, at.x, this.getY() + 0.2, at.z, 10, 0.8, 0.1, 0.8, 0.03);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(SLAM_RADIUS, 1.5, SLAM_RADIUS),
                e -> this.foe(e) && e.distanceTo(this) <= SLAM_RADIUS + 0.5 && this.inFront(e.position(), 80.0))) {
            if (entity.hurtServer(level, this.damageSources().mobAttack(this), 6.0f)) {
                entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1), this);
                Vec3 away = entity.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
                Vec3 push = away.lengthSqr() < 1.0e-4 ? dir : away.normalize();
                entity.push(push.x * 0.6, 0.25, push.z * 0.6);
                entity.needsSync = true;
            }
        }
        this.playSound(SoundEvents.MUD_BREAK, 1.4f, 0.6f);
        this.playSound(SoundEvents.SLIME_SQUISH, 1.0f, 0.6f);
    }

    /** Der Wurzelgriff: unter dem Ziel bricht Wurzelgeflecht aus dem Boden – es hält fest und schürft. */
    void roots(ServerLevel level, LivingEntity target) {
        Vec3 at = target.position();
        BlockParticleOption dirt = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ROOTED_DIRT.defaultBlockState());
        level.sendParticles(dirt, at.x, at.y + 0.2, at.z, 40, 0.5, 0.2, 0.5, 0.15);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.HANGING_ROOTS.defaultBlockState()), at.x, at.y + 0.6, at.z, 24,
                0.4, 0.5, 0.4, 0.1);
        target.hurtServer(level, this.damageSources().mobAttack(this), 3.0f);
        if (target.isAlive()) {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 4), this);
            target.setDeltaMovement(target.getDeltaMovement().multiply(0.0, 1.0, 0.0));
            target.needsSync = true;
        }
        this.playSound(SoundEvents.ROOTED_DIRT_BREAK, 1.6f, 0.7f);
        target.playSound(SoundEvents.ROOTS_BREAK, 1.2f, 0.6f);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // auf Myzel, Moos oder Erde wächst er langsam nach
        if (!this.level().isClientSide() && this.tickCount % 40 == 0 && this.getHealth() < this.getMaxHealth() && this.isAlive()) {
            BlockState ground = this.level().getBlockState(this.blockPosition().below());
            if (ground.is(Blocks.MYCELIUM) || ground.is(Blocks.MOSS_BLOCK) || ground.is(Blocks.PODZOL) || ground.is(Blocks.ROOTED_DIRT)
                    || ground.is(Blocks.COARSE_DIRT)) {
                this.heal(1.0f);
            }
        }
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        // (Pilzen schaden ihre Sporen nicht)
        return !effect.is(MobEffects.POISON) && !effect.is(MobEffects.NAUSEA) && super.canBeAffected(effect);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SHROOM_WALKER.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SHROOM_WALKER.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SHROOM_WALKER.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.SHROOM_WALKER.step().get(), 0.5f, 1.0f);
    }
}
