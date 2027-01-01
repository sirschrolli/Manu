package io.github.sirschrolli.kingdomsatwar.block.sea;

import io.github.sirschrolli.kingdomsatwar.block.GlowCoralBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Was am Grund des tiefen Urmeers wächst (seit 2.0): Knochenkorallen mit geisterblauen Spitzen, Glockenblumen, aus denen Licht rinnt, und Farne, die sich im
 * Dunkeln einrollen. Alle stehen im Wasser wie an der Luft – auch im Garten zu Hause.
 */
public class DeepPlantBlock extends GlowCoralBlock {
    public enum Kind {
        CORAL(11.0, 16.0),
        BELL(10.0, 15.0),
        FERN(12.0, 14.0);

        private final VoxelShape shape;

        Kind(double wide, double high) {
            this.shape = Block.column(wide, 0.0, high);
        }
    }

    private final Kind kind;

    public DeepPlantBlock(BlockBehaviour.Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.kind.shape;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        boolean wet = state.getValue(WATERLOGGED);
        double x = pos.getX() + 0.2 + random.nextDouble() * 0.6;
        double z = pos.getZ() + 0.2 + random.nextDouble() * 0.6;
        switch (this.kind) {
            // aus den Glocken rinnt das Licht in kleinen Funken zu Boden
            case BELL -> {
                if (random.nextInt(9) == 0) {
                    level.addParticle(ParticleTypes.GLOW, x, pos.getY() + 0.55, z, 0.0, -0.012, 0.0);
                }
            }
            case CORAL -> {
                if (random.nextInt(26) == 0) {
                    level.addParticle(ParticleTypes.SCULK_SOUL, x, pos.getY() + 0.8, z, 0.0, 0.02, 0.0);
                }
            }
            case FERN -> {
                if (wet && random.nextInt(30) == 0) {
                    level.addParticle(ParticleTypes.BUBBLE, x, pos.getY() + 0.7, z, 0.0, 0.04, 0.0);
                }
            }
        }
    }
}
