package io.github.sirschrolli.kingdomsatwar.fungal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Riesenbovist (seit 3.3.5): ein weißer, praller Pilz, groß wie ein Kürbis. Wer auf ihn tritt, ihn schlägt oder mit einem Pfeil trifft,
 * dem pufft er eine Wolke brauner Sporen ins Gesicht: Ringsum wird jedem schwindelig ({@link #NAUSEA_TICKS}) und die Beine werden schwer.
 * Dann liegt er schlaff da, bis er sich nach {@link #REGROW_TICKS} wieder aufbläht. Wer auf ihn fällt, landet weich wie auf Heu.
 */
public class PuffballBlock extends Block {
    public static final BooleanProperty PUFFED = BooleanProperty.create("puffed");
    /** So weit reicht die Sporenwolke (Blöcke). */
    public static final double REACH = 3.0;
    public static final int NAUSEA_TICKS = 140;
    public static final int REGROW_TICKS = 240;
    /** Die Farbe der Sporen. */
    public static final int SPORES = 0x9A7A4A;
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 10.0, 14.0);
    private static final VoxelShape FLAT = Block.box(3.0, 0.0, 3.0, 13.0, 6.0, 13.0);

    public PuffballBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(PUFFED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PUFFED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PUFFED) ? FLAT : SHAPE;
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
    // Puffen
    // =====================================================================================

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (level instanceof ServerLevel server && triggers(entity)) {
            puff(server, pos, state);
        }
        super.stepOn(level, pos, state, entity);
    }

    /** Wer auf ihn fällt, landet weich (wie auf Heu) – und bekommt die Sporen ab. */
    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
        entity.causeFallDamage(fallDistance, 0.2f, level.damageSources().fall());
        if (level instanceof ServerLevel server && triggers(entity)) {
            puff(server, pos, state);
        }
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (level instanceof ServerLevel server && !player.isCreative()) {
            puff(server, pos, state);
        }
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        if (level instanceof ServerLevel server) {
            puff(server, hit.getBlockPos(), state);
        }
    }

    /** Löst dieses Wesen den Bovist aus? (Spieler im Kreativmodus und Zuschauer nicht.) */
    private static boolean triggers(Entity entity) {
        if (entity instanceof Player player) {
            return !player.isCreative() && !player.isSpectator();
        }
        return entity instanceof LivingEntity;
    }

    /** Der Bovist pufft (wenn er prall ist): Sporen ringsum, dann liegt er schlaff, bis er nachwächst. */
    public static boolean puff(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.hasProperty(PUFFED) || state.getValue(PUFFED)) {
            return false;
        }
        level.setBlock(pos, state.setValue(PUFFED, true), Block.UPDATE_ALL);
        level.scheduleTick(pos, state.getBlock(), REGROW_TICKS);
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.5;
        double z = pos.getZ() + 0.5;
        level.sendParticles(new DustParticleOptions(SPORES, 2.2f), x, y + 0.3, z, 60, 1.1, 0.6, 1.1, 0.02);
        level.sendParticles(ParticleTypes.WHITE_ASH, x, y + 0.4, z, 40, 1.2, 0.8, 1.2, 0.02);
        level.sendParticles(ParticleTypes.POOF, x, y + 0.2, z, 6, 0.3, 0.1, 0.3, 0.02);
        level.playSound(null, pos, SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.BLOCKS, 1.2f, 0.6f);
        AABB cloud = new AABB(pos).inflate(REACH);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, cloud, e -> e.isAlive() && triggers(e)
                && e.distanceToSqr(x, y, z) <= REACH * REACH)) {
            living.addEffect(new MobEffectInstance(MobEffects.NAUSEA, NAUSEA_TICKS, 0));
            living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0));
        }
        return true;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PUFFED)) {
            level.setBlock(pos, state.setValue(PUFFED, false), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.PUFFER_FISH_BLOW_UP, SoundSource.BLOCKS, 0.8f, 0.7f);
        }
    }
}
