package io.github.sirschrolli.kingdomsatwar.volcano;

import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Volcanic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.PositionPath;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Eine Lavabombe (seit 3.7.1): ein glühender Brocken, den ein ausbrechender Vulkan in hohem Bogen aus dem Krater schleudert – mit einer
 * Fahne aus Feuer und Rauch. Wo er aufschlägt, birst er: Wer nahe steht, wird getroffen (wie von einer kleinen Explosion, die aber keine
 * Blöcke zerstört), ringsum fängt es Feuer, und der Boden glüht als Vulkangestein nach. Im Wasser zischt er nur. Seinen Weg rechnen
 * Server und Spiel aus Start, Ziel und Alter (wie den Meteoriten); gespeichert wird er nicht.
 */
public class LavaBombEntity extends Entity {
    private static final EntityDataAccessor<org.joml.Vector3fc> DATA_FROM = SynchedEntityData.defineId(LavaBombEntity.class,
            EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<BlockPos> DATA_TARGET = SynchedEntityData.defineId(LavaBombEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Long> DATA_BORN = SynchedEntityData.defineId(LavaBombEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_FLIGHT = SynchedEntityData.defineId(LavaBombEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_APEX = SynchedEntityData.defineId(LavaBombEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_SPIN = SynchedEntityData.defineId(LavaBombEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_AGE = SynchedEntityData.defineId(LavaBombEntity.class, EntityDataSerializers.INT);

    /** So stark birst sie (wie eine Explosion, aber ohne Blöcke zu zerstören). */
    public static final float BLAST = 1.6f;

    private int age;
    private boolean landed;

    public LavaBombEntity(EntityType<? extends LavaBombEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** Eine Lavabombe, die in {@code ticks} Takten von {@code from} im Bogen ({@code apex} Blöcke hoch) nach {@code target} fliegt. */
    public static LavaBombEntity thrown(ServerLevel level, Vec3 from, BlockPos target, int ticks, float apex) {
        LavaBombEntity bomb = new LavaBombEntity(Volcanic.LAVA_BOMB.get(), level);
        bomb.snapTo(from.x, from.y, from.z, 0.0f, 0.0f);
        bomb.entityData.set(DATA_FROM, new org.joml.Vector3f((float) from.x, (float) from.y, (float) from.z));
        bomb.entityData.set(DATA_TARGET, target.immutable());
        bomb.entityData.set(DATA_BORN, level.getGameTime());
        bomb.entityData.set(DATA_FLIGHT, Math.max(1, ticks));
        bomb.entityData.set(DATA_APEX, apex);
        bomb.entityData.set(DATA_SPIN, level.getRandom().nextInt(360));
        return bomb;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_FROM, new org.joml.Vector3f());
        builder.define(DATA_TARGET, BlockPos.ZERO);
        builder.define(DATA_BORN, 0L);
        builder.define(DATA_FLIGHT, 1);
        builder.define(DATA_APEX, 0.0f);
        builder.define(DATA_SPIN, 0);
        builder.define(DATA_AGE, 0);
    }

    public BlockPos target() {
        return this.entityData.get(DATA_TARGET);
    }

    public int flight() {
        return Math.max(1, this.entityData.get(DATA_FLIGHT));
    }

    /** Wie weit sie sich gedreht hat (Grad, für die Darstellung). */
    public float spin(float partialTicks) {
        return this.entityData.get(DATA_SPIN) + (this.tickCount + partialTicks) * 11.0f;
    }

    /** Wo sie nach {@code age} Takten ist: geradeaus vom Krater zum Ziel, dazu ein Bogen nach oben. */
    public Vec3 at(double age) {
        org.joml.Vector3fc from = this.entityData.get(DATA_FROM);
        Vec3 start = new Vec3(from.x(), from.y(), from.z());
        Vec3 end = Vec3.atBottomCenterOf(this.target());
        double f = Mth.clamp(age / this.flight(), 0.0, 1.0);
        return start.add(end.subtract(start).scale(f)).add(0.0, 4.0 * this.entityData.get(DATA_APEX) * f * (1.0 - f), 0.0);
    }

    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return new InterpolationHandler.NoOpInterpolationHandler() {
            @Override
            public boolean interpolateTo(@Nullable PositionPath position, float yRot, float xRot, boolean hasRotation) {
                return true;
            }
        };
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.age = Math.max(this.age + 1, this.entityData.get(DATA_AGE));
        } else {
            this.age = (int) (this.level().getGameTime() - this.entityData.get(DATA_BORN));
            this.entityData.set(DATA_AGE, this.age);
        }
        Vec3 from = this.position();
        Vec3 to = this.at(this.age);
        this.setPos(to);
        this.setDeltaMovement(to.subtract(from));
        if (this.level().isClientSide()) {
            if (this.age < this.flight()) {
                this.trail(from, to.subtract(from));
            }
            return;
        }
        if (this.age >= this.flight() && !this.landed) {
            this.landed = true;
            land((ServerLevel) this.level(), this.target(), this);
        }
        if (this.age > this.flight() + 2) {
            this.discard();
        }
    }

    /** Die Fahne: Feuer und Funken entlang des Wegs, dahinter Rauch. */
    private void trail(Vec3 from, Vec3 motion) {
        Level level = this.level();
        for (int i = 0; i < 3; i++) {
            Vec3 at = from.add(motion.scale(i / 3.0));
            level.addParticle(ParticleTypes.FLAME, at.x + (this.random.nextDouble() - 0.5) * 0.4, at.y + 0.45 + (this.random.nextDouble() - 0.5) * 0.4,
                    at.z + (this.random.nextDouble() - 0.5) * 0.4, 0.0, 0.01, 0.0);
        }
        if (this.random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.LAVA, this.getX(), this.getY() + 0.45, this.getZ(), 0.0, 0.0, 0.0);
        }
        level.addParticle(ParticleTypes.LARGE_SMOKE, from.x, from.y + 0.45, from.z, 0.0, 0.02, 0.0);
    }

    /**
     * Der Aufschlag bei {@code target} (dem ersten freien Block über dem Boden): Im Wasser zischt sie nur. Sonst birst sie, ringsum fängt
     * es Feuer, und der Boden darunter glüht als Vulkangestein (nur natürlicher Boden – an Bauten bleibt er, wie er ist).
     */
    public static void land(ServerLevel level, BlockPos target, @Nullable Entity bomb) {
        RandomSource random = level.getRandom();
        Vec3 at = Vec3.atBottomCenterOf(target);
        if (level.getFluidState(target).is(FluidTags.WATER) || level.getFluidState(target.below()).is(FluidTags.WATER)) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 2.0f, 0.8f);
            level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.5, at.z, 16, 0.6, 0.4, 0.6, 0.02);
            return;
        }
        level.explode(bomb, at.x, at.y + 0.3, at.z, BLAST, false, Level.ExplosionInteraction.NONE);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 2.0f, 0.7f);
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.4, at.z, 14, 0.6, 0.3, 0.6, 0.0);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.4, at.z, 18, 0.8, 0.4, 0.8, 0.04);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.6, at.z, 10, 0.7, 0.4, 0.7, 0.02);
        // der Boden glüht nach
        BlockPos ground = target.below();
        if (natural(level.getBlockState(ground))) {
            level.setBlock(ground, (random.nextInt(4) == 0 ? Blocks.MAGMA_BLOCK : ModBlocks.GLOWING_VOLCANIC_ROCK.get()).defaultBlockState(),
                    Block.UPDATE_ALL);
        }
        // ringsum brennt es kurz – aber nur auf dem kahlen Gestein und der Asche des Bergs (sonst stünde gleich die ganze Savanne in
        // Flammen; Waldbrände sind etwas eigenes)
        for (int k = 0; k < 7; k++) {
            BlockPos spot = target.offset(random.nextInt(5) - 2, random.nextInt(3) - 1, random.nextInt(5) - 2);
            if (level.getBlockState(spot).isAir() && volcanic(level.getBlockState(spot.below()))
                    && BaseFireBlock.canBePlacedAt(level, spot, Direction.UP) && random.nextFloat() < 0.55f) {
                level.setBlock(spot, BaseFireBlock.getState(level, spot), Block.UPDATE_ALL);
            }
        }
    }

    /**
     * Ist das kahles Gestein oder Asche eines Vulkans (worauf nichts wächst, was weiterbrennen könnte)? Nicht das glühende Gestein und
     * Magma: darauf erlischt ein Feuer nie.
     */
    static boolean volcanic(BlockState state) {
        return state.is(ModBlocks.ASH_BLOCK.get()) || state.is(ModBlocks.CINDER_SOIL.get()) || state.is(ModBlocks.VOLCANIC_ROCK.base())
                || state.is(ModBlocks.COBBLED_VOLCANIC_ROCK.base()) || state.is(Blocks.BASALT) || state.is(Blocks.BLACKSTONE);
    }

    /** Ist das natürlicher Boden (nicht etwas Gebautes)? */
    static boolean natural(BlockState state) {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.STONE) || state.is(Blocks.ANDESITE)
                || state.is(Blocks.DIORITE) || state.is(Blocks.GRANITE) || state.is(Blocks.TUFF) || state.is(BlockTags.TERRACOTTA)
                || state.is(ModBlocks.ASH_BLOCK.get()) || state.is(ModBlocks.CINDER_SOIL.get()) || state.is(ModBlocks.VOLCANIC_ROCK.base())
                || state.is(ModBlocks.COBBLED_VOLCANIC_ROCK.base()) || state.is(Blocks.BASALT) || state.is(Blocks.BLACKSTONE);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256.0 * 256.0;
    }

    @Override
    public boolean isOnFire() {
        return true;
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
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
