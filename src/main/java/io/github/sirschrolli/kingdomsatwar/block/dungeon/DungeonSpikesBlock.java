package io.github.sirschrolli.kingdomsatwar.block.dungeon;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTraps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Die Stachelfalle (seit 3.2.5): eine eiserne Lochplatte im Boden eines Dungeons. Im Takt der Falle schnellen aus den Löchern Stacheln
 * hervor ({@link #EXTENDED}) – wer dann darauf steht, wird verletzt und gebremst. Lässt sich nicht abbauen.
 */
public class DungeonSpikesBlock extends Block {
    public static final BooleanProperty EXTENDED = BooleanProperty.create("extended");
    private static final VoxelShape PLATE = Block.box(0.0, 0.0, 0.0, 16.0, 1.0, 16.0);
    private static final VoxelShape SPIKES = Block.box(1.0, 0.0, 1.0, 15.0, 12.0, 15.0);

    public DungeonSpikesBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(EXTENDED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(EXTENDED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(EXTENDED) ? SPIKES : PLATE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return PLATE;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        if (state.getValue(EXTENDED) && level instanceof ServerLevel server && entity instanceof LivingEntity living) {
            DungeonTraps.impale(server, living);
        }
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !state.getValue(EXTENDED);
    }
}
