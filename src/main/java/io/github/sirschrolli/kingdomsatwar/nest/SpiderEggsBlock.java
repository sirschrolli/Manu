package io.github.sirschrolli.kingdomsatwar.nest;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.NestGear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Spinneneier (seit 3.3.4): ein Gelege aus seidenweißen Eiersäcken im Spinnennest, durch deren Hülle es dunkel schimmert. Kommt ein
 * Spieler auf drei Schritte heran – tritt er darauf oder schlägt er es ab, erst recht –, platzt es auf, und zwei, drei Spinnlinge
 * krabbeln heraus; zurück bleibt die zerrissene Hülle. Spieler im Kreativmodus und Zuschauer lassen es in Ruhe, auf Friedlich schlüpft
 * nichts.
 */
public class SpiderEggsBlock extends Block {
    public static final BooleanProperty HATCHED = BooleanProperty.create("hatched");
    /** Wie nah ein Spieler kommen muss (Blöcke). */
    public static final double REACH = 3.0;
    /** Wie oft das Gelege lauscht (Ticks). */
    private static final int LISTEN = 10;
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 9.0, 14.0);
    private static final VoxelShape HATCHED_SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 4.0, 14.0);

    public SpiderEggsBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(HATCHED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HATCHED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HATCHED) ? HATCHED_SHAPE : SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (direction == Direction.DOWN && !this.canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    // =====================================================================================
    // Lauschen und Schlüpfen
    // =====================================================================================

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!state.getValue(HATCHED) && !old.is(this)) {
            level.scheduleTick(pos, this, LISTEN);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(HATCHED)) {
            return;
        }
        Player near = near(level, pos);
        if (near != null) {
            hatch(level, pos, state, near);
        } else {
            level.scheduleTick(pos, this, LISTEN);
        }
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return !state.getValue(HATCHED);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // (falls das Lauschen je abriss – etwa weil das Gelege ohne Aufstellen in die Welt kam –: wieder aufnehmen)
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, LISTEN);
        }
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier,
            boolean isPrecise) {
        if (level instanceof ServerLevel server && !state.getValue(HATCHED) && entity instanceof Player player && wakes(player)) {
            hatch(server, pos, state, player);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server && !state.getValue(HATCHED) && wakes(player)) {
            spawn(server, pos, player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Weckt dieser Spieler das Gelege (er kann kämpfen; auf Friedlich nie)? */
    static boolean wakes(Player player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator() && player.level().getDifficulty() != Difficulty.PEACEFUL;
    }

    /** Der nächste Spieler, der das Gelege weckt (höchstens {@link #REACH} weit) – oder {@code null}. */
    static @Nullable Player near(ServerLevel level, BlockPos pos) {
        AABB box = new AABB(pos).inflate(REACH);
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player player : level.players()) {
            if (!wakes(player) || !box.contains(player.position())) {
                continue;
            }
            double d = player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            if (d <= REACH * REACH && d < bestDistance) {
                best = player;
                bestDistance = d;
            }
        }
        return best;
    }

    /** Das Gelege platzt: die Hülle reißt, Spinnlinge krabbeln heraus und fallen über {@code target} her. */
    public static void hatch(ServerLevel level, BlockPos pos, BlockState state, @Nullable Player target) {
        level.setBlock(pos, state.setValue(HATCHED, true), Block.UPDATE_ALL);
        spawn(level, pos, target);
    }

    private static void spawn(ServerLevel level, BlockPos pos, @Nullable Player target) {
        RandomSource random = level.getRandom();
        int count = 2 + random.nextInt(2);
        for (int k = 0; k < count; k++) {
            Mob spiderling = ModEntities.SPIDERLING.get().create(level, EntitySpawnReason.TRIGGERED);
            if (spiderling == null) {
                continue;
            }
            double a = random.nextDouble() * Math.PI * 2.0;
            spiderling.snapTo(pos.getX() + 0.5 + Math.cos(a) * 0.3, pos.getY() + 0.1, pos.getZ() + 0.5 + Math.sin(a) * 0.3,
                    random.nextFloat() * 360.0f, 0.0f);
            if (target != null) {
                spiderling.setTarget(target);
            }
            level.addFreshEntity(spiderling);
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, NestGear.SILK_BLOCK.get().defaultBlockState()), pos.getX() + 0.5,
                pos.getY() + 0.4, pos.getZ() + 0.5, 22, 0.3, 0.2, 0.3, 0.08);
        level.sendParticles(ParticleTypes.ITEM_COBWEB, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.35, 0.25, 0.35, 0.04);
        level.playSound(null, pos, SoundEvents.FROGSPAWN_HATCH, SoundSource.BLOCKS, 1.2f, 0.7f);
        level.playSound(null, pos, SoundEvents.SPIDER_AMBIENT, SoundSource.HOSTILE, 0.8f, 1.9f);
    }
}
