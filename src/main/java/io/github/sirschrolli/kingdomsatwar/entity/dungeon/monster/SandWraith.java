package io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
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
 * Sandgeist (Sandgrab, seit 3.3.3): der Wächtergeist eines Grabes – oben eine hagere Gestalt in Binden mit goldener Totenmaske und
 * gestreiftem Kopftuch, unten ein Wirbel aus Sand. Er bläst seinen Feinden Sand ins Gesicht (sie sind kurz blind und werden
 * zurückgeworfen), zerrinnt zu Sand und steht im nächsten Augenblick hinter ihnen; seine Krallen lassen die Glieder erlahmen.
 */
public class SandWraith extends DungeonMonster {
    public static final double BLAST_RANGE = 7.0;
    private static final List<Skill> SKILLS = List.of(
            new Skill("sand_blast", 90, 1.5, BLAST_RANGE, 14, 10, true, true, (self, level, target) -> ((SandWraith) self).blast(level, target)),
            new Skill("dissolve", 150, 3.5, 14.0, 12, 6, false, true, (self, level, target) -> ((SandWraith) self).dissolve(level, target)));

    public SandWraith(EntityType<? extends SandWraith> type, Level level) {
        super(type, level);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 26.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3)
                .add(Attributes.FOLLOW_RANGE, 28.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected List<Skill> skills() {
        return SKILLS;
    }

    private static BlockParticleOption sand() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState());
    }

    /** Der Sandstoß: ein Fächer aus Sand nach vorn – wer darin steht, ist kurz blind, nimmt Schaden und wird zurückgeworfen. */
    void blast(ServerLevel level, LivingEntity target) {
        Vec3 dir = this.toward(target);
        Vec3 from = this.position().add(0.0, this.getBbHeight() * 0.65, 0.0);
        for (int k = 1; k <= 7; k++) {
            Vec3 at = from.add(dir.scale(k));
            level.sendParticles(sand(), at.x, at.y - 0.2, at.z, 10, 0.25 + k * 0.12, 0.3, 0.25 + k * 0.12, 0.05);
        }
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(BLAST_RANGE),
                e -> this.foe(e) && e.distanceTo(this) <= BLAST_RANGE && this.inFront(e.position(), 35.0))) {
            DamageSource source = this.damageSources().mobAttack(this);
            if (entity.hurtServer(level, source, 3.0f)) {
                entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0), this);
                entity.knockback(0.7, -dir.x, -dir.z, source, 3.0f);
                if (entity instanceof ServerPlayer player) {
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
                }
            }
        }
        this.playSound(SoundEvents.SAND_BREAK, 1.6f, 0.6f);
        this.playSound(SoundEvents.BREEZE_SHOOT, 1.0f, 0.7f);
    }

    /** Zerrinnen: Er zerfällt zu Sand und steht hinter seinem Ziel (auf festem Boden, sonst bleibt er, wo er ist). */
    void dissolve(ServerLevel level, LivingEntity target) {
        Vec3 behind = target.position().subtract(this.toward(target).scale(-2.2));
        BlockPos spot = BlockPos.containing(behind.x, target.getY() + 0.5, behind.z);
        for (int dy = 0; dy >= -2; dy--) {
            BlockPos feet = spot.above(dy);
            if (level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                    && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                    && !level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty()) {
                level.sendParticles(sand(), this.getX(), this.getY(0.5), this.getZ(), 40, 0.4, 0.9, 0.4, 0.06);
                this.teleportTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
                this.lookAt(target, 360.0f, 360.0f);
                level.sendParticles(sand(), this.getX(), this.getY(0.5), this.getZ(), 40, 0.4, 0.9, 0.4, 0.06);
                this.playSound(SoundEvents.SAND_FALL, 1.4f, 0.6f);
                return;
            }
        }
    }

    @Override
    protected void onMeleeHit(ServerLevel level, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 0), this);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // Sand rieselt aus dem Wirbel
        if (this.level().isClientSide() && this.random.nextInt(2) == 0) {
            float a = this.random.nextFloat() * Mth.TWO_PI;
            this.level().addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()),
                    this.getX() + Mth.cos(a) * 0.35, this.getY() + 0.3 + this.random.nextDouble() * 0.5, this.getZ() + Mth.sin(a) * 0.35,
                    0.0, 0.0, 0.0);
        }
    }

    @Override
    protected void tickDeath() {
        super.tickDeath();
        if (this.deathTime == 2 && this.level().isClientSide()) {
            for (int k = 0; k < 36; k++) {
                this.level().addParticle(sand(), this.getRandomX(0.8), this.getY() + this.random.nextDouble() * 1.8, this.getRandomZ(0.8),
                        0.0, -0.05, 0.0);
            }
        }
    }

    /** Seine eigene Stimme (seit 4.0.3): ein Flüstern im Wind, Sand, der um ihn kreist. */
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.SAND_WRAITH.ambient().get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SAND_WRAITH.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.SAND_WRAITH.death().get();
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        this.playSound(ModSounds.SAND_WRAITH.step().get(), 0.3f, 1.0f);
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.1f;
    }
}
