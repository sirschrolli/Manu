package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import java.util.UUID;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Ein geworfenes Hufeisen (seit 2.0): Es fliegt im Bogen, dreht sich dabei, prallt von Wänden ab und bleibt liegen, wo es hinfällt – oder am Pflock hängen. */
public class HorseshoeEntity extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Boolean> DATA_LIES = SynchedEntityData.defineId(HorseshoeEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_LENT = SynchedEntityData.defineId(HorseshoeEntity.class, EntityDataSerializers.BOOLEAN);
    /** So nah am Pflock bleibt es hängen, und so hoch ist er. */
    private static final double HOOK = 0.42;
    private static final double TALL = 0.95;
    /** So lange (Ticks) bleibt ein geliehenes liegen. */
    private static final int REST = 160;
    private int rest;
    /** Auf der Seite des Spiels: seit wann es liegt (damit es im Bild sanft ausschwingt). */
    public float lain;

    public HorseshoeEntity(EntityType<? extends HorseshoeEntity> type, Level level) {
        super(type, level);
    }

    HorseshoeEntity(ServerLevel level, ServerPlayer owner, ItemStack stack, boolean lent) {
        super(Fairground.THROWN_HORSESHOE.get(), owner, level, stack);
        this.entityData.set(DATA_LENT, lent);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LIES, false);
        builder.define(DATA_LENT, false);
    }

    @Override
    protected Item getDefaultItem() {
        return Fairground.HORSESHOE.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.05;
    }

    public boolean lies() {
        return this.entityData.get(DATA_LIES);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return false;
    }

    @Override
    public void tick() {
        if (this.lies()) {
            this.baseTick();
            this.setOldPosAndRot();
            this.lain++;
            if (this.level() instanceof ServerLevel level && ++this.rest > REST) {
                level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.1, this.getZ(), 3, 0.1, 0.05, 0.1, 0.01);
                this.discard();
            }
            return;
        }
        Vec3 before = this.position();
        super.tick();
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved() || this.lies()) {
            return;
        }
        // der Pflock: Wer daran vorbeikommt, hängt
        UUID owner = this.getOwner() == null ? null : this.getOwner().getUUID();
        Vec3 stake = owner == null || !this.entityData.get(DATA_LENT) ? null : Fairs.stake(owner);
        if (stake != null) {
            Vec3 way = this.position().subtract(before);
            for (int i = 1; i <= 4; i++) {
                Vec3 at = before.add(way.scale(i / 4.0));
                if (at.y > stake.y - 0.1 && at.y < stake.y + TALL && Math.hypot(at.x - stake.x, at.z - stake.z) < HOOK) {
                    this.stay(level, new Vec3(stake.x + (at.x - stake.x) * 0.3, stake.y + 0.06, stake.z + (at.z - stake.z) * 0.3));
                    return;
                }
            }
        }
        if (this.tickCount > 200) {
            this.stay(level, this.position());
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (hit.getDirection() == net.minecraft.core.Direction.UP) {
            Vec3 at = hit.getLocation();
            BlockState ground = level.getBlockState(hit.getBlockPos());
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.05, at.z, 6, 0.12, 0.02, 0.12, 0.05);
            // es rutscht noch ein Stück
            Vec3 on = this.getDeltaMovement().multiply(0.5, 0.0, 0.5);
            Vec3 further = at.add(on);
            boolean free = level.noCollision(this, this.getBoundingBox().move(further.subtract(this.position())).move(0.0, 0.05, 0.0));
            this.stay(level, new Vec3(free ? further.x : at.x, at.y + 0.03, free ? further.z : at.z));
            return;
        }
        // an einer Wand prallt es ab
        Vec3 v = this.getDeltaMovement();
        Vec3 normal = hit.getDirection().getUnitVec3();
        this.setDeltaMovement(v.subtract(normal.scale(2.0 * v.dot(normal))).scale(0.3));
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.8f, 1.2f);
    }

    private void stay(ServerLevel level, Vec3 at) {
        this.setPos(at);
        this.setDeltaMovement(Vec3.ZERO);
        this.entityData.set(DATA_LIES, true);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_FALL, SoundSource.PLAYERS, 1.0f, 1.1f);
        if (!this.entityData.get(DATA_LENT)) {
            // ein eigenes: aufheben und noch einmal
            if (!(this.getOwner() instanceof ServerPlayer player) || !player.hasInfiniteMaterials()) {
                ItemEntity drop = new ItemEntity(level, at.x, at.y, at.z, this.getItem().copyWithCount(1));
                drop.setDeltaMovement(Vec3.ZERO);
                level.addFreshEntity(drop);
            }
            this.discard();
        } else if (this.getOwner() != null) {
            Fairs.landed(level, this.getOwner().getUUID(), at);
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
