package io.github.sirschrolli.kingdomsatwar.tourney;

import io.github.sirschrolli.kingdomsatwar.registry.Tourneys;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Die Turniertafel (seit 3.0.5): eine bemalte Tafel unter einem kleinen Dach, auf zwei Pfosten – zwei gekreuzte Lanzen hinter einem
 * Wappenschild, darüber Wimpel. Neben die {@link Lists Schranken} gestellt, ist sie der Platz des Herolds: Rechtsklick zeigt die
 * Rangliste der Ritter und nimmt die Meldung zum Turnier an; ihr {@link TourneyBoardBlockEntity Blockobjekt} führt das Turnier.
 */
public class TourneyBoardBlock extends HorizontalDirectionalBlock implements EntityBlock {
    /** Die Form mit der Vorderseite nach Norden: die Pfosten, die Tafel und das Dach. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.box(1, 0, 7, 3, 15, 9), Block.box(13, 0, 7, 15, 15, 9), Block.box(0, 4, 6, 16, 15, 8),
            Block.box(0, 15, 5, 16, 16, 10)));

    public TourneyBoardBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** Die bemalte Seite zum Spieler. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TourneyBoardBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != Tourneys.TOURNEY_BOARD_ENTITY.get()) {
            return null;
        }
        return (lvl, pos, st, entity) -> TourneyBoardBlockEntity.serverTick((ServerLevel) lvl, (TourneyBoardBlockEntity) entity);
    }

    /** Rechtsklick: das Fenster des Herolds (Rangliste, Meldung). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer
                && server.getBlockEntity(pos) instanceof TourneyBoardBlockEntity board) {
            Tournament.open(server, serverPlayer, board, null, false);
        }
        return InteractionResult.SUCCESS;
    }
}
