package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Eine Schnur mit Glöckchen, quer über den Weg gespannt (seit 2.0). Sie hängt so tief, dass anstößt, wer aufrecht geht, und so hoch, dass darunter durchkommt, wer sich duckt. Im Nest der
 * Elstern ruft sie die ganze Bande; zu Hause verrät sie, dass jemand kommt.
 */
public class BellStringBlock extends TrinketBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /** Unterkante der Glöckchen (Blöcke über dem Boden dieses Blocks): zwischen dem Scheitel eines Geduckten (1,5) und dem eines Stehenden (1,8), wenn der Block in Kopfhöhe hängt. */
    private static final double LOW = 0.58;
    private static final VoxelShape ALONG_X = Block.box(0.0, LOW * 16.0, 6.0, 16.0, 16.0, 10.0);
    private static final VoxelShape ALONG_Z = Block.box(6.0, LOW * 16.0, 0.0, 10.0, 16.0, 16.0);

    public BellStringBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.X));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getClockWise().getAxis());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90
                ? state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }

    /** Sie ist von Wand zu Wand gespannt: Oben braucht sie nichts. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return true;
    }

    @Override
    protected boolean reaches(BlockState state, BlockPos pos, Entity entity) {
        // (wer im Nest wohnt, weiß, wo sie hängt)
        return !(entity instanceof ThiefEntity && Nest.knows(entity)) && entity.getBoundingBox().intersects((state.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z).bounds().move(pos));
    }

    @Override
    protected int pause() {
        return 50;
    }

    @Override
    protected void touched(ServerLevel level, BlockPos pos, Entity by) {
        level.playSound(null, pos, MagpieGuild.BELLS.get(), SoundSource.BLOCKS, 1.3f, 0.95f + level.getRandom().nextFloat() * 0.1f);
        for (Direction.Axis axis : new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z}) {       // die Nachbarn schwingen mit
            for (int step = -1; step <= 1; step += 2) {
                BlockPos next = pos.relative(axis, step);
                if (level.getBlockState(next).is(this)) {
                    level.blockEvent(next, this, 1, 0);
                    if (level.getBlockEntity(next) instanceof TrinketBlockEntity block) {
                        block.quiet = level.getGameTime() + this.pause();
                    }
                }
            }
        }
        if (by instanceof ThiefEntity thief) {
            Heists.rang(level, thief);
        } else {
            Nest.rings(level, pos, by);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {}
}
