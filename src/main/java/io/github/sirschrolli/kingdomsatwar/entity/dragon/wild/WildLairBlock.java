package io.github.sirschrolli.kingdomsatwar.entity.dragon.wild;

import io.github.sirschrolli.kingdomsatwar.registry.DragonWilds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Der Kern unter dem Nest eines wilden Drachen: liegt verborgen unter seinem Gold und ruft ihn, wenn jemand in die Nähe kommt. Unzerstörbar. */
public class WildLairBlock extends Block implements EntityBlock {
    public WildLairBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WildLairBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != DragonWilds.WILD_LAIR.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (lvl instanceof ServerLevel server && be instanceof WildLairBlockEntity core) {
                core.serverTick(server);
            }
        };
    }
}
