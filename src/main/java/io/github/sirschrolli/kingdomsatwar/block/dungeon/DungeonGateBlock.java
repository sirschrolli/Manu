package io.github.sirschrolli.kingdomsatwar.block.dungeon;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Der Schlund eines Dungeons (seit 3.2.5): ein Wirbel aus Dunkel in einem steinernen Tor. Wer hineintritt, den zieht es in den Dungeon
 * dahinter ({@link DungeonWorlds#enter}); der helle Schlund im Dungeon ({@code exit}) führt zurück vor das Tor, durch das man kam.
 * Kein Block zum Darauftreten, kein Halt – nur der Sog, ein leises Brummen und Funken.
 */
public class DungeonGateBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /** Welcher Art der Dungeon dahinter ist (der Wirbel hat ihre Farbe); im Dungeon ohne Bedeutung. */
    public static final EnumProperty<DungeonTheme> THEME = EnumProperty.create("theme", DungeonTheme.class);
    private static final VoxelShape X_SHAPE = Block.box(0.0, 0.0, 6.0, 16.0, 16.0, 10.0);
    private static final VoxelShape Z_SHAPE = Block.box(6.0, 0.0, 0.0, 10.0, 16.0, 16.0);
    private final boolean exit;

    public DungeonGateBlock(boolean exit, Properties properties) {
        super(properties);
        this.exit = exit;
        this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(THEME, DungeonTheme.CRYPT));
    }

    /** Der Rückweg (im Dungeon) – oder der Eingang (in der Welt)? */
    public boolean isExit() {
        return this.exit;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, THEME);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getClockWise().getAxis());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Direction.Axis.X ? X_SHAPE : Z_SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        if (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90) {
            return state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
        }
        return state;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier,
            boolean isPrecise) {
        if (level instanceof ServerLevel server && entity instanceof ServerPlayer player && player.isAlive()) {
            // nur Spieler (seit 3.2.7): Reittiere bleiben draußen – wer reitet, muss absteigen
            if (player.isPassenger()) {
                if (player.tickCount % 20 == 0) {
                    player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.kingdomsatwar.dungeon.dismount")
                            .withStyle(net.minecraft.ChatFormatting.RED));
                }
                return;
            }
            if (this.exit) {
                DungeonWorlds.leave(player);
            } else {
                DungeonWorlds.enter(player, server, pos);
            }
        }
    }

    /** Seit 3.2.8: Vor jeden Schlund, durch den noch niemand ging, stellt sich Manuel der Dungeon Master (auch in älteren Welten). */
    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return !this.exit;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!this.exit && !DungeonWorlds.isRealm(level)) {
            io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterTable.ensure(level, pos);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(this.exit ? 120 : 90) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.PORTAL_AMBIENT, SoundSource.BLOCKS, 0.25f,
                    this.exit ? 1.4f : 0.6f, false);
        }
        boolean alongX = state.getValue(AXIS) == Direction.Axis.X;
        for (int k = 0; k < 2; k++) {
            double x = pos.getX() + (alongX ? random.nextDouble() : 0.5 + (random.nextDouble() - 0.5) * 0.3);
            double y = pos.getY() + random.nextDouble();
            double z = pos.getZ() + (alongX ? 0.5 + (random.nextDouble() - 0.5) * 0.3 : random.nextDouble());
            // der Sog: Funken treiben zur Mitte der Fläche (der helle Schlund strahlt nach außen)
            double dx = alongX ? 0.0 : (random.nextDouble() - 0.5) * 0.4;
            double dz = alongX ? (random.nextDouble() - 0.5) * 0.4 : 0.0;
            if (this.exit) {
                level.addParticle(ParticleTypes.END_ROD, x, y, z, dx * 0.05, 0.01, dz * 0.05);
            } else {
                level.addParticle(random.nextBoolean() ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.SOUL, x, y, z, dx * 0.1, 0.0, dz * 0.1);
            }
        }
    }
}
