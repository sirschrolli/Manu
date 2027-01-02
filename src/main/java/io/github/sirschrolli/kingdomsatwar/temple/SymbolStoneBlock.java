package io.github.sirschrolli.kingdomsatwar.temple;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Der Symbolstein (seit 3.3.0): ein Mauerstein mit einem Zeichen aus Gold in einem Feld aus Lapis – Sonne, Mond, Stern, Auge, Schlange
 * oder Skarabäus. Ein Zug dreht ihn zum nächsten Zeichen. Zeigen alle Symbolsteine bei einer {@link TempleDoorBlock Rätseltür} ihr
 * gesuchtes Zeichen ({@link #TARGET}), sinkt die Tür in den Boden. Feste Symbolsteine ({@link #FIXED}) sind nur Bild – an der Wand der
 * Vorhalle zeigen sie die Lösung.
 */
public class SymbolStoneBlock extends HorizontalDirectionalBlock {
    public static final EnumProperty<Glyph> GLYPH = EnumProperty.create("glyph", Glyph.class);
    public static final EnumProperty<Glyph> TARGET = EnumProperty.create("target", Glyph.class);
    public static final BooleanProperty FIXED = BooleanProperty.create("fixed");

    public SymbolStoneBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(GLYPH, Glyph.SUN)
                .setValue(TARGET, Glyph.SUN).setValue(FIXED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, GLYPH, TARGET, FIXED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    /** Ein Symbolstein, wie ihn der Tempel setzt: mit seinem Zeichen, seiner Lösung, fest oder drehbar. */
    public BlockState with(Direction facing, Glyph glyph, Glyph target, boolean fixed) {
        return this.defaultBlockState().setValue(FACING, facing).setValue(GLYPH, glyph).setValue(TARGET, target).setValue(FIXED, fixed);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(FIXED)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            BlockState next = state.setValue(GLYPH, state.getValue(GLYPH).next());
            server.setBlock(pos, next, Block.UPDATE_CLIENTS);
            server.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.55f, 1.35f);
            server.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.5f, 0.6f);
            TempleTraps.checkPuzzles(server, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** Zeigt er sein gesuchtes Zeichen? */
    public static boolean solved(BlockState state) {
        return state.getValue(FIXED) || state.getValue(GLYPH) == state.getValue(TARGET);
    }
}
