package io.github.sirschrolli.kingdomsatwar.entity.dungeon;

import io.github.sirschrolli.kingdomsatwar.entity.boss.BossFx;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Manuels Zwanzigseiter (seit 3.2.8): Er fliegt im Bogen, springt zweimal auf und bleibt liegen – dann zeigt er seine Zahl über sich.
 * Je höher die Zahl, desto weiter und härter platzt er; eine 20 ist <b>kritisch</b> (ein großer Feuerkreis), eine 1 ein <b>Patzer</b>:
 * Der Würfel zerfällt, und Manuel ist eine Weile verwundbar.
 */
public class MasterDieEntity extends Entity {
    public static final double GRAVITY = 0.06;
    /** So lange zeigt er seine Zahl, bevor er platzt. */
    public static final int SHOW = 16;

    private static final EntityDataAccessor<Integer> DATA_ROLL = SynchedEntityData.defineId(MasterDieEntity.class, EntityDataSerializers.INT);

    private @Nullable UUID ownerId;
    private boolean lucky;
    private int bounces;
    private int rolledAt = -1;
    /** Im Client: wann die Zahl fiel (danach liegt er still und glüht bis zum Platzen auf). */
    public int clientRolledAt = -1;

    public MasterDieEntity(EntityType<? extends MasterDieEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ROLL, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ROLL.equals(key) && this.roll() > 0 && this.clientRolledAt < 0) {
            this.clientRolledAt = this.tickCount;
        }
    }

    /** Was er zeigt (0: er rollt noch). */
    public int roll() {
        return this.entityData.get(DATA_ROLL);
    }

    /** Geworfen von {@code owner} – von {@code from} im Bogen nach {@code to}; {@code lucky}: unter der Natürlichen Zwanzig (mindestens 10). */
    public void launch(DungeonMasterEntity owner, Vec3 from, Vec3 to, boolean lucky) {
        this.ownerId = owner.getUUID();
        this.lucky = lucky;
        this.setPos(from.x, from.y, from.z);
        Vec3 d = to.subtract(from);
        double flat = Math.sqrt(d.x * d.x + d.z * d.z);
        double time = Math.max(12.0, Math.min(30.0, flat / 0.75));
        this.setDeltaMovement(d.x / time, (d.y + 0.5 * GRAVITY * time * time) / time, d.z / time);
    }

    private @Nullable DungeonMasterEntity owner(ServerLevel level) {
        return this.ownerId != null && level.getEntity(this.ownerId) instanceof DungeonMasterEntity m && m.isAlive() ? m : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            if (this.roll() == 0 && this.random.nextInt(2) == 0) {
                this.level().addParticle(DungeonMasterEntity.VIOLET, this.getX(), this.getY() + 0.3, this.getZ(), 0.0, 0.0, 0.0);
            }
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        DungeonMasterEntity owner = this.owner(level);
        if (owner == null || this.tickCount > 120) {
            level.sendParticles(DungeonMasterEntity.SMOKE, this.getX(), this.getY() + 0.3, this.getZ(), 10, 0.2, 0.2, 0.2, 0.01);
            this.discard();
            return;
        }
        if (this.roll() == 0) {
            this.fly(level, owner);
            return;
        }
        if (this.tickCount - this.rolledAt >= SHOW) {
            this.burst(level, owner);
        }
    }

    /** Im Flug: Schwerkraft, aufspringen, liegen bleiben (oder an einem Spieler hängen bleiben) – dann würfeln. */
    private void fly(ServerLevel level, DungeonMasterEntity owner) {
        Vec3 v = this.getDeltaMovement().add(0.0, -GRAVITY, 0.0);
        this.setDeltaMovement(v);
        this.move(MoverType.SELF, v);
        boolean touched = !level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.3), owner::hittable).isEmpty();
        if (this.onGround() || this.horizontalCollision) {
            this.bounces++;
            DungeonMasterEntity.clatter(level, this.position(), 0.8f);
            this.setDeltaMovement(v.x * 0.6, Math.abs(v.y) * 0.42, v.z * 0.6);
        }
        if (touched || this.bounces >= 2 || this.tickCount > 70) {
            int roll = 1 + this.random.nextInt(20);
            if (this.lucky) {
                roll = Math.max(roll, 10);
            }
            this.entityData.set(DATA_ROLL, roll);
            this.rolledAt = this.tickCount;
            this.setDeltaMovement(Vec3.ZERO);
            ChatFormatting color = roll == 20 ? ChatFormatting.GOLD : roll == 1 ? ChatFormatting.GRAY : roll >= 15 ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE;
            this.setCustomName(Component.literal(String.valueOf(roll)).withStyle(color, ChatFormatting.BOLD));
            this.setCustomNameVisible(true);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.HOSTILE, 1.0f,
                    0.5f + roll * 0.05f);
        }
    }

    /** Die Zahl ist gefallen: platzen (oder zerfallen). */
    private void burst(ServerLevel level, DungeonMasterEntity owner) {
        int roll = this.roll();
        Vec3 c = this.position();
        if (roll <= 1) {
            level.sendParticles(DungeonMasterEntity.SMOKE, c.x, c.y + 0.3, c.z, 30, 0.3, 0.3, 0.3, 0.02);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 1.0f, 0.7f);
            owner.fumbled(level);
            this.discard();
            return;
        }
        boolean crit = roll >= 20;
        double radius = crit ? 5.0 : 1.8 + roll * 0.12;
        float damage = crit ? 18.0f : 3.0f + roll * 0.55f;
        level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.4, c.z, crit ? 6 : 2, radius * 0.3, 0.2, radius * 0.3, 0.0);
        BossFx.ring(level, DungeonMasterEntity.VIOLET, c, radius, (int) (radius * 10), 0.15);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, crit ? 2.0f : 1.0f, crit ? 0.7f : 1.2f);
        if (crit) {
            BossFx.ring(level, ParticleTypes.FLAME, c, radius, 60, 0.2);
            BossFx.ring(level, DungeonMasterEntity.GOLD, c, radius * 0.6, 40, 0.3);
            level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.HOSTILE, 2.0f, 0.6f);
            owner.say(level, Component.translatable("message.kingdomsatwar.dungeon_master.crit"));
        }
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(radius, 2.0, radius), owner::hittable)) {
            // (gemessen bis zum nächsten Punkt des Getroffenen: ein Würfel, der ihm auf dem Kopf liegt, trifft ihn voll)
            double d2 = victim.getBoundingBox().distanceToSqr(c);
            if (d2 > radius * radius) {
                continue;
            }
            float falloff = (float) (1.0 - 0.5 * Math.sqrt(d2) / radius);
            if (victim.hurtServer(level, owner.damageSources().indirectMagic(this, owner), damage * falloff)) {
                DungeonMasterEntity.push(victim, victim.position().subtract(c).multiply(1.0, 0.0, 1.0).normalize().scale(0.6).add(0.0, 0.35, 0.0));
                if (crit) {
                    victim.igniteForSeconds(4.0f);
                }
            }
        }
        this.discard();
    }

    /** Für die Vorführung: liegt da und zeigt {@code roll}. */
    public void showRoll(int roll) {
        this.entityData.set(DATA_ROLL, roll);
        this.rolledAt = Integer.MAX_VALUE / 2;
        this.setCustomName(Component.literal(String.valueOf(roll)).withStyle(roll == 20 ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE,
                ChatFormatting.BOLD));
        this.setCustomNameVisible(true);
    }

    public static MasterDieEntity create(Level level) {
        return new MasterDieEntity(ModEntities.MASTER_DIE.get(), level);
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
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(Entity entity) {
    }
}
