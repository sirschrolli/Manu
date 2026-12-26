package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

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
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Spinnling (Spinnennest, seit 3.3.4): eine junge Spinne, kaum größer als eine Katze – bleich wie die Seide, aus der sie geschlüpft
 * ist, mit dunkler Zeichnung auf dem runden Hinterleib und acht winzigen roten Augen. Spinnlinge kommen nie allein: Sie krabbeln aus
 * den Eiersäcken des Nests (wer zu nahe kommt, dem platzt das Gelege vor den Füßen) oder fallen zu dritt über einen her. Sie klettern
 * an den Wänden, springen ihr Opfer an, und ihr Biss brennt ein wenig nach (Gift); wird einer getroffen, kommen die anderen.
 */
public class Spiderling extends DungeonMonster {
    /** Wie viele zusammen kommen (der erste und zwei Geschwister). */
    public static final int SWARM = 3;
    private static final List<Skill> SKILLS = List.of(
            new Skill("pounce", 60, 2.0, 7.0, 8, 10, true, true, (self, level, target) -> ((Spiderling) self).pounce(target)),
            new Skill("brood", 240, 0.0, 12.0, 6, 4, false, false, (self, level, target) -> ((Spiderling) self).brood(level, target)));

    public Spiderling(EntityType<? extends Spiderling> type, Level level) {
        super(type, level);
        this.xpReward = 2;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.36)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.FOLLOW_RANGE, 20.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    @Override
    protected double chaseSpeed() {
        return 1.2;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    @Override
    public boolean onClimbable() {
        return this.climbingWall();
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) {
            this.setClimbingWall(this.horizontalCollision);
        }
    }

    /** Der Sprung: geduckt, dann mit einem Satz auf das Ziel. */
    void pounce(LivingEntity target) {
        Vec3 to = target.position().subtract(this.position());
        double flat = Math.max(0.1, to.horizontalDistance());
        double reach = Math.min(1.1, 0.3 + flat * 0.12);
        this.setDeltaMovement(to.x / flat * reach, 0.38 + Math.min(0.2, Math.max(0.0, to.y) * 0.1), to.z / flat * reach);
        this.needsSync = true;
        this.playSound(ModSounds.SPIDERLING.ambient().get(), 0.6f, 1.15f);
    }

    /** Der Ruf: Alle Spinnlinge ringsum fallen über dasselbe Ziel her, flinker als sonst. */
    void brood(ServerLevel level, LivingEntity target) {
        for (Spiderling other : level.getEntitiesOfClass(Spiderling.class, this.getBoundingBox().inflate(14.0, 6.0, 14.0),
                s -> s != this && s.isAlive())) {
            other.setTarget(target);
            other.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 0, false, false));
        }
        this.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 0, false, false));
        level.sendParticles(ParticleTypes.ITEM_COBWEB, this.getX(), this.getY() + 0.2, this.getZ(), 6, 0.3, 0.1, 0.3, 0.02);
        this.playSound(ModSounds.SPIDERLING.ambient().get(), 1.0f, 1.2f);
    }

    @Override
    protected void onMeleeHit(ServerLevel level, LivingEntity target) {
        if (this.random.nextInt(3) == 0) {
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 40, 0), this);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        // wer einen angreift, dem fallen die Geschwister in den Rücken
        if (hurt && source.getEntity() instanceof LivingEntity attacker && this.foe(attacker)) {
            for (Spiderling other : level.getEntitiesOfClass(Spiderling.class, this.getBoundingBox().inflate(10.0, 4.0, 10.0),
                    s -> s != this && s.isAlive() && s.getTarget() == null)) {
                other.setTarget(attacker);
            }
        }
        return hurt;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        // (Spinnen schadet kein Gift)
        return !effect.is(MobEffects.POISON) && super.canBeAffected(effect);
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 speedMultiplier) {
        // (Netze halten keine Spinne)
        if (!state.is(Blocks.COBWEB)) {
            super.makeStuckInBlock(state, speedMultiplier);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SPIDERLING.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SPIDERLING.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SPIDERLING.death().get();
    }

    @Override
    protected float getSoundVolume() {
        return 0.5f;
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.15f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.SPIDERLING.step().get(), 0.25f, 1.0f);
    }
}
