package io.github.sirschrolli.kingdomsatwar.block.jail;

import io.github.sirschrolli.kingdomsatwar.bounty.Jail;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Das Pult des Kerkermeisters (seit 3.2.4): ein Schreibpult mit dem aufgeschlagenen Kerkerbuch und dem Schlüsselbund. Wer hier
 * Gefesselte an der Kette führt, gibt sie ab – sie kommen auf freie Pritschen in der Nähe –; dann zeigt das Buch, wer einsitzt, und
 * man entscheidet über Lösegeld oder Kopfgeld (siehe {@link Jail}).
 */
public class JailLedgerBlock extends HorizontalDirectionalBlock {
    /** Vorderseite (wo man steht) nach Norden; das Buch liegt auf der Platte. */
    private static final VoxelShape NORTH = Shapes.or(Block.box(0, 12, 0, 16, 14, 16), Block.box(1, 0, 1, 3, 12, 3), Block.box(13, 0, 1, 15, 12, 3),
            Block.box(1, 0, 13, 3, 12, 15), Block.box(13, 0, 13, 15, 12, 15), Block.box(1, 9, 1, 15, 12, 15), Block.box(2, 14, 3, 14, 15, 13));
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(NORTH);

    public JailLedgerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Die Vorderseite zeigt zum Spieler, der es aufstellt. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** Rechtsklick: abgeben, wen man an der Kette führt, und das Kerkerbuch aufschlagen. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (player instanceof ServerPlayer server) {
            Jail.use(server, pos);
        }
        return InteractionResult.SUCCESS;
    }
}
