package io.github.sirschrolli.kingdomsatwar.tourney;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.Tourneys;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Schranken (seit 3.0.5): eine gerade Reihe {@link TiltBlock Turnierschranken} auf einer Höhe – zu beiden Seiten je eine Bahn,
 * auf der die Ritter gegeneinander anreiten, die Schranke zur Linken. Gerechnet wird längs der Schranke ({@code along}: die Blöcke
 * {@code from} bis {@code to}, in Blöcken entlang der Achse) und quer zu ihr ({@code side}: Abstand von ihrer Mitte, die eine Bahn
 * hat ein positives, die andere ein negatives Vorzeichen).
 *
 * <p>Die Enden heißen 0 (bei {@code from}) und 1 (bei {@code to}). Vor jedem Ende warten die Reiter ({@link #stand}), hinter dem
 * anderen reiten sie aus und wenden um das Ende der Schranke herum auf die andere Seite ({@link #turnAt}).
 */
public record Lists(Direction.Axis axis, int from, int to, int across, int y) {
    /** So lang muss die Reihe mindestens sein (Blöcke) – sonst kommt kein Ross in den Galopp – und höchstens. */
    public static final int MIN_LENGTH = 16;
    public static final int MAX_LENGTH = 64;
    /** So weit liegt die Mitte jeder Bahn neben der Mitte der Schranke (Blöcke). */
    public static final double LANE = 1.6;
    /** So weit vor dem Ende der Schranke warten die Reiter (Blöcke). */
    public static final double STAND = 2.0;
    /** So weit hinter dem Ende reitet der Ritter nach dem Gang aus, dann wendet er (Blöcke). */
    public static final double TURN = 4.5;
    /** So weit um die Tafel herum wird nach der Schranke gesucht (Blöcke). */
    public static final int SEARCH = 4;
    /** So weit quer zur Schranke muss die Bahn frei sein (Blöcke von der Mitte), und so weit über die Enden hinaus. */
    static final int CLEAR_SIDE = 2;
    static final int CLEAR_ENDS = 7;

    public static final Codec<Lists> CODEC = RecordCodecBuilder.create(i -> i.group(
            Direction.Axis.CODEC.fieldOf("axis").forGetter(Lists::axis),
            Codec.INT.fieldOf("from").forGetter(Lists::from),
            Codec.INT.fieldOf("to").forGetter(Lists::to),
            Codec.INT.fieldOf("across").forGetter(Lists::across),
            Codec.INT.fieldOf("y").forGetter(Lists::y)
    ).apply(i, Lists::new));

    // =====================================================================================
    // Finden
    // =====================================================================================

    /**
     * Die Schranken bei der Turniertafel {@code near}: die nächste Turnierschranke im Umkreis von {@value #SEARCH} Blöcken und die ganze
     * gerade Reihe, zu der sie gehört (gleiche Richtung, gleiche Höhe, ohne Lücke) – oder {@code null}, wenn keine da ist.
     */
    public static @Nullable Lists find(Level level, BlockPos near) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(near.offset(-SEARCH, -1, -SEARCH), near.offset(SEARCH, 1, SEARCH))) {
            if (level.getBlockState(pos).is(Tourneys.TILT.get())) {
                double dist = pos.distSqr(near);
                if (dist < bestDist) {
                    bestDist = dist;
                    best = pos.immutable();
                }
            }
        }
        if (best == null) {
            return null;
        }
        Direction.Axis axis = level.getBlockState(best).getValue(TiltBlock.AXIS);
        Direction forward = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        int from = 0;
        while (from > -MAX_LENGTH && isTilt(level, best.relative(forward, from - 1), axis)) {
            from--;
        }
        int to = 0;
        while (to < MAX_LENGTH && isTilt(level, best.relative(forward, to + 1), axis)) {
            to++;
        }
        int base = axis == Direction.Axis.X ? best.getX() : best.getZ();
        int across = axis == Direction.Axis.X ? best.getZ() : best.getX();
        return new Lists(axis, base + from, base + to, across, best.getY());
    }

    private static boolean isTilt(Level level, BlockPos pos, Direction.Axis axis) {
        BlockState state = level.getBlockState(pos);
        return state.is(Tourneys.TILT.get()) && state.getValue(TiltBlock.AXIS) == axis;
    }

    /** Wie viele Schranken die Reihe hat. */
    public int count() {
        return this.to - this.from + 1;
    }

    /** Lang genug (und nicht zu lang)? */
    public boolean longEnough() {
        return this.count() >= MIN_LENGTH && this.count() <= MAX_LENGTH;
    }

    /** Stehen alle Schranken der Reihe noch? */
    public boolean intact(Level level) {
        for (int a = this.from; a <= this.to; a++) {
            if (!isTilt(level, this.block(a, 0), this.axis)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Wo die Bahn nicht frei ist: neben der Schranke bis {@value #CLEAR_SIDE} Blöcke weit und über die Enden hinaus bis
     * {@value #CLEAR_ENDS} Blöcke muss man auf drei Blöcke Höhe reiten können (die Tafel selbst stört nicht); neben der Schranke braucht
     * es festen Boden. Ohne Hindernis {@code null}.
     */
    public @Nullable BlockPos obstruction(Level level) {
        for (int a = this.from - CLEAR_ENDS; a <= this.to + CLEAR_ENDS; a++) {
            boolean beside = a >= this.from - 2 && a <= this.to + 2;
            for (int s = -CLEAR_SIDE; s <= CLEAR_SIDE; s++) {
                if (s == 0 && a >= this.from && a <= this.to) {
                    continue; // die Schranke selbst
                }
                for (int dy = 0; dy < 3; dy++) {
                    BlockPos pos = this.block(a, s).above(dy);
                    BlockState state = level.getBlockState(pos);
                    if (!state.getCollisionShape(level, pos).isEmpty() && !state.is(Tourneys.TOURNEY_BOARD.get())) {
                        return pos;
                    }
                }
                if (beside && s != 0) {
                    BlockPos ground = this.block(a, s).below();
                    if (level.getBlockState(ground).getCollisionShape(level, ground).isEmpty()) {
                        return ground;
                    }
                }
            }
        }
        return null;
    }

    // =====================================================================================
    // Rechnen
    // =====================================================================================

    /** Der Block {@code a} längs, {@code s} quer zur Schranke (auf ihrer Höhe). */
    public BlockPos block(int a, int s) {
        return this.axis == Direction.Axis.X ? new BlockPos(a, this.y, this.across + s) : new BlockPos(this.across + s, this.y, a);
    }

    /** Wie weit längs der Schranke (Blöcke). */
    public double along(Vec3 pos) {
        return this.axis == Direction.Axis.X ? pos.x : pos.z;
    }

    /** Wie weit quer zur Schranke, von ihrer Mitte aus (mit Vorzeichen: welche Seite). */
    public double side(Vec3 pos) {
        return (this.axis == Direction.Axis.X ? pos.z : pos.x) - (this.across + 0.5);
    }

    /** Die Stelle {@code along} längs und {@code side} quer, auf dem Boden der Bahn. */
    public Vec3 at(double along, double side) {
        double across = this.across + 0.5 + side;
        return this.axis == Direction.Axis.X ? new Vec3(along, this.y, across) : new Vec3(across, this.y, along);
    }

    /** Die Außenkante der Schranke am Ende {@code end} (längs). */
    public double face(int end) {
        return end == 0 ? this.from : this.to + 1.0;
    }

    /** In welche Richtung (längs) es am Ende {@code end} aus den Schranken hinaus geht: −1 oder +1. */
    public static int out(int end) {
        return end == 0 ? -1 : 1;
    }

    /** Wo die Reiter am Ende {@code end} warten (längs). */
    public double stand(int end) {
        return this.face(end) + out(end) * STAND;
    }

    /** Wo der Ritter hinter dem Ende {@code end} wendet (längs). */
    public double turnAt(int end) {
        return this.face(end) + out(end) * TURN;
    }

    /** Die Mitte der Schranken (zum Messen, wer weit weg ist). */
    public Vec3 center() {
        return this.at((this.from + this.to + 1) / 2.0, 0.0);
    }

    /** Die Blickrichtung (Grad, wie bei Minecraft) für einen Ritt längs der Schranke in Richtung {@code dir} (+1 oder −1). */
    public float yaw(int dir) {
        double dx = this.axis == Direction.Axis.X ? dir : 0.0;
        double dz = this.axis == Direction.Axis.Z ? dir : 0.0;
        return yaw(dx, dz);
    }

    /** Die Blickrichtung (Grad) für eine Bewegung um ({@code dx}, {@code dz}). */
    public static float yaw(double dx, double dz) {
        return (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
    }

    /** An welchem Ende (0 oder 1) die Stelle näher liegt. */
    public int nearerEnd(Vec3 pos) {
        double a = this.along(pos);
        return Math.abs(a - this.face(0)) <= Math.abs(a - this.face(1)) ? 0 : 1;
    }
}
