package io.github.sirschrolli.kingdomsatwar.temple;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTraps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Pfeilwand (seit 3.3.0): ein Mauerstein aus Sandstein mit einer Reihe kleiner Löcher. Tritt jemand auf eine Fallenplatte in der
 * Nähe – oder bekommt sie Redstone-Strom –, schießen aus den Löchern zwei Giftpfeile quer über den Gang. Die Pfeile lassen sich nicht
 * aufheben.
 */
public class DartWallBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public DartWallBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        boolean signal = level.hasNeighborSignal(pos);
        if (signal != state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, signal), Block.UPDATE_CLIENTS);
            if (signal) {
                volley(server, pos, state);
            }
        }
    }

    /** Zwei Giftpfeile aus den Löchern, nebeneinander, quer über den Gang. */
    public static void volley(ServerLevel level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        Direction side = facing.getClockWise();
        for (int i = 0; i < 2; i++) {
            double offset = i == 0 ? -0.22 : 0.22;
            Vec3 start = Vec3.atCenterOf(pos).add(facing.getStepX() * 0.62 + side.getStepX() * offset, -0.05 + i * 0.08,
                    facing.getStepZ() * 0.62 + side.getStepZ() * offset);
            ItemStack dart = new ItemStack(Items.TIPPED_ARROW);
            dart.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.POISON));
            Arrow arrow = new Arrow(level, start.x, start.y, start.z, dart, null);
            arrow.shoot(facing.getStepX(), 0.015, facing.getStepZ(), 1.9f, 2.0f);
            arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
            arrow.setBaseDamage(2.0);
            arrow.addTag(DungeonTraps.TRAP_ARROW);
            level.addFreshEntity(arrow);
            level.sendParticles(ParticleTypes.SMOKE, start.x, start.y, start.z, 2, 0.02, 0.02, 0.02, 0.01);
        }
        level.playSound(null, pos, SoundEvents.DISPENSER_LAUNCH, SoundSource.BLOCKS, 0.7f, 1.5f);
    }
}
