package io.github.sirschrolli.kingdomsatwar.temple;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ein Stück eines Tempeltors (seit 3.3.0): drei Blöcke breit, vier hoch, eine schwere Platte aus Sandstein mit einer goldenen Sonne.
 * {@link #COLUMN} und {@link #ROW} sagen, welches Stück des Bildes der Block zeigt; {@link #STAGE} ist, wie weit das Tor in den Boden
 * gesunken ist (0 zu, 4 ganz offen) – ein Block zeigt das Stück, das {@code STAGE} Reihen über ihm war, oder nichts. Die Rätseltür
 * ({@link Lock#PUZZLE}) öffnet sich, wenn die Symbolsteine stimmen, und schließt sich, wenn jemand das Idol nimmt; das Fluchttor
 * ({@link Lock#EXIT}) öffnet sich mit dem Idol. Unzerstörbar.
 */
public class TempleDoorBlock extends HorizontalDirectionalBlock {
    public static final IntegerProperty COLUMN = IntegerProperty.create("column", 0, 2);
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, 3);
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 4);
    public static final EnumProperty<Lock> LOCK = EnumProperty.create("lock", Lock.class);
    public static final int ROWS = 4;
    public static final int COLUMNS = 3;

    public enum Lock implements StringRepresentable {
        PUZZLE, EXIT;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public TempleDoorBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(COLUMN, 1).setValue(ROW, 0)
                .setValue(STAGE, 0).setValue(LOCK, Lock.PUZZLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, COLUMN, ROW, STAGE, LOCK);
    }

    /** Ein Stück des Tors, wie es der Tempel setzt (geschlossen). */
    public BlockState piece(Direction facing, int column, int row, Lock lock) {
        return this.defaultBlockState().setValue(FACING, facing).setValue(COLUMN, column).setValue(ROW, row).setValue(LOCK, lock);
    }

    /** Ist an dieser Stelle noch Tor (oder schon Durchgang)? */
    public static boolean solid(BlockState state) {
        return state.getValue(ROW) + state.getValue(STAGE) < ROWS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return solid(state) ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return solid(state) ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !solid(state) && type != PathComputationType.WATER;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return !solid(state);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        TempleTraps.stepDoor(level, pos);
    }
}
