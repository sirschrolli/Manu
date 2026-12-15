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
import net.minecraft.tags.DamageTypeTags;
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
 * Frostpanzer (Eis): eine gewaltige Schildkröte mit einem Wald aus Eisstacheln auf dem Panzer – langsam, kaum zu verwunden. Aus der
 * Ferne schüttelt sie einen Hagel aus Eisstacheln von sich; wird es ihr zu heiß, zieht sie Kopf und Beine ein (dann prallen die
 * meisten Schläge ab, und wer zuschlägt, sticht sich an den Stacheln) und sprengt sich nach einer Weile mit einem Frostschlag frei.
 */
public class FrostTortoise extends DungeonMonster {
    public static final double NOVA_RADIUS = 3.5;
    public static final int SHELL_TICKS = 66;
    private static final List<Skill> SKILLS = List.of(
            new Skill("spike_volley", 110, 3.0, 14.0, 15, 12, true, true, (self, level, target) -> ((FrostTortoise) self).volley(level, target)),
            new Skill("shell_up", 200, 0.0, 4.0, 4, SHELL_TICKS + 4, false, true, (self, level, target) -> ((FrostTortoise) self).shellUp()));
    private int lastHurt = -1000;

    public FrostTortoise(EntityType<? extends FrostTortoise> type, Level level) {
        super(type, level);
        this.xpReward = 18;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 45.0)
                .add(Attributes.MOVEMENT_SPEED, 0.16)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.ARMOR, 14.0)
                .add(Attributes.ARMOR_TOUGHNESS, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, 24.0);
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
    protected boolean ready(int index, LivingEntity target) {
        // eingeigelt wird nur, wenn es gerade Schläge bekommt
        return index != 1 || this.tickCount - this.lastHurt < 60;
    }

    /** Stachelhagel: fünf Eisstacheln im Fächer. */
    void volley(ServerLevel level, LivingEntity target) {
        Vec3 from = this.position().add(0.0, this.getBbHeight() * 0.95, 0.0);
        Vec3 aim = target.getEyePosition().subtract(0.0, 0.4, 0.0).subtract(from).normalize();
        for (int k = -2; k <= 2; k++) {
            Vec3 v = aim.yRot((float) Math.toRadians(k * 11.0)).scale(0.95);
            MonsterShot.shoot(level, this, MonsterShot.Kind.FROST, from.add(v.scale(0.8)), v, 3.0f);
        }
        level.sendParticles(ParticleTypes.SNOWFLAKE, from.x, from.y, from.z, 16, 0.6, 0.3, 0.6, 0.05);
        this.playSound(SoundEvents.GLASS_BREAK, 1.2f, 0.7f);
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 0.5f);
    }

    void shellUp() {
        this.setFlag(true);
        this.playSound(ModSounds.FROST_TORTOISE.ambient().get(), 1.4f, 0.9f);
        this.playSound(SoundEvents.POWDER_SNOW_PLACE, 1.4f, 0.6f);
    }

    @Override
    protected void channel(int index, ServerLevel level, LivingEntity target, int tick) {
        if (index != 1) {
            return;
        }
        if (tick % 6 == 0) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY(0.9), this.getZ(), 4, 0.8, 0.3, 0.8, 0.01);
        }
        if (tick == SHELL_TICKS) {
            this.nova(level);
            this.setFlag(false);
        }
    }

    /** Frostschlag: es sprengt sich frei – ringsum Kälte und Eissplitter. */
    void nova(ServerLevel level) {
        BlockParticleOption ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
        for (int k = 0; k < 32; k++) {
            double angle = k * Math.PI / 16.0;
            for (double r = 1.0; r <= NOVA_RADIUS; r += 1.25) {
                double x = this.getX() + Math.cos(angle) * r;
                double z = this.getZ() + Math.sin(angle) * r;
                level.sendParticles(ParticleTypes.SNOWFLAKE, x, this.getY() + 0.4, z, 1, 0.05, 0.1, 0.05, 0.03);
                if (k % 4 == 0) {
                    level.sendParticles(ice, x, this.getY() + 0.3, z, 3, 0.1, 0.1, 0.1, 0.1);
                }
            }
        }
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(NOVA_RADIUS, 1.5, NOVA_RADIUS),
                e -> this.foe(e) && e.distanceTo(this) <= NOVA_RADIUS + 0.6)) {
            if (entity.hurtServer(level, this.damageSources().freeze(), 5.0f)) {
                entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), this);
                entity.setTicksFrozen(Math.min(entity.getTicksRequiredToFreeze() + 60, entity.getTicksFrozen() + 80));
                Vec3 away = entity.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
                if (away.lengthSqr() > 1.0e-4) {
                    away = away.normalize();
                    entity.push(away.x * 0.6, 0.25, away.z * 0.6);
                    entity.needsSync = true;
                }
            }
        }
        this.playSound(SoundEvents.GLASS_BREAK, 2.0f, 0.5f);
        this.playSound(SoundEvents.PLAYER_HURT_FREEZE, 1.5f, 0.6f);
    }

    /** Eingeigelt (für den Test). */
    public boolean shelled() {
        return this.flag();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.flag() && this.activeSkill() != 1) {
            // (endete die Kunst vorzeitig, etwa weil das Ziel fiel, kommt es trotzdem wieder heraus)
            this.setFlag(false);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        this.lastHurt = this.tickCount;
        if (this.flag() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // im Panzer: die meisten Schläge prallen ab, und wer zuschlägt, sticht sich
            if (source.getDirectEntity() instanceof LivingEntity attacker && attacker.distanceTo(this) < 4.0 && this.foe(attacker)) {
                attacker.hurtServer(level, this.damageSources().thorns(this), 2.0f);
                attacker.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0), this);
            }
            this.playSound(SoundEvents.SHIELD_BLOCK.value(), 1.0f, 0.6f);
            return super.hurtServer(level, source, amount * 0.25f);
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public boolean canFreeze() {
        return false;
    }

    /** Seine eigene Stimme (seit 4.0.3): Zischen durch die Nase, ein tiefes Grunzen, knackendes Eis auf dem Panzer. */
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.FROST_TORTOISE.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.FROST_TORTOISE.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.FROST_TORTOISE.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(ModSounds.FROST_TORTOISE.step().get(), 0.6f, 1.0f);
    }
}
