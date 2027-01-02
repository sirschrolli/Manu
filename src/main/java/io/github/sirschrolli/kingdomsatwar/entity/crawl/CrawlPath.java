package io.github.sirschrolli.kingdomsatwar.entity.crawl;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Sucht Wege über Böden, Wände und Decken (seit 2.0): Ein Schritt führt an derselben Fläche entlang, in einer Ecke auf die nächste Fläche oder außen um eine
 * Kante herum. Ein Platz ist ein freier Block und die Seite, an der er festen Halt hat.
 */
public final class CrawlPath {
    /** Ein Platz auf einer Fläche. */
    public record Spot(BlockPos cell, Direction face) {}

    /** Wohin die Mitte seines Leibs als Nächstes soll und an welcher Fläche es dabei liegt. */
    public record Mark(Vec3 center, Direction face) {}

    /** Ist man am Ziel? */
    @FunctionalInterface
    public interface Goal {
        boolean reached(Spot spot);
    }

    private static final int REACH = 24;
    private static final Direction[] FACES = Direction.values();

    private final ServerLevel level;
    private final BlockPos origin;
    private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
    // was schon nachgesehen wurde: 1 frei, 2 fest, 3 weder noch
    private final Int2IntOpenHashMap seen = new Int2IntOpenHashMap();

    private CrawlPath(ServerLevel level, BlockPos origin) {
        this.level = level;
        this.origin = origin;
    }

    /** Hat es an dieser Seite festen Halt? */
    public static boolean firm(ServerLevel level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        return state.isCollisionShapeFullBlock(level, pos) || state.isFaceSturdy(level, pos, side);
    }

    public static boolean open(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty() && !state.is(net.minecraft.tags.BlockTags.FIRE);
    }

    private int kind(int x, int y, int z) {
        int key = key(x, y, z) * 8 + 7;
        int known = this.seen.get(key);
        if (known == 0) {
            this.probe.setWithOffset(this.origin, x, y, z);
            if (!this.level.isLoaded(this.probe)) {
                known = 3;
            } else {
                BlockState state = this.level.getBlockState(this.probe);
                known = open(this.level, this.probe) ? 1 : state.isCollisionShapeFullBlock(this.level, this.probe) ? 2 : 3;
            }
            this.seen.put(key, known);
        }
        return known;
    }

    private boolean free(int x, int y, int z) {
        return this.kind(x, y, z) == 1;
    }

    private boolean holds(int x, int y, int z, Direction face) {
        int k = this.kind(x + face.getStepX(), y + face.getStepY(), z + face.getStepZ());
        if (k == 3) {
            this.probe.setWithOffset(this.origin, x + face.getStepX(), y + face.getStepY(), z + face.getStepZ());
            return this.level.isLoaded(this.probe) && this.level.getBlockState(this.probe).isFaceSturdy(this.level, this.probe, face.getOpposite());
        }
        return k == 2;
    }

    private static int key(int x, int y, int z) {
        return (x + 32) << 12 | (y + 32) << 6 | z + 32;
    }

    /** Der Platz, an dem etwas mit seiner Mitte gerade ist (die nächste feste Seite zuerst); {@code null}: in der Luft. */
    public static @Nullable Spot at(ServerLevel level, Vec3 center, Direction now) {
        BlockPos cell = BlockPos.containing(center);
        if (!open(level, cell)) {
            return null;
        }
        if (firm(level, cell.relative(now), now.getOpposite())) {
            return new Spot(cell, now);
        }
        for (Direction face : FACES) {
            if (firm(level, cell.relative(face), face.getOpposite())) {
                return new Spot(cell, face);
            }
        }
        return null;
    }

    /**
     * Der kürzeste Weg zu einem Platz, der {@code goal} genügt.
     *
     * @param aim    ungefähr dort wird gesucht
     * @param budget so viele Plätze sieht es sich höchstens an
     */
    public static @Nullable List<Spot> find(ServerLevel level, Spot start, Vec3 aim, Goal goal, int budget) {
        return new CrawlPath(level, start.cell()).search(start, aim, goal, budget);
    }

    private @Nullable List<Spot> search(Spot start, Vec3 aim, Goal goal, int budget) {
        Int2IntOpenHashMap from = new Int2IntOpenHashMap();
        it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap cost = new it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap();
        cost.defaultReturnValue(Float.MAX_VALUE);
        java.util.PriorityQueue<float[]> open = new java.util.PriorityQueue<>((a, b) -> Float.compare(a[0], b[0]));
        double ax = aim.x - this.origin.getX() - 0.5;
        double ay = aim.y - this.origin.getY() - 0.5;
        double az = aim.z - this.origin.getZ() - 0.5;
        int first = key(0, 0, 0) * 8 + start.face().get3DDataValue();
        cost.put(first, 0.0f);
        open.add(new float[] {0.0f, 0.0f, 0.0f, 0.0f, start.face().get3DDataValue(), 0.0f});
        int looked = 0;
        while (!open.isEmpty() && looked < budget) {
            float[] top = open.poll();
            int x = (int) top[1];
            int y = (int) top[2];
            int z = (int) top[3];
            Direction face = Direction.from3DDataValue((int) top[4]);
            int here = key(x, y, z) * 8 + face.get3DDataValue();
            if (top[5] > cost.get(here) + 1.0e-4f) {
                continue;
            }
            looked++;
            if (goal.reached(new Spot(this.origin.offset(x, y, z), face))) {
                return this.trace(from, here, first);
            }
            for (Direction way : FACES) {
                if (way.getAxis() == face.getAxis()) {
                    continue;
                }
                int nx = x + way.getStepX();
                int ny = y + way.getStepY();
                int nz = z + way.getStepZ();
                if (Math.abs(nx) > REACH || Math.abs(ny) > REACH || Math.abs(nz) > REACH) {
                    continue;
                }
                if (this.holds(x, y, z, way)) {
                    this.step(open, cost, from, here, top[5] + 0.7f, x, y, z, way, ax, ay, az);           // innen in die Ecke
                } else if (this.free(nx, ny, nz)) {
                    if (this.holds(nx, ny, nz, face)) {
                        this.step(open, cost, from, here, top[5] + 1.0f, nx, ny, nz, face, ax, ay, az);   // geradeaus
                    } else {
                        int ox = nx + face.getStepX();
                        int oy = ny + face.getStepY();
                        int oz = nz + face.getStepZ();
                        Direction back = way.getOpposite();
                        if (this.free(ox, oy, oz) && this.holds(ox, oy, oz, back)) {
                            this.step(open, cost, from, here, top[5] + 1.9f, ox, oy, oz, back, ax, ay, az);  // außen um die Kante
                        }
                    }
                }
            }
        }
        return null;
    }

    private void step(java.util.PriorityQueue<float[]> open, it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap cost, Int2IntOpenHashMap from, int before, float price, int x, int y, int z,
            Direction face, double ax, double ay, double az) {
        int key = key(x, y, z) * 8 + face.get3DDataValue();
        if (price >= cost.get(key)) {
            return;
        }
        cost.put(key, price);
        from.put(key, before);
        double dx = x - ax;
        double dy = y - ay;
        double dz = z - az;
        open.add(new float[] {price + (float) Math.sqrt(dx * dx + dy * dy + dz * dz), x, y, z, face.get3DDataValue(), price});
    }

    private List<Spot> trace(Int2IntOpenHashMap from, int last, int first) {
        List<Spot> path = new ArrayList<>();
        int key = last;
        while (true) {
            int cell = key >> 3;
            path.add(new Spot(this.origin.offset((cell >> 12 & 63) - 32, (cell >> 6 & 63) - 32, (cell & 63) - 32), Direction.from3DDataValue(key & 7)));
            if (key == first) {
                break;
            }
            key = from.get(key);
        }
        Collections.reverse(path);
        return path;
    }

    /** Wo die Mitte eines Leibs dieser Breite und Höhe an diesem Platz liegt. */
    public static Vec3 center(Spot spot, double width, double height) {
        double r = 0.5 - Surface.reach(spot.face(), width, height) - 0.003;
        return Vec3.atCenterOf(spot.cell()).add(spot.face().getStepX() * r, spot.face().getStepY() * r, spot.face().getStepZ() * r);
    }

    /** Die Punkte, die es nacheinander abläuft; außen um eine Kante herum braucht es einen mehr. */
    public static List<Mark> marks(List<Spot> path, double width, double height) {
        List<Mark> marks = new ArrayList<>();
        for (int i = 0; i < path.size(); i++) {
            Spot spot = path.get(i);
            if (i > 0) {
                Spot last = path.get(i - 1);
                BlockPos d = spot.cell().subtract(last.cell());
                if (Math.abs(d.getX()) + Math.abs(d.getY()) + Math.abs(d.getZ()) == 2) {
                    // erst über die Kante hinaus, dann um sie herum
                    Spot beyond = new Spot(last.cell().relative(spot.face().getOpposite()), last.face());
                    marks.add(new Mark(center(beyond, width, height), last.face()));
                }
            }
            marks.add(new Mark(center(spot, width, height), spot.face()));
        }
        return marks;
    }
}
