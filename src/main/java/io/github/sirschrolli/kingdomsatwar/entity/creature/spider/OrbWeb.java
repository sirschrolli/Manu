package io.github.sirschrolli.kingdomsatwar.entity.creature.spider;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.CrawlPath;
import io.github.sirschrolli.kingdomsatwar.registry.SpiderEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Radnetz, quer durch einen Gang gespannt (seit 2.0): Man sieht es erst spät. Wer hineinläuft, bleibt hängen, und jede Spinne in der Nähe spürt es am
 * Zittern der Fäden. Ein Hieb mit dem Schwert zerreißt es, mit der Schere bekommt man Fäden; Feuer verbrennt es. Kein Block wird dafür verändert, und mit der
 * Welt gespeichert wird es nicht.
 */
public class OrbWeb extends Entity {
    /** So lange (Ticks) spannt es sich auf. */
    public static final int GROWS = 30;
    private static final int LIFE = 12000;
    /** So lange (Ticks) muss man sich hindurchkämpfen, bis es reißt. */
    private static final int HOLDS = 34;
    private static final double THICK = 0.12;

    private static final EntityDataAccessor<Boolean> DATA_ACROSS = SynchedEntityData.defineId(OrbWeb.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_WIDE = SynchedEntityData.defineId(OrbWeb.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HIGH = SynchedEntityData.defineId(OrbWeb.class, EntityDataSerializers.FLOAT);
    /** Wann (Alter in Ticks) es zuletzt gezittert hat. */
    private static final EntityDataAccessor<Integer> DATA_SHAKES = SynchedEntityData.defineId(OrbWeb.class, EntityDataSerializers.INT);

    private int torn;
    private float health = 6.0f;
    private @Nullable LivingEntity caught;

    public OrbWeb(EntityType<? extends OrbWeb> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /**
     * Ein Platz für ein Netz.
     *
     * @param cell   der unterste freie Block ganz links
     * @param along  wohin es sich zieht (Osten oder Süden)
     */
    public record Gap(BlockPos cell, Direction along, int wide, int high) {
        public Vec3 middle() {
            return new Vec3(this.cell.getX() + 0.5 + this.along.getStepX() * (this.wide - 1) / 2.0, this.cell.getY(), this.cell.getZ() + 0.5 + this.along.getStepZ() * (this.wide - 1) / 2.0);
        }
    }

    /** Lässt sich hier (dieser Block ist frei) ein Gang verhängen? {@code null}: nein. */
    public static @Nullable Gap gap(ServerLevel level, BlockPos at) {
        if (!CrawlPath.open(level, at) || !CrawlPath.firm(level, at.below(), Direction.UP)) {
            return null;
        }
        Gap best = null;
        for (Direction along : new Direction[] {Direction.EAST, Direction.SOUTH}) {
            BlockPos left = at;
            int steps = 0;
            while (steps < 4 && CrawlPath.open(level, left.relative(along.getOpposite()))) {
                left = left.relative(along.getOpposite());
                steps++;
            }
            if (steps >= 4 || !CrawlPath.firm(level, left.relative(along.getOpposite()), along)) {
                continue;
            }
            int wide = 1;
            while (wide <= 4 && CrawlPath.open(level, left.relative(along, wide))) {
                wide++;
            }
            if (wide > 4 || !CrawlPath.firm(level, left.relative(along, wide), along.getOpposite())) {
                continue;
            }
            // so hoch, wie überall frei ist – und nur, wo man auch hindurchgeht
            int high = 0;
            Direction through = along.getClockWise();
            boolean passage = true;
            for (int h = 0; h < 4; h++) {
                boolean free = true;
                for (int i = 0; i < wide; i++) {
                    free &= CrawlPath.open(level, left.relative(along, i).above(h));
                }
                if (!free) {
                    break;
                }
                high++;
            }
            for (int side = -1; side <= 1; side += 2) {
                boolean some = false;
                for (int i = 0; i < wide; i++) {
                    some |= CrawlPath.open(level, left.relative(along, i).relative(through, side)) && CrawlPath.open(level, left.relative(along, i).relative(through, side).above());
                }
                passage &= some;
            }
            if (high >= 2 && passage && (best == null || wide < best.wide())) {
                best = new Gap(left, along, wide, Math.min(3, high));
            }
        }
        return best;
    }

    /** Spannt hier ein Netz. */
    public static OrbWeb spin(ServerLevel level, Gap gap) {
        OrbWeb web = new OrbWeb(SpiderEntities.ORB_WEB.get(), level);
        web.entityData.set(DATA_ACROSS, gap.along() == Direction.EAST);
        web.entityData.set(DATA_WIDE, (float) gap.wide());
        web.entityData.set(DATA_HIGH, (float) gap.high());
        Vec3 at = gap.middle();
        web.setPos(at.x, at.y, at.z);
        web.refreshDimensions();
        web.setPos(at.x, at.y, at.z);
        level.addFreshEntity(web);
        level.playSound(null, at.x, at.y + 1.0, at.z, SoundEvents.COBWEB_PLACE, SoundSource.HOSTILE, 1.0f, 0.6f);
        return web;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ACROSS, true);
        builder.define(DATA_WIDE, 1.0f);
        builder.define(DATA_HIGH, 2.0f);
        builder.define(DATA_SHAKES, -100);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (DATA_WIDE.equals(data) || DATA_HIGH.equals(data) || DATA_ACROSS.equals(data)) {
            this.refreshDimensions();
            this.setPos(this.getX(), this.getY(), this.getZ());
        }
    }

    /** Zieht es sich von Westen nach Osten (sonst von Norden nach Süden)? */
    public boolean across() {
        return this.entityData.get(DATA_ACROSS);
    }

    public float wide() {
        return this.entityData.get(DATA_WIDE);
    }

    public float high() {
        return this.entityData.get(DATA_HIGH);
    }

    public int shakes() {
        return this.entityData.get(DATA_SHAKES);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.fixed(this.wide(), this.high());
    }

    /** Dünn wie ein Netz, nicht dick wie ein Würfel. */
    @Override
    protected AABB makeBoundingBox(Vec3 at) {
        double w = this.wide() / 2.0;
        return this.across() ? new AABB(at.x - w, at.y, at.z - THICK, at.x + w, at.y + this.high(), at.z + THICK) : new AABB(at.x - THICK, at.y, at.z - w, at.x + THICK, at.y + this.high(), at.z + w);
    }

    @Override
    public void tick() {
        super.tick();
        boolean met = false;
        for (LivingEntity victim : this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox(),
                e -> e.isAlive() && !(e instanceof SilkWalker) && !(e instanceof Player player && (player.isSpectator() || player.getAbilities().flying)))) {
            victim.makeStuckInBlock(Blocks.COBWEB.defaultBlockState(), new Vec3(0.2, 0.3, 0.2));
            met = true;
            if (this.level() instanceof ServerLevel level) {
                this.hold(level, victim);
            }
        }
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (!met) {
            this.caught = null;
        }
        if (this.torn > HOLDS) {
            this.rip(level, 0);
        } else if (this.tickCount > LIFE || this.tickCount % 40 == 7 && !this.anchored(level)) {
            this.discard();
        } else if (this.isOnFire()) {
            this.rip(level, 0);
        }
    }

    private void hold(ServerLevel level, LivingEntity victim) {
        this.torn++;
        if (this.tickCount - this.shakes() > 7) {
            this.entityData.set(DATA_SHAKES, this.tickCount);
        }
        if (this.caught != victim) {
            this.caught = victim;
            level.playSound(null, victim.getX(), victim.getY() + 1.0, victim.getZ(), SoundEvents.COBWEB_STEP, SoundSource.HOSTILE, 1.3f, 0.6f);
            this.alarm(level, victim);
        }
        if (this.torn % 9 == 0) {
            this.bits(level, victim.getEyePosition(), 4);
        }
    }

    /** Die Fäden zittern: Jede Spinne in der Nähe weiß, wo jemand hängt. */
    private void alarm(ServerLevel level, LivingEntity victim) {
        if (Fight.valid(victim) == null) {
            return;
        }
        for (Mob spider : level.getEntitiesOfClass(Mob.class, new AABB(victim.blockPosition()).inflate(18.0), m -> m instanceof SilkWalker && m.isAlive() && m.getTarget() == null && m.canAttack(victim))) {
            if (spider instanceof CrawlingSpider crawling && crawling.crawler() != null) {
                crawling.crawler().lurk(false);
            }
            spider.setTarget(victim);
        }
    }

    /** Hält es noch an beiden Seiten? */
    private boolean anchored(ServerLevel level) {
        double w = this.wide() / 2.0 + 0.4;
        Vec3 along = this.across() ? new Vec3(w, 0.5, 0.0) : new Vec3(0.0, 0.5, w);
        Direction way = this.across() ? Direction.EAST : Direction.SOUTH;
        return CrawlPath.firm(level, BlockPos.containing(this.position().add(along)), way.getOpposite())
                && CrawlPath.firm(level, BlockPos.containing(this.position().add(-along.x, along.y, -along.z)), way);
    }

    private void bits(ServerLevel level, Vec3 at, int count) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()), at.x, at.y, at.z, count, 0.25, 0.25, 0.25, 0.05);
    }

    private void rip(ServerLevel level, int strings) {
        double w = this.across() ? this.wide() * 0.35 : 0.05;
        double d = this.across() ? 0.05 : this.wide() * 0.35;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()), this.getX(), this.getY() + this.high() * 0.5, this.getZ(), 40, w, this.high() * 0.3, d, 0.05);
        level.playSound(null, this.getX(), this.getY() + 1.0, this.getZ(), SoundEvents.COBWEB_BREAK, SoundSource.HOSTILE, 1.2f, 0.8f);
        if (strings > 0) {
            this.spawnAtLocation(level, new ItemStack(Items.STRING, strings));
        }
        this.discard();
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isRemoved() || source.getEntity() instanceof SilkWalker) {
            return false;
        }
        ItemStack tool = source.getEntity() instanceof LivingEntity hitter && source.isDirect() ? hitter.getMainHandItem() : ItemStack.EMPTY;
        if (tool.getItem() instanceof ShearsItem) {
            this.rip(level, 1 + this.random.nextInt(2));
            return true;
        }
        if (tool.is(ItemTags.SWORDS) || tool.is(ItemTags.AXES)) {
            this.rip(level, this.random.nextInt(2));
            return true;
        }
        this.health -= Math.max(1.0f, amount);
        this.entityData.set(DATA_SHAKES, this.tickCount);
        this.bits(level, this.position().add(0.0, this.high() * 0.5, 0.0), 10);
        level.playSound(null, this.getX(), this.getY() + 1.0, this.getZ(), SoundEvents.COBWEB_HIT, SoundSource.HOSTILE, 1.0f, 0.9f);
        if (this.health <= 0.0f) {
            this.rip(level, 0);
        }
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
