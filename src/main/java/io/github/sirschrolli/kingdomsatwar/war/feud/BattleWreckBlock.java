package io.github.sirschrolli.kingdomsatwar.war.feud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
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

/**
 * Die großen Trümmer eines Schlachtfelds (seit 2.0, Teil 10): der umgestürzte Trosswagen, stecken gebliebene Lanzen, Spanische Reiter, ein Haufen Rüstungen, eine Brandstelle, die Setzschilde
 * der Schützen und das Heerbanner. Einmal lässt sich darin etwas finden; nach Tagen wächst Gras darüber.
 */
public class BattleWreckBlock extends HorizontalDirectionalBlock {
    public enum Kind implements StringRepresentable {
        CART, LANCES, STAKES, HEAP, PYRE, PAVISE, STANDARD;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(java.util.Locale.ROOT);
        }

        /** Trägt es die Farbe des Reichs? */
        public boolean painted() {
            return this == LANCES || this == HEAP || this == PAVISE || this == STANDARD;
        }

        /** Kommt man nicht hindurch? */
        boolean bulky() {
            return this == CART || this == STAKES;
        }
    }

    public static final EnumProperty<Kind> KIND = EnumProperty.create("kind", Kind.class);
    public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);
    /** Ist es schon überwachsen (die Brandstelle: erloschen)? */
    public static final BooleanProperty GROWN = BooleanProperty.create("grown");
    /** Hat schon jemand darin gesucht? */
    public static final BooleanProperty SEARCHED = BooleanProperty.create("searched");
    private static final VoxelShape FLAT = Block.box(0.0, 0.0, 0.0, 16.0, 9.0, 16.0);
    private static final VoxelShape FULL = Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 16.0);
    private static final VoxelShape BODY = Block.box(1.0, 0.0, 1.0, 15.0, 13.0, 15.0);

    public BattleWreckBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(KIND, Kind.CART).setValue(COLOR, DyeColor.RED).setValue(GROWN, false)
                .setValue(SEARCHED, false));
    }

    /** So hell leuchtet, was noch glüht. */
    public static int glow(BlockState state) {
        return state.getValue(KIND) == Kind.PYRE && !state.getValue(GROWN) ? 9 : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, KIND, COLOR, GROWN, SEARCHED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(KIND) == Kind.PYRE ? FLAT : FULL;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(KIND).bulky() ? BODY : Shapes.empty();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !state.getValue(KIND).bulky();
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

    /** Er sucht darin, einmal: Was noch zu gebrauchen ist, nimmt er mit; das andere bleibt liegen. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(SEARCHED)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            for (ItemStack stack : loot(state, server.getRandom())) {
                if (!player.getInventory().add(stack)) {
                    Block.popResource(server, pos.above(), stack);
                }
            }
            server.playSound(null, pos, state.getValue(KIND) == Kind.HEAP ? SoundEvents.ARMOR_EQUIP_CHAIN.value() : SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.9f,
                    0.8f + server.getRandom().nextFloat() * 0.2f);
            server.sendParticles(ParticleTypes.DUST_PLUME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.4, 0.2, 0.4, 0.02);
            server.setBlock(pos, state.setValue(SEARCHED, true), Block.UPDATE_ALL);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> out = new ArrayList<>(state.getValue(SEARCHED) ? List.of() : loot(state, params.getLevel().getRandom()));
        if (state.getValue(KIND) != Kind.PYRE) {
            out.add(new ItemStack(Items.STICK, 1 + params.getLevel().getRandom().nextInt(3)));
        }
        return out;
    }

    /** Was sich darin findet. */
    public static List<ItemStack> loot(BlockState state, RandomSource random) {
        return switch (state.getValue(KIND)) {
            case CART -> List.of(new ItemStack(Items.BREAD, 1 + random.nextInt(3)), new ItemStack(Items.CARROT, 2 + random.nextInt(3)), new ItemStack(Items.ARROW, 4 + random.nextInt(5)));
            case LANCES -> List.of(BattleRelicBlock.worn(new ItemStack(Items.IRON_SPEAR), random), BattleRelicBlock.worn(new ItemStack(Items.CHAINMAIL_HELMET), random));
            case STAKES -> List.of(new ItemStack(Items.OAK_LOG, 1 + random.nextInt(2)), new ItemStack(Items.IRON_NUGGET, 2 + random.nextInt(3)));
            case HEAP -> List.of(BattleRelicBlock.worn(new ItemStack(random.nextInt(4) == 0 ? Items.IRON_CHESTPLATE : Items.CHAINMAIL_CHESTPLATE), random),
                    BattleRelicBlock.worn(new ItemStack(Items.IRON_SWORD), random), new ItemStack(Items.IRON_NUGGET, 2 + random.nextInt(5)));
            case PYRE -> List.of(new ItemStack(Items.CHARCOAL, 1 + random.nextInt(3)), new ItemStack(Items.IRON_NUGGET, 1 + random.nextInt(3)));
            case PAVISE -> List.of(BattleRelicBlock.worn(new ItemStack(Items.SHIELD), random), new ItemStack(Items.ARROW, 4 + random.nextInt(5)));
            case STANDARD -> List.of(new ItemStack(Blocks.BANNER.pick(state.getValue(COLOR))), new ItemStack(Items.STRING, 1 + random.nextInt(2)));
        };
    }

    /** Aus der Brandstelle steigt Rauch, den man von weitem sieht. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(KIND) != Kind.PYRE || state.getValue(GROWN)) {
            return;
        }
        for (int i = 0; i < 2; i++) {
            level.addAlwaysVisibleParticle(random.nextInt(3) == 0 ? ParticleTypes.CAMPFIRE_SIGNAL_SMOKE : ParticleTypes.CAMPFIRE_COSY_SMOKE, true,
                    pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.9, pos.getY() + 0.7 + random.nextDouble() * 0.5, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.9, 0.0, 0.055, 0.0);
        }
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 0.0, 0.0, 0.0);
        }
        if (random.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.7, pos.getY() + 0.25, pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.7, 0.0, 0.01, 0.0);
        }
        if (random.nextInt(8) == 0) {
            level.playLocalSound(pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.7f + random.nextFloat() * 0.4f, 0.6f + random.nextFloat() * 0.4f, false);
        }
    }
}
