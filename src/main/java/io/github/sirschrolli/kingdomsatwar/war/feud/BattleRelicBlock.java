package io.github.sirschrolli.kingdomsatwar.war.feud;


import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Was nach einer Feldschlacht liegen bleibt (seit 2.0, Teil 10): Waffen, Schilde, Helme, Feldzeichen. Mit einem Griff gehört es dem Spieler; nach Tagen wächst Gras und Mohn darüber. */
public class BattleRelicBlock extends HorizontalDirectionalBlock {
    public enum Kind implements StringRepresentable {
        SWORD, AXE, SPEAR, ARROWS, SHIELD, HELMET, BANNER, WHEEL;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }
    }


    public static final EnumProperty<Kind> KIND = EnumProperty.create("kind", Kind.class);
    /** Die Farbe des Reichs (nur Schild und Banner zeigen sie). */
    public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);
    /** Ist es schon überwachsen? */
    public static final BooleanProperty GROWN = BooleanProperty.create("grown");
    private static final VoxelShape SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 9.0, 13.0);
    private static final VoxelShape TALL = Block.box(3.0, 0.0, 3.0, 13.0, 16.0, 13.0);

    public BattleRelicBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(KIND, Kind.SWORD).setValue(COLOR, DyeColor.RED).setValue(GROWN, false));
    }


    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, KIND, COLOR, GROWN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(KIND)) {
            case BANNER, WHEEL, SWORD, SPEAR, SHIELD -> TALL;
            default -> SHAPE;
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return true;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighbour, BlockState beside,
            RandomSource random) {
        return direction == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, level, ticks, pos, direction, neighbour, beside, random);
    }

    /** Ein Griff, und es gehört ihm. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            for (ItemStack stack : loot(state, server.getRandom())) {
                if (!player.getInventory().add(stack)) {
                    Block.popResource(server, pos, stack);
                }
            }
            server.playSound(null, pos, state.getValue(KIND) == Kind.BANNER || state.getValue(KIND) == Kind.WHEEL ? SoundEvents.WOOD_HIT : SoundEvents.ARMOR_EQUIP_CHAIN.value(),
                    SoundSource.BLOCKS, 0.8f, 0.9f + server.getRandom().nextFloat() * 0.2f);
            server.levelEvent(2001, pos, Block.getId(Blocks.COARSE_DIRT.defaultBlockState()));
            server.removeBlock(pos, false);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return loot(state, params.getLevel().getRandom());
    }

    /** Was man davon hat: abgenutzt, wie es dalag. */
    public static List<ItemStack> loot(BlockState state, RandomSource random) {
        return switch (state.getValue(KIND)) {
            case SWORD -> List.of(worn(new ItemStack(Items.IRON_SWORD), random));
            case AXE -> List.of(worn(new ItemStack(Items.IRON_AXE), random));
            case SPEAR -> List.of(worn(new ItemStack(Items.IRON_SPEAR), random));
            case ARROWS -> List.of(new ItemStack(Items.ARROW, 2 + random.nextInt(3)));
            case SHIELD -> List.of(worn(new ItemStack(Items.SHIELD), random));
            case HELMET -> List.of(worn(new ItemStack(random.nextInt(3) == 0 ? Items.CHAINMAIL_HELMET : Items.IRON_HELMET), random));
            case BANNER -> List.of(new ItemStack(Blocks.BANNER.pick(state.getValue(COLOR))));
            case WHEEL -> List.of(new ItemStack(Items.STICK, 2 + random.nextInt(3)), new ItemStack(Items.IRON_NUGGET, 1 + random.nextInt(3)));
        };
    }

    static ItemStack worn(ItemStack stack, RandomSource random) {
        stack.setDamageValue(Math.round(stack.getMaxDamage() * (0.58f + random.nextFloat() * 0.34f)));
        return stack;
    }
}
