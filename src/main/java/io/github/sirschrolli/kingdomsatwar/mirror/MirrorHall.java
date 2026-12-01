package io.github.sirschrolli.kingdomsatwar.mirror;

import io.github.sirschrolli.kingdomsatwar.block.mirror.MirrorBlock;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Mirrors;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Der Spiegelsaal (seit 3.2.2): das kleine Reich hinter einem alten Spiegel, für jeden Spiegel neu – eine schwebende Insel aus
 * Kalzit im lavendelfarbenen Nichts, unten Amethyst, an dem Kristalle hängen; darauf fünf Räume aus Quarz wie kleine Spiegelsäle
 * (zwischen Pfeilern Tafeln aus Spiegelglas, darüber ein gläsernes Dach, in der Mitte ein Perlmuttlicht an einer Kette): die
 * Vorhalle mit dem Rückspiegel im Süden, drei Kammern, in denen die Spiegelbilder warten (Westen, Norden, Osten – durch Gänge mit
 * gläsernem Dach verbunden), und in der Mitte die Schatzkammer hinter dem Spiegeltor, das erst zerspringt, wenn kein Spiegelbild
 * mehr steht. Ringsum schweben Splitter.
 *
 * <p>Eigene Koordinaten: Mitte der Schatzkammer bei (0, 0, 0), y = 0 ist der erste freie Block über dem Boden.
 */
public final class MirrorHall {
    /** Halbe Breite eines Raums innen (neun mal neun Blöcke). */
    public static final int HALF = 4;
    /** So hoch sind die Wände der Räume (y = 0 … 5) und der Gänge (y = 0 … 3, darüber das Glasdach). */
    static final int ROOM_WALL = 6;
    static final int HALL_WALL = 4;
    /** Die Fläche des Grundrisses (±GRID um die Mitte). */
    static final int GRID = 20;
    /** So weit reicht der Saal samt Insel und Splittern von der Mitte. */
    public static final int REACH = 36;

    /** Die Räume. */
    public enum Room {
        /** Die Vorhalle: hier kommt man an, hier steht der Rückspiegel. */
        HALL(0, 14, 0),
        /** Die erste Kammer: ein Spiegelbild. */
        WEST(-14, 0, 1),
        /** Die zweite Kammer: ein Spiegelbild. */
        NORTH(0, -14, 1),
        /** Die dritte Kammer: zwei Spiegelbilder zugleich. */
        EAST(14, 0, 2),
        /** Die Schatzkammer hinter dem Spiegeltor. */
        TREASURE(0, 0, 0);

        private final int cx;
        private final int cz;
        private final int images;

        Room(int cx, int cz, int images) {
            this.cx = cx;
            this.cz = cz;
            this.images = images;
        }

        public int cx() {
            return this.cx;
        }

        public int cz() {
            return this.cz;
        }

        /** Wie viele Spiegelbilder hier aus der Wand treten. */
        public int images() {
            return this.images;
        }

        /** Liegt der Punkt (eigene Koordinaten) innen in diesem Raum? */
        public boolean contains(double x, double z) {
            return Math.abs(x - (this.cx + 0.5)) <= HALF + 0.5 && Math.abs(z - (this.cz + 0.5)) <= HALF + 0.5;
        }

        /** Das Bit dieses Raums (für die Kammern, deren Spiegelbilder schon heraustraten). */
        public int bit() {
            return 1 << this.ordinal();
        }
    }

    /** Die Kammern mit Spiegelbildern, in der Reihenfolge des Wegs. */
    public static final List<Room> CHAMBERS = List.of(Room.WEST, Room.NORTH, Room.EAST);
    /** Alle Bits der Kammern zusammen. */
    public static final int ALL_CHAMBERS = Room.WEST.bit() | Room.NORTH.bit() | Room.EAST.bit();

    /** Wo man ankommt: vor dem Rückspiegel der Vorhalle, Blick nach Norden. */
    public static final BlockPos ARRIVAL = new BlockPos(0, 0, 15);
    /** Der Rückspiegel der Vorhalle (untere Hälfte) – er blickt in den Raum (nach Norden). */
    public static final BlockPos HALL_MIRROR = new BlockPos(0, 0, 18);
    /** Der Rückspiegel der Schatzkammer (an der Westwand auf einem Sockel – so sieht man ihn über der Truhe –, Blick nach Osten). */
    public static final BlockPos TREASURE_MIRROR = new BlockPos(-4, 1, 0);
    /** Die Schatztruhe auf ihrem Podest. */
    public static final BlockPos TREASURE_CHEST = new BlockPos(0, 1, 0);
    /** Die Truhen in der zweiten und dritten Kammer. */
    public static final BlockPos NORTH_CHEST = new BlockPos(3, 0, -17);
    public static final BlockPos EAST_CHEST = new BlockPos(17, 0, 3);
    /** Das Spiegeltor: die Tür der Schatzkammer im Osten (x = 5, z −1 … 1, y 0 … 2). */
    public static final int GATE_X = 5;

    private MirrorHall() {}

    /** Wo die Spiegelbilder einer Kammer aus der Wand treten (jeweils vor einem ihrer Spiegel). */
    public static List<BlockPos> spawns(Room room) {
        return switch (room) {
            case WEST -> List.of(new BlockPos(-18, 0, -2));
            case NORTH -> List.of(new BlockPos(-2, 0, -18));
            case EAST -> List.of(new BlockPos(18, 0, -2), new BlockPos(12, 0, 4));
            default -> List.of();
        };
    }

    /** Die Blöcke des Spiegeltors (eigene Koordinaten). */
    public static List<BlockPos> gate() {
        List<BlockPos> out = new java.util.ArrayList<>();
        for (int y = 0; y <= 2; y++) {
            for (int z = -1; z <= 1; z++) {
                out.add(new BlockPos(GATE_X, y, z));
            }
        }
        return out;
    }

    // =====================================================================================
    // Der Grundriss
    // =====================================================================================

    private static final byte EMPTY = 0;
    private static final byte INSIDE = 1;
    private static final byte WALL = 2;
    private static final byte HALLWAY = 3;
    private static final byte HALLWAY_WALL = 4;
    private static final byte DOOR = 5;

    /** Die Gänge als Rechtecke (x0, z0, x1, z1), innen. */
    private static final int[][] HALLWAYS = {
            // Vorhalle → Westkammer
            {-15, 13, -6, 15}, {-15, 6, -13, 15},
            // Westkammer → Nordkammer
            {-15, -15, -13, -6}, {-15, -15, -6, -13},
            // Nordkammer → Ostkammer
            {6, -15, 15, -13}, {13, -15, 15, -6},
            // Ostkammer → Schatzkammer
            {6, -1, 8, 1}};
    /** Die Türen in den Wänden der Räume: Mitte (x, z) und ob die Tür entlang x (true) oder entlang z läuft. */
    private static final int[][] DOORS = {{-5, 14, 0}, {-14, 5, 1}, {-14, -5, 1}, {-5, -14, 0}, {5, -14, 0}, {14, -5, 1}, {9, 0, 0}};

    private static byte[][] plan(boolean[] octagon) {
        int n = 2 * GRID + 1;
        byte[][] grid = new byte[n][n];
        for (Room room : Room.values()) {
            boolean cut = octagon[room.ordinal()];
            for (int dx = -HALF - 1; dx <= HALF + 1; dx++) {
                for (int dz = -HALF - 1; dz <= HALF + 1; dz++) {
                    boolean ring = Math.abs(dx) == HALF + 1 || Math.abs(dz) == HALF + 1;
                    boolean corner = cut && Math.abs(dx) + Math.abs(dz) >= 2 * HALF - 1;
                    grid[room.cx + dx + GRID][room.cz + dz + GRID] = ring || corner ? WALL : INSIDE;
                }
            }
        }
        for (int[] r : HALLWAYS) {
            for (int x = r[0]; x <= r[2]; x++) {
                for (int z = r[1]; z <= r[3]; z++) {
                    if (grid[x + GRID][z + GRID] == EMPTY) {
                        grid[x + GRID][z + GRID] = HALLWAY;
                    }
                }
            }
        }
        for (int x = -GRID; x <= GRID; x++) {
            for (int z = -GRID; z <= GRID; z++) {
                if (grid[x + GRID][z + GRID] != EMPTY) {
                    continue;
                }
                search:
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        int nx = x + dx;
                        int nz = z + dz;
                        if (Math.abs(nx) <= GRID && Math.abs(nz) <= GRID && grid[nx + GRID][nz + GRID] == HALLWAY) {
                            grid[x + GRID][z + GRID] = HALLWAY_WALL;
                            break search;
                        }
                    }
                }
            }
        }
        for (int[] d : DOORS) {
            for (int k = -1; k <= 1; k++) {
                int x = d[0] + (d[2] == 1 ? k : 0);
                int z = d[1] + (d[2] == 1 ? 0 : k);
                grid[x + GRID][z + GRID] = DOOR;
            }
        }
        return grid;
    }

    // =====================================================================================
    // Der Bau
    // =====================================================================================

    /** Baut den Saal (samt Insel und Splittern) in eigenen Koordinaten. */
    public static void build(VillageBuilder b, long seed) {
        Random random = new Random(seed ^ 0x5350494547L);
        boolean[] octagon = new boolean[Room.values().length];
        for (Room room : CHAMBERS) {
            octagon[room.ordinal()] = random.nextBoolean();
        }
        byte[][] grid = plan(octagon);
        for (int x = -GRID; x <= GRID; x++) {
            for (int z = -GRID; z <= GRID; z++) {
                byte cell = grid[x + GRID][z + GRID];
                if (cell != EMPTY) {
                    column(b, grid, x, z, cell);
                    underside(b, x, z, random);
                }
            }
        }
        for (Room room : Room.values()) {
            floor(b, room, grid);
            pillars(b, room, octagon[room.ordinal()]);
        }
        walls(b, grid);
        ceilings(b, grid);
        gate(b);
        details(b, octagon);
        shards(b, random);
    }

    /** Eine Säule des Grundrisses: Boden, Wand oder Luft, beim Gang das Glasdach. */
    private static void column(VillageBuilder b, byte[][] grid, int x, int z, byte cell) {
        BlockState quartz = Blocks.QUARTZ_BRICKS.defaultBlockState();
        switch (cell) {
            case WALL -> {
                b.set(x, -1, z, quartz);
                for (int y = 0; y < ROOM_WALL; y++) {
                    b.set(x, y, z, y == 0 ? Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState() : quartz);
                }
                b.set(x, ROOM_WALL, z, VillageBuilder.slab(Blocks.SMOOTH_QUARTZ_SLAB, SlabType.BOTTOM));
            }
            case DOOR -> {
                b.set(x, -1, z, Blocks.POLISHED_DIORITE.defaultBlockState());
                for (int y = 0; y <= 2; y++) {
                    b.set(x, y, z, Blocks.AIR.defaultBlockState());
                }
                for (int y = 3; y < ROOM_WALL; y++) {
                    b.set(x, y, z, quartz);
                }
                b.set(x, ROOM_WALL, z, VillageBuilder.slab(Blocks.SMOOTH_QUARTZ_SLAB, SlabType.BOTTOM));
            }
            case HALLWAY -> {
                b.set(x, -1, z, (x + z & 1) == 0 ? Blocks.POLISHED_DIORITE.defaultBlockState() : Blocks.CALCITE.defaultBlockState());
                for (int y = 0; y < HALL_WALL; y++) {
                    b.set(x, y, z, Blocks.AIR.defaultBlockState());
                }
                b.set(x, HALL_WALL, z, Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState());
            }
            case HALLWAY_WALL -> {
                b.set(x, -1, z, quartz);
                for (int y = 0; y < HALL_WALL; y++) {
                    b.set(x, y, z, y == 1 || y == 2 ? Mirrors.MIRROR_GLASS.get().defaultBlockState() : Blocks.SMOOTH_QUARTZ.defaultBlockState());
                }
                b.set(x, HALL_WALL, z, VillageBuilder.slab(Blocks.SMOOTH_QUARTZ_SLAB, SlabType.BOTTOM));
            }
            default -> {
                b.set(x, -1, z, Blocks.CALCITE.defaultBlockState());
                for (int y = 0; y <= ROOM_WALL + 2; y++) {
                    b.set(x, y, z, Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    /**
     * Unter dem Boden die Insel: Kalzit, zur Mitte hin tief wie ein umgekehrter Berg, unten Diorit und Amethyst, an dem Kristalle
     * hängen.
     */
    private static void underside(VillageBuilder b, int x, int z, Random random) {
        double r = Math.sqrt(x * x + z * z);
        int depth = 1 + (int) Math.round(12.0 * Math.pow(Math.max(0.0, 1.0 - r / 26.0), 1.2)) + (b.noise(x, -30, z) < 0.35f ? 1 : 0)
                + (b.noise(x, -40, z) < 0.2f ? 1 : 0);
        for (int k = 1; k <= depth; k++) {
            int y = -1 - k;
            BlockState state = k == depth && depth > 3 && b.chance(x, y, z, 0.4f) ? Blocks.AMETHYST_BLOCK.defaultBlockState()
                    : k > depth - 3 && b.chance(x, y, z, 0.5f) ? Blocks.DIORITE.defaultBlockState() : Blocks.CALCITE.defaultBlockState();
            b.set(x, y, z, state);
            if (k == depth && state.is(Blocks.AMETHYST_BLOCK) && b.chance(x, y - 1, z, 0.6f)) {
                b.set(x, y - 1, z, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.DOWN));
            }
        }
    }

    /** Die Böden der Räume: in den Kammern Ringe um ein Spiegelauge, in der Vorhalle ein Schachbrett, in der Schatzkammer das Podest. */
    private static void floor(VillageBuilder b, Room room, byte[][] grid) {
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int x = room.cx + dx;
                int z = room.cz + dz;
                if (grid[x + GRID][z + GRID] != INSIDE) {
                    continue;
                }
                int ring = Math.max(Math.abs(dx), Math.abs(dz));
                BlockState ground = switch (room) {
                    case HALL -> ring == 0 ? Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState()
                            : (dx + dz & 1) == 0 ? Blocks.CALCITE.defaultBlockState() : Blocks.POLISHED_DIORITE.defaultBlockState();
                    case TREASURE -> ring == 0 ? Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState()
                            : ring == 1 && Math.abs(dx) == Math.abs(dz) ? Blocks.GOLD_BLOCK.defaultBlockState()
                            : ring == 2 ? Blocks.QUARTZ_BRICKS.defaultBlockState() : Blocks.SMOOTH_QUARTZ.defaultBlockState();
                    default -> ring == 0 ? Blocks.AMETHYST_BLOCK.defaultBlockState()
                            : ring == 1 ? Mirrors.MIRROR_GLASS.get().defaultBlockState()
                            : ring % 2 == 0 ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : Blocks.POLISHED_DIORITE.defaultBlockState();
                };
                b.set(x, -1, z, ground);
            }
        }
    }

    /** Säulen in den Ecken (bei den achteckigen Kammern auf den Schrägen), darauf ein Endstab. */
    private static void pillars(VillageBuilder b, Room room, boolean octagon) {
        int c = HALF + 1;
        for (int[] s : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
            int x = room.cx + s[0] * c;
            int z = room.cz + s[1] * c;
            for (int y = 0; y <= ROOM_WALL; y++) {
                b.set(x, y, z, Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
            }
            b.set(x, ROOM_WALL + 1, z, Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP));
            if (octagon && room != Room.HALL && room != Room.TREASURE) {
                // auf der Schräge ein Amethyst, der leise leuchtet
                int ix = room.cx + s[0] * (HALF - 1);
                int iz = room.cz + s[1] * (HALF - 1);
                b.set(ix, 0, iz, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
            }
        }
    }

    /**
     * Die Wände der Räume wie in einem Spiegelsaal: zwischen Pfeilern aus Quarz (an den Enden und in der Mitte jeder Wand, oben ein
     * gemeißeltes Kapitell) je drei Tafeln Spiegelglas, drei hoch über dem Sockel, darüber ein Fries aus glattem Quarz. Aus diesen
     * Spiegeln treten die Spiegelbilder.
     */
    private static void walls(VillageBuilder b, byte[][] grid) {
        BlockState pillar = Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState capital = Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
        BlockState glass = Mirrors.MIRROR_GLASS.get().defaultBlockState();
        BlockState frieze = Blocks.SMOOTH_QUARTZ.defaultBlockState();
        int c = HALF + 1;
        for (Room room : Room.values()) {
            for (int t = -HALF; t <= HALF; t++) {
                for (int[] side : new int[][] {{t, -c}, {t, c}, {-c, t}, {c, t}}) {
                    int x = room.cx + side[0];
                    int z = room.cz + side[1];
                    if (grid[x + GRID][z + GRID] != WALL) {
                        continue;
                    }
                    boolean post = t % 4 == 0;
                    for (int y = 1; y <= 3; y++) {
                        b.set(x, y, z, post ? pillar : glass);
                    }
                    b.set(x, 4, z, post ? capital : frieze);
                }
            }
        }
    }

    /**
     * Über jedem Raum ein Dach aus weißem Glas (so kommt auch niemand über die Mauern in die Schatzkammer), in der Mitte hängt an
     * einer Kette ein Perlmuttlicht.
     */
    private static void ceilings(VillageBuilder b, byte[][] grid) {
        BlockState roof = Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState();
        for (Room room : Room.values()) {
            for (int dx = -HALF; dx <= HALF; dx++) {
                for (int dz = -HALF; dz <= HALF; dz++) {
                    int x = room.cx + dx;
                    int z = room.cz + dz;
                    if (grid[x + GRID][z + GRID] == INSIDE) {
                        b.set(x, ROOM_WALL, z, roof);
                    }
                }
            }
            b.set(room.cx, ROOM_WALL - 1, room.cz, Blocks.IRON_CHAIN.defaultBlockState());
            b.set(room.cx, ROOM_WALL - 2, room.cz, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
        }
    }

    /** Das Spiegeltor in der Ostwand der Schatzkammer: drei mal drei Tafeln Spiegelglas unter einem Sturz aus glattem Quarz. */
    private static void gate(VillageBuilder b) {
        BlockState glass = Mirrors.MIRROR_GLASS.get().defaultBlockState();
        for (BlockPos pos : gate()) {
            b.set(pos.getX(), pos.getY(), pos.getZ(), glass);
        }
        for (int z = -1; z <= 1; z++) {
            b.set(GATE_X, 3, z, Blocks.SMOOTH_QUARTZ.defaultBlockState());
        }
    }

    /** Rückspiegel (der der Schatzkammer auf einem Sockel), Truhen, das Podest. */
    private static void details(VillageBuilder b, boolean[] octagon) {
        mirror(b, HALL_MIRROR, Direction.NORTH);
        b.set(TREASURE_MIRROR.getX(), TREASURE_MIRROR.getY() - 1, TREASURE_MIRROR.getZ(), Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        mirror(b, TREASURE_MIRROR, Direction.EAST);
        b.set(TREASURE_CHEST.getX(), 0, TREASURE_CHEST.getZ(), Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        chest(b, TREASURE_CHEST, Direction.EAST, ModLootTables.MIRROR_TREASURE);
        chest(b, NORTH_CHEST, Direction.SOUTH, ModLootTables.MIRROR_CACHE);
        chest(b, EAST_CHEST, Direction.WEST, ModLootTables.MIRROR_CACHE);
    }

    private static void mirror(VillageBuilder b, BlockPos at, Direction facing) {
        BlockState lower = Mirrors.RETURN_MIRROR.get().defaultBlockState().setValue(MirrorBlock.FACING, facing)
                .setValue(MirrorBlock.HALF, DoubleBlockHalf.LOWER);
        b.set(at.getX(), at.getY(), at.getZ(), lower);
        b.set(at.getX(), at.getY() + 1, at.getZ(), lower.setValue(MirrorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private static void chest(VillageBuilder b, BlockPos at, Direction facing, ResourceKey<LootTable> loot) {
        b.chest(at.getX(), at.getY(), at.getZ(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), loot);
    }

    /** Schwebende Splitter ringsum: schräge Spitzen aus Spiegelglas, Kalzit und Quarz. */
    private static void shards(VillageBuilder b, Random random) {
        BlockState[] stuff = {Mirrors.MIRROR_GLASS.get().defaultBlockState(), Blocks.CALCITE.defaultBlockState(),
                Blocks.SMOOTH_QUARTZ.defaultBlockState()};
        int count = 9 + random.nextInt(5);
        for (int k = 0; k < count; k++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = 25.0 + random.nextDouble() * 9.0;
            int x = (int) Math.round(Math.cos(angle) * radius);
            int z = (int) Math.round(Math.sin(angle) * radius);
            int y = -10 + random.nextInt(24);
            int length = 2 + random.nextInt(4);
            int sx = random.nextBoolean() ? 1 : -1;
            int sz = random.nextBoolean() ? 1 : -1;
            for (int i = 0; i < length; i++) {
                BlockState state = i == 0 ? stuff[0] : stuff[random.nextInt(stuff.length)];
                b.set(x + (i % 2 == 0 ? 0 : sx), y + i, z + (i % 3 == 2 ? sz : 0), state);
            }
        }
    }

    /** Ist dieser Block (eigene Koordinaten) ein Teil des Spiegeltors? */
    public static boolean isGate(BlockPos local) {
        return local.getX() == GATE_X && Math.abs(local.getZ()) <= 1 && local.getY() >= 0 && local.getY() <= 2;
    }

    /** In welchem Raum liegt dieser Punkt (eigene Koordinaten) – oder keinem (in den Gängen)? */
    public static @org.jspecify.annotations.Nullable Room roomAt(double x, double z) {
        for (Room room : Room.values()) {
            if (room.contains(x, z)) {
                return room;
            }
        }
        return null;
    }
}
