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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Gruftkriecher (Gruft): ein Ghul, der auf allen vieren hetzt und an den Wänden hinaufklettert wie eine Spinne. Aus ein paar Blöcken
 * Entfernung duckt er sich und springt sein Opfer an; sein Biss macht hungrig.
 */
public class CryptCrawler extends DungeonMonster {
    private static final List<Skill> SKILLS = List.of(
            new Skill("pounce", 80, 3.0, 8.0, 8, 14, true, true, (self, level, target) -> ((CryptCrawler) self).leap(target)));
    /** So lange nach dem Absprung reißt ihn eine Berührung ins Ziel. */
    private int leapTicks;

    public CryptCrawler(EntityType<? extends CryptCrawler> type, Level level) {
        super(type, level);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 22.0)
                .add(Attributes.MOVEMENT_SPEED, 0.33)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.FOLLOW_RANGE, 32.0)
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
        if (this.level() instanceof ServerLevel level) {
            this.setClimbingWall(this.horizontalCollision);
            if (this.leapTicks > 0) {
                this.leapTicks--;
                LivingEntity target = this.getTarget();
                if (target != null && target.isAlive() && this.getBoundingBox().inflate(0.35).intersects(target.getBoundingBox())) {
                    this.leapTicks = 0;
                    if (target.hurtServer(level, this.damageSources().mobAttack(this), (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE) + 2.0f)) {
                        this.onMeleeHit(level, target);
                        Vec3 push = this.getDeltaMovement().multiply(1.0, 0.0, 1.0);
                        if (push.lengthSqr() > 1.0e-4) {
                            push = push.normalize().scale(0.6);
                            target.push(push.x, 0.25, push.z);
                            target.needsSync = true;
                        }
                        level.broadcastEntityEvent(this, EVENT_ATTACK);
                    }
                }
            }
        }
    }

    /** Der Sprung: flach und weit, auf das Ziel zu. */
    void leap(LivingEntity target) {
        Vec3 to = target.position().subtract(this.position());
        Vec3 flat = new Vec3(to.x, 0.0, to.z);
        double d = flat.length();
        Vec3 dir = d < 1.0e-3 ? Vec3.ZERO : flat.scale(1.0 / d);
        this.setDeltaMovement(dir.scale(Math.min(1.3, 0.4 + d * 0.13)).add(0.0, 0.42 + Math.max(0.0, to.y) * 0.08, 0.0));
        this.needsSync = true;
        this.leapTicks = 20;
        this.playSound(ModSounds.CRYPT_CRAWLER.hurt().get(), 1.4f, 0.85f);
    }

    @Override
    protected void onMeleeHit(ServerLevel level, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.HUNGER, 200, 1), this);
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY(0.6), target.getZ(), 3, 0.2, 0.2, 0.2, 0.1);
    }

    @Override
    protected void onSkillStart(int index, LivingEntity target) {
        this.playSound(ModSounds.CRYPT_CRAWLER.ambient().get(), 1.2f, 1.1f);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.CRYPT_CRAWLER.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.CRYPT_CRAWLER.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.CRYPT_CRAWLER.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.12f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.CRYPT_CRAWLER.step().get(), 0.5f, 1.0f);
    }
}
