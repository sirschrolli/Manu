package io.github.sirschrolli.kingdomsatwar.clockwork;

import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBoss;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Sprungfeder (seit 3.3.6): eine Platte aus Messing auf einer starken Feder. Wer darauf tritt, den schleudert sie hoch in die Luft und ein
 * Stück voran (wer schleicht, kann vorsichtig darüber gehen); danach braucht sie {@link #RELOAD_TICKS}, bis sie wieder gespannt ist. Wer
 * auf sie fällt, den fängt sie ab – kein Fallschaden. Im Uhrwerk liegen sie in den Kammern; man kann sie auch selbst bauen.
 */
public class SpringPlateBlock extends Block {
    public static final BooleanProperty SPRUNG = BooleanProperty.create("sprung");
    /** Wie stark sie nach oben schleudert (Blöcke je Tick; etwa fünf Blöcke hoch). */
    public static final double LAUNCH = 0.92;
    /** Wie stark sie voran schleudert. */
    public static final double FORWARD = 0.55;
    public static final int RELOAD_TICKS = 12;
    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0);
    private static final VoxelShape SPRUNG_SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 2.0, 16.0);

    public SpringPlateBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(SPRUNG, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SPRUNG);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // (ausgelöst steht die Platte hoch – man steht aber auf dem Sockel)
        return state.getValue(SPRUNG) ? SPRUNG_SHAPE : SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (direction == Direction.DOWN && !this.canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!state.getValue(SPRUNG) && launches(entity)) {
            launch(level, pos, state, entity);
        }
        super.stepOn(level, pos, state, entity);
    }

    /** Wer auf sie fällt, den fängt sie ab (kein Fallschaden). */
    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
        entity.causeFallDamage(fallDistance, 0.0f, level.damageSources().fall());
    }

    /** Schleudert sie dieses Wesen? (Wer schleicht, Zuschauer und die Herren der Dungeons nicht.) */
    public static boolean launches(Entity entity) {
        if (entity instanceof Player player) {
            return !player.isSpectator() && !player.isShiftKeyDown() && !player.getAbilities().flying;
        }
        return entity instanceof LivingEntity && !(entity instanceof MiniBoss) && !entity.isShiftKeyDown();
    }

    /** Die Feder schnellt hoch: das Wesen fliegt hinauf und voran, die Platte steht eine Weile hoch, bis sie wieder gespannt ist. */
    public static void launch(Level level, BlockPos pos, BlockState state, Entity entity) {
        Vec3 v = entity.getDeltaMovement();
        Vec3 flat = new Vec3(v.x, 0.0, v.z);
        Vec3 ahead;
        if (flat.lengthSqr() > 1.0e-4) {
            ahead = flat.normalize();
        } else {
            float yaw = entity.getYRot() * Mth.DEG_TO_RAD;
            ahead = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        }
        entity.setDeltaMovement(ahead.x * FORWARD, LAUNCH, ahead.z * FORWARD);
        entity.resetFallDistance();
        if (level instanceof ServerLevel server) {
            entity.needsSync = true;
            server.setBlock(pos, state.setValue(SPRUNG, true), Block.UPDATE_ALL);
            server.scheduleTick(pos, state.getBlock(), RELOAD_TICKS);
            server.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.8f, 1.5f);
            server.playSound(null, pos, SoundEvents.CROSSBOW_SHOOT, SoundSource.BLOCKS, 0.6f, 0.6f);
            server.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 8, 0.3, 0.1, 0.3, 0.1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(SPRUNG)) {
            level.setBlock(pos, state.setValue(SPRUNG, false), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.BLOCKS, 0.5f, 0.8f);
        }
    }
}
