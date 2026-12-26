package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * Der Tiefe Kerker (seit 3.1.2): Unter einem verfallenen Hungerturm führt eine Wendeltreppe hinab in einen Kerker über vier
 * Ebenen – jede tiefer, dunkler und gefährlicher als die vorige. Zuoberst die <b>Wachstube</b> mit der Mannschaftsstube, der
 * Vorratskammer und zwei Zellengängen; darunter <b>das Verlies</b>, feucht und bemoost, mit seiner Zisterne und den ersten Fallen;
 * dann <b>die Folterkammer</b> mit Streckbank und Kohlebecken, einer Gebeinkammer und der Kammer der Spinnen; zuunterst <b>das
 * tiefste Verlies</b>: eine Halle aus Schwarzstein, durch die Lavarinnen laufen, ringsum die Zellen der Verdammten – und vor der
 * Schatzkammer wachen zwei Höhlentrolle. Jede Ebene hat ihre Spawner und ihre Truhe, und die Beute wird mit der Tiefe besser.
 *
 * <p>Eigene Koordinaten: die Mitte des Turms bei (0, 0, 0), y = 0 ist der erste freie Block im Turm. Die Ebenen liegen in einem
 * Raster aus 7 × 7 Feldern (drei Blöcke Raum, eine Mauer): Feld (i, j) reicht innen von x = −13 + 4i bis −11 + 4i (ebenso z mit
 * j), seine Mauern stehen bei {@link #line}; das mittlere Feld (3, 3) liegt unter dem Turm. Der erste freie Block der Ebene n ist
 * {@link #FLOOR}[n]. Die Treppen zwischen den Ebenen sind Wendeltreppen in einem Feld (um einen Pfeiler in seiner Mitte).
 */
final class DeepDungeon {
    static final int TILES = 7;
    static final int PITCH = 4;
    /** Die Außenmauern der Ebenen stehen bei x, z = ±EDGE. */
    static final int EDGE = 14;
    /** Der erste freie Block jeder Ebene. */
    static final int[] FLOOR = {-14, -23, -32, -41};
    /** Höher ist kein Raum (für die Hülle aus Fels und die Erkennung, auf welcher Ebene jemand steht). */
    static final int HEADROOM = 6;
    /** Die Treppen hinab: von Ebene n zu n + 1 im Feld SHAFTS[n] (der Turm steht über dem Feld (3, 3)). */
    static final int[][] SHAFTS = {{0, 0}, {6, 6}, {0, 0}};
    /** Wo auf der Runde die oberste (und unterste) Stufe liegt – zur Tür der Kammer hin (siehe {@link #SPIRAL}). */
    static final int[] SHAFT_START = {2, 6, 2};
    static final int TOWER_START = 6;
    /** Die Runde einer Wendeltreppe um den Pfeiler (Versatz zur Mitte des Felds). */
    static final int[][] SPIRAL = {{1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}};
    /** Die Schatzkammer (unterste Ebene) und wo die beiden Trolle stehen. */
    static final int[] VAULT = {5, 5, 6, 6};
    static final int[][] TROLLS = {{8, 3}, {5, 1}};
    /** Der Stolperdraht im Zellengang des Verlieses (Mitte des Drahts, x und z). */
    static final int[] VERLIES_TRAP = {line(5), center(1)};

    private DeepDungeon() {}

    /** Die Mauer westlich (bzw. nördlich) des Felds i. */
    static int line(int i) {
        return -EDGE + PITCH * i;
    }

    /** Die Mitte des Felds i. */
    static int center(int i) {
        return line(i) + 2;
    }

    /** Auf welcher Ebene steht man in dieser Höhe (eigene Koordinaten)? −1: auf keiner (im Turm, auf einer Treppe dazwischen). */
    static int level(int y) {
        for (int n = 0; n < FLOOR.length; n++) {
            if (y >= FLOOR[n] && y < FLOOR[n] + HEADROOM) {
                return n;
            }
        }
        return -1;
    }

    // =====================================================================================
    // Planung
    // =====================================================================================

    /**
     * Der Turm steht auf einem kleinen ebenen Platz; die vier Ebenen darunter müssen ganz im Fels liegen (das Gelände darf im
     * Umkreis nicht tief abfallen) und dürfen weder das Reich des Sculk noch den Grund der Welt berühren.
     */
    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 5, 3);
        if (origin == null || origin.getY() + FLOOR[3] - 6 < terrain.minY()) {
            return Optional.empty();
        }
        int[] span = terrain.span(origin.getX(), origin.getZ(), EDGE + 2, 6);
        if (span[0] < origin.getY() + FLOOR[0] + HEADROOM + 3) {
            return Optional.empty();
        }
        if (DeepLair.sculk(terrain, origin.getX(), origin.getY() + FLOOR[3], origin.getZ(), EDGE)) {
            return Optional.empty();
        }
        return Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.DEEP_DUNGEON, 0, origin, rotation, seed, new int[0], box(origin, rotation));
    }

    static BoundingBox box(BlockPos origin, Rotation rotation) {
        int r = EDGE + 3;
        // (seit 1.0 Beta 17 höher: der Hungerturm ragt an seiner heilen Ecke fast zwanzig Blöcke auf)
        return SitePiece.box(origin, rotation, -r, FLOOR[3] - 4, -r, r, 24, r);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Builder(b).build();
    }

    // =====================================================================================
    // Die Ebenen
    // =====================================================================================

    /** Ein Raum aus den Feldern (i0, j0) bis (i1, j1), innen {@code height} hoch. */
    private record Room(String kind, int i0, int j0, int i1, int j1, int height) {
        int x0() {
            return line(this.i0) + 1;
        }

        int x1() {
            return line(this.i1) + 3;
        }

        int z0() {
            return line(this.j0) + 1;
        }

        int z1() {
            return line(this.j1) + 3;
        }

        boolean has(int i, int j) {
            return i >= this.i0 && i <= this.i1 && j >= this.j0 && j <= this.j1;
        }
    }

    /** Wie zwei Felder verbunden sind: ganz offen, durch eine Tür, durch die Gitter einer Zelle (mit einer Gittertür in der Mitte). */
    private enum Way { OPEN, DOOR, BARS }

    private record Link(int i, int j, Direction dir, Way way) {}

    private static final class Plan {
        final List<Room> rooms = new ArrayList<>();
        final List<Link> links = new ArrayList<>();

        Plan room(String kind, int i0, int j0, int i1, int j1, int height) {
            this.rooms.add(new Room(kind, i0, j0, i1, j1, height));
            return this;
        }

        Plan link(int i, int j, Direction dir, Way way) {
            this.links.add(new Link(i, j, dir, way));
            return this;
        }

        /** Eine Zelle (ein Feld, drei hoch), ihre Gitter zur Seite {@code bars}. */
        Plan cell(int i, int j, Direction bars) {
            return this.room("zelle", i, j, i, j, 3).link(i, j, bars, Way.BARS);
        }

        Room at(int i, int j) {
            for (Room r : this.rooms) {
                if (r.has(i, j)) {
                    return r;
                }
            }
            return null;
        }
    }

    /** Die erste Ebene: die Wachstube (der Turm steht über ihrer Mitte), Mannschaftsstube, Vorratskammer, zwei Zellengänge. */
    static final Plan WACHSTUBE = new Plan()
            .room("wachstube", 2, 2, 4, 4, 5)
            .room("gang", 3, 0, 3, 1, 3).link(3, 2, Direction.NORTH, Way.OPEN)
            .room("gang", 2, 0, 2, 0, 3).link(3, 0, Direction.WEST, Way.OPEN)
            .room("treppe", 0, 0, 1, 1, 5).link(2, 0, Direction.WEST, Way.OPEN)
            .cell(2, 1, Direction.EAST).cell(4, 0, Direction.WEST).cell(4, 1, Direction.WEST)
            .room("gang", 0, 3, 1, 3, 3).link(2, 3, Direction.WEST, Way.OPEN)
            .cell(0, 2, Direction.SOUTH).cell(1, 2, Direction.SOUTH).cell(0, 4, Direction.NORTH).cell(1, 4, Direction.NORTH)
            .room("mannschaft", 5, 2, 6, 4, 4).link(4, 3, Direction.EAST, Way.DOOR)
            .room("vorrat", 2, 5, 4, 6, 4).link(3, 4, Direction.SOUTH, Way.DOOR);

    /** Die zweite Ebene: das Verlies – ein langer Zellengang, die Zisterne, ein zweiter Gang zur Treppe. */
    static final Plan VERLIES = new Plan()
            .room("treppe", 0, 0, 1, 1, 5)
            .room("gang", 2, 1, 5, 1, 3).link(1, 1, Direction.EAST, Way.OPEN)
            .cell(2, 0, Direction.SOUTH).cell(3, 0, Direction.SOUTH).cell(4, 0, Direction.SOUTH).cell(5, 0, Direction.SOUTH)
            .cell(2, 2, Direction.NORTH).cell(4, 2, Direction.NORTH).cell(5, 2, Direction.NORTH)
            .room("gang", 3, 2, 3, 2, 3).link(3, 1, Direction.SOUTH, Way.OPEN).link(3, 2, Direction.SOUTH, Way.OPEN)
            .room("zisterne", 1, 3, 4, 5, 5)
            .cell(0, 3, Direction.EAST).cell(0, 4, Direction.EAST)
            .room("gang", 6, 1, 6, 4, 3).link(5, 1, Direction.EAST, Way.OPEN)
            .cell(5, 3, Direction.EAST).cell(5, 4, Direction.EAST)
            .room("treppe", 5, 5, 6, 6, 5).link(6, 4, Direction.SOUTH, Way.OPEN).link(4, 5, Direction.EAST, Way.DOOR);

    /** Die dritte Ebene: die Folterkammer, die Gebeinkammer, die Kammer der Spinnen. */
    static final Plan FOLTER = new Plan()
            .room("treppe", 5, 5, 6, 6, 5)
            .room("gang", 3, 6, 4, 6, 3).link(5, 6, Direction.WEST, Way.OPEN)
            .room("gang", 3, 5, 3, 5, 3).link(3, 6, Direction.NORTH, Way.OPEN).link(3, 5, Direction.NORTH, Way.OPEN)
            .cell(2, 5, Direction.EAST).cell(4, 5, Direction.WEST)
            .room("folter", 2, 2, 4, 4, 5)
            .room("gebeine", 2, 0, 4, 1, 4).link(3, 2, Direction.NORTH, Way.DOOR)
            .room("spinnen", 5, 2, 6, 3, 4).link(4, 3, Direction.EAST, Way.DOOR)
            .room("gang", 0, 3, 1, 3, 3).link(2, 3, Direction.WEST, Way.OPEN)
            .cell(0, 4, Direction.NORTH).cell(1, 4, Direction.NORTH)
            .room("gang", 0, 2, 0, 2, 3).link(0, 3, Direction.NORTH, Way.OPEN).link(0, 2, Direction.NORTH, Way.OPEN)
            .cell(1, 2, Direction.WEST)
            .room("treppe", 0, 0, 1, 1, 5);

    /** Die vierte Ebene: das tiefste Verlies – die Halle der Ketten mit den Zellen der Verdammten, die Schatzkammer. */
    static final Plan TIEFE = new Plan()
            .room("treppe", 0, 0, 1, 1, 5)
            .room("halle", 1, 2, 5, 4, 6).link(1, 1, Direction.SOUTH, Way.OPEN)
            .cell(2, 1, Direction.SOUTH).cell(3, 1, Direction.SOUTH).cell(4, 1, Direction.SOUTH).cell(5, 1, Direction.SOUTH)
            .cell(0, 3, Direction.EAST).cell(6, 2, Direction.WEST).cell(6, 3, Direction.WEST)
            .cell(1, 5, Direction.NORTH).cell(2, 5, Direction.NORTH).cell(3, 5, Direction.NORTH)
            .room("schatz", VAULT[0], VAULT[1], VAULT[2], VAULT[3], 5).link(5, 4, Direction.SOUTH, Way.BARS);

    static final Plan[] PLANS = {WACHSTUBE, VERLIES, FOLTER, TIEFE};

    // =====================================================================================
    // Der Bau
    // =====================================================================================

    private static final class Builder {
        private final VillageBuilder b;
        /** Das Mauerwerk des Turms über der Erde: unten bemoost, oben ausgewaschen, dazwischen Flecken aus Bruchstein (seit 1.0 Beta 17). */
        private final Zier.Stoff masonry = Zier.altstein(81, 9);

        Builder(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            // erst die Hülle aus Fels für alle Ebenen (Höhlen und Wasser bleiben draußen), dann die Räume, die Treppen, der Turm
            for (int n = 0; n < PLANS.length; n++) {
                this.seal(n);
            }
            for (int n = 0; n < PLANS.length; n++) {
                this.carve(n);
            }
            for (int n = 0; n < SHAFTS.length; n++) {
                this.shaft(SHAFTS[n][0], SHAFTS[n][1], FLOOR[n + 1], FLOOR[n], SHAFT_START[n],
                        PLANS[n + 1].at(SHAFTS[n][0], SHAFTS[n][1]).height(), n + 1);
            }
            this.shaft(3, 3, FLOOR[0], 0, TOWER_START, WACHSTUBE.at(3, 3).height(), 0);
            for (int n = 0; n < PLANS.length; n++) {
                this.furnish(n);
            }
            for (int n = 0; n < SHAFTS.length; n++) {
                this.railing(n, SHAFTS[n][0], SHAFTS[n][1], SHAFT_START[n]);
            }
            this.tower();
        }

        // =================================================================================
        // Stoffe
        // =================================================================================

        /** Fels in dieser Höhe (Tiefenschiefer unter null). */
        BlockState rock(int x, int y, int z) {
            return this.b.world(x, y, z).getY() < 0 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState();
        }

        BlockState wall(int n, int x, int y, int z) {
            return switch (n) {
                case 0 -> Kit.weathered(this.b, x, y, z, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(),
                        0.12f, Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 0.12f);
                case 1 -> Kit.weathered(this.b, x, y, z, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(),
                        0.42f, Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 0.16f);
                case 2 -> Kit.weathered(this.b, x, y, z, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), Blocks.DEEPSLATE_TILES.defaultBlockState(),
                        0.18f, Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState(), 0.16f);
                default -> Kit.weathered(this.b, x, y, z, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(),
                        Blocks.BLACKSTONE.defaultBlockState(), 0.12f, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 0.22f);
            };
        }

        BlockState floor(int n, int x, int z) {
            float f = this.b.noise(x, -77 - n, z);
            return switch (n) {
                case 0 -> f < 0.55f ? Blocks.COBBLESTONE.defaultBlockState() : f < 0.85f ? Blocks.STONE_BRICKS.defaultBlockState()
                        : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
                case 1 -> f < 0.45f ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : f < 0.8f ? Blocks.COBBLESTONE.defaultBlockState()
                        : Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
                case 2 -> f < 0.5f ? Blocks.DEEPSLATE_TILES.defaultBlockState() : f < 0.8f ? Blocks.COBBLED_DEEPSLATE.defaultBlockState()
                        : Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState();
                default -> f < 0.4f ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : f < 0.7f ? Blocks.BLACKSTONE.defaultBlockState()
                        : f < 0.88f ? Blocks.POLISHED_BASALT.defaultBlockState() : Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
            };
        }

        BlockState ceiling(int n, int x, int y, int z) {
            return switch (n) {
                case 0 -> Blocks.STONE_BRICKS.defaultBlockState();
                case 1 -> this.b.noise(x, y + 40, z) < 0.5f ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState();
                case 2 -> Blocks.DEEPSLATE_TILES.defaultBlockState();
                default -> Blocks.POLISHED_BLACKSTONE.defaultBlockState();
            };
        }

        Block railingBlock(int n) {
            return switch (n) {
                case 0 -> Blocks.STONE_BRICK_WALL;
                case 1 -> Blocks.MOSSY_STONE_BRICK_WALL;
                case 2 -> Blocks.DEEPSLATE_BRICK_WALL;
                default -> Blocks.POLISHED_BLACKSTONE_BRICK_WALL;
            };
        }

        // =================================================================================
        // Hülle, Räume, Mauern, Durchgänge
        // =================================================================================

        /** Was dort an Luft, Wasser, Lava oder losem Zeug ist (eine Höhle, ein See), wird Fels. */
        void seal(int n) {
            int f = FLOOR[n];
            for (int x = -EDGE - 1; x <= EDGE + 1; x++) {
                for (int z = -EDGE - 1; z <= EDGE + 1; z++) {
                    for (int y = f - 2; y <= f + HEADROOM + 2; y++) {
                        BlockState old = this.b.get(x, y, z);
                        if (old.isAir() || !old.getFluidState().isEmpty() || old.canBeReplaced() || old.is(BlockTags.SAND) || old.is(Blocks.GRAVEL)) {
                            this.b.set(x, y, z, this.rock(x, y, z));
                        }
                    }
                }
            }
        }

        /** Die Räume der Ebene, die Mauern um sie herum und die Durchgänge zwischen ihnen. */
        void carve(int n) {
            Plan plan = PLANS[n];
            int f = FLOOR[n];
            int size = 2 * EDGE + 1;
            int[][] height = new int[size][size];
            for (Room r : plan.rooms) {
                for (int x = r.x0(); x <= r.x1(); x++) {
                    for (int z = r.z0(); z <= r.z1(); z++) {
                        height[x + EDGE][z + EDGE] = r.height();
                    }
                }
            }
            // Mauern: um jeden Raum herum so hoch wie der höchste Nachbar
            for (int x = -EDGE; x <= EDGE; x++) {
                for (int z = -EDGE; z <= EDGE; z++) {
                    if (height[x + EDGE][z + EDGE] > 0) {
                        continue;
                    }
                    int top = 0;
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            int xx = x + dx + EDGE;
                            int zz = z + dz + EDGE;
                            if (xx >= 0 && xx < size && zz >= 0 && zz < size) {
                                top = Math.max(top, height[xx][zz]);
                            }
                        }
                    }
                    for (int y = f - 1; top > 0 && y <= f + top; y++) {
                        this.b.set(x, y, z, this.wall(n, x, y, z));
                    }
                }
            }
            // die Räume: Boden, Luft, Decke
            for (int x = -EDGE; x <= EDGE; x++) {
                for (int z = -EDGE; z <= EDGE; z++) {
                    int h = height[x + EDGE][z + EDGE];
                    if (h <= 0) {
                        continue;
                    }
                    this.b.set(x, f - 1, z, this.floor(n, x, z));
                    for (int y = f; y < f + h; y++) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                    this.b.set(x, f + h, z, this.ceiling(n, x, f + h, z));
                }
            }
            for (Link link : plan.links) {
                this.link(n, plan, link);
            }
        }

        /** Ein Durchgang zwischen dem Feld (i, j) und seinem Nachbarn in Richtung {@code dir}. */
        void link(int n, Plan plan, Link link) {
            int f = FLOOR[n];
            Room a = plan.at(link.i(), link.j());
            Room c = plan.at(link.i() + link.dir().getStepX(), link.j() + link.dir().getStepZ());
            int h = Math.min(a == null ? 3 : a.height(), c == null ? 3 : c.height());
            int[][] wall = segment(link.i(), link.j(), link.dir());
            for (int k = 0; k < 3; k++) {
                int x = wall[k][0];
                int z = wall[k][1];
                boolean middle = k == 1;
                switch (link.way()) {
                    case OPEN -> {
                        this.b.set(x, f - 1, z, this.floor(n, x, z));
                        for (int y = f; y < f + h; y++) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                    }
                    case DOOR -> {
                        if (middle) {
                            this.b.set(x, f - 1, z, this.floor(n, x, z));
                            this.b.set(x, f, z, Blocks.AIR.defaultBlockState());
                            this.b.set(x, f + 1, z, Blocks.AIR.defaultBlockState());
                            if (n == 0) {
                                // oben noch eine Tür aus Fichtenholz, offen
                                this.door(x, f, z, Blocks.SPRUCE_DOOR, link.dir(), true);
                            }
                        }
                    }
                    case BARS -> {
                        this.b.set(x, f - 1, z, this.floor(n, x, z));
                        for (int y = f; y < f + 3; y++) {
                            this.b.set(x, y, z, Blocks.IRON_BARS.defaultBlockState());
                        }
                        if (middle) {
                            // die Gittertür: meist offen in den Angeln, manchmal fehlt sie ganz
                            boolean hangs = this.b.noise(x, f + 11, z) < 0.7f;
                            this.b.set(x, f, z, Blocks.AIR.defaultBlockState());
                            this.b.set(x, f + 1, z, Blocks.AIR.defaultBlockState());
                            if (hangs) {
                                this.door(x, f, z, Blocks.IRON_DOOR, link.dir(), true);
                            }
                        }
                    }
                }
            }
        }

        /** Die drei Blöcke der Mauer zwischen dem Feld (i, j) und seinem Nachbarn in Richtung {@code dir}. */
        static int[][] segment(int i, int j, Direction dir) {
            int[][] wall = new int[3][];
            for (int k = 0; k < 3; k++) {
                wall[k] = switch (dir) {
                    case EAST -> new int[] {line(i + 1), line(j) + 1 + k};
                    case WEST -> new int[] {line(i), line(j) + 1 + k};
                    case SOUTH -> new int[] {line(i) + 1 + k, line(j + 1)};
                    default -> new int[] {line(i) + 1 + k, line(j)};
                };
            }
            return wall;
        }

        /** Eine Tür (unten bei y), Blick beim Hindurchgehen nach {@code facing}; {@code open}: offen. */
        void door(int x, int y, int z, Block door, Direction facing, boolean open) {
            BlockState state = door.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.OPEN, open)
                    .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
            this.b.set(x, y, z, state.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            this.b.set(x, y + 1, z, state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }

        // =================================================================================
        // Die Wendeltreppen
        // =================================================================================

        /**
         * Eine Wendeltreppe im Feld (i, j) von {@code bottom} (der erste freie Block unten) bis {@code top} (der erste freie Block
         * oben; die oberste Stufe liegt in dessen Boden): ein Pfeiler in der Mitte, die Stufen rundherum, darüber die Mauern des
         * Schachts bis unter den Boden oben. {@code room} ist die Höhe des Raums unten (so weit ist der Schacht zum Raum hin offen).
         */
        void shaft(int i, int j, int bottom, int top, int start, int room, int level) {
            int cx = center(i);
            int cz = center(j);
            int steps = top - bottom;
            // der Schacht: innen frei, außen Mauer (unten im Raum offen)
            for (int y = bottom; y < top; y++) {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                        if (edge) {
                            if (y >= bottom + room) {
                                this.b.set(cx + dx, y, cz + dz, this.wall(level, cx + dx, y, cz + dz));
                            }
                        } else if (dx == 0 && dz == 0) {
                            this.b.set(cx, y, cz, this.wall(level, cx, y, cz));
                        } else {
                            this.b.set(cx + dx, y, cz + dz, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
            Block stairs = switch (level) {
                case 0 -> Blocks.STONE_BRICK_STAIRS;
                case 1 -> Blocks.MOSSY_STONE_BRICK_STAIRS;
                case 2 -> Blocks.DEEPSLATE_BRICK_STAIRS;
                default -> Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS;
            };
            for (int k = 0; k < steps; k++) {
                int[] c = SPIRAL[(k + start) % SPIRAL.length];
                int[] p = SPIRAL[(k + start + SPIRAL.length - 1) % SPIRAL.length];
                Direction up = direction(c[0] - p[0], c[1] - p[1]);
                this.b.set(cx + c[0], bottom + k, cz + c[1], VillageBuilder.stairs(stairs, up, Half.BOTTOM));
            }
        }

        static Direction direction(int dx, int dz) {
            if (Math.abs(dx) >= Math.abs(dz)) {
                return dx > 0 ? Direction.EAST : Direction.WEST;
            }
            return dz > 0 ? Direction.SOUTH : Direction.NORTH;
        }

        /** Ein Geländer um das Treppenloch der Ebene n (nicht vor der obersten Stufe). */
        void railing(int n, int i, int j, int start) {
            int cx = center(i);
            int cz = center(j);
            int f = FLOOR[n];
            int[] entry = SPIRAL[start % SPIRAL.length];
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) != 2 && Math.abs(dz) != 2) {
                        continue;
                    }
                    // neben der obersten Stufe bleibt der Zugang frei
                    if (Math.abs(dx - entry[0]) + Math.abs(dz - entry[1]) == 1) {
                        continue;
                    }
                    if (this.b.get(cx + dx, f, cz + dz).isAir() && !this.b.get(cx + dx, f - 1, cz + dz).isAir()) {
                        this.b.set(cx + dx, f, cz + dz, this.railingBlock(n).defaultBlockState());
                    }
                }
            }
        }

        // =================================================================================
        // Einrichtung
        // =================================================================================

        void furnish(int n) {
            Plan plan = PLANS[n];
            for (Room r : plan.rooms) {
                switch (r.kind()) {
                    case "zelle" -> this.cell(n, r);
                    case "gang" -> this.corridor(n, r);
                    case "treppe" -> this.stairRoom(n, r);
                    case "wachstube" -> this.guardRoom(r);
                    case "mannschaft" -> this.barracks(r);
                    case "vorrat" -> this.storeroom(r);
                    case "zisterne" -> this.cistern(r);
                    case "folter" -> this.tortureChamber(r);
                    case "gebeine" -> this.ossuary(r);
                    case "spinnen" -> this.spiderDen(r);
                    case "halle" -> this.hallOfChains(r);
                    case "schatz" -> this.vault(r);
                    default -> { }
                }
            }
            switch (n) {
                case 0 -> DeepLair.spawner(this.b, center(0), FLOOR[0], center(4), ModEntities.ZOMBIE.get());
                case 1 -> {
                    DeepLair.spawner(this.b, center(3), FLOOR[1], center(0), ModEntities.ZOMBIE.get());
                    this.trap(1, VERLIES_TRAP[0], VERLIES_TRAP[1], Direction.SOUTH);
                    this.trap(1, center(6), line(4), Direction.EAST);
                }
                case 2 -> {
                    this.trap(2, line(1), center(3), Direction.SOUTH);
                    this.trap(2, line(4), center(6), Direction.SOUTH);
                }
                default -> DeepLair.spawner(this.b, center(3), FLOOR[3], center(1), ModEntities.SKELETON.get());
            }
        }

        /** Eine Zelle: Stroh, Ketten an der Wand, ein Eimer oder Gebeine, in den unteren Ebenen Spinnweben. */
        void cell(int n, Room r) {
            int f = FLOOR[n];
            int x0 = r.x0();
            int z0 = r.z0();
            float v = this.b.noise(x0 * 3 + 1, f + 5, z0 * 7 + 2);
            // die Rückwand: gegenüber den Gittern (die Gitter stehen dort, wo die Mauer zum Nachbarn offen ist)
            int bx = x0 + 1;
            int bz = z0 + 1;
            Direction back = this.cellBack(n, r);
            int wx = bx + back.getStepX();
            int wz = bz + back.getStepZ();
            Direction side = back.getClockWise();
            // Stroh in einer Ecke an der Rückwand
            if (v < 0.75f) {
                this.b.set(wx + side.getStepX(), f, wz + side.getStepZ(), Blocks.HAY_BLOCK.defaultBlockState());
            }
            // Ketten hängen an der Rückwand
            if (v > 0.25f) {
                this.b.set(wx - side.getStepX(), f + 2, wz - side.getStepZ(), Blocks.IRON_CHAIN.defaultBlockState());
                if (v > 0.6f) {
                    this.b.set(wx - side.getStepX(), f + 1, wz - side.getStepZ(), Blocks.IRON_CHAIN.defaultBlockState());
                }
            }
            // ein Eimer (Kessel) oder Gebeine
            if (v < 0.35f) {
                this.b.set(wx, f, wz, Blocks.CAULDRON.defaultBlockState());
            } else if (n >= 1 || v > 0.7f) {
                this.b.set(wx, f, wz, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, (int) (v * 160) % 16));
            }
            if (n >= 2 && v > 0.5f) {
                this.b.set(wx - side.getStepX(), f, wz - side.getStepZ(), Blocks.BONE_BLOCK.defaultBlockState()
                        .setValue(RotatedPillarBlock.AXIS, side.getAxis()));
            }
            if (n >= 1) {
                Kit.cobwebs(this.b, r.x0(), f + 2, r.z0(), r.x1(), f + 2, r.z1(), 0.25f);
            }
        }

        /** Wohin die Rückwand der Zelle zeigt (weg von ihren Gittern). */
        Direction cellBack(int n, Room r) {
            for (Link link : PLANS[n].links) {
                if (link.way() == Way.BARS && link.i() == r.i0() && link.j() == r.j0()) {
                    return link.dir().getOpposite();
                }
            }
            return Direction.NORTH;
        }

        /** Ein Gang: Licht nach der Ebene – oben Laternen, im Verlies Fackeln, in der Folterkammer Seelenlaternen. */
        void corridor(int n, Room r) {
            int f = FLOOR[n];
            boolean alongX = r.i1() > r.i0();
            for (int i = r.i0(); i <= r.i1(); i++) {
                for (int j = r.j0(); j <= r.j1(); j++) {
                    if ((i + j) % 2 != 0) {
                        continue;
                    }
                    int x = center(i);
                    int z = center(j);
                    switch (n) {
                        case 0 -> this.b.hangingLantern(x, f + r.height() - 1, z, Blocks.LANTERN);
                        case 1 -> this.torch(x, f + 2, z, alongX);
                        case 2 -> {
                            if (this.b.noise(x, f, z) < 0.6f) {
                                this.b.hangingLantern(x, f + r.height() - 1, z, Blocks.SOUL_LANTERN);
                            }
                        }
                        default -> { }
                    }
                }
            }
            if (n >= 1) {
                Kit.cobwebs(this.b, r.x0(), f + r.height() - 1, r.z0(), r.x1(), f + r.height() - 1, r.z1(), n >= 2 ? 0.12f : 0.06f);
            }
        }

        /** Eine Fackel an der Wand eines Gangs bei (x, z): an der ersten festen Wand quer zum Gang. */
        void torch(int x, int y, int z, boolean alongX) {
            Direction[] tries = alongX ? new Direction[] {Direction.NORTH, Direction.SOUTH} : new Direction[] {Direction.WEST, Direction.EAST};
            for (Direction d : tries) {
                int wx = x + d.getStepX() * 2;
                int wz = z + d.getStepZ() * 2;
                if (!this.b.get(wx, y, wz).isAir() && !this.b.get(wx, y, wz).is(Blocks.IRON_BARS)) {
                    this.b.set(x + d.getStepX(), y, z + d.getStepZ(), Blocks.WALL_TORCH.defaultBlockState()
                            .setValue(WallTorchBlock.FACING, d.getOpposite()));
                    return;
                }
            }
        }

        /** Die Kammer an einer Treppe: Licht in der Ecke gegenüber der Treppe, auf der untersten Ebene nur ein Seelenfeuer. */
        void stairRoom(int n, Room r) {
            int f = FLOOR[n];
            boolean northWest = r.has(0, 0);
            int x = northWest ? r.x1() - 1 : r.x0() + 1;
            int z = northWest ? r.z1() - 1 : r.z0() + 1;
            switch (n) {
                case 0 -> this.b.hangingLantern(x, f + r.height() - 1, z, Blocks.LANTERN);
                case 1 -> this.b.hangingLantern(x, f + r.height() - 1, z, Blocks.LANTERN);
                case 2 -> this.b.hangingLantern(x, f + r.height() - 1, z, Blocks.SOUL_LANTERN);
                default -> Kit.campfire(this.b, x, f, z, Blocks.SOUL_CAMPFIRE, true);
            }
            if (n >= 1) {
                Kit.cobwebs(this.b, r.x0(), f + r.height() - 1, r.z0(), r.x1(), f + r.height() - 1, r.z1(), 0.08f);
            }
        }

        /** Die Wachstube: Tische mit Hockern, Fässer, eine Waffenbank, Heu für die Wache, Laternen. */
        void guardRoom(Room r) {
            int f = FLOOR[0];
            Kit.Wood wood = Kit.spruce();
            // ein Tisch mit Hockern in der Nordwestecke (die Durchgänge in der Mitte jeder Seite bleiben frei)
            Kit.table(this.b, -4, f, -4, wood);
            Kit.table(this.b, -3, f, -4, wood);
            Kit.chair(this.b, -4, f, -3, wood, Direction.NORTH);
            Kit.chair(this.b, -3, f, -3, wood, Direction.NORTH);
            Kit.chair(this.b, -5, f, -4, wood, Direction.EAST);
            // Fässer in der Nordostecke, die Waffenbank (Schleifstein, Amboss) im Südosten
            Kit.barrel(this.b, 5, f, -5, Direction.UP);
            Kit.barrel(this.b, 4, f, -5, Direction.UP);
            Kit.barrel(this.b, 5, f, -4, Direction.UP);
            Kit.barrel(this.b, 5, f + 1, -5, Direction.UP);
            this.b.set(5, f, 4, Blocks.ANVIL.defaultBlockState());
            Kit.facing(this.b, 5, f, 5, Blocks.GRINDSTONE, Direction.WEST);
            this.b.set(4, f, 5, Blocks.SMITHING_TABLE.defaultBlockState());
            // Heu und ein Hocker im Südwesten
            this.b.set(-5, f, 5, Blocks.HAY_BLOCK.defaultBlockState());
            this.b.set(-5, f, 4, Blocks.HAY_BLOCK.defaultBlockState());
            this.b.set(-4, f, 5, VillageBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
            // Laternen an Ketten
            for (int[] l : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
                this.b.hangingLantern(l[0], f + 4, l[1], Blocks.LANTERN);
            }
        }

        /** Die Mannschaftsstube: Pritschen, ein Tisch, Fässer, die Truhe der Wache. */
        void barracks(Room r) {
            int f = FLOOR[0];
            int x0 = r.x0();
            int x1 = r.x1();
            int z0 = r.z0();
            int z1 = r.z1();
            // Pritschen an der Ost- und Nordwand
            for (int z = z0; z <= z1 - 1; z += 3) {
                this.b.bed(x1, f, z, Blocks.BED.pick(net.minecraft.world.item.DyeColor.RED), Direction.SOUTH);
            }
            this.b.bed(x0 + 2, f, z0, Blocks.BED.pick(net.minecraft.world.item.DyeColor.RED), Direction.EAST);
            Kit.table(this.b, x0 + 3, f, z0 + 4, Kit.spruce());
            Kit.chair(this.b, x0 + 2, f, z0 + 4, Kit.spruce(), Direction.EAST);
            Kit.barrel(this.b, x0, f, z1, Direction.UP);
            Kit.barrel(this.b, x0 + 1, f, z1, Direction.UP);
            Kit.chest(this.b, x0, f, z0, Direction.SOUTH, ModLootTables.SITE_DEEP_DUNGEON_1);
            this.b.hangingLantern(x0 + 3, f + 3, z0 + 2, Blocks.LANTERN);
            this.b.hangingLantern(x0 + 3, f + 3, z1 - 1, Blocks.LANTERN);
        }

        /** Die Vorratskammer: Fässer, Kisten, Säcke (Wolle), Heu – und Spinnweben in den Ecken. */
        void storeroom(Room r) {
            int f = FLOOR[0];
            for (int x = r.x0(); x <= r.x1(); x++) {
                for (int z = r.z0(); z <= r.z1(); z++) {
                    boolean edge = x == r.x0() || x == r.x1() || z == r.z1();
                    float v = this.b.noise(x, f + 3, z);
                    if (!edge || x == center(3) && z == r.z0() || v > 0.7f) {
                        continue;
                    }
                    if (v < 0.3f) {
                        Kit.barrel(this.b, x, f, z, Direction.UP);
                        if (v < 0.12f) {
                            Kit.barrel(this.b, x, f + 1, z, Direction.UP);
                        }
                    } else if (v < 0.45f) {
                        this.b.set(x, f, z, Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.BROWN).defaultBlockState());
                    } else if (v < 0.55f) {
                        this.b.set(x, f, z, Blocks.HAY_BLOCK.defaultBlockState());
                    } else {
                        this.b.set(x, f, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
                    }
                }
            }
            this.b.hangingLantern(center(3), f + 3, r.z0() + 3, Blocks.LANTERN);
            Kit.cobwebs(this.b, r.x0(), f + 3, r.z0(), r.x1(), f + 3, r.z1(), 0.12f);
        }

        /** Die Zisterne: zwei Rinnen voll Wasser, Pfeiler, eine Insel mit der Truhe, der Spawner der Gerippe, Fackeln, Moos. */
        void cistern(Room r) {
            int f = FLOOR[1];
            // zwei Rinnen längs (in z = −1 + 2 und 7 − 2), dazwischen der Weg; über die Rinnen führen Planken
            for (int x = r.x0(); x <= r.x1(); x++) {
                for (int z : new int[] {r.z0() + 2, r.z1() - 2}) {
                    boolean bridge = x == center(3) || x == center(3) - 1 || x == center(3) + 1;
                    if (bridge) {
                        this.b.set(x, f - 1, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
                    } else {
                        this.b.set(x, f - 1, z, Blocks.WATER.defaultBlockState());
                        this.b.set(x, f - 2, z, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
                    }
                }
            }
            // Pfeiler (an den Mauerlinien der Felder)
            for (int i = 2; i <= 4; i++) {
                for (int z : new int[] {r.z0() + 1, r.z1() - 1}) {
                    int x = line(i);
                    for (int y = f; y < f + 5; y++) {
                        this.b.set(x, y, z, this.wall(1, x, y, z));
                    }
                }
            }
            // die Insel in der Mitte (zwischen den Rinnen), auf ihr die Truhe; der Spawner in der Südwestecke
            int mz = (r.z0() + r.z1()) / 2;
            Kit.chest(this.b, r.x0() + 1, f, mz, Direction.EAST, ModLootTables.SITE_DEEP_DUNGEON_2);
            this.b.set(r.x0() + 1, f, mz - 1, Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState());
            DeepLair.spawner(this.b, r.x1() - 1, f, r.z1(), ModEntities.SKELETON.get());
            // Moos und Fackeln
            for (int x = r.x0(); x <= r.x1(); x++) {
                for (int z = r.z0(); z <= r.z1(); z++) {
                    if (this.b.get(x, f, z).isAir() && this.b.chance(x, f + 7, z, 0.08f) && !this.b.get(x, f - 1, z).is(Blocks.WATER)) {
                        this.b.set(x, f, z, Blocks.MOSS_CARPET.defaultBlockState());
                    }
                }
            }
            this.torch(center(1), f + 2, center(3), false);
            this.torch(center(4), f + 2, center(5), false);
            Kit.cobwebs(this.b, r.x0(), f + 4, r.z0(), r.x1(), f + 4, r.z1(), 0.1f);
        }

        /** Die Folterkammer: Streckbank, eiserne Jungfrau, ein Käfig an Ketten, Kohlebecken, glühendes Eisen, Ketten. */
        void tortureChamber(Room r) {
            int f = FLOOR[2];
            // die Streckbank: eine Liege aus Fichtenholz zwischen zwei Rädern (Schleifsteine)
            for (int x = -2; x <= 0; x++) {
                this.b.set(x, f, -3, VillageBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
            }
            Kit.facing(this.b, -3, f, -3, Blocks.GRINDSTONE, Direction.EAST);
            Kit.facing(this.b, 1, f, -3, Blocks.GRINDSTONE, Direction.EAST);
            // die eiserne Jungfrau an der Westwand
            this.b.set(-5, f, 0, Blocks.IRON_BLOCK.defaultBlockState());
            this.b.set(-5, f + 1, 0, Blocks.IRON_BLOCK.defaultBlockState());
            this.b.set(-4, f, 0, Blocks.IRON_TRAPDOOR.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.EAST)
                    .setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true));
            this.b.set(-4, f + 1, 0, Blocks.IRON_TRAPDOOR.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.EAST)
                    .setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true));
            // ein Käfig hängt an Ketten
            for (int y = f + 3; y <= f + 4; y++) {
                this.b.set(3, y, 2, Blocks.IRON_CHAIN.defaultBlockState());
            }
            this.b.set(3, f + 2, 2, Blocks.IRON_BARS.defaultBlockState());
            this.b.set(3, f + 1, 2, Blocks.IRON_BARS.defaultBlockState());
            // Kohlebecken und ein Kessel mit glühendem Eisen (Lava)
            Kit.campfire(this.b, -4, f, 4, Blocks.CAMPFIRE, true);
            Kit.campfire(this.b, 4, f, -4, Blocks.CAMPFIRE, true);
            this.b.set(4, f, 4, Blocks.LAVA_CAULDRON.defaultBlockState());
            // Ketten hängen von der Decke, Schädel am Boden
            for (int[] c : new int[][] {{-1, 2}, {1, 1}, {-3, -1}, {2, -1}}) {
                for (int y = f + 2; y <= f + 4; y++) {
                    this.b.set(c[0], y, c[1], Blocks.IRON_CHAIN.defaultBlockState());
                }
            }
            for (int[] s : new int[][] {{-2, 4, 3}, {5, 1, 12}, {0, -5, 7}}) {
                this.b.set(s[0], f, s[1], Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, s[2]));
            }
            for (int[] l : new int[][] {{-3, -3}, {3, 4}}) {
                this.b.hangingLantern(l[0], f + 4, l[1], Blocks.SOUL_LANTERN);
            }
        }

        /** Die Gebeinkammer: Knochen in den Wänden, Schädel in Nischen, der Spawner der Gerippe, Kerzen. */
        void ossuary(Room r) {
            int f = FLOOR[2];
            for (int x = r.x0(); x <= r.x1(); x++) {
                for (int z = r.z0(); z <= r.z1(); z++) {
                    boolean edge = x == r.x0() || x == r.x1() || z == r.z0();
                    if (!edge) {
                        continue;
                    }
                    for (int y = f; y <= f + 2; y++) {
                        float v = this.b.noise(x, y + 90, z);
                        if (v < 0.2f) {
                            this.b.set(x, y, z, Blocks.BONE_BLOCK.defaultBlockState()
                                    .setValue(RotatedPillarBlock.AXIS, v < 0.1f ? Direction.Axis.X : Direction.Axis.Z));
                        } else if (v < 0.42f && (y == f || this.b.get(x, y - 1, z).is(Blocks.BONE_BLOCK))) {
                            this.b.set(x, y, z, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, (int) (v * 400) % 16));
                        }
                    }
                }
            }
            DeepLair.spawner(this.b, center(3), f, r.z0() + 1, ModEntities.SKELETON.get());
            Kit.candles(this.b, r.x0() + 1, f, r.z1(), Blocks.CANDLE, 3, true);
            Kit.candles(this.b, r.x1() - 1, f, r.z1(), Blocks.CANDLE, 2, true);
            Kit.cobwebs(this.b, r.x0(), f + 3, r.z0(), r.x1(), f + 3, r.z1(), 0.18f);
        }

        /** Die Kammer der Spinnen: voller Netze, Gebeine, der Spawner der Höhlenspinnen, die Truhe der dritten Ebene. */
        void spiderDen(Room r) {
            int f = FLOOR[2];
            Kit.cobwebs(this.b, r.x0(), f, r.z0(), r.x1(), f + 3, r.z1(), 0.14f);
            DeepLair.spawner(this.b, r.x1() - 1, f, r.z0() + 1, ModEntities.CAVE_SPIDER.get());
            Kit.chest(this.b, r.x1(), f, r.z1(), Direction.WEST, ModLootTables.SITE_DEEP_DUNGEON_3);
            this.b.set(r.x1() - 1, f, r.z1(), Blocks.AIR.defaultBlockState());
            this.b.set(r.x0() + 2, f, r.z1(), Blocks.BONE_BLOCK.defaultBlockState());
            this.b.set(r.x1(), f, r.z0() + 3, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 4));
        }

        /**
         * Die Halle der Ketten: Pfeiler aus Basalt, zwei Lavarinnen längs (mit Brücken in der Mitte), Ketten von der Decke, Schädel,
         * wenig Licht; vor der Schatzkammer zwei Höhlentrolle.
         */
        void hallOfChains(Room r) {
            int f = FLOOR[3];
            for (int z : new int[] {r.z0() + 2, r.z1() - 2}) {
                for (int x = r.x0() + 1; x <= r.x1() - 3; x++) {
                    if (Math.abs(x) <= 1) {
                        continue;                                   // die Brücke
                    }
                    this.b.set(x, f - 1, z, Blocks.LAVA.defaultBlockState());
                    this.b.set(x, f - 2, z, Blocks.BASALT.defaultBlockState());
                }
            }
            // Pfeiler aus Basalt an den Mauerlinien
            for (int i = 2; i <= 5; i++) {
                for (int z : new int[] {r.z0() + 1, r.z1() - 1}) {
                    int x = line(i);
                    if (i == 5 && z > 0) {
                        continue;                                   // Platz vor der Schatzkammer
                    }
                    for (int y = f; y < f + 6; y++) {
                        this.b.set(x, y, z, Blocks.POLISHED_BASALT.defaultBlockState());
                    }
                }
            }
            // Ketten von der Decke, Schädel am Boden
            for (int[] c : new int[][] {{-6, 0}, {-2, -2}, {2, 2}, {5, -1}, {-4, 3}}) {
                for (int y = f + 3; y <= f + 5; y++) {
                    this.b.set(c[0], y, c[1], Blocks.IRON_CHAIN.defaultBlockState());
                }
            }
            for (int[] s : new int[][] {{-7, -1, 2}, {3, 0, 9}, {7, -4, 14}}) {
                this.b.set(s[0], f, s[1], Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, s[2]));
            }
            for (int[] l : new int[][] {{-4, 0}, {4, 0}}) {
                this.b.hangingLantern(l[0], f + 5, l[1], Blocks.SOUL_LANTERN);
            }
            for (int[] t : TROLLS) {
                Kit.mob(this.b, ModEntities.CAVE_TROLL.get(), t[0], f, t[1], Direction.NORTH);
            }
        }

        /**
         * Die Schatzkammer: die Truhe des Kerkers auf einem Sockel zwischen Kerzen, ringsum ein Boden mit Goldadern (vergoldeter
         * Schwarzstein), zwei Kohlebecken mit Seelenfeuer, eine zweite Truhe, Gebeine.
         */
        void vault(Room r) {
            int f = FLOOR[3];
            int cx = (r.x0() + r.x1()) / 2;
            int cz = (r.z0() + r.z1()) / 2;
            for (int x = r.x0(); x <= r.x1(); x++) {
                for (int z = r.z0(); z <= r.z1(); z++) {
                    if (this.b.noise(x * 3, f - 30, z * 5) < 0.18f) {
                        this.b.set(x, f - 1, z, Blocks.GILDED_BLACKSTONE.defaultBlockState());
                    }
                }
            }
            this.b.set(cx, f, cz + 2, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
            Kit.chest(this.b, cx, f + 1, cz + 2, Direction.NORTH, ModLootTables.SITE_DEEP_DUNGEON_VAULT);
            this.b.set(cx - 1, f, cz + 2, Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState());
            this.b.set(cx + 1, f, cz + 2, Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState());
            Kit.candles(this.b, cx - 1, f + 1, cz + 2, Blocks.CANDLE, 3, true);
            Kit.candles(this.b, cx + 1, f + 1, cz + 2, Blocks.CANDLE, 3, true);
            Kit.campfire(this.b, r.x0(), f, r.z1(), Blocks.SOUL_CAMPFIRE, true);
            Kit.campfire(this.b, r.x1(), f, r.z1(), Blocks.SOUL_CAMPFIRE, true);
            Kit.chest(this.b, r.x1(), f, r.z0(), Direction.WEST, ModLootTables.SITE_DEEP_DUNGEON_3);
            this.b.set(r.x0(), f, r.z0() + 2, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 6));
            this.b.set(r.x0(), f, r.z0() + 3, Blocks.BONE_BLOCK.defaultBlockState());
            this.b.hangingLantern(cx, f + 4, cz, Blocks.SOUL_LANTERN);
            Kit.cobwebs(this.b, r.x0(), f + 4, r.z0(), r.x1(), f + 4, r.z1(), 0.1f);
        }

        // =================================================================================
        // Fallen
        // =================================================================================

        /**
         * Ein Stolperdraht quer über einen Gang: bei (x, z) über die Breite des Gangs in Richtung {@code across}; an beiden Enden
         * ein Haken an der Mauer und darüber in der Mauer ein Werfer voller Pfeile, der über den Gang schießt.
         */
        void trap(int n, int x, int z, Direction across) {
            int f = FLOOR[n];
            int len = 0;
            while (len < 5 && this.b.get(x + across.getStepX() * (len + 1), f, z + across.getStepZ() * (len + 1)).isAir()) {
                len++;
            }
            int back = 0;
            while (back < 5 && this.b.get(x - across.getStepX() * (back + 1), f, z - across.getStepZ() * (back + 1)).isAir()) {
                back++;
            }
            // von einem Ende (hinten) zum anderen (vorn)
            int sx = x - across.getStepX() * back;
            int sz = z - across.getStepZ() * back;
            int ex = x + across.getStepX() * len;
            int ez = z + across.getStepZ() * len;
            int span = back + len;
            if (span < 2) {
                return;
            }
            this.b.set(sx, f, sz, Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(TripWireHookBlock.FACING, across)
                    .setValue(TripWireHookBlock.ATTACHED, true));
            this.b.set(ex, f, ez, Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(TripWireHookBlock.FACING, across.getOpposite())
                    .setValue(TripWireHookBlock.ATTACHED, true));
            BlockState wire = Blocks.TRIPWIRE.defaultBlockState().setValue(TripWireBlock.ATTACHED, true);
            wire = across.getAxis() == Direction.Axis.Z ? wire.setValue(TripWireBlock.NORTH, true).setValue(TripWireBlock.SOUTH, true)
                    : wire.setValue(TripWireBlock.EAST, true).setValue(TripWireBlock.WEST, true);
            for (int k = 1; k < span; k++) {
                this.b.set(sx + across.getStepX() * k, f, sz + across.getStepZ() * k, wire);
            }
            // die Werfer: in der Mauer über dem Block, an dem der Haken hängt
            this.b.chest(sx - across.getStepX(), f + 1, sz - across.getStepZ(),
                    Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, across), BuiltInLootTables.JUNGLE_TEMPLE_DISPENSER);
            this.b.chest(ex + across.getStepX(), f + 1, ez + across.getStepZ(),
                    Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, across.getOpposite()), BuiltInLootTables.JUNGLE_TEMPLE_DISPENSER);
        }

        // =================================================================================
        // Der Hungerturm
        // =================================================================================

        /**
         * Der Hungerturm über der Treppe: ein verfallener Turm aus altem Steinziegel (7 × 7), schräg abgebrochen, mit vergitterten Schlitzen
         * und einer Tür im Süden; drinnen das Treppenloch mit Brüstung. Ringsum {@link #remains()}.
         */
        void tower() {
            // Bäume und Gestrüpp weg
            for (int x = -8; x <= 8; x++) {
                for (int z = -7; z <= 8; z++) {
                    for (int y = 0; y <= 20; y++) {
                        BlockState old = this.b.get(x, y, z);
                        if (old.is(BlockTags.LOGS) || old.is(BlockTags.LEAVES) || (!old.isAir() && old.canBeReplaced() && old.getFluidState().isEmpty())) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
            // Fundament bis auf festen Grund, der Boden (mit dem Loch), die Mauern
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    boolean hole = Math.abs(x) <= 1 && Math.abs(z) <= 1;
                    for (int y = -2; y > -10; y--) {
                        if (Math.abs(x) <= 2 && Math.abs(z) <= 2 || VillageBuilder.isSolidGround(this.b.get(x, y, z))) {
                            break;
                        }
                        this.b.set(x, y, z, this.wall(0, x, y, z));
                    }
                    if (!hole) {
                        this.b.set(x, -1, z, this.wall(0, x, -1, z));
                    }
                    boolean edge = Math.abs(x) == 3 || Math.abs(z) == 3;
                    int top = edge ? this.ruin(x, z) : 0;
                    for (int y = 0; y <= 20; y++) {
                        if (edge && y < top) {
                            Zier.set(this.b, x, y, z, this.masonry);
                        } else if (!this.b.get(x, y, z).isAir()) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
            // Eckquader: an den Ecken jeder zweite Stein gemeißelt; unten ein Sockel aus Stufen
            for (int x : new int[] {-3, 3}) {
                for (int z : new int[] {-3, 3}) {
                    for (int y = 0; y < this.ruin(x, z); y += 2) {
                        this.b.set(x, y, z, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                    }
                }
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int k = -3; k <= 3; k++) {
                    int x = d.getStepX() * 4 + (d.getStepX() == 0 ? k : 0);
                    int z = d.getStepZ() * 4 + (d.getStepZ() == 0 ? k : 0);
                    if (d == Direction.SOUTH && Math.abs(k) <= 1 || this.b.noise(x * 7, 551, z * 5) < 0.2f) {
                        continue;
                    }
                    if (this.b.get(x, 0, z).isAir() && VillageBuilder.isSolidGround(this.b.get(x, -1, z))) {
                        this.b.set(x, 0, z, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, d.getOpposite(), Half.BOTTOM));
                    }
                }
            }
            // die Tür im Süden: eine schlichte Laibung, darüber ein gemeißelter Schlussstein, die eiserne Kerkertür steht offen
            for (int y = 0; y <= 2; y++) {
                this.b.set(-1, y, 3, Blocks.STONE_BRICKS.defaultBlockState());
                this.b.set(1, y, 3, Blocks.STONE_BRICKS.defaultBlockState());
            }
            this.b.set(0, 0, 3, Blocks.AIR.defaultBlockState());
            this.b.set(0, 1, 3, Blocks.AIR.defaultBlockState());
            this.b.set(0, 2, 3, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            this.door(0, 0, 3, Blocks.IRON_DOOR, Direction.NORTH, true);
            // (seit 1.0 Beta 11) liegt das Gelände vor der Tür tiefer als der Boden des Turms, führen Stufen hinauf – sonst müsste man
            // springen; darunter bis auf festen Grund gemauert
            int step = -1;
            for (int z = 4; z <= 9 && step > -8; z++) {
                if (VillageBuilder.isSolidGround(this.b.get(0, step, z))) {
                    break;
                }
                this.b.set(0, step, z, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, Direction.NORTH, Half.BOTTOM));
                for (int y = step - 1; y > step - 9 && !VillageBuilder.isSolidGround(this.b.get(0, y, z)); y--) {
                    this.b.set(0, y, z, this.wall(0, 0, y, z));
                }
                step--;
            }
            // vergitterte Schlitze, je zwei übereinander
            for (int[] w : new int[][] {{0, -3}, {3, 0}, {-3, 0}, {3, -1}, {-3, 1}}) {
                for (int y = 3; y <= 4; y++) {
                    if (!this.b.get(w[0], y, w[1]).isAir()) {
                        this.b.set(w[0], y, w[1], Blocks.IRON_BARS.defaultBlockState());
                    }
                }
            }
            // Efeu hängt von den Resten der Mauer
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    if (Math.abs(x) != 3 && Math.abs(z) != 3 || Math.abs(x) == 3 && Math.abs(z) == 3) {
                        continue;
                    }
                    Direction out = Math.abs(x) == 3 ? (x > 0 ? Direction.EAST : Direction.WEST) : (z > 0 ? Direction.SOUTH : Direction.NORTH);
                    if (this.b.noise(x * 13, 661, z * 11) > 0.3f) {
                        continue;
                    }
                    int top = this.ruin(x, z) - 1;
                    int length = 2 + (int) (this.b.noise(x, 662, z) * 4.0f);
                    for (int y = top; y > top - length && y > 0; y--) {
                        int vx = x + out.getStepX();
                        int vz = z + out.getStepZ();
                        if (this.b.get(vx, y, vz).isAir()) {
                            this.b.set(vx, y, vz, Blocks.VINE.defaultBlockState()
                                    .setValue(net.minecraft.world.level.block.VineBlock.getPropertyForFace(out.getOpposite()), true));
                        }
                    }
                }
            }
            // die Brüstung um das Treppenloch (nicht vor der obersten Stufe)
            int[] entry = SPIRAL[(-FLOOR[0] - 1 + TOWER_START) % SPIRAL.length];
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) != 2 && Math.abs(dz) != 2) {
                        continue;
                    }
                    if (Math.abs(dx - entry[0]) + Math.abs(dz - entry[1]) == 1) {
                        continue;
                    }
                    this.b.set(dx, 0, dz, Blocks.STONE_BRICK_WALL.defaultBlockState());
                }
            }
            // Schutt rings um den Turm
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    if (Math.abs(x) <= 3 && Math.abs(z) <= 3 || Math.abs(x) <= 1 && z > 3) {
                        continue;
                    }
                    float v = this.b.noise(x * 5, 333, z * 3);
                    if (v > 0.16f || x * x + z * z > 40) {
                        continue;
                    }
                    int y = Kit.groundAt(this.b, x, z, 6);
                    if (y == Integer.MIN_VALUE) {
                        continue;
                    }
                    BlockState rubble = v < 0.05f ? Blocks.MOSSY_COBBLESTONE.defaultBlockState()
                            : v < 0.1f ? Blocks.COBBLESTONE.defaultBlockState() : VillageBuilder.slab(Blocks.STONE_BRICK_SLAB, SlabType.BOTTOM);
                    if (this.b.get(x, y, z).isAir()) {
                        this.b.set(x, y, z, rubble);
                    }
                }
            }
            this.remains();
        }

        /**
         * Was vom Hungerturm noch zu sehen ist (seit 1.0 Beta 17): Strebepfeiler an den Ecken, zwei Gesimse, im Westen der Rest einer hölzernen
         * Galerie, an deren Balken ein Käfig hängt; morsche Deckenbalken; ein zweiter Käfig am Galgen vor dem Turm; ringsum die Trümmer der
         * Ringmauer, kahle Bäume und ein alter Weg.
         */
        void remains() {
            Block stairs = Blocks.STONE_BRICK_STAIRS;
            for (int s = -1; s <= 1; s += 2) {
                for (int t = -1; t <= 1; t += 2) {
                    Zier.strebeGross(this.b, s * 3, t * 3, s < 0 ? Direction.WEST : Direction.EAST, 0, 3, 7, this.masonry, stairs);
                    if (t < 0) {
                        Zier.strebeGross(this.b, s * 3, t * 3, Direction.NORTH, 0, 3, 7, this.masonry, stairs);
                    } else {
                        Zier.strebe(this.b, s * 3, t * 3, Direction.SOUTH, 0, 6, this.masonry, stairs);
                    }
                }
            }
            for (int y : new int[] {5, 11}) {
                Zier.ring(this.b, -4, -4, 4, 4, y, stairs, Half.TOP, (x, z) -> this.ruin(Math.clamp(x, -3, 3), Math.clamp(z, -3, 3)) <= y + 1
                        || Math.abs(x) >= 3 && Math.abs(z) >= 3 && y == 5 || !this.b.get(x, y, z).isAir());
            }
            // hohe Schlitze im oberen Geschoss
            for (int[] w : new int[][] {{-3, -1}, {-1, -3}, {-3, 2}, {2, -3}}) {
                for (int y = 8; y <= 9; y++) {
                    if (this.ruin(w[0], w[1]) > 11) {
                        this.b.set(w[0], y, w[1], Blocks.IRON_BARS.defaultBlockState());
                    }
                }
            }
            // die morschen Deckenbalken, hier und da noch ein Brett
            for (int y : new int[] {6, 12}) {
                for (int z = -2; z <= 2; z += 2) {
                    // (oben sind sie nach Südosten hin abgebrochen wie die Mauer)
                    int to = y == 6 ? 2 : z == 2 ? -1 : -z / 2;
                    for (int x = -2; x <= to; x++) {
                        this.b.set(x, y, z, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                    }
                }
                for (int x = -2; x <= 2; x++) {
                    for (int z = -1; z <= 1; z += 2) {
                        if (this.b.chance(x, y, z, y == 6 ? 0.35f : 0.3f) && (y == 6 || x < 0)) {
                            this.b.set(x, y, z, VillageBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
                        }
                    }
                }
            }
            // der Rest der Galerie an der Westseite: Balken aus der Mauer, darauf ein paar Bretter und die Brüstung
            for (int z = -3; z <= 1; z += 2) {
                for (int x = -6; x <= -3; x++) {
                    this.b.set(x, 12, z, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                }
                this.b.set(-4, 11, z, VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.EAST, Half.TOP));
            }
            for (int z = -4; z <= 1; z++) {
                for (int x = -6; x <= -4; x++) {
                    if (!this.b.chance(x, 13, z, z > -1 ? 0.45f : 0.15f)) {
                        this.b.set(x, 13, z, VillageBuilder.slab(this.b.chance(x, 14, z, 0.3f) ? Blocks.SPRUCE_SLAB : Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
                    }
                }
                if (z <= -1) {
                    this.b.set(-6, 14, z, z % 2 == 0 ? Blocks.AIR.defaultBlockState() : Blocks.DARK_OAK_FENCE.defaultBlockState());
                }
            }
            for (int k = 13; k <= 15; k++) {
                this.b.set(-6, k, -4, Blocks.DARK_OAK_LOG);
            }
            Zier.kaefig(this.b, -6, 6, -1, 11, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 5));
            // der Galgen im Osten: ein Pfosten mit Strebe, ein Balken, daran der Käfig
            Zier.fuss(this.b, 9, -1, 4, 9, Zier.rein(Blocks.DARK_OAK_LOG));
            for (int y = 0; y <= 6; y++) {
                this.b.set(9, y, 4, Blocks.DARK_OAK_LOG);
            }
            for (int x = 6; x <= 8; x++) {
                this.b.set(x, 6, 4, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            }
            this.b.set(8, 5, 4, VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.EAST, Half.TOP));
            Zier.kaefig(this.b, 6, 1, 4, 5, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 9));
            // die Trümmer der Ringmauer, Weg, Bäume, Kraut
            Zier.mauerrest(this.b, -11, -10, 11, 11, 3, this.masonry, stairs, Blocks.STONE_BRICK_SLAB, 83, (x, z) -> z == 11 && Math.abs(x) <= 2);
            Zier.weg(this.b, 3.0, Zier.steinweg(), 0, 7, 0, 14);
            Zier.totbaum(this.b, -12, 0, -8, 7, Zier.mischung(85, Blocks.DARK_OAK_WOOD, Zier.teil(Blocks.STRIPPED_DARK_OAK_WOOD, 0.12f)), 85);
            Zier.totbaum(this.b, 12, 0, -5, 6, Zier.mischung(87, Blocks.DARK_OAK_WOOD, Zier.teil(Blocks.STRIPPED_DARK_OAK_WOOD, 0.12f)), 87);
            Zier.geroell(this.b, 5, -5, 2.6, 2.0, this.masonry, stairs, Blocks.STONE_BRICK_SLAB);
            Zier.efeu(this.b, -5, 0, -5, 5, 14, 5, 0.2f, 89);
            Zier.kraut(this.b, 6.0, 13.0, 0.3f, 91, (x, z) -> Math.abs(x) <= 2 && z > 0, Blocks.SHORT_GRASS, Blocks.FERN, Blocks.DEAD_BUSH, Blocks.SHORT_GRASS, Blocks.BUSH);
        }

        /** Wie hoch die verfallene Mauer des Turms an dieser Stelle noch steht: im Nordwesten fast in voller Höhe, nach Südosten schräg abgebrochen. */
        int ruin(int x, int z) {
            float n = this.b.noise(x * 3 + 11, 444, z * 3 + 5);
            return (int) Math.round(15.0 - (x + z) * 0.72 + (n - 0.5) * 2.2);
        }
    }
}
