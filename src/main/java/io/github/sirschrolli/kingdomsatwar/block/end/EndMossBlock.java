package io.github.sirschrolli.kingdomsatwar.block.end;

import io.github.sirschrolli.kingdomsatwar.registry.EndBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LightEngine;

/**
 * Moos auf dem Endstein (2.0): Endermoos im Enderwald, Chorusmoos im Chorusdickicht, Endermyzel im Enderpilzwald. Wie Nezel im Nether: Wird es zugedeckt,
 * stirbt es ab und es bleibt Endstein; mit Knochenmehl sprießen ringsum Enderfarne und Enderglocken.
 */
public class EndMossBlock extends Block implements BonemealableBlock {
    public EndMossBlock(Properties properties) {
        super(properties);
    }

    /** Bleibt das Moos? Nur, wenn darüber Licht hindurchkommt (kein voller Block). */
    public static boolean canStay(BlockState state, LevelReader level, BlockPos pos) {
        BlockState above = level.getBlockState(pos.above());
        return LightEngine.getLightDampeningInto(state, above, Direction.UP, above.getLightDampening()) < 15;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!canStay(state, level, pos)) {
            level.setBlockAndUpdate(pos, Blocks.END_STONE.defaultBlockState());
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        return level.getBlockState(pos.above()).isAir() && level.isInsideBuildHeight(pos.above());
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    /** Rings um den Block (bis drei weit) sprießen auf freiem Moos Farne, seltener eine Glocke. */
    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 24; i++) {
            at.set(pos.getX() + random.nextInt(7) - 3, pos.getY() + random.nextInt(3) - 1, pos.getZ() + random.nextInt(7) - 3);
            BlockState ground = level.getBlockState(at);
            BlockPos above = at.above();
            if (!(ground.getBlock() instanceof EndMossBlock) || !level.getBlockState(above).isAir()) {
                continue;
            }
            // auf Endermyzel sprießen Enderpilze, sonst Farne und Glocken
            BlockState plant = (ground.is(EndBlocks.ENDER_MYCELIUM.get()) ? EndBlocks.ENDER_SHROOM
                    : random.nextInt(4) == 0 ? EndBlocks.ENDER_BELL : EndBlocks.ENDER_FERN).get().defaultBlockState();
            if (plant.canSurvive(level, above)) {
                level.setBlock(above, plant, Block.UPDATE_ALL);
            }
        }
    }

    @Override
    public BonemealableBlock.Type getType() {
        return BonemealableBlock.Type.NEIGHBOR_SPREADER;
    }
}
