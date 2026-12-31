package io.github.sirschrolli.kingdomsatwar.entity.dragon.wild;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Münzhaufen (seit 2.0): Goldmünzen, wie Schnee in bis zu acht Lagen aufgehäuft. Man sinkt ein wenig ein, bei jedem Schritt klirrt es – einen schlafenden Drachen
 * weckt das –, und ab und zu blitzt eine Münze auf.
 */
public class CoinPileBlock extends SnowLayerBlock {
    public CoinPileBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Gold schmilzt nicht
    }

    /** Anders als Schnee liegt Gold auch auf Eis. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) ? below.getValue(LAYERS) == MAX_HEIGHT : Block.isFaceFull(below.getCollisionShape(level, pos.below()), Direction.UP);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(26) == 0 && !level.getBlockState(pos.above()).isSolidRender()) {
            level.addParticle(ParticleTypes.WAX_ON, pos.getX() + random.nextDouble(), pos.getY() + state.getValue(LAYERS) / 8.0 + 0.06,
                    pos.getZ() + random.nextDouble(), 0.0, 0.4, 0.0);
        }
    }
}
