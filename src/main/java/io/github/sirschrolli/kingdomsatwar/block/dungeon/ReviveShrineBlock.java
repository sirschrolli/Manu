package io.github.sirschrolli.kingdomsatwar.block.dungeon;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWatch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Der Wiederbelebungsschrein (seit 3.3.0): ein Sockel aus dunklem Stein mit goldenem Herzen, obenauf ein leuchtender Herzkristall. Jede
 * Ebene eines Dungeons hat einen – in der Ankunft auf dem Muster im Boden, unten am Fuß der Wendeltreppe. Wer lebt, holt hier die Gefährten
 * zurück, <b>die zusehen</b> ({@link DungeonWatch}): Sie stehen dann vor dem Schrein, in ihrer Spielart von vorher, mit halber Gesundheit.
 * Wer auf dem Todesbildschirm einfach „Wiederbeleben“ gewählt hat, kommt hier nicht zurück. Danach erlischt der Schrein (einmal je Ebene).
 */
public class ReviveShrineBlock extends HorizontalDirectionalBlock {
    /** Leuchtet der Kristall noch (dann kann der Schrein zurückholen)? */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final VoxelShape SHAPE = Shapes.or(Block.box(1.0, 0.0, 1.0, 15.0, 3.0, 15.0), Block.box(3.0, 3.0, 3.0, 13.0, 11.0, 13.0),
            Block.box(2.0, 11.0, 2.0, 14.0, 13.0, 14.0), Block.box(5.5, 13.0, 5.5, 10.5, 19.0, 10.5));

    public ReviveShrineBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer user) {
            activate(server, pos, state, user);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Der Schrein wird benutzt: Wer in diesem Dungeon zusieht, kommt zurück, und der Kristall erlischt. Sieht niemand zu (oder ist er schon
     * erloschen), sagt er es nur. Gibt zurück, wie viele zurückgekommen sind.
     */
    public static int activate(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer user) {
        if (!state.getValue(LIT)) {
            user.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.shrine_spent").withStyle(ChatFormatting.GRAY));
            level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.6f, 0.7f);
            return 0;
        }
        int back = DungeonWatch.revive(level, pos, state.getValue(FACING), user);
        if (back == 0) {
            user.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.shrine_nobody").withStyle(ChatFormatting.GRAY));
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8f, 0.6f);
            return 0;
        }
        level.setBlock(pos, state.setValue(LIT, false), Block.UPDATE_ALL);
        user.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.shrine_used").withStyle(ChatFormatting.GOLD));
        level.playSound(null, pos, SoundEvents.TOTEM_USE, SoundSource.BLOCKS, 0.9f, 1.1f);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 1.0f, 0.7f);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 60, 0.6, 0.8, 0.6, 0.4);
        level.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 8, 0.5, 0.4, 0.5, 0.0);
        return back;
    }

    /** Solange der Kristall leuchtet, steigen kleine Funken von ihm auf. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT) || random.nextInt(3) != 0) {
            return;
        }
        double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.35;
        double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.35;
        level.addParticle(random.nextInt(5) == 0 ? ParticleTypes.END_ROD : ParticleTypes.ENCHANT, x, pos.getY() + 1.2, z, 0.0, 0.03, 0.0);
    }
}
