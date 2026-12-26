package io.github.sirschrolli.kingdomsatwar.trapping;

import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Die Kastenfalle (seit 3.7.6): ein Kasten aus Brettern mit Gitterfenstern und einer Falltür aus Gitter. Mit Grünzeug als Köder (Karotte, goldene
 * Karotte, Löwenzahn) lockt sie Hasen, mit Beeren (Süßbeeren, Leuchtbeeren) Füchse – den Fuchs, der in der Gegend lebt, selten den
 * Silberfuchs. Ist es ruhig ({@link Traps#quiet}), geht früher oder später ein Tier hinein und die Tür fällt zu. Rechtsklick nimmt den
 * Fang (ein Hase gibt zwei rohe Kaninchen und ein Fell, ein Fuchs sein Fell), geduckt mit leerer Hand lässt man ihn lebend frei. Die
 * Falle bleibt heil – nur der Köder ist jedes Mal weg.
 */
public class AnimalTrapBlock extends HorizontalDirectionalBlock {
    /** Der Köder auf dem Trittbrett. */
    public enum Bait implements StringRepresentable {
        NONE, GREENS, BERRIES;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        /** Welcher Köder dieser Gegenstand ist ({@link #NONE}: keiner). */
        public static Bait of(ItemStack stack) {
            if (stack.is(ItemTags.RABBIT_FOOD)) {
                return GREENS;
            }
            return stack.is(ItemTags.FOX_FOOD) ? BERRIES : NONE;
        }
    }

    public static final EnumProperty<Bait> BAIT = EnumProperty.create("bait", Bait.class);
    public static final EnumProperty<Prey> PREY = EnumProperty.create("prey", Prey.class);
    /** Eine Hasenpfote gibt es mit einer Chance von eins zu so viel. */
    public static final int FOOT = 10;
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(2.0, 0.0, 0.0, 14.0, 10.0, 16.0));

    public AnimalTrapBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(BAIT, Bait.NONE)
                .setValue(PREY, Prey.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, BAIT, PREY);
    }

    /** Die Tür zeigt zu dem, der die Falle stellt. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (direction == Direction.DOWN && !this.canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    /** Nur eine offene Falle mit Köder wartet auf Wild. */
    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(BAIT) != Bait.NONE && state.getValue(PREY) == Prey.NONE;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (Traps.quiet(level, pos) && Traps.lucky(level, random)) {
            spring(level, pos, state, random);
        }
    }

    /** Ein Tier geht dem Köder nach, tritt auf das Brett – die Tür fällt zu. Grünzeug lockt Hasen, Beeren Füchse. */
    public static Prey spring(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        Prey prey = state.getValue(BAIT) == Bait.BERRIES ? Prey.foxFor(level.getBiome(pos), random) : Prey.hareFor(level.getBiome(pos));
        level.setBlock(pos, state.setValue(BAIT, Bait.NONE).setValue(PREY, prey), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.9f, 1.1f);
        level.playSound(null, pos, prey.fox() ? SoundEvents.FOX_AMBIENT : SoundEvents.RABBIT_HURT, SoundSource.NEUTRAL, 0.7f, 1.0f);
        return prey;
    }

    /** Köder auslegen: auf das Trittbrett einer offenen, leeren Falle. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        Bait bait = Bait.of(stack);
        if (bait == Bait.NONE || state.getValue(BAIT) != Bait.NONE || state.getValue(PREY) != Prey.NONE) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, state.setValue(BAIT, bait), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0f, 1.0f);
            stack.consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }

    /** Rechtsklick auf eine volle Falle: den Fang nehmen; geduckt lässt man ihn lebend frei. Danach steht die Tür wieder offen. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Prey prey = state.getValue(PREY);
        if (prey == Prey.NONE) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            server.setBlock(pos, state.setValue(PREY, Prey.NONE).setValue(BAIT, Bait.NONE), Block.UPDATE_ALL);
            server.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.9f, 1.1f);
            if (player.isSecondaryUseActive()) {
                prey.release(server, pos, state.getValue(FACING));
                Traps.caught(player, prey);
            } else {
                Traps.hand(player, prey.loot(server.getRandom(), 2, FOOT), prey);
                server.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8f, 1.0f);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Wer eine volle Falle abbaut, lässt das Tier frei – es springt davon. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        Prey prey = state.getValue(PREY);
        if (level instanceof ServerLevel server && prey != Prey.NONE) {
            prey.release(server, pos, state.getValue(FACING));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
