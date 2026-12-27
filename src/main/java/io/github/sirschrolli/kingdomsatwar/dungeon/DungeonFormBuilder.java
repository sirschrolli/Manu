package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonForms.Form;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Baut die Formen der Räume (seit 3.2.6, siehe {@link DungeonForms}): Kasten, Gewölbe und Decken, Säulen, Galerien, Zwischengeschosse,
 * Turmkammern, Senken und Podeste, eingestürzte Kammern; die Hallen mit Säulen, Galerien, Seitenschiffen oder niedrigen Gewölben; der
 * Innenhof, das Atrium und der Bergfried; Höhlen, Grotten und Tunnel; die Brücken zwischen den Inseln und die Felsen unter ihnen.
 */
final class DungeonFormBuilder {
    private static final int CELL = DungeonRealm.CELL;

    private final DungeonBuilder d;

    DungeonFormBuilder(DungeonBuilder d) {
        this.d = d;
    }

    private VillageBuilder b() {
        return this.d.b;
    }

    private void set(int x, int y, int z, BlockState state) {
        this.d.b.set(x, y, z, state);
    }

    private boolean air(int x, int y, int z) {
        return this.d.b.get(x, y, z).isAir();
    }

    private BlockState stairs(Direction facing, Half half) {
        return VillageBuilder.stairs(this.d.style.stairs(), facing, half);
    }

    private BlockState slab(SlabType type) {
        return DungeonBuilder.slab(this.d.style.slab(), type);
    }

    private BlockState railing() {
        return this.d.style.railing().defaultBlockState();
    }

    /** Ein Balken der Art (liegend, in Richtung {@code axis}). */
    private BlockState beam(Direction.Axis axis) {
        Block log = switch (this.d.theme) {
            case CRYPT -> Blocks.DARK_OAK_LOG;
            case FORGE -> Blocks.POLISHED_BASALT;
            case ICE -> Blocks.STRIPPED_SPRUCE_LOG;
            case SUNKEN -> Blocks.STRIPPED_MANGROVE_LOG;
            case TOMB -> Blocks.STRIPPED_DARK_OAK_LOG;
            case NEST -> Blocks.DARK_OAK_LOG;
            case FUNGAL -> Blocks.MUSHROOM_STEM;
            // seit 3.3.6: im Uhrwerk Träger aus Bronze
            case CLOCKWORK -> io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCK_BRONZE.base().get();
        };
        BlockState state = log.defaultBlockState();
        return state.hasProperty(RotatedPillarBlock.AXIS) ? state.setValue(RotatedPillarBlock.AXIS, axis) : state;
    }

    /** Der Fels der Höhlen (je Art gemischt; nie etwas, das fällt). */
    BlockState rock(int x, int y, int z) {
        int roll = DungeonStyle.roll(x, y, z);
        return switch (this.d.theme) {
            case CRYPT -> (roll < 55 ? Blocks.STONE : roll < 75 ? Blocks.TUFF : roll < 88 ? Blocks.COBBLESTONE : Blocks.ANDESITE).defaultBlockState();
            case FORGE -> (roll < 50 ? Blocks.BLACKSTONE : roll < 75 ? Blocks.BASALT : roll < 92 ? Blocks.SMOOTH_BASALT : Blocks.MAGMA_BLOCK)
                    .defaultBlockState();
            case ICE -> (roll < 40 ? Blocks.PACKED_ICE : roll < 60 ? Blocks.SNOW_BLOCK : roll < 90 ? Blocks.STONE : Blocks.BLUE_ICE).defaultBlockState();
            case SUNKEN -> (roll < 35 ? Blocks.PRISMARINE : roll < 55 ? Blocks.DARK_PRISMARINE : roll < 80 ? Blocks.STONE : Blocks.TUFF)
                    .defaultBlockState();
            case TOMB -> (roll < 45 ? Blocks.SANDSTONE : roll < 65 ? Blocks.SMOOTH_SANDSTONE : roll < 85 ? Blocks.TERRACOTTA : Blocks.RED_SANDSTONE)
                    .defaultBlockState();
            // seit 3.3.4: Erde, Wurzeln und Tuff, hier und da Seide
            case NEST -> (roll < 35 ? Blocks.PACKED_MUD : roll < 60 ? Blocks.TUFF : roll < 80 ? Blocks.ROOTED_DIRT : roll < 92 ? Blocks.DEEPSLATE
                    : io.github.sirschrolli.kingdomsatwar.registry.NestGear.SILK_BLOCK.get()).defaultBlockState();
            // seit 3.3.5: Stein und Moos, Tuff und hier und da ein Pilzhut im Fels
            case FUNGAL -> (roll < 40 ? Blocks.STONE : roll < 62 ? Blocks.MOSS_BLOCK : roll < 80 ? Blocks.TUFF : roll < 93 ? Blocks.MOSSY_COBBLESTONE
                    : Blocks.BROWN_MUSHROOM_BLOCK).defaultBlockState();
            // seit 3.3.6: Stein und Tiefenschiefer, Tuff, und hier und da eine Kupferader
            case CLOCKWORK -> (roll < 40 ? Blocks.STONE : roll < 64 ? Blocks.DEEPSLATE : roll < 80 ? Blocks.TUFF : roll < 94 ? Blocks.ANDESITE
                    : Blocks.DEEPSLATE_COPPER_ORE).defaultBlockState();
        };
    }

    /** Der Boden der Höhlen (fest, nichts Glattes, nichts Heißes). */
    private BlockState caveFloor(int x, int z) {
        int roll = DungeonStyle.roll(x, 3, z);
        return switch (this.d.theme) {
            case CRYPT -> (roll < 50 ? Blocks.COARSE_DIRT : roll < 80 ? Blocks.STONE : Blocks.MOSSY_COBBLESTONE).defaultBlockState();
            case FORGE -> (roll < 60 ? Blocks.BLACKSTONE : Blocks.BASALT).defaultBlockState();
            case ICE -> (roll < 60 ? Blocks.SNOW_BLOCK : Blocks.STONE).defaultBlockState();
            case SUNKEN -> (roll < 50 ? Blocks.SMOOTH_SANDSTONE : roll < 80 ? Blocks.MOSSY_COBBLESTONE : Blocks.PRISMARINE).defaultBlockState();
            case TOMB -> (roll < 55 ? Blocks.SANDSTONE : roll < 85 ? Blocks.SMOOTH_SANDSTONE : Blocks.TERRACOTTA).defaultBlockState();
            case NEST -> (roll < 50 ? Blocks.COARSE_DIRT : roll < 80 ? Blocks.ROOTED_DIRT : Blocks.MOSS_BLOCK).defaultBlockState();
            case FUNGAL -> (roll < 45 ? Blocks.MYCELIUM : roll < 75 ? Blocks.MOSS_BLOCK : Blocks.COARSE_DIRT).defaultBlockState();
            case CLOCKWORK -> (roll < 50 ? Blocks.STONE : roll < 80 ? Blocks.COBBLED_DEEPSLATE : Blocks.TUFF).defaultBlockState();
        };
    }

    // =====================================================================================
    // Der Kasten und seine Form
    // =====================================================================================

    /** Baut den Raum in seiner Form (Kasten, Decke, Galerien … oder Höhle, Tunnel, Brücke). */
    void shell(Room room) {
        Form form = room.form;
        if (form == Form.BRIDGE) {
            this.bridge(room);
            return;
        }
        if (form == Form.CAVE || form == Form.CAVERN || form == Form.TUNNEL) {
            this.cave(room, form == Form.TUNNEL);
            return;
        }
        boolean corridor = room.kind == Kind.PASSAGE;
        this.d.box(room, corridor);
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        int y0 = DungeonBuilder.y0(room);
        int h = room.height;
        if (corridor) {
            switch (form) {
                case CORRIDOR_WIDE -> this.wideCorridor(room);
                case CORRIDOR_STEPS -> this.stepCorridor(room);
                case CORRIDOR_RUBBLE -> this.rubbleCorridor(room);
                case CORRIDOR_CHASM -> this.chasmCorridor(room);
                default -> this.d.corridor(room, 1, 4);
            }
            return;
        }
        if (h >= 6) {
            this.d.cornice(x0, x1, z0, z1, y0 + h - 1);
            this.d.pilasters(room, x0, x1, z0, z1, y0, h);
        }
        boolean ribs = h >= 7 && switch (form) {
            case BOX, TALL, COLUMNS, GALLERY, MEZZANINE, SUNKEN, DAIS, COLLAPSED, HALL_PILLARS, HALL_GALLERIES -> true;
            default -> false;
        };
        if (ribs) {
            this.d.ribs(x0, x1, z0, z1, y0 + h - 1);
        }
        switch (form) {
            case LOW -> this.beams(room, y0 + h - 1, false);
            case BEAMS -> this.beams(room, y0 + h - 1, true);
            case TALL -> this.d.cornice(x0, x1, z0, z1, y0 + 5);
            case CROSS_VAULT -> this.crossVault(room);
            case BARREL_VAULT -> this.barrelVault(room);
            case COLUMNS -> this.columns(room);
            case ARCADE -> this.arcade(room);
            case GALLERY -> this.gallery(room, y0 + 6, true);
            case MEZZANINE -> this.mezzanine(room);
            case TOWER -> this.tower(room);
            case SUNKEN -> this.sunken(room);
            case DAIS -> this.dais(room);
            case COLLAPSED -> this.collapsed(room);
            case HALL_PILLARS -> this.pillarRows(room, false);
            case HALL_GALLERIES -> this.hallGalleries(room);
            case HALL_NAVE -> this.nave(room);
            case HALL_CRYPT -> this.cryptVault(room);
            case COURT -> this.court(room);
            case ATRIUM -> {
                this.gallery(room, y0 + 6, true);
                this.gallery(room, y0 + 12, true);
            }
            case KEEP -> this.keep(room);
            default -> { }
        }
        if (this.d.plan.shape == DungeonShape.ISLANDS) {
            this.islandBase(room);
        }
    }

    /** Was nach der Einrichtung kommt: Leitern zu den oberen Stockwerken und was dort oben liegt. */
    void after(Room room) {
        int y0 = DungeonBuilder.y0(room);
        switch (room.form) {
            case GALLERY -> {
                this.ladder(room, y0, y0 + 6);
                this.upperChest(room, y0 + 7, 2);
            }
            case MEZZANINE -> {
                this.ladder(room, y0, y0 + 5);
                this.upperChest(room, y0 + 6, 3);
            }
            case HALL_GALLERIES -> {
                this.ladder(room, y0, y0 + 7);
                this.upperChest(room, y0 + 8, 2);
            }
            case ATRIUM -> {
                this.ladder(room, y0, y0 + 6);
                this.ladder(room, y0 + 7, y0 + 12);
                this.upperChest(room, y0 + 13, 2);
            }
            default -> { }
        }
    }

    // ---- Decken

    /** Balken unter der Decke, quer und längs über den Wandpfeilern ({@code dark}: auch die Kreuzungen mit Ketten und Laternen). */
    private void beams(Room room, int y, boolean dark) {
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        for (int x = x0; x < x1; x += CELL) {
            for (int dx : new int[] {4, 10}) {
                for (int z = z0 + 1; z <= z1 - 1; z++) {
                    this.set(x + dx, y, z, this.beam(Direction.Axis.Z));
                }
            }
        }
        if (dark) {
            for (int z = z0; z < z1; z += CELL) {
                for (int dz : new int[] {4, 10}) {
                    for (int x = x0 + 1; x <= x1 - 1; x++) {
                        if ((x - x0) % CELL != 4 && (x - x0) % CELL != 10) {
                            this.set(x, y, z + dz, this.beam(Direction.Axis.X));
                        }
                    }
                }
            }
        }
    }

    /** Das Kreuzgewölbe: aus jeder Ecke eines Felds steigt eine Rippe zur Mitte, dort sitzt der Schlussstein. */
    private void crossVault(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int h = room.height;
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                int cx = i * CELL;
                int cz = j * CELL;
                for (int k = 0; k <= 5; k++) {
                    int y = y0 + h - 4 + (k * 3) / 5;
                    BlockState rib = k <= 1 ? this.d.style.pillar() : this.slab(SlabType.TOP);
                    for (int[] p : new int[][] {{1 + k, 1 + k}, {13 - k, 1 + k}, {1 + k, 13 - k}, {13 - k, 13 - k}}) {
                        this.set(cx + p[0], y, cz + p[1], rib);
                        for (int yy = y + 1; yy < y0 + h; yy++) {
                            this.set(cx + p[0], yy, cz + p[1], this.d.style.ceiling());
                        }
                    }
                }
                this.set(cx + 7, y0 + h - 1, cz + 7, this.d.style.trim());
                this.b().hang(cx + 7, y0 + h - 2, cz + 7, ModBlocks.CHANDELIER.get().defaultBlockState());
            }
        }
    }

    /** Das Tonnengewölbe: die Decke wölbt sich von den beiden langen Seiten her (Stufe um Stufe). */
    private void barrelVault(Room room) {
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        int y0 = DungeonBuilder.y0(room);
        int h = room.height;
        boolean alongX = room.width() > room.length() || room.width() == room.length() && room.variant % 2 == 0;
        int across0 = alongX ? z0 : x0;
        int across1 = alongX ? z1 : x1;
        int along0 = alongX ? x0 : z0;
        int along1 = alongX ? x1 : z1;
        int[][] layers = {{3, 1}, {2, 2}, {1, 3}};
        for (int[] layer : layers) {
            int depth = layer[0];
            int y = y0 + h - layer[1];
            for (int a = along0 + 1; a <= along1 - 1; a++) {
                for (int t = 1; t <= depth; t++) {
                    for (int side : new int[] {0, 1}) {
                        int c = side == 0 ? across0 + t : across1 - t;
                        int x = alongX ? a : c;
                        int z = alongX ? c : a;
                        Direction toWall = alongX ? (side == 0 ? Direction.NORTH : Direction.SOUTH) : (side == 0 ? Direction.WEST : Direction.EAST);
                        this.set(x, y, z, t == depth ? this.stairs(toWall, Half.TOP) : this.d.style.wall(x, y, z));
                    }
                }
            }
        }
    }

    /** Vier Säulen um die Mitte jedes Felds, mit Sockel und Kapitell. */
    private void columns(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int h = room.height;
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                for (int[] p : new int[][] {{5, 5}, {9, 5}, {5, 9}, {9, 9}}) {
                    int x = i * CELL + p[0];
                    int z = j * CELL + p[1];
                    for (int y = y0; y < y0 + h; y++) {
                        this.set(x, y, z, this.d.style.pillar());
                    }
                    this.set(x, y0, z, this.d.style.trim());
                    this.set(x, y0 + h - 1, z, this.d.style.trim());
                }
            }
        }
    }

    /** Blendbögen an allen Wänden, über Kopfhöhe (die Türen bleiben frei). */
    private void arcade(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        for (int x = x0 + 2; x <= x1 - 2; x++) {
            int u = Math.floorMod(x - x0, CELL);
            if (u == 4 || u == 10) {
                continue;
            }
            boolean key = u % 3 == 1;
            this.set(x, y0 + 5, z0 + 1, key ? this.d.style.trim() : this.stairs(Direction.NORTH, Half.TOP));
            this.set(x, y0 + 5, z1 - 1, key ? this.d.style.trim() : this.stairs(Direction.SOUTH, Half.TOP));
        }
        for (int z = z0 + 2; z <= z1 - 2; z++) {
            int v = Math.floorMod(z - z0, CELL);
            if (v == 4 || v == 10) {
                continue;
            }
            boolean key = v % 3 == 1;
            this.set(x0 + 1, y0 + 5, z, key ? this.d.style.trim() : this.stairs(Direction.WEST, Half.TOP));
            this.set(x1 - 1, y0 + 5, z, key ? this.d.style.trim() : this.stairs(Direction.EAST, Half.TOP));
        }
    }

    // ---- Stockwerke

    /** Eine umlaufende Galerie (drei breit) auf der Höhe {@code y}, mit Brüstung zum Raum hin. */
    private void gallery(Room room, int y, boolean railing) {
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        for (int x = x0 + 1; x <= x1 - 1; x++) {
            for (int z = z0 + 1; z <= z1 - 1; z++) {
                int e = Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
                if (e > 3) {
                    continue;
                }
                if (this.air(x, y, z) || this.b().get(x, y, z).getBlock() instanceof net.minecraft.world.level.block.StairBlock) {
                    this.set(x, y, z, this.slab(SlabType.TOP));
                }
                if (railing && e == 3) {
                    this.set(x, y + 1, z, this.railing());
                }
            }
        }
    }

    /** Das Zwischengeschoss über einer Seite (fünf tief), möglichst über einer Wand ohne Durchgang. */
    private void mezzanine(Room room) {
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        int y = DungeonBuilder.y0(room) + 5;
        Direction side = this.quietSide(room);
        for (int x = x0 + 1; x <= x1 - 1; x++) {
            for (int z = z0 + 1; z <= z1 - 1; z++) {
                int depth = switch (side) {
                    case NORTH -> z - z0;
                    case SOUTH -> z1 - z;
                    case WEST -> x - x0;
                    default -> x1 - x;
                };
                if (depth > 5) {
                    continue;
                }
                if (this.air(x, y, z)) {
                    this.set(x, y, z, this.slab(SlabType.TOP));
                }
                if (depth == 5) {
                    this.set(x, y + 1, z, this.railing());
                }
            }
        }
    }

    /** Eine Wand ohne Durchgang (für Zwischengeschoss und Leiter) – oder Norden. */
    private Direction quietSide(Room room) {
        Direction[] order = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int k = 0; k < 4; k++) {
            Direction dir = order[Math.floorMod(room.variant + k, 4)];
            boolean door = false;
            for (int i = room.i0; i <= room.i1 && !door; i++) {
                for (int j = room.j0; j <= room.j1; j++) {
                    if (!room.covers(i + dir.getStepX(), j + dir.getStepZ()) && this.d.plan.link(room.floor, i, j, dir) != null) {
                        door = true;
                        break;
                    }
                }
            }
            if (!door) {
                return dir;
            }
        }
        return Direction.NORTH;
    }

    /** Die Turmkammer: in der Mitte eine Wendeltreppe um einen Pfeiler hinauf zu einer Plattform mit Brüstung. */
    private void tower(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int cx = room.i0 * CELL + 7;
        int cz = room.j0 * CELL + 7;
        int steps = 12;
        int start = room.variant % DungeonBuilder.SPIRAL.length;
        for (int y = y0; y < y0 + steps - 1; y++) {
            this.set(cx, y, cz, this.d.style.pillar());
        }
        // die Plattform (sieben mal sieben) liegt bündig mit der obersten Stufe; über den letzten vier Stufen bleibt sie offen (läge sie schon über der
        // viertletzten, stieße man beim nächsten Schritt mit dem Kopf daran: Man steht dann noch einen Zehntelblock unter ihr)
        int py = y0 + steps - 1;
        java.util.Set<Long> open = new java.util.HashSet<>();
        for (int k = steps - 4; k < steps; k++) {
            int[] c = DungeonBuilder.SPIRAL[(k + start) % DungeonBuilder.SPIRAL.length];
            open.add((long) c[0] * 31L + c[1]);
        }
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (open.contains((long) dx * 31L + dz)) {
                    continue;
                }
                boolean edge = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                this.set(cx + dx, py, cz + dz, edge ? this.railing() : this.slab(SlabType.TOP));
            }
        }
        for (int k = 0; k < steps; k++) {
            int[] c = DungeonBuilder.SPIRAL[(k + start) % DungeonBuilder.SPIRAL.length];
            int[] p = DungeonBuilder.SPIRAL[(k + start + DungeonBuilder.SPIRAL.length - 1) % DungeonBuilder.SPIRAL.length];
            Direction up = DungeonBuilder.direction(c[0] - p[0], c[1] - p[1]);
            this.set(cx + c[0], y0 + k, cz + c[1], this.stairs(up, Half.BOTTOM));
        }
        // oben eine Truhe und Kerzen (in einer Ecke, die nicht über der Treppe liegt)
        int[] corner = {2, 2};
        this.b().chest(cx + corner[0], py + 1, cz + corner[1], DungeonBuilder.chest(Direction.NORTH), ModLootTables.DUNGEON_ROOM);
        this.set(cx - corner[0], py + 1, cz + corner[1], DungeonBuilder.candles(3));
    }

    /** Eine Senke in der Mitte jedes Felds (eine Stufe tiefer), eingefasst von Zierstein, auf jeder Seite eine Stufe hinab. */
    private void sunken(Room room) {
        int y0 = DungeonBuilder.y0(room);
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                int cx = i * CELL + 7;
                int cz = j * CELL + 7;
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        boolean rim = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                        if (rim) {
                            this.set(cx + dx, y0 - 1, cz + dz, this.d.style.trim());
                        } else {
                            this.set(cx + dx, y0 - 1, cz + dz, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                        }
                    }
                }
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    this.set(cx + dir.getStepX(), y0 - 1, cz + dir.getStepZ(), this.stairs(dir, Half.BOTTOM));
                }
            }
        }
    }

    /** Ein Podest in der Mitte jedes Felds (eine Stufe höher), auf jeder Seite eine halbe Stufe davor. */
    private void dais(Room room) {
        int y0 = DungeonBuilder.y0(room);
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                int cx = i * CELL + 7;
                int cz = j * CELL + 7;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        this.set(cx + dx, y0, cz + dz, this.d.style.trim());
                    }
                }
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    for (int w = -1; w <= 1; w++) {
                        int x = cx + dir.getStepX() * 2 + (dir.getAxis() == Direction.Axis.Z ? w : 0);
                        int z = cz + dir.getStepZ() * 2 + (dir.getAxis() == Direction.Axis.X ? w : 0);
                        this.set(x, y0, z, this.slab(SlabType.BOTTOM));
                    }
                }
            }
        }
    }

    /** Eingestürzt: über einer Ecke klafft die Decke, darunter liegt Schutt. */
    private void collapsed(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int h = room.height;
        int corner = room.variant % 4;
        int ox = room.i0 * CELL + (corner % 2 == 0 ? 2 : 10);
        int oz = room.j0 * CELL + (corner / 2 == 0 ? 2 : 10);
        for (int dx = 0; dx <= 2; dx++) {
            for (int dz = 0; dz <= 2; dz++) {
                int x = ox + dx;
                int z = oz + dz;
                for (int y = y0 + h - 1; y <= y0 + h + 1; y++) {
                    this.set(x, y, z, Blocks.AIR.defaultBlockState());
                }
                int pile = (dx == 1 && dz == 1) ? 2 : DungeonStyle.roll(x, y0, z) % 2;
                for (int y = y0; y < y0 + pile; y++) {
                    this.set(x, y, z, this.d.style.rubble());
                }
                if (pile == 0 && DungeonStyle.roll(z, y0, x) < 50) {
                    this.set(x, y0, z, this.slab(SlabType.BOTTOM));
                }
            }
        }
        // ein paar Brocken weiter im Raum
        for (int k = 0; k < 3; k++) {
            int x = ox + (corner % 2 == 0 ? 3 : -1) + (k == 1 ? 1 : 0);
            int z = oz + (corner / 2 == 0 ? k : 2 - k);
            if (this.air(x, y0, z)) {
                this.set(x, y0, z, this.slab(SlabType.BOTTOM));
            }
        }
    }

    // ---- Hallen

    /** Zwei Reihen Säulen der Länge nach (bei 2 × 2 und größer ein Raster). */
    private void pillarRows(Room room, boolean nave) {
        int y0 = DungeonBuilder.y0(room);
        int h = room.height;
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        boolean alongX = room.width() >= room.length();
        int length = alongX ? x1 - x0 : z1 - z0;
        int width = alongX ? z1 - z0 : x1 - x0;
        for (int k = 4; k < length - 2; k += 4) {
            for (int across = 4; across < width - 2; across += CELL) {
                for (int side : new int[] {across, across + 6}) {
                    int x = alongX ? x0 + k : x0 + side;
                    int z = alongX ? z0 + side : z0 + k;
                    for (int y = y0; y < y0 + h; y++) {
                        this.set(x, y, z, this.d.style.pillar());
                    }
                    this.set(x, y0, z, this.d.style.trim());
                    this.set(x, y0 + h - 1, z, this.d.style.trim());
                    if (nave) {
                        // Bögen zur nächsten Säule der Reihe
                        for (int s = 1; s <= 3 && k + s < length - 2; s++) {
                            int ax = alongX ? x0 + k + s : x;
                            int az = alongX ? z : z0 + k + s;
                            this.set(ax, y0 + 6, az, s == 2 ? this.d.style.trim() : this.slab(SlabType.TOP));
                        }
                    }
                }
            }
        }
    }

    /** Die Halle mit Galerien: an den beiden langen Seiten eine Galerie auf halber Höhe. */
    private void hallGalleries(Room room) {
        this.pillarRows(room, false);
        this.gallery(room, DungeonBuilder.y0(room) + 7, true);
    }

    /** Das Kirchenschiff: Säulenreihen mit Bögen, darüber niedrige Seitenschiffe (flache Decke zur Wand hin), das Mittelschiff hoch. */
    private void nave(Room room) {
        this.pillarRows(room, true);
        int y0 = DungeonBuilder.y0(room);
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        boolean alongX = room.width() >= room.length();
        for (int x = x0 + 1; x <= x1 - 1; x++) {
            for (int z = z0 + 1; z <= z1 - 1; z++) {
                int across = alongX ? Math.min(z - z0, z1 - z) : Math.min(x - x0, x1 - x);
                if (across <= 3 && this.air(x, y0 + 7, z)) {
                    this.set(x, y0 + 7, z, this.slab(SlabType.TOP));
                }
            }
        }
        // ein Fensterband (Lichter) hoch oben im Mittelschiff
        for (int x = x0 + 3; x <= x1 - 3; x += 4) {
            for (int z = z0 + 3; z <= z1 - 3; z += 4) {
                int across = alongX ? Math.min(z - z0, z1 - z) : Math.min(x - x0, x1 - x);
                if (across >= 5 && this.air(x, y0 + room.height - 1, z)) {
                    this.set(x, y0 + room.height, z, this.d.theme == DungeonTheme.SUNKEN ? Blocks.SEA_LANTERN.defaultBlockState()
                            : Blocks.SHROOMLIGHT.defaultBlockState());
                }
            }
        }
    }

    /** Die Gruft: niedrige Gewölbe auf vielen kurzen Pfeilern. */
    private void cryptVault(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int h = room.height;
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                for (int[] p : new int[][] {{4, 4}, {10, 4}, {4, 10}, {10, 10}}) {
                    int x = i * CELL + p[0];
                    int z = j * CELL + p[1];
                    for (int y = y0; y < y0 + h; y++) {
                        this.set(x, y, z, this.d.style.pillar());
                    }
                    for (Direction dir : Direction.Plane.HORIZONTAL) {
                        this.set(x + dir.getStepX(), y0 + h - 1, z + dir.getStepZ(), this.stairs(dir.getOpposite(), Half.TOP));
                    }
                }
            }
        }
    }

    /**
     * Der Innenhof: ringsum ein Kreuzgang (vier breit, mit Säulen und Bögen zum Hof und einem Dach), in der Mitte der Hof – Garten,
     * Glutgarten, Schneegarten oder Becken – und dort ein Brunnen.
     */
    private void court(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        int walk = 4;
        // der Hof
        for (int x = x0 + walk + 1; x <= x1 - walk - 1; x++) {
            for (int z = z0 + walk + 1; z <= z1 - walk - 1; z++) {
                BlockState ground = switch (this.d.theme) {
                    case CRYPT -> (DungeonStyle.roll(x, 1, z) < 70 ? Blocks.MOSS_BLOCK : Blocks.ROOTED_DIRT).defaultBlockState();
                    case FORGE -> (DungeonStyle.roll(x, 1, z) < 70 ? Blocks.BLACKSTONE : Blocks.CRIMSON_NYLIUM).defaultBlockState();
                    case ICE -> Blocks.SNOW_BLOCK.defaultBlockState();
                    case SUNKEN, TOMB -> Blocks.SAND.defaultBlockState();
                    case NEST -> (DungeonStyle.roll(x, 1, z) < 60 ? Blocks.MOSS_BLOCK : Blocks.ROOTED_DIRT).defaultBlockState();
                    case FUNGAL -> (DungeonStyle.roll(x, 1, z) < 55 ? Blocks.MYCELIUM : Blocks.MOSS_BLOCK).defaultBlockState();
                    case CLOCKWORK -> (DungeonStyle.roll(x, 1, z) < 60 ? Blocks.MOSS_BLOCK : Blocks.COARSE_DIRT).defaultBlockState();
                };
                this.set(x, y0 - 1, z, ground);
                int roll = DungeonStyle.roll(x, 2, z);
                BlockState plant = switch (this.d.theme) {
                    case CRYPT -> roll < 12 ? Blocks.MOSS_CARPET.defaultBlockState() : roll < 18 ? Blocks.FERN.defaultBlockState()
                            : roll < 21 ? Blocks.WITHER_ROSE.defaultBlockState() : null;
                    case FORGE -> roll < 10 ? Blocks.CRIMSON_ROOTS.defaultBlockState() : roll < 14 ? Blocks.CRIMSON_FUNGUS.defaultBlockState() : null;
                    case ICE -> roll < 15 ? Blocks.SNOW.defaultBlockState() : null;
                    case SUNKEN -> roll < 10 ? Blocks.DEAD_BUSH.defaultBlockState() : null;
                    // (seit 3.3.3: im Sandgrab eine kleine Oase – trockenes Gras und tote Büsche um das Wasser)
                    case TOMB -> roll < 8 ? Blocks.DEAD_BUSH.defaultBlockState() : roll < 18 ? Blocks.SHORT_DRY_GRASS.defaultBlockState() : null;
                    // (seit 3.3.4: im Spinnennest ein dunkler Garten – Farn, Moos, Pilze und Netze)
                    case NEST -> roll < 10 ? Blocks.FERN.defaultBlockState() : roll < 16 ? Blocks.MOSS_CARPET.defaultBlockState()
                            : roll < 19 ? Blocks.BROWN_MUSHROOM.defaultBlockState() : roll < 23 ? Blocks.COBWEB.defaultBlockState() : null;
                    // (seit 3.3.5: in der Pilzhöhle ein Pilzgarten – Pilze, Leuchtpilze, Moos und hier und da ein Bovist)
                    case FUNGAL -> roll < 8 ? Blocks.RED_MUSHROOM.defaultBlockState() : roll < 16 ? Blocks.BROWN_MUSHROOM.defaultBlockState()
                            : roll < 22 ? io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.GLOWCAP.get().defaultBlockState()
                            : roll < 26 ? Blocks.MOSS_CARPET.defaultBlockState()
                            : roll < 28 ? io.github.sirschrolli.kingdomsatwar.registry.FungalGear.PUFFBALL.get().defaultBlockState() : null;
                    // (seit 3.3.6: im Uhrwerk ein Garten des Uhrmachers – Farn und Moos, Kupferstäbe wie Halme, hier und da eine Sprungfeder)
                    case CLOCKWORK -> roll < 7 ? Blocks.LIGHTNING_ROD.waxed().exposed().defaultBlockState()
                            : roll < 14 ? Blocks.FERN.defaultBlockState() : roll < 19 ? Blocks.MOSS_CARPET.defaultBlockState()
                            : roll < 21 ? io.github.sirschrolli.kingdomsatwar.registry.ClockworkGear.SPRING_PLATE.get().defaultBlockState() : null;
                };
                if (plant != null) {
                    this.set(x, y0, z, plant);
                }
            }
        }
        // die Säulen des Kreuzgangs mit Bögen und das Dach
        for (int x = x0 + walk; x <= x1 - walk; x++) {
            for (int z = z0 + walk; z <= z1 - walk; z++) {
                boolean edge = x == x0 + walk || x == x1 - walk || z == z0 + walk || z == z1 - walk;
                if (!edge) {
                    continue;
                }
                int along = x == x0 + walk || x == x1 - walk ? z - z0 : x - x0;
                if (Math.floorMod(along, 3) == 1) {
                    for (int y = y0; y < y0 + 5; y++) {
                        this.set(x, y, z, this.d.style.pillar());
                    }
                } else {
                    this.set(x, y0 + 4, z, this.slab(SlabType.TOP));
                }
            }
        }
        for (int x = x0 + 1; x <= x1 - 1; x++) {
            for (int z = z0 + 1; z <= z1 - 1; z++) {
                int e = Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
                if (e <= walk) {
                    this.set(x, y0 + 5, z, this.slab(SlabType.BOTTOM));
                }
            }
        }
        // der Brunnen in der Mitte
        int cx = (x0 + x1) / 2;
        int cz = (z0 + z1) / 2;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean rim = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                if (rim) {
                    this.set(cx + dx, y0, cz + dz, this.d.style.trim());
                } else if (this.d.theme == DungeonTheme.FORGE) {
                    this.set(cx + dx, y0 - 1, cz + dz, Blocks.LAVA.defaultBlockState());
                    this.set(cx + dx, y0, cz + dz, Blocks.AIR.defaultBlockState());
                } else if (this.d.theme == DungeonTheme.ICE) {
                    this.set(cx + dx, y0, cz + dz, Blocks.PACKED_ICE.defaultBlockState());
                } else {
                    this.set(cx + dx, y0, cz + dz, Blocks.WATER.defaultBlockState());
                }
            }
        }
        for (int y = y0; y < y0 + 4; y++) {
            this.set(cx, y, cz, this.d.style.pillar());
        }
        this.set(cx, y0 + 4, cz, this.d.theme == DungeonTheme.ICE ? Blocks.BLUE_ICE.defaultBlockState()
                : Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        // hoch oben: Lichter wie ein fahler Himmel
        for (int x = x0 + walk + 2; x <= x1 - walk - 2; x += 4) {
            for (int z = z0 + walk + 2; z <= z1 - walk - 2; z += 4) {
                this.set(x, y0 + room.height, z, this.d.theme == DungeonTheme.SUNKEN ? Blocks.SEA_LANTERN.defaultBlockState()
                        : this.d.theme == DungeonTheme.ICE ? Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState() : Blocks.SHROOMLIGHT.defaultBlockState());
            }
        }
    }

    /** Der Bergfried: eine Treppe an der Wand hinauf zu einer umlaufenden Galerie. */
    private void keep(Room room) {
        int y0 = DungeonBuilder.y0(room);
        this.gallery(room, y0 + 8, true);
        int x0 = DungeonBuilder.x0(room);
        int z0 = DungeonBuilder.z0(room);
        Direction side = this.quietSide(room);
        // die Treppe an der ruhigen Wand: von der Ecke aus neun Stufen hinauf, die oberste bündig mit der Galerie
        for (int k = 0; k <= 8; k++) {
            int u = 2 + k;
            int x;
            int z;
            Direction up;
            switch (side) {
                case NORTH -> {
                    x = x0 + u;
                    z = z0 + 2;
                    up = Direction.EAST;
                }
                case SOUTH -> {
                    x = x0 + u;
                    z = DungeonBuilder.z1(room) - 2;
                    up = Direction.EAST;
                }
                case WEST -> {
                    x = x0 + 2;
                    z = z0 + u;
                    up = Direction.SOUTH;
                }
                default -> {
                    x = DungeonBuilder.x1(room) - 2;
                    z = z0 + u;
                    up = Direction.SOUTH;
                }
            }
            for (int y = y0; y < y0 + k; y++) {
                this.set(x, y, z, this.d.style.wall(x, y, z));
            }
            this.set(x, y0 + k, z, this.stairs(up, Half.BOTTOM));
            // drei Blöcke frei: Beim Schritt auf die nächste Stufe steht man einen Block höher, aber mit dem Rücken noch über dieser
            for (int y = y0 + k + 1; y <= y0 + k + 3; y++) {
                this.set(x, y, z, Blocks.AIR.defaultBlockState());
            }
        }
    }

    // ---- Gänge

    /** Ein breiter Gang (fünf breit, fünf hoch) mit Halbsäulen an den Seiten. */
    private void wideCorridor(Room room) {
        this.d.corridor(room, 2, 5);
        int y0 = DungeonBuilder.y0(room);
        int cx = room.i0 * CELL + 7;
        int cz = room.j0 * CELL + 7;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (this.d.plan.link(room.floor, room.i0, room.j0, dir) == null) {
                continue;
            }
            for (int dist : new int[] {4}) {
                for (int w : new int[] {-2, 2}) {
                    int x = cx + dir.getStepX() * dist + (dir.getAxis() == Direction.Axis.Z ? w : 0);
                    int z = cz + dir.getStepZ() * dist + (dir.getAxis() == Direction.Axis.X ? w : 0);
                    for (int y = y0; y < y0 + 5; y++) {
                        this.set(x, y, z, this.d.style.pillar());
                    }
                }
            }
        }
    }

    /** Ein Gang, der in der Mitte eine Stufe hinabführt – eine kleine Krypta mit Kerzen in Nischen. */
    private void stepCorridor(Room room) {
        this.d.corridor(room, 1, 5);
        int y0 = DungeonBuilder.y0(room);
        int cx = room.i0 * CELL + 7;
        int cz = room.j0 * CELL + 7;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                this.set(cx + dx, y0 - 1, cz + dz, Blocks.AIR.defaultBlockState());
            }
        }
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (this.d.plan.link(room.floor, room.i0, room.j0, dir) != null) {
                // zu jedem Durchgang eine Stufe hinauf (man muss nicht springen)
                this.set(cx + dir.getStepX(), y0 - 1, cz + dir.getStepZ(), this.stairs(dir, Half.BOTTOM));
                continue;
            }
            // wo kein Durchgang ist: eine Nische mit Kerze
            int x = cx + dir.getStepX() * 2;
            int z = cz + dir.getStepZ() * 2;
            this.set(x, y0, z, Blocks.AIR.defaultBlockState());
            this.set(x, y0 - 1, z, this.d.style.trim());
            this.set(x, y0, z, DungeonBuilder.candles(2));
        }
    }

    /** Ein halb verschütteter Gang: Schutt an den Rändern, Spinnweben unter der Decke. */
    private void rubbleCorridor(Room room) {
        this.d.corridor(room, 1, 4);
        int y0 = DungeonBuilder.y0(room);
        int cx = room.i0 * CELL + 7;
        int cz = room.j0 * CELL + 7;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (this.d.plan.link(room.floor, room.i0, room.j0, dir) == null) {
                continue;
            }
            for (int dist = 2; dist <= 6; dist++) {
                for (int w : new int[] {-1, 1}) {
                    int x = cx + dir.getStepX() * dist + (dir.getAxis() == Direction.Axis.Z ? w : 0);
                    int z = cz + dir.getStepZ() * dist + (dir.getAxis() == Direction.Axis.X ? w : 0);
                    int roll = DungeonStyle.roll(x, y0, z);
                    if (roll < 22) {
                        this.set(x, y0, z, this.d.style.rubble());
                    } else if (roll < 45) {
                        this.set(x, y0, z, this.slab(SlabType.BOTTOM));
                    } else if (roll > 85) {
                        this.set(x, y0 + 3, z, Blocks.COBWEB.defaultBlockState());
                    }
                }
            }
        }
    }

    /** Ein Gang über einer Spalte: in der Kreuzung führen schmale Stege über einen Abgrund (unten Stacheln, Lava, Schnee oder Wasser). */
    private void chasmCorridor(Room room) {
        this.d.corridor(room, 1, 6);
        int y0 = DungeonBuilder.y0(room);
        int cx = room.i0 * CELL + 7;
        int cz = room.j0 * CELL + 7;
        int depth = 5;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                boolean inner = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
                for (int y = y0 - depth - 1; y <= y0 - 1; y++) {
                    if (!inner || y == y0 - depth - 1) {
                        this.set(x, y, z, this.d.style.wall(x, y, z));
                    } else {
                        this.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
                if (inner) {
                    BlockState bottom = switch (this.d.theme) {
                        case FORGE -> Blocks.MAGMA_BLOCK.defaultBlockState();
                        case ICE -> Blocks.POWDER_SNOW.defaultBlockState();
                        case SUNKEN -> Blocks.WATER.defaultBlockState();
                        case CRYPT -> DungeonTraps.spikeState();
                        // seit 3.3.3: im Sandgrab Treibsand (zwei tief)
                        case TOMB -> io.github.sirschrolli.kingdomsatwar.registry.TempleGear.QUICKSAND.get().defaultBlockState();
                        // seit 3.3.4: im Spinnennest fangen Netze den Sturz
                        case NEST -> Blocks.COBWEB.defaultBlockState();
                        // seit 3.3.5: in der Pilzhöhle liegen unten Boviste – wer hineinfällt, dem puffen sie Sporen ins Gesicht
                        case FUNGAL -> io.github.sirschrolli.kingdomsatwar.registry.FungalGear.PUFFBALL.get().defaultBlockState();
                        // seit 3.3.6: im Uhrwerk liegen unten Sprungfedern – sie fangen den Sturz und schleudern wieder hinauf
                        case CLOCKWORK -> io.github.sirschrolli.kingdomsatwar.registry.ClockworkGear.SPRING_PLATE.get().defaultBlockState();
                    };
                    this.set(x, y0 - depth, z, bottom);
                    if (this.d.theme == DungeonTheme.TOMB) {
                        this.set(x, y0 - depth - 1, z, bottom);
                    }
                    if (this.d.theme == DungeonTheme.NEST && depth >= 2) {
                        this.set(x, y0 - depth + 1, z, bottom);
                    }
                }
            }
        }
        // die Stege: wo Durchgänge sind, ein Block breit durch die Mitte
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (this.d.plan.link(room.floor, room.i0, room.j0, dir) == null) {
                continue;
            }
            for (int dist = 0; dist <= 1; dist++) {
                this.set(cx + dir.getStepX() * dist, y0 - 1, cz + dir.getStepZ() * dist, this.slab(SlabType.TOP));
            }
        }
        this.set(cx, y0 - 1, cz, this.slab(SlabType.TOP));
        // eine Leiter aus der Spalte
        for (int y = y0 - depth + 1; y <= y0 - 1; y++) {
            this.set(cx - 1, y, cz - 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        }
    }

    // ---- Höhlen, Brücken, Inseln

    /** Eine Höhle (oder ein Tunnel): ringsum Fels, innen unregelmäßig ausgehöhlt, Tropfsteine; zu jedem Durchgang ein freier Weg. */
    private void cave(Room room, boolean tunnel) {
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        int y0 = DungeonBuilder.y0(room);
        int h = room.height;
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int e = Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
                int wall = 1 + (DungeonStyle.roll(x, 11, z) < 45 ? 1 : 0) + (DungeonStyle.roll(z, 13, x) < 15 ? 1 : 0);
                int top = h - (e <= 2 ? 2 + DungeonStyle.roll(x, 5, z) % 2 : e <= 4 ? 1 : 0) - (DungeonStyle.roll(x, 7, z) < 10 ? 1 : 0);
                for (int y = y0 - 2; y <= y0 + h + 1; y++) {
                    boolean hollow = !tunnel && e > wall && y >= y0 && y < y0 + top;
                    if (y == y0 - 1) {
                        this.set(x, y, z, e == 0 ? this.rock(x, y, z) : this.caveFloor(x, z));
                    } else {
                        this.set(x, y, z, hollow ? air : this.rock(x, y, z));
                    }
                }
            }
        }
        // die Ecken und das Kreuz jedes Felds werden sicher frei (dort steht die Einrichtung, dort führen die Wege)
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                int cx = i * CELL + 7;
                int cz = j * CELL + 7;
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    boolean open = this.d.plan.link(room.floor, i, j, dir) != null || room.covers(i + dir.getStepX(), j + dir.getStepZ());
                    if (!open) {
                        continue;
                    }
                    for (int dist = -1; dist <= CELL / 2; dist++) {
                        for (int w = -1; w <= 1; w++) {
                            int x = cx + dir.getStepX() * dist + (dir.getAxis() == Direction.Axis.Z ? w : 0);
                            int z = cz + dir.getStepZ() * dist + (dir.getAxis() == Direction.Axis.X ? w : 0);
                            if (x <= x0 || x >= x1 || z <= z0 || z >= z1) {
                                continue;
                            }
                            int high = tunnel ? 4 + (DungeonStyle.roll(x, 9, z) < 30 ? 1 : 0) : 4;
                            for (int y = y0; y < y0 + high; y++) {
                                this.set(x, y, z, air);
                            }
                            this.set(x, y0 - 1, z, this.caveFloor(x, z));
                        }
                    }
                }
                if (!tunnel) {
                    for (int[] q : new int[][] {{2, 2}, {10, 2}, {2, 10}, {10, 10}}) {
                        for (int dx = 0; dx <= 2; dx++) {
                            for (int dz = 0; dz <= 2; dz++) {
                                for (int y = y0; y < y0 + 3; y++) {
                                    this.set(i * CELL + q[0] + dx, y, j * CELL + q[1] + dz, air);
                                }
                            }
                        }
                    }
                }
            }
        }
        // Tropfsteine (nicht in den Ecken, nicht auf den Wegen)
        if (!tunnel) {
            for (int k = 0; k < 8 * room.cells(); k++) {
                int x = x0 + 2 + this.d.random.nextInt(Math.max(1, x1 - x0 - 3));
                int z = z0 + 2 + this.d.random.nextInt(Math.max(1, z1 - z0 - 3));
                int u = Math.floorMod(x - x0, CELL);
                int v = Math.floorMod(z - z0, CELL);
                boolean zone = (u >= 2 && u <= 4 || u >= 10 && u <= 12) && (v >= 2 && v <= 4 || v >= 10 && v <= 12);
                boolean path = u >= 5 && u <= 9 || v >= 5 && v <= 9;
                if (zone || path) {
                    // von der Decke darf es trotzdem hängen
                    this.drip(x, y0, z, h, false);
                    continue;
                }
                this.drip(x, y0, z, h, true);
            }
        }
    }

    /** Ein Tropfstein: von der Decke, und wenn {@code floor}, auch vom Boden. */
    private void drip(int x, int y0, int z, int h, boolean floor) {
        for (int y = y0 + h - 1; y > y0 + 2; y--) {
            if (!this.air(x, y, z)) {
                continue;
            }
            if (this.air(x, y + 1, z)) {
                return;
            }
            this.set(x, y, z, this.d.theme == DungeonTheme.ICE ? ModBlocks.ICICLE.get().defaultBlockState()
                    : Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.DOWN));
            break;
        }
        if (floor && this.air(x, y0, z) && !this.air(x, y0 - 1, z)) {
            this.set(x, y0, z, this.d.theme == DungeonTheme.ICE ? Blocks.PACKED_ICE.defaultBlockState()
                    : Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.UP));
        }
    }

    /** Eine Brücke über den Abgrund: ein Steg (drei breit) von jedem Durchgang zur Mitte, mit Brüstung, ohne Mauern und Decke. */
    private void bridge(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int cx = room.i0 * CELL + 7;
        int cz = room.j0 * CELL + 7;
        int x0 = room.i0 * CELL;
        int z0 = room.j0 * CELL;
        // erst die Stege (und die Mitte), dann die Brüstung – nur wo kein Steg ist (sonst stünde sie quer im Weg eines anderen)
        for (int pass = 0; pass < 2; pass++) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (this.d.plan.link(room.floor, room.i0, room.j0, dir) == null) {
                    continue;
                }
                for (int dist = -1; dist <= CELL / 2 - 1; dist++) {
                    for (int w = -2; w <= 2; w++) {
                        int x = cx + dir.getStepX() * dist + (dir.getAxis() == Direction.Axis.Z ? w : 0);
                        int z = cz + dir.getStepZ() * dist + (dir.getAxis() == Direction.Axis.X ? w : 0);
                        if (x <= x0 || x >= x0 + CELL || z <= z0 || z >= z0 + CELL) {
                            continue;
                        }
                        if (pass == 0 && Math.abs(w) <= 1) {
                            this.set(x, y0 - 1, z, this.d.style.floor(x, z));
                            this.set(x, y0 - 2, z, this.slab(SlabType.TOP));
                        } else if (pass == 1 && Math.abs(w) == 2 && this.air(x, y0 - 1, z)) {
                            this.set(x, y0 - 1, z, this.d.style.trim());
                            this.set(x, y0, z, this.railing());
                        }
                    }
                }
            }
            if (pass == 0) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        this.set(cx + dx, y0 - 1, cz + dz, this.d.style.floor(cx + dx, cz + dz));
                    }
                }
            }
        }
        // die Mitte: ein Pfeiler hinab ins Dunkel, Laternen auf den Ecken
        for (int y = y0 - 8; y <= y0 - 2; y++) {
            this.set(cx, y, cz, this.d.style.pillar());
        }
        for (int[] p : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
            if (this.air(cx + p[0], y0 - 1, cz + p[1])) {
                this.set(cx + p[0], y0 - 1, cz + p[1], this.d.style.trim());
                this.set(cx + p[0], y0, cz + p[1], this.railing());
                this.set(cx + p[0], y0 + 1, cz + p[1], this.d.style.light(room.floor).setValue(net.minecraft.world.level.block.LanternBlock.HANGING,
                        false));
            }
        }
    }

    /** Unter einer Insel: der Fels, auf dem sie steht, nach unten schmaler werdend. */
    private void islandBase(Room room) {
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        int y0 = DungeonBuilder.y0(room);
        for (int depth = 1; depth <= 7; depth++) {
            int y = y0 - 2 - depth;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    int e = Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
                    int jag = DungeonStyle.roll(x, y, z) % 3;
                    if (e >= depth + jag - 1) {
                        this.set(x, y, z, this.rock(x, y, z));
                    }
                }
            }
        }
    }

    // ---- oben

    /** Eine Leiter von {@code from} bis {@code to} an einer Wand (an der ruhigen Seite, zwei Schritte aus der Ecke). */
    private void ladder(Room room, int from, int to) {
        Direction side = this.quietSide(room);
        int x;
        int z;
        Direction facing;
        // (fünf Schritte aus der Ecke: neben dem Wandpfeiler, vor dem Kreuz in der Mitte – nicht hinter Pfeiler und Eckmöbeln versteckt)
        switch (side) {
            case NORTH -> {
                x = DungeonBuilder.x0(room) + 5;
                z = DungeonBuilder.z0(room) + 1;
                facing = Direction.SOUTH;
            }
            case SOUTH -> {
                x = DungeonBuilder.x0(room) + 5;
                z = DungeonBuilder.z1(room) - 1;
                facing = Direction.NORTH;
            }
            case WEST -> {
                x = DungeonBuilder.x0(room) + 1;
                z = DungeonBuilder.z0(room) + 5;
                facing = Direction.EAST;
            }
            default -> {
                x = DungeonBuilder.x1(room) - 1;
                z = DungeonBuilder.z0(room) + 5;
                facing = Direction.WEST;
            }
        }
        for (int y = from; y <= to; y++) {
            this.set(x, y, z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing));
        }
        // davor bleibt Platz, um an die Leiter zu treten
        if (from == DungeonBuilder.y0(room)) {
            for (int y = from; y <= from + 1; y++) {
                this.set(x + facing.getStepX(), y, z + facing.getStepZ(), Blocks.AIR.defaultBlockState());
            }
        }
    }

    /** Oben (auf Galerie oder Zwischengeschoss) eine Truhe und Kerzen – wer hinaufsteigt, findet etwas. */
    private void upperChest(Room room, int y, int inset) {
        int x = DungeonBuilder.x1(room) - inset;
        int z = DungeonBuilder.z1(room) - inset;
        if (room.form == Form.MEZZANINE) {
            Direction side = this.quietSide(room);
            x = switch (side) {
                case WEST -> DungeonBuilder.x0(room) + 2;
                case EAST -> DungeonBuilder.x1(room) - 2;
                default -> DungeonBuilder.x1(room) - 3;
            };
            z = switch (side) {
                case NORTH -> DungeonBuilder.z0(room) + 2;
                case SOUTH -> DungeonBuilder.z1(room) - 2;
                default -> DungeonBuilder.z1(room) - 3;
            };
        }
        if (this.air(x, y, z) && !this.air(x, y - 1, z)) {
            this.b().chest(x, y, z, DungeonBuilder.chest(Direction.NORTH), ModLootTables.DUNGEON_ROOM);
            if (this.air(x - 1, y, z)) {
                this.set(x - 1, y, z, DungeonBuilder.candles(2));
            }
        }
    }
}
