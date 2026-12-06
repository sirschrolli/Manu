package io.github.sirschrolli.kingdomsatwar.block.dungeon;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Der Pfeilschlitz (seit 3.2.5): eine steinerne Fratze in der Mauer eines Dungeons, aus deren Mund im Takt der Falle Pfeile schießen
 * ({@link io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTraps}). Ihr Stein passt zur Art des Dungeons. Lässt sich nicht abbauen.
 */
public class DungeonDartTrapBlock extends HorizontalDirectionalBlock {
    public static final EnumProperty<DungeonTheme> THEME = DungeonGateBlock.THEME;

    public DungeonDartTrapBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH).setValue(THEME, DungeonTheme.CRYPT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, THEME);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }
}
