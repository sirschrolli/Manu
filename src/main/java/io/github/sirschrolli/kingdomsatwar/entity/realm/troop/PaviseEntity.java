package io.github.sirschrolli.kingdomsatwar.entity.realm.troop;

import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.TroopEntities;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Setzschild eines Armbrustschützen (seit 2.0): Er steht im Boden und fängt Pfeile und Schläge ab, bis er zerbricht. Zieht sein Besitzer
 * weiter, nimmt er ihn mit; ist der gefallen, kippt der Schild nach einer Weile um.
 */
public class PaviseEntity extends Entity {
    private static final EntityDataAccessor<String> DATA_REALM = SynchedEntityData.defineId(PaviseEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_SHAKE = SynchedEntityData.defineId(PaviseEntity.class, EntityDataSerializers.INT);
    public static final float HEALTH = 36.0f;
    private float health = HEALTH;
    private @Nullable UUID owner;
    private int alone;

    public PaviseEntity(EntityType<? extends PaviseEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    public static PaviseEntity plant(ServerLevel level, RealmWarriorEntity owner, Vec3 at) {
        PaviseEntity pavise = new PaviseEntity(TroopEntities.PAVISE.get(), level);
        pavise.snapTo(at.x, at.y, at.z, owner.getYRot(), 0.0f);
        pavise.owner = owner.getUUID();
        pavise.entityData.set(DATA_REALM, owner.realm().id());
        level.addFreshEntity(pavise);
        return pavise;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_REALM, Realm.EISENMARK.id());
        builder.define(DATA_SHAKE, 0);
    }

    public Realm realm() {
        return Realm.byId(this.entityData.get(DATA_REALM));
    }

    /** Wie stark er noch von einem Treffer wackelt (0 bis 1). */
    public float shake(float partialTicks) {
        return Math.max(0.0f, this.entityData.get(DATA_SHAKE) - partialTicks) / 8.0f;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        int shake = this.entityData.get(DATA_SHAKE);
        if (shake > 0) {
            this.entityData.set(DATA_SHAKE, shake - 1);
        }
        if (!this.onGround()) {
            this.setDeltaMovement(0.0, Math.max(-0.8, this.getDeltaMovement().y - 0.06), 0.0);
            this.move(net.minecraft.world.entity.MoverType.SELF, this.getDeltaMovement());
        }
        if (this.tickCount % 20 == 0) {
            boolean there = this.owner != null && level.getEntity(this.owner) instanceof LivingEntity man && man.isAlive() && man.distanceToSqr(this) < 12.0 * 12.0;
            this.alone = there ? 0 : this.alone + 1;
            if (this.alone > 20) {
                this.splinter(level);
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isRemoved() || source.getEntity() instanceof RealmWarriorEntity warrior && warrior.realm() == this.realm()) {
            return false;
        }
        this.health -= source.getDirectEntity() instanceof Projectile ? Math.min(3.0f, amount * 0.35f) : amount;
        this.entityData.set(DATA_SHAKE, 8);
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 0.9f, 0.7f);
        if (this.health <= 0.0f) {
            this.splinter(level);
        }
        return true;
    }

    private void splinter(ServerLevel level) {
        level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SHIELD_BREAK, SoundSource.HOSTILE, 1.0f, 0.8f);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.OAK_PLANKS), this.getX(), this.getY() + 0.8, this.getZ(), 24, 0.3, 0.5, 0.3, 0.08);
        this.discard();
    }

    /** Er steht im Weg: Man läuft nicht hindurch, und Pfeile bleiben darin stecken. */
    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return !(other instanceof RealmWarriorEntity warrior && warrior.realm() == this.realm());
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.health = input.getFloatOr("Health", HEALTH);
        this.entityData.set(DATA_REALM, input.getStringOr("Realm", Realm.EISENMARK.id()));
        this.owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putFloat("Health", this.health);
        output.putString("Realm", this.realm().id());
        output.storeNullable("Owner", UUIDUtil.CODEC, this.owner);
    }
}
