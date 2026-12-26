package io.github.sirschrolli.kingdomsatwar.block.secret;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Ein Bücherregal mit einem lockeren Buch (seit 3.2.3): ein Buch steht ein wenig weiter vor als die anderen. Zieht man daran, kippt es
 * nach vorn, es klickt – und ein Drehregal, eine Geheimtür oder eine Treppe in der Nähe bewegt sich.
 */
public class LooseBookBlock extends SecretSwitchBlock {
    public LooseBookBlock(Properties properties) {
        super(properties);
    }

    /** Das lockere Buch zeigt zum Spieler. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void pullSound(ServerLevel level, BlockPos pos, boolean pulled) {
        if (pulled) {
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0f, 0.8f);
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4f, 0.5f);
        } else {
            level.playSound(null, pos, SoundEvents.CHISELED_BOOKSHELF_PICKUP, SoundSource.BLOCKS, 0.5f, 1.1f);
        }
    }
}
