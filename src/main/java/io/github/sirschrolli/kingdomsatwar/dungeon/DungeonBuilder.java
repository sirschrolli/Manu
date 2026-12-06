package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Link;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Secrets;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * Baut einen Dungeon nach seinem Grundriss (seit 3.2.5, {@link DungeonPlan}) in die Welt seiner Art – Ebene für Ebene: die oberste,
 * wenn der erste hineingeht, jede weitere, sobald der Wächter der Ebene darüber fällt (so stockt das Spiel nie lange). Zuerst jeder
 * Raum als Kasten aus dem Stein des Dungeons – Boden, Mauern, Decke, innen ein Gesims und Wandpfeiler –, dann die Durchgänge
 * (Bögen, die Tore der Wächterhallen, die Gitter dahinter, Geheimtüren), die Wendeltreppe von der Ebene darüber und zuletzt die
 * Einrichtung jedes Raums ({@link DungeonFurnisher}).
 */
public final class DungeonBuilder {
    static final int CELL = DungeonRealm.CELL;
    /** Die Runde einer Wendeltreppe um den Pfeiler (Versatz zur Mitte des Felds). */
    static final int[][] SPIRAL = {{1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}};

    final ServerLevel level;
    final DungeonPlan plan;
    final DungeonStyle style;
    final DungeonTheme theme;
    final int index;
    final VillageBuilder b;
    final RandomSource random;
    final DungeonBane bane;
    final long seed;

    private DungeonBuilder(ServerLevel level, DungeonPlan plan, DungeonTheme theme, int index, VillageBuilder b, long seed, int floor,
            @Nullable DungeonBane bane) {
        this.level = level;
        this.plan = plan;
        this.theme = theme;
        this.style = DungeonStyle.of(theme, seed);
        this.index = index;
        this.b = b;
        this.seed = seed;
        this.random = RandomSource.create(seed ^ 0x6A11L ^ floor * 0x9E3779B9L);
        this.bane = bane != null ? bane : DungeonBane.CAT_EYES;
    }

    /** Baut die Ebene {@code floor} des Dungeons mit dieser Nummer (unter diesem Fluch oder Segen). */
    public static void buildFloor(ServerLevel level, DungeonTheme theme, int index, long seed, @Nullable DungeonBane bane, int floor) {
        long started = System.currentTimeMillis();
        DungeonPlan plan = DungeonPlan.of(seed);
        if (floor < 0 || floor >= plan.floors) {
            return;
        }
        BlockPos corner = DungeonRealm.corner(index);
        int size = plan.grid * CELL;
        for (int cx = (corner.getX() - 4) >> 4; cx <= (corner.getX() + size + 4) >> 4; cx++) {
            for (int cz = (corner.getZ() - 4) >> 4; cz <= (corner.getZ() + size + 4) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }
        BoundingBox box = new BoundingBox(corner.getX() - 4, level.getMinY() + 1, corner.getZ() - 4, corner.getX() + size + 4, level.getMaxY() - 1,
                corner.getZ() + size + 4);
        VillageBuilder b = new VillageBuilder(level, box, corner, Rotation.NONE, seed ^ floor);
        DungeonBuilder builder = new DungeonBuilder(level, plan, theme, index, b, seed, floor, bane);
        builder.run(floor);
        b.finish();
        KingdomsAtWar.LOGGER.info("Dungeon {} ({}, Bauweise {}) Ebene {} gebaut: {}; {} ms", index, theme.id(), builder.style.build(), floor,
                plan.describe(), System.currentTimeMillis() - started);
    }

    /** Wo man ankommt: in der Ankunft, drei Schritte vor dem Tor zurück. */
    public static BlockPos arrival(int index, DungeonPlan plan) {
        BlockPos corner = DungeonRealm.corner(index);
        return new BlockPos(corner.getX() + plan.startI() * CELL + CELL / 2, DungeonRealm.floorY(0), corner.getZ() + DungeonPlan.START_J * CELL + 4);
    }

    private void run(int floor) {
        List<Room> rooms = this.plan.rooms(floor);
        for (Room room : rooms) {
            this.shell(room);
        }
        for (int i = 0; i < this.plan.grid; i++) {
            for (int j = 0; j < this.plan.grid; j++) {
                for (Direction dir : new Direction[] {Direction.EAST, Direction.SOUTH}) {
                    Link link = this.plan.link(floor, i, j, dir);
                    if (link != null && link != Link.OPEN) {
                        this.doorway(floor, i, j, dir, link);
                    }
                }
            }
        }
        for (Room room : rooms) {
            if (room.kind == Kind.PASSAGE) {
                this.passage(room);
            }
        }
        if (floor > 0) {
            int[] stairs = this.plan.stairs(floor - 1);
            if (stairs != null) {
                this.spiral(floor - 1, stairs[0], stairs[1]);
            }
        }
        DungeonFurnisher furnisher = new DungeonFurnisher(this);
        for (Room room : rooms) {
            furnisher.furnish(room);
        }
    }

    // =====================================================================================
    // Maße
    // =====================================================================================

    /** Wie hoch ein Raum innen ist. */
    static int height(Kind kind) {
        return switch (kind) {
            case HALL, LAIR -> 9;
            case BOSS -> 11;
            case PASSAGE -> 4;
            case SECRET, TREASURE -> 6;
            default -> 7;
        };
    }

    static int x0(Room room) {
        return room.i0 * CELL;
    }

    static int x1(Room room) {
        return (room.i1 + 1) * CELL;
    }

    static int z0(Room room) {
        return room.j0 * CELL;
    }

    static int z1(Room room) {
        return (room.j1 + 1) * CELL;
    }

    static int y0(Room room) {
        return DungeonRealm.floorY(room.floor);
    }

    // =====================================================================================
    // Die Räume
    // =====================================================================================

    /** Ein Raum als Kasten: zwei Lagen Boden, Mauern, Decke; innen frei (ein Gang ist zunächst ganz aus Stein). */
    private void shell(Room room) {
        int x0 = x0(room);
        int x1 = x1(room);
        int z0 = z0(room);
        int z1 = z1(room);
        int y0 = y0(room);
        int h = height(room.kind);
        boolean solid = room.kind == Kind.PASSAGE;
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                for (int y = y0 - 2; y <= y0 + h + 1; y++) {
                    BlockState state;
                    if (edge || y == y0 - 2 || y == y0 + h + 1) {
                        state = this.style.wall(x, y, z);
                    } else if (y == y0 - 1) {
                        // entlang der Wände eine Einfassung
                        boolean rim = !solid && (x == x0 + 1 || x == x1 - 1 || z == z0 + 1 || z == z1 - 1);
                        state = rim ? this.style.border() : this.style.floor(x, z);
                    } else if (y == y0 + h) {
                        state = this.style.ceiling();
                    } else {
                        state = solid ? this.style.wall(x, y, z) : air;
                    }
                    this.b.set(x, y, z, state);
                }
            }
        }
        if (!solid && h >= 6) {
            this.cornice(x0, x1, z0, z1, y0 + h - 1);
            this.pilasters(room, x0, x1, z0, z1, y0, h);
        }
        if (!solid && h >= 7) {
            this.ribs(x0, x1, z0, z1, y0 + h - 1);
        }
    }

    /** Rippen unter der Decke: schmale Bänder (obere Stufen) von Wandpfeiler zu Wandpfeiler, in beiden Richtungen. */
    private void ribs(int x0, int x1, int z0, int z1, int y) {
        BlockState rib = slab(this.style.slab(), SlabType.TOP);
        for (int x = x0; x < x1; x += CELL) {
            for (int dx : new int[] {4, 10}) {
                for (int z = z0 + 2; z <= z1 - 2; z++) {
                    this.b.set(x + dx, y, z, rib);
                }
            }
        }
        for (int z = z0; z < z1; z += CELL) {
            for (int dz : new int[] {4, 10}) {
                for (int x = x0 + 2; x <= x1 - 2; x++) {
                    this.b.set(x, y, z + dz, rib);
                }
            }
        }
    }

    /** Ein Gesims unter der Decke: umgedrehte Stufen ringsum, zur Wand hin. */
    private void cornice(int x0, int x1, int z0, int z1, int y) {
        Block stairs = this.style.stairs();
        for (int x = x0 + 1; x <= x1 - 1; x++) {
            this.b.set(x, y, z0 + 1, VillageBuilder.stairs(stairs, Direction.NORTH, Half.TOP));
            this.b.set(x, y, z1 - 1, VillageBuilder.stairs(stairs, Direction.SOUTH, Half.TOP));
        }
        for (int z = z0 + 2; z <= z1 - 2; z++) {
            this.b.set(x0 + 1, y, z, VillageBuilder.stairs(stairs, Direction.WEST, Half.TOP));
            this.b.set(x1 - 1, y, z, VillageBuilder.stairs(stairs, Direction.EAST, Half.TOP));
        }
    }

    /**
     * Wandpfeiler: in jedem Feld der Wand zwei, links und rechts der Mitte (wo Durchgänge sind, rahmen sie die Tür). Auf den oberen
     * beiden Ebenen trägt jeder eine Fackel; tiefer brennen nur noch die Laternen.
     */
    private void pilasters(Room room, int x0, int x1, int z0, int z1, int y0, int h) {
        BlockState pillar = this.style.pillar();
        boolean torches = room.floor <= 1 && room.kind != Kind.SECRET && room.kind != Kind.TREASURE;
        BlockState torch = this.style.wallTorch(room.floor).defaultBlockState();
        for (int x = x0; x < x1; x += CELL) {
            for (int dx : new int[] {4, 10}) {
                for (int y = y0; y < y0 + h - 1; y++) {
                    this.b.set(x + dx, y, z0 + 1, pillar);
                    this.b.set(x + dx, y, z1 - 1, pillar);
                }
                if (torches) {
                    this.b.set(x + dx, y0 + 3, z0 + 2, torch.setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
                    this.b.set(x + dx, y0 + 3, z1 - 2, torch.setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
                }
            }
        }
        for (int z = z0; z < z1; z += CELL) {
            for (int dz : new int[] {4, 10}) {
                for (int y = y0; y < y0 + h - 1; y++) {
                    this.b.set(x0 + 1, y, z + dz, pillar);
                    this.b.set(x1 - 1, y, z + dz, pillar);
                }
                if (torches) {
                    this.b.set(x0 + 2, y0 + 3, z + dz, torch.setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
                    this.b.set(x1 - 2, y0 + 3, z + dz, torch.setValue(HorizontalDirectionalBlock.FACING, Direction.WEST));
                }
            }
        }
    }

    /** Ein Gang: drei Blöcke breit und vier hoch von der Mitte des Felds zu jedem Durchgang. */
    private void passage(Room room) {
        int y0 = y0(room);
        int cx = room.i0 * CELL + CELL / 2;
        int cz = room.j0 * CELL + CELL / 2;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (this.plan.link(room.floor, room.i0, room.j0, dir) == null) {
                continue;
            }
            for (int d = -1; d <= CELL / 2; d++) {
                for (int w = -1; w <= 1; w++) {
                    int x = cx + dir.getStepX() * d + (dir.getAxis() == Direction.Axis.Z ? w : 0);
                    int z = cz + dir.getStepZ() * d + (dir.getAxis() == Direction.Axis.X ? w : 0);
                    if (x <= room.i0 * CELL || x >= (room.i0 + 1) * CELL || z <= room.j0 * CELL || z >= (room.j0 + 1) * CELL) {
                        continue;
                    }
                    for (int y = y0; y < y0 + 4; y++) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                    this.b.set(x, y0 + 4, z, this.style.ceiling());
                }
            }
        }
        // die Mitte, wo sich die Gänge kreuzen
        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                for (int y = y0; y < y0 + 4; y++) {
                    this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                }
                this.b.set(x, y0 + 4, z, this.style.ceiling());
            }
        }
    }

    // =====================================================================================
    // Durchgänge
    // =====================================================================================

    /** Halbe Breite (ohne Mitte) und Höhe der Öffnung eines Durchgangs dieser Art. */
    private static int half(Link link) {
        return link == Link.BOSS ? 2 : 1;
    }

    private static int high(Link link) {
        return link == Link.BOSS ? 5 : 4;
    }

    /** Der Durchgang zwischen dem Feld (i, j) und seinem Nachbarn in Richtung {@code dir} (Osten oder Süden). */
    private void doorway(int f, int i, int j, Direction dir, Link link) {
        int y0 = DungeonRealm.floorY(f);
        boolean alongZ = dir == Direction.EAST;   // die Öffnung erstreckt sich in z (Mauer in x = const)
        int line = alongZ ? (i + 1) * CELL : (j + 1) * CELL;
        int mid = alongZ ? j * CELL + CELL / 2 : i * CELL + CELL / 2;
        Block secret = this.style.secretStone();
        if (link == Link.SECRET && secret == null) {
            this.shelfDoor(f, i, j, alongZ, line, mid, y0);
            return;
        }
        int half = half(link);
        int high = high(link);
        for (int w = -half - 1; w <= half + 1; w++) {
            for (int y = y0 - 1; y <= y0 + high; y++) {
                boolean frame = Math.abs(w) == half + 1 || y == y0 + high;
                BlockState state;
                if (y == y0 - 1) {
                    state = Math.abs(w) <= half ? this.style.floor(alongZ ? line : mid + w, alongZ ? mid + w : line) : null;
                } else if (link == Link.SECRET) {
                    // eine Geheimtür ist von der Mauer nicht zu unterscheiden: kein Rahmen, nur Geheimstein
                    state = frame ? null : secret.defaultBlockState();
                } else if (frame) {
                    state = this.style.trim();
                } else if (link == Link.GATE) {
                    state = Blocks.IRON_BARS.defaultBlockState();
                } else {
                    state = Blocks.AIR.defaultBlockState();
                }
                if (state != null) {
                    this.b.set(alongZ ? line : mid + w, y, alongZ ? mid + w : line, state);
                }
            }
        }
        if (link == Link.ARCH || link == Link.BOSS) {
            // die oberen Ecken als Bogen
            Block stairs = this.style.stairs();
            int y = y0 + high - 1;
            Direction lo = alongZ ? Direction.NORTH : Direction.WEST;
            this.b.set(alongZ ? line : mid - half, y, alongZ ? mid - half : line, VillageBuilder.stairs(stairs, lo, Half.TOP));
            this.b.set(alongZ ? line : mid + half, y, alongZ ? mid + half : line, VillageBuilder.stairs(stairs, lo.getOpposite(), Half.TOP));
        }
        if (link == Link.BOSS) {
            // über dem großen Tor zwei Feuerschalen auf Konsolen, auf beiden Seiten der Mauer
            for (int side : new int[] {-1, 1}) {
                for (int s : new int[] {-half - 2, half + 2}) {
                    int fx = alongZ ? line + side : mid + s;
                    int fz = alongZ ? mid + s : line + side;
                    this.b.set(fx, y0 + 3, fz, this.style.trim());
                    this.b.set(fx, y0 + 4, fz, this.theme == DungeonTheme.ICE || this.theme == DungeonTheme.SUNKEN
                            ? Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false)
                            : Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false));
                }
            }
        }
        if (link == Link.GATE) {
            // ein Fallgitter: Ketten in der Mauer darüber
            for (int w : new int[] {-1, 1}) {
                for (int side : new int[] {-1, 1}) {
                    int cx = alongZ ? line + side : mid + w;
                    int cz = alongZ ? mid + w : line + side;
                    this.b.set(cx, y0 + high, cz, this.style.trim());
                    this.b.set(cx, y0 + high + 1, cz, chain());
                }
            }
        }
        if (link == Link.SECRET) {
            this.secretSwitch(f, i, j, alongZ, line, mid, y0, half);
        }
    }

    /** Der Schalter einer Geheimtür: ein Kerzenleuchter neben der Tür, auf der Seite des bekannten Raums. */
    private void secretSwitch(int f, int i, int j, boolean alongZ, int line, int mid, int y0, int half) {
        Room near = this.plan.roomAt(f, i, j);
        boolean nearFirst = near != null && near.kind != Kind.SECRET;
        int side = nearFirst ? -1 : 1;
        int sx = alongZ ? line + side : mid + half + 3;
        int sz = alongZ ? mid + half + 3 : line + side;
        Direction facing = alongZ ? (side < 0 ? Direction.WEST : Direction.EAST) : (side < 0 ? Direction.NORTH : Direction.SOUTH);
        this.b.set(sx, y0 + 2, sz, Secrets.CANDLE_SCONCE.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing));
    }

    /**
     * Wo kein Geheimstein ins Mauerwerk passt, verbirgt ein Drehregal den Weg: in der Mauer drei Bücherregale nebeneinander, das
     * mittlere dreht sich auf den Schalter hin zur Seite.
     */
    private void shelfDoor(int f, int i, int j, boolean alongZ, int line, int mid, int y0) {
        Direction facing = alongZ ? Direction.EAST : Direction.SOUTH;
        for (int w = -1; w <= 1; w++) {
            int x = alongZ ? line : mid + w;
            int z = alongZ ? mid + w : line;
            if (w == 0) {
                this.b.door(x, y0, z, Secrets.SECRET_SHELF.get(), facing);
            } else {
                this.b.set(x, y0, z, Blocks.BOOKSHELF.defaultBlockState());
                this.b.set(x, y0 + 1, z, Blocks.BOOKSHELF.defaultBlockState());
            }
            this.b.set(x, y0 + 2, z, this.style.trim());
        }
        this.secretSwitch(f, i, j, alongZ, line, mid, y0, 1);
    }

    /**
     * Die freie Öffnung des Durchgangs ({@code link}) zwischen dem Feld (i, j) und seinem Nachbarn in Richtung {@code dir} – ohne
     * Rahmen und Bogenecken, in Weltkoordinaten. Für die Flüche, die Türen schließen oder Gänge verschieben.
     */
    public static List<BlockPos> opening(int index, int floor, int i, int j, Direction dir, Link link) {
        return hole(index, floor, i, j, dir, half(link), high(link), link == Link.ARCH || link == Link.BOSS);
    }

    /** Ein Durchbruch durch die Mauer zwischen dem Feld (i, j) und seinem Nachbarn (drei breit, drei hoch) – die wandernden Mauern. */
    public static List<BlockPos> breach(int index, int floor, int i, int j, Direction dir) {
        return hole(index, floor, i, j, dir, 1, 3, false);
    }

    private static List<BlockPos> hole(int index, int floor, int i, int j, Direction dir, int half, int high, boolean arch) {
        if (dir == Direction.WEST || dir == Direction.NORTH) {
            i += dir.getStepX();
            j += dir.getStepZ();
            dir = dir.getOpposite();
        }
        boolean alongZ = dir == Direction.EAST;
        int line = alongZ ? (i + 1) * CELL : (j + 1) * CELL;
        int mid = alongZ ? j * CELL + CELL / 2 : i * CELL + CELL / 2;
        int y0 = DungeonRealm.floorY(floor);
        BlockPos corner = DungeonRealm.corner(index);
        List<BlockPos> out = new ArrayList<>();
        for (int y = y0; y < y0 + high; y++) {
            for (int w = -half; w <= half; w++) {
                if (arch && y == y0 + high - 1 && Math.abs(w) == half) {
                    continue;
                }
                out.add(corner.offset(alongZ ? line : mid + w, y, alongZ ? mid + w : line));
            }
        }
        return out;
    }

    /**
     * Wo die Gitterstäbe hinter der Halle des Wächters der Ebene {@code floor} stehen (Weltkoordinaten) – leer, wenn es dort kein
     * Gitter gibt.
     */
    public static List<BlockPos> gateBars(DungeonPlan plan, int index, int floor) {
        List<BlockPos> bars = new ArrayList<>();
        DungeonPlan.GateSpot gate = plan.gate(floor);
        if (gate == null) {
            return bars;
        }
        int i = gate.i();
        int j = gate.j();
        Direction dir = gate.dir();
        if (dir == Direction.WEST || dir == Direction.NORTH) {
            i += dir.getStepX();
            j += dir.getStepZ();
            dir = dir.getOpposite();
        }
        boolean alongZ = dir == Direction.EAST;
        int line = alongZ ? (i + 1) * CELL : (j + 1) * CELL;
        int mid = alongZ ? j * CELL + CELL / 2 : i * CELL + CELL / 2;
        int y0 = DungeonRealm.floorY(floor);
        BlockPos corner = DungeonRealm.corner(index);
        for (int w = -half(Link.GATE); w <= half(Link.GATE); w++) {
            for (int y = y0; y < y0 + high(Link.GATE); y++) {
                bars.add(corner.offset(alongZ ? line : mid + w, y, alongZ ? mid + w : line));
            }
        }
        return bars;
    }

    // =====================================================================================
    // Wendeltreppen
    // =====================================================================================

    /**
     * Die Wendeltreppe von der Ebene {@code f} hinab zur nächsten im Feld (i, j): ein Pfeiler in der Mitte, die Stufen rundherum, ein
     * Schacht aus Mauerwerk zwischen den Ebenen; oben ein Geländer um das Loch, unten ist der Schacht zum Raum hin offen.
     */
    private void spiral(int f, int i, int j) {
        int cx = i * CELL + CELL / 2;
        int cz = j * CELL + CELL / 2;
        int top = DungeonRealm.floorY(f);
        int bottom = DungeonRealm.floorY(f + 1);
        Room below = this.plan.roomAt(f + 1, i, j);
        int room = below != null ? height(below.kind) : 7;
        int steps = top - bottom;
        // die oberste Stufe liegt zur Mitte der Kammer oben hin (vom Feld aus Süden), die Runde beginnt entsprechend
        int start = Math.floorMod(2 - (steps - 1), SPIRAL.length);
        for (int y = bottom; y < top; y++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    boolean ring = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    if (ring) {
                        if (y >= bottom + room) {
                            this.b.set(cx + dx, y, cz + dz, this.style.wall(cx + dx, y, cz + dz));
                        }
                    } else if (dx == 0 && dz == 0) {
                        this.b.set(cx, y, cz, this.style.pillar());
                    } else {
                        this.b.set(cx + dx, y, cz + dz, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
        // der Pfeiler reicht oben bis unter die Decke
        Room above = this.plan.roomAt(f, i, j);
        int upper = above != null ? height(above.kind) : 7;
        for (int y = top; y < top + upper; y++) {
            this.b.set(cx, y, cz, this.style.pillar());
        }
        for (int k = 0; k < steps; k++) {
            int[] c = SPIRAL[(k + start) % SPIRAL.length];
            int[] p = SPIRAL[(k + start + SPIRAL.length - 1) % SPIRAL.length];
            Direction up = direction(c[0] - p[0], c[1] - p[1]);
            this.b.set(cx + c[0], bottom + k, cz + c[1], VillageBuilder.stairs(this.style.stairs(), up, Half.BOTTOM));
        }
        // das Geländer oben: rund um das Loch, nur vor der obersten Stufe offen
        int[] entry = SPIRAL[(steps - 1 + start) % SPIRAL.length];
        Block railing = this.style.railing();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) != 2 && Math.abs(dz) != 2) {
                    continue;
                }
                // offen: die beiden Ringplätze, die an die oberste Stufe grenzen
                if (Math.abs(dx - entry[0]) <= 1 && Math.abs(dz - entry[1]) <= 1 && (dx == entry[0] * 2 || dz == entry[1] * 2)) {
                    continue;
                }
                this.b.set(cx + dx, top, cz + dz, railing.defaultBlockState());
            }
        }
    }

    static Direction direction(int dx, int dz) {
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx > 0 ? Direction.EAST : Direction.WEST;
        }
        return dz > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    // =====================================================================================
    // Hilfen für die Einrichtung
    // =====================================================================================

    /** Eine hängende Laterne (bei hohen Räumen an einer Kette von der Decke). */
    void lantern(int x, int y, int z, int floor) {
        this.b.hang(x, y, z, this.style.light(floor));
    }

    /** Ein Tor zurück: drei breit, drei hoch in der Mauer, mit Rahmen und zwei Feuerbecken davor. */
    void exitGate(int x, int y0, int z, Direction.Axis axis, Direction into) {
        BlockState gate = Dungeons.DUNGEON_EXIT.get().defaultBlockState().setValue(DungeonGateBlock.AXIS, axis);
        for (int w = -2; w <= 2; w++) {
            for (int y = y0 - 1; y <= y0 + 3; y++) {
                int gx = axis == Direction.Axis.X ? x + w : x;
                int gz = axis == Direction.Axis.X ? z : z + w;
                boolean frame = Math.abs(w) == 2 || y == y0 + 3 || y == y0 - 1;
                this.b.set(gx, y, gz, frame ? this.style.trim() : gate);
                // dahinter fester Stein, damit der Schlund nicht ins Leere zeigt
                this.b.set(gx - into.getStepX(), y, gz - into.getStepZ(), this.style.wall(gx, y, gz));
            }
        }
        BlockState fire = this.theme == DungeonTheme.ICE || this.theme == DungeonTheme.SUNKEN
                ? Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false)
                : Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false);
        for (int side : new int[] {-3, 3}) {
            int fx = (axis == Direction.Axis.X ? x + side : x) + into.getStepX();
            int fz = (axis == Direction.Axis.X ? z : z + side) + into.getStepZ();
            this.b.set(fx, y0, fz, this.style.trim());
            this.b.set(fx, y0 + 1, fz, fire);
        }
    }

    /** Eine Kerze (ein bis vier, brennend). */
    static BlockState candles(int count) {
        return Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, Math.max(1, Math.min(4, count))).setValue(CandleBlock.LIT, true);
    }

    static BlockState chest(Direction facing) {
        return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing);
    }

    static BlockState slab(Block slab, SlabType type) {
        return VillageBuilder.slab(slab, type);
    }

    static BlockState pickles(int count) {
        return Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, Math.max(1, Math.min(4, count)));
    }

    static BlockState chain() {
        return Blocks.IRON_CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y);
    }

    static BlockState steel() {
        return ModBlocks.STEEL_LANTERN.get().defaultBlockState();
    }
}
