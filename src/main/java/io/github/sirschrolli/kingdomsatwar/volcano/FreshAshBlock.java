package io.github.sirschrolli.kingdomsatwar.volcano;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Frische Asche (seit 3.7.1): eine dünne graue Decke, die ein Vulkanausbruch über das Land streut. Sie liegt ein paar Minuten, dann sinkt
 * sie in den Boden ({@link #AGE} zählt mit jedem Zufallstakt hoch): Aus Erde wird Gras, und wo Gras ist, sprießen Halme, Farne und Blumen –
 * nach dem Ausbruch blüht das Land. Bricht man sie ab, bleibt {@link VolcanicAshItem Vulkanasche}, ein Dünger.
 */
public class FreshAshBlock extends Block {
    /** Wie lange sie schon liegt; nach dem letzten Schritt sinkt sie ein. */
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    private static final VoxelShape SHAPE = Block.column(16.0, 0.0, 1.0);
    /** Was nach der Asche wächst (Blumen der Wiesen; Halme und Farne häufiger). */
    private static final List<Block> FLOWERS = List.of(Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET,
            Blocks.ALLIUM, Blocks.ORANGE_TULIP, Blocks.RED_TULIP);

    public FreshAshBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return state.canSurvive(level, pos) ? super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random)
                : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (age < 3) {
            level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
        } else {
            bloom(level, pos, random);
        }
    }

    /**
     * Die Asche sinkt ein: Erde (auch grobe und verbrannte) wird zu Gras, und auf dem Gras wächst etwas (meist Halme, oft Blumen, manchmal
     * nichts). Auf Sand und Stein verweht sie nur.
     */
    public static void bloom(ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos below = pos.below();
        BlockState ground = level.getBlockState(below);
        level.removeBlock(pos, false);
        boolean greened = false;
        if (ground.is(Blocks.DIRT) || ground.is(Blocks.COARSE_DIRT) || ground.is(Blocks.ROOTED_DIRT)
                || ground.is(io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.CINDER_SOIL.get())) {
            level.setBlock(below, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            ground = level.getBlockState(below);
            greened = true;
        }
        if (!ground.is(Blocks.GRASS_BLOCK)) {
            return;
        }
        float roll = random.nextFloat();
        BlockState plant = roll < 0.42f ? Blocks.SHORT_GRASS.defaultBlockState()
                : roll < 0.5f ? Blocks.FERN.defaultBlockState()
                : roll < 0.85f ? FLOWERS.get(random.nextInt(FLOWERS.size())).defaultBlockState()
                : null;
        if (plant != null && plant.canSurvive(level, pos)) {
            level.setBlock(pos, plant, Block.UPDATE_ALL);
            greened = true;
        }
        if (greened) {
            level.levelEvent(1505, pos, 4);
        }
    }
}
