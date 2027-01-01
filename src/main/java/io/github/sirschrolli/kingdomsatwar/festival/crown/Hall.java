package io.github.sirschrolli.kingdomsatwar.festival.crown;

import io.github.sirschrolli.kingdomsatwar.court.Court;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Thronsaal, vom Thron aus gesehen (seit 2.0): nach vorn zur Tür, nach rechts und links zu den Wänden. Wie er gebaut ist, weiß niemand vorher (es gibt zwei Baupläne, und mancher baut
 * um) – also wird er ausgemessen, und jeder Platz wird einzeln geprüft.
 *
 * @param throne der Block des Throns
 * @param facing wohin der König schaut
 * @param length so viele Blöcke sind es bis zur Tür (oder bis dorthin, wo der Saal aufhört)
 * @param floor  so hoch liegt der Boden vor dem Podest
 */
public record Hall(BlockPos throne, Direction facing, double length, double floor) {
    private static final int FAR = 30;

    public Vec3 ahead() {
        return new Vec3(this.facing.getStepX(), 0.0, this.facing.getStepZ());
    }

    /** Vom Thron aus nach rechts (für den, der darauf sitzt). */
    public Vec3 beside() {
        return new Vec3(-this.facing.getStepZ(), 0.0, this.facing.getStepX());
    }

    /** So weit vor dem Thron, so weit rechts, auf der Höhe des Throns. */
    public Vec3 at(double d, double s) {
        return Vec3.atBottomCenterOf(this.throne).add(this.ahead().scale(d)).add(this.beside().scale(s));
    }

    /** Dasselbe auf festem Boden ({@code null}: Dort kann niemand stehen). */
    public @Nullable Vec3 stand(ServerLevel level, double d, double s) {
        Vec3 at = this.at(d, s);
        return Court.ground(level, new Vec3(at.x, Math.min(at.y, this.floor + (d < 3.6 ? 4.0 : 1.0)), at.z), 6);
    }

    /** Dasselbe, und wenn dort keiner stehen kann, wenigstens auf der Höhe des Bodens. */
    public Vec3 floor(ServerLevel level, double d, double s) {
        Vec3 at = this.stand(level, d, s);
        Vec3 plain = this.at(d, s);
        return at == null ? new Vec3(plain.x, this.floor, plain.z) : at;
    }

    /** Der Blick vom Thron zur Tür und zurück, als Drehung. */
    public float toDoor() {
        return this.facing.toYRot();
    }

    public float toThrone() {
        return this.facing.toYRot() + 180.0f;
    }

    /** Misst den Saal aus: Erst geht es die Stufen hinab, dann geradeaus bis zur Tür, zur Wand oder unter freien Himmel. */
    public static Hall measure(ServerLevel level, BlockPos throne, Direction facing) {
        Vec3 middle = Vec3.atBottomCenterOf(throne);
        Vec3 ahead = new Vec3(facing.getStepX(), 0.0, facing.getStepZ());
        double y = throne.getY();
        double floor = y;
        double length = 4.0;
        for (int d = 1; d <= FAR; d++) {
            Vec3 at = middle.add(ahead.scale(d));
            BlockPos here = BlockPos.containing(at.x, y, at.z);
            if (d > 3 && (door(level, here) || door(level, here.above()))) {
                length = d;
                break;
            }
            Vec3 ground = Court.ground(level, new Vec3(at.x, y, at.z), 4);
            if (ground == null || ground.y > y + 1.01 && d > 4) {
                break;                                                                         // (eine Wand)
            }
            y = ground.y;
            length = d;
            if (d <= 6) {
                floor = y;
            }
            if (d > 4 && open(level, BlockPos.containing(ground))) {
                length = d - 1.0;
                break;
            }
        }
        return new Hall(throne.immutable(), facing, length, floor);
    }

    /** Unter freiem Himmel: nach der Höhenkarte, nicht nach dem Licht (das ist in einem eben gebauten Saal noch nicht ausgerechnet). */
    private static boolean open(ServerLevel level, BlockPos ground) {
        return level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, ground.getX(), ground.getZ()) <= ground.getY() + 2;
    }

    private static boolean door(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof DoorBlock;
    }

    /** Macht alle Flügel der Tür auf (oder zu). */
    public void doors(ServerLevel level, boolean open) {
        Vec3 at = this.at(this.length, 0.0);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(at.x - 3.0, this.floor - 1.0, at.z - 3.0), BlockPos.containing(at.x + 3.0, this.floor + 1.0, at.z + 3.0))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof DoorBlock door && state.getValue(BlockStateProperties.OPEN) != open) {
                door.setOpen(null, level, state, pos.immutable(), open);
            }
        }
    }

    /** Der Platz draußen vor der Tür. */
    public Vec3 outside(ServerLevel level, double more) {
        return this.floor(level, this.length + more, 0.0);
    }

    /** Alle Stellen links und rechts des Gangs, an denen jemand stehen kann: erst die vorn am Thron. {@code rows}: wie weit neben der Mitte. */
    public List<Vec3> places(ServerLevel level, double from, double step, double... rows) {
        List<Vec3> out = new ArrayList<>();
        for (double d = from; d < this.length - 1.0; d += step) {
            for (double row : rows) {
                for (int s = -1; s <= 1; s += 2) {
                    Vec3 at = this.stand(level, d, s * row);
                    if (at != null && Math.abs(at.y - this.floor) < 0.6) {
                        out.add(at);
                    }
                }
            }
        }
        return out;
    }

    /** Wie weit vor dem Thron das ist. */
    public double depth(Vec3 at) {
        return at.subtract(Vec3.atBottomCenterOf(this.throne)).dot(this.ahead());
    }

    /** Wie weit rechts der Mitte das ist. */
    public double side(Vec3 at) {
        return at.subtract(Vec3.atBottomCenterOf(this.throne)).dot(this.beside());
    }
}
