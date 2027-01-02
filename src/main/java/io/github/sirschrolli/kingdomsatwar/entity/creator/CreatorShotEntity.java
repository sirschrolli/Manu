package io.github.sirschrolli.kingdomsatwar.entity.creator;

import io.github.sirschrolli.kingdomsatwar.creator.CreatorArts;
import io.github.sirschrolli.kingdomsatwar.item.creator.HeavenSpearItem;
import io.github.sirschrolli.kingdomsatwar.item.creator.LightBladeItem;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was ein Spieler mit der Beute Schrollis wirft (seit 2.0): den Himmelsspeer, der zurückkehrt, die Lichtsichel der Lichtklinge und die kleinen Welten der Weltkugel
 * (Glut, Frost, Sturm, Erde), die ihr Ziel suchen.
 */
public class CreatorShotEntity extends Projectile {
    public enum Kind {
        SPEAR, SICKLE, EMBER, FROST, STORM, EARTH;

        public boolean world() {
            return this.ordinal() >= EMBER.ordinal();
        }
    }

    public static final double SPEAR_SPEED = 3.0;
    /** So viele Ticks fliegt er höchstens hinaus. */
    public static final int SPEAR_OUT = 14;
    public static final double SICKLE_SPEED = 1.55;
    private static final int SICKLE_LIFE = 18;
    public static final double WORLD_SPEED = 1.15;
    public static final float[] WORLD_DAMAGE = {11.0f, 9.0f, 9.0f, 12.0f};
    public static final int[] COLORS = {0xFF7A20, 0xA8E8FF, 0xFFF0A0, 0x9AE070};

    private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(CreatorShotEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_BACK = SynchedEntityData.defineId(CreatorShotEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_ROLL = SynchedEntityData.defineId(CreatorShotEntity.class, EntityDataSerializers.FLOAT);

    private ItemStack weapon = ItemStack.EMPTY;
    private final Set<UUID> hit = new HashSet<>();
    private @Nullable UUID prey;
    private int returning;

    public CreatorShotEntity(EntityType<? extends CreatorShotEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    private static CreatorShotEntity make(ServerLevel level, LivingEntity owner, Kind kind, Vec3 at, Vec3 dir, double speed, ItemStack weapon) {
        CreatorShotEntity shot = new CreatorShotEntity(ModEntities.CREATOR_SHOT.get(), level);
        shot.entityData.set(DATA_KIND, (byte) kind.ordinal());
        shot.setOwner(owner);
        shot.setPos(at.x, at.y, at.z);
        shot.setNoGravity(true);
        shot.weapon = weapon;
        shot.steer(dir.normalize().scale(speed));
        return shot;
    }

    /** Der geworfene Himmelsspeer. */
    public static CreatorShotEntity spear(ServerLevel level, LivingEntity owner, Vec3 at, Vec3 dir, ItemStack weapon) {
        CreatorShotEntity shot = make(level, owner, Kind.SPEAR, at, dir, SPEAR_SPEED, weapon);
        level.addFreshEntity(shot);
        return shot;
    }

    /** Eine Lichtsichel, {@code roll} Grad um ihre Flugrichtung geneigt. */
    public static CreatorShotEntity sickle(ServerLevel level, LivingEntity owner, Vec3 at, Vec3 dir, ItemStack weapon, float roll) {
        CreatorShotEntity shot = make(level, owner, Kind.SICKLE, at, dir, SICKLE_SPEED, weapon);
        shot.entityData.set(DATA_ROLL, roll);
        level.addFreshEntity(shot);
        return shot;
    }

    /** Eine kleine Welt, die {@code target} sucht. */
    public static CreatorShotEntity world(ServerLevel level, LivingEntity owner, Kind kind, Vec3 at, LivingEntity target) {
        Vec3 to = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(at);
        CreatorShotEntity shot = make(level, owner, kind, at, to.add(0.0, to.length() * 0.18, 0.0), WORLD_SPEED, ItemStack.EMPTY);
        shot.prey = target.getUUID();
        level.addFreshEntity(shot);
        return shot;
    }

    public Kind kind() {
        return Kind.values()[Mth.clamp(this.entityData.get(DATA_KIND), 0, Kind.values().length - 1)];
    }

    /** Kehrt der Speer gerade zurück? */
    public boolean back() {
        return this.entityData.get(DATA_BACK);
    }

    public float roll() {
        return this.entityData.get(DATA_ROLL);
    }

    private void steer(Vec3 motion) {
        this.setDeltaMovement(motion);
        double flat = motion.horizontalDistance();
        this.setYRot((float) (Mth.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG));
        this.setXRot((float) (Mth.atan2(motion.y, flat) * Mth.RAD_TO_DEG));
        if (this.tickCount == 0) {
            this.yRotO = this.getYRot();
            this.xRotO = this.getXRot();
        }
        this.needsSync = true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            this.trail();
            return;
        }
        if (!(this.getOwner() instanceof LivingEntity owner) || !owner.isAlive() || owner.level() != level) {
            this.end(level);
            return;
        }
        switch (this.kind()) {
            case SPEAR -> this.tickSpear(level, owner);
            case SICKLE -> this.tickSickle(level, owner);
            default -> this.tickWorld(level, owner);
        }
    }

    /** Wo der Flug in diesem Tick endet: an der Wand oder in der Luft. */
    private BlockHitResult way(ServerLevel level, Vec3 from, Vec3 motion) {
        return level.clip(new ClipContext(from, from.add(motion), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
    }

    // ------------------------------------------------------------------ der Speer

    private void tickSpear(ServerLevel level, LivingEntity owner) {
        Vec3 from = this.position();
        if (this.back()) {
            this.returnHome(level, owner, from);
            return;
        }
        Vec3 motion = this.getDeltaMovement();
        BlockHitResult wall = this.way(level, from, motion);
        boolean blocked = wall.getType() != HitResult.Type.MISS;
        Vec3 to = blocked ? wall.getLocation() : from.add(motion);
        LivingEntity first = null;
        double near = Double.MAX_VALUE;
        for (LivingEntity e : CreatorArts.foes(level, owner, new AABB(from, to).inflate(1.0))) {
            AABB box = e.getBoundingBox().inflate(0.45);
            if (!box.contains(from) && box.clip(from, to).isEmpty()) {
                continue;
            }
            double d = e.distanceToSqr(from);
            if (d < near) {
                near = d;
                first = e;
            }
        }
        if (first != null) {
            to = first.position().add(0.0, first.getBbHeight() * 0.5, 0.0);
            this.hit.add(first.getUUID());
            CreatorArts.hit(level, owner, this.weapon, first, HeavenSpearItem.THROW_DAMAGE);
        }
        this.setPos(to.x, to.y, to.z);
        if (first != null || blocked) {
            this.burst(level, owner, to.subtract(motion.normalize().scale(blocked && first == null ? 0.6 : 0.0)));
        }
        if (first != null || blocked || this.tickCount >= SPEAR_OUT) {
            this.entityData.set(DATA_BACK, true);
            this.returning = 0;
            this.hit.clear();
            level.playSound(null, to.x, to.y, to.z, ModSounds.SCHROLLI_SPEAR_FLY.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
        }
    }

    /** Wo er einschlägt, zerbirst er in Licht. */
    private void burst(ServerLevel level, LivingEntity owner, Vec3 at) {
        DivineFx.flash(level, at, DivineFx.WHITE);
        DivineFx.sparks(level, at, 30, 0.5, 0.35);
        DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, CreatorArts.floor(level, at).add(0.0, 0.1, 0.0), DivineFx.GOLD, 10, 0.5f).param(0.34f).spawn();
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 18, 0.4, 0.4, 0.4, 0.14);
        level.playSound(null, at.x, at.y, at.z, ModSounds.SCHROLLI_BLAST.get(), SoundSource.PLAYERS, 1.0f, 1.1f);
        for (LivingEntity e : CreatorArts.foes(level, owner, new AABB(at, at).inflate(HeavenSpearItem.BURST_RADIUS))) {
            if (!this.hit.contains(e.getUUID()) && e.position().add(0.0, e.getBbHeight() * 0.5, 0.0).distanceTo(at) <= HeavenSpearItem.BURST_RADIUS + e.getBbWidth() * 0.5
                    && CreatorArts.hit(level, owner, this.weapon, e, HeavenSpearItem.BURST_DAMAGE)) {
                CreatorArts.push(at, e, 0.7, 0.35);
            }
        }
    }

    private void returnHome(ServerLevel level, LivingEntity owner, Vec3 from) {
        Vec3 hand = owner.position().add(0.0, owner.getBbHeight() * 0.62, 0.0);
        Vec3 to = hand.subtract(from);
        double far = to.length();
        this.returning++;
        double speed = Math.min(3.2, 0.9 + this.returning * 0.16);
        if (far <= speed + 0.8 || this.returning > HeavenSpearItem.AWAY) {
            level.playSound(null, hand.x, hand.y, hand.z, ModSounds.SCHROLLI_GUARD.get(), SoundSource.PLAYERS, 0.6f, 1.3f);
            DivineFx.sparks(level, hand, 10, 0.3, 0.1);
            this.end(level);
            return;
        }
        Vec3 motion = to.scale(speed / far);
        Vec3 next = from.add(motion);
        for (LivingEntity e : CreatorArts.foes(level, owner, new AABB(from, next).inflate(1.0))) {
            AABB box = e.getBoundingBox().inflate(0.5);
            if ((box.contains(from) || box.clip(from, next).isPresent()) && this.hit.add(e.getUUID())) {
                CreatorArts.hit(level, owner, this.weapon, e, HeavenSpearItem.BURST_DAMAGE);
            }
        }
        this.setPos(next.x, next.y, next.z);
        // (die Spitze bleibt dorthin gerichtet, wohin er geworfen wurde: Er kommt mit dem Schaft voran zurück)
        this.setDeltaMovement(motion);
        this.needsSync = true;
    }

    // ------------------------------------------------------------------ die Lichtsichel

    private void tickSickle(ServerLevel level, LivingEntity owner) {
        Vec3 from = this.position();
        Vec3 motion = this.getDeltaMovement();
        Vec3 f = motion.normalize();
        Vec3 flat = new Vec3(-f.z, 0.0, f.x);
        flat = flat.lengthSqr() < 1.0e-5 ? new Vec3(1.0, 0.0, 0.0) : flat.normalize();
        Vec3 lift = flat.cross(f);
        double r = Math.toRadians(this.roll());
        Vec3 side = flat.scale(Math.cos(r)).add(lift.scale(Math.sin(r)));
        Vec3 up = side.cross(f);
        double half = LightBladeItem.SICKLE_WIDTH * 0.5 * Math.min(1.0, 0.55 + this.tickCount * 0.12);
        for (LivingEntity e : CreatorArts.foes(level, owner, new AABB(from, from.add(motion)).inflate(half + 1.0))) {
            Vec3 rel = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0).subtract(from);
            double along = rel.dot(f);
            if (along < -1.0 || along > motion.length() + 0.6 + e.getBbWidth() * 0.5 || Math.abs(rel.dot(side)) > half + e.getBbWidth() * 0.5
                    || Math.abs(rel.dot(up)) > 0.5 + e.getBbHeight() * 0.5 || !this.hit.add(e.getUUID())) {
                continue;
            }
            if (CreatorArts.hit(level, owner, this.weapon, e, LightBladeItem.SICKLE_DAMAGE)) {
                e.push(f.x * 0.45, 0.2, f.z * 0.45);
                e.needsSync = true;
            }
            level.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY(0.5), e.getZ(), 8, 0.3, 0.4, 0.3, 0.08);
        }
        BlockHitResult wall = this.way(level, from, motion);
        if (wall.getType() != HitResult.Type.MISS || this.tickCount >= SICKLE_LIFE) {
            Vec3 at = wall.getType() != HitResult.Type.MISS ? wall.getLocation() : from.add(motion);
            DivineFx.sparks(level, at, 22, 0.9, 0.2);
            if (wall.getType() != HitResult.Type.MISS) {
                DivineFx.flash(level, at.subtract(f.scale(0.4)), DivineFx.HOLY);
                level.playSound(null, at.x, at.y, at.z, ModSounds.SCHROLLI_SLASH.get(), SoundSource.PLAYERS, 0.7f, 1.2f);
            }
            this.discard();
            return;
        }
        this.setPos(from.x + motion.x, from.y + motion.y, from.z + motion.z);
    }

    // ------------------------------------------------------------------ die kleinen Welten

    private void tickWorld(ServerLevel level, LivingEntity owner) {
        Vec3 from = this.position();
        Entity target = this.prey != null ? level.getEntity(this.prey) : null;
        Vec3 motion = this.getDeltaMovement();
        if (target instanceof LivingEntity living && living.isAlive()) {
            Vec3 to = living.position().add(0.0, living.getBbHeight() * 0.5, 0.0).subtract(from);
            if (to.length() <= WORLD_SPEED + 0.5 + living.getBbWidth() * 0.5) {
                this.shatter(level, owner, living);
                return;
            }
            double turn = Math.min(1.0, 0.16 + this.tickCount * 0.05);
            motion = motion.normalize().scale(1.0 - turn).add(to.normalize().scale(turn)).normalize().scale(WORLD_SPEED);
            this.steer(motion);
        }
        BlockHitResult wall = this.way(level, from, motion);
        if (wall.getType() != HitResult.Type.MISS || this.tickCount > 70) {
            this.shatter(level, owner, null);
            return;
        }
        this.setPos(from.x + motion.x, from.y + motion.y, from.z + motion.z);
    }

    /** Sie zerschellt: Glut verbrennt, Frost lähmt, Sturm springt über, Erde hebt von den Füßen. */
    private void shatter(ServerLevel level, LivingEntity owner, @Nullable LivingEntity victim) {
        Kind kind = this.kind();
        int i = kind.ordinal() - Kind.EMBER.ordinal();
        Vec3 at = victim != null ? victim.position().add(0.0, victim.getBbHeight() * 0.5, 0.0) : this.position();
        DivineFx.flash(level, at, COLORS[i]);
        level.sendParticles(switch (kind) {
            case EMBER -> ParticleTypes.FLAME;
            case FROST -> ParticleTypes.SNOWFLAKE;
            case STORM -> ParticleTypes.ELECTRIC_SPARK;
            default -> ParticleTypes.DUST_PLUME;
        }, at.x, at.y, at.z, 18, 0.3, 0.4, 0.3, 0.1);
        level.playSound(null, at.x, at.y, at.z, kind == Kind.STORM ? ModSounds.SCHROLLI_BOLT.get() : kind == Kind.FROST ? ModSounds.SCHROLLI_FROST.get()
                : ModSounds.SCHROLLI_BLAST.get(), SoundSource.PLAYERS, 0.5f, 1.2f);
        if (victim != null) {
            CreatorArts.hit(level, owner, ItemStack.EMPTY, victim, WORLD_DAMAGE[i]);
            switch (kind) {
                case EMBER -> victim.igniteForSeconds(4.0f);
                case FROST -> {
                    victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2), owner);
                    victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), 160));
                }
                case STORM -> {
                    int jumps = 0;
                    for (LivingEntity e : CreatorArts.foes(level, owner, new AABB(at, at).inflate(6.0))) {
                        if (e != victim && jumps < 3) {
                            Vec3 to = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
                            DivineFx.fx(level, SpellFxEntity.Kind.ARC, at, COLORS[i], 7, 0.22f).end(to).spawn();
                            CreatorArts.hit(level, owner, ItemStack.EMPTY, e, WORLD_DAMAGE[i] * 0.7f);
                            jumps++;
                        }
                    }
                }
                default -> {
                    victim.push(0.0, 0.62, 0.0);
                    victim.needsSync = true;
                }
            }
        }
        this.discard();
    }

    // ------------------------------------------------------------------ Ende, Spur, Speichern

    /** Zurück in der Hand (oder verloren): Der Speer ist wieder da. */
    private void end(ServerLevel level) {
        if (this.kind() == Kind.SPEAR) {
            this.weapon.remove(ModDataComponents.HURLED_UNTIL.get());
            if (this.getOwner() instanceof Player player) {
                player.getInventory().forEach(stack -> {
                    if (stack.getItem() instanceof HeavenSpearItem) {
                        stack.remove(ModDataComponents.HURLED_UNTIL.get());
                    }
                });
            }
        }
        this.discard();
    }

    private void trail() {
        Vec3 at = this.position();
        Vec3 v = this.getDeltaMovement();
        var random = this.level().getRandom();
        int count = this.kind() == Kind.SICKLE ? 3 : 2;
        for (int i = 0; i < count; i++) {
            double k = random.nextDouble();
            double wide = this.kind() == Kind.SICKLE ? 2.0 : 0.15;
            double x = at.x - v.x * k + (random.nextDouble() - 0.5) * wide;
            double y = at.y - v.y * k + (random.nextDouble() - 0.5) * 0.3;
            double z = at.z - v.z * k + (random.nextDouble() - 0.5) * wide;
            this.level().addParticle(switch (this.kind()) {
                case EMBER -> ParticleTypes.FLAME;
                case FROST -> ParticleTypes.SNOWFLAKE;
                case STORM -> ParticleTypes.ELECTRIC_SPARK;
                default -> ModParticles.DIVINE_SPARK.get();
            }, x, y, z, 0.0, 0.0, 0.0);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, (byte) 0);
        builder.define(DATA_BACK, false);
        builder.define(DATA_ROLL, 0.0f);
    }
}
