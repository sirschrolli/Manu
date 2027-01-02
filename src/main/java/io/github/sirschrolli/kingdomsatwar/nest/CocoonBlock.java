package io.github.sirschrolli.kingdomsatwar.nest;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Kokon (seit 3.3.4): was die Spinnen des Nests eingesponnen haben – hängend an einem Faden unter der Decke oder liegend am Boden,
 * eine pralle, mit Seide umwickelte Spindel. Wer einen aufschneidet, findet Fäden und darin, was vom Opfer blieb: Knochen, ein paar
 * Münzen Gold oder Eisen, Pfeile, selten einen Smaragd. Und manchmal sitzt darin noch eine Höhlenspinne, die sich gerade satt fressen
 * wollte (nicht mit Behutsamkeit).
 */
public class CocoonBlock extends Block {
    public static final BooleanProperty HANGING = BlockStateProperties.HANGING;
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /** Wie oft eine Höhlenspinne darin sitzt (eins zu so vielen). */
    public static final int SPIDER_CHANCE = 6;
    private static final VoxelShape HANGING_SHAPE = Block.box(4.5, 1.0, 4.5, 11.5, 16.0, 11.5);
    private static final VoxelShape LYING_X = Block.box(1.0, 0.0, 4.5, 15.0, 7.0, 11.5);
    private static final VoxelShape LYING_Z = Block.box(4.5, 0.0, 1.0, 11.5, 7.0, 15.0);

    public CocoonBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(HANGING, true).setValue(AXIS, Direction.Axis.X));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HANGING, AXIS);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90
                ? state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X)
                : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(HANGING)) {
            return HANGING_SHAPE;
        }
        return state.getValue(AXIS) == Direction.Axis.X ? LYING_X : LYING_Z;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction.Axis axis = context.getHorizontalDirection().getAxis();
        BlockState lying = this.defaultBlockState().setValue(HANGING, false).setValue(AXIS, axis);
        BlockState hanging = this.defaultBlockState().setValue(HANGING, true).setValue(AXIS, axis);
        // an der Decke angesetzt: hängend, sonst liegend (und wenn das nicht hält, eben das andere)
        BlockState first = context.getClickedFace() == Direction.DOWN ? hanging : lying;
        BlockState second = first == hanging ? lying : hanging;
        if (first.canSurvive(context.getLevel(), context.getClickedPos())) {
            return first;
        }
        return second.canSurvive(context.getLevel(), context.getClickedPos()) ? second : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(HANGING)) {
            BlockPos above = pos.above();
            return level.getBlockState(above).isFaceSturdy(level, above, Direction.DOWN) || level.getBlockState(above).is(Blocks.COBWEB);
        }
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        Direction support = state.getValue(HANGING) ? Direction.UP : Direction.DOWN;
        if (direction == support && !this.canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    protected void spawnAfterBreak(BlockState state, ServerLevel level, BlockPos pos, ItemStack tool, boolean dropExperience) {
        super.spawnAfterBreak(state, level, pos, tool, dropExperience);
        level.sendParticles(ParticleTypes.ITEM_COBWEB, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.3, 0.35, 0.3, 0.04);
        level.playSound(null, pos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 1.0f, 0.7f);
        boolean careful = EnchantmentHelper.getItemEnchantmentLevel(level.registryAccess().lookupOrThrow(
                net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), tool) > 0;
        if (!careful && level.getDifficulty() != Difficulty.PEACEFUL && level.getRandom().nextInt(SPIDER_CHANCE) == 0) {
            Mob spider = ModEntities.CAVE_SPIDER.get().create(level, EntitySpawnReason.TRIGGERED);
            if (spider != null) {
                spider.snapTo(pos.getX() + 0.5, pos.getY() + (state.getValue(HANGING) ? 0.2 : 0.1), pos.getZ() + 0.5,
                        level.getRandom().nextFloat() * 360.0f, 0.0f);
                level.addFreshEntity(spider);
                level.playSound(null, pos, SoundEvents.SPIDER_AMBIENT, SoundSource.HOSTILE, 1.0f, 1.4f);
            }
        }
    }
}
