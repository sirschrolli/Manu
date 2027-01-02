package io.github.sirschrolli.kingdomsatwar.gardens;

import io.github.sirschrolli.kingdomsatwar.architect.WonderPlans;
import io.github.sirschrolli.kingdomsatwar.arena.StagePlan;
import io.github.sirschrolli.kingdomsatwar.block.SeatBlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Wo in den Hängenden Gärten was ist (seit 2.0): dieselben Maße wie in {@code tools/schoepfung/wunder_gaerten.py}. Vorn (−z) führt die Treppe hinauf, 0/0 ist die Mitte. */
public final class GardenPlan {
    /** Die Terrassen: halbe Breite, vordere und hintere Kante; jede ist {@link #HIGH} hoch. */
    private static final int[][] STEPS = {{23, -20, 20}, {18, -12, 18}, {13, -5, 16}, {8, 1, 14}};
    public static final int HIGH = 5;
    /** Hier wartet sie vor der Treppe, und hier sitzt sie in der Nacht. */
    public static final Vec3 HOME = new Vec3(1.6, 0.0, -28.4);
    public static final Vec3 REST = new Vec3(-5.6, 0.0, -28.8);

    /**
     * Ein Beet.
     *
     * @param x seine linke vordere Ecke, {@code y} die Höhe, in der die Blumen stehen
     * @param level auf welcher Terrasse (1 bis 3)
     * @param across quer (3 × 2) oder längs (2 × 3)
     * @param stand wo die Gärtnerin dabei steht
     */
    public record Bed(int x, int y, int z, int level, boolean across, Vec3 stand) {
        public int wide() {
            return this.across ? 3 : 2;
        }

        public int deep() {
            return this.across ? 2 : 3;
        }

        public Vec3 middle() {
            return new Vec3(this.x + (this.wide() - 1) * 0.5, this.y, this.z + (this.deep() - 1) * 0.5);
        }

        /** Die sechs Stellen, von der Gärtnerin aus die hinterste zuerst. */
        public List<BlockPos> cells() {
            List<BlockPos> cells = new ArrayList<>();
            for (int i = 0; i < this.wide(); i++) {
                for (int k = 0; k < this.deep(); k++) {
                    cells.add(new BlockPos(this.x + i, this.y, this.z + k));
                }
            }
            cells.sort(Comparator.comparingDouble(c -> -this.stand.distanceToSqr(c.getX(), c.getY(), c.getZ())));
            return cells;
        }

        /** Auf welcher Seite der Treppe (−1 links, 1 rechts). */
        public int side() {
            return this.x < 0 ? -1 : 1;
        }
    }

    private static List<Bed> beds;
    private static List<BlockPos> benches;

    private GardenPlan() {}

    /** Die zwanzig Beete; in Beet Nummer n wächst {@code Bloom.ALL.get(n)}. */
    public static synchronized List<Bed> beds() {
        if (beds == null) {
            int[][] half = {{10, 1, -18, 1}, {14, 1, -18, 1}, {20, 1, -11, 0}, {20, 1, 1, 0}, {20, 1, 9, 0}, {10, 2, -10, 1}, {15, 2, -4, 0}, {15, 2, 7, 0}, {9, 3, 1, 0}, {10, 3, 5, 0}};
            List<Bed> out = new ArrayList<>();
            for (int[] h : half) {
                boolean across = h[3] == 1;
                int wide = across ? 3 : 2;
                out.add(bed(-h[0] - wide + 1, h[1], h[2], across));
                out.add(bed(h[0], h[1], h[2], across));
            }
            beds = List.copyOf(out);
        }
        return beds;
    }

    private static Bed bed(int x, int level, int z, boolean across) {
        int y = level * HIGH;
        int wide = across ? 3 : 2;
        int deep = across ? 2 : 3;
        double mx = x + (wide - 1) * 0.5;
        double mz = z + (deep - 1) * 0.5;
        Vec3 front = new Vec3(mx, y, z - 1);
        Vec3 back = new Vec3(mx, y, z + deep);
        Vec3 left = new Vec3(x - 1, y, mz);
        Vec3 right = new Vec3(x + wide, y, mz);
        // (am liebsten steht sie dort, wo der Weg läuft: an der Wand der nächsten Terrasse, mit dem Gesicht nach außen)
        List<Vec3> wanted = across ? List.of(back, front, left, right) : x < 0 ? List.of(right, left, back, front) : List.of(left, right, back, front);
        Vec3 stand = wanted.stream().filter(GardenPlan::walkable).findFirst().orElse(wanted.getFirst());
        return new Bed(x, y, z, level, across, stand);
    }

    private static boolean walkable(Vec3 at) {
        StagePlan plan = StagePlan.of(WonderPlans.GARDENS);
        int x = (int) Math.round(at.x);
        int y = (int) Math.round(at.y);
        int z = (int) Math.round(at.z);
        return open(plan.at(x, y, z)) && open(plan.at(x, y + 1, z)) && !open(plan.at(x, y - 1, z));
    }

    private static boolean open(BlockState state) {
        return state.getFluidState().isEmpty() && state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
    }

    /** Die Bänke, auf denen die Leute am Abend sitzen. */
    public static synchronized List<BlockPos> benches() {
        if (benches == null) {
            StagePlan plan = StagePlan.of(WonderPlans.GARDENS);
            List<BlockPos> out = new ArrayList<>();
            for (int x = -24; x <= 24; x++) {
                for (int y = 0; y <= 4 * HIGH; y++) {
                    for (int z = -31; z <= 21; z++) {
                        if (plan.at(x, y, z).getBlock() instanceof SeatBlock) {
                            out.add(new BlockPos(x, y, z));
                        }
                    }
                }
            }
            benches = List.copyOf(out);
        }
        return benches;
    }

    private static final List<Vec3> FALLS = List.of(fall(-6.5, 0), fall(6.5, 0), fall(-6.5, 1), fall(6.5, 1), fall(-6.5, 2), fall(6.5, 2), fall(-6.5, 3), fall(6.5, 3));

    private static Vec3 fall(double x, int step) {
        return new Vec3(x, (step == 0 ? 1.0 : step * HIGH) - 0.11, STEPS[step][1] - 1.0);
    }

    /** Wo das Wasser aufschlägt: links und rechts der Treppe, je Terrasse eine Stelle (die Mitte zwischen den beiden Strahlen, auf dem Wasserspiegel des Beckens). */
    public static List<Vec3> falls() {
        return FALLS;
    }

    /** Ist diese Stelle der Zeichnung irgendwo in den Gärten, auf dem Platz davor oder gleich daneben? */
    public static boolean inside(Vec3 at) {
        return Math.abs(at.x) < 27.0 && at.z > -35.0 && at.z < 24.0 && at.y > -4.0 && at.y < 38.0;
    }

    /** Ein Stück der Hecke vorn auf der untersten Terrasse (0 bis 1): Dort fliegen immer ein paar Falter. */
    public static Vec3 hedge(double at) {
        double x = (at * 2.0 - 1.0) * 14.0;
        return new Vec3(x < 0 ? x - 9.0 : x + 9.0, HIGH + 1.0, STEPS[0][1]);
    }
}
