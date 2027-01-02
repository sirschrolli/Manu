package io.github.sirschrolli.kingdomsatwar.temple;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Die Bröckelplatte (seit 3.3.0): eine Bodenplatte aus Sandstein mit feinen Rissen. Tritt jemand darauf, knirscht sie – einen
 * Augenblick später bricht sie weg und stürzt in die Tiefe. Nach {@link #RESTORE} Ticks liegt sie wieder da (sobald dort niemand
 * steht), wie von Geisterhand gefügt.
 */
public class BrittleTileBlock extends Block {
    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
    /** So lange knirscht sie, bevor sie bricht … */
    public static final int CRACK = 7;
    /** … und so lange ist sie fort. */
    public static final int RESTORE = 200;

    public enum Stage implements StringRepresentable {
        INTACT, CRACKING, FALLEN;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public BrittleTileBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(STAGE, Stage.INTACT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(STAGE) == Stage.FALLEN ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(STAGE) == Stage.FALLEN ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return state.getValue(STAGE) == Stage.FALLEN && type == PathComputationType.AIR;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (level instanceof ServerLevel server && state.getValue(STAGE) == Stage.INTACT && TempleTraps.springs(entity)) {
            crack(server, pos, state);
        }
        super.stepOn(level, pos, state, entity);
    }

    /** Sie knirscht – gleich bricht sie. */
    public static void crack(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(STAGE, Stage.CRACKING), Block.UPDATE_CLIENTS);
        level.playSound(null, pos, SoundEvents.DRIPSTONE_BLOCK_BREAK, SoundSource.BLOCKS, 0.8f, 0.7f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SANDSTONE.defaultBlockState()), pos.getX() + 0.5,
                pos.getY() + 1.02, pos.getZ() + 0.5, 8, 0.3, 0.0, 0.3, 0.02);
        level.scheduleTick(pos, state.getBlock(), CRACK);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        switch (state.getValue(STAGE)) {
            case CRACKING -> {
                level.setBlock(pos, state.setValue(STAGE, Stage.FALLEN), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.0f, 0.6f);
                level.playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 0.8f, 0.5f);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SANDSTONE.defaultBlockState()), pos.getX() + 0.5,
                        pos.getY() + 0.5, pos.getZ() + 0.5, 40, 0.32, 0.3, 0.32, 0.05);
                level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()), pos.getX() + 0.5,
                        pos.getY() + 0.2, pos.getZ() + 0.5, 12, 0.3, 0.1, 0.3, 0.0);
                level.scheduleTick(pos, this, RESTORE);
            }
            case FALLEN -> {
                if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) {
                    level.scheduleTick(pos, this, 40);
                    return;
                }
                level.setBlock(pos, state.setValue(STAGE, Stage.INTACT), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.6f, 0.6f);
            }
            case INTACT -> {
            }
        }
    }
}
