package io.github.sirschrolli.kingdomsatwar.block.sea;

import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.KelpPlantBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Laternentang (Stängel): die Glieder unter der Spitze, manche mit einer Laterne. */
public class LanternKelpPlantBlock extends KelpPlantBlock {
    public static final BooleanProperty LAMP = BooleanProperty.create("lamp");

    public LanternKelpPlantBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(LAMP, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LAMP);
    }

    @Override
    protected GrowingPlantHeadBlock getHeadBlock() {
        return DeepBlocks.LANTERN_KELP.get();
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(LAMP) && random.nextInt(14) == 0) {
            level.addParticle(ParticleTypes.GLOW, pos.getX() + 0.15 + random.nextDouble() * 0.7, pos.getY() + random.nextDouble(),
                    pos.getZ() + 0.15 + random.nextDouble() * 0.7, 0.0, 0.01, 0.0);
        }
    }
}
