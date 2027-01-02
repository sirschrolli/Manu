package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** Eine geworfene Rauchkugel (seit 2.0): Wo sie aufschlägt, platzt sie ({@link Smoke}). Sie tut niemandem weh. */
public class SmokeBallEntity extends ThrowableItemProjectile {
    public SmokeBallEntity(EntityType<? extends SmokeBallEntity> type, Level level) {
        super(type, level);
    }

    SmokeBallEntity(ServerLevel level, LivingEntity owner, ItemStack stack) {
        super(MagpieGuild.THROWN_SMOKE_BALL.get(), owner, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return MagpieGuild.SMOKE_BALL.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.045;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.15, this.getZ(), 0.0, 0.01, 0.0);
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (this.level() instanceof ServerLevel level && !this.isRemoved()) {
            Smoke.burst(level, hit.getLocation());
            this.discard();
        }
    }
}
