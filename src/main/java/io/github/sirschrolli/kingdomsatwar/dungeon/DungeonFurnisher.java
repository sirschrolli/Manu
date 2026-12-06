package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonDartTrapBlock;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonSpikesBlock;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonVentBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Link;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.Mirrors;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/**
 * Die Einrichtung der Räume eines Dungeons (seit 3.2.5). Jede Art hat ihre eigenen Kammern – je vier Spielarten, reihum vergeben:
 *
 * <ul>
 *   <li>Gruft: Sargkammer, Beinhaus, Bibliothek, Zellen</li>
 *   <li>Schmiede: Esse, Waffenkammer, Lavakanal, Gießerei</li>
 *   <li>Eis: Eissäulen, gefrorene Bibliothek, Eisgelage, Kristallgrotte</li>
 *   <li>Versunkenes: Becken, Aquarium, Schiffswrack, Gezeitenbecken</li>
 * </ul>
 *
 * Dazu Wachstuben, Quartiere und Übungsplätze, Säulenhallen, Festsäle und Statuenhallen, Schatzkammern, Schreine, verborgene
 * Kammern, die Spiegelkammern, die Hallen der Wächter mit ihrem Podest vor dem Gitter und die Halle des Endgegners. Möbel stehen in
 * den vier Ecken eines Felds – das Kreuz durch die Mitte, auf das die Durchgänge führen, bleibt frei.
 */
public final class DungeonFurnisher {
    private static final int CELL = DungeonRealm.CELL;
    /** Woran man die Wächter und den Endgegner eines Dungeons erkennt. */
    public static final String BOSS_TAG = "kaw_dungeon_boss";
    /** Dazu die Ebene: {@code kaw_dungeon_floor_<Ebene>}. */
    public static final String FLOOR_TAG = "kaw_dungeon_floor_";
    /** Woran man die Gegner eines Dungeons erkennt. */
    public static final String MOB_TAG = "kaw_dungeon_mob";

    private final DungeonBuilder d;
    private final VillageBuilder b;
    private final DungeonStyle s;
    private final DungeonTheme theme;
    private final RandomSource random;

    DungeonFurnisher(DungeonBuilder d) {
        this.d = d;
        this.b = d.b;
        this.s = d.style;
        this.theme = d.theme;
        this.random = d.random;
    }

    void furnish(Room room) {
        if (room.kind == Kind.PASSAGE) {
            this.passage(room);
            return;
        }
        this.lights(room);
        switch (room.kind) {
            case START -> this.start(room);
            case STAIRS, LANDING -> this.stairwell(room);
            case CHAMBER -> this.chamber(room);
            case GUARD -> this.guard(room);
            case TRAP -> this.trapRoom(room);
            case TREASURE -> this.treasure(room);
            case SHRINE -> this.shrine(room);
            case HALL -> this.hall(room);
            case MIRROR -> this.mirror(room);
            case LAIR -> this.lair(room);
            case BOSS -> this.boss(room);
            case VAULT -> this.vault(room);
            case SECRET -> this.secret(room);
            default -> { }
        }
        if (room.kind == Kind.START || room.kind == Kind.GUARD || room.kind == Kind.HALL || room.kind == Kind.LAIR || room.kind == Kind.BOSS
                || room.kind == Kind.VAULT) {
            this.banners(room);
        }
        boolean plain = room.kind == Kind.CHAMBER || room.kind == Kind.GUARD || room.kind == Kind.TREASURE || room.kind == Kind.SHRINE
                || room.kind == Kind.HALL;
        if (this.d.bane == DungeonBane.HEALING_SPRINGS && plain && room.id % 3 == 0) {
            this.spring(room);
        }
        if (this.d.bane == DungeonBane.FALSE_DOORS && (plain || room.kind == Kind.TRAP) && room.id % 2 == 0) {
            this.falseDoor(room);
        }
    }

    // =====================================================================================
    // Was Flüche und Segen am Bau ändern
    // =====================================================================================

    /**
     * Heilquellen: In jedem dritten Raum sprudelt eine Quelle – ein Becken aus Stufen, in der Mitte Wasser über Seelensand (es sprudelt),
     * darüber ein sanftes Licht. Wer darin steht, heilt schnell ({@link DungeonBaneEvents}).
     */
    private void spring(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int cx = (DungeonBuilder.x0(room) + DungeonBuilder.x1(room)) / 2;
        int cz = (DungeonBuilder.z0(room) + DungeonBuilder.z1(room)) / 2;
        for (int[] o : new int[][] {{0, 0}, {0, 3}, {3, 0}, {0, -3}, {-3, 0}, {3, 3}, {-3, 3}, {3, -3}, {-3, -3}, {0, 5}, {5, 0}, {0, -5}, {-5, 0}}) {
            int x = cx + o[0];
            int z = cz + o[1];
            if (this.springFits(x, y0, z)) {
                // ein Brunnen: an den Ecken Pfeilerstümpfe mit brennenden Kerzen, dazwischen ein Rand aus Stufen
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx != 0 && dz != 0) {
                            this.set(x + dx, y0, z + dz, this.s.trim());
                            this.set(x + dx, y0 + 1, z + dz, DungeonBuilder.candles(2 + Math.floorMod(dx + dz * 3, 2)));
                        } else if (dx != 0 || dz != 0) {
                            this.set(x + dx, y0, z + dz, this.slab(SlabType.BOTTOM));
                        }
                    }
                }
                this.set(x, y0 - 1, z, Blocks.SOUL_SAND);
                this.set(x, y0, z, Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(net.minecraft.world.level.block.BubbleColumnBlock.DRAG_DOWN, false));
                this.set(x, y0 + 1, z, Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 10));
                return;
            }
        }
    }

    /** Passt ein Becken (3 × 3) an diese Stelle? Frei bis zwei Blöcke hoch, darunter fester Boden. */
    private boolean springFits(int x, int y0, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockState floor = this.b.get(x + dx, y0 - 1, z + dz);
                if (!this.b.get(x + dx, y0, z + dz).isAir() || !this.b.get(x + dx, y0 + 1, z + dz).isAir() || floor.isAir() || floor.liquid()
                        || floor.getBlock() instanceof DungeonSpikesBlock) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Falsche Türen: In einer Mauer, hinter der kein Raum liegt, sitzt eine Tür – dahinter nur eine enge Kammer, am Ende eine Truhe als
     * Köder, der Boden aus Stachelplatten. Wer hineingeht, den spießen sie auf ({@link DungeonShifts}).
     */
    private void falseDoor(Room room) {
        DungeonPlan plan = this.d.plan;
        int y0 = DungeonBuilder.y0(room);
        List<Direction> dirs = new ArrayList<>(Direction.Plane.HORIZONTAL.stream().toList());
        net.minecraft.util.Util.shuffle(dirs, this.random);
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                for (Direction dir : dirs) {
                    int ni = i + dir.getStepX();
                    int nj = j + dir.getStepZ();
                    if (room.covers(ni, nj) || ni < 0 || nj < 0 || ni >= plan.grid || nj >= plan.grid || plan.roomAt(room.floor, ni, nj) != null) {
                        continue;
                    }
                    // die Tür in der Mitte der Mauer, die Kammer dahinter (drei breit, drei tief, vier hoch)
                    int doorX = i * CELL + CELL / 2 + dir.getStepX() * (CELL / 2);
                    int doorZ = j * CELL + CELL / 2 + dir.getStepZ() * (CELL / 2);
                    Direction side = dir.getClockWise();
                    if (!this.b.get(doorX - dir.getStepX(), y0, doorZ - dir.getStepZ()).isAir()
                            || !this.b.get(doorX - dir.getStepX(), y0 + 1, doorZ - dir.getStepZ()).isAir()) {
                        continue;
                    }
                    for (int d = 1; d <= 4; d++) {
                        for (int w = -2; w <= 2; w++) {
                            int x = doorX + dir.getStepX() * d + side.getStepX() * w;
                            int z = doorZ + dir.getStepZ() * d + side.getStepZ() * w;
                            for (int y = y0 - 2; y <= y0 + 4; y++) {
                                boolean shell = d == 4 || Math.abs(w) == 2 || y <= y0 - 2 || y >= y0 + 4;
                                BlockState state;
                                if (shell) {
                                    state = this.s.wall(x, y, z);
                                } else if (y == y0 - 1) {
                                    state = this.s.floor(x, z);
                                } else if (y == y0) {
                                    state = DungeonTraps.spikeState();
                                } else {
                                    state = Blocks.AIR.defaultBlockState();
                                }
                                this.set(x, y, z, state);
                            }
                        }
                    }
                    // der Köder hinten in der Kammer (auf den Stachelplatten), die Tür in der Mauer
                    this.chestAt(doorX + dir.getStepX() * 3, y0, doorZ + dir.getStepZ() * 3, dir.getOpposite(), ModLootTables.DUNGEON_ROOM);
                    this.b.door(doorX, y0, doorZ, this.theme == DungeonTheme.FORGE ? Blocks.IRON_DOOR : Blocks.DARK_OAK_DOOR, dir.getOpposite());
                    this.set(doorX, y0 + 2, doorZ, this.s.trim());
                    return;
                }
            }
        }
    }

    /** Banner in der Farbe der Art: in der Mitte jeder Wand ohne Durchgang, hoch unter dem Gesims. */
    private void banners(Room room) {
        int y = DungeonBuilder.y0(room) + DungeonBuilder.height(room.kind) - 3;
        Block banner = Blocks.WALL_BANNER.pick(this.color());
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    if (room.covers(i + dir.getStepX(), j + dir.getStepZ()) || this.d.plan.link(room.floor, i, j, dir) != null) {
                        continue;
                    }
                    int x = i * CELL + CELL / 2 + dir.getStepX() * (CELL / 2 - 1);
                    int z = j * CELL + CELL / 2 + dir.getStepZ() * (CELL / 2 - 1);
                    if (this.b.get(x, y, z).isAir() && this.b.get(x, y - 1, z).isAir()) {
                        this.set(x, y, z, facing(banner, dir.getOpposite()));
                    }
                }
            }
        }
    }

    /** Die Farbe der Art (Teppiche, Banner). */
    private DyeColor color() {
        return switch (this.theme) {
            case CRYPT -> DyeColor.PURPLE;
            case FORGE -> DyeColor.RED;
            case ICE -> DyeColor.LIGHT_BLUE;
            case SUNKEN -> DyeColor.CYAN;
        };
    }

    // =====================================================================================
    // Kleine Hilfen
    // =====================================================================================

    private void set(int x, int y, int z, BlockState state) {
        this.b.set(x, y, z, state);
    }

    private void set(int x, int y, int z, Block block) {
        this.b.set(x, y, z, block.defaultBlockState());
    }

    private void column(int x, int z, int y0, int h, BlockState state) {
        for (int y = y0; y < y0 + h; y++) {
            this.set(x, y, z, state);
        }
    }

    private BlockState stairs(Direction facing, Half half) {
        return VillageBuilder.stairs(this.s.stairs(), facing, half);
    }

    private BlockState slab(SlabType type) {
        return DungeonBuilder.slab(this.s.slab(), type);
    }

    private static BlockState facing(Block block, Direction facing) {
        return block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing);
    }

    private static BlockState skull(Block skull, int rotation) {
        return skull.defaultBlockState().setValue(SkullBlock.ROTATION, Math.floorMod(rotation, 16));
    }

    /** Der Teppich der Art. */
    private BlockState carpet() {
        return Blocks.CARPET.pick(this.color()).defaultBlockState();
    }

    /** Ein Feuerbecken: Seelenfeuer in Eis und Tiefe, sonst Glut. */
    private BlockState brazier() {
        Block fire = this.theme == DungeonTheme.ICE || this.theme == DungeonTheme.SUNKEN ? Blocks.SOUL_CAMPFIRE : Blocks.CAMPFIRE;
        return fire.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false);
    }

    /** Die vier Ecken eines Felds: je die innere Ecke eines Vierecks von {@code size} Blöcken (Abstand {@code inset} zur Mauer). */
    private static int[][] quadrants(int inset) {
        return new int[][] {{inset, inset}, {CELL - inset, inset}, {inset, CELL - inset}, {CELL - inset, CELL - inset}};
    }

    /** Liegt ein Durchgang in dieser Mauer des Felds (i, j)? */
    private boolean door(Room room, int i, int j, Direction dir) {
        return this.d.plan.link(room.floor, i, j, dir) != null;
    }

    // =====================================================================================
    // Licht
    // =====================================================================================

    /** Vier Laternen je Feld, von der Decke (in der Tiefe fahl); Hallen haben Kronleuchter. */
    private void lights(Room room) {
        if (room.kind == Kind.BOSS || room.kind == Kind.HALL || room.kind == Kind.LAIR || room.kind == Kind.MIRROR) {
            return;
        }
        int y0 = DungeonBuilder.y0(room);
        int h = DungeonBuilder.height(room.kind);
        boolean shaft = room.kind == Kind.STAIRS || room.kind == Kind.LANDING;
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                for (int[] p : new int[][] {{4, 4}, {10, 4}, {4, 10}, {10, 10}}) {
                    if (!shaft && (p[0] + p[1]) % 2 == 0 && this.random.nextInt(4) == 0) {
                        continue;
                    }
                    this.d.lantern(i * CELL + p[0], y0 + h - 2, j * CELL + p[1], room.floor);
                }
            }
        }
    }

    /** Im Gang hängt in der Mitte eine Laterne; hier und da liegt Schutt; mancher hat an der Kreuzung ein Stachelfeld. */
    private void passage(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int cx = room.i0 * CELL + CELL / 2;
        int cz = room.j0 * CELL + CELL / 2;
        this.d.lantern(cx, y0 + 3, cz, room.floor);
        DungeonTraps.Layout layout = DungeonTraps.layout(this.d.plan, room, this.d.bane);
        if (layout != null) {
            for (BlockPos p : layout.spikes()) {
                this.set(p.getX(), p.getY(), p.getZ(), DungeonTraps.spikeState());
            }
            return;
        }
        if (this.random.nextInt(3) == 0) {
            int dx = this.random.nextBoolean() ? -1 : 1;
            this.set(cx + dx, y0, cz + (this.random.nextBoolean() ? -1 : 1), this.slab(SlabType.BOTTOM));
        }
    }

    // =====================================================================================
    // Ankunft, Treppen
    // =====================================================================================

    /** Die Ankunft: das Tor zurück in der Nordmauer, davor ein Muster im Boden, an den Seiten Wächterstatuen. */
    private void start(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = room.i0 * CELL;
        int z0 = room.j0 * CELL;
        this.d.exitGate(x0 + CELL / 2, y0, z0, Direction.Axis.X, Direction.SOUTH);
        this.floorRose(x0 + CELL / 2, y0, z0 + CELL / 2 + 1);
        for (int[] p : new int[][] {{3, 4}, {11, 4}}) {
            this.statue(x0 + p[0], y0, z0 + p[1], Direction.SOUTH);
        }
    }

    /** Eine Wächterstatue: Sockel, Leib aus Säulenstein, ein Kopf (Schädel der Art) obenauf. */
    private void statue(int x, int y0, int z, Direction facing) {
        this.set(x, y0, z, this.s.trim());
        this.set(x, y0 + 1, z, this.s.pillar());
        this.set(x, y0 + 2, z, this.s.pillar());
        Block head = this.theme == DungeonTheme.FORGE ? Blocks.WITHER_SKELETON_SKULL : Blocks.SKELETON_SKULL;
        this.set(x, y0 + 3, z, skull(head, facing.get2DDataValue() * 4));
    }

    /** Ein Muster in der Mitte des Bodens: ein Ring aus Zierstein. */
    private void floorRose(int cx, int y0, int cz) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int r = Math.abs(dx) + Math.abs(dz);
                if (r == 2 || (Math.abs(dx) == 2 && Math.abs(dz) == 2)) {
                    this.set(cx + dx, y0 - 1, cz + dz, this.s.trim());
                }
            }
        }
        this.set(cx, y0 - 1, cz, this.s.pillar());
    }

    /** Kopf und Fuß einer Wendeltreppe: die Mitte bleibt frei, in den Ecken Urnen und Kerzen. */
    private void stairwell(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = room.i0 * CELL;
        int z0 = room.j0 * CELL;
        for (int[] q : quadrants(2)) {
            this.set(x0 + q[0], y0, z0 + q[1], this.theme == DungeonTheme.SUNKEN ? Blocks.SEA_LANTERN.defaultBlockState()
                    : Blocks.DECORATED_POT.defaultBlockState());
        }
        if (room.kind == Kind.STAIRS) {
            // unter dem Loch der Treppe: ein Ring aus Zierstein im Boden
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == 3) {
                        this.set(x0 + 7 + dx, y0 - 1, z0 + 7 + dz, this.s.trim());
                    }
                }
            }
        }
    }

    // =====================================================================================
    // Kammern
    // =====================================================================================

    private void chamber(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = room.i0 * CELL;
        int z0 = room.j0 * CELL;
        int h = DungeonBuilder.height(room.kind);
        int v = Math.floorMod(room.variant, 4);
        switch (this.theme) {
            case CRYPT -> {
                switch (v) {
                    case 0 -> this.coffinChamber(x0, y0, z0, h);
                    case 1 -> this.ossuary(x0, y0, z0, h);
                    case 2 -> this.library(room, x0, y0, z0, h, false);
                    default -> this.cells(x0, y0, z0, h);
                }
                this.webs(room, y0 + h - 1);
            }
            case FORGE -> {
                switch (v) {
                    case 0 -> this.hearth(x0, y0, z0, h);
                    case 1 -> this.armory(room, x0, y0, z0, h);
                    case 2 -> this.lavaChannel(room, x0, y0, z0, h);
                    default -> this.foundry(x0, y0, z0, h);
                }
            }
            case ICE -> {
                switch (v) {
                    case 0 -> this.iceColumns(x0, y0, z0, h);
                    case 1 -> this.library(room, x0, y0, z0, h, true);
                    case 2 -> this.frozenFeast(x0, y0, z0);
                    default -> this.crystalGrotto(x0, y0, z0, h);
                }
                this.snow(room, y0);
                this.icicles(room, y0 + h - 1);
            }
            case SUNKEN -> {
                switch (v) {
                    case 0 -> this.pool(x0 + 5, y0, z0 + 5, 5, 5);
                    case 1 -> this.aquarium(x0, y0, z0);
                    case 2 -> this.shipwreck(x0, y0, z0);
                    default -> this.tidePools(x0, y0, z0);
                }
            }
        }
        if (this.random.nextInt(3) == 0) {
            int[] q = quadrants(3)[this.random.nextInt(4)];
            int cx = x0 + q[0];
            int cz = z0 + q[1];
            if (this.b.get(cx, y0, cz).isAir()) {
                this.chestAt(cx, y0, cz, cz < z0 + 7 ? Direction.SOUTH : Direction.NORTH, ModLootTables.DUNGEON_ROOM);
            }
        }
        this.mobs(room, this.random.nextInt(3));
    }

    // ---- Gruft

    /** Vier Sarkophage in den Ecken, darauf Kerzen, Urnen an den Wänden. */
    private void coffinChamber(int x0, int y0, int z0, int h) {
        for (int[] p : new int[][] {{3, 3}, {10, 3}, {3, 11}, {10, 11}}) {
            this.sarcophagus(x0 + p[0], y0, z0 + p[1]);
        }
        for (int[] q : quadrants(2)) {
            if (this.random.nextBoolean()) {
                this.set(x0 + q[0], y0, z0 + q[1] + (q[1] < 7 ? 3 : -3), Blocks.DECORATED_POT.defaultBlockState());
            }
        }
    }

    /** Ein Sarkophag (zwei lang, in x), darauf Kerzen oder ein Schädel. */
    private void sarcophagus(int x, int y0, int z) {
        for (int dx = 0; dx < 2; dx++) {
            this.set(x + dx, y0, z, this.s.pillar());
            this.set(x + dx, y0 + 1, z, this.slab(SlabType.BOTTOM));
        }
        if (this.random.nextBoolean()) {
            this.set(x, y0 + 2, z, DungeonBuilder.candles(1 + this.random.nextInt(3)));
        } else {
            this.set(x + 1, y0 + 2, z, skull(Blocks.SKELETON_SKULL, this.random.nextInt(16)));
        }
    }

    /** Das Beinhaus: Knochenhaufen in den Ecken, Schädel darauf und davor, Seelenlaternen. */
    private void ossuary(int x0, int y0, int z0, int h) {
        BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
        for (int[] c : new int[][] {{2, 2, 1, 1}, {12, 2, -1, 1}, {2, 12, 1, -1}, {12, 12, -1, -1}}) {
            int x = x0 + c[0];
            int z = z0 + c[1];
            for (int a = 0; a < 3; a++) {
                for (int bb = 0; bb < 3 - a; bb++) {
                    this.set(x + a * c[2], y0, z + bb * c[3], bone);
                }
            }
            this.set(x, y0 + 1, z, bone);
            this.set(x + c[2], y0 + 1, z, bone);
            this.set(x, y0 + 1, z + c[3], bone);
            this.set(x, y0 + 2, z, skull(Blocks.SKELETON_SKULL, this.random.nextInt(16)));
            this.set(x + 2 * c[2], y0 + 1, z, skull(Blocks.SKELETON_SKULL, this.random.nextInt(16)));
            this.set(x + c[2], y0 + 2, z, Blocks.SOUL_LANTERN.defaultBlockState());
        }
        // vor den Wänden: Schädelreihen auf Stufen
        for (int[] p : new int[][] {{5, 2}, {9, 2}, {5, 12}, {9, 12}}) {
            this.set(x0 + p[0], y0, z0 + p[1], this.slab(SlabType.BOTTOM));
            if (this.random.nextBoolean()) {
                this.set(x0 + p[0], y0 + 1, z0 + p[1], skull(Blocks.SKELETON_SKULL, this.random.nextInt(16)));
            }
        }
    }

    /** Eine Bibliothek: Regale an den Wänden (wo keine Tür ist), ein Lesepult, ein Tisch mit Kerzen ({@code frozen}: vereist). */
    private void library(Room room, int x0, int y0, int z0, int h, boolean frozen) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            boolean open = this.door(room, room.i0, room.j0, dir);
            for (int k = 2; k <= 12; k++) {
                if (k == 4 || k == 10 || open && k >= 5 && k <= 9) {
                    continue;
                }
                int x = switch (dir) {
                    case EAST -> x0 + CELL - 1;
                    case WEST -> x0 + 1;
                    default -> x0 + k;
                };
                int z = switch (dir) {
                    case SOUTH -> z0 + CELL - 1;
                    case NORTH -> z0 + 1;
                    default -> z0 + k;
                };
                for (int y = y0; y < y0 + 3; y++) {
                    BlockState shelf = frozen && DungeonStyle.roll(x, y, z) < 25 ? Blocks.PACKED_ICE.defaultBlockState()
                            : DungeonStyle.roll(x, y, z) < 12 ? Blocks.CHISELED_BOOKSHELF.defaultBlockState() : Blocks.BOOKSHELF.defaultBlockState();
                    this.set(x, y, z, shelf);
                }
                this.set(x, y0 + 3, z, frozen ? Blocks.SNOW.defaultBlockState() : this.slab(SlabType.BOTTOM));
            }
        }
        // ein Lesepult und ein Tisch mit Kerzen, Stühle davor
        this.set(x0 + 4, y0, z0 + 5, facing(Blocks.LECTERN, Direction.SOUTH).setValue(LecternBlock.HAS_BOOK, false));
        this.set(x0 + 10, y0, z0 + 9, ModBlocks.OAK_TABLE.get().defaultBlockState());
        this.set(x0 + 10, y0 + 1, z0 + 9, DungeonBuilder.candles(3));
        this.set(x0 + 9, y0, z0 + 9, facing(ModBlocks.OAK_CHAIR.get(), Direction.WEST));
    }

    /** Zellen: zwei Gitterverliese in gegenüberliegenden Ecken, darin Ketten, Stroh und Gebeine; dazwischen die Folterbank. */
    private void cells(int x0, int y0, int z0, int h) {
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        for (int[] c : new int[][] {{2, 2, 1}, {12, 12, -1}}) {
            int cx = x0 + c[0];
            int cz = z0 + c[1];
            int s = c[2];
            // Gitter auf den beiden offenen Seiten (vier mal vier)
            for (int k = 0; k <= 3; k++) {
                for (int y = y0; y < y0 + 3; y++) {
                    this.set(cx + 3 * s, y, cz + k * s, bars);
                    this.set(cx + k * s, y, cz + 3 * s, bars);
                }
            }
            this.set(cx + s, y0, cz + s, Blocks.HAY_BLOCK.defaultBlockState());
            this.set(cx, y0, cz, skull(Blocks.SKELETON_SKULL, this.random.nextInt(16)));
            this.column(cx + 2 * s, cz, y0 + 1, h - 2, DungeonBuilder.chain());
            this.set(cx, y0, cz + 2 * s, Blocks.CAULDRON.defaultBlockState());
        }
        // die Folterbank in den anderen Ecken
        this.set(x0 + 11, y0, z0 + 3, Blocks.GRINDSTONE.defaultBlockState());
        this.set(x0 + 3, y0, z0 + 11, facing(Blocks.ANVIL, Direction.NORTH));
        this.column(x0 + 11, z0 + 4, y0 + 2, h - 3, DungeonBuilder.chain());
    }

    // ---- Schmiede

    /** Die Esse: ein Lavabecken in einer Ecke, Amboss, Schmiedetisch, Schleifstein, Hochofen, Ketten. */
    private void hearth(int x0, int y0, int z0, int h) {
        this.lavaBasin(x0 + 10, y0, z0 + 3, 2, 2);
        this.set(x0 + 3, y0, z0 + 3, facing(Blocks.ANVIL, Direction.EAST));
        this.set(x0 + 3, y0, z0 + 4, Blocks.SMITHING_TABLE.defaultBlockState());
        this.set(x0 + 2, y0, z0 + 3, Blocks.GRINDSTONE.defaultBlockState());
        this.set(x0 + 11, y0, z0 + 11, facing(Blocks.BLAST_FURNACE, Direction.NORTH));
        this.set(x0 + 12, y0, z0 + 11, facing(Blocks.BLAST_FURNACE, Direction.NORTH));
        this.set(x0 + 3, y0, z0 + 11, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        this.set(x0 + 2, y0, z0 + 11, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        this.set(x0 + 2, y0 + 1, z0 + 11, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        this.column(x0 + 4, z0 + 10, y0 + 2, h - 2, DungeonBuilder.chain());
    }

    /** Die Waffenkammer: Speerständer (Blitzableiter), Fässer, Schleifsteine, ein Amboss, Eisenblöcke. */
    private void armory(Room room, int x0, int y0, int z0, int h) {
        for (int[] q : new int[][] {{2, 2, 1}, {12, 12, -1}}) {
            for (int k = 0; k < 4; k++) {
                this.set(x0 + q[0] + k * q[2], y0, z0 + q[1], this.s.slab() != null ? this.slab(SlabType.BOTTOM) : Blocks.AIR.defaultBlockState());
                this.set(x0 + q[0] + k * q[2], y0 + 1, z0 + q[1], Blocks.LIGHTNING_ROD.waxed().weathered().defaultBlockState());
            }
        }
        this.set(x0 + 11, y0, z0 + 3, facing(Blocks.ANVIL, Direction.NORTH));
        this.set(x0 + 12, y0, z0 + 2, Blocks.GRINDSTONE.defaultBlockState());
        this.set(x0 + 2, y0, z0 + 11, Blocks.IRON_BLOCK.defaultBlockState());
        this.set(x0 + 3, y0, z0 + 12, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        this.set(x0 + 2, y0, z0 + 12, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        this.set(x0 + 2, y0 + 1, z0 + 12, Blocks.SMITHING_TABLE.defaultBlockState());
    }

    /**
     * Ein Lavakanal quer durch die Kammer (in der Achse ohne Durchgang, sonst mit Brücke): zwei breit, ein tief, mit Brüstung, über der
     * Mitte eine Brücke aus Stufen.
     */
    private void lavaChannel(Room room, int x0, int y0, int z0, int h) {
        boolean alongZ = !this.door(room, room.i0, room.j0, Direction.NORTH) && !this.door(room, room.i0, room.j0, Direction.SOUTH)
                || this.random.nextBoolean();
        for (int k = 2; k <= 12; k++) {
            for (int w = 10; w <= 11; w++) {
                int x = alongZ ? x0 + w : x0 + k;
                int z = alongZ ? z0 + k : z0 + w;
                boolean bridge = k >= 6 && k <= 8;
                this.set(x, y0 - 1, z, Blocks.LAVA.defaultBlockState());
                if (bridge) {
                    this.set(x, y0, z, this.slab(SlabType.BOTTOM));
                }
            }
            if (!(k >= 6 && k <= 8)) {
                int x = alongZ ? x0 + 9 : x0 + k;
                int z = alongZ ? z0 + k : z0 + 9;
                this.set(x, y0, z, this.s.railing().defaultBlockState());
            }
        }
        this.set(alongZ ? x0 + 4 : x0 + 3, y0, alongZ ? z0 + 3 : z0 + 4, facing(Blocks.ANVIL, alongZ ? Direction.NORTH : Direction.EAST));
        this.column(alongZ ? x0 + 10 : x0 + 3, alongZ ? z0 + 3 : z0 + 10, y0 + 2, h - 2, DungeonBuilder.chain());
    }

    /** Die Gießerei: Kessel voll Lava an einer Wand, Hochöfen, Trichter darüber, Ketten. */
    private void foundry(int x0, int y0, int z0, int h) {
        for (int k : new int[] {2, 3, 11, 12}) {
            this.set(x0 + k, y0, z0 + 2, Blocks.LAVA_CAULDRON.defaultBlockState());
            this.set(x0 + k, y0 + 2, z0 + 2, Blocks.HOPPER.defaultBlockState());
            this.column(x0 + k, z0 + 2, y0 + 3, h - 3, DungeonBuilder.chain());
        }
        for (int k : new int[] {2, 3, 11, 12}) {
            this.set(x0 + k, y0, z0 + 12, facing(Blocks.BLAST_FURNACE, Direction.NORTH));
        }
        this.set(x0 + 3, y0, z0 + 11, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
    }

    // ---- Eis

    /** Säulen aus blauem Eis in den Ecken. */
    private void iceColumns(int x0, int y0, int z0, int h) {
        for (int[] q : quadrants(3)) {
            this.column(x0 + q[0], z0 + q[1], y0, h, Blocks.BLUE_ICE.defaultBlockState());
            this.set(x0 + q[0] + 1, y0, z0 + q[1], Blocks.PACKED_ICE.defaultBlockState());
            this.set(x0 + q[0], y0, z0 + q[1] + 1, Blocks.PACKED_ICE.defaultBlockState());
        }
    }

    /** Das Eisgelage: zwei Tafeln aus Packeis in den Ecken, Stühle aus Stufen, darauf erloschene Kerzen und gefrorene Speisen. */
    private void frozenFeast(int x0, int y0, int z0) {
        for (int[] t : new int[][] {{2, 3}, {9, 11}}) {
            for (int k = 0; k < 4; k++) {
                int x = x0 + t[0] + k;
                int z = z0 + t[1];
                this.set(x, y0, z, Blocks.PACKED_ICE.defaultBlockState());
                this.set(x, y0 + 1, z, k % 2 == 0 ? Blocks.CANDLE.defaultBlockState() : Blocks.SNOW.defaultBlockState());
                this.set(x, y0, z - 1, this.stairs(Direction.NORTH, Half.BOTTOM));
                this.set(x, y0, z + 1, this.stairs(Direction.SOUTH, Half.BOTTOM));
            }
        }
    }

    /** Die Kristallgrotte: Zacken aus Eis wachsen aus Boden und Decke. */
    private void crystalGrotto(int x0, int y0, int z0, int h) {
        for (int[] q : quadrants(3)) {
            int x = x0 + q[0];
            int z = z0 + q[1];
            int tall = 2 + this.random.nextInt(3);
            this.column(x, z, y0, tall, Blocks.BLUE_ICE.defaultBlockState());
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (this.random.nextInt(3) != 0) {
                    this.column(x + dir.getStepX(), z + dir.getStepZ(), y0, 1 + this.random.nextInt(tall), Blocks.PACKED_ICE.defaultBlockState());
                }
            }
            this.column(x, z, y0 + h - 2, 2, Blocks.PACKED_ICE.defaultBlockState());
            this.set(x, y0 + h - 3, z, ModBlocks.ICICLE.get().defaultBlockState());
        }
    }

    // ---- Versunkenes

    /** Ein Aquarium: zwei gläserne Becken voller Wasser mit lebenden Korallen. */
    private void aquarium(int x0, int y0, int z0) {
        Block[][] corals = {{Blocks.TUBE_CORAL_BLOCK, Blocks.BRAIN_CORAL_FAN}, {Blocks.FIRE_CORAL_BLOCK, Blocks.HORN_CORAL_FAN},
                {Blocks.BUBBLE_CORAL_BLOCK, Blocks.TUBE_CORAL_FAN}};
        for (int[] t : new int[][] {{2, 2}, {9, 9}}) {
            for (int dx = 0; dx < 4; dx++) {
                for (int dz = 0; dz < 4; dz++) {
                    boolean rim = dx == 0 || dz == 0 || dx == 3 || dz == 3;
                    int x = x0 + t[0] + dx;
                    int z = z0 + t[1] + dz;
                    for (int y = y0; y < y0 + 3; y++) {
                        this.set(x, y, z, rim ? Blocks.GLASS.defaultBlockState() : Blocks.WATER.defaultBlockState());
                    }
                    if (rim) {
                        this.set(x, y0 + 3, z, this.slab(SlabType.BOTTOM));
                    } else {
                        Block[] coral = corals[(dx + dz + t[0]) % corals.length];
                        this.set(x, y0, z, coral[0]);
                        this.set(x, y0 + 1, z, coral[1].defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
                    }
                }
            }
        }
        this.set(x0 + 11, y0, z0 + 3, Blocks.SEA_LANTERN.defaultBlockState());
        this.set(x0 + 3, y0, z0 + 11, Blocks.SEA_LANTERN.defaultBlockState());
    }

    /** Ein Schiffswrack: ein zerbrochener Rumpf aus Fichtenholz, Spanten, ein umgestürzter Mast, Fässer. */
    private void shipwreck(int x0, int y0, int z0) {
        BlockState plank = Blocks.SPRUCE_PLANKS.defaultBlockState();
        // der Rumpf in der Nordwestecke: Kiel und Spanten
        for (int k = 2; k <= 5; k++) {
            this.set(x0 + k, y0, z0 + 3, plank);
            this.set(x0 + k, y0, z0 + 2, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH, Half.BOTTOM));
            this.set(x0 + k, y0, z0 + 4, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH, Half.BOTTOM));
            if (k % 2 == 0) {
                this.set(x0 + k, y0 + 1, z0 + 2, Blocks.SPRUCE_FENCE.defaultBlockState());
                this.set(x0 + k, y0 + 1, z0 + 4, Blocks.SPRUCE_FENCE.defaultBlockState());
            }
        }
        // der Mast liegt quer in der Südostecke
        for (int k = 9; k <= 12; k++) {
            this.set(x0 + k, y0, z0 + 11, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
                    .setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        }
        this.set(x0 + 12, y0 + 1, z0 + 11, Blocks.WOOL.pick(DyeColor.WHITE).defaultBlockState());
        this.set(x0 + 11, y0, z0 + 3, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
        this.set(x0 + 12, y0, z0 + 3, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.WEST));
        this.set(x0 + 3, y0, z0 + 11, DungeonBuilder.pickles(3));
    }

    /** Gezeitenbecken: vier kleine Becken mit Seegras und Seegurken, dazwischen Prismarinbrocken. */
    private void tidePools(int x0, int y0, int z0) {
        for (int[] q : new int[][] {{2, 2}, {10, 2}, {2, 10}, {10, 10}}) {
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) {
                    int x = x0 + q[0] + dx;
                    int z = z0 + q[1] + dz;
                    this.set(x, y0 - 1, z, (dx + dz) % 2 == 0 ? Blocks.SEAGRASS.defaultBlockState()
                            : DungeonBuilder.pickles(2).setValue(SeaPickleBlock.WATERLOGGED, true));
                }
            }
            this.set(x0 + q[0] + 2, y0, z0 + q[1], Blocks.PRISMARINE.defaultBlockState());
        }
    }

    // =====================================================================================
    // Wachräume
    // =====================================================================================

    private void guard(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = room.i0 * CELL;
        int z0 = room.j0 * CELL;
        switch (Math.floorMod(room.variant, 3)) {
            case 0 -> {
                // die Wachstube: ein Tisch mit Bänken, Würfel und Kerzen, Fässer, Waffen an der Wand
                for (int k = 9; k <= 11; k++) {
                    this.set(x0 + k, y0, z0 + 10, ModBlocks.OAK_TABLE.get().defaultBlockState());
                    this.set(x0 + k, y0, z0 + 9, facing(ModBlocks.OAK_BENCH.get(), Direction.SOUTH));
                    this.set(x0 + k, y0, z0 + 11, facing(ModBlocks.OAK_BENCH.get(), Direction.NORTH));
                }
                this.set(x0 + 10, y0 + 1, z0 + 10, DungeonBuilder.candles(2));
                for (int[] p : new int[][] {{2, 2}, {2, 3}, {3, 2}}) {
                    this.set(x0 + p[0], y0, z0 + p[1], Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
                }
                this.set(x0 + 12, y0, z0 + 2, Blocks.GRINDSTONE.defaultBlockState());
            }
            case 1 -> {
                // das Quartier: Pritschen an zwei Wänden, eine Truhe für jeden (nur eine ist voll)
                for (int[] p : new int[][] {{2, 2}, {2, 4}, {11, 10}, {11, 12}}) {
                    this.b.bed(x0 + p[0], y0, z0 + p[1], Blocks.BED.pick(this.theme == DungeonTheme.ICE ? DyeColor.LIGHT_GRAY : DyeColor.BROWN),
                            p[0] < 7 ? Direction.EAST : Direction.WEST);
                }
                this.set(x0 + 4, y0, z0 + 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
                this.set(x0 + 10, y0, z0 + 12, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            }
            default -> {
                // der Übungsplatz: Strohpuppen auf Pfählen, Zielscheiben
                for (int[] p : new int[][] {{3, 3}, {11, 3}, {3, 11}}) {
                    this.set(x0 + p[0], y0, z0 + p[1], Blocks.OAK_FENCE.defaultBlockState());
                    this.set(x0 + p[0], y0 + 1, z0 + p[1], Blocks.HAY_BLOCK.defaultBlockState());
                    this.set(x0 + p[0], y0 + 2, z0 + p[1], facing(Blocks.CARVED_PUMPKIN, Direction.SOUTH));
                }
                this.set(x0 + 11, y0, z0 + 12, Blocks.TARGET.defaultBlockState());
                this.set(x0 + 12, y0, z0 + 12, Blocks.TARGET.defaultBlockState());
                this.set(x0 + 12, y0 + 1, z0 + 12, Blocks.TARGET.defaultBlockState());
            }
        }
        this.mobs(room, 3 + this.random.nextInt(3));
    }

    // =====================================================================================
    // Fallenräume (die Fallen selbst setzt DungeonTraps)
    // =====================================================================================

    private void trapRoom(Room room) {
        DungeonTraps.Layout layout = DungeonTraps.layout(this.d.plan, room, this.d.bane);
        if (layout == null) {
            return;
        }
        int y0 = layout.y0();
        int h = DungeonBuilder.height(room.kind);
        switch (layout.type()) {
            case SPIKE_FIELD -> {
                for (BlockPos p : layout.spikes()) {
                    this.set(p.getX(), p.getY(), p.getZ(), DungeonTraps.spikeState());
                }
                // Gebeine derer, die den Takt nicht lasen
                for (int i = room.i0; i <= room.i1; i++) {
                    for (int j = room.j0; j <= room.j1; j++) {
                        int[] q = quadrants(3)[this.random.nextInt(4)];
                        this.set(i * CELL + q[0], y0 + 1, j * CELL + q[1], skull(Blocks.SKELETON_SKULL, this.random.nextInt(16)));
                        this.set(i * CELL + q[0], y0, j * CELL + q[1], DungeonTraps.spikeState());
                    }
                }
            }
            case DART_GALLERY -> {
                for (int i = room.i0; i <= room.i1; i++) {
                    for (int j = room.j0; j <= room.j1; j++) {
                        for (int[] p : new int[][] {{5, 5}, {9, 5}, {5, 9}, {9, 9}}) {
                            this.column(i * CELL + p[0], j * CELL + p[1], y0, h, this.s.pillar());
                            this.set(i * CELL + p[0], y0, j * CELL + p[1], this.s.trim());
                        }
                    }
                }
                if (layout.plate() != null && this.d.bane != DungeonBane.HIDDEN_PLATES) {
                    BlockPos p = layout.plate();
                    this.set(p.getX(), p.getY(), p.getZ(), this.plate());
                }
                this.mobs(room, this.random.nextInt(2));
            }
            case VENTS -> {
                BlockState vent = Dungeons.DUNGEON_VENT.get().defaultBlockState().setValue(DungeonVentBlock.THEME, this.theme);
                for (BlockPos p : layout.ventsA()) {
                    this.set(p.getX(), p.getY(), p.getZ(), vent);
                }
                for (BlockPos p : layout.ventsB()) {
                    this.set(p.getX(), p.getY(), p.getZ(), vent);
                }
                this.mobs(room, this.random.nextInt(2));
            }
            case PIT -> this.pit(room, layout);
            default -> { }
        }
        BlockState dart = Dungeons.DUNGEON_DART_TRAP.get().defaultBlockState().setValue(DungeonDartTrapBlock.THEME, this.theme);
        for (DungeonTraps.Dart d : layout.darts()) {
            this.set(d.pos().getX(), d.pos().getY(), d.pos().getZ(), dart.setValue(DungeonDartTrapBlock.FACING, d.facing()));
        }
    }

    /** Die Druckplatte der Art. */
    private BlockState plate() {
        return switch (this.theme) {
            case FORGE -> Blocks.POLISHED_BLACKSTONE_PRESSURE_PLATE.defaultBlockState();
            default -> Blocks.STONE_PRESSURE_PLATE.defaultBlockState();
        };
    }

    /**
     * Der Abgrund: Der Boden innerhalb des Rings an den Wänden wird zur Grube (drei tief) – unten Lava (Schmiede), Pulverschnee (Eis),
     * Wasser über Magma, das hinabzieht (Versunkenes), oder Stacheln (Gruft). Hinüber führen nur die Bröckelpfade; in den Ecken Leitern.
     */
    private void pit(Room room, DungeonTraps.Layout layout) {
        int y0 = layout.y0();
        int x0 = layout.x0();
        int x1 = layout.x1();
        int z0 = layout.z0();
        int z1 = layout.z1();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = x0 + 1; x <= x1 - 1; x++) {
            for (int z = z0 + 1; z <= z1 - 1; z++) {
                boolean inner = x >= x0 + 2 && x <= x1 - 2 && z >= z0 + 2 && z <= z1 - 2;
                this.set(x, y0 - 4, z, this.theme == DungeonTheme.SUNKEN && inner ? Blocks.MAGMA_BLOCK.defaultBlockState() : this.s.wall(x, y0 - 4, z));
                if (!inner) {
                    this.set(x, y0 - 3, z, this.s.wall(x, y0 - 3, z));
                    this.set(x, y0 - 2, z, this.s.wall(x, y0 - 2, z));
                    continue;
                }
                switch (this.theme) {
                    case FORGE -> {
                        this.set(x, y0 - 3, z, Blocks.LAVA.defaultBlockState());
                        this.set(x, y0 - 2, z, air);
                    }
                    case ICE -> {
                        this.set(x, y0 - 3, z, Blocks.POWDER_SNOW.defaultBlockState());
                        this.set(x, y0 - 2, z, air);
                    }
                    case SUNKEN -> {
                        this.set(x, y0 - 3, z, Blocks.WATER.defaultBlockState());
                        this.set(x, y0 - 2, z, Blocks.WATER.defaultBlockState());
                    }
                    case CRYPT -> {
                        this.set(x, y0 - 3, z, DungeonTraps.spikeState().setValue(DungeonSpikesBlock.EXTENDED, true));
                        this.set(x, y0 - 2, z, air);
                    }
                }
                this.set(x, y0 - 1, z, air);
            }
        }
        // die Pfade aus Bröckelplatten
        for (BlockPos p : layout.crumble()) {
            this.set(p.getX(), p.getY(), p.getZ(), this.s.floor(p.getX(), p.getZ()));
        }
        // Leitern in den Ecken jedes Felds (an der Wand der Grube)
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                for (int[] c : new int[][] {{2, 2, 0}, {12, 2, 0}, {2, 12, 1}, {12, 12, 1}}) {
                    int x = i * CELL + c[0];
                    int z = j * CELL + c[1];
                    if (x < x0 + 2 || x > x1 - 2 || z < z0 + 2 || z > z1 - 2 || !this.b.get(x, y0 - 1, z).isAir()) {
                        continue;
                    }
                    Direction facing = c[2] == 0 ? Direction.SOUTH : Direction.NORTH;
                    // nur wo dahinter (zur Wand hin) der Ring ist
                    if (z - facing.getStepZ() > z0 + 1 && z - facing.getStepZ() < z1 - 1) {
                        continue;
                    }
                    for (int y = y0 - 2; y <= y0 - 1; y++) {
                        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, facing);
                        if (this.theme == DungeonTheme.SUNKEN && y == y0 - 2) {
                            ladder = ladder.setValue(BlockStateProperties.WATERLOGGED, true);
                        }
                        this.set(x, y, z, ladder);
                    }
                }
            }
        }
    }

    // =====================================================================================
    // Schätze, Schreine, Verstecke
    // =====================================================================================

    private void treasure(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int cx = room.i0 * CELL + CELL / 2;
        int cz = room.j0 * CELL + CELL / 2;
        // ein Podest mit der Truhe, rundherum Kerzen
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                this.set(cx + dx, y0, cz + dz, this.slab(SlabType.BOTTOM));
            }
        }
        this.set(cx, y0, cz, this.s.trim());
        Direction door = this.facingDoor(room);
        this.chestAt(cx, y0 + 1, cz, door, ModLootTables.DUNGEON_TREASURE);
        BlockState light = this.theme == DungeonTheme.SUNKEN ? DungeonBuilder.pickles(3) : DungeonBuilder.candles(3);
        for (int[] p : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
            this.set(cx + p[0], y0 + 1, cz + p[1], light);
        }
        // gegenüber der Tür die verschlossene Schatztruhe (seit 3.2.5): Ein Gewölbeschlüssel öffnet sie – die Wächter tragen ihn
        this.lockedChest(cx - door.getStepX() * 4, y0, cz - door.getStepZ() * 4, door);
        this.mobs(room, 1);
    }

    /** Eine verschlossene Schatztruhe (mit der Vorderseite nach {@code facing}). */
    private void lockedChest(int x, int y, int z, Direction facing) {
        this.set(x, y, z, io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.LOCKED_CHEST.get().defaultBlockState()
                .setValue(io.github.sirschrolli.kingdomsatwar.dungeon.spoils.LockedChestBlock.FACING, facing));
    }

    private void shrine(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int cx = room.i0 * CELL + CELL / 2;
        int cz = room.j0 * CELL + CELL / 2;
        // ein Altar mit Kerzen, davor ein Becken mit Wasser
        this.set(cx, y0, cz + 2, this.s.trim());
        this.set(cx - 1, y0, cz + 2, this.stairs(Direction.EAST, Half.BOTTOM));
        this.set(cx + 1, y0, cz + 2, this.stairs(Direction.WEST, Half.BOTTOM));
        this.set(cx, y0 + 1, cz + 2, DungeonBuilder.candles(4));
        this.set(cx, y0, cz - 1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        this.floorRose(cx, y0, cz);
    }

    private void secret(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int cx = room.i0 * CELL + CELL / 2;
        int cz = room.j0 * CELL + CELL / 2;
        this.chestAt(cx, y0, cz, this.facingDoor(room), ModLootTables.DUNGEON_SECRET);
        this.set(cx - 2, y0, cz, DungeonBuilder.candles(2));
        this.set(cx + 2, y0, cz, DungeonBuilder.candles(3));
        this.webs(room, y0 + DungeonBuilder.height(room.kind) - 1);
    }

    // =====================================================================================
    // Hallen
    // =====================================================================================

    private void hall(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int h = DungeonBuilder.height(room.kind);
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        boolean alongX = room.width() > room.length();
        int length = alongX ? x1 - x0 : z1 - z0;
        int v = Math.floorMod(room.variant, 3);
        // zwei Reihen Säulen der Länge nach, dazwischen Kronleuchter
        for (int k = 4; k < length - 2; k += 4) {
            for (int side : new int[] {4, 10}) {
                int x = alongX ? x0 + k : x0 + side;
                int z = alongX ? z0 + side : z0 + k;
                if (v == 2) {
                    // die Statuenhalle: statt Säulen Statuen
                    this.statue(x, y0, z, alongX ? (side == 4 ? Direction.SOUTH : Direction.NORTH) : (side == 4 ? Direction.EAST : Direction.WEST));
                } else {
                    this.column(x, z, y0, h, this.s.pillar());
                    this.set(x, y0, z, this.s.trim());
                    this.set(x, y0 + h - 1, z, this.s.trim());
                }
            }
            if (k + 2 < length - 2) {
                int lx = alongX ? x0 + k + 2 : x0 + CELL / 2;
                int lz = alongX ? z0 + CELL / 2 : z0 + k + 2;
                this.b.hang(lx, y0 + h - 3, lz, ModBlocks.CHANDELIER.get().defaultBlockState());
            }
        }
        if (v == 1) {
            // der Festsaal: eine lange Tafel in der Mitte, Stühle, Kerzen
            for (int k = 6; k <= length - 6; k++) {
                int x = alongX ? x0 + k : x0 + CELL / 2;
                int z = alongX ? z0 + CELL / 2 : z0 + k;
                this.set(x, y0, z, ModBlocks.OAK_TABLE.get().defaultBlockState());
                if (k % 3 == 0) {
                    this.set(x, y0 + 1, z, DungeonBuilder.candles(1 + this.random.nextInt(3)));
                }
                if (k % 2 == 0) {
                    Direction a = alongX ? Direction.NORTH : Direction.WEST;
                    this.set(x - a.getStepX(), y0, z - a.getStepZ(), facing(ModBlocks.OAK_CHAIR.get(), a));
                    this.set(x + a.getStepX(), y0, z + a.getStepZ(), facing(ModBlocks.OAK_CHAIR.get(), a.getOpposite()));
                }
            }
        } else if (v == 2) {
            // die Statuenhalle: ein Läufer in der Farbe der Art
            for (int k = 2; k <= length - 2; k++) {
                for (int w = -1; w <= 1; w++) {
                    int x = alongX ? x0 + k : x0 + CELL / 2 + w;
                    int z = alongX ? z0 + CELL / 2 + w : z0 + k;
                    if (this.b.get(x, y0, z).isAir()) {
                        this.set(x, y0, z, this.carpet());
                    }
                }
            }
        }
        this.mobs(room, 4 + this.random.nextInt(3));
        if (this.random.nextBoolean()) {
            int cx = alongX ? x0 + 3 : x0 + 2;
            int cz = alongX ? z0 + 2 : z0 + 3;
            this.chestAt(cx, y0, cz, alongX ? Direction.SOUTH : Direction.EAST, ModLootTables.DUNGEON_ROOM);
        }
    }

    // =====================================================================================
    // Die Spiegelkammer
    // =====================================================================================

    /** Die Mauer mit dem großen Spiegel (und dem Versteck dahinter): eine ohne Durchgang, je nach Spielart eine andere. */
    public static Direction mirrorWall(DungeonPlan plan, Room room) {
        Direction[] order = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int k = 0; k < 4; k++) {
            Direction dir = order[Math.floorMod(room.variant + k, 4)];
            if (plan.link(room.floor, room.i0, room.j0, dir) == null) {
                return dir;
            }
        }
        return Direction.NORTH;
    }

    /** Eine Stelle (in Raumkoordinaten des Felds: Versatz u längs der Mauer, Abstand t von ihr) als Weltposition relativ zur Ecke. */
    private static int[] onWall(Room room, Direction wall, int u, int t) {
        int x0 = room.i0 * CELL;
        int z0 = room.j0 * CELL;
        return switch (wall) {
            case NORTH -> new int[] {x0 + u, z0 + t};
            case SOUTH -> new int[] {x0 + u, z0 + CELL - t};
            case WEST -> new int[] {x0 + t, z0 + u};
            default -> new int[] {x0 + CELL - t, z0 + u};
        };
    }

    /** Die Blöcke des großen Spiegels (Weltkoordinaten), hinter dem der Schatz liegt: drei breit, drei hoch. */
    static List<BlockPos> mirrorDoor(DungeonPlan plan, int index, Room room) {
        List<BlockPos> list = new ArrayList<>();
        Direction wall = mirrorWall(plan, room);
        BlockPos corner = DungeonRealm.corner(index);
        int y0 = DungeonBuilder.y0(room);
        for (int u = 6; u <= 8; u++) {
            int[] p = onWall(room, wall, u, 3);
            for (int y = y0; y < y0 + 3; y++) {
                list.add(corner.offset(p[0], y, p[1]));
            }
        }
        return list;
    }

    /** Wo die Spiegelbilder aus dem Glas treten (Weltkoordinaten): vor den Spiegeln an den Wänden. */
    static List<Vec3> mirrorSpots(DungeonPlan plan, int index, Room room) {
        List<Vec3> list = new ArrayList<>();
        BlockPos corner = DungeonRealm.corner(index);
        int y0 = DungeonBuilder.y0(room);
        Direction big = mirrorWall(plan, room);
        for (Direction wall : Direction.Plane.HORIZONTAL) {
            if (plan.link(room.floor, room.i0, room.j0, wall) != null) {
                continue;
            }
            int t = wall == big ? 5 : 3;
            for (int u : wall == big ? new int[] {7} : new int[] {3, 11}) {
                int[] p = onWall(room, wall, u, t);
                list.add(new Vec3(corner.getX() + p[0] + 0.5, y0, corner.getZ() + p[1] + 0.5));
            }
        }
        return list;
    }

    /**
     * Die Spiegelkammer: an jeder Mauer ohne Durchgang Spiegel aus Spiegelglas in Rahmen, an einer der große Spiegel – drei Schritte
     * vor der Mauer, dahinter in einer Nische eine Truhe. Ein Kronleuchter, ein Muster im Boden. Wer eintritt, dem treten seine
     * Spiegelbilder entgegen ({@link DungeonWorlds}); sind alle zersprungen, zerspringt auch der große Spiegel.
     */
    private void mirror(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int h = DungeonBuilder.height(room.kind);
        Direction big = mirrorWall(this.d.plan, room);
        BlockState glass = Mirrors.MIRROR_GLASS.get().defaultBlockState();
        for (Direction wall : Direction.Plane.HORIZONTAL) {
            if (this.d.plan.link(room.floor, room.i0, room.j0, wall) != null) {
                continue;
            }
            if (wall == big) {
                // der große Spiegel: eine Wand drei Schritte vor der Mauer, darin das Glas; dahinter die Nische mit der Truhe
                for (int u = 5; u <= 9; u++) {
                    for (int y = y0; y < y0 + 5; y++) {
                        int[] p = onWall(room, wall, u, 3);
                        boolean pane = u >= 6 && u <= 8 && y < y0 + 3;
                        this.set(p[0], y, p[1], pane ? glass : this.s.trim());
                    }
                    for (int t = 1; t <= 2; t++) {
                        int[] p = onWall(room, wall, u, t);
                        this.set(p[0], y0 + 4, p[1], this.s.trim());
                    }
                }
                // die Seiten der Nische
                for (int t = 1; t <= 2; t++) {
                    for (int y = y0; y < y0 + 4; y++) {
                        int[] l = onWall(room, wall, 5, t);
                        int[] r = onWall(room, wall, 9, t);
                        this.set(l[0], y, l[1], this.s.trim());
                        this.set(r[0], y, r[1], this.s.trim());
                    }
                }
                int[] c = onWall(room, wall, 7, 1);
                this.chestAt(c[0], y0, c[1], wall.getOpposite(), ModLootTables.DUNGEON_SECRET);
                int[] k = onWall(room, wall, 6, 1);
                this.set(k[0], y0, k[1], DungeonBuilder.candles(3));
                int[] k2 = onWall(room, wall, 8, 1);
                this.set(k2[0], y0, k2[1], Blocks.AMETHYST_CLUSTER.defaultBlockState());
            } else {
                // zwei schmale Spiegel (zwei breit, drei hoch) in Rahmen
                for (int[] span : new int[][] {{2, 3}, {11, 12}}) {
                    for (int u = span[0] - 1; u <= span[1] + 1; u++) {
                        for (int y = y0 - 1; y <= y0 + 3; y++) {
                            int[] p = onWall(room, wall, u, 1);
                            boolean pane = u >= span[0] && u <= span[1] && y >= y0 && y < y0 + 3;
                            if (u == 4 || u == 10) {
                                continue;   // dort steht der Wandpfeiler
                            }
                            this.set(p[0], y, p[1], pane ? glass : this.s.trim());
                        }
                    }
                }
            }
        }
        int cx = room.i0 * CELL + CELL / 2;
        int cz = room.j0 * CELL + CELL / 2;
        // ein Stern im Boden aus Spiegelglas und Zierstein
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz)) {
                    this.set(cx + dx, y0 - 1, cz + dz, (Math.abs(dx) + Math.abs(dz)) % 2 == 0 ? glass : this.s.trim());
                }
            }
        }
        this.b.hang(cx, y0 + h - 2, cz, ModBlocks.CHANDELIER.get().defaultBlockState());
    }

    // =====================================================================================
    // Die Hallen der Wächter und des Endgegners
    // =====================================================================================

    /**
     * Die Halle des Wächters: ein Läufer zum Podest vor dem Gitter, Säulen an beiden Seiten, Feuerbecken, Kronleuchter – und auf dem
     * Podest schläft der Wächter.
     */
    private void lair(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int h = DungeonBuilder.height(room.kind);
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        boolean alongX = room.width() > room.length();
        int length = alongX ? x1 - x0 : z1 - z0;
        // Säulen der Länge nach
        for (int k = 4; k < length - 2; k += 5) {
            for (int side : new int[] {3, 11}) {
                int x = alongX ? x0 + k : x0 + side;
                int z = alongX ? z0 + side : z0 + k;
                this.column(x, z, y0, h, this.s.pillar());
                this.set(x, y0, z, this.s.trim());
                this.set(x, y0 + h - 1, z, this.s.trim());
            }
            if (k + 2 < length - 2) {
                int lx = alongX ? x0 + k + 2 : x0 + CELL / 2;
                int lz = alongX ? z0 + CELL / 2 : z0 + k + 2;
                this.b.hang(lx, y0 + h - 3, lz, ModBlocks.CHANDELIER.get().defaultBlockState());
            }
        }
        // das Podest vor dem Gitter
        DungeonPlan.GateSpot gate = this.d.plan.gate(room.floor);
        BlockPos dais = this.daisCenter(room, gate);
        Direction toGate = gate != null ? gate.dir() : Direction.NORTH;
        // (fünf breit, drei tief: vorn eine Stufe, dahinter das Podest aus Zierstein)
        for (int a = -2; a <= 2; a++) {
            for (int bb = -1; bb <= 1; bb++) {
                int along = bb;
                int x = dais.getX() + (toGate.getAxis() == Direction.Axis.X ? along * toGate.getStepX() : a);
                int z = dais.getZ() + (toGate.getAxis() == Direction.Axis.X ? a : along * toGate.getStepZ());
                this.set(x, y0, z, bb == -1 ? this.slab(SlabType.BOTTOM) : this.s.trim());
            }
        }
        for (int a : new int[] {-3, 3}) {
            int x = dais.getX() + (toGate.getAxis() == Direction.Axis.X ? 0 : a);
            int z = dais.getZ() + (toGate.getAxis() == Direction.Axis.X ? a : 0);
            this.set(x, y0, z, this.s.trim());
            this.set(x, y0 + 1, z, this.brazier());
        }
        // ein Läufer vom Podest in die Halle
        for (int k = 2; k <= 8; k++) {
            int x = dais.getX() - toGate.getStepX() * k;
            int z = dais.getZ() - toGate.getStepZ() * k;
            if (x > x0 && x < x1 && z > z0 && z < z1 && this.b.get(x, y0, z).isAir()) {
                this.set(x, y0, z, this.carpet());
            }
        }
        Mob guardian = this.create(this.guardianType(room.floor), dais.getX(), y0 + 1, dais.getZ(), toGate.getOpposite().toYRot());
        if (guardian != null) {
            guardian.addTag(BOSS_TAG);
            guardian.addTag(FLOOR_TAG + room.floor);
            this.strengthen(guardian, 0.1 * room.floor, 0.05 * room.floor);
            this.b.spawn(guardian);
        }
    }

    /** Die Mitte des Podests: vier Schritte vor dem Gitter, in der Halle (Raumkoordinaten des Dungeons). */
    private BlockPos daisCenter(Room room, DungeonPlan.@org.jspecify.annotations.Nullable GateSpot gate) {
        if (gate == null) {
            return new BlockPos((DungeonBuilder.x0(room) + DungeonBuilder.x1(room)) / 2, 0, (DungeonBuilder.z0(room) + DungeonBuilder.z1(room)) / 2);
        }
        int cx = gate.i() * CELL + CELL / 2;
        int cz = gate.j() * CELL + CELL / 2;
        // vom Feld vor dem Gitter: das Gitter liegt in der Mauer in Richtung dir, das Podest vier Schritte davor
        int gx = cx + gate.dir().getStepX() * (CELL / 2);
        int gz = cz + gate.dir().getStepZ() * (CELL / 2);
        return new BlockPos(gx - gate.dir().getStepX() * 4, 0, gz - gate.dir().getStepZ() * 4);
    }

    /** Die Halle des Endgegners: ein Ring aus Säulen, Kronleuchter, ein Muster im Boden, Zierrat der Art – und er selbst. */
    private void boss(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int h = DungeonBuilder.height(room.kind);
        int x0 = DungeonBuilder.x0(room);
        int z0 = DungeonBuilder.z0(room);
        int size = 2 * CELL;
        for (int[] p : new int[][] {{6, 6}, {14, 5}, {22, 6}, {23, 14}, {22, 22}, {14, 23}, {6, 22}, {5, 14}}) {
            this.column(x0 + p[0], z0 + p[1], y0, h, this.s.pillar());
            this.set(x0 + p[0], y0, z0 + p[1], this.s.trim());
            this.set(x0 + p[0], y0 + h - 1, z0 + p[1], this.s.trim());
        }
        for (int[] p : new int[][] {{9, 9}, {19, 9}, {9, 19}, {19, 19}}) {
            this.b.hang(x0 + p[0], y0 + h - 4, z0 + p[1], ModBlocks.CHANDELIER.get().defaultBlockState());
        }
        this.floorRose(x0 + size / 2, y0, z0 + size / 2);
        // Zierrat in den vier Ecken
        for (int[] c : new int[][] {{3, 3}, {24, 3}, {3, 24}, {24, 24}}) {
            int x = x0 + c[0];
            int z = z0 + c[1];
            switch (this.theme) {
                case CRYPT -> {
                    this.sarcophagus(x - (c[0] > 14 ? 1 : 0), y0, z);
                    this.set(x, y0, z + (c[1] > 14 ? -2 : 2), this.brazier());
                }
                case FORGE -> this.lavaBasin(x - (c[0] > 14 ? 1 : 0), y0, z - (c[1] > 14 ? 1 : 0), 2, 2);
                case ICE -> {
                    this.column(x, z, y0, 4, Blocks.BLUE_ICE.defaultBlockState());
                    this.column(x + (c[0] > 14 ? -1 : 1), z, y0, 2, Blocks.PACKED_ICE.defaultBlockState());
                    this.column(x, z + (c[1] > 14 ? -1 : 1), y0, 3, Blocks.PACKED_ICE.defaultBlockState());
                }
                case SUNKEN -> this.pool(x - (c[0] > 14 ? 1 : 0), y0, z - (c[1] > 14 ? 1 : 0), 2, 2);
            }
        }
        Mob boss = this.create(this.bossType(), x0 + size / 2, y0, z0 + size / 2, 0.0f);
        if (boss != null) {
            boss.addTag(BOSS_TAG);
            boss.addTag(FLOOR_TAG + room.floor);
            this.strengthen(boss, 0.6, 0.25);
            this.b.spawn(boss);
        }
    }

    private void vault(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = room.i0 * CELL;
        int z0 = room.j0 * CELL;
        // das Tor zurück an einer Mauer ohne Durchgang, Gold und drei Truhen
        Direction wall = null;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (this.d.plan.link(room.floor, room.i0, room.j0, dir) == null) {
                wall = dir;
                break;
            }
        }
        if (wall != null) {
            int gx = wall == Direction.EAST ? x0 + CELL : wall == Direction.WEST ? x0 : x0 + CELL / 2;
            int gz = wall == Direction.SOUTH ? z0 + CELL : wall == Direction.NORTH ? z0 : z0 + CELL / 2;
            this.d.exitGate(gx, y0, gz, wall.getAxis() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z, wall.getOpposite());
        }
        int cx = x0 + CELL / 2;
        int cz = z0 + CELL / 2;
        for (int[] p : new int[][] {{-2, 0}, {0, 0}, {2, 0}}) {
            this.chestAt(cx + p[0], y0, cz + p[1], Direction.NORTH, ModLootTables.DUNGEON_VAULT);
        }
        // davor die verschlossene Schatztruhe (seit 3.2.5) – den Schlüssel trägt der Endgegner
        this.lockedChest(cx, y0, cz - 2, Direction.NORTH);
        for (int[] p : new int[][] {{-3, -2}, {3, -2}, {-3, 2}, {3, 2}}) {
            this.set(cx + p[0], y0, cz + p[1], this.random.nextBoolean() ? Blocks.GOLD_BLOCK : Blocks.RAW_GOLD_BLOCK);
        }
    }

    // =====================================================================================
    // Zierrat
    // =====================================================================================

    /** Spinnweben in den oberen Ecken. */
    private void webs(Room room, int y) {
        int x0 = DungeonBuilder.x0(room) + 2;
        int x1 = DungeonBuilder.x1(room) - 2;
        int z0 = DungeonBuilder.z0(room) + 2;
        int z1 = DungeonBuilder.z1(room) - 2;
        for (int[] p : new int[][] {{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}}) {
            if (this.random.nextInt(3) != 0 && this.b.get(p[0], y - 1, p[1]).isAir()) {
                this.set(p[0], y - 1, p[1], Blocks.COBWEB);
            }
        }
    }

    /** Ein Lavabecken im Boden (eine Lage tief), rundherum ein niedriger Rand. */
    private void lavaBasin(int x, int y0, int z, int w, int l) {
        for (int dx = -1; dx <= w; dx++) {
            for (int dz = -1; dz <= l; dz++) {
                boolean rim = dx == -1 || dz == -1 || dx == w || dz == l;
                if (rim) {
                    this.set(x + dx, y0, z + dz, this.slab(SlabType.BOTTOM));
                } else {
                    this.set(x + dx, y0 - 1, z + dz, Blocks.LAVA.defaultBlockState());
                }
            }
        }
    }

    /** Ein Wasserbecken im Boden mit Seegurken. */
    private void pool(int x, int y0, int z, int w, int l) {
        for (int dx = -1; dx <= w; dx++) {
            for (int dz = -1; dz <= l; dz++) {
                boolean rim = dx == -1 || dz == -1 || dx == w || dz == l;
                if (rim) {
                    this.set(x + dx, y0, z + dz, this.slab(SlabType.BOTTOM));
                } else {
                    this.set(x + dx, y0 - 1, z + dz, (dx + dz) % 3 == 0 ? DungeonBuilder.pickles(2).setValue(SeaPickleBlock.WATERLOGGED, true)
                            : Blocks.WATER.defaultBlockState());
                }
            }
        }
    }

    /** Schneewehen an den Wänden. */
    private void snow(Room room, int y0) {
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        for (int x = x0 + 2; x <= x1 - 2; x++) {
            for (int z = z0 + 2; z <= z1 - 2; z++) {
                boolean nearWall = x == x0 + 2 || x == x1 - 2 || z == z0 + 2 || z == z1 - 2;
                if (nearWall && this.b.get(x, y0, z).isAir() && !this.b.get(x, y0 - 1, z).isAir() && DungeonStyle.roll(x, y0, z) < 45) {
                    this.set(x, y0, z, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + DungeonStyle.roll(z, y0, x) % 3));
                }
            }
        }
    }

    /** Eiszapfen unter der Decke. */
    private void icicles(Room room, int y) {
        int x0 = DungeonBuilder.x0(room);
        int z0 = DungeonBuilder.z0(room);
        for (int k = 0; k < 6; k++) {
            int x = x0 + 3 + this.random.nextInt(CELL - 5);
            int z = z0 + 3 + this.random.nextInt(CELL - 5);
            if (this.b.get(x, y, z).isAir() && !this.b.get(x, y + 1, z).isAir()) {
                this.set(x, y, z, ModBlocks.ICICLE.get().defaultBlockState());
            }
        }
    }

    // =====================================================================================
    // Truhen und Wesen
    // =====================================================================================

    private void chestAt(int x, int y, int z, Direction facing, ResourceKey<LootTable> loot) {
        this.b.chest(x, y, z, DungeonBuilder.chest(facing), loot);
    }

    /** Wohin der erste Durchgang des Raums zeigt (die Truhe blickt zur Tür). */
    private Direction facingDoor(Room room) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            Link link = this.d.plan.link(room.floor, room.i0, room.j0, dir);
            if (link != null && link != Link.OPEN) {
                return dir;
            }
        }
        return Direction.NORTH;
    }

    /** Die Gegner der Art: was in den Räumen lauert. */
    private EntityType<? extends Mob> mobType() {
        return switch (this.theme) {
            case CRYPT -> this.random.nextInt(3) == 0 ? ModEntities.SKELETON.get() : ModEntities.ZOMBIE.get();
            case FORGE -> switch (this.random.nextInt(4)) {
                case 0 -> net.minecraft.world.entity.EntityTypes.BLAZE;
                case 1 -> net.minecraft.world.entity.EntityTypes.MAGMA_CUBE;
                default -> net.minecraft.world.entity.EntityTypes.WITHER_SKELETON;
            };
            case ICE -> this.random.nextInt(8) == 0 ? ModEntities.CAVE_TROLL.get() : ModEntities.STRAY.get();
            case SUNKEN -> this.random.nextInt(3) == 0 ? ModEntities.BOGGED.get() : ModEntities.DROWNED.get();
        };
    }

    /** Die Wächter der Art: jede Ebene ein anderer (der Samen mischt, wer wo wacht). */
    private EntityType<? extends Mob> guardianType(int floor) {
        List<EntityType<? extends Mob>> list = switch (this.theme) {
            case CRYPT -> List.of(ModEntities.BROOD_MOTHER.get(), ModEntities.SHADOW_ARCHIVIST.get(), ModEntities.CHAIN_LORD.get(),
                    ModEntities.MINOTAUR.get());
            case FORGE -> List.of(ModEntities.GORRAK.get(), ModEntities.MINOTAUR.get(), ModEntities.CHAIN_LORD.get(), ModEntities.BROOD_MOTHER.get());
            case ICE -> List.of(ModEntities.MINOTAUR.get(), ModEntities.VOID_KEEPER.get(), ModEntities.SHADOW_ARCHIVIST.get(),
                    ModEntities.CHAIN_LORD.get());
            case SUNKEN -> List.of(ModEntities.BROOD_MOTHER.get(), ModEntities.SHADOW_ARCHIVIST.get(), ModEntities.THORN_QUEEN.get(),
                    ModEntities.MINOTAUR.get());
        };
        int shift = (int) Math.floorMod(this.d.seed >>> 13, (long) list.size());
        return list.get((floor + shift) % list.size());
    }

    /** Der Endgegner der Art. */
    private EntityType<? extends Mob> bossType() {
        return switch (this.theme) {
            case CRYPT -> ModEntities.CRYPT_KING.get();
            case FORGE -> ModEntities.RUNE_WARDEN.get();
            case ICE -> ModEntities.TROLL_FATHER.get();
            case SUNKEN -> ModEntities.GHOST_CAPTAIN.get();
        };
    }

    /** Macht einen Wächter zäher und stärker (Anteile: 0,1 = zehn Prozent mehr). */
    private void strengthen(Mob mob, double health, double damage) {
        if (health > 0) {
            var attribute = mob.getAttribute(Attributes.MAX_HEALTH);
            if (attribute != null) {
                attribute.addPermanentModifier(new AttributeModifier(DungeonBane.MODIFIER.withSuffix("_depth"), health,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                mob.setHealth(mob.getMaxHealth());
            }
        }
        if (damage > 0) {
            var attribute = mob.getAttribute(Attributes.ATTACK_DAMAGE);
            if (attribute != null) {
                attribute.addPermanentModifier(new AttributeModifier(DungeonBane.MODIFIER.withSuffix("_depth"), damage,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    /** {@code count} Gegner im Raum (bei der Horde doppelt so viele), verteilt auf freie Stellen. */
    private void mobs(Room room, int count) {
        // (die Trugbilder kommen zu den echten Gegnern hinzu: jeder zweite ist falsch)
        if (this.d.bane == DungeonBane.HORDE || this.d.bane == DungeonBane.PHANTOMS) {
            count *= 2;
        }
        int y0 = DungeonBuilder.y0(room);
        int x0 = DungeonBuilder.x0(room);
        int z0 = DungeonBuilder.z0(room);
        int w = DungeonBuilder.x1(room) - x0;
        int l = DungeonBuilder.z1(room) - z0;
        List<int[]> spots = new ArrayList<>();
        for (int k = 0; k < count * 8 && spots.size() < count; k++) {
            int x = x0 + 3 + this.random.nextInt(Math.max(1, w - 5));
            int z = z0 + 3 + this.random.nextInt(Math.max(1, l - 5));
            if (this.b.get(x, y0, z).isAir() && this.b.get(x, y0 + 1, z).isAir() && !this.b.get(x, y0 - 1, z).isAir()
                    && !this.b.get(x, y0 - 1, z).liquid()) {
                spots.add(new int[] {x, z});
            }
        }
        int k = 0;
        for (int[] spot : spots) {
            Mob mob = this.create(this.mobType(), spot[0], y0, spot[1], this.random.nextFloat() * 360.0f);
            if (mob != null) {
                if (this.d.bane == DungeonBane.PHANTOMS && k++ % 2 == 1) {
                    mob.addTag(DungeonHaunts.PHANTOM_TAG);
                }
                this.b.spawn(mob);
            }
        }
    }

    /** Ein Wesen an der Stelle (x, y, z) des Dungeons, fertig ausgerüstet und an die Flüche angepasst. */
    private Mob create(EntityType<? extends Mob> type, int x, int y, int z, float yaw) {
        Mob mob = type.create(this.d.level, EntitySpawnReason.STRUCTURE);
        if (mob == null) {
            return null;
        }
        BlockPos pos = this.b.world(x, y, z);
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0f);
        mob.finalizeSpawn(this.d.level, this.d.level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
        mob.setPersistenceRequired();
        mob.addTag(MOB_TAG);
        switch (this.d.bane) {
            case TOUGH_BROOD -> {
                var health = mob.getAttribute(Attributes.MAX_HEALTH);
                if (health != null) {
                    health.addPermanentModifier(new AttributeModifier(DungeonBane.MODIFIER, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                    mob.setHealth(mob.getMaxHealth());
                }
            }
            case FRENZY -> {
                var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
                if (speed != null) {
                    speed.addPermanentModifier(new AttributeModifier(DungeonBane.MODIFIER, 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
                var damage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
                if (damage != null) {
                    damage.addPermanentModifier(new AttributeModifier(DungeonBane.MODIFIER, 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
            }
            default -> { }
        }
        return mob;
    }
}
