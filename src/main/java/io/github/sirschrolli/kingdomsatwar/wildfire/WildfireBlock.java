package io.github.sirschrolli.kingdomsatwar.wildfire;

import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Das Waldfeuer (seit 3.7.4): sieht aus wie Feuer (die Flammen von Minecraft, an den Seiten, wo etwas brennt, und unter brennendem Laub
 * an der Decke), ist so hell und so heiß. Aber es frisst nur, was gewachsen ist ({@link ForestFires#fuel}): Laub verbrennt schnell,
 * Unterholz brennt weg, Stämme verkohlen, der Boden darunter wird zu Brandboden. Es greift nur innerhalb eines Brandes weiter
 * ({@link ForestFires#spread}) und erlischt, wenn nichts mehr da ist, mit dem Alter oder im Regen. Wer es ausschlägt oder Wasser darauf
 * gießt, löscht es.
 */
public class WildfireBlock extends BaseFireBlock {
    public static final int MAX_AGE = 15;
    public static final IntegerProperty AGE = BlockStateProperties.AGE_15;
    public static final BooleanProperty NORTH = PipeBlock.NORTH;
    public static final BooleanProperty EAST = PipeBlock.EAST;
    public static final BooleanProperty SOUTH = PipeBlock.SOUTH;
    public static final BooleanProperty WEST = PipeBlock.WEST;
    public static final BooleanProperty UP = PipeBlock.UP;
    /** Die Seiten, an denen Flammen hochzüngeln können (unten nie). */
    private static final Map<Direction, BooleanProperty> SIDES = Map.of(Direction.NORTH, NORTH, Direction.EAST, EAST, Direction.SOUTH, SOUTH,
            Direction.WEST, WEST, Direction.UP, UP);
    private final Function<BlockState, VoxelShape> shapes;

    public WildfireBlock(Properties properties) {
        super(properties, 1.0f);
        this.registerDefaultState(this.stateDefinition.any().setValue(AGE, 0).setValue(NORTH, false).setValue(EAST, false)
                .setValue(SOUTH, false).setValue(WEST, false).setValue(UP, false));
        Map<Direction, VoxelShape> faces = Shapes.rotateAll(Block.boxZ(16.0, 0.0, 1.0));
        this.shapes = this.getShapeForEachState(state -> {
            VoxelShape shape = Shapes.empty();
            for (Map.Entry<Direction, BooleanProperty> side : SIDES.entrySet()) {
                if (state.getValue(side.getValue())) {
                    shape = Shapes.or(shape, faces.get(side.getKey()));
                }
            }
            return shape.isEmpty() ? SHAPE : shape;
        }, AGE);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE, NORTH, EAST, SOUTH, WEST, UP);
    }

    @Override
    protected boolean canBurn(BlockState state) {
        return ForestFires.burnable(state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes.apply(state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.stateFor(context.getLevel(), context.getClickedPos());
    }

    /** Wie die Flamme hier aussieht: auf festem oder brennendem Boden als Feuer am Boden, sonst an den Seiten, wo etwas brennt. */
    public BlockState stateFor(BlockGetter level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState belowState = level.getBlockState(below);
        BlockState result = this.defaultBlockState();
        if (this.canBurn(belowState) || belowState.isFaceSturdy(level, below, Direction.UP)) {
            return result;
        }
        for (Map.Entry<Direction, BooleanProperty> side : SIDES.entrySet()) {
            result = result.setValue(side.getValue(), this.canBurn(level.getBlockState(pos.relative(side.getKey()))));
        }
        return result;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        if (level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
            return true;
        }
        for (Direction direction : Direction.values()) {
            if (this.canBurn(level.getBlockState(pos.relative(direction)))) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return this.canSurvive(state, level, pos) ? this.stateFor(level, pos).setValue(AGE, state.getValue(AGE))
                : Blocks.AIR.defaultBlockState();
    }

    /** (Anders als gewöhnliches Feuer entzündet das Waldfeuer kein Netherportal.) */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (oldState.is(state.getBlock())) {
            return;
        }
        if (!state.canSurvive(level, pos)) {
            level.removeBlock(pos, false);
            return;
        }
        level.scheduleTick(pos, this, delay(level.getRandom()));
        if (level instanceof ServerLevel server) {
            ForestFires.lit(server, pos);
        }
    }

    /** Etwas schneller als gewöhnliches Feuer: Der Wald ist trocken. */
    private static int delay(RandomSource random) {
        return 22 + random.nextInt(10);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.scheduleTick(pos, this, delay(random));
        // wie gewöhnliches Feuer: nur in der Nähe von Spielern (die Spielregel dafür gilt auch hier)
        if (level.canSpreadFireAround(pos)) {
            this.step(state, level, pos, random);
        }
    }

    /**
     * Ein Takt des Feuers: Im Regen erlischt es; es altert; die Nachbarn brennen ({@link ForestFires#burn}); ist nichts mehr da, das brennt,
     * oder ist es alt, erlischt es (der Boden darunter ist dann verbrannt); sonst greift es weiter ({@link ForestFires#spread}).
     */
    public void step(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.canSurvive(level, pos)) {
            level.removeBlock(pos, false);
            return;
        }
        int age = state.getValue(AGE);
        if (level.isRaining() && nearRain(level, pos) && random.nextFloat() < 0.3f + age * 0.03f) {
            level.removeBlock(pos, false);
            return;
        }
        int older = Math.min(MAX_AGE, age + random.nextInt(3) / 2);
        if (older != age) {
            state = state.setValue(AGE, older);
            level.setBlock(pos, state, Block.UPDATE_INVISIBLE | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
        }
        boolean fuel = ForestFires.burn(level, pos, older, random);
        if (!level.getBlockState(pos).is(this)) {
            return;
        }
        BlockPos below = pos.below();
        boolean sturdy = level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
        if (!fuel && (!sturdy || older > 3) || older == MAX_AGE && random.nextInt(4) == 0) {
            // nichts mehr da, das brennt, oder ausgebrannt: Es erlischt, der Boden ist verbrannt
            ForestFires.scorch(level, below);
            level.removeBlock(pos, false);
            return;
        }
        ForestFires.spread(level, pos, older, random);
    }

    private static boolean nearRain(Level level, BlockPos pos) {
        return level.isRainingAt(pos) || level.isRainingAt(pos.west()) || level.isRainingAt(pos.east()) || level.isRainingAt(pos.north())
                || level.isRainingAt(pos.south());
    }

    /** Ausgeschlagen: das zählt für die Brandwache. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (player instanceof ServerPlayer server) {
            ForestFires.doused(server);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Fort ist die Flamme: erloschen, ausgeschlagen – oder gelöscht, wenn jetzt Wasser hier steht (das zählt für die Brandwache). */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        ForestFires.out(level, pos);
        if (level.getFluidState(pos).is(FluidTags.WATER)) {
            ForestFires.drowned(level, pos);
        }
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    /** Wie Feuer – dazu fliegen dann und wann Funken aus dem brennenden Holz. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        if (random.nextInt(7) == 0) {
            level.addParticle(ParticleTypes.LAVA, pos.getX() + random.nextDouble(), pos.getY() + 0.3 + random.nextDouble() * 0.5,
                    pos.getZ() + random.nextDouble(), 0.0, 0.0, 0.0);
        }
    }
}
