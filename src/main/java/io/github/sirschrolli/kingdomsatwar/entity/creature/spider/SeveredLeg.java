package io.github.sirschrolli.kingdomsatwar.entity.creature.spider;

import io.github.sirschrolli.kingdomsatwar.registry.SpiderEntities;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Ein Bein, das der Weberknecht zurückgelassen hat (seit 2.0): Es zuckt noch eine Weile vor sich hin. */
public class SeveredLeg extends Entity {
    public static final int LIFE = 160;

    public SeveredLeg(EntityType<? extends SeveredLeg> type, Level level) {
        super(type, level);
    }

    static void drop(ServerLevel level, Entity from, @Nullable LivingEntity by) {
        SeveredLeg leg = new SeveredLeg(SpiderEntities.SEVERED_LEG.get(), level);
        leg.snapTo(from.getX(), from.getY() + from.getBbHeight() * 0.6, from.getZ(), level.getRandom().nextFloat() * 360.0f, 0.0f);
        Vec3 away = by == null ? new Vec3(level.getRandom().nextDouble() - 0.5, 0.0, level.getRandom().nextDouble() - 0.5) : from.position().subtract(by.position()).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() < 1.0e-3 ? new Vec3(0.1, 0.0, 0.0) : away.normalize().yRot((level.getRandom().nextFloat() - 0.5f) * 2.4f).scale(0.2);
        leg.setDeltaMovement(away.x, 0.24, away.z);
        level.addFreshEntity(leg);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 2);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            return;                                                    // wohin es fällt, rechnet allein der Server; bewegt es sich auch auf dem Bildschirm selbst, bricht Minecraft das Spiel ab
        }
        if (!this.onGround() || this.tickCount % 10 == 0) {
            Vec3 speed = this.getDeltaMovement().add(0.0, -0.05, 0.0);
            this.move(MoverType.SELF, speed);
            this.setDeltaMovement(this.onGround() ? new Vec3(speed.x * 0.5, 0.0, speed.z * 0.5) : speed.scale(0.96));
        }
        if (this.tickCount > LIFE) {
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
