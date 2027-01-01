package io.github.sirschrolli.kingdomsatwar.festival.crown;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.network.CrownTunePayload;
import io.github.sirschrolli.kingdomsatwar.registry.Crowning;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.List;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Feuerwerk (seit 2.0): Es steht unsichtbar auf dem Platz, von dem aus man zusieht, und verrät jedem Spiel nur, welcher {@link SkyPlan Plan} seit wann läuft – den Himmel malt jedes
 * selbst ({@code SkyShowRenderer}). Nicht gespeichert: Nach einem Neustart ist der Himmel wieder dunkel.
 */
public class SkyShowEntity extends Entity {
    private static final EntityDataAccessor<Byte> DATA_PLAN = SynchedEntityData.defineId(SkyShowEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_SEED = SynchedEntityData.defineId(SkyShowEntity.class, EntityDataSerializers.INT);
    /** Der erste Ton (Spielzeit der Welt). */
    private static final EntityDataAccessor<Long> DATA_START = SynchedEntityData.defineId(SkyShowEntity.class, EntityDataSerializers.LONG);
    /** Wohin man schauen muss. */
    private static final EntityDataAccessor<Float> DATA_TURN = SynchedEntityData.defineId(SkyShowEntity.class, EntityDataSerializers.FLOAT);
    /** So weit (Blöcke) hört man die Musik dazu. */
    private static final double HEARD = 120.0;

    private @Nullable List<SkyPlan.Shell> shells;
    private int of = -1;
    /** Bis hierher (Ticks) hat dieses Spiel schon alles gehört. */
    private int heard = Integer.MIN_VALUE;

    public SkyShowEntity(EntityType<? extends SkyShowEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_PLAN, (byte) 0);
        builder.define(DATA_SEED, 0);
        builder.define(DATA_START, Long.MAX_VALUE / 4);
        builder.define(DATA_TURN, 0.0f);
    }

    /** Zündet ein Feuerwerk: {@code at} ist der Platz, von dem aus man zusieht, {@code yaw} die Richtung, in der es aufgeht, {@code delay} die Ticks bis zum ersten Ton. */
    public static SkyShowEntity launch(ServerLevel level, Vec3 at, float yaw, int plan, int delay) {
        SkyShowEntity show = new SkyShowEntity(Crowning.SKY_SHOW.get(), level);
        show.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        show.entityData.set(DATA_PLAN, (byte) plan);
        show.entityData.set(DATA_SEED, level.getRandom().nextInt());
        show.entityData.set(DATA_START, level.getGameTime() + delay);
        show.entityData.set(DATA_TURN, yaw);
        level.addFreshEntity(show);
        return show;
    }

    public int plan() {
        return this.entityData.get(DATA_PLAN);
    }

    public int seed() {
        return this.entityData.get(DATA_SEED);
    }

    public float turn() {
        return this.entityData.get(DATA_TURN);
    }

    /** Ticks seit dem ersten Ton (vorher negativ). */
    public double age(float partial) {
        return this.level().getGameTime() - this.entityData.get(DATA_START) + partial;
    }

    public List<SkyPlan.Shell> shells() {
        int now = this.seed() * 31 + this.plan();
        if (this.shells == null || this.of != now) {
            this.of = now;
            this.shells = SkyPlan.of(this.plan(), this.seed());
        }
        return this.shells;
    }

    /** Ein Ort des Plans in der Welt. */
    public Vec3 world(double x, double y, double z) {
        double yaw = Math.toRadians(this.turn());
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        return this.position().add(-sin * z - cos * x, y, cos * z - sin * x);
    }

    @Override
    public void tick() {
        super.tick();
        int age = (int) Math.floor(this.age(0.0f));
        if (this.level() instanceof ServerLevel level) {
            if (age == -2 && this.plan() == SkyPlan.CORONATION) {
                CrownTunePayload.play(level, this.position(), CrownTunePayload.NIGHT, HEARD);
            }
            if (age > SkyPlan.length(this.plan()) || age < -2400) {
                this.discard();
            }
            return;
        }
        if (this.heard == Integer.MIN_VALUE) {
            this.heard = age;
        }
        if (age > this.heard) {
            if (age - this.heard < 20) {
                this.sounds(this.heard, age);
            }
            this.heard = age;
        }
    }

    /** Was zwischen diesen beiden Zeiten zu hören ist (nur im Spiel, nicht auf dem Server). */
    private void sounds(int from, int to) {
        int plan = this.plan();
        if (plan == SkyPlan.FOUNTAIN) {
            if (from < 0 && to >= 0) {
                this.play(SoundEvents.FIREWORK_ROCKET_LAUNCH, this.position().add(0.0, 1.0, 0.0), 0.5f, 1.3f);
            }
            if (to / 30 != from / 30 && to > 0 && to < SkyPlan.FOUNTAIN_TICKS - 30) {
                this.play(SoundEvents.FIREWORK_ROCKET_TWINKLE, this.position().add(0.0, 2.0, 0.0), 0.35f, 1.25f);
            }
            return;
        }
        boolean music = plan == SkyPlan.CORONATION;
        int rising = 0;
        int bursting = 0;
        for (SkyPlan.Shell shell : this.shells()) {
            if (shell.launch() > from && shell.launch() <= to && rising++ < 2) {
                this.play(SoundEvents.FIREWORK_ROCKET_LAUNCH, this.world(shell.fromX(), 3.0, shell.fromZ()), music ? 1.1f : 1.6f, 0.85f + (shell.seed() & 15) / 60.0f);
            }
            if (shell.burst() > from && shell.burst() <= to && bursting++ < 3) {
                Vec3 at = this.world(shell.x(), shell.y(), shell.z());
                boolean big = shell.size() > 0.9f;
                this.play(big ? SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR : SoundEvents.FIREWORK_ROCKET_BLAST_FAR, at, music ? 2.6f : 3.4f, 0.72f + (shell.seed() >> 4 & 15) / 55.0f);
                if (shell.kind() == SkyPlan.Burst.CRACKLE || shell.kind() == SkyPlan.Burst.BROCADE) {
                    this.level().playLocalSound(at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_TWINKLE_FAR, SoundSource.AMBIENT, music ? 2.4f : 3.0f, 1.0f, false);
                }
            }
        }
        if (music) {
            for (int roar : new int[] {SkyPlan.DRAGON_FROM + 26, SkyPlan.DRAGON_FROM + 128}) {
                if (roar > from && roar <= to) {
                    float[] at = new float[3];
                    SkyPlan.dragon(roar, at);
                    this.play(ModSounds.dragon(DragonType.FIRE).roar(), this.world(at[0], at[1], at[2]), 2.4f, 0.8f);
                }
            }
        }
    }

    private void play(SoundEvent sound, Vec3 at, float volume, float pitch) {
        this.level().playLocalSound(at.x, at.y, at.z, sound, SoundSource.AMBIENT, volume, Mth.clamp(pitch, 0.5f, 2.0f), false);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 200.0 * 200.0;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
