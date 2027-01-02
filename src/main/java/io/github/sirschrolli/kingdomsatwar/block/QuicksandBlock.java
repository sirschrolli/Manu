package io.github.sirschrolli.kingdomsatwar.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Treibsand (seit 3.3.3): sieht fast aus wie Sand – etwas dunkler, und wer genau hinsieht, sieht ihn sich langsam regen. Wer hineintritt,
 * sinkt ein: langsam, solange er sich bewegt, schneller, wer stehen bleibt; vorwärts kommt man nur mühsam. Mit Springen kämpft man sich
 * ein Stück herauf, und am Rand steigt man hinaus. Ist der Kopf unten, erstickt man wie in einer Wand (und sieht nur noch Sand). Ein Sturz
 * hinein tut nicht weh. Gegenstände, Pfeile und fallende Blöcke bleiben obenauf liegen; Monster meiden ihn, wenn sie ihn sehen.
 *
 * <p>Seit 3.3.7 liegt er auch in der freien Natur (in der Wüste), und es gibt den Morast der Sümpfe – denselben Block aus nassem
 * Schlamm, mit eigener Todesmeldung. Hin und wieder springen ein paar Körner (oder ein Spritzer Schlamm) von der Fläche auf: Wer genau
 * hinsieht, ist gewarnt.
 */
public class QuicksandBlock extends Block {
    /** So viel der Bewegung bleibt seitwärts (im Treibsand). */
    public static final double DRAG = 0.32;
    /** So viel der Bewegung bleibt senkrecht: wer sich bewegt, wer stehen bleibt, wer sich nach oben kämpft. */
    public static final double SINK_MOVING = 0.07;
    public static final double SINK_STILL = 0.2;
    public static final double STRUGGLE = 0.12;
    /** So kräftig zieht es nach oben, wer springt (vor dem Abbremsen). */
    public static final double STRUGGLE_LIFT = 0.32;
    /** So viel Schaden, solange der Kopf im Treibsand steckt (je halbe Sekunde, wie in einer Wand). */
    public static final float SUFFOCATION = 1.0f;

    /** Woran man darin erstickt (Treibsand oder Morast: die Todesmeldung). */
    private final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> drowning;

    public QuicksandBlock(Properties properties) {
        this(properties, io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes.QUICKSAND);
    }

    /** Seit 3.3.7: mit eigener Todesmeldung (der Morast). */
    public QuicksandBlock(Properties properties, net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> drowning) {
        super(properties);
        this.drowning = drowning;
    }

    /** Ersticken im Treibsand. */
    public static net.minecraft.world.damagesource.DamageSource damage(Level level) {
        return damage(level, io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes.QUICKSAND);
    }

    private static net.minecraft.world.damagesource.DamageSource damage(Level level,
            net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> type) {
        return new net.minecraft.world.damagesource.DamageSource(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getOrThrow(type));
    }

    /** Lebewesen sinken ein; alles andere (Gegenstände, Pfeile, fallende Blöcke) liegt obenauf wie auf Sand. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!context.isPlacement() && context instanceof EntityCollisionContext entityContext && entityContext.getEntity() instanceof LivingEntity living
                && !living.isSpectator()) {
            return Shapes.empty();
        }
        return Shapes.block();
    }

    @Override
    protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return Shapes.block();
    }

    /** Fürs Auge ein ganzer Block (wie Sand): Er verdeckt, was darin steckt. */
    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        if (!(entity instanceof LivingEntity living) || living.isSpectator()) {
            return;
        }
        boolean struggling = living.isJumping();
        boolean moving = Math.abs(living.xxa) > 0.01f || Math.abs(living.zza) > 0.01f;
        if (struggling) {
            // nach oben kämpfen: ein Zug aufwärts, der gleich wieder erlahmt
            Vec3 motion = living.getDeltaMovement();
            living.setDeltaMovement(motion.x, Math.max(motion.y, STRUGGLE_LIFT), motion.z);
        }
        entity.makeStuckInBlock(state, new Vec3(DRAG, struggling ? STRUGGLE : moving ? SINK_MOVING : SINK_STILL, DRAG));
        // der Kopf ist unten: man erstickt (wie in einer Wand, nur mit eigener Todesmeldung)
        if (level instanceof ServerLevel server && living.isAlive() && pos.equals(BlockPos.containing(living.getEyePosition()))) {
            living.hurtServer(server, damage(server, this.drowning), SUFFOCATION);
        }
        if (level instanceof ServerLevel server && (struggling || moving) && server.getRandom().nextInt(4) == 0) {
            // es wirbelt Sand (oder Schlamm) auf, und es schmatzt leise
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), entity.getX(), pos.getY() + 1.0,
                    entity.getZ(), 4, entity.getBbWidth() * 0.4, 0.05, entity.getBbWidth() * 0.4, 0.05);
            if (server.getRandom().nextInt(3) == 0) {
                server.playSound(null, entity.getX(), pos.getY() + 1.0, entity.getZ(), state.getSoundType().getStepSound(), SoundSource.BLOCKS, 0.5f,
                        0.6f + server.getRandom().nextFloat() * 0.2f);
            }
        }
    }

    /** Hin und wieder regt sich die Fläche: ein paar Körner (ein Spritzer Schlamm) springen auf – nur, wo sie frei liegt. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (random.nextInt(12) == 0 && level.getBlockState(pos.above()).isAir()) {
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 1.02,
                    pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0.0, 0.06 + random.nextDouble() * 0.04, 0.0);
        }
    }

    /** Ein Sturz in den Treibsand tut nicht weh (er fängt einen auf). */
    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
        if (fallDistance >= 4.0 && entity instanceof LivingEntity living) {
            living.playSound(state.getSoundType().getFallSound(), 1.0f, 0.6f);
        }
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** Monster gehen nicht hinein (wie in Pulverschnee). */
    @Override
    public @Nullable PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, @Nullable Mob mob) {
        return PathType.POWDER_SNOW;
    }
}
