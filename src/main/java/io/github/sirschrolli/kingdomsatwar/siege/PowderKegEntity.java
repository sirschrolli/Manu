package io.github.sirschrolli.kingdomsatwar.siege;

import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Courage;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Das Pulverfass (seit 2.0, Teil 10): Man stellt es hin, tritt es um und lässt es rollen – bergab und an die Mauer –, zündet die Lunte mit dem Feuerzeug und läuft. Es sprengt Tore
 * auf und Löcher in die Mauern der Reichsburgen ({@link WallCollapse}); Siedlungen bleiben heil. Feuer und andere Fässer zünden es mit.
 */
public class PowderKegEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_FUSE = SynchedEntityData.defineId(PowderKegEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_LIES = SynchedEntityData.defineId(PowderKegEntity.class, EntityDataSerializers.BOOLEAN);

    /** So lange brennt die Lunte (Ticks). */
    public static final int FUSE = 90;
    /** So weit reicht die Druckwelle, so weit fliegen Steine, so viel Schaden in der Mitte. */
    private static final double BLAST = 6.0;
    static final double HOLE = 3.7;
    private static final float DAMAGE = 46.0f;
    private static final double GRAVITY = 0.05;
    private static final double KICK = 0.52;

    private @Nullable UUID owner;
    /** Auf dem Bildschirm: wie weit es gerollt ist (Grad). */
    public float roll;
    public float rollO;

    public PowderKegEntity(EntityType<? extends PowderKegEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_FUSE, -1);
        builder.define(DATA_LIES, false);
    }

    public boolean lit() {
        return this.fuse() >= 0;
    }

    public int fuse() {
        return this.entityData.get(DATA_FUSE);
    }

    /** Liegt es auf der Seite (dann rollt es)? */
    public boolean lies() {
        return this.entityData.get(DATA_LIES);
    }

    public void setOwner(@Nullable Entity owner) {
        this.owner = owner == null ? null : owner.getUUID();
    }

    private @Nullable Entity owner() {
        return this.owner != null && this.level() instanceof ServerLevel level ? level.getEntity(this.owner) : null;
    }

    // =====================================================================================
    // Was man damit macht
    // =====================================================================================

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        ItemStack stack = player.getItemInHand(hand);
        boolean fire = stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE) || stack.is(Items.TORCH) || stack.is(ItemTags.CANDLES);
        if (!fire && hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (this.level() instanceof ServerLevel level) {
            if (fire) {
                if (!this.lit()) {
                    this.setOwner(player);
                    this.light(level, FUSE);
                    if (stack.isDamageableItem()) {
                        stack.hurtAndBreak(1, player, hand);
                    } else if (stack.is(Items.FIRE_CHARGE)) {
                        stack.consume(1, player);
                    }
                }
            } else if (player.isShiftKeyDown() && !this.lit()) {
                ItemStack keg = new ItemStack(ModItems.POWDER_KEG.get());
                if (!player.getInventory().add(keg)) {
                    this.spawnAtLocation(level, keg);
                }
                level.playSound(null, this.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 0.8f);
                this.discard();
            } else {
                this.kick(level, player.getLookAngle());
                if (this.owner == null) {
                    this.setOwner(player);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Ein Tritt: Es kippt um und rollt los (liegt es schon, rollt es weiter). */
    public void kick(ServerLevel level, Vec3 look) {
        Vec3 way = look.multiply(1.0, 0.0, 1.0);
        if (way.lengthSqr() < 1.0e-4) {
            way = Vec3.directionFromRotation(0.0f, this.getYRot());
        }
        way = way.normalize();
        this.entityData.set(DATA_LIES, true);
        this.setYRot((float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG));
        this.setDeltaMovement(way.x * KICK, 0.08, way.z * KICK);
        this.needsSync = true;
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.KEG_KICK.get(), SoundSource.NEUTRAL, 1.0f, 0.95f + this.random.nextFloat() * 0.1f);
    }

    /** Die Lunte brennt. */
    public void light(ServerLevel level, int ticks) {
        int now = this.fuse();
        this.entityData.set(DATA_FUSE, now < 0 ? ticks : Math.min(now, ticks));
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.CANNON_FUSE.get(), SoundSource.NEUTRAL, 1.0f, 0.9f);
    }

    // =====================================================================================
    // Ablauf
    // =====================================================================================

    @Override
    public float maxUpStep() {
        return 0.6f;
    }

    @Override
    public void tick() {
        super.tick();
        this.rollO = this.roll;
        Vec3 v = this.getDeltaMovement();
        if (this.level() instanceof ServerLevel level) {
            this.serverTick(level, v);
        } else {
            Vec3 moved = this.position().subtract(this.xo, this.yo, this.zo);
            Vec3 fwd = Vec3.directionFromRotation(0.0f, this.getYRot());
            this.roll += (float) ((moved.x * fwd.x + moved.z * fwd.z) / 0.36 * Mth.RAD_TO_DEG);
            if (this.lit()) {
                Vec3 at = this.vent();
                this.level().addParticle(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 0.0, 0.02, 0.0);
                this.level().addParticle(ParticleTypes.SMOKE, at.x, at.y + 0.05, at.z, 0.0, 0.05, 0.0);
                if (this.random.nextInt(3) == 0) {
                    this.level().addParticle(ParticleTypes.LAVA, at.x, at.y, at.z, 0.0, 0.0, 0.0);
                }
            }
        }
    }

    /** Wo die Lunte glimmt. */
    private Vec3 vent() {
        if (!this.lies()) {
            return this.position().add(0.0, 1.0, 0.0);
        }
        Vec3 side = Vec3.directionFromRotation(0.0f, this.getYRot() + 90.0f);
        return this.position().add(side.scale(0.52)).add(0.0, 0.42, 0.0);
    }

    private void serverTick(ServerLevel level, Vec3 v) {
        boolean ground = this.onGround();
        boolean lies = this.lies();
        double slow = lies ? ground ? 0.975 : 0.99 : ground ? 0.5 : 0.98;
        Vec3 next = new Vec3(v.x * slow, v.y - GRAVITY, v.z * slow);
        if (this.isInWater()) {
            next = new Vec3(next.x * 0.85, Math.min(0.06, next.y + 0.09), next.z * 0.85);
            if (this.lit()) {
                this.entityData.set(DATA_FUSE, -1);
                level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.8f, 1.2f);
            }
        }
        this.setDeltaMovement(next);
        double fast = next.horizontalDistance();
        this.move(MoverType.SELF, next);
        if (this.horizontalCollision && fast > 0.12) {
            // es prallt gegen die Mauer und bleibt fast liegen
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.25, 1.0, 0.25));
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 1.4f, 0.6f);
        }
        if (lies && ground && fast > 0.08) {
            if (this.tickCount % 17 == 0) {
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.KEG_ROLL.get(), SoundSource.NEUTRAL, (float) Math.min(1.0, 0.35 + fast), 0.85f + (float) fast * 0.4f);
            }
            // wen es umrollt, den stößt es zur Seite
            Vec3 way = next.multiply(1.0, 0.0, 1.0).normalize();
            for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.15), e -> e.isAlive() && !e.getUUID().equals(this.owner))) {
                one.push(way.x * fast * 0.8, 0.18, way.z * fast * 0.8);
                one.needsSync = true;
            }
        }
        if (this.isOnFire() && !this.lit()) {
            this.light(level, 24);
        }
        int fuse = this.fuse();
        if (fuse >= 0) {
            if (fuse == 0) {
                this.explode(level);
                return;
            }
            this.entityData.set(DATA_FUSE, fuse - 1);
            if (fuse % 20 == 0 && fuse > 0) {
                level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.CANNON_FUSE.get(), SoundSource.NEUTRAL, 1.0f, 1.0f + 0.2f * (1.0f - fuse / (float) FUSE));
            }
        }
        if (this.getY() < level.getMinY() - 32) {
            this.discard();
        }
    }

    // =====================================================================================
    // Der Knall
    // =====================================================================================

    public void explode(ServerLevel level) {
        Vec3 at = this.position().add(0.0, 0.4, 0.0);
        Entity owner = this.owner();
        this.discard();
        DamageSource source = level.damageSources().explosion(this, owner);
        for (Entity e : level.getEntities(this, this.getBoundingBox().inflate(BLAST), e -> e.isAlive() && !e.isSpectator())) {
            double d = Math.sqrt(e.getBoundingBox().distanceToSqr(at));
            if (d > BLAST) {
                continue;
            }
            if (e instanceof PowderKegEntity keg) {
                keg.light(level, 4 + this.random.nextInt(8));
                continue;
            }
            float share = (float) Mth.clamp(1.0 - d / BLAST, 0.0, 1.0);
            float damage = DAMAGE * (0.12f + 0.88f * share * share);
            if (e instanceof SiegeWeaponEntity weapon) {
                weapon.damage(level, damage * 1.6f, source);
            } else if (e instanceof LivingEntity living) {
                boolean friend = SiegeImpacts.friendly(owner, living);
                if (net.minecraft.world.level.ServerExplosion.getSeenPercent(at, living) < 0.15f) {
                    damage *= 0.25f;                                                               // wer hinter einer Mauer steht, bekommt nur die Druckwelle ab
                }
                living.hurtServer(level, source, friend ? damage * 0.4f : damage);
                Vec3 away = living.position().add(0.0, 0.8, 0.0).subtract(at);
                away = away.lengthSqr() < 1.0e-3 ? new Vec3(0.0, 1.0, 0.0) : away.normalize();
                living.push(away.x * share * 1.5, 0.25 + share * 0.5, away.z * share * 1.5);
                living.needsSync = true;
            }
        }
        SiegeImpacts.powder(level, at, HOLE, owner);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.4, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 70, 0.7, 0.5, 0.7, 0.16);
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 16, 0.5, 0.3, 0.5, 0.0);
        for (int i = 0; i < 9; i++) {
            level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, at.x, at.y + i * 0.5, at.z, 3, 0.4 + i * 0.05, 0.3, 0.4 + i * 0.05, 0.02);
        }
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.5, at.z, 60, 1.4, 0.8, 1.4, 0.05);
        SiegeImpacts.sound(level, at, ModSounds.KEG_EXPLODE.get(), 1.0f, 0.95f + this.random.nextFloat() * 0.1f);
        SiegeImpacts.thunder(level, at);
        SiegeImpacts.shake(level, at, 1.3f, 20, 34.0);
        Courage.shock(level, at, 18.0, 28.0f, owner);
        if (owner instanceof net.minecraft.server.level.ServerPlayer player) {
            io.github.sirschrolli.kingdomsatwar.entity.mind.Senses.noise(level, player, at, 48.0f);
        }
    }

    // =====================================================================================
    // Wesen
    // =====================================================================================

    @Override
    public boolean isPickable() {
        return this.isAlive();
    }

    @Override
    public boolean isPushable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return this.isAlive() && !this.lies();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isRemoved()) {
            return false;
        }
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION) || source.getDirectEntity() != null && source.getDirectEntity().isOnFire()) {
            this.light(level, 6 + this.random.nextInt(8));
            return true;
        }
        if (source.getEntity() instanceof Player player && !this.lit()) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WOOD_BREAK, SoundSource.NEUTRAL, 1.0f, 0.8f);
            if (!player.hasInfiniteMaterials()) {
                this.spawnAtLocation(level, new ItemStack(ModItems.POWDER_KEG.get()));
            }
            this.discard();
            return true;
        }
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Fuse", this.fuse());
        output.putBoolean("Lies", this.lies());
        if (this.owner != null) {
            output.store("Owner", UUIDUtil.CODEC, this.owner);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(DATA_FUSE, input.getIntOr("Fuse", -1));
        this.entityData.set(DATA_LIES, input.getBooleanOr("Lies", false));
        this.owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        return new ItemStack(ModItems.POWDER_KEG.get());
    }

    /** Stellt ein Fass hierhin (für den Gegenstand, Tests und Vorführungen). */
    public static @Nullable PowderKegEntity place(ServerLevel level, Vec3 at, float yaw, @Nullable Entity owner) {
        PowderKegEntity keg = io.github.sirschrolli.kingdomsatwar.registry.ModEntities.POWDER_KEG.get().create(level, net.minecraft.world.entity.EntitySpawnReason.SPAWN_ITEM_USE);
        if (keg == null) {
            return null;
        }
        keg.setPos(at.x, at.y, at.z);
        keg.setYRot(yaw);
        keg.yRotO = yaw;
        keg.setOwner(owner);
        if (!level.noCollision(keg, keg.getBoundingBox().deflate(0.02))) {
            return null;
        }
        level.addFreshEntity(keg);
        level.playSound(null, BlockPos.containing(at), SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.9f, 0.7f);
        return keg;
    }
}
