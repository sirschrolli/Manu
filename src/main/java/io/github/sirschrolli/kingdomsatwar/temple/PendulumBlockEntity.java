package io.github.sirschrolli.kingdomsatwar.temple;

import io.github.sirschrolli.kingdomsatwar.registry.TempleGear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Das schwingende Pendelbeil: Der Schwung ist allein eine Rechnung aus der Weltzeit (und einem Versatz je Ort), so schwingt es auf dem
 * Server und auf jedem Bildschirm gleich. Der Server verletzt, wen die Klinge streift; der Bildschirm lässt sie rauschen.
 */
public class PendulumBlockEntity extends BlockEntity {
    /** Ein ganzer Schwung hin und zurück (Ticks). */
    public static final int PERIOD = 56;
    /** So weit schwingt es zu jeder Seite aus (Bogenmaß, gut 40°). */
    public static final float AMPLITUDE = 0.72f;
    /** Das Lager liegt so weit unter dem Block … */
    public static final float PIVOT_DROP = 0.2f;
    /** … und die Mitte der Klinge so weit unter dem Ende der Stange (die Länge minus das). */
    public static final float BLADE_INSET = 0.45f;
    public static final float DAMAGE = 6.0f;

    public PendulumBlockEntity(BlockPos pos, BlockState state) {
        super(TempleGear.PENDULUM_ENTITY.get(), pos, state);
    }

    /** Der Versatz des Schwungs an diesem Ort (so schwingen benachbarte Pendel nicht im Gleichtakt). */
    public static int phase(BlockPos pos) {
        return Math.floorMod((int) ((pos.asLong() * 0x9E3779B97F4A7C15L) >>> 40), PERIOD);
    }

    /** Der Ausschlag (Bogenmaß; positiv zur positiven Achse hin) zur Zeit {@code time}; mit Strom hängt es still. */
    public static float angle(BlockPos pos, BlockState state, double time) {
        if (state.hasProperty(PendulumBlock.POWERED) && state.getValue(PendulumBlock.POWERED)) {
            return 0.0f;
        }
        return AMPLITUDE * Mth.sin((float) ((time + phase(pos)) / PERIOD * Math.PI * 2.0));
    }

    /** Wie weit die Mitte der Klinge vom Lager entfernt ist. */
    public static float reach(BlockState state) {
        return state.getValue(PendulumBlock.LENGTH) - BLADE_INSET;
    }

    /** Die Mitte der Klinge in der Welt. */
    public static Vec3 blade(BlockPos pos, BlockState state, float angle) {
        float reach = reach(state);
        Direction.Axis axis = state.getValue(PendulumBlock.AXIS);
        double along = Mth.sin(angle) * reach;
        double down = Mth.cos(angle) * reach;
        return new Vec3(pos.getX() + 0.5 + (axis == Direction.Axis.X ? along : 0.0), pos.getY() - PIVOT_DROP - down,
                pos.getZ() + 0.5 + (axis == Direction.Axis.Z ? along : 0.0));
    }

    static void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getValue(PendulumBlock.POWERED)) {
            return;
        }
        long time = level.getGameTime();
        float angle = angle(pos, state, time);
        Vec3 blade = blade(pos, state, angle);
        Direction.Axis axis = state.getValue(PendulumBlock.AXIS);
        double halfAlong = 0.8;
        double halfAcross = 0.22;
        AABB box = new AABB(blade.x - (axis == Direction.Axis.X ? halfAlong : halfAcross), blade.y - 0.45,
                blade.z - (axis == Direction.Axis.Z ? halfAlong : halfAcross), blade.x + (axis == Direction.Axis.X ? halfAlong : halfAcross),
                blade.y + 0.35, blade.z + (axis == Direction.Axis.Z ? halfAlong : halfAcross));
        // die Richtung des Schwungs gerade jetzt (der Stoß geht mit ihm)
        float sign = Mth.cos((float) ((time + phase(pos)) / PERIOD * Math.PI * 2.0)) >= 0.0f ? 1.0f : -1.0f;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box, TempleTraps::hurtable)) {
            if (victim.hurtServer(level, TempleTraps.trap(level), DAMAGE)) {
                double push = 1.1;
                victim.push(axis == Direction.Axis.X ? sign * push : 0.0, 0.32, axis == Direction.Axis.Z ? sign * push : 0.0);
                victim.needsSync = true;
                level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.6), victim.getZ(), 10, 0.3, 0.4, 0.3, 0.3);
            }
        }
    }

    static void clientTick(Level level, BlockPos pos, BlockState state) {
        if (state.getValue(PendulumBlock.POWERED)) {
            return;
        }
        long time = level.getGameTime();
        float now = angle(pos, state, time);
        float before = angle(pos, state, time - 1);
        Vec3 blade = blade(pos, state, now);
        // tief unten rauscht die Klinge vorbei, oben am Wendepunkt knarrt die Kette
        if (Math.signum(now) != Math.signum(before)) {
            level.playLocalSound(blade.x, blade.y, blade.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.BLOCKS, 0.55f, 0.55f, false);
        } else if (Math.abs(now) > AMPLITUDE * 0.985f && Math.abs(now) >= Math.abs(before)) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.25f, 0.6f, false);
        }
    }
}
