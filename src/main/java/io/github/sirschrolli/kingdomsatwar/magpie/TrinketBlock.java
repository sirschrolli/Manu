package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Glänzendes an einer Schnur (seit 2.0): So schmücken die Elstern ihr Nest. Es dreht sich im Wind, glitzert und klirrt manchmal; was es ist, hängt davon ab, wo es hängt. */
public class TrinketBlock extends Block implements EntityBlock {
    /** So viele verschiedene Dinge gibt es (Modelle „tand_0“ …). */
    public static final int KINDS = 7;
    private static final VoxelShape SHAPE = Block.box(5.0, 1.0, 5.0, 11.0, 16.0, 11.0);

    public TrinketBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** Was hier hängt. */
    public static int kind(BlockPos pos) {
        long h = pos.getX() * 341_873_128_712L ^ pos.getZ() * 132_897_987_541L ^ pos.getY() * 42_317_861L;
        h ^= h >>> 29;
        h *= 0x9E3779B97F4A7C15L;
        return (int) Math.floorMod(h >>> 33, (long) KINDS);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Es braucht etwas, woran es hängt. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState above = level.getBlockState(pos.above());
        return !above.isAir() && !above.canBeReplaced() && !(above.getBlock() instanceof TrinketBlock);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return direction == Direction.UP && !this.canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TrinketBlockEntity(pos, state);
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int data) {
        return level.getBlockEntity(pos) instanceof TrinketBlockEntity block && block.triggerEvent(id, data);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean isPrecise) {
        if (level instanceof ServerLevel server && entity instanceof LivingEntity && !entity.isSpectator() && this.reaches(state, pos, entity)
                && level.getBlockEntity(pos) instanceof TrinketBlockEntity block && level.getGameTime() > block.quiet) {
            block.quiet = level.getGameTime() + this.pause();
            level.blockEvent(pos, this, 1, 0);
            this.touched(server, pos, entity);
        }
    }

    /** Stößt er wirklich daran? */
    protected boolean reaches(BlockState state, BlockPos pos, Entity entity) {
        return entity.getBoundingBox().intersects(SHAPE.bounds().move(pos));
    }

    protected int pause() {
        return 24;
    }

    protected void touched(ServerLevel level, BlockPos pos, Entity by) {
        level.playSound(null, pos, MagpieGuild.JINGLE.get(), SoundSource.BLOCKS, 0.5f, 0.9f + level.getRandom().nextFloat() * 0.2f);
    }

    /** Im Wind: ein Klirren dann und wann, und wo Licht darauf fällt, blitzt es. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(90) == 0) {
            level.playLocalSound(pos, MagpieGuild.JINGLE.get(), SoundSource.AMBIENT, 0.16f, 0.85f + random.nextFloat() * 0.3f, false);
        }
        if (random.nextInt(7) == 0) {
            level.addParticle(new DustParticleOptions(0xFFF2C0, 0.45f), pos.getX() + 0.35 + random.nextDouble() * 0.3, pos.getY() + 0.15 + random.nextDouble() * 0.45, pos.getZ() + 0.35 + random.nextDouble() * 0.3, 0.0, 0.0, 0.0);
        }
    }
}
