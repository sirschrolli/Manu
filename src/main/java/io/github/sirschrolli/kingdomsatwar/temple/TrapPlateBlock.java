package io.github.sirschrolli.kingdomsatwar.temple;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Die Fallenplatte (seit 3.3.0): eine Bodenplatte aus Sandstein, kaum vom übrigen Boden zu unterscheiden – nur ein feiner Rand
 * verrät sie. Wer darauf tritt, drückt sie mit einem Klicken ein Stück hinab: Alle Pfeilwände und Felsenfallen im Umkreis von
 * {@link TempleTraps#RADIUS} Blöcken lösen aus, und solange sie unten ist, gibt sie Redstone-Strom. Wer im Kreativmodus baut, löst
 * sie nicht aus.
 */
public class TrapPlateBlock extends Block {
    public static final BooleanProperty PRESSED = BooleanProperty.create("pressed");
    private static final VoxelShape DOWN = Block.box(0.0, 0.0, 0.0, 16.0, 15.0, 16.0);

    public TrapPlateBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(PRESSED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PRESSED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PRESSED) ? DOWN : Shapes.block();
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (level instanceof ServerLevel server && !state.getValue(PRESSED) && TempleTraps.springs(entity)) {
            server.setBlock(pos, state.setValue(PRESSED, true), Block.UPDATE_ALL);
            server.playSound(null, pos, SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON, SoundSource.BLOCKS, 0.6f, 0.55f);
            server.updateNeighborsAt(pos, this);
            TempleTraps.spring(server, pos);
            server.scheduleTick(pos, this, 20);
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(PRESSED)) {
            return;
        }
        AABB top = new AABB(pos.getX(), pos.getY() + 0.9, pos.getZ(), pos.getX() + 1.0, pos.getY() + 1.3, pos.getZ() + 1.0);
        if (!level.getEntitiesOfClass(LivingEntity.class, top, TempleTraps::springs).isEmpty()) {
            level.scheduleTick(pos, this, 10);
            return;
        }
        level.setBlock(pos, state.setValue(PRESSED, false), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.STONE_PRESSURE_PLATE_CLICK_OFF, SoundSource.BLOCKS, 0.5f, 0.5f);
        level.updateNeighborsAt(pos, this);
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(PRESSED) ? 15 : 0;
    }
}
