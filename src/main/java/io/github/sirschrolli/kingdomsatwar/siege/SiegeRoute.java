package io.github.sirschrolli.kingdomsatwar.siege;

import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Der Weg, auf dem eine Mannschaft ihr Belagerungsgerät um ein Hindernis herumlenkt: eine kleine Wegsuche (A*) auf dem Gelände
 * ringsum. Ein Gerät ist drei Blöcke breit, nimmt eine Stufe hinauf und höchstens drei hinab, wälzt Laub nieder und meidet
 * Wasser und Abgründe. Gelenkt wird danach nur noch von Wendepunkt zu Wendepunkt ({@link SiegeCrew}).
 */
final class SiegeRoute {
    /** So viele Stellen sieht sie sich höchstens an. */
    private static final int MOST = 900;
    /** So weit (Blöcke) ringsum. */
    private static final int WIDE = 34;
    /** So tief darf es hinabgehen. */
    private static final int DROP = 3;
    private static final int NONE = Integer.MIN_VALUE;
    private static final int[][] STEPS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    /** Wohin sie wollen. */
    final Vec3 goal;
    /** Die Wendepunkte, die noch vor ihnen liegen. */
    final Deque<Vec3> points = new ArrayDeque<>();

    private SiegeRoute(Vec3 goal) {
        this.goal = goal;
    }

    private enum Sort { FREE, FIRM, HIGH, WET }

    private record Node(double x, double z, int y, double cost, double guess, @Nullable Node from) {
        double to(Vec3 goal) {
            return Math.hypot(goal.x - this.x, goal.z - this.z);
        }
    }

    /**
     * Sucht den Weg bis zu einer Stelle, von der aus es geradewegs weitergeht (bis {@code stop} Blöcke vor das Ziel).
     *
     * @return null, wenn es keinen gibt
     */
    static @Nullable SiegeRoute find(ServerLevel level, SiegeWeaponEntity weapon, Vec3 goal, double stop) {
        Vec3 start = weapon.position();
        Ground ground = new Ground(level, weapon);
        Node first = new Node(Mth.floor(start.x) + 0.5, Mth.floor(start.z) + 0.5, Mth.floor(start.y + 0.1), 0.0, 0.0, null);
        double whole = Math.hypot(goal.x - start.x, goal.z - start.z);
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::guess));
        Long2DoubleOpenHashMap best = new Long2DoubleOpenHashMap();
        best.defaultReturnValue(Double.MAX_VALUE);
        open.add(first);
        best.put(key(first.x, first.z), 0.0);
        Node near = first;
        Node end = null;
        for (int looked = 0; looked < MOST && !open.isEmpty();) {
            Node node = open.poll();
            if (node.cost > best.get(key(node.x, node.z))) {
                continue;
            }
            looked++;
            double far = node.to(goal);
            double free = far - stop;
            if (far < near.to(goal)) {
                near = node;
            }
            // von hier aus geradeaus? Bis ans Ziel – oder, ist es noch weit, wenigstens ein gutes Stück und näher als zuvor
            if (free <= 0.3 || (free <= 12.0 || far < whole - 1.0) && ground.line(node.x, node.z, node.y, goal.x, goal.z, Math.min(free, 12.0)) != NONE) {
                end = node;
                break;
            }
            int[] around = new int[STEPS.length];
            double tight = 0.0;
            for (int i = 0; i < STEPS.length; i++) {
                around[i] = ground.stand(node.x + STEPS[i][0], node.z + STEPS[i][1], node.y);
                if (i < 4 && around[i] == NONE) {
                    tight += 0.4;
                }
            }
            for (int i = 0; i < STEPS.length; i++) {
                int dx = STEPS[i][0];
                int dz = STEPS[i][1];
                double x = node.x + dx;
                double z = node.z + dz;
                if (around[i] == NONE || Math.abs(x - first.x) > WIDE || Math.abs(z - first.z) > WIDE) {
                    continue;
                }
                // schräg nur, wo es an beiden Ecken vorbeikommt
                if (i > 3 && (around[dx > 0 ? 0 : 1] == NONE || around[dz > 0 ? 2 : 3] == NONE)) {
                    continue;
                }
                int up = around[i] - node.y;
                double cost = node.cost + (i > 3 ? 1.414 : 1.0) + tight + (up > 0 ? 1.5 * up : -0.5 * up);
                long key = key(x, z);
                if (cost < best.get(key)) {
                    best.put(key, cost);
                    open.add(new Node(x, z, around[i], cost, cost + Math.hypot(goal.x - x, goal.z - z), node));
                }
            }
        }
        // ganz herum führt kein Weg: wenigstens so nah heran, wie es geht
        if (end == null) {
            if (near.to(goal) >= whole - 2.0) {
                return null;
            }
            end = near;
        }
        List<Node> path = new ArrayList<>();
        for (Node node = end; node != null; node = node.from) {
            path.addFirst(node);
        }
        // was sich geradewegs verbinden lässt, wird ein einziges Stück
        SiegeRoute route = new SiegeRoute(goal);
        double x = start.x;
        double z = start.z;
        int y = first.y;
        for (int i = 0; i < path.size(); i++) {
            while (i + 1 < path.size()) {
                Node next = path.get(i + 1);
                if (ground.line(x, z, y, next.x, next.z, Math.hypot(next.x - x, next.z - z)) != next.y) {
                    break;
                }
                i++;
            }
            Node at = path.get(i);
            x = at.x;
            z = at.z;
            y = at.y;
            route.points.add(new Vec3(x, y, z));
        }
        return route;
    }

    private static long key(double x, double z) {
        return BlockPos.asLong(Mth.floor(x), 0, Mth.floor(z));
    }

    /** Das Gelände ringsum, wie es dieses Gerät sieht. Jeder Block wird nur einmal nachgesehen. */
    private static final class Ground {
        private final ServerLevel level;
        private final double half;
        private final boolean crushes;
        private final Long2ObjectOpenHashMap<Sort> blocks = new Long2ObjectOpenHashMap<>();

        Ground(ServerLevel level, SiegeWeaponEntity weapon) {
            this.level = level;
            this.half = weapon.getBbWidth() / 2.0 + 0.03;
            this.crushes = SiegeImpacts.blockDamageAllowed(level, weapon.position());
        }

        private Sort sort(int x, int y, int z) {
            long key = BlockPos.asLong(x, y, z);
            Sort sort = this.blocks.get(key);
            if (sort == null) {
                BlockPos pos = BlockPos.of(key);
                if (!this.level.isLoaded(pos)) {
                    sort = Sort.FIRM;
                } else {
                    BlockState state = this.level.getBlockState(pos);
                    VoxelShape shape = state.getCollisionShape(this.level, pos);
                    double high = shape.isEmpty() ? 0.0 : shape.max(Direction.Axis.Y);
                    // (Schnee und Teppich hebt es kaum, Zäune und Mauern sind höher als eine Stufe)
                    sort = high <= 0.2 ? state.getFluidState().isEmpty() ? Sort.FREE : Sort.WET
                            : this.crushes && SiegeImpacts.isBrush(state) ? Sort.FREE : high > 1.0 ? Sort.HIGH : Sort.FIRM;
                }
                this.blocks.put(key, sort);
            }
            return sort;
        }

        /** Die Höhe des Bodens in einer Säule für einen, der von {@code from} kommt; {@link #NONE}: Wand, Wasser, Abgrund. */
        private int column(int x, int z, int from) {
            for (int y = from + 1; y <= from + 2; y++) {
                Sort sort = this.sort(x, y, z);
                if (sort == Sort.FIRM || sort == Sort.HIGH) {
                    return NONE;
                }
            }
            for (int y = from; y >= from - 1 - DROP; y--) {
                Sort sort = this.sort(x, y, z);
                if (sort != Sort.FREE) {
                    return sort == Sort.WET || sort == Sort.HIGH && y == from ? NONE : y + 1;
                }
            }
            return NONE;
        }

        /** Auf welcher Höhe stünde das Gerät mit seiner Mitte dort, käme es von {@code from}? {@link #NONE}: Es hat keinen Platz. */
        int stand(double x, double z, int from) {
            int top = NONE;
            for (int cx = Mth.floor(x - this.half); cx <= Mth.floor(x + this.half); cx++) {
                for (int cz = Mth.floor(z - this.half); cz <= Mth.floor(z + this.half); cz++) {
                    int high = this.column(cx, cz, from);
                    if (high == NONE) {
                        return NONE;
                    }
                    top = Math.max(top, high);
                }
            }
            return top;
        }

        /** Kommt es von dort {@code far} Blöcke weit geradewegs auf (toX, toZ) zu? Die Höhe am Ende, sonst {@link #NONE}. */
        int line(double x, double z, int y, double toX, double toZ, double far) {
            double whole = Math.hypot(toX - x, toZ - z);
            int n = Mth.ceil(far / 0.5);
            int high = y;
            for (int i = 1; i <= n && high != NONE; i++) {
                double part = far * i / n / whole;
                high = this.stand(x + (toX - x) * part, z + (toZ - z) * part, high);
            }
            return high;
        }
    }
}
