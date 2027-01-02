package io.github.sirschrolli.kingdomsatwar.block.sea;

import io.github.sirschrolli.kingdomsatwar.block.GlowCoralBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Riesige Röhrenwürmer (seit 2.0): helle Röhren, aus denen rote Federbüsche ins heiße Wasser der schwarzen Raucher ragen. Streift man sie, fahren sie
 * blitzschnell in ihre Röhren – und trauen sich erst wieder heraus, wenn eine Weile niemand mehr in der Nähe war.
 */
public class GiantTubeWormsBlock extends GlowCoralBlock {
    /** Sind die Federbüsche eingezogen? */
    public static final BooleanProperty HIDDEN = BooleanProperty.create("hidden");
    private static final VoxelShape SHAPE = Block.column(14.0, 0.0, 16.0);
    private static final int SHY = 70;

    public GiantTubeWormsBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(HIDDEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HIDDEN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        if (level instanceof ServerLevel server && !state.getValue(HIDDEN) && entity instanceof LivingEntity && !entity.isSpectator()) {
            server.setBlock(pos, state.setValue(HIDDEN, true), Block.UPDATE_CLIENTS);
            server.scheduleTick(pos, this, SHY + server.getRandom().nextInt(30));
            server.playSound(null, pos, SoundEvents.SLIME_SQUISH_SMALL, SoundSource.BLOCKS, 0.5f, 1.5f + server.getRandom().nextFloat() * 0.3f);
            server.sendParticles(state.getValue(WATERLOGGED) ? ParticleTypes.BUBBLE : ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                    6, 0.25, 0.1, 0.25, 0.02);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(HIDDEN)) {
            return;
        }
        if (level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(2.0), e -> e.isAlive() && !e.isSpectator()).isEmpty()) {
            level.setBlock(pos, state.setValue(HIDDEN, false), Block.UPDATE_CLIENTS);
        } else {
            level.scheduleTick(pos, this, SHY);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(WATERLOGGED) && random.nextInt(40) == 0) {
            level.addParticle(ParticleTypes.BUBBLE, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.9, pos.getZ() + 0.3 + random.nextDouble() * 0.4,
                    0.0, 0.03, 0.0);
        }
    }
}
