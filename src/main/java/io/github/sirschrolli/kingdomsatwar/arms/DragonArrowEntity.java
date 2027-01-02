package io.github.sirschrolli.kingdomsatwar.arms;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.registry.HeroArms;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Ein Drachenpfeil (seit 2.0), von einem Bogen aus Drachenknochen geschossen: zieht eine Spur seines Elements und bringt dessen Kraft ins Ziel. */
public class DragonArrowEntity extends AbstractArrow {
    private static final EntityDataAccessor<Byte> DATA_TYPE = SynchedEntityData.defineId(DragonArrowEntity.class, EntityDataSerializers.BYTE);

    public DragonArrowEntity(EntityType<? extends DragonArrowEntity> type, Level level) {
        super(type, level);
    }

    public DragonArrowEntity(Level level, LivingEntity owner, ItemStack pickup, @Nullable ItemStack weapon, DragonType type) {
        super(HeroArms.DRAGON_ARROW.get(), owner, level, pickup, weapon);
        this.entityData.set(DATA_TYPE, (byte) type.ordinal());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TYPE, (byte) 0);
    }

    public DragonType dragon() {
        DragonType[] all = DragonType.values();
        return all[Math.floorMod(this.entityData.get(DATA_TYPE), all.length)];
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.ARROW);
    }

    @Override
    public void tick() {
        super.tick();
        Level level = this.level();
        if (this.isInGround() || !level.isClientSide()) {
            return;
        }
        Vec3 v = this.getDeltaMovement();
        DragonType type = this.dragon();
        for (int i = 0; i < 5; i++) {
            double f = i / 5.0;
            level.addParticle(new DustParticleOptions(Dragonbone.glow(type), 1.15f), this.getX() - v.x * f, this.getY() - v.y * f, this.getZ() - v.z * f, 0.0, 0.0, 0.0);
        }
        for (int i = 0; i < 2; i++) {
            level.addParticle(Dragonbone.trail(type), this.getX() - v.x * 0.5 * i, this.getY() - v.y * 0.5 * i, this.getZ() - v.z * 0.5 * i, v.x * 0.05, v.y * 0.05 + 0.01, v.z * 0.05);
        }
    }

    @Override
    protected void doPostHurtEffects(LivingEntity target) {
        super.doPostHurtEffects(target);
        if (this.level() instanceof ServerLevel level && this.getOwner() instanceof LivingEntity owner) {
            Dragonbone.strike(level, this.dragon(), target, owner, this.position().subtract(this.getDeltaMovement()));
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putByte("Dragon", this.entityData.get(DATA_TYPE));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_TYPE, input.getByteOr("Dragon", (byte) 0));
    }
}
