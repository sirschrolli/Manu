package io.github.sirschrolli.kingdomsatwar.block.dungeon;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Die Düse (seit 3.2.5): ein Gitter im Boden eines Dungeons, aus dem im Takt der Falle etwas schießt – in der Schmiede Flammen, im
 * Eisgewölbe eisiger Frost, im versunkenen Tempel kochender Dampf, in der Gruft giftiger Dunst
 * ({@link io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTraps}). Lässt sich nicht abbauen.
 */
public class DungeonVentBlock extends Block {
    public static final EnumProperty<DungeonTheme> THEME = DungeonGateBlock.THEME;

    public DungeonVentBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(THEME, DungeonTheme.FORGE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(THEME);
    }
}
