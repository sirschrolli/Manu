package io.github.sirschrolli.kingdomsatwar.entity.hunt;

import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Geisterreiter der Wilden Jagd (3.5.2): Er reitet im Zug hinter dem Wilden Jäger; auf der Jagd umkreist er das Wild und stürzt
 * von Zeit zu Zeit mit gesenktem Spieß herab (ein Lichtstrahl zeigt vorher die Bahn). Ohne seinen Herrn hält ihn nichts – zieht die
 * Jagd davon oder fällt der Jäger, verblasst er. Keine Beute, keine Erfahrung.
 */
public class GhostRiderEntity extends SpectralRider {
    public static final float DIVE_DAMAGE = 6.0f;
    public static final int DIVE_WINDUP = 12;
    public static final int DIVE_TICKS = 16;

    private @Nullable UUID leader;
    private int slot;
    private int missing;
    private int nextDive = 70;
    private int diveT = -1;
    private Vec3 diveAim = Vec3.ZERO;
    private Vec3 diveDir = Vec3.ZERO;
    private final Set<UUID> hit = new HashSet<>();

    public GhostRiderEntity(EntityType<? extends GhostRiderEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }

    /** Er reitet im Gefolge dieses Jägers (an dieser Stelle im Zug). */
    public void follow(WildHuntsmanEntity huntsman, int slot) {
        this.leader = huntsman.getUUID();
        this.slot = slot;
    }

    private @Nullable WildHuntsmanEntity leader(ServerLevel level) {
        return this.leader != null && level.getEntity(this.leader) instanceof WildHuntsmanEntity h ? h : null;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.tickLeaving(level)) {
            return;
        }
        WildHuntsmanEntity boss = this.leader(level);
        if (boss == null || boss.isLeavingHunt() || this.fromDisk) {
            if (boss != null || this.fromDisk || ++this.missing > 20) {
                this.beginLeaving();
            }
            this.setDeltaMovement(this.getDeltaMovement().scale(0.8));
            return;
        }
        this.missing = 0;
        LivingEntity prey = boss.phase() == WildHuntsmanEntity.PHASE_HUNT ? boss.quarry(level) : null;
        if (prey == null) {
            this.diveT = -1;
            this.setRiderPose(POSE_NONE);
            Spectral.steer(this, boss.formation(this.slot, false), 0.8, 0.3);
            Spectral.faceYaw(this, Mth.approachDegrees(this.getYRot(), boss.getYRot(), 10.0f));
            return;
        }
        this.setTarget(prey);
        if (this.diveT >= 0) {
            this.tickDive(level, prey);
            return;
        }
        float angle = this.tickCount * 0.05f + this.slot * 2.1f + this.getId();
        double r = 7.0 + this.slot * 1.5;
        Vec3 ring = prey.position().add(Mth.cos(angle) * r, 4.5 + this.slot, Mth.sin(angle) * r);
        Spectral.steer(this, Spectral.above(level, ring, 4.0), 0.55, 0.2);
        Spectral.faceMotion(this);
        if (--this.nextDive <= 0 && Spectral.underSky(prey) && this.distanceTo(prey) < 26.0) {
            this.startDive(level, prey);
        }
    }

    /** Er setzt zum Sturz an: der Spieß senkt sich, ein Lichtstrahl zeigt die Bahn. */
    private void startDive(ServerLevel level, LivingEntity prey) {
        this.diveT = 0;
        this.hit.clear();
        this.setRiderPose(POSE_CHARGE);
        this.diveAim = prey.position().add(0.0, prey.getBbHeight() * 0.5, 0.0);
        Vec3 from = this.position().add(0.0, 1.0, 0.0);
        Vec3 dir = this.diveAim.subtract(from).normalize();
        SpellFxEntity.create(level, SpellFxEntity.Kind.BEAM, from, null, WildHuntsmanEntity.COLOR, DIVE_WINDUP, 0.22f)
                .end(this.diveAim.add(dir.scale(5.0))).spawn();
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.HORSE_ANGRY, SoundSource.HOSTILE, 1.4f, 0.7f);
    }

    private void tickDive(ServerLevel level, LivingEntity prey) {
        int t = this.diveT++;
        if (t < DIVE_WINDUP) {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.7));
            Spectral.faceTowards(this, this.diveAim, 30.0f);
            return;
        }
        if (t == DIVE_WINDUP) {
            this.diveDir = this.diveAim.subtract(this.position().add(0.0, 1.0, 0.0)).normalize();
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.WILD_HUNT_CHARGE.get(), SoundSource.HOSTILE, 1.8f, 1.15f);
        }
        if (t < DIVE_WINDUP + DIVE_TICKS) {
            this.setDeltaMovement(this.diveDir.scale(1.1));
            Spectral.faceMotion(this);
            this.sweep(level, this.hit, 1.2, DIVE_DAMAGE, 0.9);
            return;
        }
        this.diveT = -1;
        this.setRiderPose(POSE_NONE);
        this.nextDive = 90 + this.random.nextInt(60);
    }

    @Override
    public boolean removeWhenFarAway(double distanceSqr) {
        return true;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Slot", this.slot);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.slot = input.getIntOr("Slot", 0);
    }

    @Override
    public float getVoicePitch() {
        return 1.15f + (this.random.nextFloat() - 0.5f) * 0.1f;
    }
}
