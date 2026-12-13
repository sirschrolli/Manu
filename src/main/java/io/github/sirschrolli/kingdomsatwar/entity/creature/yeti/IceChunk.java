package io.github.sirschrolli.kingdomsatwar.entity.creature.yeti;

import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Ein Eisbrocken (seit 3.4.3): ein Klotz aus Packeis, den der Yeti aus dem Boden reißt, über den Kopf stemmt und im Bogen schleudert
 * ({@link #lob}); im Flug überschlägt er sich, beim Aufschlag zerschellt er. Wer in der Nähe steht, nimmt Schaden, wird langsamer, und die
 * Kälte kriecht ihm in die Glieder (wie im Pulverschnee). Ein Spieler kann die kleinen Eisbrocken aus der Beute des Yetis werfen
 * ({@link IceChunkItem}) – sie treffen nur, was sie berühren, und schwächer. Blöcke beschädigt keiner.
 */
public class IceChunk extends ThrowableProjectile {
    public static final double GRAVITY = 0.05;
    /** Wie weit der Brocken des Yetis beim Zerschellen trifft. */
    public static final double RADIUS = 1.4;
    /** Der Schaden eines Brockens aus der Hand eines Spielers. */
    public static final float SMALL_DAMAGE = 4.0f;
    /** So lange (Ticks) frieren die Getroffenen: über der Grenze zum Erfrieren beim großen Brocken, knapp darunter beim kleinen. */
    public static final int CHILL = 180;
    public static final int SMALL_CHILL = 100;
    private static final BlockState ICE = Blocks.PACKED_ICE.defaultBlockState();
    private static final EntityDataAccessor<Boolean> DATA_HELD = SynchedEntityData.defineId(IceChunk.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SMALL = SynchedEntityData.defineId(IceChunk.class, EntityDataSerializers.BOOLEAN);
    private float damage = Yeti.CHUNK_DAMAGE;
    private int flight;

    public IceChunk(EntityType<? extends IceChunk> type, Level level) {
        super(type, level);
    }

    /** Ein Brocken, den {@code yeti} über dem Kopf hält (bis {@link #lob}). */
    public IceChunk(Level level, LivingEntity yeti) {
        super(Legends.ICE_CHUNK.get(), level);
        this.setOwner(yeti);
        this.entityData.set(DATA_HELD, true);
        Vec3 at = held(yeti);
        this.setPos(at.x, at.y, at.z);
    }

    /** Ein kleiner Eisbrocken aus der Hand von {@code thrower} (noch nicht abgeschossen). */
    public static IceChunk thrown(Level level, LivingEntity thrower) {
        IceChunk chunk = new IceChunk(Legends.ICE_CHUNK.get(), level);
        chunk.setOwner(thrower);
        chunk.entityData.set(DATA_SMALL, true);
        chunk.damage = SMALL_DAMAGE;
        chunk.setPos(thrower.getX(), thrower.getEyeY() - 0.1, thrower.getZ());
        return chunk;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_HELD, false);
        builder.define(DATA_SMALL, false);
    }

    public BlockState blockState() {
        return ICE;
    }

    public boolean isHeld() {
        return this.entityData.get(DATA_HELD);
    }

    /** Ein kleiner Brocken aus der Hand eines Spielers? */
    public boolean isSmall() {
        return this.entityData.get(DATA_SMALL);
    }

    public void setDamage(float damage) {
        this.damage = damage;
    }

    /** Wo der Yeti ihn hält: zwischen den Händen über dem Kopf, ein wenig hinter dem Scheitel. */
    public static Vec3 held(Entity owner) {
        Vec3 look = Vec3.directionFromRotation(0.0f, owner instanceof LivingEntity l ? l.yBodyRot : owner.getYRot());
        return owner.position().add(look.scale(-0.05)).add(0.0, owner.getBbHeight() + 0.3, 0.0);
    }

    @Override
    protected double getDefaultGravity() {
        return this.isHeld() ? 0.0 : GRAVITY;
    }

    /**
     * Wirft im Bogen nach {@code to}: der flachere der beiden Wurfwinkel, der bei {@code speed} Blöcken je Tick dort ankommt; reicht die
     * Kraft nicht, im Winkel der größten Weite.
     */
    public void lob(Vec3 to, double speed) {
        this.entityData.set(DATA_HELD, false);
        this.flight = 0;
        Vec3 from = this.position();
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double dy = to.y - from.y;
        double flat = Math.sqrt(dx * dx + dz * dz);
        if (flat < 1.0e-3) {
            this.setDeltaMovement(0.0, -0.2, 0.0);
            return;
        }
        double v2 = speed * speed;
        double disc = v2 * v2 - GRAVITY * (GRAVITY * flat * flat + 2.0 * dy * v2);
        double angle = disc < 0.0 ? Math.PI / 4.0 : Math.atan((v2 - Math.sqrt(disc)) / (GRAVITY * flat));
        double horizontal = Math.cos(angle) * speed;
        this.setDeltaMovement(dx / flat * horizontal, Math.sin(angle) * speed, dz / flat * horizontal);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !this.isHeld() && !(entity instanceof Yeti && this.getOwner() instanceof Yeti);
    }

    /** Drehung im Flug (im Client). */
    public float spin(float partialTicks) {
        return this.isHeld() ? 0.0f : (this.flight + partialTicks) * (this.isSmall() ? 24.0f : 11.0f);
    }

    @Override
    public void tick() {
        Level level = this.level();
        if (this.isHeld()) {
            this.baseTick();
            if (this.getOwner() instanceof LivingEntity owner && owner.isAlive()) {
                Vec3 at = held(owner);
                this.setDeltaMovement(at.subtract(this.position()));
                this.setPos(at);
                if (level instanceof ServerLevel server && this.tickCount > 120) {
                    this.shatter(server);
                }
            } else if (level instanceof ServerLevel server) {
                this.shatter(server);
            }
            return;
        }
        super.tick();
        this.flight++;
        if (level.isClientSide()) {
            if (this.random.nextInt(this.isSmall() ? 3 : 2) == 0) {
                level.addParticle(ParticleTypes.SNOWFLAKE, this.getX() + (this.random.nextDouble() - 0.5) * 0.6, this.getY() + 0.2,
                        this.getZ() + (this.random.nextDouble() - 0.5) * 0.6, 0.0, 0.0, 0.0);
            }
        } else if (this.flight > 200) {
            this.shatter((ServerLevel) level);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (this.level() instanceof ServerLevel level && !this.isRemoved() && !this.isHeld()) {
            this.burst(level, result);
            this.discard();
        }
    }

    /** Zerschellt: Eissplitter und Schnee fliegen; wer nahe steht (beim kleinen Brocken: wen er trifft), den trifft er – und die Kälte. */
    private void burst(ServerLevel level, HitResult result) {
        boolean small = this.isSmall();
        double x = this.getX();
        double y = this.getY();
        double z = this.getZ();
        level.playSound(null, x, y, z, ModSounds.ICE_CHUNK_SHATTER.get(), SoundSource.HOSTILE, small ? 0.8f : 1.8f,
                (small ? 1.25f : 0.85f) + this.random.nextFloat() * 0.15f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ICE), x, y + 0.3, z, small ? 14 : 46, small ? 0.15 : 0.5, 0.3,
                small ? 0.15 : 0.5, 0.2);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.SNOWBALL), x, y + 0.3, z, small ? 6 : 18, 0.4, 0.3, 0.4, 0.12);
        level.sendParticles(ParticleTypes.SNOWFLAKE, x, y + 0.4, z, small ? 6 : 24, 0.6, 0.4, 0.6, 0.05);
        Entity owner = this.getOwner();
        if (small) {
            if (result instanceof net.minecraft.world.phys.EntityHitResult hit && hit.getEntity() instanceof LivingEntity victim) {
                this.strike(level, victim, owner, SMALL_CHILL, 0);
            }
            return;
        }
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(RADIUS),
                e -> e.isAlive() && e != owner && !(e instanceof Yeti))) {
            if (victim.distanceToSqr(x, y, z) <= (RADIUS + 0.8) * (RADIUS + 0.8)) {
                this.strike(level, victim, owner, CHILL, 1);
            }
        }
    }

    private void strike(ServerLevel level, LivingEntity victim, Entity owner, int chill, int slowness) {
        if (victim.hurtServer(level, this.damageSources().thrown(this, owner), this.damage)) {
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, slowness), this);
            if (victim.canFreeze()) {
                victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), chill));
            }
            // ein Eisbrocken des Yetis, zurückgeworfen
            if (victim instanceof Yeti && owner instanceof net.minecraft.server.level.ServerPlayer player) {
                io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "adventure/yeti_return");
            }
        }
    }

    /** Zerfällt (der Wurf ist abgebrochen oder der Yeti fort): ein paar Splitter, kein Schaden. */
    public void shatter(ServerLevel level) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ICE), this.getX(), this.getY() + 0.3, this.getZ(), 24, 0.35, 0.35,
                0.35, 0.1);
        this.discard();
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
