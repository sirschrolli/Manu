package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Die Trophäe eines Endgegners der Dungeons (seit 3.2.5): ein Sockel aus poliertem Schwarzstein mit Goldband, darauf der Endgegner im
 * Kleinen – sein eigenes Bild, in seiner Rüstung, wie er im Dungeon stand, dem zugewandt, der die Trophäe aufstellt. Den kleinen Gegner
 * zeichnet {@code client.dungeon.DungeonTrophyRenderer}; er atmet und bewegt sich ein wenig, wie er es lebend tat.
 */
public class DungeonTrophyBlock extends HorizontalDirectionalBlock implements EntityBlock {
    /** Höhe der Oberkante des Sockels (in Sechzehntel Blöcken). */
    public static final float PEDESTAL = 5.0f;
    private static final VoxelShape SHAPE = Shapes.or(Block.column(14.0, 0.0, 3.0), Block.column(12.0, 3.0, PEDESTAL),
            Block.column(8.0, PEDESTAL, 15.0));

    private final Supplier<? extends EntityType<?>> boss;

    public DungeonTrophyBlock(Supplier<? extends EntityType<?>> boss, Properties properties) {
        super(properties);
        this.boss = boss;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    /** Wessen Trophäe es ist. */
    public EntityType<?> boss() {
        return this.boss.get();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Der kleine Gegner blickt den an, der ihn aufstellt. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DungeonTrophyBlockEntity(pos, state);
    }
}
