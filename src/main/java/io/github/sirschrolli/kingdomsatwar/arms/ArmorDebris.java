package io.github.sirschrolli.kingdomsatwar.arms;

import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;

import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein abgeplatztes Stück Rüstung (seit 2.0): Helm, Schulterstück, Schild. Es gibt es nur auf dem Bildschirm (der Server weiß nichts davon) – es fliegt davon,
 * überschlägt sich, prallt klirrend auf, bleibt kurz liegen und versinkt.
 */
public class ArmorDebris extends Entity {
    public static final int LIFE = 120;
    public static final int SINKS = 20;
    private static final double GRAVITY = 0.055;

    /** Was zu sehen ist – das weiß nur die Spielseite ({@code client.arms.DebrisRenderer}). */
    public @Nullable Object look;
    public float size = 1.0f;
    private float spin;
    private float spinO;
    private float turning;
    private int bounces;
    private boolean lies;

    public ArmorDebris(EntityType<? extends ArmorDebris> type, Level level) {
        super(type, level);
    }

    public void fly(Vec3 at, Vec3 speed, float turning) {
        this.setPos(at.x, at.y, at.z);
        this.setDeltaMovement(speed);
        this.turning = turning;
        this.setYRot(this.random.nextFloat() * 360.0f);
        this.setOldPosAndRot();
    }

    /** Wie weit es sich schon überschlagen hat (Grad). */
    public float spin(float partial) {
        return this.spinO + (this.spin - this.spinO) * partial;
    }

    public boolean lies() {
        return this.lies;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() || this.tickCount > LIFE) {
            this.discard();
            return;
        }
        this.spinO = this.spin;
        if (this.lies) {
            return;
        }
        Vec3 before = this.getDeltaMovement().add(0.0, this.isInWater() ? -0.01 : -GRAVITY, 0.0);
        this.setDeltaMovement(before);
        this.move(MoverType.SELF, before);
        this.spin += this.turning;
        if (this.onGround()) {
            if (before.y < -0.13 && this.bounces < 3) {
                this.bounces++;
                this.setDeltaMovement(before.x * 0.55, -before.y * 0.38, before.z * 0.55);
                this.turning *= 0.6f;
                this.level().playLocalSound(this.getX(), this.getY(), this.getZ(), ModSounds.ARMOR_CLATTER.get(), SoundSource.NEUTRAL, 0.6f / this.bounces, 0.9f + this.random.nextFloat() * 0.25f, false);
            } else {
                this.lies = true;
                this.setDeltaMovement(Vec3.ZERO);
            }
        } else {
            Vec3 after = this.getDeltaMovement();
            this.setDeltaMovement(after.x * 0.98, after.y * 0.98, after.z * 0.98);
        }
    }

    /** Es lebt nur auf diesem Bildschirm: Er allein rechnet, wohin es fliegt. */
    @Override
    protected boolean isLocalClientAuthoritative() {
        return true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
