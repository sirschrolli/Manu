package io.github.sirschrolli.kingdomsatwar.entity.realm.ruler;

import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.RavenEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Rabe der Herzogin Morwen (seit 2.0): ein echter Vogel, abgerichtet für den Kampf. Er kreist über ihr, stürzt auf ihren Ruf nacheinander
 * auf den Gegner herab, hackt zu und steigt wieder auf. Ein Treffer genügt, ihn zu vertreiben; ist der Kampf vorbei, fliegt er davon.
 */
public class WarRavenEntity extends RavenEntity {
    private static final float PECK = 4.0f;
    private @Nullable UUID lady;
    private @Nullable UUID prey;
    /** So viele Sturzflüge hat er noch vor sich. */
    private int dives;
    private int wait;
    private boolean diving;
    private int leaving;
    private double angle;

    public WarRavenEntity(EntityType<? extends WarRavenEntity> type, Level level) {
        super(type, level);
        this.angle = level.getRandom().nextDouble() * Mth.TWO_PI;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return RavenEntity.createAttributes().add(Attributes.MAX_HEALTH, 4.0).add(Attributes.FOLLOW_RANGE, 40.0);
    }

    /** Auf den Ruf der Herzogin: {@code dives} Sturzflüge auf {@code prey}, der erste nach {@code wait} Ticks. */
    public void send(RealmLordEntity lady, @Nullable LivingEntity prey, int dives, int wait) {
        this.lady = lady.getUUID();
        this.prey = prey == null ? null : prey.getUUID();
        this.dives = dives;
        this.wait = wait;
        this.setFlying(true);
        this.setPersistenceRequired();
    }

    @Override
    protected void registerGoals() {
        // er folgt nur der Herzogin (siehe unten)
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (!this.isFlying()) {
            this.setFlying(true);
        }
        Entity lady = this.lady == null ? null : level.getEntity(this.lady);
        if (this.leaving > 0 || !(lady instanceof RealmLordEntity lord) || !lord.isAlive() || lord.getTarget() == null && this.tickCount > 100) {
            this.leave(level);
            return;
        }
        LivingEntity prey = this.prey != null && level.getEntity(this.prey) instanceof LivingEntity living && living.isAlive() ? living : lord.getTarget();
        if (this.dives > 0 && prey != null && --this.wait <= 0) {
            if (!this.diving) {
                this.diving = true;
                this.playSound(ModSounds.RAVEN_CAW.get(), 1.2f, 0.8f + this.random.nextFloat() * 0.2f);
            }
            Vec3 at = prey.getEyePosition().subtract(0.0, 0.2, 0.0);
            this.flyTo(at.x, at.y, at.z, 2.3);
            if (this.getBoundingBox().inflate(0.45).intersects(prey.getBoundingBox())) {
                if (lord.canStrike(prey) && prey.hurtServer(level, this.damageSources().mobAttack(this), PECK)) {
                    level.sendParticles(ParticleTypes.CRIT, prey.getX(), prey.getEyeY(), prey.getZ(), 5, 0.2, 0.2, 0.2, 0.1);
                }
                Vec3 v = this.getDeltaMovement();
                this.setDeltaMovement(v.x * 0.6, 0.55, v.z * 0.6);
                this.diving = false;
                this.dives--;
                this.wait = 34 + this.random.nextInt(20);
            } else if (this.wait < -70) {
                this.diving = false;
                this.wait = 30;
            }
            return;
        }
        // kreisen: über der Herzogin, jeder auf seiner Bahn
        this.angle += 0.085;
        double r = 2.6 + (this.getId() % 4) * 0.45;
        double h = 3.0 + (this.getId() % 5) * 0.28;
        this.flyTo(lord.getX() + Math.cos(this.angle) * r, lord.getY() + h, lord.getZ() + Math.sin(this.angle) * r, 1.05);
        if (this.dives <= 0 && this.tickCount > 400) {
            this.leave(level);
        }
    }

    /** Er steigt auf und verschwindet. */
    private void leave(ServerLevel level) {
        this.leaving++;
        this.angle += 0.02;
        this.flyTo(this.getX() + Math.cos(this.angle) * 9.0, this.getY() + 7.0, this.getZ() + Math.sin(this.angle) * 9.0, 1.5);
        if (this.leaving > 70 || this.leaving > 12 && (this.horizontalCollision || this.verticalCollision)) {
            level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY(0.5), this.getZ(), 5, 0.15, 0.15, 0.15, 0.01);
            this.discard();
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.FALL)
                || source.getEntity() instanceof RealmLordEntity lord && lord.getUUID().equals(this.lady)) {
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    /** Zähmen lässt er sich nicht. */
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return true;
    }
}
