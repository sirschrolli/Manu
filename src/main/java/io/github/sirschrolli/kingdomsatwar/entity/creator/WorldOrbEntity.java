package io.github.sirschrolli.kingdomsatwar.entity.creator;

import io.github.sirschrolli.kingdomsatwar.creator.CreatorArts;
import io.github.sirschrolli.kingdomsatwar.item.ThrownGear;
import io.github.sirschrolli.kingdomsatwar.item.armory.ArmoryCombat;
import io.github.sirschrolli.kingdomsatwar.item.creator.WorldOrbItem;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Weltkugel an der Seite eines Spielers (seit 2.0, {@link WorldOrbItem}): Sie schwebt neben seiner linken Schulter und kämpft mit.
 * <ul>
 *     <li>Alle {@value #SHOT_EVERY} Ticks schickt sie dem, gegen den er gerade kämpft, eine kleine Welt entgegen – Glut, Frost, Sturm und Erde reihum
 *     ({@link CreatorShotEntity});</li>
 *     <li>alle {@value #GUARD_EVERY} Ticks fängt sie ein Geschoss ab, das auf ihn zufliegt;</li>
 *     <li>geworfen wächst sie auf drei Blöcke, rollt {@value #ROLL_TICKS} Ticks geradeaus, walzt alles nieder ({@value #ROLL_DAMAGE} Schaden) und kehrt zurück.</li>
 * </ul>
 * Sie gehört zu dem Gegenstand, den er bei sich trägt: Legt er ihn weg, schickt er sie fort oder stirbt er, vergeht sie.
 */
public class WorldOrbEntity extends Entity {
    public static final int SHOT_EVERY = 34;
    public static final int GUARD_EVERY = 50;
    public static final int ROLL_TICKS = 32;
    public static final float ROLL_DAMAGE = 26.0f;
    public static final double REACH = 26.0;
    /** Durchmesser in Ruhe und beim Rollen (Blöcke). */
    public static final float SMALL = 0.58f;
    public static final float HUGE = 3.2f;

    public static final int FOLLOW = 0;
    public static final int ROLL = 1;
    public static final int BACK = 2;

    private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(WorldOrbEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_MODE = SynchedEntityData.defineId(WorldOrbEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_NEXT = SynchedEntityData.defineId(WorldOrbEntity.class, EntityDataSerializers.BYTE);

    private @Nullable UUID owner;
    private int since;
    private int shotAt = SHOT_EVERY;
    private int guardAt;
    private int missing;
    private Vec3 way = Vec3.ZERO;
    private final Set<UUID> struck = new HashSet<>();

    /** Nur im Bild: wo sie gezeichnet wird (jetzt und einen Tick zuvor), wie groß und wie weit sie sich gedreht hat. */
    public Vec3 shown = Vec3.ZERO;
    public Vec3 shownOld = Vec3.ZERO;
    public float size;
    public float sizeOld;
    public float spin;
    public float spinOld;
    private boolean placed;

    public WorldOrbEntity(EntityType<? extends WorldOrbEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    // ------------------------------------------------------------------ rufen und fortschicken

    private static List<WorldOrbEntity> around(ServerLevel level, LivingEntity player) {
        return level.getEntitiesOfClass(WorldOrbEntity.class, player.getBoundingBox().inflate(64.0), o -> player.getUUID().equals(o.owner) && !o.isRemoved());
    }

    /** Die Kugel dieses Spielers; ist noch keine da, kommt sie. */
    public static @Nullable WorldOrbEntity of(ServerLevel level, LivingEntity player) {
        List<WorldOrbEntity> there = around(level, player);
        if (!there.isEmpty()) {
            return there.getFirst();
        }
        WorldOrbEntity orb = new WorldOrbEntity(ModEntities.WORLD_ORB.get(), level);
        orb.owner = player.getUUID();
        orb.entityData.set(DATA_OWNER, player.getId());
        Vec3 at = rest(player, 0.0f);
        orb.setPos(at.x, at.y, at.z);
        level.addFreshEntity(orb);
        DivineFx.sparks(level, at, 16, 0.25, 0.08);
        return orb;
    }

    public static void dismiss(ServerLevel level, LivingEntity player) {
        around(level, player).forEach(WorldOrbEntity::vanish);
    }

    private void vanish() {
        if (this.level() instanceof ServerLevel level) {
            DivineFx.sparks(level, this.position(), 16, 0.25, 0.08);
        }
        this.discard();
    }

    /** Wo sie in Ruhe schwebt: neben der linken Schulter, ein wenig vor ihm – so sieht er sie auch aus der eigenen Sicht am Rand. */
    public static Vec3 rest(LivingEntity owner, float time) {
        double yaw = Math.toRadians(owner.getYRot());
        double f = 0.62;
        double l = 1.08;
        return owner.position().add(Math.cos(yaw) * l - Math.sin(yaw) * f, owner.getBbHeight() * 0.86 + 0.09 * Math.sin(time * 0.09), Math.sin(yaw) * l + Math.cos(yaw) * f);
    }

    public int mode() {
        return this.entityData.get(DATA_MODE);
    }

    private void mode(int mode) {
        this.entityData.set(DATA_MODE, (byte) mode);
        this.since = 0;
    }

    /** Welche kleine Welt als Nächstes fliegt (ihr Schein). */
    public CreatorShotEntity.Kind next() {
        return CreatorShotEntity.Kind.values()[CreatorShotEntity.Kind.EMBER.ordinal() + Math.floorMod(this.entityData.get(DATA_NEXT), 4)];
    }

    public @Nullable LivingEntity owner() {
        if (this.level() instanceof ServerLevel level) {
            return this.owner != null && level.getEntity(this.owner) instanceof LivingEntity living ? living : null;
        }
        return this.level().getEntity(this.entityData.get(DATA_OWNER)) instanceof LivingEntity living ? living : null;
    }

    // ------------------------------------------------------------------ Ablauf

    @Override
    public void tick() {
        super.tick();
        LivingEntity hero = this.owner();
        if (!(this.level() instanceof ServerLevel level)) {
            this.picture(hero);
            return;
        }
        if (hero == null || !hero.isAlive() || hero.isSpectator() || hero.level() != level) {
            this.vanish();
            return;
        }
        if (this.tickCount % 5 == 0 && hero instanceof ServerPlayer player) {
            boolean carried = false;
            for (ItemStack stack : player.getInventory()) {
                carried |= WorldOrbItem.called(stack);
            }
            this.missing = carried ? 0 : this.missing + 1;
            if (this.missing > 2) {
                this.vanish();
                return;
            }
        }
        if (this.entityData.get(DATA_OWNER) != hero.getId()) {
            this.entityData.set(DATA_OWNER, hero.getId());
        }
        this.since++;
        switch (this.mode()) {
            case ROLL -> this.tickRoll(level, hero);
            case BACK -> this.tickBack(level, hero);
            default -> this.tickFollow(level, hero);
        }
    }

    private void tickFollow(ServerLevel level, LivingEntity player) {
        Vec3 to = rest(player, this.tickCount);
        this.setPos(to.x, to.y, to.z);
        if (--this.guardAt <= 0 && this.guard(level, player)) {
            this.guardAt = GUARD_EVERY;
        }
        if (--this.shotAt <= 0) {
            LivingEntity foe = foe(player);
            if (foe == null || !this.sees(level, foe)) {
                this.shotAt = 6;
                return;
            }
            this.shotAt = SHOT_EVERY;
            this.shoot(level, player, foe);
        }
    }

    /** Wirft {@code foe} die nächste kleine Welt entgegen. */
    public CreatorShotEntity shoot(ServerLevel level, LivingEntity player, LivingEntity foe) {
        CreatorShotEntity.Kind kind = this.next();
        this.entityData.set(DATA_NEXT, (byte) ((this.entityData.get(DATA_NEXT) + 1) % 4));
        Vec3 at = this.position().add(0.0, 0.1, 0.0);
        level.playSound(null, at.x, at.y, at.z, ModSounds.SCHROLLI_ORB.get(), SoundSource.PLAYERS, 0.45f, 1.5f);
        return CreatorShotEntity.world(level, player, kind, at, foe);
    }

    /** Gegen wen er gerade kämpft: wen er zuletzt traf, sonst wer ihn zuletzt traf. */
    public static @Nullable LivingEntity foe(LivingEntity player) {
        LivingEntity hit = player.getLastHurtMob();
        if (hit != null && player.tickCount - player.getLastHurtMobTimestamp() < 200 && fits(player, hit)) {
            return hit;
        }
        LivingEntity by = player.getLastHurtByMob();
        return by != null && player.tickCount - player.getLastHurtByMobTimestamp() < 160 && fits(player, by) ? by : null;
    }

    private static boolean fits(LivingEntity player, LivingEntity foe) {
        return foe.level() == player.level() && foe.distanceToSqr(player) < REACH * REACH && ArmoryCombat.isEnemy(player, foe);
    }

    private boolean sees(ServerLevel level, LivingEntity foe) {
        Vec3 to = foe.position().add(0.0, foe.getBbHeight() * 0.6, 0.0);
        return level.clip(new ClipContext(this.position(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** Fängt das nächste Geschoss ab, das auf ihn zufliegt. */
    private boolean guard(ServerLevel level, LivingEntity player) {
        Vec3 middle = player.position().add(0.0, player.getBbHeight() * 0.5, 0.0);
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(5.5), Entity::isAlive)) {
            Vec3 motion = shot.getDeltaMovement();
            Vec3 to = middle.subtract(shot.position());
            if (shot.getOwner() == player || shot.onGround() || motion.lengthSqr() < 0.04 || motion.dot(to) <= 0.0 || motion.normalize().cross(to).length() > 1.6) {
                continue;
            }
            Vec3 at = shot.position();
            DivineFx.fx(level, SpellFxEntity.Kind.ARC, this.position(), DivineFx.CYAN, 6, 0.16f).end(at).spawn();
            DivineFx.sparks(level, at, 10, 0.15, 0.12);
            level.playSound(null, at.x, at.y, at.z, ModSounds.STAFF_DEFLECT.get(), SoundSource.PLAYERS, 0.8f, 1.3f);
            if (ThrownGear.isWeapon(shot)) {
                shot.deflect(ProjectileDeflection.REVERSE, player, EntityReference.of(shot.getOwner()), true, Math.max(0.6, motion.length() * 0.7));
            } else {
                shot.discard();
            }
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ der Wurf

    /** Wirft sie in Blickrichtung ({@code false}: Sie ist noch unterwegs). */
    public boolean roll(LivingEntity player) {
        if (this.mode() != FOLLOW || !(this.level() instanceof ServerLevel level)) {
            return false;
        }
        this.way = Vec3.directionFromRotation(0.0f, player.getYRot());
        Vec3 at = player.position().add(this.way.scale(2.2)).add(0.0, 0.9, 0.0);
        this.setPos(at.x, at.y, at.z);
        this.struck.clear();
        this.mode(ROLL);
        level.playSound(null, at.x, at.y, at.z, ModSounds.SCHROLLI_ROLL.get(), SoundSource.PLAYERS, 1.2f, 1.2f);
        return true;
    }

    /** Wie groß sie in diesem Augenblick des Rollens ist (Halbmesser). */
    private static double radius(int since) {
        return HUGE * 0.5 * Mth.clamp((since + 1) / 7.0, 0.25, 1.0);
    }

    private void tickRoll(ServerLevel level, LivingEntity player) {
        double r = radius(this.since);
        Vec3 from = this.position();
        Vec3 next = from.add(this.way.scale(0.95));
        Vec3 floor = CreatorArts.floor(level, new Vec3(next.x, next.y - r + 0.6, next.z));
        double y = next.y + Mth.clamp(floor.y + r - next.y, -0.55, 0.75);
        // (eine Stufe rollt sie hinauf, an einer Wand zerspringt sie)
        boolean wall = level.clip(new ClipContext(new Vec3(from.x, y + 0.4, from.z), new Vec3(from.x, y + 0.4, from.z).add(this.way.scale(r + 0.9)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
        this.setPos(next.x, y, next.z);
        for (LivingEntity e : CreatorArts.foes(level, player, new AABB(this.position(), this.position()).inflate(r + 1.2))) {
            if (DivineFx.flat(e.position(), this.position()) <= r + 0.5 + e.getBbWidth() * 0.5 && this.struck.add(e.getUUID())
                    && CreatorArts.hit(level, player, ItemStack.EMPTY, e, ROLL_DAMAGE)) {
                Vec3 side = e.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
                e.push(this.way.x * 0.7 + side.x * 0.35, 0.55, this.way.z * 0.7 + side.z * 0.35);
                e.needsSync = true;
                level.playSound(null, e.getX(), e.getY(), e.getZ(), ModSounds.SCHROLLI_IMPACT.get(), SoundSource.PLAYERS, 0.7f, 1.3f);
            }
        }
        if (this.since % 3 == 0) {
            BlockState ground = level.getBlockState(BlockPos.containing(floor.x, floor.y - 0.4, floor.z));
            if (!ground.isAir()) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), floor.x, floor.y + 0.2, floor.z, 14, r * 0.5, 0.1, r * 0.5, 0.15);
            }
        }
        if (wall || this.since >= ROLL_TICKS) {
            Vec3 at = this.position();
            DivineFx.flash(level, at, DivineFx.CYAN);
            DivineFx.sparks(level, at, 40, 0.9, 0.3);
            DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, floor.add(0.0, 0.1, 0.0), DivineFx.CYAN, 10, 0.8f).param(0.4f).spawn();
            level.playSound(null, at.x, at.y, at.z, ModSounds.SCHROLLI_BLAST.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
            this.mode(BACK);
        }
    }

    private void tickBack(ServerLevel level, LivingEntity player) {
        Vec3 to = rest(player, this.tickCount);
        Vec3 d = to.subtract(this.position());
        double speed = 0.7 + this.since * 0.06;
        if (d.length() <= speed + 0.4 || this.since > 80) {
            this.setPos(to.x, to.y, to.z);
            this.mode(FOLLOW);
            this.shotAt = 12;
            return;
        }
        Vec3 at = this.position().add(d.normalize().scale(speed));
        this.setPos(at.x, at.y, at.z);
    }

    // ------------------------------------------------------------------ nur im Bild

    /** Neben ihm folgt das Bild dem Träger selbst (weich, ohne auf den Server zu warten), sonst dem, was der Server sagt. */
    private void picture(@Nullable LivingEntity hero) {
        int mode = this.mode();
        boolean beside = mode == FOLLOW && hero != null;
        Vec3 want = beside ? rest(hero, this.tickCount) : this.position();
        if (!this.placed || want.distanceToSqr(this.shown) > 400.0) {
            this.placed = true;
            this.shown = want;
            this.size = 0.05f;
        }
        this.shownOld = this.shown;
        this.shown = this.shown.add(want.subtract(this.shown).scale(beside ? 0.45 : 0.7));
        this.since = mode == ROLL ? this.since + 1 : 0;
        this.sizeOld = this.size;
        this.size += ((mode == ROLL ? (float) radius(this.since) * 2.0f : SMALL) - this.size) * 0.45f;
        this.spinOld = this.spin;
        this.spin += mode == ROLL ? 34.0f : 2.4f;
        if (this.random.nextInt(mode == FOLLOW ? 9 : 2) == 0) {
            this.level().addParticle(ModParticles.DIVINE_SPARK.get(), this.shown.x + (this.random.nextDouble() - 0.5) * this.size, this.shown.y + (this.random.nextDouble() - 0.5) * this.size,
                    this.shown.z + (this.random.nextDouble() - 0.5) * this.size, 0.0, 0.01, 0.0);
        }
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OWNER, -1);
        builder.define(DATA_MODE, (byte) FOLLOW);
        builder.define(DATA_NEXT, (byte) 0);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
