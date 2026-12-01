package io.github.sirschrolli.kingdomsatwar.block.secret;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Das Drehregal (seit 3.2.3): zwei Blöcke hoch, von vorn und hinten ein Bücherregal wie jedes andere. Mit der Hand lässt es sich nicht
 * öffnen – erst ein verborgener Schalter in der Nähe (oder Redstone) dreht es zur Seite, wie eine Tür in den Angeln, und gibt den
 * Durchgang frei. Geschlossen ist es ein voller Block.
 */
public class SecretShelfBlock extends DoorBlock implements SecretMechanism {
    /** Wie eine Tür, die sich nicht mit der Hand öffnen lässt (Holzklang). */
    public static final BlockSetType TYPE = BlockSetType.register(new BlockSetType("kingdomsatwar_secret_shelf", false, false, false,
            BlockSetType.PressurePlateSensitivity.EVERYTHING, SoundType.WOOD, SoundEvents.WOODEN_DOOR_CLOSE, SoundEvents.WOODEN_DOOR_OPEN,
            SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundEvents.WOODEN_PRESSURE_PLATE_CLICK_OFF,
            SoundEvents.WOODEN_PRESSURE_PLATE_CLICK_ON, SoundEvents.WOODEN_BUTTON_CLICK_OFF, SoundEvents.WOODEN_BUTTON_CLICK_ON));

    /** Das gedrehte Regal: eine vier Pixel dicke Tafel an der Seite (wie eine offene Tür, nur dicker). */
    private static final Map<Direction, VoxelShape> PANEL = Shapes.rotateHorizontal(Block.boxZ(16.0, 12.0, 16.0));

    public SecretShelfBlock(Properties properties) {
        super(TYPE, properties);
    }

    /** Wohin die gedrehte Tafel zeigt (dieselbe Regel wie bei Türen). */
    public static Direction panel(BlockState state) {
        Direction facing = state.getValue(FACING);
        return state.getValue(HINGE) == DoorHingeSide.RIGHT ? facing.getCounterClockWise() : facing.getClockWise();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? PANEL.get(panel(state)) : Shapes.block();
    }

    @Override
    public boolean opened(BlockState state) {
        return state.getValue(OPEN);
    }

    @Override
    public boolean counts(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER;
    }

    @Override
    public void operate(ServerLevel level, BlockPos pos, BlockState state, boolean open) {
        this.setOpen(null, level, state, pos, open);
        // dazu ein tiefes Knarren und das Rascheln der Bücher
        level.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.4f, 0.55f);
        level.playSound(null, pos.above(), SoundEvents.CHISELED_BOOKSHELF_PICKUP, SoundSource.BLOCKS, 0.8f, 0.8f);
    }
}
