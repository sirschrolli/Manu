package io.github.sirschrolli.kingdomsatwar.temple;

import io.github.sirschrolli.kingdomsatwar.registry.TempleGear;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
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
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Der rollende Felsen (seit 3.3.0): eine Kugel aus Sandstein, knapp drei Blöcke hoch, die aus einer {@link BoulderTrapBlock Felsenfalle}
 * fällt und dann in eine Richtung rollt – erst langsam, dann immer schneller, bergab noch schneller; ein wenig langsamer als jemand, der
 * rennt, schneller als jeder, der geht. Wen sie erfasst, den zermalmt sie fast und schleudert ihn vor sich her; was keinen Halt hat
 * (Fackeln, Pflanzen, Spinnweben), walzt sie nieder. An der ersten Wand und an jeder Stufe zerschellt sie.
 */
public class RollingBoulderEntity extends Entity {
    public static final float SIZE = 2.8f;
    public static final double RADIUS = SIZE / 2.0;
    /** Die größte Geschwindigkeit auf ebenem Boden (Blöcke je Tick); wer rennt, ist schneller (0,28). */
    public static final double MAX_SPEED = 0.265;
    private static final double ACCEL = 0.011;
    private static final double SLOPE_ACCEL = 0.02;
    private static final EntityDataAccessor<Direction> DATA_DIRECTION = SynchedEntityData.defineId(RollingBoulderEntity.class,
            EntityDataSerializers.DIRECTION);

    private double speed;
    private double fall;
    private final Map<UUID, Integer> hits = new HashMap<>();
    /** Im Client: wie weit sie sich schon gedreht hat (Bogenmaß), für das Bild. */
    public float roll;
    public float rollO;
    private double lastX;
    private double lastZ;
    private boolean seen;

    public RollingBoulderEntity(EntityType<? extends RollingBoulderEntity> type, Level level) {
        super(type, level);
    }

    /** Lässt einen Felsen unter der Falle bei {@code trap} herabfallen; er rollt nach {@code direction}. */
    public static @Nullable RollingBoulderEntity drop(ServerLevel level, BlockPos trap, Direction direction) {
        RollingBoulderEntity boulder = new RollingBoulderEntity(TempleGear.ROLLING_BOULDER.get(), level);
        boulder.setPos(trap.getX() + 0.5, trap.getY() - SIZE - 0.02, trap.getZ() + 0.5);
        boulder.entityData.set(DATA_DIRECTION, direction.getAxis().isHorizontal() ? direction : Direction.NORTH);
        if (!level.noBlockCollision(boulder, boulder.getBoundingBox().deflate(0.25))) {
            return null;
        }
        level.addFreshEntity(boulder);
        level.playSound(null, trap, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1.6f, 0.45f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SANDSTONE.defaultBlockState()), trap.getX() + 0.5,
                trap.getY() - 0.2, trap.getZ() + 0.5, 50, 0.8, 0.1, 0.8, 0.1);
        return boulder;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_DIRECTION, Direction.NORTH);
    }

    public Direction direction() {
        return this.entityData.get(DATA_DIRECTION);
    }

    public double speed() {
        return this.speed;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            this.clientTick();
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (this.tickCount > 1200 || this.getY() < level.getMinY()) {
            this.shatter(level);
            return;
        }
        Direction dir = this.direction();
        double y = this.getY();
        double floor = this.floorAt(this.getX(), this.getZ(), y + 0.6);
        // im Fall: schneller und schneller hinab, bis zum Boden
        if (y > floor + 1.0e-3) {
            this.fall = Math.max(-1.2, this.fall - 0.08);
            y = Math.max(floor, y + this.fall);
            if (y <= floor) {
                if (this.fall < -0.25) {
                    level.playSound(null, this.getX(), y, this.getZ(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.6f, 0.35f);
                    level.playSound(null, this.getX(), y, this.getZ(), SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 1.5f, 0.5f);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SANDSTONE.defaultBlockState()), this.getX(), y + 0.1,
                            this.getZ(), 40, 1.2, 0.1, 1.2, 0.1);
                }
                this.fall = 0.0;
            }
        } else {
            this.fall = 0.0;
            y = floor;
        }
        boolean grounded = y <= floor + 1.0e-3;
        if (grounded) {
            // bergab (der Boden vorn liegt tiefer) rollt sie schneller
            double ahead = this.floorAt(this.getX() + dir.getStepX() * 1.2, this.getZ() + dir.getStepZ() * 1.2, y + 0.6);
            boolean downhill = y - ahead > 0.2;
            double max = MAX_SPEED + (downhill ? 0.09 : 0.0);
            this.speed = Math.min(max, this.speed + ACCEL + (downhill ? SLOPE_ACCEL : 0.0));
        }
        double nx = this.getX() + dir.getStepX() * this.speed;
        double nz = this.getZ() + dir.getStepZ() * this.speed;
        if (this.speed > 0.0 && this.blocked(level, nx, y, nz, dir)) {
            this.shatter(level);
            return;
        }
        // eine flache Stufe (bis 0,6) nimmt sie mit
        double next = this.floorAt(nx, nz, y + 0.6);
        if (grounded && next > y && next - y <= 0.6) {
            y = next;
        }
        this.smash(level, nx, y, nz);
        this.setPos(nx, y, nz);
        this.hurtAround(level, dir);
        if (grounded && this.speed > 0.04 && this.tickCount % 5 == 0) {
            level.playSound(null, this.getX(), y + 1.0, this.getZ(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1.4f, 0.3f);
            level.playSound(null, this.getX(), y + 1.0, this.getZ(), SoundEvents.RAVAGER_STEP, SoundSource.BLOCKS, 1.2f, 0.5f);
            if (this.tickCount % 10 == 0) {
                // der Boden bebt unter dem, der vor ihr herläuft
                for (net.minecraft.server.level.ServerPlayer player : level.players()) {
                    double d = player.distanceTo(this);
                    if (d < 14.0) {
                        io.github.sirschrolli.kingdomsatwar.network.ModNetwork.send(player,
                                new io.github.sirschrolli.kingdomsatwar.network.ScreenShakePayload(0.3f * (float) (1.0 - d / 14.0), 12));
                    }
                }
            }
        }
    }

    /** Die Oberkante des Bodens unter (x, z), gesucht von {@code top} an abwärts (höchstens fünf Blöcke). */
    private double floorAt(double x, double z, double top) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(top), Mth.floor(z));
        for (int i = 0; i <= 5; i++) {
            BlockState state = this.level().getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(this.level(), pos);
            if (!shape.isEmpty()) {
                double surface = pos.getY() + shape.max(Direction.Axis.Y);
                if (surface <= top + 1.0e-3) {
                    return surface;
                }
            }
            pos.move(Direction.DOWN);
        }
        return top - 6.0;
    }

    /** Steht vor ihr eine Wand (oder eine Stufe höher als 0,6)? */
    private boolean blocked(ServerLevel level, double x, double y, double z, Direction dir) {
        double fx = x + dir.getStepX() * RADIUS;
        double fz = z + dir.getStepZ() * RADIUS;
        Direction across = dir.getClockWise();
        for (double a : new double[] {-1.0, 0.0, 1.0}) {
            for (double h : new double[] {0.7, 1.4, 2.3}) {
                BlockPos pos = BlockPos.containing(fx + across.getStepX() * a, y + h, fz + across.getStepZ() * a);
                BlockState state = level.getBlockState(pos);
                VoxelShape shape = state.getCollisionShape(level, pos);
                if (!shape.isEmpty() && pos.getY() + shape.max(Direction.Axis.Y) > y + 0.6) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Was keinen Halt hat und ihr im Weg liegt, walzt sie nieder (Fackeln, Pflanzen, Spinnweben …). */
    private void smash(ServerLevel level, double x, double y, double z) {
        AABB box = new AABB(x - RADIUS + 0.2, y + 0.05, z - RADIUS + 0.2, x + RADIUS - 0.2, y + SIZE - 0.1, z + RADIUS - 0.2);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY,
                box.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !state.getFluidState().isEmpty() || state.getDestroySpeed(level, pos) < 0.0f
                    || state.getBlock() instanceof TempleDoorBlock || state.getBlock() instanceof BrittleTileBlock
                    || !state.getCollisionShape(level, pos).isEmpty()) {
                continue;
            }
            level.destroyBlock(pos, true, this);
        }
    }

    private void hurtAround(ServerLevel level, Direction dir) {
        if (this.speed < 0.04) {
            return;
        }
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.15), TempleTraps::hurtable)) {
            int last = this.hits.getOrDefault(victim.getUUID(), -100);
            if (this.tickCount - last < 10) {
                continue;
            }
            this.hits.put(victim.getUUID(), this.tickCount);
            float damage = (float) (4.0 + 40.0 * this.speed);
            DamageSource source = TempleTraps.boulder(level, this);
            if (victim.hurtServer(level, source, damage)) {
                double push = 0.6 + 2.6 * this.speed;
                victim.push(dir.getStepX() * push, 0.45, dir.getStepZ() * push);
                victim.needsSync = true;
                level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5f, 0.6f);
            }
        }
    }

    /** Sie zerschellt: Splitter, Staub, ein Krachen – und weg ist sie. */
    public void shatter(ServerLevel level) {
        double x = this.getX();
        double y = this.getY() + RADIUS;
        double z = this.getZ();
        level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.8f, 0.55f);
        level.playSound(null, x, y, z, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 2.0f, 0.45f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SANDSTONE.defaultBlockState()), x, y, z, 160, 1.0, 1.0, 1.0, 0.2);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SMOOTH_SANDSTONE.defaultBlockState()), x, y, z, 60, 1.2, 0.8,
                1.2, 0.15);
        level.sendParticles(ParticleTypes.POOF, x, y, z, 24, 1.0, 0.8, 1.0, 0.03);
        this.discard();
    }

    private void clientTick() {
        this.rollO = this.roll;
        if (!this.seen) {
            this.lastX = this.getX();
            this.lastZ = this.getZ();
            this.seen = true;
        }
        double dx = this.getX() - this.lastX;
        double dz = this.getZ() - this.lastZ;
        double moved = Math.sqrt(dx * dx + dz * dz);
        this.lastX = this.getX();
        this.lastZ = this.getZ();
        this.roll += (float) (moved / RADIUS);
        if (moved > 0.05 && this.random.nextInt(2) == 0) {
            Direction dir = this.direction();
            for (int i = 0; i < 2; i++) {
                double side = (this.random.nextDouble() - 0.5) * 2.2;
                this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SANDSTONE.defaultBlockState()),
                        this.getX() - dir.getStepX() * 1.1 + dir.getClockWise().getStepX() * side, this.getY() + 0.1,
                        this.getZ() - dir.getStepZ() * 1.1 + dir.getClockWise().getStepZ() * side, 0.0, 0.08, 0.0);
            }
        }
    }

    /** Wie weit sie sich gedreht hat (Bogenmaß), zwischen zwei Ticks. */
    public float roll(float partialTicks) {
        return Mth.lerp(partialTicks, this.rollO, this.roll);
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
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        Direction dir = Direction.byName(input.getStringOr("Direction", "north"));
        this.entityData.set(DATA_DIRECTION, dir != null && dir.getAxis().isHorizontal() ? dir : Direction.NORTH);
        this.speed = input.getDoubleOr("Speed", 0.0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putString("Direction", this.direction().getSerializedName());
        output.putDouble("Speed", this.speed);
    }
}
