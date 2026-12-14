package io.github.sirschrolli.kingdomsatwar.trapping;

import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.Hare;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
 * Die Schlinge (seit 3.7.6): ein Pflock mit einer Schlaufe aus Schnur, auf Erde, Gras, Sand oder Schnee gesetzt, wo Hasen laufen. Ist es
 * ruhig ({@link Traps#quiet}), geht früher oder später ein Hase hinein (nachts öfter); auch ein echter Hase, der hindurchläuft, bleibt
 * hängen – nur der Mordshase zerreißt sie. Mit einem Rechtsklick nimmt man den Fang (ein rohes Kaninchen und ein Kaninchenfell, selten eine
 * Hasenpfote); dann ist sie wieder gestellt – oder sie reißt (eine von {@value #TEAR}).
 */
public class SnareBlock extends HorizontalDirectionalBlock {
    /** Was in der Schlinge sitzt – nur Hasen. */
    public static final EnumProperty<Prey> PREY = EnumProperty.create("prey", Prey.class, prey -> prey == Prey.NONE || prey.hare());
    /** Eine von so vielen Schlingen reißt, wenn man den Fang herausnimmt. */
    public static final int TEAR = 5;
    /** Eine Hasenpfote gibt es mit einer Chance von eins zu so viel. */
    public static final int FOOT = 20;
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(3.0, 0.0, 4.0, 13.0, 9.0, 13.0));

    public SnareBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PREY, Prey.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PREY);
    }

    /** Die Schlaufe zeigt zu dem, der sie stellt (ein gefangener Hase schaut ihn an). */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** Nur auf gewachsenem Boden: Erde, Gras, Moos und Schlamm, Sand, Schnee. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState ground = level.getBlockState(below);
        return (ground.is(BlockTags.SUBSTRATE_OVERWORLD) || ground.is(BlockTags.SAND) || ground.is(BlockTags.SNOW))
                && ground.isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (direction == Direction.DOWN && !this.canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    /** Nur eine leere Schlinge wartet auf Wild. */
    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(PREY) == Prey.NONE;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (Traps.quiet(level, pos) && Traps.lucky(level, random)) {
            snare(level, pos, state, Prey.hareFor(level.getBiome(pos)));
        }
    }

    /** Ein Hase geht hinein (die Schlaufe zieht sich zu). */
    public static void snare(Level level, BlockPos pos, BlockState state, Prey prey) {
        level.setBlock(pos, state.setValue(PREY, prey), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.RABBIT_HURT, SoundSource.NEUTRAL, 0.8f, 1.0f);
        level.playSound(null, pos, SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.BLOCKS, 0.6f, 0.8f);
    }

    /** Ein echter Hase, der hindurchläuft, bleibt hängen; der Mordshase zerreißt die Schlinge. */
    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
        if (level.isClientSide() || state.getValue(PREY) != Prey.NONE || !(entity instanceof Hare hare)) {
            return;
        }
        Prey prey = Prey.of(hare.getBreed());
        if (prey == Prey.NONE) {
            tear(level, pos);
            return;
        }
        if (hare.hasCustomName() || hare.isLeashed() || hare.isBaby()) {
            return;     // (ein Hase mit Namen oder an der Leine gehört jemandem; ein Junges schlüpft hindurch)
        }
        hare.discard();
        snare(level, pos, state, prey);
    }

    /** Rechtsklick auf eine volle Schlinge: den Fang nehmen; dann ist sie wieder gestellt – oder sie reißt. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Prey prey = state.getValue(PREY);
        if (prey == Prey.NONE) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            Traps.hand(player, prey.loot(server.getRandom(), 1, FOOT), prey);
            if (server.getRandom().nextInt(TEAR) == 0) {
                tear(server, pos);
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.trapping.snare_torn"));
            } else {
                server.setBlock(pos, state.setValue(PREY, Prey.NONE), Block.UPDATE_ALL);
                server.playSound(null, pos, SoundEvents.TRIPWIRE_ATTACH, SoundSource.BLOCKS, 0.8f, 1.2f);
            }
            server.playSound(null, pos, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8f, 1.0f);
        }
        return InteractionResult.SUCCESS;
    }

    /** Die Schlinge reißt: übrig bleibt ein Stück Schnur. */
    static void tear(Level level, BlockPos pos) {
        level.removeBlock(pos, false);
        Block.popResource(level, pos, new ItemStack(Items.STRING));
        level.playSound(null, pos, SoundEvents.TRIPWIRE_DETACH, SoundSource.BLOCKS, 0.8f, 0.9f);
    }

    /** Wer eine volle Schlinge abbaut, bekommt den Fang trotzdem. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        Prey prey = state.getValue(PREY);
        if (level instanceof ServerLevel server && prey != Prey.NONE && !player.getAbilities().instabuild) {
            for (ItemStack stack : prey.loot(server.getRandom(), 1, FOOT)) {
                Block.popResource(level, pos, stack);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
