package io.github.sirschrolli.kingdomsatwar.block;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ein Wagenrad (seit 3.1.0): acht Speichen, ein eisenbeschlagener Kranz, die Nabe in der Mitte. Es liegt flach am Boden, lehnt an
 * einer Wand oder hängt unter der Decke – wie ein Schleifstein hält es sich überall (es ist schwer genug). Man findet es bei einer
 * überfallenen Karawane, und man baut es aus Holz, Stöcken und einem Eisenklumpen.
 */
public class WagonWheelBlock extends FaceAttachedHorizontalDirectionalBlock {
    /** An der Wand (Blick nach Norden): die Scheibe an der Südseite, zwei Pixel stark. */
    private static final Map<AttachFace, Map<Direction, VoxelShape>> SHAPES = Shapes.rotateAttachFace(Block.box(0, 0, 14, 16, 16, 16));

    public WagonWheelBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.FLOOR));
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACE)).get(state.getValue(FACING));
    }

    /** Ein Rad hält sich überall (es lehnt, es liegt). */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return true;
    }
}
