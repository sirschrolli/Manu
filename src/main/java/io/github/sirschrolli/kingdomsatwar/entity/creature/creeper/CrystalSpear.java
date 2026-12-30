package io.github.sirschrolli.kingdomsatwar.entity.creature.creeper;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Kristallspeere (seit 2.0): Der Boden knirscht, dann schießt ein Bündel Kristalle daraus hervor und spießt auf, wer dort steht. Kurz darauf zerfallen sie. */
public class CrystalSpear extends Entity {
    /** So lange (Ticks) knirscht es, so lange stehen sie, so lange zerfallen sie. */
    public static final int WARNS = 9;
    public static final int STANDS = 34;
    public static final int FADES = 12;
    private @Nullable LivingEntity owner;
    private float damage;

    public CrystalSpear(EntityType<? extends CrystalSpear> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static CrystalSpear rise(ServerLevel level, LivingEntity owner, Vec3 at, float damage) {
        CrystalSpear spear = new CrystalSpear(CreeperEntities.CRYSTAL_SPEAR.get(), level);
        Vec3 ground = Aftermath.floor(level, at);
        spear.snapTo(ground.x, ground.y, ground.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
        spear.owner = owner;
        spear.damage = damage;
        level.addFreshEntity(spear);
        return spear;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        int age = this.tickCount;
        if (age < WARNS && age % 3 == 1) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()), this.getX(), this.getY() + 0.1, this.getZ(), 5, 0.3, 0.05, 0.3, 0.05);
        }
        if (age == WARNS) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.3f, 0.6f + level.getRandom().nextFloat() * 0.25f);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.AMETHYST_BLOCK.defaultBlockState()), this.getX(), this.getY() + 0.5, this.getZ(), 22, 0.35, 0.5, 0.35, 0.12);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), this.position()).inflate(0.85, 0.0, 0.85).expandTowards(0.0, 1.9, 0.0),
                    e -> e.isAlive() && !(e instanceof Enemy) && Fight.valid(e) != null && (this.owner == null || !this.owner.isAlliedTo(e)))) {
                if (victim.hurtServer(level, this.owner == null ? this.damageSources().magic() : this.damageSources().indirectMagic(this, this.owner), this.damage)) {
                    double hold = 1.0 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
                    victim.push(0.0, 0.5 * Math.max(0.0, hold), 0.0);
                    victim.needsSync = true;
                }
            }
        }
        if (age >= WARNS + STANDS + FADES) {
            this.discard();
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
