package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SilkWalker;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Die Herren des Spinnennests (seit 3.3.4) – der Spinnenritter und die Spinnenkönigin. Wie die Herren des Sandgrabs ({@link TombBossEntity}:
 * der Client erfährt, welche Kunst gerade läuft und wann zugeschlagen wird); dazu halten sie Netze nicht auf, und um sie treiben
 * Seidenfäden.
 */
public abstract class NestBossEntity extends TombBossEntity implements SpiderBoss, SilkWalker {
    protected NestBossEntity(EntityType<? extends NestBossEntity> type, Level level, BossEvent.BossBarColor color) {
        super(type, level, color);
    }

    @Override
    public float swingTicks(float partialTick) {
        return this.swingAnimation.isStarted() ? this.swingAnimation.getTimeInMillis(this.tickCount + partialTick) / 50.0f : -1.0f;
    }

    @Override
    public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) {
        // (Spinnen schadet kein Gift)
        return !effect.is(net.minecraft.world.effect.MobEffects.POISON) && super.canBeAffected(effect);
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 speedMultiplier) {
        // (Netze halten keine Spinne)
        if (!state.is(Blocks.COBWEB)) {
            super.makeStuckInBlock(state, speedMultiplier);
        }
    }

    @Override
    public void tick() {
        super.tick();
        // wach schweben Seidenfäden von ihr herab
        if (this.level().isClientSide() && this.isAwake() && this.random.nextInt(4) == 0) {
            this.level().addParticle(ParticleTypes.ITEM_COBWEB, this.getRandomX(1.0), this.getY(0.3 + this.random.nextDouble() * 0.7),
                    this.getRandomZ(1.0), 0.0, -0.01, 0.0);
        }
    }
}
