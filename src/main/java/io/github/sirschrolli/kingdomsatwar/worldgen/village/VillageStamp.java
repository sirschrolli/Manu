package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ein gezeichneter Entwurf, wie ihn die Dörfer brauchen (seit 1.0 Beta 17): das Grundstück ab (0, 0) mit der Vorderseite bei z = 0, der Weg
 * vor dem Haus in der Schicht y = 0 (im Bauplan der Siedlung liegt sie bei −1), dazu, was der Planer und die Bewohner wissen müssen – wo man
 * hereinkommt, wo die Betten stehen und wo man drinnen steht, ohne im Weg zu sein. Aus demselben Entwurf wird überall dasselbe Haus.
 */
final class VillageStamp {
    /** Boden einer Spalte: Fundament unter einer Mauer, Garten und Hof (Erde), oder unberührtes Land am Rand. */
    static final int FOUNDATION = 0;
    static final int YARD = 1;

    final int width;
    final int depth;
    /** Höchste Lage (Dächer, Schornsteine, Fahnen) über dem Weg. */
    final int height;
    /** Die Spalte, in der man von der Straße hereinkommt, und wie weit hinten (z) der Zugang endet. */
    final int door;
    final int access;
    private final int[] cells;
    private final BlockState[] states;
    /** Wächst auf diesem Block etwas (dann muss er Erde sein)? */
    private final boolean[] planted;
    /** Der Pfad durch das Grundstück bis vor die Tür. */
    final List<BlockPos> path;
    /** x, z, Art ({@link #FOUNDATION}, {@link #YARD}) hintereinander. */
    private final int[] columns;
    final BlockState foundation;
    /** Die Kopfenden der Betten. */
    final List<BlockPos> beds;
    final List<BlockPos> chests;
    final List<BlockState> chestStates;
    /** Plätze im Haus und im Hof, an denen jemand stehen und arbeiten kann – alle zu Fuß von der Straße aus erreichbar. */
    final List<BlockPos> spots;
    /** Alles, was man zu Fuß erreicht (für die Prüfung im Spieltest). */
    final Set<BlockPos> reached;

    VillageStamp(Blueprint plan) {
        // das Grundstück: was unten steht; Dach und Erker dürfen einen Block überstehen (zwischen zwei Häusern bleiben zwei frei)
        int x0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE;
        int z0 = Integer.MAX_VALUE;
        int z1 = Integer.MIN_VALUE;
        List<BlockPos> ground = new ArrayList<>(plan.footprint());
        ground.addAll(plan.yard());
        for (Blueprint.Entry e : plan.blocks()) {
            if (e.pos().getY() <= 1 && !e.state().isAir()) {
                ground.add(e.pos());
            }
        }
        for (BlockPos p : ground) {
            x0 = Math.min(x0, p.getX());
            x1 = Math.max(x1, p.getX());
            z0 = Math.min(z0, p.getZ());
            z1 = Math.max(z1, p.getZ());
        }
        x0 = Math.min(x0, plan.bounds().minX() + 1);
        x1 = Math.max(x1, plan.bounds().maxX() - 1);
        z0 = Math.min(z0, plan.bounds().minZ() + 1);
        z1 = Math.max(z1, plan.bounds().maxZ() - 1);
        BlockPos entrance = plan.entrance();
        x0 = Math.min(x0, entrance.getX());
        x1 = Math.max(x1, entrance.getX());
        this.width = x1 - x0 + 1;
        this.depth = z1 - z0 + 1;
        this.height = plan.bounds().maxY() + 1;
        this.door = entrance.getX() - x0;
        this.access = Math.max(-1, entrance.getZ() - z0);

        Map<BlockPos, BlockState> all = new LinkedHashMap<>();
        for (Blueprint.Entry e : plan.blocks()) {
            all.put(this.lot(e.pos(), x0, z0), e.state());
        }
        Map<Long, Integer> kinds = new LinkedHashMap<>();
        for (BlockPos p : plan.yard()) {
            kinds.put(column(p.getX() - x0, p.getZ() - z0), YARD);
        }
        for (BlockPos p : plan.footprint()) {
            kinds.put(column(p.getX() - x0, p.getZ() - z0), FOUNDATION);
        }
        // auch was ohne Fundament auf dem Boden steht (Bänke, Fässer, Zäune) oder nur darüber hängt, braucht ebenen Boden darunter – und
        // einen Block ringsum, damit nirgends eine Stufe im Weg ist
        Set<Long> near = new HashSet<>();
        for (Map.Entry<BlockPos, BlockState> e : all.entrySet()) {
            if (e.getKey().getY() <= 2 && !e.getValue().isAir()) {
                near.add(column(e.getKey().getX(), e.getKey().getZ()));
            }
        }
        near.addAll(kinds.keySet());
        for (int z = this.access; z >= 0; z--) {
            near.add(column(this.door, z));
        }
        for (long key : List.copyOf(near)) {
            int x = (int) (key >> 32);
            int z = (int) key;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (x + dx >= 0 && z + dz >= 0 && x + dx < this.width && z + dz < this.depth) {
                        kinds.putIfAbsent(column(x + dx, z + dz), YARD);
                    }
                }
            }
        }
        this.columns = new int[kinds.size() * 3];
        int n = 0;
        for (Map.Entry<Long, Integer> e : kinds.entrySet()) {
            this.columns[n++] = (int) (e.getKey() >> 32);
            this.columns[n++] = (int) (long) e.getKey();
            this.columns[n++] = e.getValue();
        }
        this.foundation = plan.foundation();
        // Luft muss nur mit, wo sie in den Boden schneidet (Schächte, Keller): darüber räumt das Fundament
        List<Map.Entry<BlockPos, BlockState>> kept = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> e : all.entrySet()) {
            if (!e.getValue().isAir() || e.getKey().getY() <= 0) {
                kept.add(e);
            }
        }
        this.cells = new int[kept.size() * 3];
        this.states = new BlockState[kept.size()];
        this.planted = new boolean[kept.size()];
        for (int i = 0; i < kept.size(); i++) {
            BlockPos p = kept.get(i).getKey();
            this.cells[i * 3] = p.getX();
            this.cells[i * 3 + 1] = p.getY();
            this.cells[i * 3 + 2] = p.getZ();
            this.states[i] = kept.get(i).getValue();
            BlockState above = all.get(p.above());
            this.planted[i] = above != null && above.getBlock() instanceof VegetationBlock;
        }
        // steht das Haus weiter hinten, führt ein Pfad durch das Grundstück bis zur Tür
        List<BlockPos> walk = new ArrayList<>();
        for (int z = 0; z <= this.access; z++) {
            BlockState under = all.get(new BlockPos(this.door, 0, z));
            BlockState on = all.get(new BlockPos(this.door, 1, z));
            if ((under == null || under.isAir() || under.is(Blocks.GRASS_BLOCK)) && (on == null || on.isAir())) {
                walk.add(new BlockPos(this.door, 0, z));
            }
        }
        this.path = List.copyOf(walk);
        List<BlockPos> heads = new ArrayList<>();
        for (BlockPos bed : plan.beds()) {
            heads.add(this.lot(bed, x0, z0));
        }
        this.beds = List.copyOf(heads);
        List<BlockPos> boxes = new ArrayList<>();
        if (plan.chest() != null) {
            boxes.add(this.lot(plan.chest(), x0, z0));
        }
        for (Map.Entry<BlockPos, BlockState> e : all.entrySet()) {
            if (e.getValue().getBlock() instanceof ChestBlock && !boxes.contains(e.getKey())) {
                boxes.add(e.getKey());
            }
        }
        this.chests = List.copyOf(boxes);
        this.chestStates = boxes.stream().map(all::get).toList();
        this.reached = this.walk(all);
        List<BlockPos> wishes = new ArrayList<>();
        if (plan.workSpot() != null) {
            wishes.add(this.lot(plan.workSpot(), x0, z0));
        }
        for (BlockPos mark : plan.marks()) {
            wishes.add(this.lot(mark, x0, z0));
        }
        this.spots = List.copyOf(this.pick(all, wishes));
    }

    private static long column(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    /** Von den Koordinaten des Bauplans in die des Grundstücks. */
    private BlockPos lot(BlockPos p, int x0, int z0) {
        return new BlockPos(p.getX() - x0, p.getY() + 1, p.getZ() - z0);
    }

    int blocks() {
        return this.states.length;
    }

    int x(int i) {
        return this.cells[i * 3];
    }

    int y(int i) {
        return this.cells[i * 3 + 1];
    }

    int z(int i) {
        return this.cells[i * 3 + 2];
    }

    BlockState state(int i) {
        return this.states[i];
    }

    boolean planted(int i) {
        return this.planted[i];
    }

    int columns() {
        return this.columns.length / 3;
    }

    int columnX(int i) {
        return this.columns[i * 3];
    }

    int columnZ(int i) {
        return this.columns[i * 3 + 1];
    }

    int columnKind(int i) {
        return this.columns[i * 3 + 2];
    }

    /** Was am Entwurf nicht stimmt, wenn hier {@code residents} Leute wohnen sollen (leer: alles gut). */
    List<String> problems(int residents) {
        List<String> out = new ArrayList<>();
        if (this.beds.size() < residents) {
            out.add("nur " + this.beds.size() + " Betten für " + residents + " Bewohner");
        }
        for (BlockPos bed : this.beds) {
            // aufstehen kann man neben dem Bett (Kopf- oder Fußende), auch schräg davor
            if (this.reached.stream().noneMatch(p -> Math.abs(p.getX() - bed.getX()) <= 2 && Math.abs(p.getZ() - bed.getZ()) <= 2
                    && Math.abs(p.getY() - bed.getY()) <= 1)) {
                out.add("Bett " + bed.toShortString() + " von der Straße aus nicht zu erreichen");
            }
        }
        if (residents > 0 && this.spots.size() < Math.min(2, residents)) {
            out.add("kein Platz zum Arbeiten (" + this.spots.size() + ")");
        }
        return out;
    }

    // =====================================================================================
    // Zu Fuß durch das Haus
    // =====================================================================================

    /** Höhe des Hindernisses in einer Zelle: 0 frei, bis 1 voll (Türen, Tore und Teppiche halten nicht auf). */
    private static double top(BlockState state) {
        if (state.isAir() || state.getBlock() instanceof DoorBlock || state.getBlock() instanceof FenceGateBlock) {
            return 0.0;
        }
        try {
            VoxelShape shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            return shape.isEmpty() ? 0.0 : shape.max(Direction.Axis.Y);
        } catch (RuntimeException e) {
            return 1.0;     // ein Block, dessen Form von seiner Umgebung abhängt: lieber nicht hindurch
        }
    }

    private static BlockState at(Map<BlockPos, BlockState> plan, BlockPos p) {
        BlockState state = plan.get(p);
        return state != null ? state : (p.getY() <= 0 ? Blocks.DIRT : Blocks.AIR).defaultBlockState();
    }

    /** Kann man hier stehen: Füße und Kopf frei, darunter etwas, das trägt? */
    private static boolean stand(Map<BlockPos, BlockState> plan, BlockPos p) {
        double floor = top(at(plan, p.below()));
        return top(at(plan, p)) <= 0.2 && top(at(plan, p.above())) <= 0.0 && floor >= 0.5 && floor <= 1.0
                && at(plan, p.below()).getFluidState().isEmpty();
    }

    private static boolean step(BlockState state) {
        return state.getBlock() instanceof StairBlock && state.getValue(StairBlock.HALF) == Half.BOTTOM
                || state.getBlock() instanceof net.minecraft.world.level.block.SlabBlock;
    }

    /** Alles, was man vom Weg vor dem Haus aus erreicht: ebenerdig, über Treppen und Stufen, an Leitern. */
    private Set<BlockPos> walk(Map<BlockPos, BlockState> plan) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        BlockPos start = new BlockPos(this.door, 1, -1);
        seen.add(start);
        open.add(start);
        while (!open.isEmpty()) {
            BlockPos p = open.poll();
            List<BlockPos> next = new ArrayList<>();
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos n = p.relative(dir);
                if (n.getX() < 0 || n.getZ() < -1 || n.getX() >= this.width || n.getZ() >= this.depth) {
                    continue;
                }
                next.add(n);
                if (step(at(plan, n)) && top(at(plan, p.above(2))) <= 0.0) {
                    next.add(n.above());
                }
                if (top(at(plan, n)) <= 0.2 && top(at(plan, n.above())) <= 0.0) {
                    next.add(n.below());
                }
                if (at(plan, n).getBlock() instanceof LadderBlock) {
                    next.add(n);
                }
            }
            if (at(plan, p).getBlock() instanceof LadderBlock) {
                next.add(p.above());
                next.add(p.below());
            }
            for (BlockPos n : next) {
                boolean ladder = at(plan, n).getBlock() instanceof LadderBlock
                        || at(plan, n.below()).getBlock() instanceof LadderBlock && top(at(plan, n)) <= 0.0;
                if (!seen.contains(n) && (stand(plan, n) || ladder)) {
                    seen.add(n);
                    open.add(n);
                }
            }
        }
        return Set.copyOf(seen);
    }

    /** Woran man arbeitet oder sitzt. */
    private static boolean furniture(BlockState state) {
        return state.getBlock() instanceof AbstractFurnaceBlock || state.getBlock() instanceof BarrelBlock || state.getBlock() instanceof ChestBlock
                || state.getBlock() instanceof LayeredCauldronBlock || state.is(Blocks.CRAFTING_TABLE) || state.is(Blocks.LOOM)
                || state.is(io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.OAK_TABLE.get()) || state.is(Blocks.BOOKSHELF)
                || state.is(Blocks.SMITHING_TABLE) || state.is(Blocks.GRINDSTONE) || state.is(Blocks.LECTERN) || state.is(Blocks.CARTOGRAPHY_TABLE)
                || state.is(Blocks.FLETCHING_TABLE) || state.is(Blocks.STONECUTTER);
    }

    /** Bis zu sechs Plätze, zwei Schritte auseinander: zuerst die gewünschten, dann die an Tisch, Herd und Fass, unter Dach vor denen im Hof. */
    private List<BlockPos> pick(Map<BlockPos, BlockState> plan, List<BlockPos> wishes) {
        Map<BlockPos, Integer> score = new HashMap<>();
        for (BlockPos p : this.reached) {
            // unter der Erde arbeitet im Dorf niemand: Über die Leiter im Schacht fände abends keiner zurück
            if (!stand(plan, p) || p.getZ() < 0 || p.getY() < 0 || step(at(plan, p.below())) || at(plan, p).getBlock() instanceof DoorBlock
                    || at(plan, p).getBlock() instanceof FenceGateBlock || at(plan, p).getBlock() instanceof LadderBlock) {
                continue;
            }
            int points = wishes.contains(p) ? 50 - 5 * wishes.indexOf(p) : 0;
            boolean roof = false;
            for (int y = 2; y <= 12 && !roof; y++) {
                roof = !at(plan, p.above(y)).isAir();
            }
            points += roof ? 6 : 0;
            points += p.getY() == 1 || p.getY() == 2 ? 3 : 0;
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockState beside = at(plan, p.relative(dir));
                points += furniture(beside) ? 2 : 0;
                // nicht in der Tür und nicht am Fuß einer Treppe
                points -= beside.getBlock() instanceof DoorBlock || step(beside) || beside.getBlock() instanceof LadderBlock ? 4 : 0;
                points += beside.getBlock() instanceof VegetationBlock ? 1 : 0;
            }
            score.put(p, points);
        }
        List<BlockPos> order = new ArrayList<>(score.keySet());
        order.sort(Comparator.<BlockPos>comparingInt(p -> -score.get(p)).thenComparingInt(BlockPos::getY).thenComparingInt(BlockPos::getZ)
                .thenComparingInt(BlockPos::getX));
        List<BlockPos> out = new ArrayList<>();
        for (int distance : new int[] {2, 1}) {
            for (BlockPos p : order) {
                if (out.size() < 6 && out.stream().noneMatch(o -> o.getY() == p.getY() && o.distManhattan(p) <= distance)) {
                    out.add(p);
                }
            }
        }
        if (out.isEmpty()) {
            out.add(new BlockPos(this.door, 1, -1));
        }
        return out;
    }
}
