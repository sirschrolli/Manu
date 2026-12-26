package io.github.sirschrolli.kingdomsatwar.wildfire;

import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Wildfire;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Brandboden (seit 3.7.4): verkohlte Erde unter Asche, was ein Waldbrand vom Waldboden übrig lässt. Er erholt sich von selbst
 * ({@link #regrow}): Bald blüht das {@link ModBlocks#FIREWEED Weidenröschen} darauf, hier und da keimt ein junger Baum, und nach einer Weile
 * wächst wieder Gras.
 */
public class BurntSoilBlock extends Block {
    /** Von so vielen Zufallstakten wird einer wieder zu Gras … */
    static final int GRASS = 40;
    /** … so viele lassen ein Weidenröschen blühen … */
    static final int FIREWEED = 2;
    /** … und so selten keimt ein Baum (einer von {@value #GRASS} × 10). */
    static final int SAPLING = 10;

    public BurntSoilBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        regrow(level, pos, random);
    }

    /** Ein Zufallstakt: Selten wächst wieder Gras; vorher blüht oft das Weidenröschen darauf, ganz selten keimt ein Baum. */
    public static void regrow(ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos above = pos.above();
        BlockState up = level.getBlockState(above);
        if (up.is(Wildfire.WILDFIRE.get())) {
            return;
        }
        int roll = random.nextInt(GRASS);
        if (roll == 0) {
            // wieder Gras – mit Licht und Luft darüber
            if (level.getMaxLocalRawBrightness(above) >= 4 && !up.isSolidRender()) {
                level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            }
        } else if (roll <= FIREWEED) {
            if (up.isAir()) {
                level.setBlock(above, ModBlocks.FIREWEED.get().defaultBlockState(), Block.UPDATE_ALL);
            }
        } else if (roll == FIREWEED + 1 && up.isAir() && random.nextInt(SAPLING) == 0) {
            level.setBlock(above, sapling(level.getBiome(pos)).defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Der junge Baum, der hier keimt: der, der in diese Landschaft gehört. */
    static Block sapling(Holder<Biome> biome) {
        if (biome.is(BiomeTags.IS_TAIGA)) {
            return Blocks.SPRUCE_SAPLING;
        }
        if (biome.is(Biomes.BIRCH_FOREST) || biome.is(Biomes.OLD_GROWTH_BIRCH_FOREST)) {
            return Blocks.BIRCH_SAPLING;
        }
        if (biome.is(BiomeTags.IS_JUNGLE)) {
            return Blocks.JUNGLE_SAPLING;
        }
        if (biome.is(BiomeTags.IS_SAVANNA)) {
            return Blocks.ACACIA_SAPLING;
        }
        if (biome.is(Biomes.CHERRY_GROVE)) {
            return Blocks.CHERRY_SAPLING;
        }
        return Blocks.OAK_SAPLING;
    }
}
