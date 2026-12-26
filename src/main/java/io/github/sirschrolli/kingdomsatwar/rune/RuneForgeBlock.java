package io.github.sirschrolli.kingdomsatwar.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Die Runenschmiede (seit 3.6.0): ein Zwergenamboss aus Tiefenschiefer – Sockel, Hals und eine schwere Platte mit einem glimmenden
 * Runenkreis, darauf Meißel und Hammer. Darin setzt man Runensteine in Waffen und Rüstungsteile ({@link RuneForgeMenu}). Über dem
 * Kreis steigen Runenzeichen auf.
 */
public class RuneForgeBlock extends Block {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** Blick nach Norden: die Platte liegt quer (Ost–West). */
    private static final VoxelShape SHAPE_NS = Shapes.or(Block.box(1, 0, 2, 15, 3, 14), Block.box(3, 3, 4, 13, 9, 12), Block.box(0, 9, 2, 16, 14, 14));
    private static final VoxelShape SHAPE_EW = Shapes.or(Block.box(2, 0, 1, 14, 3, 15), Block.box(4, 3, 3, 12, 9, 13), Block.box(2, 9, 0, 14, 14, 16));

    public RuneForgeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? SHAPE_NS : SHAPE_EW;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            player.openMenu(state.getMenuProvider(level, pos));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return new SimpleMenuProvider((id, inventory, player) -> new RuneForgeMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
                Component.translatable("container.kingdomsatwar.rune_forge"));
    }

    /** Runenzeichen schweben aus einem Ring über der Platte in den Runenkreis, hin und wieder glimmt ein Funke. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.9;
        double z = pos.getZ() + 0.5;
        if (random.nextInt(3) == 0) {
            // ENCHANT fliegt von (Ort + Bewegung) zum Ort: also vom Ring hinab in die Mitte der Platte
            double a = random.nextDouble() * Math.PI * 2.0;
            level.addParticle(ParticleTypes.ENCHANT, x, y, z, Math.cos(a) * 0.9, 0.5 + random.nextDouble() * 0.5, Math.sin(a) * 0.9);
        }
        if (random.nextInt(12) == 0) {
            level.addParticle(ParticleTypes.SMALL_FLAME, x + (random.nextDouble() - 0.5) * 0.4, y, z + (random.nextDouble() - 0.5) * 0.4,
                    0.0, 0.01, 0.0);
        }
    }
}
