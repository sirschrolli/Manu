package io.github.sirschrolli.kingdomsatwar.block.secret;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Ein Wandleuchter als verborgener Schalter (seit 3.2.3): der Kerzenleuchter (eine Kerze auf einer Tropfschale an einem eisernen Arm)
 * oder der Fackelhalter (eine Fackel in einem eisernen Ring). Er hängt an einer Wand und leuchtet; zieht man an ihm, neigt er sich
 * nach unten – und irgendwo in der Nähe öffnet sich etwas.
 */
public class SconceBlock extends SecretSwitchBlock {
    private static final Map<Direction, VoxelShape> CANDLE = Shapes.rotateHorizontal(Block.box(6, 3, 8, 10, 13.5, 16));
    private static final Map<Direction, VoxelShape> TORCH = Shapes.rotateHorizontal(Block.box(5.5, 2, 5, 10.5, 13, 16));

    private final boolean torch;

    /**
     * @param torch der Fackelhalter (sonst der Kerzenleuchter)
     */
    public SconceBlock(boolean torch, Properties properties) {
        super(properties);
        this.torch = torch;
    }

    public boolean torch() {
        return this.torch;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (this.torch ? TORCH : CANDLE).get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos wall = pos.relative(facing.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState();
        for (Direction direction : context.getNearestLookingDirections()) {
            if (direction.getAxis().isHorizontal()) {
                state = state.setValue(FACING, direction.getOpposite());
                if (state.canSurvive(context.getLevel(), context.getClickedPos())) {
                    return state;
                }
            }
        }
        return null;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return direction.getOpposite() == state.getValue(FACING) && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    /** Ist das der Fackelhalter (sonst der Kerzenleuchter)? */
    public boolean isTorch() {
        return this.torch;
    }

    /** Wo die Flamme sitzt (Welt): an der Spitze der Kerze oder Fackel – gezogen dort, wo die geneigte Spitze dann ist. */
    public double[] flame(BlockState state, BlockPos pos) {
        boolean pulled = state.getValue(PULLED);
        double[] tip = this.torch ? (pulled ? new double[] {8, 9.8, 6.3} : new double[] {8, 11.3, 8.4})
                : (pulled ? new double[] {8, 11.2, 7.1} : new double[] {8, 13.8, 10});
        double[] at = at(state.getValue(FACING), tip[0], tip[1], tip[2]);
        return new double[] {pos.getX() + at[0], pos.getY() + at[1], pos.getZ() + at[2]};
    }

    /** Die Flamme: an der Kerze ein kleines Flämmchen, an der Fackel Feuer und Rauch – geneigt dort, wo die Spitze dann ist. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double[] flame = this.flame(state, pos);
        double x = flame[0];
        double y = flame[1];
        double z = flame[2];
        if (this.torch) {
            level.addParticle(ParticleTypes.SMOKE, x, y, z, 0.0, 0.0, 0.0);
            level.addParticle(ParticleTypes.FLAME, x, y, z, 0.0, 0.0, 0.0);
        } else {
            // wie eine Kerze: die Flamme bei jedem Aufruf (sonst brennt sie nur ab und zu), manchmal Rauch und ihr leises Knistern
            float f = random.nextFloat();
            if (f < 0.3F) {
                level.addParticle(ParticleTypes.SMOKE, x, y, z, 0.0, 0.0, 0.0);
                if (f < 0.17F) {
                    level.playLocalSound(x, y, z, SoundEvents.CANDLE_AMBIENT, SoundSource.BLOCKS, 1.0F + random.nextFloat(),
                            random.nextFloat() * 0.7F + 0.3F, false);
                }
            }
            level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0.0, 0.0, 0.0);
        }
    }

    /** Ein Punkt des Modells (in Pixeln, Vorderseite nach Norden) in Blockkoordinaten für diese Blickrichtung. */
    static double[] at(Direction facing, double x, double y, double z) {
        double rx = switch (facing) {
            case EAST -> 16 - z;
            case SOUTH -> 16 - x;
            case WEST -> z;
            default -> x;
        };
        double rz = switch (facing) {
            case EAST -> x;
            case SOUTH -> 16 - z;
            case WEST -> 16 - x;
            default -> z;
        };
        return new double[] {rx / 16.0, y / 16.0, rz / 16.0};
    }

    @Override
    protected void pullSound(ServerLevel level, BlockPos pos, boolean pulled) {
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, pulled ? 0.5f : 0.3f, pulled ? 0.55f : 0.45f);
        if (pulled) {
            level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.6f, 0.7f);
        }
    }
}
