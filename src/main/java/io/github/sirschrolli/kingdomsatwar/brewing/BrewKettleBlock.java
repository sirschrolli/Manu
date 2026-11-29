package io.github.sirschrolli.kingdomsatwar.brewing;

import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Der Braukessel (seit 2.2): ein Kupferkessel, der über Feuer, Glut oder Lava gehört. Wasser hinein (ein Eimer: drei Flaschen),
 * dann die Zutaten eines Rezepts – mit Schleichen der ganze Stapel –, kochen lassen und mit Glasflaschen den Sud abfüllen. Der
 * Sud färbt den Kessel; ist er gar, steigen goldene Funken auf, brennt er an, Rauch. Mit leerer Hand sieht man, was darin ist
 * und wie weit der Sud ist; mit Schleichen und leerer Hand wird er ausgekippt.
 */
public class BrewKettleBlock extends Block implements EntityBlock {
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, BrewKettleBlockEntity.PORTIONS);
    public static final EnumProperty<Liquid> LIQUID = EnumProperty.create("liquid", Liquid.class);
    /** Sitzt er auf einem Lagerfeuer? Dann hängt er neun Pixel tiefer, mitten in den Flammen. */
    public static final BooleanProperty LOW = BooleanProperty.create("low");
    private static final VoxelShape SHAPE = Shapes.join(Block.box(1, 0, 1, 15, 14, 15), Block.box(3, 3.5, 3, 13, 14, 13), BooleanOp.ONLY_FIRST);
    private static final VoxelShape SHAPE_LOW = Shapes.join(Block.box(1, -9, 1, 15, 5, 15), Block.box(3, -5.5, 3, 13, 5, 13), BooleanOp.ONLY_FIRST);

    /** Was im Kessel schwimmt: Wasser, ein Sud oder etwas Gepanschtes. */
    public enum Liquid implements StringRepresentable {
        WATER(0x3F76E4), ALE(BrewKind.ALE.color()), WHEAT_BEER(BrewKind.WHEAT_BEER.color()), DARK_BEER(BrewKind.DARK_BEER.color()),
        MEAD(BrewKind.MEAD.color()), WINE(BrewKind.WINE.color()), CIDER(BrewKind.CIDER.color()), BERRY_WINE(BrewKind.BERRY_WINE.color()),
        CANE_WINE(BrewKind.CANE_WINE.color()), SPOILED(Brew.SPOILED_COLOR);

        public final int color;

        Liquid(int color) {
            this.color = color;
        }

        public static Liquid of(BrewKind kind) {
            return valueOf(kind.name());
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public BrewKettleBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(LEVEL, 0).setValue(LIQUID, Liquid.WATER).setValue(LOW, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL, LIQUID, LOW);
    }

    /** Steht darunter ein Lagerfeuer (an oder aus)? */
    public static boolean onCampfire(BlockState below) {
        return below.is(BlockTags.CAMPFIRES);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(LOW, onCampfire(context.getLevel().getBlockState(context.getClickedPos().below())));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return direction == Direction.DOWN ? state.setValue(LOW, onCampfire(neighbourState)) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(LOW) ? SHAPE_LOW : SHAPE;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BrewKettleBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != Brewery.BREW_KETTLE_ENTITY.get()) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (lvl instanceof ServerLevel server && be instanceof BrewKettleBlockEntity kettle) {
                kettle.serverTick(server);
            }
        };
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof BrewKettleBlockEntity kettle) {
            return kettle.use(stack, player, hand);
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.getBlockEntity(pos) instanceof BrewKettleBlockEntity kettle) {
            return kettle.useEmpty(player);
        }
        return InteractionResult.PASS;
    }

    /** Über dem Feuer dampft das Wasser, und Blasen steigen auf. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int water = state.getValue(LEVEL);
        if (water <= 0 || !BrewKettleBlockEntity.heated(level, pos)) {
            return;
        }
        double y = pos.getY() + (state.getValue(LOW) ? -0.56 : 0.0) + 0.25 + 0.22 * water;
        double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.5;
        double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.5;
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.BUBBLE_POP, x, y, z, 0.0, 0.02, 0.0);
        }
        if (random.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.WHITE_SMOKE, x, y + 0.15, z, 0.0, 0.03 + random.nextDouble() * 0.02, 0.0);
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return state.getValue(LEVEL);
    }
}
