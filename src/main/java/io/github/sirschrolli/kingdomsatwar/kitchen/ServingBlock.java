package io.github.sirschrolli.kingdomsatwar.kitchen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Was auf dem Tisch steht (2.0): Teller, Schüsseln, Krüge, Braten und Torten, bis zu {@value ServingBlockEntity#MOST} Sachen in einem Block, jede genau dort,
 * wo man sie hingestellt hat ({@link ServingEvents}: schleichen und rechts klicken). Rechte Maustaste halten: essen oder trinken – von großen Platten nimmt jeder
 * ein Stück, bis nichts mehr da ist. Schleichen und mit leerer Hand: wieder mitnehmen. Inhalt und Regeln: {@link ServingBlockEntity}.
 */
public class ServingBlock extends Block implements EntityBlock {
    /** Steht ein Leuchter dabei? Dann gibt der gedeckte Tisch Licht. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape EMPTY = Block.box(4, 0, 4, 12, 2, 12);

    public ServingBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    public static int light(BlockState state) {
        return state.getValue(LIT) ? 13 : 0;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ServingBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof ServingBlockEntity table ? table.shape() : EMPTY;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    /** Steht es auf etwas, das in der Mitte trägt (Tisch, Bretter, Zaunpfahl …)? */
    static boolean carries(LevelReader level, BlockPos below) {
        return Block.canSupportCenter(level, below, Direction.UP);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return carries(level, pos.below());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return direction == Direction.DOWN && !this.canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
    }

    /** Mit etwas in der Hand isst man genauso vom Tisch. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ServingBlockEntity table)) {
            return InteractionResult.PASS;
        }
        ServingBlockEntity.Place place = table.at(hit.getLocation());
        if (place == null) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server) {
            if (player.isSecondaryUseActive()) {
                table.take(server, place);
            } else {
                table.bite(server, place);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        if (level.getBlockEntity(pos) instanceof ServingBlockEntity table && !table.places().isEmpty()) {
            return table.places().get(0).stack().copyWithCount(1);
        }
        return ItemStack.EMPTY;
    }

    /** Was frisch vom Feuer kommt, dampft eine Weile. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof ServingBlockEntity table)) {
            return;
        }
        for (ServingBlockEntity.Place place : table.places()) {
            if (place.stack().is(io.github.sirschrolli.kingdomsatwar.registry.Provisions.CANDLESTICK.get())) {
                // die Kerzen knistern und rußen ein wenig
                if (random.nextInt(4) == 0) {
                    level.addParticle(ParticleTypes.SMOKE, pos.getX() + place.x() / 16.0, pos.getY() + place.top() / 16.0 + 0.02, pos.getZ() + place.z() / 16.0, 0.0, 0.0, 0.0);
                }
                if (random.nextInt(24) == 0) {
                    level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, net.minecraft.sounds.SoundEvents.CANDLE_AMBIENT, net.minecraft.sounds.SoundSource.BLOCKS,
                            1.0f + random.nextFloat(), random.nextFloat() * 0.7f + 0.3f, false);
                }
                continue;
            }
            if (random.nextInt(3) == 0 && place.steams(level.getGameTime())) {
                level.addParticle(ParticleTypes.WHITE_SMOKE, pos.getX() + place.x() / 16.0 + (random.nextDouble() - 0.5) * 0.16, pos.getY() + place.top() / 16.0 + 0.02,
                        pos.getZ() + place.z() / 16.0 + (random.nextDouble() - 0.5) * 0.16, 0.0, 0.012, 0.0);
            }
        }
    }
}
