package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Die Herren des Sandgrabs (seit 3.3.3) – der Schakalwächter und der Sandpharao: Mini-Bosse mit eigenem Modell. Was das Modell zeigen
 * soll, erfährt der Client so: welcher besondere Angriff gerade läuft (die Nummer in der Liste seiner Künste, 0 für keinen; der Client
 * merkt sich, seit wann) und der gewöhnliche Hieb (ein Ereignis).
 */
public abstract class TombBossEntity extends RealmBossEntity {
    public static final byte EVENT_SWING = 60;
    private static final EntityDataAccessor<Byte> DATA_SPECIAL = SynchedEntityData.defineId(TombBossEntity.class, EntityDataSerializers.BYTE);

    public final AnimationState swingAnimation = new AnimationState();
    /** Seit wann (Ticks des Wesens) der laufende besondere Angriff läuft – nur auf dem Client. */
    private int specialSince;

    protected TombBossEntity(EntityType<? extends TombBossEntity> type, Level level, BossEvent.BossBarColor color) {
        super(type, level, color);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SPECIAL, (byte) 0);
    }

    /** Welcher besondere Angriff gerade läuft: 1, 2, … (in der Reihenfolge der Künste) oder 0 für keinen. */
    public int special() {
        return this.entityData.get(DATA_SPECIAL);
    }

    /** Wie lange (Ticks) der laufende besondere Angriff schon läuft (auf dem Client). */
    public float specialTicks(float partialTick) {
        return this.tickCount - this.specialSince + partialTick;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_SPECIAL.equals(key)) {
            this.specialSince = this.tickCount;
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        MiniSpecial current = this.core.current();
        byte index = (byte) (current == null ? 0 : this.core.specials().indexOf(current) + 1);
        if (index != this.entityData.get(DATA_SPECIAL)) {
            this.entityData.set(DATA_SPECIAL, index);
        }
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        level.broadcastEntityEvent(this, EVENT_SWING);
        return super.doHurtTarget(level, target);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_SWING) {
            this.swingAnimation.start(this.tickCount);
        } else {
            super.handleEntityEvent(id);
        }
    }
}
