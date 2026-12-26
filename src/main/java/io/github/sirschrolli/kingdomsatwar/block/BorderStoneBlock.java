package io.github.sirschrolli.kingdomsatwar.block;

import io.github.sirschrolli.kingdomsatwar.block.entity.BorderStoneBlockEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.war.RealmBorders;
import io.github.sirschrolli.kingdomsatwar.war.TownLand;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Der Grenzstein (seit 3.0.1): ein behauener Stein mit gerundetem Kopf, oben die Weisung (die Rille zeigt, wie die Grenze
 * läuft), auf beiden breiten Seiten das Wappen des Landes dahinter. Die Reiche setzen sie an ihre Grenzen
 * ({@link RealmBorders}); wer einen bricht, begeht Grenzfrevel. Ein Spieler steckt mit ihnen das Land seiner Siedlung ab
 * ({@link TownLand}) – abbauen kann diese Steine nur, wer die Siedlung regiert.
 */
public class BorderStoneBlock extends HorizontalDirectionalBlock implements EntityBlock {
    /** Die Form mit der Vorderseite nach Norden: der Stein und sein gerundeter Kopf. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.box(3, 0, 4.5, 13, 11, 11.5), Block.box(3.5, 11, 4.5, 12.5, 12, 11.5), Block.box(4.5, 12, 4.5, 11.5, 13, 11.5),
            Block.box(6, 13, 4.5, 10, 13.5, 11.5)));

    public BorderStoneBlock(Properties properties) {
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

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BorderStoneBlockEntity(pos, state);
    }

    /** Ein Spieler steckt sein Land ab: Ist der Platz nicht erlaubt, kommt der Stein zurück in die Tasche. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel server && placer instanceof ServerPlayer player) {
            TownLand.place(player, server, pos, stack);
        }
    }

    /** Rechtsklick: wessen Land auf beiden Seiten liegt. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            RealmBorders.describe(server, serverPlayer, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** Die Steine einer Siedlung kann nur abbauen, wer sie regiert. */
    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter getter, BlockPos pos) {
        if (getter instanceof ServerLevel server && !player.hasInfiniteMaterials()
                && server.getBlockEntity(pos) instanceof BorderStoneBlockEntity stone && stone.town() != null) {
            Town town = Towns.of(server.getServer()).byId(stone.town());
            if (town != null && !town.mayManage(player.getUUID())) {
                return 0.0f;
            }
        }
        return super.getDestroyProgress(state, player, getter, pos);
    }

    /** Wer einen Grenzstein der Reiche bricht, begeht Grenzfrevel. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer
                && server.getBlockEntity(pos) instanceof BorderStoneBlockEntity stone && stone.betweenRealms()) {
            RealmBorders.desecrate(server, serverPlayer, stone);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Die Grenzsteine der Reiche geben nichts her (sonst wäre jeder Grenzfrevel ein Gewinn); die eigenen kommen zurück. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        BlockEntity entity = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (entity instanceof BorderStoneBlockEntity stone && stone.betweenRealms()) {
            return List.of();
        }
        return super.getDrops(state, params);
    }

    /** Ist ein Stein des eigenen Landes fort (abgebaut, gesprengt), schrumpft das Land. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        TownLand.removed(level, pos);
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }
}
