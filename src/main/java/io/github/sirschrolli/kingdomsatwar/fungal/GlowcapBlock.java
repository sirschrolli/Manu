package io.github.sirschrolli.kingdomsatwar.fungal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Leuchtpilz (seit 3.3.5): ein kleiner Pilz mit türkis leuchtendem Hut, der in den Pilzhöhlen statt Fackeln brennt. Er wächst auf jedem
 * festen Boden (auch auf Stein), braucht kein Dunkel und breitet sich nicht aus; dann und wann steigt eine leuchtende Spore auf.
 */
public class GlowcapBlock extends VegetationBlock {
    /** Das Leuchten der Sporen. */
    public static final int GLOW = 0x5AE8D0;
    private static final VoxelShape SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 9.0, 12.0);

    public GlowcapBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.isFaceSturdy(level, pos, Direction.UP);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(6) == 0) {
            level.addParticle(new DustParticleOptions(GLOW, 0.6f), pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.55,
                    pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0.0, 0.02, 0.0);
        }
    }
}
