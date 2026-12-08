package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.block.garden.TallDecorBlock;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Gardens;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Labyrinth (seit 3.1.1): ein Irrgarten aus Stein und Hecke auf freiem Land. Die Mauern sind zwei Lagen verwitterter
 * Steinziegel hoch, darüber dichte Hecke – zu hoch, um darüber zu sehen; an jeder Ecke ein Pfosten mit einer Platte, auf manchen
 * eine Laterne. Die Gänge sind drei Blöcke breit, ihr Boden altes Pflaster, Kies und Gras. In den Sackgassen liegt, was die Verirrten
 * zurückließen: Gebeine, Spinnweben, selten eine Truhe. Durch ein Tor im Süden – zwei hohe Pfosten, darüber ein gehörnter Schädel –
 * geht es hinein bis zur Tür der Arena im Norden.
 *
 * <p>Die Arena in der Mitte: ein Kampfplatz aus festgetretener Erde, Kies und Sand mit zerbrochenen Säulen, im Süden ein Strohlager
 * zwischen Knochen – darauf schläft Asterion, der Minotaurus –, hinter ihm sein Hort.
 *
 * <p>Seit 3.2.1 entsteht das <b>große Heckenlabyrinth</b> ({@link #GRAND}): 17 × 17 Zellen (69 Blöcke im Geviert), die Mauern fünf
 * Blöcke hoch (zwei Lagen Stein, drei Lagen Hecke), vier Plätze aus je zwei mal zwei Zellen mit Rasen, Blumen und einer Statue auf
 * ihrem Sockel (sie alle blicken zur Mitte), Heckenbögen über manchen Durchgängen, vor dem Tor zwei steinerne Löwen, eine Arena aus
 * fünf mal fünf Zellen mit sechs Säulen. Auf ihm liegt ein Bann (siehe {@link LabyrinthWard}). Labyrinthe aus älteren Welten
 * (Bauteile ohne Fassung) bleiben, wie sie waren ({@link #CLASSIC}).
 *
 * <p>Eigene Koordinaten: Mitte bei (0, 0, 0); y = 0 ist der erste freie Block über dem Boden. Zelle (i, j) reicht innen von
 * x = −half + 4i + 1 bis + 3 (ebenso z mit j); i wächst nach Osten, j nach Süden.
 */
final class Labyrinth {
    /** Abstand der Mauerlinien: ein Gang ist drei Blöcke breit, die Mauer einen. */
    static final int PITCH = 4;
    /** Die Fassung im ersten Datenwert des Bauteils: das große Labyrinth (seit 3.2.1); ohne Fassung das alte. */
    static final int GRAND_VERSION = 2;
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /**
     * Ein Grundriss.
     *
     * @param cells Zellen je Seite
     * @param arenaLo erste Zelle der Arena (in beiden Richtungen)
     * @param arenaHi letzte Zelle der Arena
     * @param gate die Spalte des Eingangs (Süden) und der Tür der Arena (Norden)
     * @param hedge Lagen Hecke über den zwei Lagen Stein
     * @param loops so viele Wände werden zusätzlich geöffnet (dann gibt es mehr als einen Weg)
     * @param lostChests höchstens so viele Truhen in den Sackgassen
     * @param lanterns Anteil der Pfosten mit Laterne
     * @param grand das große Labyrinth (Plätze mit Statuen, Heckenbögen, Löwen am Tor)
     * @param bed Asterions Lager im Süden der Arena
     * @param hoard sein Hort dahinter
     * @param pillars die zerbrochenen Säulen der Arena (x, z, Höhe)
     */
    record Layout(int cells, int arenaLo, int arenaHi, int gate, int hedge, int loops, int lostChests, float lanterns, boolean grand,
            BlockPos bed, BlockPos hoard, int[][] pillars) {
        /** Halbe Breite: die äußeren Mauern stehen bei ±half. */
        int half() {
            return this.cells * PITCH / 2;
        }

        /** Wo eine Mauerlinie steht (−half, −half + 4 … half). */
        int line(int i) {
            return -this.half() + i * PITCH;
        }

        /** Die Mitte einer Zelle. */
        int center(int i) {
            return this.line(i) + 2;
        }

        /** Halbe Breite der Arena innen. */
        int arena() {
            return this.line(this.arenaHi + 1) - 1;
        }

        boolean arena(int i, int j) {
            return i >= this.arenaLo && i <= this.arenaHi && j >= this.arenaLo && j <= this.arenaHi;
        }

        /** So hoch sind die Mauern: sie reichen von y = 0 bis top − 1. */
        int top() {
            return 2 + this.hedge;
        }

        /** Der Halbmesser des ebenen Rasens um das Labyrinth. */
        double pad() {
            return this.half() * (this.grand ? 1.4 : 1.45);
        }

        /** Die halbe Breite des Bauteils (Rasen samt Böschung; darüber hinaus reicht auch der Flugbann nicht). */
        int reach() {
            return this.half() + (this.grand ? 20 : 16);
        }
    }

    /** Das Labyrinth bis 3.2.0: 11 × 11 Zellen, 45 Blöcke im Geviert, die Mauern vier Blöcke hoch. */
    static final Layout CLASSIC = new Layout(11, 4, 6, 5, 2, 7, 3, 0.11f, false, new BlockPos(0, 0, 3), new BlockPos(0, 0, 5),
            new int[][] {{-3, -3, 3}, {3, -3, 2}, {-3, 2, 2}, {3, 2, 3}});
    /** Das große Heckenlabyrinth (seit 3.2.1): 17 × 17 Zellen, 69 Blöcke im Geviert, die Mauern fünf Blöcke hoch. */
    static final Layout GRAND = new Layout(17, 6, 10, 8, 3, 12, 5, 0.16f, true, new BlockPos(0, 0, 5), new BlockPos(0, 0, 8),
            new int[][] {{-6, -6, 4}, {6, -6, 3}, {-7, 0, 2}, {7, 0, 4}, {-6, 6, 3}, {6, 6, 2}});

    /** Die Maße des Labyrinths, das in neuen Welten entsteht. */
    static final int HALF = GRAND.half();
    static final int ARENA = GRAND.arena();
    static final BlockPos BED = GRAND.bed();
    static final BlockPos HOARD = GRAND.hoard();

    private Labyrinth() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, GRAND.half(), 7);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.LABYRINTH, 0, origin, rotation, seed, new int[] {GRAND_VERSION}, box(origin, rotation, GRAND));
    }

    static BoundingBox box(BlockPos origin, Rotation rotation, Layout layout) {
        int r = layout.reach();
        return SitePiece.box(origin, rotation, -r, -25, -r, r, 14, r);
    }

    /** Der Grundriss eines Bauteils: ein Labyrinth aus einer älteren Welt (ohne Fassung) bleibt das alte. */
    static Layout layout(SitePiece piece) {
        return piece.data(0) == GRAND_VERSION ? GRAND : CLASSIC;
    }

    static void build(VillageBuilder b, SitePiece piece) {
        Layout layout = layout(piece);
        new Builder(b, layout, new Maze(layout, piece.seed())).build();
    }

    // =====================================================================================
    // Der Irrgarten
    // =====================================================================================

    /** Welche Wände offen sind – aus dem Samen, in jedem Chunk gleich. */
    static final class Maze {
        final Layout layout;
        /** east[i][j]: die Wand östlich der Zelle (i, j) ist offen; south[i][j]: die Wand südlich. */
        final boolean[][] east;
        final boolean[][] south;
        /** Die Plätze des großen Labyrinths: je die nordwestliche ihrer zwei mal zwei Zellen. */
        final List<int[]> plazas = new ArrayList<>();

        Maze(Layout layout, long seed) {
            this.layout = layout;
            int n = layout.cells();
            this.east = new boolean[n][n];
            this.south = new boolean[n][n];
            Random random = new Random(seed ^ 0x4C414259L);
            boolean[][] seen = new boolean[n][n];
            for (int i = layout.arenaLo(); i <= layout.arenaHi(); i++) {
                for (int j = layout.arenaLo(); j <= layout.arenaHi(); j++) {
                    seen[i][j] = true;                           // die Arena gehört nicht zum Irrgarten
                }
            }
            // ein Weg durch alle Zellen (Tiefensuche mit Rückweg), vom Eingang aus
            Deque<int[]> stack = new ArrayDeque<>();
            stack.push(new int[] {layout.gate(), n - 1});
            seen[layout.gate()][n - 1] = true;
            while (!stack.isEmpty()) {
                int[] c = stack.peek();
                List<int[]> next = new ArrayList<>(4);
                for (int[] d : DIRS) {
                    int i = c[0] + d[0];
                    int j = c[1] + d[1];
                    if (i >= 0 && i < n && j >= 0 && j < n && !seen[i][j]) {
                        next.add(new int[] {i, j});
                    }
                }
                if (next.isEmpty()) {
                    stack.pop();
                    continue;
                }
                int[] c2 = next.get(random.nextInt(next.size()));
                this.open(c[0], c[1], c2[0], c2[1]);
                seen[c2[0]][c2[1]] = true;
                stack.push(c2);
            }
            if (layout.grand()) {
                this.plazas(seed);
            }
            // ein paar Schleifen: dann führt mehr als ein Weg zum Ziel
            for (int k = 0, tries = 0; k < layout.loops() && tries < 200; tries++) {
                int i = random.nextInt(n);
                int j = random.nextInt(n);
                int[] d = DIRS[random.nextInt(4)];
                int ni = i + d[0];
                int nj = j + d[1];
                if (ni < 0 || ni >= n || nj < 0 || nj >= n || layout.arena(i, j) || layout.arena(ni, nj) || this.isOpen(i, j, ni, nj)) {
                    continue;
                }
                this.open(i, j, ni, nj);
                k++;
            }
            // die Arena innen offen, ihre Tür im Norden
            for (int i = layout.arenaLo(); i <= layout.arenaHi(); i++) {
                for (int j = layout.arenaLo(); j <= layout.arenaHi(); j++) {
                    if (i < layout.arenaHi()) {
                        this.east[i][j] = true;
                    }
                    if (j < layout.arenaHi()) {
                        this.south[i][j] = true;
                    }
                }
            }
            this.open(layout.gate(), layout.arenaLo() - 1, layout.gate(), layout.arenaLo());
        }

        /** Vier Plätze, einer je Viertel, mit einem Ring aus Gängen zwischen ihnen und der Außenmauer bzw. der Arena. */
        private void plazas(long seed) {
            Random random = new Random(seed ^ 0x504C415AL);
            int n = this.layout.cells();
            for (int q = 0; q < 4; q++) {
                int pi = q % 2 == 0 ? 1 + random.nextInt(3) : n - 5 + random.nextInt(3);
                int pj = q / 2 == 0 ? 1 + random.nextInt(3) : n - 5 + random.nextInt(3);
                this.plazas.add(new int[] {pi, pj});
                this.open(pi, pj, pi + 1, pj);
                this.open(pi, pj + 1, pi + 1, pj + 1);
                this.open(pi, pj, pi, pj + 1);
                this.open(pi + 1, pj, pi + 1, pj + 1);
            }
        }

        void open(int i0, int j0, int i1, int j1) {
            if (i0 == i1) {
                this.south[i0][Math.min(j0, j1)] = true;
            } else {
                this.east[Math.min(i0, i1)][j0] = true;
            }
        }

        boolean isOpen(int i0, int j0, int i1, int j1) {
            return i0 == i1 ? this.south[i0][Math.min(j0, j1)] : this.east[Math.min(i0, i1)][j0];
        }

        /** Gehört die Zelle zu einem Platz? */
        boolean plaza(int i, int j) {
            for (int[] p : this.plazas) {
                if (i >= p[0] && i <= p[0] + 1 && j >= p[1] && j <= p[1] + 1) {
                    return true;
                }
            }
            return false;
        }

        /** Ist der Kreuzungspunkt (i, j) der Mittelpunkt eines Platzes (dort steht die Statue statt eines Pfostens)? */
        boolean plazaCenter(int i, int j) {
            for (int[] p : this.plazas) {
                if (i == p[0] + 1 && j == p[1] + 1) {
                    return true;
                }
            }
            return false;
        }

        /** Die Ausgänge einer Zelle. */
        int exits(int i, int j) {
            int n = this.layout.cells();
            int count = 0;
            if (i > 0 && this.east[i - 1][j]) {
                count++;
            }
            if (i < n - 1 && this.east[i][j]) {
                count++;
            }
            if (j > 0 && this.south[i][j - 1]) {
                count++;
            }
            if (j < n - 1 && this.south[i][j]) {
                count++;
            }
            return count;
        }

        /** Eine Sackgasse (nicht der Eingang, nicht in der Arena)? */
        boolean deadEnd(int i, int j) {
            return this.exits(i, j) == 1 && !this.layout.arena(i, j) && !(i == this.layout.gate() && j == this.layout.cells() - 1);
        }

        /** Wohin der einzige Ausgang einer Sackgasse führt. */
        Direction exit(int i, int j) {
            int n = this.layout.cells();
            if (i > 0 && this.east[i - 1][j]) {
                return Direction.WEST;
            }
            if (i < n - 1 && this.east[i][j]) {
                return Direction.EAST;
            }
            if (j > 0 && this.south[i][j - 1]) {
                return Direction.NORTH;
            }
            return Direction.SOUTH;
        }

        /** Ist die Wand westlich der Zelle (i, j) zu (bei i = cells: die östliche Außenmauer)? */
        boolean wallX(int i, int j) {
            return i == 0 || i == this.layout.cells() || !this.east[i - 1][j];
        }

        /** Ist die Wand nördlich der Zelle (i, j) zu (bei j = cells: die südliche Außenmauer, bis auf den Eingang)? */
        boolean wallZ(int i, int j) {
            if (j == this.layout.cells()) {
                return i != this.layout.gate();
            }
            return j == 0 || !this.south[i][j - 1];
        }
    }

    // =====================================================================================
    // Der Bau
    // =====================================================================================

    private static final class Builder {
        private final VillageBuilder b;
        private final Layout layout;
        private final Maze maze;

        Builder(VillageBuilder b, Layout layout, Maze maze) {
            this.b = b;
            this.layout = layout;
            this.maze = maze;
        }

        void build() {
            Kit.pad(this.b, this.layout.pad(), Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.DIRT.defaultBlockState(), 12);
            this.floor();
            this.walls();
            this.gate();
            this.arena();
            if (this.layout.grand()) {
                this.plazas();
            }
            this.deadEnds();
            BlockPos bed = this.layout.bed();
            DeepLair.boss(this.b, ModEntities.MINOTAUR.get(), bed.getX(), bed.getY(), bed.getZ(), 0.0, Direction.NORTH);
        }

        /** Der Boden der Gänge: altes Pflaster, Kies, grobe Erde und Gras, in weichen Flecken. */
        private void floor() {
            int half = this.layout.half();
            int arena = this.layout.arena();
            for (int x = -half; x <= half; x++) {
                for (int z = -half; z <= half; z++) {
                    if (Math.abs(x) <= arena && Math.abs(z) <= arena) {
                        continue;
                    }
                    double n = Kit.smooth(this.b, x, z, 4.0, 17) + (this.b.noise(x, -1, z) - 0.5) * 0.25;
                    BlockState ground = n < 0.3 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                            : n < 0.42 ? Blocks.COBBLESTONE.defaultBlockState()
                            : n < 0.55 ? Blocks.GRAVEL.defaultBlockState()
                            : n < 0.68 ? Blocks.COARSE_DIRT.defaultBlockState()
                            : Blocks.GRASS_BLOCK.defaultBlockState();
                    this.b.set(x, -1, z, ground);
                }
            }
        }

        /** Steinziegel mit Moos und Rissen. */
        private BlockState stone(int x, int y, int z) {
            return Kit.weathered(this.b, x, y, z, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 0.32f,
                    Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 0.16f);
        }

        /** Dichte Hecke: meist Eiche, dazwischen Azalee, selten blühend (alles beständig – sie welkt nicht). */
        private BlockState hedge(int x, int y, int z) {
            float n = this.b.noise(x * 3 + 1, y + 40, z * 5 + 2);
            BlockState leaves = n < 0.07 ? Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState()
                    : n < 0.25 ? Blocks.AZALEA_LEAVES.defaultBlockState() : Blocks.OAK_LEAVES.defaultBlockState();
            return leaves.setValue(LeavesBlock.PERSISTENT, true);
        }

        /** Ein Stück Mauer: unten Fundament und zwei Lagen Stein, darüber die Hecke. */
        private void wall(int x, int z) {
            this.b.set(x, -1, z, Blocks.STONE_BRICKS.defaultBlockState());
            for (int y = 0; y <= 1; y++) {
                this.b.set(x, y, z, this.stone(x, y, z));
            }
            for (int y = 2; y < this.layout.top(); y++) {
                this.b.set(x, y, z, this.hedge(x, y, z));
            }
        }

        /** Ein Pfosten: Stein bis oben, darauf eine Platte – auf manchen eine Laterne. */
        private void post(int x, int z, boolean lantern) {
            int top = this.layout.top();
            this.b.set(x, -1, z, Blocks.STONE_BRICKS.defaultBlockState());
            for (int y = 0; y < top; y++) {
                this.b.set(x, y, z, this.stone(x, y, z));
            }
            if (lantern) {
                this.b.set(x, top, z, Blocks.LANTERN.defaultBlockState());
            } else {
                this.b.set(x, top, z, VillageBuilder.slab(this.b.chance(x, top, z, 0.35f) ? Blocks.MOSSY_STONE_BRICK_SLAB : Blocks.STONE_BRICK_SLAB,
                        SlabType.BOTTOM));
            }
        }

        /** Ein Heckenbogen über einem Durchgang (nur im großen Labyrinth): die oberen zwei Lagen Hecke bleiben stehen. */
        private void arch(int x, int z) {
            for (int y = this.layout.top() - 2; y < this.layout.top(); y++) {
                this.b.set(x, y, z, this.hedge(x, y, z));
            }
        }

        /** Bekommt der offene Durchgang zwischen den Zellen (i0, j0) und (i1, j1) einen Heckenbogen? */
        private boolean arched(int i0, int j0, int i1, int j1, int salt) {
            Layout l = this.layout;
            if (!l.grand() || l.arena(i0, j0) || l.arena(i1, j1) || this.maze.plaza(i0, j0) && this.maze.plaza(i1, j1)) {
                return false;
            }
            // nicht vor der Tür der Arena: dort soll man den Kampfplatz schon von Weitem sehen
            if (i0 == l.gate() && i1 == l.gate() && Math.max(j0, j1) == l.arenaLo() - 1) {
                return false;
            }
            return this.b.noise(i0 * 17 + i1 * 5 + 3, 81 + salt, j0 * 11 + j1 * 7 + 5) < 0.2f;
        }

        private void walls() {
            Layout l = this.layout;
            int n = l.cells();
            for (int i = 0; i <= n; i++) {
                for (int j = 0; j <= n; j++) {
                    int x = l.line(i);
                    int z = l.line(j);
                    // keine Pfosten mitten in der Arena und mitten auf den Plätzen
                    boolean inner = i > l.arenaLo() && i <= l.arenaHi() && j > l.arenaLo() && j <= l.arenaHi();
                    if (!inner && !this.maze.plazaCenter(i, j)) {
                        boolean lantern = i > 0 && i < n && j > 0 && j < n && this.b.noise(i * 13, 77, j * 7) < l.lanterns();
                        this.post(x, z, lantern);
                    }
                    // die Wand nach Süden (zwischen den Pfosten bei z und z + 4) an der Linie x
                    if (j < n) {
                        if (this.maze.wallX(i, j)) {
                            for (int k = 1; k < PITCH; k++) {
                                this.wall(x, z + k);
                            }
                        } else if (this.arched(i - 1, j, i, j, 0)) {
                            for (int k = 1; k < PITCH; k++) {
                                this.arch(x, z + k);
                            }
                        }
                    }
                    // die Wand nach Osten an der Linie z
                    if (i < n) {
                        if (this.maze.wallZ(i, j)) {
                            for (int k = 1; k < PITCH; k++) {
                                this.wall(x + k, z);
                            }
                        } else if (j > 0 && j < n && this.arched(i, j - 1, i, j, 1)) {
                            for (int k = 1; k < PITCH; k++) {
                                this.arch(x + k, z);
                            }
                        }
                    }
                }
            }
            // Wände, die nirgends anstoßen, sehen nicht nach Mauer aus: ein paar Heckenblöcke fehlen (Lücken oben)
            int half = l.half();
            int top = l.top() - 1;
            for (int x = -half + 1; x < half; x++) {
                for (int z = -half + 1; z < half; z++) {
                    if (this.b.get(x, top, z).getBlock() instanceof LeavesBlock && this.b.chance(x, top, z, 0.04f)) {
                        this.b.set(x, top, z, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }

        /** Das Tor im Süden: zwei hohe Pfosten, darüber ein Sturz und ein gehörnter Schädel, Laternen auf den Pfosten. */
        private void gate() {
            int z = this.layout.half();
            int top = this.layout.top();
            for (int x : new int[] {-2, 2}) {
                for (int y = 0; y <= top; y++) {
                    this.b.set(x, y, z, y == top ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : this.stone(x, y, z));
                }
                this.b.set(x, top + 1, z, Blocks.LANTERN.defaultBlockState());
            }
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, top, z, VillageBuilder.slab(Blocks.STONE_BRICK_SLAB, SlabType.TOP));
            }
            this.b.set(0, top + 1, z, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 0));
            this.b.set(-1, top + 1, z, Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.WEST));
            this.b.set(1, top + 1, z, Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.EAST));
            // vor dem Tor ein Stück Pflaster
            int paving = this.layout.grand() ? 4 : 3;
            for (int x = -2; x <= 2; x++) {
                for (int dz = 1; dz <= paving; dz++) {
                    this.b.set(x, -1, z + dz, this.b.chance(x, -1, z + dz, 0.35f) ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                            : Blocks.COBBLESTONE.defaultBlockState());
                }
            }
            // im großen Labyrinth halten zwei steinerne Löwen Wache vor dem Tor
            if (this.layout.grand()) {
                for (int x : new int[] {-4, 4}) {
                    this.b.set(x, -1, z + 2, Blocks.STONE_BRICKS.defaultBlockState());
                    this.statue(x, z + 2, Gardens.LION_STATUE.get(), Direction.SOUTH);
                }
            }
        }

        /** Eine Statue auf ihrem Sockel (der Sockel bei y = 0, die Statue zwei Blöcke darüber), die Vorderseite nach {@code facing}. */
        private void statue(int x, int z, Block statue, Direction facing) {
            this.b.set(x, 0, z, Gardens.STATUE_PEDESTAL.get().defaultBlockState());
            BlockState lower = statue.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing)
                    .setValue(TallDecorBlock.HALF, DoubleBlockHalf.LOWER);
            this.b.set(x, 1, z, lower);
            this.b.set(x, 2, z, lower.setValue(TallDecorBlock.HALF, DoubleBlockHalf.UPPER));
        }

        /** Die Arena: festgetretener Boden, zerbrochene Säulen, das Strohlager zwischen Knochen, der Hort dahinter. */
        private void arena() {
            Layout l = this.layout;
            int a = l.arena();
            for (int x = -a; x <= a; x++) {
                for (int z = -a; z <= a; z++) {
                    float n = this.b.noise(x, -1, z);
                    boolean rim = Math.abs(x) == a || Math.abs(z) == a;
                    BlockState ground = rim ? (n < 0.5f ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState())
                            : n < 0.4f ? Blocks.COARSE_DIRT.defaultBlockState() : n < 0.75f ? Blocks.GRAVEL.defaultBlockState()
                            : Blocks.SAND.defaultBlockState();
                    this.b.set(x, -1, z, ground);
                    for (int y = 0; y <= l.top(); y++) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
            }
            for (int[] p : l.pillars()) {
                for (int y = 0; y < p[2]; y++) {
                    this.b.set(p[0], y, p[1], y == p[2] - 1 && p[2] < 3 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                            : this.stone(p[0], y, p[1]));
                }
                // ein Stück der Säule liegt daneben
                int fx = p[0] + (p[0] > 0 ? 1 : -1);
                this.b.set(fx, 0, p[1], VillageBuilder.slab(Blocks.STONE_BRICK_SLAB, SlabType.BOTTOM));
                // im großen Labyrinth brennt auf den heilen Säulen eine Laterne
                if (l.grand() && p[2] >= 4) {
                    this.b.set(p[0], p[2], p[1], Blocks.LANTERN.defaultBlockState());
                }
            }
            // das Strohlager: Heu im Boden, am Rand ein paar Ballen, ringsum Knochen und Schädel
            int bz = l.bed().getZ();
            for (int x = -2; x <= 2; x++) {
                for (int z = bz - 1; z <= bz + 1; z++) {
                    this.b.set(x, -1, z, Blocks.HAY_BLOCK.defaultBlockState());
                }
            }
            for (int[] h : new int[][] {{-2, bz + 1}, {2, bz + 1}, {-1, bz + 1}, {1, bz + 1}, {-3, bz}, {3, bz}}) {
                this.b.set(h[0], 0, h[1], Blocks.HAY_BLOCK.defaultBlockState());
            }
            int[][] bones = l.grand() ? new int[][] {{-7, 7}, {8, -3}, {-3, -8}, {3, 1}, {-8, -5}, {5, 8}}
                    : new int[][] {{-4, 4}, {4, -1}, {-1, -4}, {2, 0}};
            for (int[] bone : bones) {
                this.b.set(bone[0], 0, bone[1], Blocks.BONE_BLOCK.defaultBlockState());
            }
            int[][] skulls = l.grand() ? new int[][] {{-7, 3, 3}, {8, 7, 11}, {2, -4, 6}, {-4, -8, 14}, {6, -1, 9}}
                    : new int[][] {{-4, 1, 3}, {4, 4, 11}, {1, -2, 6}, {-2, -4, 14}};
            for (int[] s : skulls) {
                this.b.set(s[0], 0, s[1], Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, s[2]));
            }
            if (l.grand()) {
                // Spinnweben in den Ecken der Arena, wo lange keiner war
                for (int[] c : new int[][] {{-a, -a}, {a, -a}, {-a, a}, {a, a}}) {
                    this.b.set(c[0], l.top() - 2, c[1], Blocks.COBWEB.defaultBlockState());
                }
            }
            BlockPos hoard = l.hoard();
            Kit.chest(this.b, hoard.getX(), hoard.getY(), hoard.getZ(), Direction.NORTH, ModLootTables.SITE_LABYRINTH);
        }

        /**
         * Die Plätze des großen Labyrinths: Rasen mit Blumen, ein Ring aus Steinziegeln um den Sockel, in den Ecken blühende Azaleen,
         * in der Mitte eine Statue – jeder Platz eine andere, und alle blicken zur Arena.
         */
        private void plazas() {
            Block[] statues = {Gardens.KNIGHT_STATUE.get(), Gardens.KING_STATUE.get(), Gardens.DRAGON_STATUE.get(), Gardens.LION_STATUE.get()};
            BlockState[] flowers = {Blocks.POPPY.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState(),
                    Blocks.ALLIUM.defaultBlockState(), Blocks.AZURE_BLUET.defaultBlockState()};
            int k = 0;
            for (int[] p : this.maze.plazas) {
                int cx = this.layout.line(p[0] + 1);
                int cz = this.layout.line(p[1] + 1);
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        int x = cx + dx;
                        int z = cz + dz;
                        int ring = Math.max(Math.abs(dx), Math.abs(dz));
                        BlockState ground = ring <= 1 ? (this.b.chance(x, -1, z, 0.3f) ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                                : Blocks.STONE_BRICKS.defaultBlockState()) : Blocks.GRASS_BLOCK.defaultBlockState();
                        this.b.set(x, -1, z, ground);
                        for (int y = 0; y < this.layout.top(); y++) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                        if (ring == 3 && Math.abs(dx) == 3 && Math.abs(dz) == 3) {
                            this.b.set(x, 0, z, Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                        } else if (ring == 2 && this.b.chance(x, 0, z, 0.45f)) {
                            this.b.set(x, 0, z, flowers[Math.floorMod(x * 7 + z * 3, flowers.length)]);
                        }
                    }
                }
                Direction toward = Math.abs(cx) >= Math.abs(cz) ? (cx > 0 ? Direction.WEST : Direction.EAST)
                        : (cz > 0 ? Direction.NORTH : Direction.SOUTH);
                this.statue(cx, cz, statues[k++ % statues.length], toward);
            }
        }

        /** Die Sackgassen: was die Verirrten zurückließen – Gebeine, Spinnweben, selten eine Truhe. */
        private void deadEnds() {
            Layout l = this.layout;
            int chests = 0;
            for (int i = 0; i < l.cells(); i++) {
                for (int j = 0; j < l.cells(); j++) {
                    if (!this.maze.deadEnd(i, j)) {
                        continue;
                    }
                    int cx = l.center(i);
                    int cz = l.center(j);
                    Direction out = this.maze.exit(i, j);
                    // die Rückwand der Sackgasse (gegenüber dem Ausgang)
                    int bx = cx - out.getStepX();
                    int bz = cz - out.getStepZ();
                    float r = this.b.noise(i * 31, 79, j * 17);
                    if (r < 0.2f && chests < l.lostChests()) {
                        chests++;
                        Kit.chest(this.b, bx, 0, bz, out, ModLootTables.SITE_LABYRINTH_LOST);
                        this.b.set(bx + out.getClockWise().getStepX(), 0, bz + out.getClockWise().getStepZ(),
                                Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, (i * 5 + j * 3) % 16));
                    } else if (r < 0.55f) {
                        this.b.set(bx, 0, bz, Blocks.BONE_BLOCK.defaultBlockState());
                        this.b.set(cx, 0, cz, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, (i * 7 + j) % 16));
                    }
                    if (r < 0.75f) {
                        // Spinnweben oben in den Ecken der Sackgasse
                        Direction side = out.getClockWise();
                        for (int s : new int[] {-1, 1}) {
                            int wx = bx + side.getStepX() * s;
                            int wz = bz + side.getStepZ() * s;
                            if (this.b.chance(wx, 2, wz, 0.6f) && this.b.get(wx, 2, wz).isAir()) {
                                this.b.set(wx, 2, wz, Blocks.COBWEB.defaultBlockState());
                            }
                        }
                    }
                }
            }
        }
    }
}
