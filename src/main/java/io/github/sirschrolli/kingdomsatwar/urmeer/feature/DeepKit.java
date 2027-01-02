package io.github.sirschrolli.kingdomsatwar.urmeer.feature;

import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

/** Gemeinsame Handgriffe für alles, was ganz unten im Urmeer entsteht. */
final class DeepKit {
    private DeepKit() {}

    /** Wasser oder etwas, das darin wächst und weichen darf. */
    static boolean open(BlockState state) {
        return state.is(Blocks.WATER) || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS) || state.is(SeaBlocks.GLOW_ALGAE.get())
                || state.is(SeaBlocks.TUBE_WORMS.get());
    }

    /** Gewachsener Grund (keine Bauwerke). */
    static boolean ground(BlockState state) {
        return state.is(ModTags.Blocks.NATURAL_GROUND) || state.is(SeaBlocks.TIDE_STONE.base().get()) || state.is(SeaBlocks.VENT_ROCK.get())
                || state.is(SeaBlocks.SULFUR_CRUST.get()) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY)
                || state.is(Blocks.SMOOTH_BASALT) || state.is(DeepBlocks.DEEP_CRYSTAL.get()) || state.is(Blocks.BONE_BLOCK);
    }

    /** Höhe des ersten Blocks über dem Grund in dieser Spalte. */
    static int floor(WorldGenLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
    }

    /** Steht hier etwas Großes sicher? Ringsum (sechs Blöcke weit) muss der Grund ähnlich hoch liegen: nicht auf der Spitze einer Nadel, nicht am Rand einer Kante. */
    static boolean firm(WorldGenLevel level, BlockPos origin, int floor) {
        int good = 0;
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4.0;
            good += Math.abs(floor(level, origin.getX() + (int) Math.round(Math.cos(a) * 6.0), origin.getZ() + (int) Math.round(Math.sin(a) * 6.0)) - floor) <= 5 ? 1 : 0;
        }
        return good >= 6;
    }

    /** Setzt den Block, wenn dort Wasser ist. */
    static boolean fill(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (open(level.getBlockState(pos))) {
            level.setBlock(pos, state, 2);
            return true;
        }
        return false;
    }

    /** Dieselbe Pflanze, unter Wasser. */
    static BlockState wet(BlockState state) {
        return state.hasProperty(BlockStateProperties.WATERLOGGED) ? state.setValue(BlockStateProperties.WATERLOGGED, true) : state;
    }

    /** Kristallspitzen, die in diese Richtung wachsen. */
    static BlockState crystals(Direction facing) {
        return wet(DeepBlocks.DEEP_CRYSTAL_CLUSTER.get().defaultBlockState()).setValue(AmethystClusterBlock.FACING, facing);
    }

    /** Eine Pflanze auf den Grund dieser Spalte; falsch, wenn dort keiner ist. */
    static boolean plant(WorldGenLevel level, int x, int z, BlockState state) {
        BlockPos pos = new BlockPos(x, floor(level, x, z), z);
        BlockPos below = pos.below();
        BlockState ground = level.getBlockState(below);
        return ground.isFaceSturdy(level, below, Direction.UP) && ground(ground) && fill(level, pos, wet(state));
    }

    static <T> T any(RandomSource random, T[] of) {
        return of[random.nextInt(of.length)];
    }
}
