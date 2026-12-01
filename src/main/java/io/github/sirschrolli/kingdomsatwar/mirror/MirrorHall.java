package io.github.sirschrolli.kingdomsatwar.mirror;

import io.github.sirschrolli.kingdomsatwar.block.mirror.MirrorBlock;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Mirrors;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Die Spiegelinsel (seit 3.2.2): das kleine Reich hinter einem alten Spiegel, für jeden Spiegel neu – eine Insel, die im
 * lavendelfarbenen Nichts schwebt, gut 130 Blöcke breit (mit den Splitterinseln ringsum knapp 200), darunter ein umgekehrter Berg aus
 * Kalzit, unten Amethyst, an dem Kristalle hängen. Oben ein bleicher Hain – blasses Moos, weiße Blumen, Haine aus Blasseichen –, und
 * darauf, durch weiße Wege verbunden:
 * <ul>
 * <li>der <b>Ankunftsplatz</b> im Süden, ein Halbrund aus Säulen, davor der Rückspiegel;</li>
 * <li>drei <b>Spiegelkammern</b> (Westen, Norden, Osten): kleine Säle aus Quarz – zwischen Pfeilern Tafeln aus Spiegelglas, ein
 * gläsernes Dach, in der Mitte ein Perlmuttlicht an einer Kette. Wer eine betritt, dem treten seine Spiegelbilder aus dem Glas;</li>
 * <li>in der Mitte auf einer Terrasse das <b>Schatzhaus</b> hinter dem Spiegeltor, das erst zerspringt, wenn kein Spiegelbild mehr
 * steht; darin die Schatztruhe und ein zweiter Rückspiegel;</li>
 * <li>zum Erkunden: ein stiller <b>Teich</b>, eine zerfallene <b>Säulenrunde</b>, <b>Kristallfelsen</b>, eine hohle
 * <b>Kristallgrotte</b>, der <b>Aussichtspunkt</b> am Rand und eine <b>Brücke</b> hinüber zu einer Splitterinsel – in der Grotte,
 * am Aussichtspunkt und auf der Splitterinsel liegt je eine kleine Truhe.</li>
 * </ul>
 *
 * <p>Eigene Koordinaten: Mitte des Schatzhauses bei (0, 0, 0), y = 0 ist der erste freie Block über den Böden der Bauten (der
 * Boden der Insel liegt dort bei y = −1, anderswo wellt er sich bis y = 2).
 */
public final class MirrorHall {
    /** Halbe Breite eines Raums innen (neun mal neun Blöcke). */
    public static final int HALF = 4;
    /** So hoch sind die Wände (y = 0 … 5), darüber das Glasdach. */
    static final int ROOM_WALL = 6;
    /** So weit reicht die Insel samt Splitterinseln und Splittern von der Mitte. */
    public static final int REACH = 108;
    /** Die Hauptinsel: mittlerer Halbmesser und wie weit ihr Rand schwankt. */
    static final int RADIUS = 66;
    static final int WOBBLE = 8;
    /** Der Ringweg um das Schatzhaus. */
    static final int RING = 26;

    /** Die Räume. */
    public enum Room {
        /** Der Ankunftsplatz (ohne Wände): hier kommt man an, hier steht der Rückspiegel. */
        HALL(0, 50, 0),
        /** Die Westkammer: ein Spiegelbild. */
        WEST(-46, -2, 1),
        /** Die Nordkammer: ein Spiegelbild (wenn möglich mit einer Fernwaffe). */
        NORTH(0, -46, 1),
        /** Die Ostkammer: zwei Spiegelbilder zugleich. */
        EAST(46, -2, 2),
        /** Das Schatzhaus hinter dem Spiegeltor. */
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

        /** Die Tür (beim Schatzhaus das Spiegeltor): zur Mitte der Insel hin. */
        public Direction door() {
            return switch (this) {
                case WEST -> Direction.EAST;
                case EAST -> Direction.WEST;
                default -> Direction.SOUTH;
            };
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

    /** Die Kammern mit Spiegelbildern. */
    public static final List<Room> CHAMBERS = List.of(Room.WEST, Room.NORTH, Room.EAST);
    /** Alle Bits der Kammern zusammen. */
    public static final int ALL_CHAMBERS = Room.WEST.bit() | Room.NORTH.bit() | Room.EAST.bit();

    /** Wo man ankommt: auf dem Ankunftsplatz vor dem Rückspiegel, Blick nach Norden (den Weg hinauf zum Schatzhaus). */
    public static final BlockPos ARRIVAL = new BlockPos(0, 0, 49);
    /** Der Rückspiegel des Ankunftsplatzes (untere Hälfte) – er blickt nach Norden. */
    public static final BlockPos HALL_MIRROR = new BlockPos(0, 0, 53);
    /** Der Rückspiegel des Schatzhauses (an der Nordwand auf einem Sockel – so sieht man ihn vom Tor aus über der Truhe). */
    public static final BlockPos TREASURE_MIRROR = new BlockPos(0, 1, -4);
    /** Die Schatztruhe auf ihrem Podest. */
    public static final BlockPos TREASURE_CHEST = new BlockPos(0, 1, 0);
    /** Das Spiegeltor: die Tür des Schatzhauses im Süden (z = 5, x −1 … 1, y 0 … 2). */
    public static final int GATE_Z = HALF + 1;

    /** Sehenswertes: der Teich, die Säulenrunde, die Grotte (mit ihrer Truhe), drei offene Kristallfelsen. */
    static final int[] POND = {-26, 28};
    static final int[] RUIN = {28, 28};
    public static final BlockPos GROTTO = new BlockPos(-30, 0, -30);
    public static final BlockPos GROTTO_CHEST = new BlockPos(-33, 0, -30);
    static final int[][] OUTCROPS = {{22, -26}, {-14, 40}, {50, 24}};
    /** Der Aussichtspunkt liegt im Nordosten am Rand. */
    static final double LOOKOUT_ANGLE = Math.toRadians(-45.0);
    /** Die Brücke führt auf der Höhe z = 18 nach Westen hinaus zur Splitterinsel. */
    public static final int BRIDGE_Z = 18;
    static final int ISLET_RADIUS = 7;
    /** Die übrigen Splitterinseln: Winkel (Grad), Abstand jenseits des Rands, Halbmesser, Höhe. */
    static final int[][] ISLETS = {{-30, 18, 5, 6}, {-110, 22, 6, -8}, {30, 24, 4, 3}, {75, 19, 5, -5}, {-160, 21, 4, 4}};

    private MirrorHall() {}

    /** Wo die Spiegelbilder einer Kammer aus der Wand treten (jeweils vor einem ihrer Spiegel). */
    public static List<BlockPos> spawns(Room room) {
        return switch (room) {
            case WEST -> List.of(new BlockPos(-50, 0, -4));
            case NORTH -> List.of(new BlockPos(-2, 0, -50));
            case EAST -> List.of(new BlockPos(50, 0, -4), new BlockPos(44, 0, -6));
            default -> List.of();
        };
    }

    /** Die Blöcke des Spiegeltors (eigene Koordinaten). */
    public static List<BlockPos> gate() {
        List<BlockPos> out = new ArrayList<>();
        for (int y = 0; y <= 2; y++) {
            for (int x = -1; x <= 1; x++) {
                out.add(new BlockPos(x, y, GATE_Z));
            }
        }
        return out;
    }

    /** Ist dieser Block (eigene Koordinaten) ein Teil des Spiegeltors? */
    public static boolean isGate(BlockPos local) {
        return local.getZ() == GATE_Z && Math.abs(local.getX()) <= 1 && local.getY() >= 0 && local.getY() <= 2;
    }

    /** In welchem Raum liegt dieser Punkt (eigene Koordinaten) – oder keinem (draußen auf der Insel)? */
    public static @org.jspecify.annotations.Nullable Room roomAt(double x, double z) {
        for (Room room : Room.values()) {
            if (room.contains(x, z)) {
                return room;
            }
        }
        return null;
    }

    // =====================================================================================
    // Die Gestalt der Insel
    // =====================================================================================

    /** Weiches Rauschen (0 … 1): ein Gitter aus Zufallswerten, weich überblendet. */
    static double smooth(long seed, double x, double z) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        double tx = x - x0;
        double tz = z - z0;
        tx = tx * tx * (3.0 - 2.0 * tx);
        tz = tz * tz * (3.0 - 2.0 * tz);
        double a = hash(seed, x0, z0);
        double b = hash(seed, x0 + 1, z0);
        double c = hash(seed, x0, z0 + 1);
        double d = hash(seed, x0 + 1, z0 + 1);
        return (a + (b - a) * tx) * (1.0 - tz) + (c + (d - c) * tx) * tz;
    }

    private static double hash(long seed, int x, int z) {
        long h = seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 29) * 0x94D049BB133111EBL;
        h ^= h >>> 32;
        return (h >>> 11) * 0x1.0p-53;
    }

    private static double falloff(double distance, double width) {
        return distance <= 0.0 ? 1.0 : distance >= width ? 0.0 : 1.0 - distance / width;
    }

    /** Abstand eines Punktes von einer Strecke (x0, z0) – (x1, z1). */
    private static double segment(double x, double z, double[] s) {
        double dx = s[2] - s[0];
        double dz = s[3] - s[1];
        double t = Math.max(0.0, Math.min(1.0, ((x - s[0]) * dx + (z - s[1]) * dz) / (dx * dx + dz * dz)));
        return Math.hypot(x - (s[0] + t * dx), z - (s[1] + t * dz));
    }

    /** Die Gestalt einer Insel, aus ihrem Samen: Rand, Wege, Hügel, Tiefe – und wo flach bleibt. */
    public static final class Island {
        /** Bis hierhin (in beiden Richtungen) reichen die Felder der Hauptinsel. */
        static final int SPAN = RADIUS + WOBBLE + 2;

        final long seed;
        private final double p1;
        private final double p2;
        private final double p3;
        /** Wege: x0, z0, x1, z1, halbe Breite. */
        final List<double[]> paths = new ArrayList<>();
        /** Ebene Stellen um Sehenswertes: x, z, Halbmesser. */
        final List<double[]> spots = new ArrayList<>();
        /** Der Aussichtspunkt, der Fuß der Brücke (am Rand), die Mitte der Splitterinsel dahinter. */
        public final BlockPos lookout;
        public final BlockPos bridgeFoot;
        public final BlockPos islet;
        private final int[][] tops = new int[2 * SPAN + 1][2 * SPAN + 1];
        private final boolean[][] path = new boolean[2 * SPAN + 1][2 * SPAN + 1];

        public Island(long seed) {
            this.seed = seed;
            Random random = new Random(seed ^ 0x15A7DL);
            this.p1 = random.nextDouble() * Math.PI * 2.0;
            this.p2 = random.nextDouble() * Math.PI * 2.0;
            this.p3 = random.nextDouble() * Math.PI * 2.0;
            double rl = this.radius(LOOKOUT_ANGLE) - 5.0;
            this.lookout = new BlockPos((int) Math.round(Math.cos(LOOKOUT_ANGLE) * rl), 0, (int) Math.round(Math.sin(LOOKOUT_ANGLE) * rl));
            // die Brücke: dort, wo die Höhe z = BRIDGE_Z den Rand im Westen schneidet
            int edge = -20;
            while (edge > -SPAN && this.inside(edge - 0.5, BRIDGE_Z + 0.5)) {
                edge--;
            }
            this.bridgeFoot = new BlockPos(edge + 3, 0, BRIDGE_Z);
            this.islet = new BlockPos(edge - 20, 0, BRIDGE_Z);
            // die Wege: vom Ankunftsplatz zum Tor, vom Ring zu den drei Kammern, schmale Pfade zu Aussicht, Brücke und Grotte
            this.paths.add(new double[] {0, 45, 0, 9, 1.5});
            this.paths.add(new double[] {-24, -2, -40, -2, 1.5});
            this.paths.add(new double[] {0, -24, 0, -40, 1.5});
            this.paths.add(new double[] {24, -2, 40, -2, 1.5});
            double ring = RING - 0.5;
            this.paths.add(new double[] {Math.cos(LOOKOUT_ANGLE) * ring, Math.sin(LOOKOUT_ANGLE) * ring, this.lookout.getX(), this.lookout.getZ(), 0.9});
            this.paths.add(new double[] {-23.9, 10.2, this.bridgeFoot.getX(), BRIDGE_Z, 0.9});
            this.paths.add(new double[] {-20.0, -16.6, GROTTO.getX() + 6.0, GROTTO.getZ(), 0.9});
            this.spots.add(new double[] {Room.HALL.cx, Room.HALL.cz, 7});
            this.spots.add(new double[] {POND[0], POND[1], 6});
            this.spots.add(new double[] {RUIN[0], RUIN[1], 7});
            this.spots.add(new double[] {GROTTO.getX(), GROTTO.getZ(), 7});
            for (int[] o : OUTCROPS) {
                this.spots.add(new double[] {o[0], o[1], 4});
            }
            this.spots.add(new double[] {this.lookout.getX(), this.lookout.getZ(), 5});
            this.spots.add(new double[] {this.bridgeFoot.getX(), BRIDGE_Z, 4});
            for (int x = -SPAN; x <= SPAN; x++) {
                for (int z = -SPAN; z <= SPAN; z++) {
                    this.path[x + SPAN][z + SPAN] = this.onPath(x + 0.5, z + 0.5);
                    this.tops[x + SPAN][z + SPAN] = this.computeTop(x, z);
                }
            }
        }

        /** Der Halbmesser der Hauptinsel in dieser Richtung (Winkel wie {@code atan2(z, x)}). */
        public double radius(double angle) {
            return RADIUS + WOBBLE * (0.55 * Math.sin(3.0 * angle + this.p1) + 0.3 * Math.sin(5.0 * angle + this.p2)
                    + 0.15 * Math.sin(8.0 * angle + this.p3));
        }

        public double edge(double x, double z) {
            return this.radius(Math.atan2(z, x));
        }

        public boolean inside(double x, double z) {
            return Math.hypot(x, z) < this.edge(x, z);
        }

        /** Wie flach es hier bleibt (1 = ganz eben: Bauten, Wege, Sehenswertes). */
        public double flat(double x, double z) {
            double f = 0.0;
            for (Room room : Room.values()) {
                if (room == Room.HALL) {
                    continue;
                }
                int half = room == Room.TREASURE ? 9 : HALF + 3;
                f = Math.max(f, falloff(Math.max(Math.abs(x - room.cx - 0.5), Math.abs(z - room.cz - 0.5)) - half, 4.0));
            }
            for (double[] s : this.spots) {
                f = Math.max(f, falloff(Math.hypot(x - s[0] - 0.5, z - s[1] - 0.5) - s[2], 4.0));
            }
            for (double[] p : this.paths) {
                f = Math.max(f, falloff(segment(x, z, p) - p[4] - 1.0, 3.0));
            }
            f = Math.max(f, falloff(Math.abs(Math.hypot(x, z) - RING) - 2.5, 3.0));
            return f;
        }

        private boolean onPath(double x, double z) {
            if (Math.abs(Math.hypot(x, z) - RING) <= 1.5) {
                return true;
            }
            for (double[] p : this.paths) {
                if (segment(x, z, p) <= p[4]) {
                    return true;
                }
            }
            return false;
        }

        /** Liegt hier ein Weg? */
        public boolean path(int x, int z) {
            return Math.abs(x) <= SPAN && Math.abs(z) <= SPAN && this.path[x + SPAN][z + SPAN];
        }

        private int computeTop(int x, int z) {
            double cx = x + 0.5;
            double cz = z + 0.5;
            double flat = this.flat(cx, cz);
            double hill = 3.4 * Math.max(0.0, Math.min(1.0, (smooth(this.seed, cx / 13.0, cz / 13.0) - 0.38) / 0.62))
                    + 1.2 * (smooth(this.seed + 1, cx / 6.0, cz / 6.0) - 0.5);
            double r = Math.hypot(cx, cz) / this.edge(cx, cz);
            double drop = r > 0.88 ? -2.0 * Math.min(1.0, (r - 0.88) / 0.12) : 0.0;
            return -1 + (int) Math.round((hill + drop) * (1.0 - flat));
        }

        /** Der oberste Block des Bodens (eigene Koordinaten). */
        public int top(int x, int z) {
            return Math.abs(x) <= SPAN && Math.abs(z) <= SPAN ? this.tops[x + SPAN][z + SPAN] : -1;
        }

        /** Wie tief die Insel unter diesem Punkt reicht: zur Mitte wie ein umgekehrter Berg. */
        public int depth(int x, int z) {
            double cx = x + 0.5;
            double cz = z + 0.5;
            double r = Math.hypot(cx, cz) / this.edge(cx, cz);
            return Math.max(2, 3 + (int) Math.round(30.0 * Math.pow(Math.max(0.0, 1.0 - r), 1.6)
                    + 4.0 * (smooth(this.seed + 2, cx / 9.0, cz / 9.0) - 0.5)));
        }

        /** Die Mitte einer der übrigen Splitterinseln (Index in {@link #ISLETS}). */
        BlockPos islet(int index) {
            int[] s = ISLETS[index];
            double a = Math.toRadians(s[0]);
            double d = this.radius(a) + s[1];
            return new BlockPos((int) Math.round(Math.cos(a) * d), s[3], (int) Math.round(Math.sin(a) * d));
        }
    }

    // =====================================================================================
    // Der Bau
    // =====================================================================================

    /** Baut die Insel (ohne Bäume und Bewuchs, siehe {@link #grow}) in eigenen Koordinaten. */
    public static void build(VillageBuilder b, long seed) {
        Island island = new Island(seed);
        Random random = new Random(seed ^ 0x5350494547L);
        boolean[] octagon = new boolean[Room.values().length];
        for (Room room : CHAMBERS) {
            octagon[room.ordinal()] = random.nextBoolean();
        }
        ground(b, island);
        for (int i = 0; i < ISLETS.length; i++) {
            BlockPos c = island.islet(i);
            islet(b, c.getX(), c.getY(), c.getZ(), ISLETS[i][2], seed + i);
        }
        islet(b, island.islet.getX(), 0, island.islet.getZ(), ISLET_RADIUS, seed + 17);
        bridge(b, island);
        plaza(b);
        terrace(b);
        for (Room room : Room.values()) {
            if (room != Room.HALL) {
                pavilion(b, room, octagon[room.ordinal()]);
            }
        }
        treasure(b);
        pond(b);
        ruin(b);
        grotto(b);
        for (int[] o : OUTCROPS) {
            outcrop(b, o[0], o[1]);
        }
        lookout(b, island);
        shards(b, island, random);
    }

    /** Der Boden: blasses Moos (auf den Wegen weißer Kies), darunter Erde und Kalzit, unten Diorit, Tuff und Amethyst. */
    private static void ground(VillageBuilder b, Island island) {
        BlockState moss = Blocks.PALE_MOSS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState calcite = Blocks.CALCITE.defaultBlockState();
        for (int x = -Island.SPAN; x <= Island.SPAN; x++) {
            for (int z = -Island.SPAN; z <= Island.SPAN; z++) {
                if (!island.inside(x + 0.5, z + 0.5)) {
                    continue;
                }
                int top = island.top(x, z);
                int bottom = top - island.depth(x, z);
                boolean path = island.path(x, z);
                for (int y = bottom; y <= top; y++) {
                    BlockState state;
                    if (y == top) {
                        state = path ? gravel(b, x, z) : moss;
                    } else if (y == top - 1 && !path) {
                        state = dirt;
                    } else if (y <= bottom + 2 && b.chance(x, y, z, 0.5f)) {
                        state = b.noise(x, y + 7, z) < 0.5f ? Blocks.DIORITE.defaultBlockState() : Blocks.TUFF.defaultBlockState();
                    } else {
                        state = calcite;
                    }
                    if (y == bottom && top - bottom > 6 && b.chance(x, y, z, 0.35f)) {
                        state = Blocks.AMETHYST_BLOCK.defaultBlockState();
                    }
                    b.set(x, y, z, state);
                }
                if (top - bottom > 6 && b.get(x, bottom, z).is(Blocks.AMETHYST_BLOCK) && b.chance(x, bottom - 1, z, 0.55f)) {
                    b.set(x, bottom - 1, z, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.DOWN));
                }
            }
        }
    }

    /** Ein Block weißer Kies für die Wege: Kalzit, polierter Diorit, Diorit. */
    private static BlockState gravel(VillageBuilder b, int x, int z) {
        float n = b.noise(x, -50, z);
        return n < 0.6f ? Blocks.CALCITE.defaultBlockState() : n < 0.85f ? Blocks.POLISHED_DIORITE.defaultBlockState()
                : Blocks.DIORITE.defaultBlockState();
    }

    /** Eine Splitterinsel: rund, oben Moos, unten spitz mit Amethyst. */
    private static void islet(VillageBuilder b, int cx, int cy, int cz, int radius, long seed) {
        for (int dx = -radius - 2; dx <= radius + 2; dx++) {
            for (int dz = -radius - 2; dz <= radius + 2; dz++) {
                double d = Math.hypot(dx, dz) + (smooth(seed, (cx + dx) / 3.0, (cz + dz) / 3.0) - 0.5) * 2.0;
                if (d > radius) {
                    continue;
                }
                double t = 1.0 - d / radius;
                int top = cy - 1;
                int bottom = cy - 2 - (int) Math.round(radius * 1.7 * Math.pow(t, 1.3));
                for (int y = bottom; y <= top; y++) {
                    BlockState state = y == top ? Blocks.PALE_MOSS_BLOCK.defaultBlockState() : y == top - 1 ? Blocks.DIRT.defaultBlockState()
                            : y == bottom && b.chance(cx + dx, y, cz + dz, 0.4f) ? Blocks.AMETHYST_BLOCK.defaultBlockState()
                            : Blocks.CALCITE.defaultBlockState();
                    b.set(cx + dx, y, cz + dz, state);
                }
            }
        }
    }

    /**
     * Die Brücke zur Splitterinsel im Westen: drei Blöcke breit aus glatten Quarzstufen, an den Seiten ein Geländer aus weißen
     * Glasscheiben, alle vier Blöcke ein Pfosten mit Endstab. Drüben eine Bank, ein Spiegelsplitter als Wegzeichen und eine Truhe.
     */
    private static void bridge(VillageBuilder b, Island island) {
        int z = BRIDGE_Z;
        int from = island.bridgeFoot.getX() + 1;
        int to = island.islet.getX() + ISLET_RADIUS - 2;
        BlockState slab = VillageBuilder.slab(Blocks.SMOOTH_QUARTZ_SLAB, SlabType.TOP);
        BlockState pane = Blocks.STAINED_GLASS_PANE.pick(DyeColor.WHITE).defaultBlockState();
        for (int x = from; x >= to; x--) {
            for (int w = -1; w <= 1; w++) {
                if (b.get(x, -1, z + w).isAir()) {
                    b.set(x, -1, z + w, slab);
                }
            }
            boolean post = (from - x) % 4 == 0;
            for (int w : new int[] {-2, 2}) {
                if (b.get(x, -1, z + w).isAir()) {
                    b.set(x, -1, z + w, slab);
                }
                if (post) {
                    b.set(x, 0, z + w, Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
                    b.set(x, 1, z + w, Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP));
                } else {
                    b.set(x, 0, z + w, pane);
                }
            }
        }
        // drüben: eine Bank mit Blick zurück, ein Splitter aus Spiegelglas, die Truhe
        int ix = island.islet.getX();
        b.set(ix - 2, 0, z - 2, VillageBuilder.stairs(Blocks.QUARTZ_STAIRS, Direction.WEST, Half.BOTTOM));
        b.set(ix - 2, 0, z - 1, VillageBuilder.stairs(Blocks.QUARTZ_STAIRS, Direction.WEST, Half.BOTTOM));
        for (int y = 0; y <= 2; y++) {
            b.set(ix - 3, y, z + 2, y == 2 ? Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP)
                    : Mirrors.MIRROR_GLASS.get().defaultBlockState());
        }
        chest(b, new BlockPos(ix - 4, 0, z), Direction.EAST, ModLootTables.MIRROR_CACHE);
    }

    /** Der Ankunftsplatz: ein runder Platz aus Kalzit und poliertem Diorit, hinten ein Halbrund aus Säulen, davor der Rückspiegel. */
    private static void plaza(VillageBuilder b) {
        int cx = Room.HALL.cx;
        int cz = Room.HALL.cz;
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > 5.6) {
                    continue;
                }
                BlockState floor = d < 1.5 ? Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState()
                        : ((int) d) % 2 == 0 ? Blocks.POLISHED_DIORITE.defaultBlockState() : Blocks.CALCITE.defaultBlockState();
                b.set(cx + dx, -1, cz + dz, floor);
                b.set(cx + dx, -2, cz + dz, Blocks.CALCITE.defaultBlockState());
            }
        }
        for (int a = 0; a <= 180; a += 30) {
            double r = Math.toRadians(a);
            int x = cx + (int) Math.round(Math.cos(r) * 6.0);
            int z = cz + (int) Math.round(Math.sin(r) * 6.0);
            int height = a == 90 ? 4 : a % 60 == 0 ? 3 : 2;
            b.set(x, -1, z, Blocks.QUARTZ_BRICKS.defaultBlockState());
            for (int y = 0; y < height; y++) {
                b.set(x, y, z, Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
            }
            b.set(x, height, z, Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP));
        }
        for (int s : new int[] {-1, 1}) {
            b.set(cx + 4 * s, 0, cz + 1, VillageBuilder.stairs(Blocks.QUARTZ_STAIRS, Direction.SOUTH, Half.BOTTOM));
            b.set(cx + 4 * s, 0, cz + 2, VillageBuilder.stairs(Blocks.QUARTZ_STAIRS, Direction.SOUTH, Half.BOTTOM));
        }
        mirror(b, HALL_MIRROR, Direction.NORTH);
    }

    /** Die Terrasse um das Schatzhaus: glatter Quarz mit einem Rand aus Quarzziegeln, an den Ecken vier Obelisken mit Endstäben. */
    private static void terrace(VillageBuilder b) {
        for (int x = -9; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z));
                if (ring <= HALF + 1) {
                    continue;
                }
                b.set(x, -1, z, ring == 9 ? Blocks.QUARTZ_BRICKS.defaultBlockState() : Blocks.SMOOTH_QUARTZ.defaultBlockState());
                b.set(x, -2, z, Blocks.CALCITE.defaultBlockState());
            }
        }
        for (int[] s : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
            int x = s[0] * 8;
            int z = s[1] * 8;
            b.set(x, 0, z, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
            for (int y = 1; y <= 3; y++) {
                b.set(x, y, z, Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
            }
            b.set(x, 4, z, Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP));
        }
    }

    /**
     * Eine Kammer (oder das Schatzhaus): neun mal neun Blöcke innen, die Wände wie in einem Spiegelsaal – zwischen Pfeilern aus Quarz
     * (an den Enden und in der Mitte jeder Wand, oben ein gemeißeltes Kapitell) je drei Tafeln Spiegelglas, darüber ein Fries –, ein
     * Dach aus weißem Glas, in der Mitte ein Perlmuttlicht an einer Kette, an den Ecken Säulen mit Endstäben. Manche Kammern sind
     * achteckig (mit einem Amethyst am Fuß jeder Schräge). Die Tür blickt zur Mitte der Insel; beim Schatzhaus ist sie das Spiegeltor.
     */
    private static void pavilion(VillageBuilder b, Room room, boolean octagon) {
        int c = HALF + 1;
        BlockState quartz = Blocks.QUARTZ_BRICKS.defaultBlockState();
        BlockState pillar = Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState glass = Mirrors.MIRROR_GLASS.get().defaultBlockState();
        BlockState roof = Blocks.STAINED_GLASS.pick(DyeColor.WHITE).defaultBlockState();
        BlockState slab = VillageBuilder.slab(Blocks.SMOOTH_QUARTZ_SLAB, SlabType.BOTTOM);
        for (int dx = -c; dx <= c; dx++) {
            for (int dz = -c; dz <= c; dz++) {
                int x = room.cx + dx;
                int z = room.cz + dz;
                boolean ring = Math.abs(dx) == c || Math.abs(dz) == c;
                boolean corner = octagon && !ring && Math.abs(dx) + Math.abs(dz) >= 2 * HALF - 1;
                b.set(x, -2, z, Blocks.CALCITE.defaultBlockState());
                if (ring || corner) {
                    b.set(x, -1, z, quartz);
                    for (int y = 0; y < ROOM_WALL; y++) {
                        b.set(x, y, z, y == 0 ? Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState() : quartz);
                    }
                    b.set(x, ROOM_WALL, z, slab);
                } else {
                    b.set(x, -1, z, floor(room, dx, dz));
                    for (int y = 0; y < ROOM_WALL; y++) {
                        b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                    b.set(x, ROOM_WALL, z, roof);
                }
            }
        }
        // die Wände: Pfeiler und Spiegel im Wechsel
        for (int t = -HALF; t <= HALF; t++) {
            for (int[] side : new int[][] {{t, -c}, {t, c}, {-c, t}, {c, t}}) {
                boolean post = t % 4 == 0;
                for (int y = 1; y <= 3; y++) {
                    b.set(room.cx + side[0], y, room.cz + side[1], post ? pillar : glass);
                }
                b.set(room.cx + side[0], 4, room.cz + side[1], post ? Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState()
                        : Blocks.SMOOTH_QUARTZ.defaultBlockState());
            }
        }
        // die Säulen an den Ecken
        for (int[] s : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
            int x = room.cx + s[0] * c;
            int z = room.cz + s[1] * c;
            for (int y = 0; y <= ROOM_WALL; y++) {
                b.set(x, y, z, pillar);
            }
            b.set(x, ROOM_WALL + 1, z, Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP));
            if (octagon) {
                b.set(room.cx + s[0] * (HALF - 1), 0, room.cz + s[1] * (HALF - 1),
                        Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
            }
        }
        // die Tür (oder das Spiegeltor) zur Mitte der Insel, darüber ein Sturz; davor eine Schwelle
        Direction door = room.door();
        for (int t = -1; t <= 1; t++) {
            int x = room.cx + door.getStepX() * c + (door.getAxis() == Direction.Axis.Z ? t : 0);
            int z = room.cz + door.getStepZ() * c + (door.getAxis() == Direction.Axis.X ? t : 0);
            for (int y = 0; y <= 2; y++) {
                b.set(x, y, z, room == Room.TREASURE ? glass : Blocks.AIR.defaultBlockState());
            }
            b.set(x, 3, z, Blocks.SMOOTH_QUARTZ.defaultBlockState());
            b.set(x, -1, z, Blocks.POLISHED_DIORITE.defaultBlockState());
        }
        // das Perlmuttlicht an seiner Kette
        b.set(room.cx, ROOM_WALL - 1, room.cz, Blocks.IRON_CHAIN.defaultBlockState());
        b.set(room.cx, ROOM_WALL - 2, room.cz, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
    }

    /** Die Böden: in den Kammern Ringe um ein Spiegelauge, im Schatzhaus Gold an den Ecken des Podests. */
    private static BlockState floor(Room room, int dx, int dz) {
        int ring = Math.max(Math.abs(dx), Math.abs(dz));
        if (room == Room.TREASURE) {
            return ring == 0 ? Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState()
                    : ring == 1 && Math.abs(dx) == Math.abs(dz) ? Blocks.GOLD_BLOCK.defaultBlockState()
                    : ring == 2 ? Blocks.QUARTZ_BRICKS.defaultBlockState() : Blocks.SMOOTH_QUARTZ.defaultBlockState();
        }
        return ring == 0 ? Blocks.AMETHYST_BLOCK.defaultBlockState()
                : ring == 1 ? Mirrors.MIRROR_GLASS.get().defaultBlockState()
                : ring % 2 == 0 ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : Blocks.POLISHED_DIORITE.defaultBlockState();
    }

    /** Im Schatzhaus: die Truhe auf ihrem Podest, dahinter auf einem Sockel der Rückspiegel. */
    private static void treasure(VillageBuilder b) {
        b.set(TREASURE_CHEST.getX(), 0, TREASURE_CHEST.getZ(), Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        chest(b, TREASURE_CHEST, Direction.SOUTH, ModLootTables.MIRROR_TREASURE);
        b.set(TREASURE_MIRROR.getX(), TREASURE_MIRROR.getY() - 1, TREASURE_MIRROR.getZ(), Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        mirror(b, TREASURE_MIRROR, Direction.SOUTH);
    }

    /** Der stille Teich: zwei Blöcke tief, ein Rand aus Kalzit, an dem kleine Amethyste wachsen. */
    private static void pond(VillageBuilder b) {
        int cx = POND[0];
        int cz = POND[1];
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                double d = Math.hypot(dx, dz) + (b.noise(cx + dx, -60, cz + dz) - 0.5) * 0.9;
                if (d <= 3.6) {
                    b.set(cx + dx, -3, cz + dz, Blocks.CALCITE.defaultBlockState());
                    b.set(cx + dx, -2, cz + dz, Blocks.WATER.defaultBlockState());
                    b.set(cx + dx, -1, cz + dz, Blocks.WATER.defaultBlockState());
                } else if (d <= 4.7) {
                    b.set(cx + dx, -2, cz + dz, Blocks.CALCITE.defaultBlockState());
                    b.set(cx + dx, -1, cz + dz, Blocks.CALCITE.defaultBlockState());
                    if (b.chance(cx + dx, 0, cz + dz, 0.18f)) {
                        b.set(cx + dx, 0, cz + dz, Blocks.SMALL_AMETHYST_BUD.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
                    }
                }
            }
        }
    }

    /**
     * Die zerfallene Säulenrunde: sieben Säulen im Halbrund (offen zur Mitte der Insel), manche ganz, manche nur Stümpfe, ein Stück
     * Gebälk am Boden, in der Mitte auf einem Sockel ein Splitter aus Spiegelglas.
     */
    private static void ruin(VillageBuilder b) {
        int cx = RUIN[0];
        int cz = RUIN[1];
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double d = Math.hypot(dx, dz);
                if (d <= 4.6 && b.chance(cx + dx, -1, cz + dz, 0.7f)) {
                    b.set(cx + dx, -1, cz + dz, b.chance(cx + dx, -2, cz + dz, 0.4f) ? Blocks.SMOOTH_QUARTZ.defaultBlockState()
                            : Blocks.QUARTZ_BRICKS.defaultBlockState());
                }
            }
        }
        int[] heights = {4, 2, 1, 4, 3, 1, 2};
        for (int i = 0; i < heights.length; i++) {
            double a = Math.toRadians(-45 + i * 30);
            int x = cx + (int) Math.round(Math.cos(a) * 5.0);
            int z = cz + (int) Math.round(Math.sin(a) * 5.0);
            b.set(x, -1, z, Blocks.QUARTZ_BRICKS.defaultBlockState());
            for (int y = 0; y < heights[i]; y++) {
                b.set(x, y, z, y == heights[i] - 1 && heights[i] >= 4 ? Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState()
                        : Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
            }
        }
        b.set(cx - 1, 0, cz + 3, VillageBuilder.stairs(Blocks.QUARTZ_STAIRS, Direction.EAST, Half.BOTTOM));
        b.set(cx, 0, cz + 3, VillageBuilder.slab(Blocks.QUARTZ_SLAB, SlabType.BOTTOM));
        b.set(cx, 0, cz, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        b.set(cx, 1, cz, Mirrors.MIRROR_GLASS.get().defaultBlockState());
        b.set(cx, 2, cz, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
    }

    /**
     * Die Kristallgrotte: eine hohle Kuppel aus Kalzit und Amethyst, der Eingang im Osten; innen leuchten Kristalle an Boden und
     * Decke, hinten steht eine Truhe.
     */
    private static void grotto(VillageBuilder b) {
        int cx = GROTTO.getX();
        int cz = GROTTO.getZ();
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                for (int dy = 0; dy <= 6; dy++) {
                    double d = Math.sqrt(dx * dx + (dy * 1.2) * (dy * 1.2) + dz * dz) + (b.noise(cx + dx, dy + 70, cz + dz) - 0.5) * 0.8;
                    if (d > 5.4) {
                        continue;
                    }
                    boolean door = dx >= 3 && Math.abs(dz) <= 1 && dy <= 2;
                    if (d <= 3.8 || door) {
                        b.set(cx + dx, dy, cz + dz, Blocks.AIR.defaultBlockState());
                    } else {
                        b.set(cx + dx, dy, cz + dz, b.chance(cx + dx, dy, cz + dz, 0.3f) ? Blocks.AMETHYST_BLOCK.defaultBlockState()
                                : Blocks.CALCITE.defaultBlockState());
                    }
                }
                if (Math.hypot(dx, dz) <= 5.0) {
                    b.set(cx + dx, -1, cz + dz, b.chance(cx + dx, -1, cz + dz, 0.25f) ? Blocks.AMETHYST_BLOCK.defaultBlockState()
                            : Blocks.CALCITE.defaultBlockState());
                }
            }
        }
        // Kristalle: an der Decke hängend, am Boden stehend
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                for (int dy = 1; dy <= 5; dy++) {
                    if (b.get(x, dy, z).isAir() && !b.get(x, dy + 1, z).isAir() && b.chance(x, dy, z, 0.3f)) {
                        b.set(x, dy, z, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.DOWN));
                        break;
                    }
                }
                if (Math.abs(dx) + Math.abs(dz) >= 3 && dx < 2 && b.chance(x, 0, z, 0.22f)) {
                    b.set(x, 0, z, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
                }
            }
        }
        chest(b, GROTTO_CHEST, Direction.EAST, ModLootTables.MIRROR_CACHE);
    }

    /** Ein Kristallfelsen: ein Hügel aus Kalzit, aus dem Amethyst bricht, Kristalle obenauf, kleine Knospen ringsum. */
    private static void outcrop(VillageBuilder b, int cx, int cz) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                double d = Math.hypot(dx, dz);
                int h = (int) Math.round(3.3 - d * 0.95 + (b.noise(cx + dx, 80, cz + dz) - 0.5) * 1.2);
                for (int y = 0; y < h; y++) {
                    b.set(cx + dx, y, cz + dz, d < 1.6 || b.chance(cx + dx, y, cz + dz, 0.3f) ? Blocks.AMETHYST_BLOCK.defaultBlockState()
                            : Blocks.CALCITE.defaultBlockState());
                }
                if (h > 0 && b.chance(cx + dx, h, cz + dz, 0.45f)) {
                    b.set(cx + dx, h, cz + dz, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
                } else if (h <= 0 && d < 4.2 && b.chance(cx + dx, 0, cz + dz, 0.25f)) {
                    b.set(cx + dx, 0, cz + dz, Blocks.SMALL_AMETHYST_BUD.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
                }
            }
        }
    }

    /**
     * Der Aussichtspunkt am Rand im Nordosten: ein runder Platz, zum Nichts hin ein Geländer aus weißen Glasscheiben, eine Bank mit
     * Blick hinaus, eine Säule mit Endstab und eine Truhe.
     */
    private static void lookout(VillageBuilder b, Island island) {
        int cx = island.lookout.getX();
        int cz = island.lookout.getZ();
        double ox = Math.cos(LOOKOUT_ANGLE);
        double oz = Math.sin(LOOKOUT_ANGLE);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > 3.6) {
                    continue;
                }
                b.set(cx + dx, -1, cz + dz, d < 1.5 ? Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState()
                        : (dx + dz & 1) == 0 ? Blocks.POLISHED_DIORITE.defaultBlockState() : Blocks.CALCITE.defaultBlockState());
                for (int y = -2; y >= -4; y--) {
                    b.set(cx + dx, y, cz + dz, Blocks.CALCITE.defaultBlockState());
                }
                // das Geländer auf der äußeren Hälfte
                if (d > 2.6 && dx * ox + dz * oz > 0.8) {
                    b.set(cx + dx, 0, cz + dz, Blocks.STAINED_GLASS_PANE.pick(DyeColor.WHITE).defaultBlockState());
                }
            }
        }
        // die Bank mit Blick hinaus (die Lehne zur Insel)
        Direction out = Math.abs(ox) > Math.abs(oz) ? (ox > 0 ? Direction.EAST : Direction.WEST) : (oz > 0 ? Direction.SOUTH : Direction.NORTH);
        Direction side = out.getClockWise();
        for (int k = 0; k <= 1; k++) {
            b.set(cx + side.getStepX() * k, 0, cz + side.getStepZ() * k, VillageBuilder.stairs(Blocks.QUARTZ_STAIRS, out.getOpposite(), Half.BOTTOM));
        }
        int px = cx - side.getStepX() * 2 - out.getStepX();
        int pz = cz - side.getStepZ() * 2 - out.getStepZ();
        for (int y = 0; y <= 2; y++) {
            b.set(px, y, pz, Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
        }
        b.set(px, 3, pz, Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP));
        chest(b, new BlockPos(cx + side.getStepX() * 2 - out.getStepX(), 0, cz + side.getStepZ() * 2 - out.getStepZ()), out,
                ModLootTables.MIRROR_CACHE);
    }

    /** Schwebende Splitter ringsum: schräge Spitzen aus Spiegelglas, Kalzit und Quarz (nicht in den Splitterinseln). */
    private static void shards(VillageBuilder b, Island island, Random random) {
        BlockState[] stuff = {Mirrors.MIRROR_GLASS.get().defaultBlockState(), Blocks.CALCITE.defaultBlockState(),
                Blocks.SMOOTH_QUARTZ.defaultBlockState()};
        int count = 16 + random.nextInt(8);
        for (int k = 0; k < count; k++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = island.radius(angle) + 6.0 + random.nextDouble() * 30.0;
            int x = (int) Math.round(Math.cos(angle) * radius);
            int z = (int) Math.round(Math.sin(angle) * radius);
            int y = -16 + random.nextInt(34);
            boolean near = Math.hypot(x - island.islet.getX(), z - island.islet.getZ()) < ISLET_RADIUS + 5 || Math.abs(z - BRIDGE_Z) < 5 && x < 0;
            for (int i = 0; i < ISLETS.length && !near; i++) {
                BlockPos c = island.islet(i);
                near = Math.hypot(x - c.getX(), z - c.getZ()) < ISLETS[i][2] + 5;
            }
            if (near || Math.abs(x) > REACH - 4 || Math.abs(z) > REACH - 4) {
                continue;
            }
            int length = 2 + random.nextInt(5);
            int sx = random.nextBoolean() ? 1 : -1;
            int sz = random.nextBoolean() ? 1 : -1;
            for (int i = 0; i < length; i++) {
                BlockState state = i == 0 ? stuff[0] : stuff[random.nextInt(stuff.length)];
                b.set(x + (i % 2 == 0 ? 0 : sx), y + i, z + (i % 3 == 2 ? sz : 0), state);
            }
        }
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

    // =====================================================================================
    // Der Hain
    // =====================================================================================

    /**
     * Nach dem Bau (in der Welt, darum mit {@code level}): Blasseichen in Hainen – nicht auf Wegen, Plätzen und Bauten, eine auf jeder
     * großen Splitterinsel –, dann auf dem Moos Moosteppiche, weiße Blumen und Gras. Gibt zurück, wie viele Bäume wuchsen.
     */
    public static int grow(ServerLevel level, VillageBuilder b, long seed) {
        Island island = new Island(seed);
        var tree = level.registryAccess().lookupOrThrow(Registries.FEATURE)
                .getOrThrow(net.minecraft.data.worldgen.features.TreeFeatures.PALE_OAK).value();
        var generator = level.getChunkSource().getGenerator();
        RandomSource random = RandomSource.create(seed ^ 0x7EE5L);
        int grown = 0;
        int span = Island.SPAN;
        for (int gx = -span; gx <= span; gx += 7) {
            for (int gz = -span; gz <= span; gz += 7) {
                int x = gx + random.nextInt(5) - 2;
                int z = gz + random.nextInt(5) - 2;
                if (Math.hypot(x + 1, z + 1) > island.edge(x + 1, z + 1) - 7.0 || island.flat(x + 0.5, z + 0.5) > 0.0
                        || island.flat(x + 1.5, z + 1.5) > 0.0 || smooth(seed + 3, x / 20.0, z / 20.0) < 0.4 || random.nextFloat() > 0.75f) {
                    continue;
                }
                int top = island.top(x, z);
                if (!b.get(x, top, z).is(Blocks.PALE_MOSS_BLOCK) || !b.get(x, top + 1, z).isAir()) {
                    continue;
                }
                if (tree.place(level, generator, random, b.world(x, top + 1, z))) {
                    grown++;
                }
            }
        }
        for (int i = 0; i < ISLETS.length; i++) {
            if (ISLETS[i][2] >= 5) {
                BlockPos c = island.islet(i);
                if (tree.place(level, generator, random, b.world(c.getX(), c.getY() + 1, c.getZ()))) {
                    grown++;
                }
            }
        }
        // der Bewuchs: Moosteppich, weiße Blumen, Gras
        BlockState[] flowers = {Blocks.WHITE_TULIP.defaultBlockState(), Blocks.LILY_OF_THE_VALLEY.defaultBlockState(),
                Blocks.AZURE_BLUET.defaultBlockState(), Blocks.OXEYE_DAISY.defaultBlockState()};
        for (int x = -span; x <= span; x++) {
            for (int z = -span; z <= span; z++) {
                if (!island.inside(x + 0.5, z + 0.5)) {
                    continue;
                }
                int top = island.top(x, z);
                if (!b.get(x, top, z).is(Blocks.PALE_MOSS_BLOCK) || !b.get(x, top + 1, z).isAir()) {
                    continue;
                }
                float n = b.noise(x, top + 1, z);
                if (n < 0.2f) {
                    b.set(x, top + 1, z, Blocks.PALE_MOSS_CARPET.defaultBlockState());
                } else if (n < 0.255f) {
                    b.set(x, top + 1, z, flowers[Math.floorMod(x * 7 + z * 13, flowers.length)]);
                } else if (n < 0.32f) {
                    b.set(x, top + 1, z, Blocks.SHORT_GRASS.defaultBlockState());
                }
            }
        }
        return grown;
    }
}
