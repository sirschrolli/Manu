package io.github.sirschrolli.kingdomsatwar.glass;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * Der Glasbläsertisch (seit 3.2.14): unten ein Ofen aus Ziegeln, durch dessen Maul die Glut leuchtet, darauf eine Platte aus
 * Fichte mit der Glasmacherpfeife, hinten ein Gestell mit einem fertigen Fensterchen und der Schornstein. Hier werden aus
 * Glasscheiben und zwei Farbstoffen Buntglasfenster ({@link GlassBenchMenu}).
 */
public class GlassBenchBlock extends Block {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape[] SHAPES = new VoxelShape[4];

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            SHAPES[facing.get2DDataValue()] = Shapes.or(Block.box(0, 0, 0, 16, 10, 16), box(facing, 11, 10, 11, 15, 16, 15),
                    box(facing, 1, 10, 11, 11, 16, 14));
        }
    }

    public GlassBenchBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    /** Ein Quader in Blockpixeln, gezeichnet für den Tisch mit der Vorderseite nach Norden, gedreht nach {@code facing}. */
    private static VoxelShape box(Direction facing, double x1, double y1, double z1, double x2, double y2, double z2) {
        double[] a = local(facing, x1, z1);
        double[] b = local(facing, x2, z2);
        return Block.box(Math.min(a[0], b[0]), y1, Math.min(a[1], b[1]), Math.max(a[0], b[0]), y2, Math.max(a[1], b[1]));
    }

    /** Eine Stelle des Tischs (in Pixeln, Vorderseite nach Norden) gedreht nach {@code facing}. */
    static double[] local(Direction facing, double x, double z) {
        return switch (facing) {
            case SOUTH -> new double[] {16 - x, 16 - z};
            case EAST -> new double[] {16 - z, x};
            case WEST -> new double[] {z, 16 - x};
            default -> new double[] {x, z};
        };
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
        return SHAPES[state.getValue(FACING).get2DDataValue()];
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
        return new SimpleMenuProvider((id, inventory, player) -> new GlassBenchMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
                Component.translatable("container.kingdomsatwar.glass_bench"));
    }

    /** Im Ofenmaul züngeln kleine Flammen, aus dem Schornstein steigt Rauch, ab und zu knistert die Glut. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        Direction facing = state.getValue(FACING);
        if (random.nextInt(3) == 0) {
            double[] mouth = local(facing, 6.0 + random.nextDouble() * 4.0, 0.6);
            level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + mouth[0] / 16.0, pos.getY() + (2.5 + random.nextDouble() * 1.5) / 16.0,
                    pos.getZ() + mouth[1] / 16.0, 0.0, 0.004, 0.0);
        }
        if (random.nextInt(2) == 0) {
            double[] top = local(facing, 12.0 + random.nextDouble() * 2.0, 12.0 + random.nextDouble() * 2.0);
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + top[0] / 16.0, pos.getY() + 19.5 / 16.0, pos.getZ() + top[1] / 16.0,
                    0.0, 0.03, 0.0);
        }
        if (random.nextInt(24) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS,
                    0.6f, 0.9f + random.nextFloat() * 0.2f, false);
        }
    }
}
