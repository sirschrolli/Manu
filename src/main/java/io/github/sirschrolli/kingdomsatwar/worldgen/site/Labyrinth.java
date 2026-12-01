package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Labyrinth (seit 3.1.1): ein Irrgarten aus Stein und Hecke auf freiem Land, 45 Blöcke im Geviert. Die Mauern sind zwei Lagen
 * verwitterter Steinziegel hoch, darüber zwei Lagen dichter Hecke – zu hoch, um darüber zu sehen; an jeder Ecke ein Pfosten mit einer
 * Platte, auf manchen eine Laterne. Die Gänge sind drei Blöcke breit, ihr Boden altes Pflaster, Kies und Gras. In den Sackgassen
 * liegt, was die Verirrten zurückließen: Gebeine, Spinnweben, selten eine Truhe. Durch ein Tor im Süden – zwei hohe Pfosten, darüber
 * ein gehörnter Schädel – geht es hinein; der Weg führt einmal ganz herum bis zur Tür der Arena im Norden.
 *
 * <p>Die Arena in der Mitte: ein Kampfplatz aus festgetretener Erde, Kies und Sand mit vier zerbrochenen Säulen, im Süden ein
 * Strohlager zwischen Knochen – darauf schläft Asterion, der Minotaurus –, hinter ihm sein Hort.
 *
 * <p>Eigene Koordinaten: Mitte bei (0, 0, 0); y = 0 ist der erste freie Block über dem Boden. Zelle (i, j) reicht innen von
 * x = −22 + 4i + 1 bis + 3 (ebenso z mit j); i wächst nach Osten, j nach Süden.
 */
final class Labyrinth {
    /** Zellen je Seite und ihr Abstand (ein Gang ist drei Blöcke breit, die Mauer einen). */
    static final int CELLS = 11;
    static final int PITCH = 4;
    /** Halbe Breite: die äußeren Mauern stehen bei ±22. */
    static final int HALF = CELLS * PITCH / 2;
    /** Die Arena: die mittleren drei mal drei Zellen (innen −5..5). */
    static final int ARENA_LO = 4;
    static final int ARENA_HI = 6;
    static final int ARENA = 5;
    /** Die Spalte des Eingangs (Süden) und der Tür der Arena (Norden). */
    static final int GATE = 5;
    /** So viele Wände werden zusätzlich geöffnet (dann gibt es mehr als einen Weg). */
    static final int LOOPS = 7;
    /** Höchstens so viele Truhen in den Sackgassen. */
    static final int LOST_CHESTS = 3;
    /** Asterion schläft auf seinem Lager im Süden der Arena, der Hort steht dahinter an der Mauer. */
    static final BlockPos BED = new BlockPos(0, 0, 3);
    static final BlockPos HOARD = new BlockPos(0, 0, 5);
    /** Die zerbrochenen Säulen der Arena (x, z, Höhe). */
    static final int[][] PILLARS = {{-3, -3, 3}, {3, -3, 2}, {-3, 2, 2}, {3, 2, 3}};
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private Labyrinth() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, HALF, 7);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.LABYRINTH, 0, origin, rotation, seed, new int[0], box(origin, rotation));
    }

    static BoundingBox box(BlockPos origin, Rotation rotation) {
        int r = HALF + 16;
        return SitePiece.box(origin, rotation, -r, -25, -r, r, 14, r);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Builder(b, new Maze(piece.seed())).build();
    }

    /** Wo eine Mauerlinie steht (−22, −18 … 22). */
    static int line(int i) {
        return -HALF + i * PITCH;
    }

    /** Die Mitte einer Zelle. */
    static int center(int i) {
        return line(i) + 2;
    }

    static boolean arena(int i, int j) {
        return i >= ARENA_LO && i <= ARENA_HI && j >= ARENA_LO && j <= ARENA_HI;
    }

    // =====================================================================================
    // Der Irrgarten
    // =====================================================================================

    /** Welche Wände offen sind – aus dem Samen, in jedem Chunk gleich. */
    static final class Maze {
        /** east[i][j]: die Wand östlich der Zelle (i, j) ist offen; south[i][j]: die Wand südlich. */
        final boolean[][] east = new boolean[CELLS][CELLS];
        final boolean[][] south = new boolean[CELLS][CELLS];

        Maze(long seed) {
            Random random = new Random(seed ^ 0x4C414259L);
            boolean[][] seen = new boolean[CELLS][CELLS];
            for (int i = ARENA_LO; i <= ARENA_HI; i++) {
                for (int j = ARENA_LO; j <= ARENA_HI; j++) {
                    seen[i][j] = true;                           // die Arena gehört nicht zum Irrgarten
                }
            }
            // ein Weg durch alle Zellen (Tiefensuche mit Rückweg), vom Eingang aus
            Deque<int[]> stack = new ArrayDeque<>();
            stack.push(new int[] {GATE, CELLS - 1});
            seen[GATE][CELLS - 1] = true;
            while (!stack.isEmpty()) {
                int[] c = stack.peek();
                List<int[]> next = new ArrayList<>(4);
                for (int[] d : DIRS) {
                    int i = c[0] + d[0];
                    int j = c[1] + d[1];
                    if (i >= 0 && i < CELLS && j >= 0 && j < CELLS && !seen[i][j]) {
                        next.add(new int[] {i, j});
                    }
                }
                if (next.isEmpty()) {
                    stack.pop();
                    continue;
                }
                int[] n = next.get(random.nextInt(next.size()));
                this.open(c[0], c[1], n[0], n[1]);
                seen[n[0]][n[1]] = true;
                stack.push(n);
            }
            // ein paar Schleifen: dann führt mehr als ein Weg zum Ziel
            for (int k = 0, tries = 0; k < LOOPS && tries < 200; tries++) {
                int i = random.nextInt(CELLS);
                int j = random.nextInt(CELLS);
                int[] d = DIRS[random.nextInt(4)];
                int ni = i + d[0];
                int nj = j + d[1];
                if (ni < 0 || ni >= CELLS || nj < 0 || nj >= CELLS || arena(i, j) || arena(ni, nj) || this.isOpen(i, j, ni, nj)) {
                    continue;
                }
                this.open(i, j, ni, nj);
                k++;
            }
            // die Arena innen offen, ihre Tür im Norden
            for (int i = ARENA_LO; i <= ARENA_HI; i++) {
                for (int j = ARENA_LO; j <= ARENA_HI; j++) {
                    if (i < ARENA_HI) {
                        this.east[i][j] = true;
                    }
                    if (j < ARENA_HI) {
                        this.south[i][j] = true;
                    }
                }
            }
            this.open(GATE, ARENA_LO - 1, GATE, ARENA_LO);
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

        /** Die Ausgänge einer Zelle. */
        int exits(int i, int j) {
            int n = 0;
            if (i > 0 && this.east[i - 1][j]) {
                n++;
            }
            if (i < CELLS - 1 && this.east[i][j]) {
                n++;
            }
            if (j > 0 && this.south[i][j - 1]) {
                n++;
            }
            if (j < CELLS - 1 && this.south[i][j]) {
                n++;
            }
            return n;
        }

        /** Eine Sackgasse (nicht der Eingang, nicht in der Arena)? */
        boolean deadEnd(int i, int j) {
            return this.exits(i, j) == 1 && !arena(i, j) && !(i == GATE && j == CELLS - 1);
        }

        /** Wohin der einzige Ausgang einer Sackgasse führt. */
        Direction exit(int i, int j) {
            if (i > 0 && this.east[i - 1][j]) {
                return Direction.WEST;
            }
            if (i < CELLS - 1 && this.east[i][j]) {
                return Direction.EAST;
            }
            if (j > 0 && this.south[i][j - 1]) {
                return Direction.NORTH;
            }
            return Direction.SOUTH;
        }

        /** Ist die Wand westlich der Zelle (i, j) zu (bei i = CELLS: die östliche Außenmauer)? */
        boolean wallX(int i, int j) {
            return i == 0 || i == CELLS || !this.east[i - 1][j];
        }

        /** Ist die Wand nördlich der Zelle (i, j) zu (bei j = CELLS: die südliche Außenmauer, bis auf den Eingang)? */
        boolean wallZ(int i, int j) {
            if (j == CELLS) {
                return i != GATE;
            }
            return j == 0 || !this.south[i][j - 1];
        }
    }

    // =====================================================================================
    // Der Bau
    // =====================================================================================

    private static final class Builder {
        private final VillageBuilder b;
        private final Maze maze;

        Builder(VillageBuilder b, Maze maze) {
            this.b = b;
            this.maze = maze;
        }

        void build() {
            Kit.pad(this.b, HALF * 1.45, Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.DIRT.defaultBlockState(), 12);
            this.floor();
            this.walls();
            this.gate();
            this.arena();
            this.deadEnds();
            DeepLair.boss(this.b, ModEntities.MINOTAUR.get(), BED.getX(), BED.getY(), BED.getZ(), 0.0, Direction.NORTH);
        }

        /** Der Boden der Gänge: altes Pflaster, Kies, grobe Erde und Gras, in weichen Flecken. */
        private void floor() {
            for (int x = -HALF; x <= HALF; x++) {
                for (int z = -HALF; z <= HALF; z++) {
                    if (Math.abs(x) <= ARENA && Math.abs(z) <= ARENA) {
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

        /** Ein Stück Mauer: unten Fundament und zwei Lagen Stein, darüber zwei Lagen Hecke. */
        private void wall(int x, int z) {
            this.b.set(x, -1, z, Blocks.STONE_BRICKS.defaultBlockState());
            for (int y = 0; y <= 1; y++) {
                this.b.set(x, y, z, this.stone(x, y, z));
            }
            for (int y = 2; y <= 3; y++) {
                this.b.set(x, y, z, this.hedge(x, y, z));
            }
        }

        /** Ein Pfosten: Stein bis oben, darauf eine Platte – auf manchen eine Laterne. */
        private void post(int x, int z, boolean lantern) {
            this.b.set(x, -1, z, Blocks.STONE_BRICKS.defaultBlockState());
            for (int y = 0; y <= 3; y++) {
                this.b.set(x, y, z, this.stone(x, y, z));
            }
            if (lantern) {
                this.b.set(x, 4, z, Blocks.LANTERN.defaultBlockState());
            } else {
                this.b.set(x, 4, z, VillageBuilder.slab(this.b.chance(x, 4, z, 0.35f) ? Blocks.MOSSY_STONE_BRICK_SLAB : Blocks.STONE_BRICK_SLAB,
                        SlabType.BOTTOM));
            }
        }

        private void walls() {
            for (int i = 0; i <= CELLS; i++) {
                for (int j = 0; j <= CELLS; j++) {
                    int x = line(i);
                    int z = line(j);
                    // keine Pfosten mitten in der Arena
                    boolean inner = i > ARENA_LO && i <= ARENA_HI && j > ARENA_LO && j <= ARENA_HI;
                    if (!inner) {
                        boolean lantern = i > 0 && i < CELLS && j > 0 && j < CELLS && this.b.noise(i * 13, 77, j * 7) < 0.11f;
                        this.post(x, z, lantern);
                    }
                    // die Wand nach Süden (zwischen den Pfosten bei z und z + 4) an der Linie x
                    if (j < CELLS && this.maze.wallX(i, j)) {
                        for (int k = 1; k < PITCH; k++) {
                            this.wall(x, z + k);
                        }
                    }
                    // die Wand nach Osten an der Linie z
                    if (i < CELLS && this.maze.wallZ(i, j)) {
                        for (int k = 1; k < PITCH; k++) {
                            this.wall(x + k, z);
                        }
                    }
                }
            }
            // Wände, die nirgends anstoßen, sehen nicht nach Mauer aus: ein paar Heckenblöcke fehlen (Lücken oben)
            for (int x = -HALF + 1; x < HALF; x++) {
                for (int z = -HALF + 1; z < HALF; z++) {
                    if (this.b.get(x, 3, z).getBlock() instanceof LeavesBlock && this.b.chance(x, 3, z, 0.04f)) {
                        this.b.set(x, 3, z, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }

        /** Das Tor im Süden: zwei hohe Pfosten, darüber ein Sturz und ein gehörnter Schädel, Laternen auf den Pfosten. */
        private void gate() {
            int z = HALF;
            for (int x : new int[] {-2, 2}) {
                for (int y = 0; y <= 4; y++) {
                    this.b.set(x, y, z, y == 4 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : this.stone(x, y, z));
                }
                this.b.set(x, 5, z, Blocks.LANTERN.defaultBlockState());
            }
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, 4, z, VillageBuilder.slab(Blocks.STONE_BRICK_SLAB, SlabType.TOP));
            }
            this.b.set(0, 5, z, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 0));
            this.b.set(-1, 5, z, Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.WEST));
            this.b.set(1, 5, z, Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.EAST));
            // vor dem Tor ein Stück Pflaster
            for (int x = -2; x <= 2; x++) {
                for (int dz = 1; dz <= 3; dz++) {
                    this.b.set(x, -1, z + dz, this.b.chance(x, -1, z + dz, 0.35f) ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                            : Blocks.COBBLESTONE.defaultBlockState());
                }
            }
        }

        /** Die Arena: festgetretener Boden, vier zerbrochene Säulen, das Strohlager zwischen Knochen, der Hort dahinter. */
        private void arena() {
            for (int x = -ARENA; x <= ARENA; x++) {
                for (int z = -ARENA; z <= ARENA; z++) {
                    float n = this.b.noise(x, -1, z);
                    boolean rim = Math.abs(x) == ARENA || Math.abs(z) == ARENA;
                    BlockState ground = rim ? (n < 0.5f ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState())
                            : n < 0.4f ? Blocks.COARSE_DIRT.defaultBlockState() : n < 0.75f ? Blocks.GRAVEL.defaultBlockState()
                            : Blocks.SAND.defaultBlockState();
                    this.b.set(x, -1, z, ground);
                    for (int y = 0; y <= 4; y++) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
            }
            for (int[] p : PILLARS) {
                for (int y = 0; y < p[2]; y++) {
                    this.b.set(p[0], y, p[1], y == p[2] - 1 && p[2] < 3 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                            : this.stone(p[0], y, p[1]));
                }
                // ein Stück der Säule liegt daneben
                int fx = p[0] + (p[0] > 0 ? 1 : -1);
                this.b.set(fx, 0, p[1], VillageBuilder.slab(Blocks.STONE_BRICK_SLAB, SlabType.BOTTOM));
            }
            // das Strohlager: Heu im Boden, am Rand ein paar Ballen, ringsum Knochen und Schädel
            for (int x = -2; x <= 2; x++) {
                for (int z = 2; z <= 4; z++) {
                    this.b.set(x, -1, z, Blocks.HAY_BLOCK.defaultBlockState());
                }
            }
            for (int[] h : new int[][] {{-2, 4}, {2, 4}, {-1, 4}, {1, 4}, {-3, 3}, {3, 3}}) {
                this.b.set(h[0], 0, h[1], Blocks.HAY_BLOCK.defaultBlockState());
            }
            for (int[] bone : new int[][] {{-4, 4}, {4, -1}, {-1, -4}, {2, 0}}) {
                this.b.set(bone[0], 0, bone[1], Blocks.BONE_BLOCK.defaultBlockState());
            }
            for (int[] s : new int[][] {{-4, 1, 3}, {4, 4, 11}, {1, -2, 6}, {-2, -4, 14}}) {
                this.b.set(s[0], 0, s[1], Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, s[2]));
            }
            Kit.chest(this.b, HOARD.getX(), HOARD.getY(), HOARD.getZ(), Direction.NORTH, ModLootTables.SITE_LABYRINTH);
        }

        /** Die Sackgassen: was die Verirrten zurückließen – Gebeine, Spinnweben, selten eine Truhe. */
        private void deadEnds() {
            int chests = 0;
            for (int i = 0; i < CELLS; i++) {
                for (int j = 0; j < CELLS; j++) {
                    if (!this.maze.deadEnd(i, j)) {
                        continue;
                    }
                    int cx = center(i);
                    int cz = center(j);
                    Direction out = this.maze.exit(i, j);
                    // die Rückwand der Sackgasse (gegenüber dem Ausgang)
                    int bx = cx - out.getStepX();
                    int bz = cz - out.getStepZ();
                    float r = this.b.noise(i * 31, 79, j * 17);
                    if (r < 0.2f && chests < LOST_CHESTS) {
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
