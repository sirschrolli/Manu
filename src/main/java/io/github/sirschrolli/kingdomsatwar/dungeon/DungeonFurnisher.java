package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonDartTrapBlock;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonSpikesBlock;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonVentBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Link;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ClockTower;
import io.github.sirschrolli.kingdomsatwar.registry.ClockworkGear;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.FungalGear;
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
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.HangingMossBlock;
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
    /**
     * Wie viel zäher und stärker die Wächter sind (Anteile; seit 3.3.2 mehr): schon auf der obersten Ebene ein Viertel mehr Leben und
     * 15 Prozent mehr Schaden, mit jeder Ebene darunter 12,5 und 7,5 Prozent dazu (bis 3.3.1: oben nichts, je Ebene 10 und 5 Prozent).
     */
    public static final double GUARDIAN_HEALTH = 0.25;
    public static final double GUARDIAN_HEALTH_PER_FLOOR = 0.125;
    public static final double GUARDIAN_DAMAGE = 0.15;
    public static final double GUARDIAN_DAMAGE_PER_FLOOR = 0.075;
    /** Der Endgegner: doppelt so viel Leben und 40 Prozent mehr Schaden (bis 3.3.1: 60 und 25 Prozent mehr). */
    public static final double BOSS_HEALTH = 1.0;
    public static final double BOSS_DAMAGE = 0.4;
    /** Die Kennung, unter der Wächter und Endgegner ihr Mehr an Leben und Schaden tragen. */
    public static final net.minecraft.resources.Identifier DEPTH_MODIFIER = DungeonBane.MODIFIER.withSuffix("_depth");

    private final DungeonBuilder d;
    private VillageBuilder b;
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

    /** Der Bauhelfer hat gewechselt (jeder Raum hat seinen eigenen). */
    void rebind() {
        this.b = this.d.b;
    }

    void furnish(Room room) {
        if (room.kind == Kind.PASSAGE) {
            this.passage(room);
            this.curses(room);
            return;
        }
        if (room.kind != Kind.DARK) {
            this.lights(room);
        }
        switch (room.kind) {
            case DARK -> this.darkRoom(room);
            case LIBRARY -> this.deepLibrary(room);
            case ALTAR -> this.altarRoom(room);
            case WELL -> this.wellRoom(room);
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
        if (room.kind == Kind.START || room.kind == Kind.LANDING) {
            this.reviveShrine(room);
        }
        if (room.kind == Kind.LANDING && goblinFloor(room.floor)) {
            this.goblinStall(room);
        }
        boolean plain = room.kind == Kind.CHAMBER || room.kind == Kind.GUARD || room.kind == Kind.TREASURE || room.kind == Kind.SHRINE
                || room.kind == Kind.HALL;
        if (this.d.has(DungeonBane.HEALING_SPRINGS) && plain && room.id % 3 == 0) {
            this.spring(room);
        }
        if (this.d.has(DungeonBane.FALSE_DOORS) && (plain || room.kind == Kind.TRAP) && room.id % 2 == 0) {
            this.falseDoor(room);
        }
        this.curses(room);
    }

    // =====================================================================================
    // Was die neuen Flüche (seit 3.2.10) am Bau ändern
    // =====================================================================================

    /** Schlamm in manchen Räumen, Abgründe und Falltüren in Gängen, Dornenranken in Bögen, Hebel und Türen in Nischen. */
    private void curses(Room room) {
        boolean plain = room.kind == Kind.CHAMBER || room.kind == Kind.GUARD || room.kind == Kind.TREASURE || room.kind == Kind.SHRINE
                || room.kind == Kind.HALL;
        if (this.d.has(DungeonBane.TOUGH_MUD) && plain && room.id % 3 == 0) {
            this.mud(room);
        }
        if (this.d.has(DungeonBane.CHASMS) && room.kind == Kind.PASSAGE && room.id % 2 == 0) {
            this.chasm(room);
        }
        if (this.d.has(DungeonBane.TRAPDOORS) && (room.kind == Kind.PASSAGE && room.id % 2 == 1
                || (room.kind == Kind.CHAMBER || room.kind == Kind.GUARD) && room.id % 3 == 1)) {
            this.pit(room);
        }
        if (this.d.has(DungeonBane.THORN_VINES)) {
            this.thorns(room);
        }
        if (this.d.has(DungeonBane.SWAPPED_LEVERS) && leverRoom(room)) {
            this.leverNiche(room);
        }
    }

    /** Vertauschte Hebel: Hat dieser Raum eine Nische mit eiserner Tür und einen Hebel daneben (jeder dritte schlichte Raum)? */
    public static boolean leverRoom(Room room) {
        return (room.kind == Kind.CHAMBER || room.kind == Kind.GUARD || room.kind == Kind.TREASURE || room.kind == Kind.SHRINE || room.kind == Kind.HALL)
                && Math.floorMod(room.id * 5 + 1, 3) == 0;
    }

    /** Der erste Bogen des Raums (Feld und Richtung, in fester Reihe) – oder {@code null}. */
    private int @org.jspecify.annotations.Nullable [] firstArch(Room room) {
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    if (!room.covers(i + dir.getStepX(), j + dir.getStepZ()) && this.d.plan.link(room.floor, i, j, dir) == Link.ARCH) {
                        return new int[] {i, j, dir.get2DDataValue()};
                    }
                }
            }
        }
        return null;
    }

    /** Zäher Schlamm: Flecken aus Schlamm im Boden (je vier mal vier, gut die Hälfte des Raums) – darauf geht es schwer voran. */
    private void mud(Room room) {
        int y0 = DungeonBuilder.y0(room);
        for (int x = DungeonBuilder.x0(room) + 2; x <= DungeonBuilder.x1(room) - 2; x++) {
            for (int z = DungeonBuilder.z0(room) + 2; z <= DungeonBuilder.z1(room) - 2; z++) {
                long patch = net.minecraft.world.level.levelgen.RandomSupport.mixStafford13(this.d.seed ^ (long) (x >> 2) * 0x9E3779B97F4A7C15L
                        ^ (long) (z >> 2) * 0xC2B2AE3D27D4EB4FL ^ room.id);
                if (Math.floorMod(patch, 10) >= 6 || Math.floorMod(x * 31 + z * 17, 11) == 0) {
                    continue;
                }
                BlockState floor = this.b.get(x, y0 - 1, z);
                if (this.b.get(x, y0, z).isAir() && !floor.isAir() && !floor.liquid() && !(floor.getBlock() instanceof DungeonSpikesBlock)
                        && floor.isCollisionShapeFullBlock(this.d.level, this.b.world(x, y0 - 1, z))) {
                    this.set(x, y0 - 1, z, Blocks.MUD.defaultBlockState());
                }
            }
        }
    }

    /**
     * Abgründe: zwei Schritte vor dem ersten Bogen eines Gangs fehlt der Boden – zwei breit, acht tief, unten eine Leiter hinauf; an der
     * einen Wand bleibt ein schmaler Sims, auf dem man vorsichtig hinübergeht.
     */
    private void chasm(Room room) {
        int[] arch = this.firstArch(room);
        if (arch == null) {
            return;
        }
        Direction dir = Direction.from2DDataValue(arch[2]);
        Direction in = dir.getOpposite();
        Direction side = dir.getClockWise();
        int y0 = DungeonBuilder.y0(room);
        int lineX = arch[0] * CELL + CELL / 2 + dir.getStepX() * (CELL / 2);
        int lineZ = arch[1] * CELL + CELL / 2 + dir.getStepZ() * (CELL / 2);
        // erst prüfen: in Reihe 3 und 4 vor dem Bogen ist Gang (frei über festem Boden)
        for (int d = 3; d <= 4; d++) {
            for (int w = -1; w <= 1; w++) {
                int x = lineX + in.getStepX() * d + side.getStepX() * w;
                int z = lineZ + in.getStepZ() * d + side.getStepZ() * w;
                if (!this.b.get(x, y0, z).isAir() || this.b.get(x, y0 - 1, z).isAir()) {
                    return;
                }
            }
        }
        for (int d = 2; d <= 5; d++) {
            for (int w = -2; w <= 1; w++) {
                int x = lineX + in.getStepX() * d + side.getStepX() * w;
                int z = lineZ + in.getStepZ() * d + side.getStepZ() * w;
                boolean hole = d >= 3 && d <= 4 && w >= -1 && w <= 0;
                for (int y = y0 - 9; y <= y0 - 1; y++) {
                    if (hole && y > y0 - 9) {
                        this.set(x, y, z, Blocks.AIR.defaultBlockState());
                    } else if (y <= y0 - 3) {
                        this.set(x, y, z, this.s.wall(x, y, z));
                    }
                }
            }
        }
        // die Leiter an der Wand zum Bogen hin, vom Grund bis hinauf
        int lx = lineX + in.getStepX() * 3;
        int lz = lineZ + in.getStepZ() * 3;
        for (int y = y0 - 8; y <= y0 - 1; y++) {
            this.set(lx, y, lz, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, in));
        }
        // ein paar Knochen und Spinnweben unten
        this.set(lineX + in.getStepX() * 4 - side.getStepX(), y0 - 8, lineZ + in.getStepZ() * 4 - side.getStepZ(), Blocks.COBWEB.defaultBlockState());
    }

    /**
     * Falltüren: vor dem ersten Bogen drei Reihen eiserner Falltüren im Boden (drei breit). Tritt jemand darauf, klappen sie weg; darunter
     * in der Mitte Stacheln, vorn und hinten Stufen, auf denen man wieder hinaufkommt ({@link DungeonCurses}).
     */
    private void pit(Room room) {
        int[] arch = this.firstArch(room);
        if (arch == null) {
            return;
        }
        Direction dir = Direction.from2DDataValue(arch[2]);
        Direction in = dir.getOpposite();
        Direction side = dir.getClockWise();
        int y0 = DungeonBuilder.y0(room);
        int lineX = arch[0] * CELL + CELL / 2 + dir.getStepX() * (CELL / 2);
        int lineZ = arch[1] * CELL + CELL / 2 + dir.getStepZ() * (CELL / 2);
        for (int d = 2; d <= 4; d++) {
            for (int w = -1; w <= 1; w++) {
                int x = lineX + in.getStepX() * d + side.getStepX() * w;
                int z = lineZ + in.getStepZ() * d + side.getStepZ() * w;
                BlockState floor = this.b.get(x, y0 - 1, z);
                if (!this.b.get(x, y0, z).isAir() || floor.isAir() || floor.liquid() || floor.getBlock() instanceof DungeonSpikesBlock) {
                    return;
                }
            }
        }
        for (int d = 2; d <= 4; d++) {
            for (int w = -1; w <= 1; w++) {
                int x = lineX + in.getStepX() * d + side.getStepX() * w;
                int z = lineZ + in.getStepZ() * d + side.getStepZ() * w;
                this.set(x, y0 - 3, z, this.s.wall(x, y0 - 3, z));
                BlockState below = d == 3 ? DungeonTraps.spikeState().setValue(DungeonSpikesBlock.EXTENDED, true)
                        : VillageBuilder.stairs(this.s.stairs(), d == 2 ? dir : in, Half.BOTTOM);
                this.set(x, y0 - 2, z, below);
                this.set(x, y0 - 1, z, Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(net.minecraft.world.level.block.TrapDoorBlock.HALF, Half.TOP)
                        .setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, false).setValue(HorizontalDirectionalBlock.FACING, side));
            }
        }
    }

    /** Dornenranken: In jedem dritten Bogen wuchern Beerensträucher auf Moos – auf beiden Seiten, drei breit. */
    private void thorns(Room room) {
        int y0 = DungeonBuilder.y0(room);
        for (int i = room.i0; i <= room.i1; i++) {
            for (int j = room.j0; j <= room.j1; j++) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    int ni = i + dir.getStepX();
                    int nj = j + dir.getStepZ();
                    if (room.covers(ni, nj) || this.d.plan.link(room.floor, i, j, dir) != Link.ARCH) {
                        continue;
                    }
                    // (für beide Räume derselbe Wurf: nach dem Bogen, nicht nach dem Raum)
                    long arch = net.minecraft.world.level.levelgen.RandomSupport.mixStafford13(this.d.seed ^ Math.min(i, ni) * 131L
                            ^ Math.min(j, nj) * 7919L ^ (dir.getAxis() == Direction.Axis.X ? 0x51L : 0x77L) ^ room.floor * 0x1F3L);
                    if (Math.floorMod(arch, 3) != 0) {
                        continue;
                    }
                    Direction in = dir.getOpposite();
                    Direction side = dir.getClockWise();
                    int lineX = i * CELL + CELL / 2 + dir.getStepX() * (CELL / 2);
                    int lineZ = j * CELL + CELL / 2 + dir.getStepZ() * (CELL / 2);
                    for (int d = 1; d <= 2; d++) {
                        for (int w = -1; w <= 1; w++) {
                            if (d == 2 && w != 0 && Math.floorMod(arch >>> (8 + w + 1), 2) == 0) {
                                continue;
                            }
                            int x = lineX + in.getStepX() * d + side.getStepX() * w;
                            int z = lineZ + in.getStepZ() * d + side.getStepZ() * w;
                            BlockState floor = this.b.get(x, y0 - 1, z);
                            if (this.b.get(x, y0, z).isAir() && !floor.isAir() && !floor.liquid() && !(floor.getBlock() instanceof DungeonSpikesBlock)
                                    && !floor.is(Blocks.IRON_TRAPDOOR)) {
                                this.set(x, y0 - 1, z, Blocks.MOSS_BLOCK.defaultBlockState());
                                this.set(x, y0, z, Blocks.SWEET_BERRY_BUSH.defaultBlockState()
                                        .setValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE, 1));
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Vertauschte Hebel: In einer Mauer, hinter der kein Raum liegt, eine eiserne Tür zu einer kleinen Kammer mit einer Truhe, daneben
     * ein Hebel – der aber öffnet die Tür im nächsten Raum mit einem Hebel ({@link DungeonCurses}). Die eigene öffnet ein anderer.
     */
    private void leverNiche(Room room) {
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
                    int doorX = i * CELL + CELL / 2 + dir.getStepX() * (CELL / 2);
                    int doorZ = j * CELL + CELL / 2 + dir.getStepZ() * (CELL / 2);
                    Direction side = dir.getClockWise();
                    int leverX = doorX - dir.getStepX() + side.getStepX() * 2;
                    int leverZ = doorZ - dir.getStepZ() + side.getStepZ() * 2;
                    if (!this.b.get(doorX - dir.getStepX(), y0, doorZ - dir.getStepZ()).isAir()
                            || !this.b.get(doorX - dir.getStepX(), y0 + 1, doorZ - dir.getStepZ()).isAir() || !this.b.get(leverX, y0 + 1, leverZ).isAir()) {
                        continue;
                    }
                    for (int d = 1; d <= 4; d++) {
                        for (int w = -2; w <= 2; w++) {
                            int x = doorX + dir.getStepX() * d + side.getStepX() * w;
                            int z = doorZ + dir.getStepZ() * d + side.getStepZ() * w;
                            for (int y = y0 - 2; y <= y0 + 4; y++) {
                                boolean shell = d == 4 || Math.abs(w) == 2 || y <= y0 - 2 || y >= y0 + 4;
                                BlockState state = shell ? this.s.wall(x, y, z) : y == y0 - 1 ? this.s.floor(x, z) : Blocks.AIR.defaultBlockState();
                                this.set(x, y, z, state);
                            }
                        }
                    }
                    this.chestAt(doorX + dir.getStepX() * 3, y0, doorZ + dir.getStepZ() * 3, dir.getOpposite(), ModLootTables.DUNGEON_ROOM);
                    // (eine Laterne an der Decke: durch die offene Tür sieht man die Truhe schimmern)
                    this.set(doorX + dir.getStepX() * 2, y0 + 3, doorZ + dir.getStepZ() * 2, Blocks.LANTERN.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
                    this.b.door(doorX, y0, doorZ, Blocks.IRON_DOOR, dir.getOpposite());
                    this.set(doorX, y0 + 2, doorZ, this.s.trim());
                    this.set(leverX, y0 + 1, leverZ, Blocks.LEVER.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL)
                            .setValue(HorizontalDirectionalBlock.FACING, dir.getOpposite()));
                    return;
                }
            }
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
        int y = DungeonBuilder.y0(room) + DungeonBuilder.height(room) - 3;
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
            case TOMB -> DyeColor.YELLOW;
            case NEST -> DyeColor.LIGHT_GRAY;
            case FUNGAL -> DyeColor.GREEN;
            case CLOCKWORK -> DyeColor.ORANGE;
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
        if (room.kind == Kind.BOSS || room.kind == Kind.HALL || room.kind == Kind.LAIR || room.kind == Kind.MIRROR
                || room.form == DungeonForms.Form.BRIDGE || room.form == DungeonForms.Form.TUNNEL) {
            return;
        }
        int y0 = DungeonBuilder.y0(room);
        int h = DungeonBuilder.height(room);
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
        if (room.form == DungeonForms.Form.BRIDGE) {
            return;
        }
        this.d.lantern(cx + (room.form == DungeonForms.Form.CORRIDOR_CHASM ? 1 : 0), y0 + room.height - 1, cz, room.floor);
        if (room.form != DungeonForms.Form.CORRIDOR && room.form != DungeonForms.Form.TUNNEL) {
            return;
        }
        DungeonTraps.Layout layout = DungeonTraps.layout(this.d.plan, room, this.d.has(DungeonBane.TRAP_MASTER));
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

    // =====================================================================================
    // Die besonderen Räume (seit 3.3.1)
    // =====================================================================================

    /**
     * Die Dunkelkammer: kein Licht, schwarzer Teppich in Flecken, Spinnweben in den Ecken, erloschene schwarze Kerzen; in der Mitte auf
     * einem Sockel aus Schwarzstein eine Schatztruhe, ringsum vier Schädel. Wer darin ist, den hüllt Finsternis ein ({@link DungeonRooms}).
     */
    private void darkRoom(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = room.i0 * CELL;
        int z0 = room.j0 * CELL;
        int cx = x0 + CELL / 2;
        int cz = z0 + CELL / 2;
        BlockState black = Blocks.CARPET.pick(net.minecraft.world.item.DyeColor.BLACK).defaultBlockState();
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) >= 2 && this.random.nextInt(3) == 0) {
                    this.put(cx + dx, y0, cz + dz, black);
                }
            }
        }
        for (int[] q : quadrants(2)) {
            this.put(x0 + q[0], y0, z0 + q[1], Blocks.COBWEB.defaultBlockState());
            this.put(x0 + q[0] + (q[0] < 7 ? 1 : -1), y0, z0 + q[1], Blocks.DYED_CANDLE.pick(net.minecraft.world.item.DyeColor.BLACK)
                    .defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 2 + this.random.nextInt(3)));
        }
        this.set(cx, y0, cz, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
        this.chestAt(cx, y0 + 1, cz, this.facingDoor(room), ModLootTables.DUNGEON_TREASURE);
        int k = 0;
        for (int[] d : new int[][] {{-2, -2}, {2, -2}, {2, 2}, {-2, 2}}) {
            this.put(cx + d[0], y0, cz + d[1], skull(Blocks.SKELETON_SKULL, 2 + 4 * k++));
        }
    }

    /**
     * Die Bibliothek der Tiefe: an der stillen Mauer ein großer Bücherschrank (fünf breit, drei tief, drei hoch), in seiner Mitte ein
     * Drehregal der Geheimgänge – dahinter das Versteck mit einer Truhe; an der Mauer daneben Regale, eines davon mit dem lockeren Buch
     * (nah genug am Drehregal, dass es es dreht); in der Mitte ein Lesepult auf einem Teppich, Kerzen auf zwei Regalen.
     */
    private void deepLibrary(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = room.i0 * CELL;
        int z0 = room.j0 * CELL;
        int cx = x0 + CELL / 2;
        int cz = z0 + CELL / 2;
        int h = DungeonBuilder.height(room);
        BlockState shelf = Blocks.BOOKSHELF.defaultBlockState();
        Direction wall = this.quietWall(room);
        if (wall != null) {
            Direction into = wall.getOpposite();
            for (int u = 5; u <= 9; u++) {
                for (int t = 1; t <= 3; t++) {
                    int[] p = onWall(room, wall, u, t);
                    boolean nook = u >= 6 && u <= 8 && t <= 2;
                    for (int y = y0; y < y0 + 3; y++) {
                        this.set(p[0], y, p[1], nook && y < y0 + 2 ? Blocks.AIR.defaultBlockState() : shelf);
                    }
                }
            }
            // das Drehregal vorn in der Mitte (zwei hoch), dahinter Truhe und Kerzen
            int[] door = onWall(room, wall, 7, 3);
            BlockState turn = io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_SHELF.get().defaultBlockState()
                    .setValue(net.minecraft.world.level.block.DoorBlock.FACING, wall);
            this.set(door[0], y0, door[1], turn.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                    net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
            this.set(door[0], y0 + 1, door[1], turn.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                    net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
            int[] chest = onWall(room, wall, 7, 1);
            this.chestAt(chest[0], y0, chest[1], into, ModLootTables.DUNGEON_SECRET);
            int[] lamp = onWall(room, wall, 6, 1);
            this.set(lamp[0], y0, lamp[1], DungeonBuilder.candles(2));
            // die Regale an der Mauer daneben
            for (int u : new int[] {1, 2, 3, 11, 12, 13}) {
                int[] p = onWall(room, wall, u, 1);
                for (int y = y0; y < y0 + 3; y++) {
                    this.set(p[0], y, p[1], shelf);
                }
            }
            // das lockere Buch: an der Mauer zur Linken, nahe der stillen Mauer, in Augenhöhe
            Direction side = wall.getCounterClockWise();
            int near = wall == Direction.NORTH || wall == Direction.WEST ? 3 : CELL - 3;
            for (int u = near - 1; u <= near + 1; u++) {
                int[] p = onWall(room, side, u, 1);
                for (int y = y0; y < y0 + 3; y++) {
                    boolean book = u == near && y == y0 + 1;
                    this.set(p[0], y, p[1], book ? io.github.sirschrolli.kingdomsatwar.registry.Secrets.LOOSE_BOOK.get().defaultBlockState()
                            .setValue(HorizontalDirectionalBlock.FACING, side.getOpposite()) : shelf);
                }
            }
        } else {
            this.chestAt(cx, y0, cz - 3, Direction.SOUTH, ModLootTables.DUNGEON_ROOM);
        }
        // in der Mitte: ein Lesepult auf einem Teppich, zwei Regale mit Kerzen
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                this.put(cx + dx, y0, cz + dz, this.carpet());
            }
        }
        this.set(cx, y0, cz, Blocks.LECTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LecternBlock.HAS_BOOK, true)
                .setValue(net.minecraft.world.level.block.LecternBlock.FACING, wall == null ? Direction.SOUTH : wall.getOpposite()));
        for (int d : new int[] {-3, 3}) {
            int x = cx + (wall == null || wall.getAxis() == Direction.Axis.Z ? d : 0);
            int z = cz + (wall != null && wall.getAxis() == Direction.Axis.X ? d : 0);
            this.put(x, y0, z, shelf);
            this.set(x, y0 + 1, z, DungeonBuilder.candles(3));
        }
    }

    /**
     * Der Opferaltar: ein Podest aus Zierstein in der Mitte, ringsum Stufen, darauf der Altar und vier Kerzen; an den Ecken des Raums
     * Säulen mit Schädeln, ein roter Läufer von der Tür zum Podest, roter Netherziegel im Boden um das Podest.
     */
    private void altarRoom(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = room.i0 * CELL;
        int z0 = room.j0 * CELL;
        int cx = x0 + CELL / 2;
        int cz = z0 + CELL / 2;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int ring = Math.max(Math.abs(dx), Math.abs(dz));
                if (ring == 3) {
                    this.set(cx + dx, y0 - 1, cz + dz, Blocks.RED_NETHER_BRICKS.defaultBlockState());
                } else if (ring == 2) {
                    this.set(cx + dx, y0, cz + dz, this.slab(SlabType.BOTTOM));
                } else {
                    this.set(cx + dx, y0, cz + dz, this.s.trim());
                }
            }
        }
        this.set(cx, y0 + 1, cz, io.github.sirschrolli.kingdomsatwar.registry.Dungeons.SACRIFICE_ALTAR.get().defaultBlockState());
        for (int[] d : new int[][] {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}) {
            this.set(cx + d[0], y0 + 1, cz + d[1], DungeonBuilder.candles(1 + this.random.nextInt(3)));
        }
        Direction door = this.facingDoor(room);
        for (int k = 4; k <= 6; k++) {
            this.put(cx + door.getStepX() * k, y0, cz + door.getStepZ() * k, Blocks.CARPET.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState());
        }
        for (int[] q : quadrants(2)) {
            this.statue(x0 + q[0], y0, z0 + q[1], DungeonBuilder.direction(cx - x0 - q[0], cz - z0 - q[1]));
        }
    }

    /**
     * Der Wunschbrunnen: ein Rand aus Zierstein, in der Mitte das Becken; zwei Pfosten tragen ein kleines Dach, von dem eine Kette ins
     * Wasser hängt; ringsum vier Bänke, die auf den Brunnen blicken, und Blumen.
     */
    private void wellRoom(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int cx = room.i0 * CELL + CELL / 2;
        int cz = room.j0 * CELL + CELL / 2;
        int h = DungeonBuilder.height(room);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                this.set(cx + dx, y0, cz + dz, dx == 0 && dz == 0
                        ? io.github.sirschrolli.kingdomsatwar.registry.Dungeons.WISHING_WELL.get().defaultBlockState() : this.s.trim());
            }
        }
        BlockState fence = Blocks.DARK_OAK_FENCE.defaultBlockState();
        if (h >= 5) {
            for (int dx : new int[] {-1, 1}) {
                this.set(cx + dx, y0 + 1, cz, fence);
                this.set(cx + dx, y0 + 2, cz, fence);
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    this.set(cx + dx, y0 + 3, cz + dz, DungeonBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
                }
            }
            this.set(cx, y0 + 2, cz, Blocks.IRON_CHAIN.defaultBlockState());
            this.set(cx, y0 + 1, cz, Blocks.IRON_CHAIN.defaultBlockState());
        }
        // vier Bänke (Stufen), die auf den Brunnen blicken, dazwischen Blumen
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            int x = cx + dir.getStepX() * 4;
            int z = cz + dir.getStepZ() * 4;
            this.put(x, y0, z, this.stairs(dir.getOpposite(), Half.BOTTOM));
            Direction left = dir.getClockWise();
            this.put(x + left.getStepX() * 2, y0, z + left.getStepZ() * 2, Blocks.POTTED_BLUE_ORCHID.defaultBlockState());
        }
    }

    /**
     * Der Wiederbelebungsschrein (seit 3.3.0), einer je Ebene: in der Ankunft mitten auf dem Muster im Boden (der Kristall zum Tor hin),
     * unten am Fuß der Wendeltreppe an einer Mauer ohne Durchgang (sonst in einer Ecke), flankiert von zwei Kerzen.
     */
    private void reviveShrine(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = room.i0 * CELL;
        int z0 = room.j0 * CELL;
        BlockState shrine = io.github.sirschrolli.kingdomsatwar.registry.Dungeons.REVIVE_SHRINE.get().defaultBlockState();
        if (room.kind == Kind.START) {
            this.set(x0 + CELL / 2, y0, z0 + CELL / 2 + 1, shrine.setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
            return;
        }
        Direction wall = this.quietWall(room);
        if (wall == null) {
            this.set(x0 + 2, y0, z0 + 2, shrine.setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
            return;
        }
        int[] p = onWall(room, wall, 7, 2);
        this.set(p[0], y0, p[1], shrine.setValue(HorizontalDirectionalBlock.FACING, wall.getOpposite()));
        for (int w : new int[] {-2, 2}) {
            int x = p[0] + (wall.getAxis() == Direction.Axis.Z ? w : 0);
            int z = p[1] + (wall.getAxis() == Direction.Axis.X ? w : 0);
            this.set(x, y0, z, this.s.trim());
            this.set(x, y0 + 1, z, DungeonBuilder.candles(3));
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
        int h = DungeonBuilder.height(room);
        int v = Math.floorMod(room.furnish, DungeonForms.furnishings(Kind.CHAMBER));
        boolean center = room.form.center;
        switch (this.theme) {
            case CRYPT -> {
                switch (v) {
                    case 0 -> this.coffinChamber(x0, y0, z0, h);
                    case 1 -> this.ossuary(x0, y0, z0, h);
                    case 2 -> this.library(room, x0, y0, z0, h, false);
                    case 3 -> this.cells(x0, y0, z0, h);
                    case 4 -> this.chapel(room, x0, y0, z0);
                    case 5 -> this.tortureChamber(x0, y0, z0, h);
                    case 6 -> this.burialNiches(room, x0, y0, z0);
                    default -> this.embalming(x0, y0, z0);
                }
                this.webs(room, y0 + h - 1);
            }
            case FORGE -> {
                switch (v) {
                    case 0 -> this.hearth(x0, y0, z0, h);
                    case 1 -> this.armory(room, x0, y0, z0, h);
                    case 2 -> this.lavaChannel(room, x0, y0, z0, h);
                    case 3 -> this.foundry(x0, y0, z0, h);
                    case 4 -> this.oreStore(x0, y0, z0);
                    case 5 -> this.smeltPit(x0, y0, z0, h);
                    case 6 -> this.chainWorks(room, x0, y0, z0, h);
                    default -> this.coalStore(x0, y0, z0);
                }
            }
            case ICE -> {
                switch (v) {
                    case 0 -> this.iceColumns(x0, y0, z0, h);
                    case 1 -> this.library(room, x0, y0, z0, h, true);
                    case 2 -> this.frozenFeast(x0, y0, z0);
                    case 3 -> this.crystalGrotto(x0, y0, z0, h);
                    case 4 -> this.icePrison(x0, y0, z0, h);
                    case 5 -> this.frostStore(x0, y0, z0);
                    case 6 -> this.frostForge(x0, y0, z0);
                    default -> this.snowGarden(x0, y0, z0);
                }
                this.snow(room, y0);
                this.icicles(room, y0 + h - 1);
            }
            case SUNKEN -> {
                switch (v) {
                    case 0 -> {
                        if (center) {
                            this.pool(x0 + 2, y0, z0 + 2, 2, 2);
                            this.pool(x0 + 11, y0, z0 + 11, 2, 2);
                        } else {
                            this.pool(x0 + 5, y0, z0 + 5, 5, 5);
                        }
                    }
                    case 1 -> this.aquarium(x0, y0, z0);
                    case 2 -> this.shipwreck(x0, y0, z0);
                    case 3 -> this.tidePools(x0, y0, z0);
                    case 4 -> this.shellGrotto(room, x0, y0, z0);
                    case 5 -> this.kelpGarden(x0, y0, z0);
                    case 6 -> this.coralAltar(room, x0, y0, z0);
                    default -> this.drownedLibrary(room, x0, y0, z0, h);
                }
            }
            // seit 3.3.3: das Sandgrab
            case TOMB -> {
                switch (v) {
                    case 0 -> this.burialChamber(x0, y0, z0, center);
                    case 1 -> this.graveGoods(x0, y0, z0, center);
                    case 2 -> this.canopicHall(room, x0, y0, z0);
                    case 3 -> this.embalming(x0, y0, z0);
                    case 4 -> this.hieroglyphGallery(room, x0, y0, z0, h);
                    case 5 -> this.library(room, x0, y0, z0, h, false);
                    case 6 -> this.scarabPit(x0, y0, z0, center);
                    default -> this.offeringRoom(room, x0, y0, z0, center);
                }
                this.sandDrifts(room, x0, y0, z0);
            }
            // seit 3.3.4: das Spinnennest
            case NEST -> {
                switch (v) {
                    case 0 -> this.eggChamber(x0, y0, z0, center);
                    case 1 -> this.cocoonHall(x0, y0, z0, h, center);
                    case 2 -> this.larder(room, x0, y0, z0);
                    case 3 -> this.webVault(x0, y0, z0, h, center);
                    case 4 -> this.bonePit(x0, y0, z0, center);
                    case 5 -> this.silkChamber(room, x0, y0, z0, h);
                    case 6 -> this.rootChamber(x0, y0, z0, h);
                    default -> this.lostCamp(x0, y0, z0, center);
                }
                this.nestWebs(room, x0, y0, z0, h);
            }
            // seit 3.3.5: die Pilzhöhle
            case FUNGAL -> {
                switch (v) {
                    case 0 -> this.giantGrove(x0, y0, z0, h, center);
                    case 1 -> this.sporeChamber(x0, y0, z0, h, center);
                    case 2 -> this.glowGrotto(x0, y0, z0, center);
                    case 3 -> this.witchKitchen(room, x0, y0, z0);
                    case 4 -> this.mushroomFarm(x0, y0, z0, center);
                    case 5 -> this.mossPool(x0, y0, z0, center);
                    case 6 -> this.myceliumVeil(x0, y0, z0, h);
                    default -> this.lostForager(x0, y0, z0, center);
                }
                this.fungalGrowth(x0, y0, z0, h);
            }
            // seit 3.3.6: das Uhrwerk
            case CLOCKWORK -> {
                switch (v) {
                    case 0 -> this.gearChamber(x0, y0, z0, h, center);
                    case 1 -> this.pendulumHall(x0, y0, z0, h, center);
                    case 2 -> this.clockRoom(room, x0, y0, z0, center);
                    case 3 -> this.clockWorkshop(room, x0, y0, z0, center);
                    case 4 -> this.steamChamber(x0, y0, z0, h, center);
                    case 5 -> this.bellChamber(x0, y0, z0, h, center);
                    case 6 -> this.musicBox(x0, y0, z0, center);
                    default -> this.partsStore(x0, y0, z0, center);
                }
                this.clockworkTouches(x0, y0, z0, h);
            }
        }
        if (this.random.nextInt(3) == 0) {
            int[] q = quadrants(3)[this.random.nextInt(4)];
            int cx = x0 + q[0];
            int cz = z0 + q[1];
            if (this.b.get(cx, y0, cz).isAir() && !this.b.get(cx, y0 - 1, cz).isAir()) {
                this.chestAt(cx, y0, cz, cz < z0 + 7 ? Direction.SOUTH : Direction.NORTH, ModLootTables.DUNGEON_ROOM);
            }
        }
    }

    /** Eine Wand des Felds (i0, j0) ohne Durchgang – oder {@code null}, wenn alle vier einen haben. */
    private Direction quietWall(Room room) {
        Direction[] order = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int k = 0; k < 4; k++) {
            Direction dir = order[Math.floorMod(room.variant + k, 4)];
            if (!this.door(room, room.i0, room.j0, dir)) {
                return dir;
            }
        }
        return null;
    }

    /** Setzt nur, wo Luft ist und darunter fester Boden (Einrichtung, die nichts verdrängen soll). */
    private void put(int x, int y, int z, BlockState state) {
        if (this.b.get(x, y, z).isAir() && !this.b.get(x, y - 1, z).isAir() && !this.b.get(x, y - 1, z).liquid()) {
            this.set(x, y, z, state);
        }
    }

    private static BlockState barrel() {
        return Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
    }

    // ---- Gruft (neu seit 3.2.6)

    /** Die Kapelle: ein Altar an der stillen Wand, Kerzen und ein Schädel darauf, Bänke in den Ecken, ein Läufer. */
    private void chapel(Room room, int x0, int y0, int z0) {
        Direction wall = this.quietWall(room);
        Direction facing = wall == null ? Direction.NORTH : wall;
        if (wall == null) {
            // (alle vier Wände haben Türen: der Altar steht in der Mitte)
            this.put(x0 + 7, y0, z0 + 7, this.s.trim());
            this.set(x0 + 7, y0 + 1, z0 + 7, DungeonBuilder.candles(4));
        } else {
            int[] a = onWall(room, facing, 7, 2);
            for (int w = -1; w <= 1; w++) {
                int x = a[0] + (facing.getAxis() == Direction.Axis.Z ? w : 0);
                int z = a[1] + (facing.getAxis() == Direction.Axis.X ? w : 0);
                this.put(x, y0, z, this.s.trim());
                this.set(x, y0 + 1, z, w == 0 ? skull(Blocks.SKELETON_SKULL, facing.getOpposite().get2DDataValue() * 4) : DungeonBuilder.candles(3));
            }
        }
        // Bänke: in jeder Ecke zwei Reihen, mit Blick zum Altar
        for (int[] q : quadrants(2)) {
            for (int row = 0; row <= 2; row += 2) {
                for (int k = 0; k < 3; k++) {
                    int x = x0 + q[0] + (q[0] < 7 ? k : -k);
                    int z = z0 + q[1] + (q[1] < 7 ? row : -row);
                    if (facing.getAxis() == Direction.Axis.X) {
                        x = x0 + q[0] + (q[0] < 7 ? row : -row);
                        z = z0 + q[1] + (q[1] < 7 ? k : -k);
                    }
                    this.put(x, y0, z, this.stairs(facing.getOpposite(), Half.BOTTOM));
                }
            }
        }
        for (int k = 3; k <= 11; k++) {
            int x = facing.getAxis() == Direction.Axis.Z ? x0 + 7 : x0 + k;
            int z = facing.getAxis() == Direction.Axis.Z ? z0 + k : z0 + 7;
            this.put(x, y0, z, this.carpet());
        }
    }

    /** Die Folterkammer: eine Streckbank, ein Käfig mit Gebeinen, ein Kessel, Amboss und Schleifstein; Ketten von der Decke. */
    private void tortureChamber(int x0, int y0, int z0, int h) {
        for (int k = 0; k < 3; k++) {
            this.put(x0 + 2 + k, y0, z0 + 3, Blocks.DARK_OAK_SLAB.defaultBlockState());
        }
        this.column(x0 + 2, z0 + 3, y0 + 1, h - 2, DungeonBuilder.chain());
        this.column(x0 + 4, z0 + 3, y0 + 1, h - 2, DungeonBuilder.chain());
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        for (int dx = 0; dx <= 2; dx++) {
            for (int dz = 0; dz <= 2; dz++) {
                if (dx == 1 && dz == 1) {
                    this.put(x0 + 11, y0, z0 + 11, skull(Blocks.SKELETON_SKULL, this.random.nextInt(16)));
                    continue;
                }
                this.put(x0 + 10 + dx, y0, z0 + 10 + dz, bars);
                this.put(x0 + 10 + dx, y0 + 1, z0 + 10 + dz, bars);
            }
        }
        this.put(x0 + 11, y0, z0 + 3, Blocks.CAULDRON.defaultBlockState());
        this.put(x0 + 12, y0, z0 + 2, Blocks.BONE_BLOCK.defaultBlockState());
        this.put(x0 + 3, y0, z0 + 11, facing(Blocks.ANVIL, Direction.EAST));
        this.put(x0 + 2, y0, z0 + 12, Blocks.GRINDSTONE.defaultBlockState());
        this.column(x0 + 7, z0 + 7, y0 + 3, h - 3, DungeonBuilder.chain());
    }

    /** Grabnischen: an jeder Wand ohne Tür Fächer aus Zierstein, darin Schädel und Kerzen; in den Ecken Urnen. */
    private void burialNiches(Room room, int x0, int y0, int z0) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (this.door(room, room.i0, room.j0, dir)) {
                continue;
            }
            for (int u = 2; u <= 12; u++) {
                if (u == 4 || u == 10) {
                    continue;
                }
                int[] p = onWall(room, dir, u, 1);
                this.set(p[0], y0, p[1], this.s.trim());
                this.set(p[0], y0 + 2, p[1], this.s.trim());
                this.set(p[0], y0 + 1, p[1], u % 2 == 0 ? skull(Blocks.SKELETON_SKULL, dir.getOpposite().get2DDataValue() * 4)
                        : DungeonBuilder.candles(1 + this.random.nextInt(2)));
            }
        }
        for (int[] q : quadrants(3)) {
            this.put(x0 + q[0], y0, z0 + q[1], Blocks.DECORATED_POT.defaultBlockState());
        }
    }

    /** Die Einbalsamierung: zwei Steintische mit Leichentüchern, Braustände und Kessel, viele Kerzen. */
    private void embalming(int x0, int y0, int z0) {
        for (int[] t : new int[][] {{2, 3}, {10, 11}}) {
            for (int k = 0; k < 3; k++) {
                this.put(x0 + t[0] + k, y0, z0 + t[1], this.s.trim());
                this.set(x0 + t[0] + k, y0 + 1, z0 + t[1], k == 0 ? skull(Blocks.SKELETON_SKULL, 4) : Blocks.CARPET.pick(DyeColor.WHITE)
                        .defaultBlockState());
            }
        }
        this.put(x0 + 11, y0, z0 + 3, Blocks.BREWING_STAND.defaultBlockState());
        this.put(x0 + 12, y0, z0 + 3, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2));
        this.put(x0 + 3, y0, z0 + 11, Blocks.CAULDRON.defaultBlockState());
        this.put(x0 + 2, y0, z0 + 10, DungeonBuilder.candles(4));
        this.put(x0 + 12, y0, z0 + 4, DungeonBuilder.candles(2));
    }

    // ---- Sandgrab (seit 3.3.3)

    /**
     * Ein Sarkophag des Sandgrabs: drei lang ({@code alongX}: in x, sonst in z), der Leib aus glattem Sandstein mit gemeißeltem Kopfende
     * und einem blauen Band, darauf der Deckel; am Kopf eine Kerze.
     */
    private void tombSarcophagus(int x, int y0, int z, boolean alongX) {
        for (int k = 0; k < 3; k++) {
            int px = x + (alongX ? k : 0);
            int pz = z + (alongX ? 0 : k);
            this.set(px, y0, pz, k == 0 ? Blocks.CHISELED_SANDSTONE : k == 1 ? Blocks.DYED_TERRACOTTA.pick(DyeColor.BLUE) : Blocks.SMOOTH_SANDSTONE);
            this.set(px, y0 + 1, pz, DungeonBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
        }
        if (this.random.nextBoolean()) {
            this.set(x, y0 + 2, z, DungeonBuilder.candles(1 + this.random.nextInt(3)));
        }
    }

    /** Eine Urne (Kanope) – verzierter Krug, nur auf freien Boden. */
    private void urn(int x, int y, int z) {
        this.put(x, y, z, Blocks.DECORATED_POT.defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(this.random)));
    }

    /**
     * Die Grabkammer: in der Mitte der Sarkophag eines Fürsten (zwei breit, golden gesäumt) zwischen vier Feuerschalen, an den Seiten
     * zwei schlichte Sarkophage, Urnen in den Ecken ({@code center}: in der Mitte steht schon etwas – dann nur die Seiten).
     */
    private void burialChamber(int x0, int y0, int z0, boolean center) {
        if (!center) {
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 2; dz++) {
                    int x = x0 + 6 + dx;
                    int z = z0 + 6 + dz;
                    this.set(x, y0, z, dz == 1 ? Blocks.DYED_TERRACOTTA.pick(DyeColor.BLUE) : dz == 0 ? Blocks.CHISELED_SANDSTONE : Blocks.SMOOTH_SANDSTONE);
                    this.set(x, y0 + 1, z, DungeonBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
                }
                this.set(x0 + 6 + dx, y0 + 2, z0 + 6, Blocks.CARPET.pick(DyeColor.YELLOW).defaultBlockState());
            }
            for (int[] p : new int[][] {{4, 4}, {9, 4}, {4, 10}, {9, 10}}) {
                this.put(x0 + p[0], y0, z0 + p[1], this.brazier());
            }
        }
        this.tombSarcophagus(x0 + 2, y0, z0 + 5, false);
        this.tombSarcophagus(x0 + 12, y0, z0 + 5, false);
        for (int[] q : quadrants(2)) {
            this.urn(x0 + q[0], y0, z0 + q[1]);
        }
    }

    /**
     * Die Grabbeigaben: was der Tote mitnahm – ein Haufen Rohgold, Fässer, Urnen, ein Thron aus Sandstein; in der Mitte ein niedriger
     * Tisch mit Kerzen und einem Krug.
     */
    private void graveGoods(int x0, int y0, int z0, boolean center) {
        // Rohgold (ein kleiner Haufen – der Rest liegt in den Truhen)
        this.put(x0 + 2, y0, z0 + 2, Blocks.RAW_GOLD_BLOCK.defaultBlockState());
        this.put(x0 + 3, y0, z0 + 2, Blocks.RAW_GOLD_BLOCK.defaultBlockState());
        this.urn(x0 + 2, y0, z0 + 3);
        // Fässer
        this.put(x0 + 12, y0, z0 + 2, barrel());
        this.put(x0 + 11, y0, z0 + 2, barrel());
        this.put(x0 + 12, y0, z0 + 3, barrel());
        this.put(x0 + 12, y0 + 1, z0 + 2, barrel());
        // Urnen
        for (int[] p : new int[][] {{2, 12}, {3, 12}, {2, 11}}) {
            this.urn(x0 + p[0], y0, z0 + p[1]);
        }
        // der Thron, mit Blick in den Raum
        this.put(x0 + 11, y0, z0 + 11, this.stairs(Direction.SOUTH, Half.BOTTOM));
        this.put(x0 + 10, y0, z0 + 11, Blocks.SANDSTONE_WALL.defaultBlockState());
        this.put(x0 + 12, y0, z0 + 11, Blocks.SANDSTONE_WALL.defaultBlockState());
        this.put(x0 + 11, y0, z0 + 12, Blocks.CHISELED_SANDSTONE.defaultBlockState());
        if (!center) {
            for (int dx = 0; dx <= 2; dx++) {
                this.put(x0 + 6 + dx, y0, z0 + 7, this.slab(SlabType.TOP));
            }
            this.set(x0 + 6, y0 + 1, z0 + 7, DungeonBuilder.candles(3));
            this.set(x0 + 8, y0 + 1, z0 + 7, Blocks.DECORATED_POT.defaultBlockState());
            for (int dx = -1; dx <= 3; dx++) {
                this.put(x0 + 6 + dx, y0, z0 + 9, Blocks.CARPET.pick(DyeColor.YELLOW).defaultBlockState());
                this.put(x0 + 6 + dx, y0, z0 + 5, Blocks.CARPET.pick(DyeColor.BLUE).defaultBlockState());
            }
        }
    }

    /** Die Halle der Kanopen: an jeder Wand ohne Tür ein Sims aus Zierstein, darauf Urnen und Kerzen; in der Mitte ein Opfertisch. */
    private void canopicHall(Room room, int x0, int y0, int z0) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (this.door(room, room.i0, room.j0, dir)) {
                continue;
            }
            for (int u = 2; u <= 12; u++) {
                int[] p = onWall(room, dir, u, 1);
                this.set(p[0], y0, p[1], this.s.trim());
                if (u % 2 == 0) {
                    this.set(p[0], y0 + 1, p[1], Blocks.DECORATED_POT.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, dir.getOpposite()));
                } else if (u % 4 == 1) {
                    this.set(p[0], y0 + 1, p[1], DungeonBuilder.candles(1 + this.random.nextInt(2)));
                }
            }
        }
        for (int dz = 0; dz <= 1; dz++) {
            this.put(x0 + 7, y0, z0 + 6 + dz, this.s.trim());
            this.set(x0 + 7, y0 + 1, z0 + 6 + dz, dz == 0 ? DungeonBuilder.candles(4) : Blocks.FLOWER_POT.defaultBlockState());
        }
    }

    /**
     * Die Galerie der Hieroglyphen: an den Wänden ohne Tür Bänder aus gemeißeltem Sandstein (gelb und rot im Wechsel), darüber und
     * darunter ein Saum aus Blau; vor den Wänden zwei Wächterstatuen.
     */
    private void hieroglyphGallery(Room room, int x0, int y0, int z0, int h) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (this.door(room, room.i0, room.j0, dir)) {
                continue;
            }
            for (int u = 2; u <= 12; u++) {
                int[] p = onWall(room, dir, u, 0);
                this.set(p[0], y0 + 1, p[1], Blocks.DYED_TERRACOTTA.pick(DyeColor.BLUE));
                this.set(p[0], y0 + 2, p[1], u % 2 == 0 ? Blocks.CHISELED_SANDSTONE : Blocks.CHISELED_RED_SANDSTONE);
                this.set(p[0], y0 + 3, p[1], Blocks.DYED_TERRACOTTA.pick(DyeColor.BLUE));
            }
        }
        // zwei Statuen: Sockel, Leib, ein gemeißelter Kopf
        for (int[] q : new int[][] {{3, 3}, {11, 11}}) {
            int x = x0 + q[0];
            int z = z0 + q[1];
            this.put(x, y0, z, Blocks.CUT_SANDSTONE.defaultBlockState());
            if (this.b.get(x, y0, z).is(Blocks.CUT_SANDSTONE)) {
                this.set(x, y0 + 1, z, Blocks.SMOOTH_SANDSTONE);
                this.set(x, y0 + 2, z, Blocks.CHISELED_SANDSTONE);
                this.set(x, y0 + 3, z, DungeonBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
            }
        }
    }

    /**
     * Die Grube der Skarabäen: ein Becken voller Treibsand (seit 3.3.3; zwei tief – wer hineintritt, sinkt ein, während die Käfer
     * kommen), aus dem Schädel ragen; ringsum ein Saum und Kerzen; in den Ecken Urnen.
     */
    private void scarabPit(int x0, int y0, int z0, boolean center) {
        int x = center ? x0 + 2 : x0 + 5;
        int z = center ? z0 + 2 : z0 + 5;
        int w = center ? 3 : 4;
        BlockState quicksand = io.github.sirschrolli.kingdomsatwar.registry.TempleGear.QUICKSAND.get().defaultBlockState();
        for (int dx = -1; dx <= w; dx++) {
            for (int dz = -1; dz <= w; dz++) {
                boolean rim = dx == -1 || dz == -1 || dx == w || dz == w;
                if (rim) {
                    this.set(x + dx, y0, z + dz, this.slab(SlabType.BOTTOM));
                } else {
                    this.set(x + dx, y0 - 2, z + dz, quicksand);
                    this.set(x + dx, y0 - 1, z + dz, quicksand);
                    int roll = DungeonStyle.roll(x + dx, y0, z + dz);
                    if (roll < 14) {
                        this.set(x + dx, y0, z + dz, skull(Blocks.SKELETON_SKULL, roll));
                    }
                }
            }
        }
        this.set(x - 1, y0 + 1, z - 1, DungeonBuilder.candles(2));
        this.set(x + w, y0 + 1, z + w, DungeonBuilder.candles(3));
        for (int[] q : quadrants(2)) {
            if (this.random.nextInt(3) > 0) {
                this.urn(x0 + q[0], y0, z0 + q[1]);
            }
        }
    }

    /** Die Opferkammer: an der stillen Wand ein Altar mit Schale und Kerzen, davor ein gelber Läufer, Feuerschalen und Urnen. */
    private void offeringRoom(Room room, int x0, int y0, int z0, boolean center) {
        Direction wall = this.quietWall(room);
        Direction facing = wall == null ? Direction.NORTH : wall;
        if (wall != null) {
            int[] a = onWall(room, facing, 7, 2);
            for (int w = -1; w <= 1; w++) {
                int x = a[0] + (facing.getAxis() == Direction.Axis.Z ? w : 0);
                int z = a[1] + (facing.getAxis() == Direction.Axis.X ? w : 0);
                this.put(x, y0, z, w == 0 ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : this.s.trim());
                this.set(x, y0 + 1, z, w == 0 ? Blocks.CAULDRON.defaultBlockState() : DungeonBuilder.candles(2 + this.random.nextInt(2)));
            }
            for (int k = 3; k <= 11; k++) {
                int[] p = onWall(room, facing, 7, k);
                if (!center || k < 5 || k > 9) {
                    this.put(p[0], y0, p[1], Blocks.CARPET.pick(DyeColor.YELLOW).defaultBlockState());
                }
            }
        }
        for (int[] q : quadrants(3)) {
            this.put(x0 + q[0], y0, z0 + q[1], this.brazier());
            this.urn(x0 + q[0] + (q[0] < 7 ? -1 : 1), y0, z0 + q[1]);
        }
    }

    /** Sand, der durch die Fugen rieselte: in zwei Ecken des Raums ein kleiner Haufen. */
    private void sandDrifts(Room room, int x0, int y0, int z0) {
        int[][] q = quadrants(1);
        for (int k = 0; k < 2; k++) {
            int[] c = q[Math.floorMod(room.variant + k * 3, 4)];
            int sx = c[0] < 7 ? 1 : -1;
            int sz = c[1] < 7 ? 1 : -1;
            this.put(x0 + c[0], y0, z0 + c[1], Blocks.SAND.defaultBlockState());
            this.put(x0 + c[0] + sx, y0, z0 + c[1], Blocks.SAND.defaultBlockState());
            this.put(x0 + c[0], y0, z0 + c[1] + sz, Blocks.SAND.defaultBlockState());
        }
    }

    // ---- Spinnennest (neu seit 3.3.4)

    private BlockState silk() {
        return io.github.sirschrolli.kingdomsatwar.registry.NestGear.SILK_BLOCK.get().defaultBlockState();
    }

    private BlockState eggs() {
        return io.github.sirschrolli.kingdomsatwar.registry.NestGear.SPIDER_EGGS.get().defaultBlockState();
    }

    /** Ein leeres Gelege (es schlüpft nichts mehr). */
    private BlockState hatchedEggs() {
        return this.eggs().setValue(io.github.sirschrolli.kingdomsatwar.nest.SpiderEggsBlock.HATCHED, true);
    }

    private BlockState cocoon(boolean hanging, Direction.Axis axis) {
        return io.github.sirschrolli.kingdomsatwar.registry.NestGear.SILK_COCOON.get().defaultBlockState()
                .setValue(io.github.sirschrolli.kingdomsatwar.nest.CocoonBlock.HANGING, hanging)
                .setValue(io.github.sirschrolli.kingdomsatwar.nest.CocoonBlock.AXIS, axis);
    }

    /** Seide über dem Boden: um (x, z) im Halbmesser {@code r} wird der Boden zu Seide (am Rand ausgefranst). */
    private void silkFloor(int x, int y0, int z, int r) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r + 1 || (Math.max(Math.abs(dx), Math.abs(dz)) == r && DungeonStyle.roll(x + dx, y0, z + dz) < 35)) {
                    continue;
                }
                BlockState floor = this.b.get(x + dx, y0 - 1, z + dz);
                if (!floor.isAir() && !floor.liquid() && floor.isSolid() && this.b.get(x + dx, y0, z + dz).isAir()) {
                    this.set(x + dx, y0 - 1, z + dz, this.silk());
                }
            }
        }
    }

    /**
     * Die Eierkammer: in den Ecken Gelege auf Seide, manche schon leer; in der Mitte (wo frei) ein Hügel aus Seide, auf dem die größten
     * Gelege liegen. Wer zu nahe kommt, dem platzen sie vor den Füßen.
     */
    private void eggChamber(int x0, int y0, int z0, boolean center) {
        for (int[] q : quadrants(3)) {
            int x = x0 + q[0];
            int z = z0 + q[1];
            this.silkFloor(x, y0, z, 1);
            this.put(x, y0, z, this.eggs());
            int sx = q[0] < 7 ? -1 : 1;
            int sz = q[1] < 7 ? -1 : 1;
            if (this.random.nextBoolean()) {
                this.put(x + sx, y0, z, this.hatchedEggs());
            }
            if (this.b.get(x + sx, y0 + 2, z + sz).isAir()) {
                this.set(x + sx, y0 + 2, z + sz, Blocks.COBWEB);
            }
        }
        if (!center) {
            // der Hügel: drei mal drei Seide, die Mitte eine Lage höher; obenauf und an den Ecken Gelege
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    this.set(x0 + 7 + dx, y0, z0 + 7 + dz, this.silk());
                }
            }
            this.set(x0 + 7, y0 + 1, z0 + 7, this.silk());
            this.set(x0 + 7, y0 + 2, z0 + 7, this.eggs());
            this.set(x0 + 6, y0 + 1, z0 + 6, this.eggs());
            this.set(x0 + 8, y0 + 1, z0 + 8, this.hatchedEggs());
            this.set(x0 + 8, y0 + 1, z0 + 6, this.hatchedEggs());
            this.silkFloor(x0 + 7, y0, z0 + 7, 3);
        }
    }

    /** Die Kokonhalle: unter der Decke hängen Kokons, manche tiefer an Fäden aus Netz; am Boden liegen zwei, dazwischen Gebeine. */
    private void cocoonHall(int x0, int y0, int z0, int h, boolean center) {
        int top = y0 + h - 1;
        for (int[] p : new int[][] {{3, 3}, {7, 3}, {11, 3}, {3, 7}, {11, 7}, {3, 11}, {7, 11}, {11, 11}, {7, 7}}) {
            if (center && p[0] == 7 && p[1] == 7) {
                continue;
            }
            int x = x0 + p[0];
            int z = z0 + p[1];
            if (!this.b.get(x, top, z).isAir() || this.b.get(x, top + 1, z).isAir()) {
                continue;
            }
            Direction.Axis axis = (p[0] + p[1]) % 4 == 2 ? Direction.Axis.Z : Direction.Axis.X;
            if (h >= 6 && DungeonStyle.roll(x, top, z) < 45 && this.b.get(x, top - 1, z).isAir()) {
                this.set(x, top, z, Blocks.COBWEB);
                this.set(x, top - 1, z, this.cocoon(true, axis));
            } else {
                this.set(x, top, z, this.cocoon(true, axis));
            }
        }
        this.put(x0 + 5, y0, z0 + 2, this.cocoon(false, Direction.Axis.X));
        this.put(x0 + 12, y0, z0 + 9, this.cocoon(false, Direction.Axis.Z));
        this.put(x0 + 2, y0, z0 + 9, skull(Blocks.SKELETON_SKULL, this.random.nextInt(16)));
        this.put(x0 + 9, y0, z0 + 12, Blocks.BONE_BLOCK.defaultBlockState());
        this.put(x0 + 10, y0, z0 + 12, skull(Blocks.SKELETON_SKULL, this.random.nextInt(16)));
    }

    /** Die Vorratskammer: an den Wänden ohne Tür liegen Kokons in Reihen, dazwischen Gebeine; ein Gelege, ein leeres. */
    private void larder(Room room, int x0, int y0, int z0) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (this.door(room, room.i0, room.j0, dir)) {
                continue;
            }
            Direction.Axis along = dir.getAxis() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z;
            for (int u = 3; u <= 11; u += 2) {
                int[] p = onWall(room, dir, u, 1);
                this.put(p[0], y0, p[1], this.random.nextInt(5) == 0 ? Blocks.BONE_BLOCK.defaultBlockState() : this.cocoon(false, along));
            }
        }
        this.silkFloor(x0 + 4, y0, z0 + 4, 1);
        this.put(x0 + 4, y0, z0 + 4, this.eggs());
        this.put(x0 + 10, y0, z0 + 10, this.hatchedEggs());
        this.put(x0 + 10, y0, z0 + 4, skull(Blocks.SKELETON_SKULL, this.random.nextInt(16)));
    }

    /**
     * Das Netzgewölbe: über Kopfhöhe hängen Netze dicht an dicht von Wand zu Wand, darunter nur vereinzelt (wer hindurch will, schneidet
     * sich frei); in der Mitte (wo frei) ein Kokon auf einem Sockel aus Seide.
     */
    private void webVault(int x0, int y0, int z0, int h, boolean center) {
        for (int x = x0 + 2; x <= x0 + 12; x++) {
            for (int z = z0 + 2; z <= z0 + 12; z++) {
                for (int y = y0 + 1; y <= y0 + h - 2; y++) {
                    int r = DungeonStyle.roll(x, y, z);
                    if ((y >= y0 + 2 ? r < 24 : r < 5) && this.b.get(x, y, z).isAir()) {
                        this.set(x, y, z, Blocks.COBWEB);
                    }
                }
            }
        }
        if (!center) {
            this.set(x0 + 7, y0, z0 + 7, this.silk());
            this.set(x0 + 7, y0 + 1, z0 + 7, this.cocoon(false, Direction.Axis.X));
            this.silkFloor(x0 + 7, y0, z0 + 7, 2);
        }
    }

    /** Die Knochengrube: in der Mitte (wo frei) eine Grube voller Gebeine mit Schädeln obenauf, ein Saum ringsum; Knochenhaufen in den Ecken. */
    private void bonePit(int x0, int y0, int z0, boolean center) {
        if (!center) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int x = x0 + 7 + dx;
                    int z = z0 + 7 + dz;
                    if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                        this.set(x, y0, z, this.slab(SlabType.BOTTOM));
                    } else {
                        this.set(x, y0 - 1, z, Blocks.BONE_BLOCK.defaultBlockState());
                        int roll = DungeonStyle.roll(x, y0, z);
                        if (roll < 30) {
                            this.set(x, y0, z, skull(Blocks.SKELETON_SKULL, roll));
                        }
                    }
                }
            }
        }
        for (int[] q : quadrants(2)) {
            int x = x0 + q[0];
            int z = z0 + q[1];
            int sx = q[0] < 7 ? 1 : -1;
            this.put(x, y0, z, Blocks.BONE_BLOCK.defaultBlockState());
            this.put(x, y0 + 1, z, skull(Blocks.SKELETON_SKULL, this.random.nextInt(16)));
            this.put(x + sx, y0, z, Blocks.BONE_BLOCK.defaultBlockState());
            if (this.b.get(x, y0 + 2, z).isAir()) {
                this.set(x, y0 + 2, z, Blocks.COBWEB);
            }
        }
    }

    /**
     * Die Seidenkammer: an der stillen Wand ein Behang aus Netzen, davor Ballen aus Seide; ein Kokon ist in die Seide eingewoben, der
     * Boden davor glänzt weiß.
     */
    private void silkChamber(Room room, int x0, int y0, int z0, int h) {
        Direction wall = this.quietWall(room);
        if (wall != null) {
            for (int u = 2; u <= 12; u++) {
                int[] p = onWall(room, wall, u, 1);
                for (int y = y0; y <= Math.min(y0 + 3, y0 + h - 2); y++) {
                    if ((u + y) % 2 == 0 || y > y0 + 1) {
                        this.put(p[0], y, p[1], Blocks.COBWEB.defaultBlockState());
                    }
                }
            }
            for (int u : new int[] {3, 4, 10, 11}) {
                int[] p = onWall(room, wall, u, 2);
                this.put(p[0], y0, p[1], this.silk());
                if (u == 4 || u == 10) {
                    this.put(p[0], y0 + 1, p[1], this.silk());
                }
            }
            int[] c = onWall(room, wall, 7, 2);
            this.put(c[0], y0, c[1], this.silk());
            Direction.Axis along = wall.getAxis() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z;
            this.put(c[0], y0 + 1, c[1], this.cocoon(false, along));
            int[] f = onWall(room, wall, 7, 4);
            this.silkFloor(f[0], y0, f[1], 2);
        }
    }

    /** Die Wurzelkammer: von der Decke hängen Wurzeln, in den Ecken ranken Mangrovenwurzeln hinab; Moos und Wurzelerde am Boden. */
    private void rootChamber(int x0, int y0, int z0, int h) {
        int top = y0 + h - 1;
        for (int k = 0; k < 22; k++) {
            int x = x0 + 2 + this.random.nextInt(11);
            int z = z0 + 2 + this.random.nextInt(11);
            if (this.b.get(x, top, z).isAir() && !this.b.get(x, top + 1, z).isAir()) {
                this.set(x, top, z, Blocks.HANGING_ROOTS);
            }
        }
        for (int[] q : quadrants(1)) {
            for (int y = y0; y <= top; y++) {
                if (this.b.get(x0 + q[0], y, z0 + q[1]).isAir() && DungeonStyle.roll(x0 + q[0], y, z0 + q[1]) < 75) {
                    this.set(x0 + q[0], y, z0 + q[1], Blocks.MANGROVE_ROOTS);
                }
            }
        }
        for (int k = 0; k < 16; k++) {
            int x = x0 + 2 + this.random.nextInt(11);
            int z = z0 + 2 + this.random.nextInt(11);
            BlockState floor = this.b.get(x, y0 - 1, z);
            if (!floor.isAir() && floor.isSolid() && this.b.get(x, y0, z).isAir()) {
                this.set(x, y0 - 1, z, this.random.nextInt(3) == 0 ? Blocks.ROOTED_DIRT.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState());
                if (this.random.nextInt(3) == 0) {
                    this.set(x, y0, z, Blocks.MOSS_CARPET);
                }
            }
        }
    }

    /**
     * Das verlassene Lager: Hier rasteten Abenteurer – und kamen nicht weiter. Ein erloschenes Lagerfeuer, zwei Schlafrollen, ein Fass
     * mit Vorräten und eine Laterne; alles unter Netzen, daneben zwei Kokons und ein Schädel.
     */
    private void lostCamp(int x0, int y0, int z0, boolean center) {
        int cx = center ? x0 + 4 : x0 + 7;
        int cz = center ? z0 + 4 : z0 + 7;
        this.put(cx, y0, cz, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false).setValue(CampfireBlock.SIGNAL_FIRE, false));
        for (int k = 0; k < 2; k++) {
            this.put(cx + 2, y0, cz - 1 + k, Blocks.CARPET.pick(DyeColor.RED).defaultBlockState());
            this.put(cx - 1 + k, y0, cz + 2, Blocks.CARPET.pick(DyeColor.GREEN).defaultBlockState());
        }
        this.put(cx + 2, y0, cz + 1, Blocks.CARPET.pick(DyeColor.WHITE).defaultBlockState());
        this.put(cx + 1, y0, cz + 2, Blocks.CARPET.pick(DyeColor.WHITE).defaultBlockState());
        this.put(cx - 2, y0, cz - 1, barrel());
        this.put(cx - 2, y0, cz, Blocks.LANTERN.defaultBlockState());
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int r = DungeonStyle.roll(cx + dx, y0 + 1, cz + dz);
                if (r < 30 && this.b.get(cx + dx, y0 + 1, cz + dz).isAir()) {
                    this.set(cx + dx, y0 + 1, cz + dz, Blocks.COBWEB);
                }
            }
        }
        this.put(cx + 3, y0, cz - 2, this.cocoon(false, Direction.Axis.Z));
        this.put(cx - 3, y0, cz + 2, this.cocoon(false, Direction.Axis.X));
        this.put(cx + 1, y0, cz - 2, skull(Blocks.SKELETON_SKULL, this.random.nextInt(16)));
    }

    /** Netze im Nest: in den oberen Ecken jedes Raums, dazu ein paar unter der Decke. */
    private void nestWebs(Room room, int x0, int y0, int z0, int h) {
        int top = y0 + h - 1;
        for (int[] q : quadrants(1)) {
            int x = x0 + q[0];
            int z = z0 + q[1];
            for (int y = top; y >= top - 1; y--) {
                if (this.b.get(x, y, z).isAir() && this.random.nextInt(4) > 0) {
                    this.set(x, y, z, Blocks.COBWEB);
                }
            }
        }
        for (int k = 0; k < 6; k++) {
            int x = x0 + 1 + this.random.nextInt(13);
            int z = z0 + 1 + this.random.nextInt(13);
            if (this.b.get(x, top, z).isAir() && !this.b.get(x, top + 1, z).isAir()) {
                this.set(x, top, z, Blocks.COBWEB);
            }
        }
    }

    // ---- Pilzhöhle (seit 3.3.5)

    /** Ein Riesenpilz: ein Stiel, darüber ein roter Hut (Kuppel mit Rand) oder ein flacher brauner (so breit, wie Platz ist). */
    private void giantMushroom(int x, int y0, int z, int stem, boolean red) {
        this.column(x, z, y0, stem, Blocks.MUSHROOM_STEM.defaultBlockState());
        int top = y0 + stem;
        if (red) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                        continue;
                    }
                    if ((Math.abs(dx) == 2 || Math.abs(dz) == 2) && this.b.get(x + dx, top - 1, z + dz).isAir()) {
                        this.set(x + dx, top - 1, z + dz, Blocks.RED_MUSHROOM_BLOCK);
                    }
                    if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1 || this.b.get(x + dx, top, z + dz).isAir()) {
                        this.set(x + dx, top, z + dz, Blocks.RED_MUSHROOM_BLOCK);
                    }
                }
            }
        } else {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (Math.abs(dx) == 3 && Math.abs(dz) == 3 || !this.b.get(x + dx, top, z + dz).isAir()) {
                        continue;
                    }
                    this.set(x + dx, top, z + dz, Blocks.BROWN_MUSHROOM_BLOCK);
                }
            }
        }
    }

    /** Der Riesenpilzhain: in den Ecken Riesenpilze, rot und braun, an ihrem Fuß Leuchtpilze und Pilze; in der Mitte (wo frei) ein Moospolster. */
    private void giantGrove(int x0, int y0, int z0, int h, boolean center) {
        int stem = Math.max(2, Math.min(4, h - 3));
        boolean red = true;
        for (int[] q : quadrants(3)) {
            int x = x0 + q[0];
            int z = z0 + q[1];
            this.giantMushroom(x, y0, z, red ? stem : stem + (h >= 7 ? 1 : 0), red);
            int sx = q[0] < 7 ? 1 : -1;
            int sz = q[1] < 7 ? 1 : -1;
            this.put(x + sx, y0, z, ModBlocks.GLOWCAP.get().defaultBlockState());
            this.put(x, y0, z + sz, (red ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).defaultBlockState());
            red = !red;
        }
        if (!center) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    this.set(x0 + 7 + dx, y0 - 1, z0 + 7 + dz, Blocks.MOSS_BLOCK);
                    if ((dx + dz) % 2 == 0) {
                        this.put(x0 + 7 + dx, y0, z0 + 7 + dz, Blocks.MOSS_CARPET.defaultBlockState());
                    }
                }
            }
            this.put(x0 + 7, y0, z0 + 7, FungalGear.PUFFBALL.get().defaultBlockState());
        }
    }

    /**
     * Die Sporenkammer: unter der Decke hängen Sporenblüten, die unablässig Sporen rieseln lassen; am Boden Haufen aus Bovisten auf
     * Moos – wer sie anstößt, dem puffen sie Sporen ins Gesicht.
     */
    private void sporeChamber(int x0, int y0, int z0, int h, boolean center) {
        int top = y0 + h - 1;
        for (int k = 0; k < 7; k++) {
            int x = x0 + 2 + this.random.nextInt(11);
            int z = z0 + 2 + this.random.nextInt(11);
            if (this.b.get(x, top, z).isAir() && !this.b.get(x, top + 1, z).isAir()) {
                this.set(x, top, z, Blocks.SPORE_BLOSSOM);
            }
        }
        for (int[] q : quadrants(3)) {
            for (int[] d : new int[][] {{0, 0}, {1, 0}, {0, 1}}) {
                int x = x0 + q[0] + (q[0] < 7 ? d[0] : -d[0]);
                int z = z0 + q[1] + (q[1] < 7 ? d[1] : -d[1]);
                this.set(x, y0 - 1, z, Blocks.MOSS_BLOCK);
                this.put(x, y0, z, d[0] + d[1] == 0 || this.random.nextBoolean() ? FungalGear.PUFFBALL.get().defaultBlockState()
                        : Blocks.MOSS_CARPET.defaultBlockState());
            }
        }
        if (!center) {
            this.put(x0 + 7, y0, z0 + 7, FungalGear.PUFFBALL.get().defaultBlockState());
            this.put(x0 + 6, y0, z0 + 8, FungalGear.PUFFBALL.get().defaultBlockState());
        }
    }

    /** Die Leuchtgrotte: der Boden voller Leuchtpilze, hier und da glüht Pilzlicht im Boden; in der Mitte (wo frei) ein Weiher. */
    private void glowGrotto(int x0, int y0, int z0, boolean center) {
        for (int k = 0; k < 30; k++) {
            int x = x0 + 2 + this.random.nextInt(11);
            int z = z0 + 2 + this.random.nextInt(11);
            this.put(x, y0, z, ModBlocks.GLOWCAP.get().defaultBlockState());
        }
        for (int[] q : quadrants(4)) {
            int x = x0 + q[0];
            int z = z0 + q[1];
            if (this.b.get(x, y0, z).isAir() || this.b.get(x, y0, z).is(ModBlocks.GLOWCAP.get())) {
                this.set(x, y0 - 1, z, Blocks.SHROOMLIGHT);
                this.set(x, y0, z, Blocks.AIR.defaultBlockState());
            }
        }
        if (!center) {
            this.mossWater(x0 + 6, y0, z0 + 6, 3, 3);
        }
    }

    /** Ein flacher Weiher im Boden (ein Block tief, Ton darunter), ringsum Moos, Seerosen darauf. */
    private void mossWater(int x, int y0, int z, int w, int l) {
        for (int dx = -1; dx <= w; dx++) {
            for (int dz = -1; dz <= l; dz++) {
                boolean rim = dx == -1 || dz == -1 || dx == w || dz == l;
                if (rim) {
                    this.set(x + dx, y0 - 1, z + dz, Blocks.MOSS_BLOCK);
                    if (this.b.get(x + dx, y0, z + dz).is(ModBlocks.GLOWCAP.get())) {
                        continue;
                    }
                    this.set(x + dx, y0, z + dz, (dx + dz) % 2 == 0 ? Blocks.MOSS_CARPET.defaultBlockState() : Blocks.AIR.defaultBlockState());
                } else {
                    this.set(x + dx, y0 - 2, z + dz, Blocks.CLAY);
                    this.set(x + dx, y0 - 1, z + dz, Blocks.WATER);
                    this.set(x + dx, y0, z + dz, (dx * 3 + dz) % 4 == 0 ? Blocks.LILY_PAD.defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    /**
     * Die Hexenküche: an der stillen Wand ein Kessel mit einem Sud, ein Braustand, Fässer, auf einem Sims getopfte Pilze und Kerzen; in
     * der Mitte ein Tisch mit einem Pilzkorb.
     */
    private void witchKitchen(Room room, int x0, int y0, int z0) {
        Direction wall = this.quietWall(room);
        if (wall != null) {
            int[] kettle = onWall(room, wall, 7, 2);
            this.put(kettle[0], y0, kettle[1], Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            int[] stand = onWall(room, wall, 5, 2);
            this.put(stand[0], y0, stand[1], Blocks.BREWING_STAND.defaultBlockState());
            int[] fire = onWall(room, wall, 9, 2);
            this.put(fire[0], y0, fire[1], Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false));
            for (int u : new int[] {3, 11}) {
                int[] p = onWall(room, wall, u, 1);
                this.put(p[0], y0, p[1], barrel());
            }
            for (int u = 3; u <= 11; u++) {
                int[] p = onWall(room, wall, u, 1);
                if (u == 3 || u == 11) {
                    continue;
                }
                this.put(p[0], y0, p[1], this.slab(SlabType.TOP));
                if (this.b.get(p[0], y0 + 1, p[1]).isAir()) {
                    BlockState pot = switch (u % 3) {
                        case 0 -> Blocks.POTTED_RED_MUSHROOM.defaultBlockState();
                        case 1 -> Blocks.POTTED_BROWN_MUSHROOM.defaultBlockState();
                        default -> Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 2).setValue(CandleBlock.LIT, true);
                    };
                    this.set(p[0], y0 + 1, p[1], pot);
                }
            }
        }
        this.put(x0 + 7, y0, z0 + 8, this.slab(SlabType.TOP));
        if (this.b.get(x0 + 7, y0 + 1, z0 + 8).isAir() && this.b.get(x0 + 7, y0, z0 + 8).getBlock() instanceof net.minecraft.world.level.block.SlabBlock) {
            this.set(x0 + 7, y0 + 1, z0 + 8, barrel());
        }
        this.put(x0 + 6, y0, z0 + 8, Blocks.RED_MUSHROOM.defaultBlockState());
        this.put(x0 + 8, y0, z0 + 8, Blocks.BROWN_MUSHROOM.defaultBlockState());
    }

    /** Die Pilzzucht: drei Beete aus Podsol mit Reihen von Pilzen, dazwischen Pfade; Komposter an den Enden. */
    private void mushroomFarm(int x0, int y0, int z0, boolean center) {
        for (int row : new int[] {3, 7, 11}) {
            for (int x = x0 + 3; x <= x0 + 11; x++) {
                int z = z0 + row;
                if (center && Math.abs(x - (x0 + 7)) <= 2 && row == 7) {
                    continue;
                }
                BlockState ground = this.b.get(x, y0 - 1, z);
                if (ground.isAir() || !this.b.get(x, y0, z).isAir()) {
                    continue;
                }
                this.set(x, y0 - 1, z, (x + row) % 4 == 0 ? Blocks.MYCELIUM : Blocks.PODZOL);
                if ((x - x0) % 2 == 1) {
                    this.set(x, y0, z, ((x + row) % 3 == 0 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).defaultBlockState());
                }
            }
            this.put(x0 + 2, y0, z0 + row, Blocks.COMPOSTER.defaultBlockState());
        }
    }

    /** Der Moosweiher: ein Weiher (mitten im Raum oder in der Ecke), Moos ringsum, Farn und Pilze am Ufer. */
    private void mossPool(int x0, int y0, int z0, boolean center) {
        int px = center ? x0 + 2 : x0 + 5;
        int pz = center ? z0 + 2 : z0 + 5;
        int size = center ? 3 : 5;
        this.mossWater(px, y0, pz, size, size);
        for (int k = 0; k < 10; k++) {
            int x = px - 2 + this.random.nextInt(size + 4);
            int z = pz - 2 + this.random.nextInt(size + 4);
            int roll = DungeonStyle.roll(x, y0, z);
            this.put(x, y0, z, (roll < 40 ? Blocks.FERN : roll < 70 ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM).defaultBlockState());
        }
    }

    /** Der Myzelschleier: von der Decke hängt bleiches Moos in langen Fäden, am Boden liegt bleicher Moosteppich wie ein Geflecht. */
    private void myceliumVeil(int x0, int y0, int z0, int h) {
        int top = y0 + h - 1;
        for (int k = 0; k < 26; k++) {
            int x = x0 + 2 + this.random.nextInt(11);
            int z = z0 + 2 + this.random.nextInt(11);
            if (!this.b.get(x, top, z).isAir() || this.b.get(x, top + 1, z).isAir()) {
                continue;
            }
            int length = 1 + this.random.nextInt(Math.max(1, Math.min(4, h - 3)));
            for (int y = top; y > top - length && this.b.get(x, y, z).isAir(); y--) {
                this.set(x, y, z, Blocks.PALE_HANGING_MOSS.defaultBlockState().setValue(HangingMossBlock.TIP, y == top - length + 1));
            }
        }
        for (int k = 0; k < 24; k++) {
            int x = x0 + 2 + this.random.nextInt(11);
            int z = z0 + 2 + this.random.nextInt(11);
            this.put(x, y0, z, Blocks.PALE_MOSS_CARPET.defaultBlockState());
        }
    }

    /**
     * Der verirrte Sammler: Hier kam einer, Pilze zu sammeln, und ging nicht mehr: ein Schädel und Knochen, ein umgestürzter Korb, eine
     * Laterne, ringsum Pilze und Boviste.
     */
    private void lostForager(int x0, int y0, int z0, boolean center) {
        int cx = center ? x0 + 4 : x0 + 7;
        int cz = center ? z0 + 4 : z0 + 7;
        this.put(cx, y0, cz, Blocks.BONE_BLOCK.defaultBlockState());
        this.put(cx + 1, y0, cz, skull(Blocks.SKELETON_SKULL, this.random.nextInt(16)));
        this.put(cx - 1, y0, cz + 1, barrel());
        this.put(cx + 1, y0, cz + 2, Blocks.LANTERN.defaultBlockState());
        this.put(cx - 2, y0, cz - 1, Blocks.CARPET.pick(DyeColor.BROWN).defaultBlockState());
        this.put(cx - 2, y0, cz, Blocks.CARPET.pick(DyeColor.BROWN).defaultBlockState());
        for (int k = 0; k < 12; k++) {
            int x = cx - 3 + this.random.nextInt(7);
            int z = cz - 3 + this.random.nextInt(7);
            int roll = DungeonStyle.roll(x, y0, z);
            this.put(x, y0, z, roll < 35 ? Blocks.RED_MUSHROOM.defaultBlockState() : roll < 70 ? Blocks.BROWN_MUSHROOM.defaultBlockState()
                    : roll < 85 ? ModBlocks.GLOWCAP.get().defaultBlockState() : FungalGear.PUFFBALL.get().defaultBlockState());
        }
    }

    /** In jeder Kammer der Pilzhöhle: Leuchtpilze in den Ecken, hier und da ein Pilz oder Moos am Boden, eine Sporenblüte unter der Decke. */
    private void fungalGrowth(int x0, int y0, int z0, int h) {
        for (int[] q : quadrants(1)) {
            this.put(x0 + q[0], y0, z0 + q[1], ModBlocks.GLOWCAP.get().defaultBlockState());
        }
        for (int k = 0; k < 6; k++) {
            int x = x0 + 1 + this.random.nextInt(13);
            int z = z0 + 1 + this.random.nextInt(13);
            int roll = DungeonStyle.roll(x, y0, z);
            this.put(x, y0, z, (roll < 40 ? Blocks.MOSS_CARPET : roll < 70 ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM).defaultBlockState());
        }
        int top = y0 + h - 1;
        int x = x0 + 3 + this.random.nextInt(9);
        int z = z0 + 3 + this.random.nextInt(9);
        if (this.b.get(x, top, z).isAir() && !this.b.get(x, top + 1, z).isAir()) {
            this.set(x, top, z, Blocks.SPORE_BLOSSOM);
        }
    }

    // ---- Uhrwerk (seit 3.3.6)

    private static BlockState copperChain() {
        return Blocks.COPPER_CHAIN.waxed().weathered().defaultBlockState();
    }

    private static BlockState copperRod(Direction facing) {
        return Blocks.LIGHTNING_ROD.waxed().exposed().defaultBlockState().setValue(BlockStateProperties.FACING, facing);
    }

    private static BlockState bronzeSlab(SlabType type) {
        return DungeonBuilder.slab(ClockTower.CLOCK_BRONZE.slab().get(), type);
    }

    /** Eine Standuhr: ein Kasten aus dunklem Holz, oben das Zifferblatt, darauf eine Krone aus Bronze. */
    private void grandfatherClock(int x, int y0, int z) {
        this.set(x, y0, z, Blocks.STRIPPED_DARK_OAK_WOOD);
        this.set(x, y0 + 1, z, Blocks.STRIPPED_DARK_OAK_WOOD);
        this.set(x, y0 + 2, z, ClockTower.CLOCK_FACE.get());
        if (this.b.get(x, y0 + 3, z).isAir()) {
            this.set(x, y0 + 3, z, bronzeSlab(SlabType.BOTTOM));
        }
    }

    /** Ein großes Zahnrad im Boden: die Nabe aus Uhrwerk, vier Speichen, ein Kranz aus Kupfer und zwölf Zähne darum. */
    private void floorGear(int cx, int y0, int cz) {
        BlockState copper = Blocks.CUT_COPPER.waxed().unaffected().defaultBlockState();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int ax = Math.abs(dx);
                int az = Math.abs(dz);
                int ring = Math.max(ax, az);
                BlockState state;
                if (ring == 0) {
                    state = ClockTower.CLOCKWORK.get().defaultBlockState();
                } else if (ring == 1) {
                    state = ax == 0 || az == 0 ? Blocks.CHISELED_COPPER.waxed().weathered().defaultBlockState() : Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                } else if (ring == 2) {
                    state = copper;
                } else if (Math.min(ax, az) == 0 || Math.min(ax, az) == 2) {
                    state = copper;
                } else {
                    continue;
                }
                this.set(cx + dx, y0 - 1, cz + dz, state);
            }
        }
    }

    /**
     * Die Zahnradkammer: in den Ecken Türme aus Uhrwerk mit einem Gitter obenauf, an ihrem Fuß eine Bronzeplatte und ein Kupferstab; in der
     * Mitte (wo frei) ein großes Zahnrad, in den Boden eingelassen.
     */
    private void gearChamber(int x0, int y0, int z0, int h, boolean center) {
        int tall = Math.max(2, Math.min(4, h - 2));
        for (int[] q : quadrants(2)) {
            int x = x0 + q[0];
            int z = z0 + q[1];
            this.column(x, z, y0, tall, ClockTower.CLOCKWORK.get().defaultBlockState());
            this.set(x, y0 + tall, z, Blocks.COPPER_GRATE.waxed().weathered());
            int sx = q[0] < 7 ? 1 : -1;
            int sz = q[1] < 7 ? 1 : -1;
            this.put(x + sx, y0, z, bronzeSlab(SlabType.BOTTOM));
            this.put(x, y0, z + sz, copperRod(Direction.UP));
        }
        if (!center) {
            this.floorGear(x0 + 7, y0, z0 + 7);
        }
    }

    /**
     * Die Pendelhalle: schwere Pendel hängen von der Decke – Ketten aus Kupfer, unten ein Gewicht aus Kupfer mit einer glimmenden Lampe –,
     * unter jedem eine Bahn aus Kupfer im Boden, quer zur Halle; in den Ecken Standuhren.
     */
    private void pendulumHall(int x0, int y0, int z0, int h, boolean center) {
        int top = y0 + h - 1;
        for (int u : center ? new int[] {3, 11} : new int[] {3, 7, 11}) {
            int x = x0 + u;
            int z = z0 + 7;
            if (h >= 5 && this.b.get(x, top, z).isAir() && !this.b.get(x, top + 1, z).isAir()) {
                for (int y = top; y >= y0 + 2; y--) {
                    this.set(x, y, z, copperChain());
                }
                this.set(x, y0 + 1, z, Blocks.COPPER_BULB.waxed().weathered().defaultBlockState().setValue(BlockStateProperties.LIT, true));
            }
            for (int dz = -2; dz <= 2; dz++) {
                this.set(x, y0 - 1, z + dz, Blocks.CUT_COPPER.waxed().exposed());
            }
        }
        if (h >= 5) {
            for (int[] q : quadrants(1)) {
                if (this.b.get(x0 + q[0], y0, z0 + q[1]).isAir()) {
                    this.grandfatherClock(x0 + q[0], y0, z0 + q[1]);
                }
            }
        }
    }

    /**
     * Die Uhrenkammer: an der stillen Wand ein großes Zifferblatt (drei mal drei, gerahmt in Bronze, in der Mitte die Nabe aus Uhrwerk,
     * davor zwei Zeiger aus Kupfer – der lange auf zwölf, der kurze auf drei), zu beiden Seiten Standuhren; in den Ecken Zahnradstapel, in
     * der Mitte (wo frei) ein Tisch mit einer Laterne. (Das Blatt hängt vor der Wand, nicht in ihr: Die Mauer teilt sich die Kammer mit dem
     * Nachbarfeld, und dessen Kasten schlösse sie wieder.)
     */
    private void clockRoom(Room room, int x0, int y0, int z0, boolean center) {
        Direction wall = this.quietWall(room);
        int h = DungeonBuilder.height(room);
        if (wall != null && h >= 6) {
            // (in hohen Kammern hängt es einen Block über dem Boden – und wo unten an der Wand etwas steht, darüber; ein Gesims aus Stufen
            // und Platten samt seinem Schlussstein unterbricht es, Pfeiler nicht)
            int base = y0 + (h >= 8 ? 1 : 0);
            boolean free = false;
            for (; !free && base + 4 <= y0 + h - 2; base++) {
                free = true;
                for (int u = 5; u <= 9 && free; u++) {
                    int[] p = onWall(room, wall, u, 1);
                    for (int dy = 0; dy <= 4; dy++) {
                        BlockState there = this.b.get(p[0], base + dy, p[1]);
                        free &= there.isAir() || there.getBlock() instanceof net.minecraft.world.level.block.StairBlock
                                || there.getBlock() instanceof net.minecraft.world.level.block.SlabBlock || there.equals(this.s.trim());
                    }
                }
            }
            base--;
            if (free) {
                for (int u = 5; u <= 9; u++) {
                    int[] p = onWall(room, wall, u, 1);
                    for (int dy = 0; dy <= 4; dy++) {
                        boolean frame = u == 5 || u == 9 || dy == 0 || dy == 4;
                        boolean hub = u == 7 && dy == 2;
                        this.set(p[0], base + dy, p[1], frame ? ClockTower.CLOCK_BRONZE.base().get() : hub ? ClockTower.CLOCKWORK.get()
                                : ClockTower.CLOCK_FACE.get());
                    }
                }
                // die Zeiger: vor dem Blatt, der lange von der Nabe hinauf, der kurze zur Seite
                int[] up = onWall(room, wall, 7, 2);
                int[] side = onWall(room, wall, 8, 2);
                if (this.b.get(up[0], base + 3, up[1]).isAir() && this.b.get(side[0], base + 2, side[1]).isAir()) {
                    Direction along = Direction.getApproximateNearest(side[0] - up[0], 0, side[1] - up[1]);
                    this.set(up[0], base + 3, up[1], copperRod(Direction.UP));
                    this.set(side[0], base + 2, side[1], copperRod(along));
                }
            }
            for (int u : new int[] {3, 11}) {
                int[] p = onWall(room, wall, u, 1);
                if (this.b.get(p[0], y0, p[1]).isAir()) {
                    this.grandfatherClock(p[0], y0, p[1]);
                }
            }
        }
        for (int[] q : quadrants(2)) {
            this.put(x0 + q[0], y0, z0 + q[1], ClockTower.CLOCKWORK.get().defaultBlockState());
        }
        if (!center) {
            this.put(x0 + 7, y0, z0 + 8, bronzeSlab(SlabType.TOP));
            if (this.b.get(x0 + 7, y0 + 1, z0 + 8).isAir() && this.b.get(x0 + 7, y0, z0 + 8).getBlock() instanceof net.minecraft.world.level.block.SlabBlock) {
                this.set(x0 + 7, y0 + 1, z0 + 8, Blocks.LANTERN.defaultBlockState());
            }
        }
    }

    /**
     * Die Werkstatt des Uhrmachers: an der stillen Wand eine lange Werkbank aus Bronze mit Amboss, Werkbank und Schmiedetisch, Kerzen und
     * einer Lampe darauf, Fässer an den Enden; in der Mitte (wo frei) ein halb fertiger Automat aus Kupfer, ringsum Teile.
     */
    private void clockWorkshop(Room room, int x0, int y0, int z0, boolean center) {
        Direction wall = this.quietWall(room);
        if (wall != null) {
            for (int u = 3; u <= 11; u++) {
                int[] p = onWall(room, wall, u, 1);
                BlockState piece = switch (u) {
                    case 3, 11 -> barrel();
                    case 5 -> Blocks.CRAFTING_TABLE.defaultBlockState();
                    case 7 -> Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, wall.getClockWise());
                    case 9 -> Blocks.SMITHING_TABLE.defaultBlockState();
                    default -> bronzeSlab(SlabType.TOP);
                };
                this.put(p[0], y0, p[1], piece);
                if (this.b.get(p[0], y0 + 1, p[1]).isAir() && this.b.get(p[0], y0, p[1]).getBlock() instanceof net.minecraft.world.level.block.SlabBlock) {
                    BlockState on = switch (u) {
                        case 6 -> Blocks.COPPER_LANTERN.waxed().unaffected().defaultBlockState();
                        case 8 -> copperRod(wall.getClockWise());
                        default -> DungeonBuilder.candles(2);
                    };
                    this.set(p[0], y0 + 1, p[1], on);
                }
            }
        }
        if (!center) {
            this.set(x0 + 7, y0 - 1, z0 + 7, Blocks.CHISELED_COPPER.waxed().weathered());
            this.put(x0 + 7, y0, z0 + 7, facing(Blocks.COPPER_GOLEM_STATUE.waxed().unaffected(), wall != null ? wall.getOpposite() : Direction.SOUTH));
            this.put(x0 + 6, y0, z0 + 8, bronzeSlab(SlabType.BOTTOM));
            this.put(x0 + 8, y0, z0 + 6, copperRod(Direction.EAST));
            this.put(x0 + 8, y0, z0 + 8, ClockTower.CLOCKWORK.get().defaultBlockState());
        }
    }

    /**
     * Die Dampfkammer: zwei Kessel aus Kupfer (zwei mal zwei, oben genietet), ein Rohr von jedem zur Decke; im Boden Schlote, aus denen
     * weißer Dampf steigt (Feuer unter einem Kranz aus Gittern) – wer hineintritt, verbrüht sich.
     */
    private void steamChamber(int x0, int y0, int z0, int h, boolean center) {
        int tall = Math.max(2, Math.min(3, h - 2));
        for (int[] q : new int[][] {{3, 3}, {10, 10}}) {
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) {
                    this.column(x0 + q[0] + dx, z0 + q[1] + dz, y0, tall, Blocks.COPPER_BLOCK.waxed().exposed().defaultBlockState());
                    this.set(x0 + q[0] + dx, y0 + tall, z0 + q[1] + dz, Blocks.CHISELED_COPPER.waxed().exposed());
                }
            }
            for (int y = y0 + tall + 1; y < y0 + h && this.b.get(x0 + q[0], y, z0 + q[1]).isAir(); y++) {
                this.set(x0 + q[0], y, z0 + q[1], copperRod(Direction.UP));
            }
        }
        for (int[] v : center ? new int[][] {{3, 11}, {11, 3}} : new int[][] {{3, 11}, {11, 3}, {7, 7}}) {
            int x = x0 + v[0];
            int z = z0 + v[1];
            if (!this.b.get(x, y0, z).isAir()) {
                continue;
            }
            this.set(x, y0 - 2, z, Blocks.HAY_BLOCK);
            this.set(x, y0 - 1, z, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true));
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dz != 0) {
                        this.set(x + dx, y0 - 1, z + dz, Blocks.COPPER_GRATE.waxed().oxidized());
                    }
                }
            }
        }
    }

    /**
     * Die Glockenstube: in der Mitte (wo frei) hängt eine große Glocke an einer Kette von der Decke, unter ihr ein Kranz aus Bronze im
     * Boden; in den Ecken kleinere Glocken auf Sockeln aus Bronze.
     */
    private void bellChamber(int x0, int y0, int z0, int h, boolean center) {
        int top = y0 + h - 1;
        if (!center) {
            int x = x0 + 7;
            int z = z0 + 7;
            if (h >= 5 && this.b.get(x, top, z).isAir() && !this.b.get(x, top + 1, z).isAir()) {
                for (int y = top; y >= y0 + 3; y--) {
                    this.set(x, y, z, copperChain());
                }
                this.set(x, y0 + 2, z, Blocks.BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT,
                        net.minecraft.world.level.block.state.properties.BellAttachType.CEILING));
            }
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) == 2 && Math.abs(dx) + Math.abs(dz) < 4) {
                        this.set(x + dx, y0 - 1, z + dz, ClockTower.CLOCK_BRONZE.base().get());
                    }
                }
            }
        }
        for (int[] q : quadrants(3)) {
            int x = x0 + q[0];
            int z = z0 + q[1];
            if (!this.b.get(x, y0, z).isAir() || !this.b.get(x, y0 + 1, z).isAir()) {
                continue;
            }
            this.set(x, y0, z, ClockTower.CLOCK_BRONZE.base().get());
            Direction toward = Math.abs(q[0] - 7) >= Math.abs(q[1] - 7) ? (q[0] < 7 ? Direction.EAST : Direction.WEST)
                    : (q[1] < 7 ? Direction.SOUTH : Direction.NORTH);
            this.set(x, y0 + 1, z, Blocks.BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.FACING, toward));
        }
    }

    /**
     * Die Spieluhr: ein Podest aus Kupfer mit einem Plattenspieler, ringsum ein Kreis aus Notenblöcken mit Kerzen, und davor die Tänzerin
     * der Spieluhr – ein Automat aus Kupfer, die Arme ausgebreitet.
     */
    private void musicBox(int x0, int y0, int z0, boolean center) {
        int cx = center ? x0 + 4 : x0 + 7;
        int cz = center ? z0 + 4 : z0 + 7;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                this.set(cx + dx, y0 - 1, cz + dz, Blocks.CHISELED_COPPER.waxed().unaffected());
            }
        }
        this.put(cx, y0, cz, Blocks.JUKEBOX.defaultBlockState());
        for (int[] d : new int[][] {{2, 0}, {-2, 0}, {0, 2}, {0, -2}, {2, 2}, {2, -2}, {-2, 2}, {-2, -2}}) {
            this.put(cx + d[0], y0, cz + d[1], Blocks.NOTE_BLOCK.defaultBlockState());
            if (d[0] != 0 && d[1] != 0 && this.b.get(cx + d[0], y0, cz + d[1]).is(Blocks.NOTE_BLOCK)
                    && this.b.get(cx + d[0], y0 + 1, cz + d[1]).isAir()) {
                this.set(cx + d[0], y0 + 1, cz + d[1], DungeonBuilder.candles(1));
            }
        }
        this.put(cx, y0, cz + 3, facing(Blocks.COPPER_GOLEM_STATUE.waxed().unaffected(), Direction.SOUTH)
                .setValue(net.minecraft.world.level.block.CopperGolemStatueBlock.POSE, net.minecraft.world.level.block.CopperGolemStatueBlock.Pose.STAR));
    }

    /**
     * Das Lager des Uhrmachers: in zwei Reihen Fässer, Rohkupfer, Zahnräder und Kupferblöcke, manches gestapelt; dazwischen Kupferstäbe
     * und ein paar Sprungfedern – auf Lager, aber gespannt.
     */
    private void partsStore(int x0, int y0, int z0, boolean center) {
        for (int row : new int[] {3, 11}) {
            int z = z0 + row;
            for (int x = x0 + 3; x <= x0 + 11; x++) {
                int roll = DungeonStyle.roll(x, y0, z);
                BlockState stock = roll < 38 ? barrel() : roll < 56 ? Blocks.RAW_COPPER_BLOCK.defaultBlockState()
                        : roll < 72 ? ClockTower.CLOCKWORK.get().defaultBlockState() : roll < 84 ? Blocks.COPPER_BLOCK.waxed().weathered().defaultBlockState()
                        : null;
                if (stock == null) {
                    continue;
                }
                this.put(x, y0, z, stock);
                if (roll < 22 && this.b.get(x, y0, z).is(Blocks.BARREL)) {
                    this.put(x, y0 + 1, z, barrel());
                }
            }
        }
        this.put(x0 + 4, y0, z0 + 6, copperRod(Direction.EAST));
        this.put(x0 + 10, y0, z0 + 8, copperRod(Direction.SOUTH));
        for (int[] s : center ? new int[][] {{5, 5}, {9, 9}} : new int[][] {{5, 7}, {9, 7}}) {
            this.put(x0 + s[0], y0, z0 + s[1], ClockworkGear.SPRING_PLATE.get().defaultBlockState());
        }
    }

    /** In jeder Kammer des Uhrwerks: in zwei Ecken ein Zahnradstapel, hier und da eine Kette von der Decke, manchmal eine Sprungfeder. */
    private void clockworkTouches(int x0, int y0, int z0, int h) {
        int[][] corners = quadrants(1);
        for (int k : new int[] {0, 3}) {
            this.put(x0 + corners[k][0], y0, z0 + corners[k][1], ClockTower.CLOCKWORK.get().defaultBlockState());
        }
        int top = y0 + h - 1;
        for (int k = 0; k < 3; k++) {
            int x = x0 + 2 + this.random.nextInt(11);
            int z = z0 + 2 + this.random.nextInt(11);
            if (!this.b.get(x, top, z).isAir() || this.b.get(x, top + 1, z).isAir()) {
                continue;
            }
            int length = 1 + this.random.nextInt(2);
            for (int y = top; y > top - length && this.b.get(x, y, z).isAir(); y--) {
                this.set(x, y, z, copperChain());
            }
        }
        if (this.random.nextInt(3) == 0) {
            this.put(x0 + 3 + this.random.nextInt(9), y0, z0 + 3 + this.random.nextInt(9), ClockworkGear.SPRING_PLATE.get().defaultBlockState());
        }
    }

    // ---- Schmiede (neu seit 3.2.6)

    /** Das Erzlager: Haufen aus Roherz (Eisen, Kupfer, Gold) in den Ecken, Fässer dazwischen. */
    private void oreStore(int x0, int y0, int z0) {
        Block[] ores = {Blocks.RAW_IRON_BLOCK, Blocks.RAW_COPPER_BLOCK, Blocks.RAW_IRON_BLOCK, Blocks.RAW_GOLD_BLOCK};
        int k = 0;
        for (int[] q : new int[][] {{2, 2, 1, 1}, {12, 2, -1, 1}, {2, 12, 1, -1}, {12, 12, -1, -1}}) {
            Block ore = ores[k++];
            for (int a = 0; a < 3; a++) {
                for (int c = 0; c < 3 - a; c++) {
                    this.put(x0 + q[0] + a * q[2], y0, z0 + q[1] + c * q[3], ore.defaultBlockState());
                }
            }
            this.put(x0 + q[0], y0 + 1, z0 + q[1], ore.defaultBlockState());
        }
        this.put(x0 + 5, y0, z0 + 2, barrel());
        this.put(x0 + 9, y0, z0 + 12, barrel());
    }

    /** Die Schmelzgrube: Hochöfen, Kessel voller Lava, glühende Steine im Boden der Ecken, Trichter an Ketten. */
    private void smeltPit(int x0, int y0, int z0, int h) {
        for (int[] q : new int[][] {{2, 2}, {11, 11}}) {
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) {
                    this.set(x0 + q[0] + dx, y0 - 1, z0 + q[1] + dz, Blocks.MAGMA_BLOCK.defaultBlockState());
                }
            }
        }
        this.put(x0 + 11, y0, z0 + 2, facing(Blocks.BLAST_FURNACE, Direction.SOUTH));
        this.put(x0 + 12, y0, z0 + 2, facing(Blocks.BLAST_FURNACE, Direction.SOUTH));
        this.put(x0 + 2, y0, z0 + 11, Blocks.LAVA_CAULDRON.defaultBlockState());
        this.put(x0 + 3, y0, z0 + 12, Blocks.LAVA_CAULDRON.defaultBlockState());
        this.put(x0 + 12, y0, z0 + 3, Blocks.HOPPER.defaultBlockState());
        this.column(x0 + 12, z0 + 3, y0 + 1, h - 1, DungeonBuilder.chain());
    }

    /** Die Kettenwerkstatt: Ketten hängen überall von der Decke, Ambosse, Eisenblöcke, Gitterstäbe als Gestelle. */
    private void chainWorks(Room room, int x0, int y0, int z0, int h) {
        for (int[] p : new int[][] {{3, 3}, {3, 11}, {11, 3}, {11, 11}, {2, 7}, {12, 7}, {7, 2}, {7, 12}}) {
            if (p[0] == 7 || p[1] == 7) {
                this.column(x0 + p[0], z0 + p[1], y0 + 4, h - 4, DungeonBuilder.chain());
            } else {
                this.column(x0 + p[0], z0 + p[1], y0 + 1, h - 1, DungeonBuilder.chain());
            }
        }
        this.put(x0 + 2, y0, z0 + 3, facing(Blocks.ANVIL, Direction.SOUTH));
        this.put(x0 + 12, y0, z0 + 11, facing(Blocks.ANVIL, Direction.NORTH));
        this.put(x0 + 11, y0, z0 + 2, Blocks.IRON_BLOCK.defaultBlockState());
        this.put(x0 + 2, y0, z0 + 12, Blocks.IRON_BLOCK.defaultBlockState());
        for (int k = 2; k <= 4; k++) {
            this.put(x0 + 12, y0, z0 + k + 1, Blocks.IRON_BARS.defaultBlockState());
            this.put(x0 + k, y0, z0 + 12, Blocks.IRON_BARS.defaultBlockState());
        }
    }

    /** Das Kohlenlager: Kohlenhaufen in den Ecken, ein glimmender Meiler, Fässer. */
    private void coalStore(int x0, int y0, int z0) {
        for (int[] q : new int[][] {{2, 2, 1, 1}, {12, 12, -1, -1}}) {
            for (int a = 0; a < 3; a++) {
                for (int c = 0; c < 3 - a; c++) {
                    this.put(x0 + q[0] + a * q[2], y0, z0 + q[1] + c * q[3], Blocks.COAL_BLOCK.defaultBlockState());
                }
            }
            this.put(x0 + q[0], y0 + 1, z0 + q[1], Blocks.COAL_BLOCK.defaultBlockState());
        }
        this.put(x0 + 11, y0, z0 + 3, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false));
        this.put(x0 + 3, y0, z0 + 11, barrel());
        this.put(x0 + 2, y0, z0 + 11, barrel());
        this.put(x0 + 12, y0, z0 + 2, barrel());
    }

    // ---- Eis (neu seit 3.2.6)

    /** Das Eisgefängnis: zwei Zellen aus Gitterstäben, darin Gefangene, im Eis erstarrt (Schädel auf Packeis). */
    private void icePrison(int x0, int y0, int z0, int h) {
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        for (int[] c : new int[][] {{2, 2, 1}, {12, 12, -1}}) {
            for (int k = 0; k <= 2; k++) {
                for (int y = y0; y < y0 + 3; y++) {
                    this.put(x0 + c[0] + 2 * c[2], y, z0 + c[1] + k * c[2], bars);
                    this.put(x0 + c[0] + k * c[2], y, z0 + c[1] + 2 * c[2], bars);
                }
            }
            this.put(x0 + c[0], y0, z0 + c[1], Blocks.PACKED_ICE.defaultBlockState());
            this.set(x0 + c[0], y0 + 1, z0 + c[1], skull(Blocks.SKELETON_SKULL, this.random.nextInt(16)));
            this.column(x0 + c[0] + c[2], z0 + c[1] + c[2], y0 + 1, h - 1, DungeonBuilder.chain());
        }
        this.put(x0 + 11, y0, z0 + 3, Blocks.BLUE_ICE.defaultBlockState());
        this.put(x0 + 3, y0, z0 + 11, Blocks.BLUE_ICE.defaultBlockState());
    }

    /** Die Vorratskammer: Fässer, Stapel aus Packeis, Heu unter Schnee, getrockneter Seetang. */
    private void frostStore(int x0, int y0, int z0) {
        int k = 0;
        for (int[] q : quadrants(3)) {
            int x = x0 + q[0];
            int z = z0 + q[1];
            switch (k++ % 3) {
                case 0 -> {
                    this.put(x, y0, z, barrel());
                    this.put(x, y0 + 1, z, barrel());
                    this.put(x + (q[0] < 7 ? 1 : -1), y0, z, barrel());
                }
                case 1 -> {
                    this.put(x, y0, z, Blocks.HAY_BLOCK.defaultBlockState());
                    this.put(x, y0 + 1, z, Blocks.SNOW.defaultBlockState());
                    this.put(x, y0, z + (q[1] < 7 ? 1 : -1), Blocks.DRIED_KELP_BLOCK.defaultBlockState());
                }
                default -> {
                    this.put(x, y0, z, Blocks.PACKED_ICE.defaultBlockState());
                    this.put(x, y0 + 1, z, Blocks.PACKED_ICE.defaultBlockState());
                    this.put(x + (q[0] < 7 ? 1 : -1), y0, z, Blocks.PACKED_ICE.defaultBlockState());
                }
            }
        }
    }

    /** Die Frostschmiede: Ambosse auf Packeis, eine Esse aus blauem Eis mit Seelenfeuer, ein Schleifstein. */
    private void frostForge(int x0, int y0, int z0) {
        this.put(x0 + 3, y0, z0 + 3, Blocks.PACKED_ICE.defaultBlockState());
        this.put(x0 + 3, y0 + 1, z0 + 3, facing(Blocks.ANVIL, Direction.EAST));
        for (int dx = 0; dx < 2; dx++) {
            this.put(x0 + 11 + dx, y0, z0 + 11, Blocks.BLUE_ICE.defaultBlockState());
            this.put(x0 + 11 + dx, y0 + 1, z0 + 11, Blocks.BLUE_ICE.defaultBlockState());
        }
        this.put(x0 + 11, y0, z0 + 10, Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false));
        this.put(x0 + 11, y0, z0 + 3, Blocks.GRINDSTONE.defaultBlockState());
        this.put(x0 + 3, y0, z0 + 11, Blocks.SMITHING_TABLE.defaultBlockState());
    }

    /** Der Schneegarten: verschneite Sträucher aus Fichtenlaub, ein gefrorener Brunnen, Schneewehen. */
    private void snowGarden(int x0, int y0, int z0) {
        BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        for (int[] q : new int[][] {{2, 2}, {11, 2}, {2, 11}}) {
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) {
                    this.set(x0 + q[0] + dx, y0 - 1, z0 + q[1] + dz, Blocks.SNOW_BLOCK.defaultBlockState());
                    this.put(x0 + q[0] + dx, y0, z0 + q[1] + dz, leaves);
                }
            }
            this.put(x0 + q[0], y0 + 1, z0 + q[1], leaves);
            this.set(x0 + q[0] + 1, y0 + 1, z0 + q[1] + 1, Blocks.SNOW.defaultBlockState());
        }
        this.put(x0 + 11, y0, z0 + 11, this.s.trim());
        this.put(x0 + 11, y0 + 1, z0 + 11, Blocks.BLUE_ICE.defaultBlockState());
        this.put(x0 + 12, y0, z0 + 12, Blocks.PACKED_ICE.defaultBlockState());
    }

    // ---- Versunkenes (neu seit 3.2.6)

    /** Die Muschelgrotte: Haufen aus Prismarin, Knochen wie große Muscheln, Seegurken, tote Korallenfächer an den Wänden. */
    private void shellGrotto(Room room, int x0, int y0, int z0) {
        for (int[] q : new int[][] {{2, 2, 1, 1}, {12, 12, -1, -1}}) {
            for (int a = 0; a < 3; a++) {
                for (int c = 0; c < 3 - a; c++) {
                    this.put(x0 + q[0] + a * q[2], y0, z0 + q[1] + c * q[3], (a + c) % 2 == 0 ? Blocks.PRISMARINE.defaultBlockState()
                            : Blocks.DARK_PRISMARINE.defaultBlockState());
                }
            }
            this.put(x0 + q[0], y0 + 1, z0 + q[1], DungeonBuilder.pickles(3));
        }
        this.put(x0 + 11, y0, z0 + 3, Blocks.BONE_BLOCK.defaultBlockState());
        this.put(x0 + 3, y0, z0 + 11, Blocks.BONE_BLOCK.defaultBlockState());
        this.put(x0 + 3, y0 + 1, z0 + 11, DungeonBuilder.pickles(2));
        Block[] fans = {Blocks.DEAD_BRAIN_CORAL_WALL_FAN, Blocks.DEAD_TUBE_CORAL_WALL_FAN, Blocks.DEAD_FIRE_CORAL_WALL_FAN};
        for (Direction wall : Direction.Plane.HORIZONTAL) {
            if (this.door(room, room.i0, room.j0, wall)) {
                continue;
            }
            for (int u : new int[] {6, 8}) {
                int x = wall == Direction.WEST ? x0 + 1 : wall == Direction.EAST ? x0 + CELL - 1 : x0 + u;
                int z = wall == Direction.NORTH ? z0 + 1 : wall == Direction.SOUTH ? z0 + CELL - 1 : z0 + u;
                BlockState fan = fans[this.random.nextInt(fans.length)].defaultBlockState()
                        .setValue(HorizontalDirectionalBlock.FACING, wall.getOpposite()).setValue(BlockStateProperties.WATERLOGGED, false);
                if (this.b.get(x, y0 + 3, z).isAir()) {
                    this.set(x, y0 + 3, z, fan);
                }
            }
        }
    }


    /** Der Seetanggarten: Becken im Boden der Ecken, darin Seetang und Seegras. */
    private void kelpGarden(int x0, int y0, int z0) {
        for (int[] q : quadrants(3)) {
            for (int dx = -1; dx <= 0; dx++) {
                for (int dz = -1; dz <= 0; dz++) {
                    int x = x0 + q[0] + (q[0] < 7 ? dx + 1 : dx);
                    int z = z0 + q[1] + (q[1] < 7 ? dz + 1 : dz);
                    boolean kelp = (dx + dz) % 2 == 0;
                    this.set(x, y0 - 1, z, kelp ? Blocks.KELP.defaultBlockState() : Blocks.SEAGRASS.defaultBlockState());
                }
            }
        }
        this.put(x0 + 7, y0, z0 + 2, Blocks.SEA_LANTERN.defaultBlockState());
    }

    /** Der Korallenaltar: an der stillen Wand ein Altar aus toten Korallen, darauf ein Kanal und Seelaternen, Seegurken davor. */
    private void coralAltar(Room room, int x0, int y0, int z0) {
        Direction wall = this.quietWall(room);
        Direction facing = wall == null ? Direction.NORTH : wall;
        int[] a = onWall(room, facing, 7, 2);
        Block[] corals = {Blocks.DEAD_BRAIN_CORAL_BLOCK, Blocks.DEAD_FIRE_CORAL_BLOCK, Blocks.DEAD_HORN_CORAL_BLOCK};
        for (int w = -1; w <= 1; w++) {
            int x = a[0] + (facing.getAxis() == Direction.Axis.Z ? w : 0);
            int z = a[1] + (facing.getAxis() == Direction.Axis.X ? w : 0);
            this.put(x, y0, z, corals[w + 1].defaultBlockState());
            this.set(x, y0 + 1, z, w == 0 ? Blocks.CONDUIT.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, false)
                    : Blocks.SEA_LANTERN.defaultBlockState());
        }
        for (int[] q : quadrants(3)) {
            this.put(x0 + q[0], y0, z0 + q[1], DungeonBuilder.pickles(1 + this.random.nextInt(3)));
        }
    }

    /** Die ertrunkene Bibliothek: Regale voller nasser Bücher, Prismarin dazwischen, nasse Schwämme, Pfützen im Boden. */
    private void drownedLibrary(Room room, int x0, int y0, int z0, int h) {
        this.library(room, x0, y0, z0, h, false);
        for (int[] q : quadrants(3)) {
            this.set(x0 + q[0], y0 - 1, z0 + q[1], Blocks.WATER.defaultBlockState());
            this.put(x0 + q[0] + (q[0] < 7 ? 1 : -1), y0, z0 + q[1], Blocks.WET_SPONGE.defaultBlockState());
        }
        this.put(x0 + 3, y0, z0 + 3, Blocks.PRISMARINE_BRICKS.defaultBlockState());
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
        switch (Math.floorMod(room.furnish, DungeonForms.furnishings(Kind.GUARD))) {
            case 3 -> {
                // das Waffenlager: Speerständer an den Wänden ohne Tür, Fässer, Schleifstein und Schmiedetisch, Zielscheiben
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    if (this.door(room, room.i0, room.j0, dir)) {
                        continue;
                    }
                    for (int u = 5; u <= 9; u++) {
                        int[] p = onWall(room, dir, u, 1);
                        this.put(p[0], y0, p[1], this.slab(SlabType.BOTTOM));
                        this.set(p[0], y0 + 1, p[1], Blocks.LIGHTNING_ROD.waxed().weathered().defaultBlockState());
                    }
                }
                this.put(x0 + 2, y0, z0 + 2, barrel());
                this.put(x0 + 3, y0, z0 + 2, barrel());
                this.put(x0 + 2, y0 + 1, z0 + 2, barrel());
                this.put(x0 + 12, y0, z0 + 2, Blocks.GRINDSTONE.defaultBlockState());
                this.put(x0 + 2, y0, z0 + 12, Blocks.SMITHING_TABLE.defaultBlockState());
                this.put(x0 + 12, y0, z0 + 12, Blocks.TARGET.defaultBlockState());
                this.put(x0 + 12, y0 + 1, z0 + 12, Blocks.TARGET.defaultBlockState());
            }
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
    }

    // =====================================================================================
    // Fallenräume (die Fallen selbst setzt DungeonTraps)
    // =====================================================================================

    private void trapRoom(Room room) {
        DungeonTraps.Layout layout = DungeonTraps.layout(this.d.plan, room, this.d.has(DungeonBane.TRAP_MASTER));
        if (layout == null) {
            return;
        }
        int y0 = layout.y0();
        int h = DungeonBuilder.height(room);
        boolean cave = room.form == DungeonForms.Form.CAVE || room.form == DungeonForms.Form.CAVERN;
        switch (layout.type()) {
            case SPIKE_FIELD -> {
                for (BlockPos p : layout.spikes()) {
                    // (in einer Höhle nur, wo der Fels Platz lässt)
                    if (!cave || this.b.get(p.getX(), p.getY(), p.getZ()).isAir()) {
                        this.set(p.getX(), p.getY(), p.getZ(), DungeonTraps.spikeState());
                    }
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
                if (layout.plate() != null && !this.d.has(DungeonBane.HIDDEN_PLATES)) {
                    BlockPos p = layout.plate();
                    this.set(p.getX(), p.getY(), p.getZ(), this.plate());
                }
            }
            case VENTS -> {
                BlockState vent = Dungeons.DUNGEON_VENT.get().defaultBlockState().setValue(DungeonVentBlock.THEME, this.theme);
                for (BlockPos p : layout.ventsA()) {
                    this.set(p.getX(), p.getY(), p.getZ(), vent);
                }
                for (BlockPos p : layout.ventsB()) {
                    this.set(p.getX(), p.getY(), p.getZ(), vent);
                }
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
     * Wasser über Magma, das hinabzieht (Versunkenes), Stacheln (Gruft) oder Treibsand (Sandgrab, seit 3.3.3). Hinüber führen nur die
     * Bröckelpfade; in den Ecken Leitern.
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
                    // seit 3.3.3: im Sandgrab Treibsand (zwei tief) statt Stacheln
                    case TOMB -> {
                        this.set(x, y0 - 4, z, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.QUICKSAND.get().defaultBlockState());
                        this.set(x, y0 - 3, z, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.QUICKSAND.get().defaultBlockState());
                        this.set(x, y0 - 2, z, air);
                    }
                    // seit 3.3.4: im Spinnennest fangen Netze den Sturz – und halten fest
                    case NEST -> {
                        this.set(x, y0 - 3, z, Blocks.COBWEB.defaultBlockState());
                        this.set(x, y0 - 2, z, (x + z) % 3 == 0 ? Blocks.COBWEB.defaultBlockState() : air);
                    }
                    // seit 3.3.5: in der Pilzhöhle liegen unten Boviste auf Myzel – sie puffen dem Gefallenen Sporen ins Gesicht
                    case FUNGAL -> {
                        this.set(x, y0 - 4, z, Blocks.MYCELIUM.defaultBlockState());
                        this.set(x, y0 - 3, z, (x + z) % 2 == 0 ? FungalGear.PUFFBALL.get().defaultBlockState() : air);
                        this.set(x, y0 - 2, z, air);
                    }
                    // seit 3.3.6: im Uhrwerk glühen unten Kohlen zwischen Gittern – der Dampfkessel
                    case CLOCKWORK -> {
                        this.set(x, y0 - 4, z, Blocks.STONE.defaultBlockState());
                        this.set(x, y0 - 3, z, (x + z) % 2 == 0 ? Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false)
                                : Blocks.COPPER_GRATE.waxed().oxidized().defaultBlockState());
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
        Direction door = this.facingDoor(room);
        BlockState light = this.theme == DungeonTheme.SUNKEN ? DungeonBuilder.pickles(3) : DungeonBuilder.candles(3);
        switch (Math.floorMod(room.furnish, DungeonForms.furnishings(Kind.TREASURE))) {
            case 1 -> {
                // der Schatzhaufen: Gold und Rohgold in den Ecken, die Truhe auf einem Goldblock in der Mitte
                for (int[] q : quadrants(3)) {
                    this.put(room.i0 * CELL + q[0], y0, room.j0 * CELL + q[1], (this.random.nextBoolean() ? Blocks.GOLD_BLOCK : Blocks.RAW_GOLD_BLOCK)
                            .defaultBlockState());
                    this.put(room.i0 * CELL + q[0] + (q[0] < 7 ? -1 : 1), y0, room.j0 * CELL + q[1], Blocks.RAW_GOLD_BLOCK.defaultBlockState());
                    this.put(room.i0 * CELL + q[0], y0 + 1, room.j0 * CELL + q[1], light);
                }
                this.set(cx, y0, cz, Blocks.GOLD_BLOCK.defaultBlockState());
                this.chestAt(cx, y0 + 1, cz, door, ModLootTables.DUNGEON_TREASURE);
            }
            case 2 -> {
                // der Hort hinter Gittern: ein Käfig aus Gitterstäben um die Truhe, zur Tür hin eine Lücke
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dz == 0 || dx == door.getStepX() && dz == door.getStepZ()) {
                            continue;
                        }
                        this.set(cx + dx, y0, cz + dz, Blocks.IRON_BARS.defaultBlockState());
                        this.set(cx + dx, y0 + 1, cz + dz, Blocks.IRON_BARS.defaultBlockState());
                    }
                }
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        this.set(cx + dx, y0 + 2, cz + dz, this.slab(SlabType.BOTTOM));
                    }
                }
                this.chestAt(cx, y0, cz, door, ModLootTables.DUNGEON_TREASURE);
                for (int[] q : quadrants(3)) {
                    this.put(room.i0 * CELL + q[0], y0, room.j0 * CELL + q[1], light);
                }
            }
            default -> {
                // ein Podest mit der Truhe, rundherum Kerzen
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        this.set(cx + dx, y0, cz + dz, this.slab(SlabType.BOTTOM));
                    }
                }
                this.set(cx, y0, cz, this.s.trim());
                this.chestAt(cx, y0 + 1, cz, door, ModLootTables.DUNGEON_TREASURE);
                for (int[] p : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
                    this.set(cx + p[0], y0 + 1, cz + p[1], light);
                }
            }
        }
        // gegenüber der Tür die verschlossene Schatztruhe (seit 3.2.5): Ein Gewölbeschlüssel öffnet sie – die Wächter tragen ihn
        this.lockedChest(cx - door.getStepX() * 4, y0, cz - door.getStepZ() * 4, door);
    }

    /** Eine verschlossene Schatztruhe (mit der Vorderseite nach {@code facing}). */
    private void lockedChest(int x, int y, int z, Direction facing) {
        this.set(x, y, z, io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils.LOCKED_CHEST.get().defaultBlockState()
                .setValue(io.github.sirschrolli.kingdomsatwar.dungeon.spoils.LockedChestBlock.FACING, facing));
    }

    private void shrine(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = room.i0 * CELL;
        int z0 = room.j0 * CELL;
        int cx = x0 + CELL / 2;
        int cz = z0 + CELL / 2;
        switch (Math.floorMod(room.furnish, DungeonForms.furnishings(Kind.SHRINE))) {
            case 1 -> {
                // der Brunnenschrein: ein Becken in der Mitte, ein Kranz aus Kerzen, Blumentöpfe in den Ecken
                if (room.form.center) {
                    this.put(cx, y0 + 1, cz, DungeonBuilder.candles(4));
                } else {
                    this.pool(cx - 1, y0, cz - 1, 3, 3);
                }
                for (int[] q : quadrants(3)) {
                    this.put(x0 + q[0], y0, z0 + q[1], this.s.trim());
                    this.put(x0 + q[0], y0 + 1, z0 + q[1], DungeonBuilder.candles(3));
                    this.put(x0 + q[0] + (q[0] < 7 ? -1 : 1), y0, z0 + q[1], this.theme == DungeonTheme.ICE ? Blocks.POTTED_WHITE_TULIP.defaultBlockState()
                            : this.theme == DungeonTheme.FORGE ? Blocks.POTTED_CRIMSON_FUNGUS.defaultBlockState()
                            : this.theme == DungeonTheme.SUNKEN ? Blocks.POTTED_DEAD_BUSH.defaultBlockState() : Blocks.POTTED_WITHER_ROSE.defaultBlockState());
                }
            }
            case 2 -> {
                // der Statuenschrein: an der stillen Wand eine Statue, davor Opfergaben – Kerzen, Urnen, ein Läufer
                Direction wall = this.quietWall(room);
                Direction facing = wall == null ? Direction.NORTH : wall;
                int[] p = onWall(room, facing, 7, wall == null ? 5 : 2);
                this.statue(p[0], y0, p[1], facing.getOpposite());
                for (int w : new int[] {-2, 2}) {
                    int x = p[0] + (facing.getAxis() == Direction.Axis.Z ? w : 0);
                    int z = p[1] + (facing.getAxis() == Direction.Axis.X ? w : 0);
                    this.put(x, y0, z, Blocks.DECORATED_POT.defaultBlockState());
                    this.put(x, y0 + 1, z, DungeonBuilder.candles(2));
                }
                for (int k = 3; k <= 6; k++) {
                    int x = p[0] - facing.getStepX() * k;
                    int z = p[1] - facing.getStepZ() * k;
                    this.put(x, y0, z, this.carpet());
                }
            }
            case 3 -> {
                // der Kerzenschrein: eine Stufenpyramide voller Kerzen, darauf eine Glocke
                if (!room.form.center) {
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            int ring = Math.max(Math.abs(dx), Math.abs(dz));
                            if (ring == 2 && Math.abs(dx) + Math.abs(dz) <= 3) {
                                this.put(cx + dx, y0, cz + dz, this.slab(SlabType.BOTTOM));
                            } else if (ring == 1) {
                                this.put(cx + dx, y0, cz + dz, this.s.trim());
                                this.set(cx + dx, y0 + 1, cz + dz, DungeonBuilder.candles(1 + Math.floorMod(dx * 3 + dz, 4)));
                            }
                        }
                    }
                    this.put(cx, y0, cz, this.s.trim());
                    this.set(cx, y0 + 1, cz, this.s.trim());
                    this.set(cx, y0 + 2, cz, Blocks.BELL.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.FLOOR));
                } else {
                    for (int[] q : quadrants(3)) {
                        this.put(x0 + q[0], y0, z0 + q[1], DungeonBuilder.candles(4));
                    }
                }
            }
            default -> {
                // ein Altar mit Kerzen, davor ein Becken mit Wasser
                this.set(cx, y0, cz + 2, this.s.trim());
                this.set(cx - 1, y0, cz + 2, this.stairs(Direction.EAST, Half.BOTTOM));
                this.set(cx + 1, y0, cz + 2, this.stairs(Direction.WEST, Half.BOTTOM));
                this.set(cx, y0 + 1, cz + 2, DungeonBuilder.candles(4));
                this.set(cx, y0, cz - 1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
                if (!room.form.center) {
                    this.floorRose(cx, y0, cz);
                }
            }
        }
    }

    private void secret(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int cx = room.i0 * CELL + CELL / 2;
        int cz = room.j0 * CELL + CELL / 2;
        this.chestAt(cx, y0, cz, this.facingDoor(room), ModLootTables.DUNGEON_SECRET);
        if (Math.floorMod(room.furnish, DungeonForms.furnishings(Kind.SECRET)) == 1) {
            // das Versteck eines Schmugglers: gestapelte Fässer, ein Lesepult, eine Laterne
            for (int[] q : quadrants(3)) {
                this.put(room.i0 * CELL + q[0], y0, room.j0 * CELL + q[1], barrel());
                this.put(room.i0 * CELL + q[0], y0 + 1, room.j0 * CELL + q[1], barrel());
            }
            this.put(cx + 2, y0, cz, facing(Blocks.LECTERN, Direction.WEST).setValue(LecternBlock.HAS_BOOK, false));
            this.put(cx - 2, y0, cz, Blocks.LANTERN.defaultBlockState());
        } else {
            this.set(cx - 2, y0, cz, DungeonBuilder.candles(2));
            this.set(cx + 2, y0, cz, DungeonBuilder.candles(3));
        }
        this.webs(room, y0 + DungeonBuilder.height(room) - 1);
    }

    // =====================================================================================
    // Hallen
    // =====================================================================================

    private void hall(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int h = DungeonBuilder.height(room);
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        boolean alongX = room.width() >= room.length();
        int length = alongX ? x1 - x0 : z1 - z0;
        int width = alongX ? z1 - z0 : x1 - x0;
        int mid = width / 2;
        if (room.form == DungeonForms.Form.COURT || room.form == DungeonForms.Form.ATRIUM || room.form == DungeonForms.Form.KEEP
                || room.form == DungeonForms.Form.CAVERN) {
            this.specialHall(room, y0, h, x0, x1, z0, z1);
            return;
        }
        // Kronleuchter über der Mittellinie
        for (int k = 5; k < length - 3; k += 6) {
            int lx = alongX ? x0 + k : x0 + mid;
            int lz = alongX ? z0 + mid : z0 + k;
            this.b.hang(lx, y0 + h - 3, lz, ModBlocks.CHANDELIER.get().defaultBlockState());
        }
        switch (Math.floorMod(room.furnish, DungeonForms.furnishings(Kind.HALL))) {
            case 1 -> {
                // der Festsaal: eine lange Tafel in der Mitte, Stühle, Kerzen
                for (int k = 6; k <= length - 6; k++) {
                    int x = alongX ? x0 + k : x0 + mid;
                    int z = alongX ? z0 + mid : z0 + k;
                    this.put(x, y0, z, ModBlocks.OAK_TABLE.get().defaultBlockState());
                    if (k % 3 == 0) {
                        this.set(x, y0 + 1, z, DungeonBuilder.candles(1 + this.random.nextInt(3)));
                    }
                    if (k % 2 == 0) {
                        Direction a = alongX ? Direction.NORTH : Direction.WEST;
                        this.put(x - a.getStepX(), y0, z - a.getStepZ(), facing(ModBlocks.OAK_CHAIR.get(), a));
                        this.put(x + a.getStepX(), y0, z + a.getStepZ(), facing(ModBlocks.OAK_CHAIR.get(), a.getOpposite()));
                    }
                }
            }
            case 2 -> {
                // die Statuenhalle: Statuen an beiden langen Wänden, ein Läufer in der Farbe der Art
                for (int k = 3; k < length - 2; k += 4) {
                    if (Math.floorMod(k, CELL) >= 5 && Math.floorMod(k, CELL) <= 9) {
                        continue;
                    }
                    for (int side : new int[] {2, width - 2}) {
                        int x = alongX ? x0 + k : x0 + side;
                        int z = alongX ? z0 + side : z0 + k;
                        Direction facing = alongX ? (side < mid ? Direction.SOUTH : Direction.NORTH) : (side < mid ? Direction.EAST : Direction.WEST);
                        if (this.b.get(x, y0, z).isAir()) {
                            this.statue(x, y0, z, facing);
                        }
                    }
                }
                this.runner(alongX, x0, z0, y0, length, mid);
            }
            case 3 -> this.throneHall(room, alongX, x0, z0, y0, length, mid);
            case 4 -> {
                // die Brunnenhalle: ein Brunnen in der Mitte, Bänke ringsum
                int cx = alongX ? x0 + length / 2 : x0 + mid;
                int cz = alongX ? z0 + mid : z0 + length / 2;
                this.fountain(cx, y0, cz);
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    for (int w = -1; w <= 1; w++) {
                        int x = cx + dir.getStepX() * 4 + (dir.getAxis() == Direction.Axis.Z ? w : 0);
                        int z = cz + dir.getStepZ() * 4 + (dir.getAxis() == Direction.Axis.X ? w : 0);
                        if (w != 0) {
                            this.put(x, y0, z, this.stairs(dir, Half.BOTTOM));
                        }
                    }
                }
            }
            case 5 -> {
                // die Trophäenhalle: Köpfe besiegter Ungeheuer auf Pfählen an beiden langen Wänden, ein Läufer
                Block[] heads = {Blocks.SKELETON_SKULL, Blocks.ZOMBIE_HEAD, Blocks.CREEPER_HEAD, Blocks.WITHER_SKELETON_SKULL, Blocks.PIGLIN_HEAD};
                int n = 0;
                for (int k = 3; k < length - 2; k += 3) {
                    if (Math.floorMod(k, CELL) >= 5 && Math.floorMod(k, CELL) <= 9) {
                        continue;
                    }
                    for (int side : new int[] {2, width - 2}) {
                        int x = alongX ? x0 + k : x0 + side;
                        int z = alongX ? z0 + side : z0 + k;
                        if (this.b.get(x, y0, z).isAir()) {
                            this.set(x, y0, z, this.s.trim());
                            this.set(x, y0 + 1, z, this.s.railing().defaultBlockState());
                            Direction facing = alongX ? (side < mid ? Direction.SOUTH : Direction.NORTH) : (side < mid ? Direction.EAST : Direction.WEST);
                            this.set(x, y0 + 2, z, skull(heads[n++ % heads.length], facing.get2DDataValue() * 4));
                        }
                    }
                }
                this.runner(alongX, x0, z0, y0, length, mid);
            }
            default -> this.runner(alongX, x0, z0, y0, length, mid);
        }
        if (this.random.nextBoolean()) {
            int cx = alongX ? x0 + 3 : x0 + 2;
            int cz = alongX ? z0 + 2 : z0 + 3;
            if (this.b.get(cx, y0, cz).isAir()) {
                this.chestAt(cx, y0, cz, alongX ? Direction.SOUTH : Direction.EAST, ModLootTables.DUNGEON_ROOM);
            }
        }
    }

    /** Ein Läufer (drei breit) in der Farbe der Art die Mittellinie entlang. */
    private void runner(boolean alongX, int x0, int z0, int y0, int length, int mid) {
        for (int k = 2; k <= length - 2; k++) {
            for (int w = -1; w <= 1; w++) {
                int x = alongX ? x0 + k : x0 + mid + w;
                int z = alongX ? z0 + mid + w : z0 + k;
                this.put(x, y0, z, this.carpet());
            }
        }
    }

    /** Ein Brunnen: ein Becken (drei mal drei) mit einem Pfeiler und einer Schale; im Eis gefroren, in der Schmiede aus Glut. */
    private void fountain(int cx, int y0, int cz) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean rim = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                if (rim) {
                    this.set(cx + dx, y0, cz + dz, this.slab(SlabType.BOTTOM));
                } else {
                    this.set(cx + dx, y0 - 1, cz + dz, this.theme == DungeonTheme.FORGE ? Blocks.MAGMA_BLOCK.defaultBlockState()
                            : this.theme == DungeonTheme.ICE ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.WATER.defaultBlockState());
                    this.set(cx + dx, y0, cz + dz, Blocks.AIR.defaultBlockState());
                }
            }
        }
        this.column(cx, cz, y0 - 1, 3, this.s.pillar());
        this.set(cx, y0 + 2, cz, this.theme == DungeonTheme.ICE ? Blocks.BLUE_ICE.defaultBlockState()
                : this.theme == DungeonTheme.FORGE ? Blocks.LAVA_CAULDRON.defaultBlockState()
                : Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
    }

    /** Der Thronsaal: am Ende ohne Tür ein Thron auf einem Podest, Feuerbecken daneben, ein Läufer zum Thron. */
    private void throneHall(Room room, boolean alongX, int x0, int z0, int y0, int length, int mid) {
        // an welchem Ende keine Tür in der Mittellinie liegt
        boolean farFree = !this.endDoor(room, alongX, true);
        boolean nearFree = !this.endDoor(room, alongX, false);
        if (!farFree && !nearFree) {
            this.runner(alongX, x0, z0, y0, length, mid);
            return;
        }
        int end = farFree ? length - 2 : 2;
        int toward = farFree ? -1 : 1;
        Direction face = alongX ? (farFree ? Direction.WEST : Direction.EAST) : (farFree ? Direction.NORTH : Direction.SOUTH);
        for (int k = 0; k <= 1; k++) {
            for (int w = -1; w <= 1; w++) {
                int along = end + toward * k;
                int x = alongX ? x0 + along : x0 + mid + w;
                int z = alongX ? z0 + mid + w : z0 + along;
                this.set(x, y0, z, this.s.trim());
            }
        }
        int tx = alongX ? x0 + end : x0 + mid;
        int tz = alongX ? z0 + mid : z0 + end;
        this.set(tx, y0 + 1, tz, VillageBuilder.stairs(this.s.stairs(), face.getOpposite(), Half.BOTTOM));
        for (int w : new int[] {-2, 2}) {
            int x = alongX ? tx : tx + w;
            int z = alongX ? tz + w : tz;
            this.set(x, y0, z, this.s.trim());
            this.set(x, y0 + 1, z, this.brazier());
        }
        for (int k = 3; k <= length - 4; k++) {
            int along = farFree ? k : length - k;
            int x = alongX ? x0 + along : x0 + mid;
            int z = alongX ? z0 + mid : z0 + along;
            this.put(x, y0, z, this.carpet());
        }
    }

    /** Liegt in der Stirnwand der Halle (am Ende {@code far} der Länge) eine Tür in der Mittellinie? */
    private boolean endDoor(Room room, boolean alongX, boolean far) {
        Direction dir = alongX ? (far ? Direction.EAST : Direction.WEST) : (far ? Direction.SOUTH : Direction.NORTH);
        int i = alongX ? (far ? room.i1 : room.i0) : room.i0;
        int j = alongX ? room.j0 : (far ? room.j1 : room.j0);
        for (int a = 0; a < (alongX ? room.length() : room.width()); a++) {
            int ci = alongX ? i : i + a;
            int cj = alongX ? j + a : j;
            if (this.door(room, ci, cj, dir)) {
                return true;
            }
        }
        return false;
    }

    /** Hof, Atrium, Bergfried, Grotte: was dort noch fehlt (Licht, ein Tisch, eine Truhe). */
    private void specialHall(Room room, int y0, int h, int x0, int x1, int z0, int z1) {
        int cx = (x0 + x1) / 2;
        int cz = (z0 + z1) / 2;
        switch (room.form) {
            case ATRIUM -> {
                // ein Kronleuchter an langer Kette über der Mitte, unten ein Muster im Boden
                this.b.hang(cx, y0 + 4, cz, ModBlocks.CHANDELIER.get().defaultBlockState());
                this.column(cx, cz, y0 + 5, h - 5, DungeonBuilder.chain());
                this.floorRose(cx, y0, cz);
                for (int[] p : new int[][] {{-5, -5}, {5, -5}, {-5, 5}, {5, 5}}) {
                    this.b.hang(cx + p[0], y0 + h - 2, cz + p[1], this.s.light(room.floor));
                }
            }
            case KEEP -> {
                // der Kriegsrat: ein Kartentisch mit Pulten, Banner, Feuerbecken
                this.put(cx, y0, cz, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
                this.put(cx + 1, y0, cz, facing(Blocks.LECTERN, Direction.WEST).setValue(LecternBlock.HAS_BOOK, false));
                this.put(cx - 1, y0, cz, facing(ModBlocks.OAK_CHAIR.get(), Direction.EAST));
                for (int[] p : new int[][] {{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
                    this.put(cx + p[0], y0, cz + p[1], this.brazier());
                    this.b.hang(cx + p[0], y0 + h - 2, cz + p[1], ModBlocks.CHANDELIER.get().defaultBlockState());
                }
            }
            case CAVERN -> {
                for (int i = room.i0; i <= room.i1; i++) {
                    for (int j = room.j0; j <= room.j1; j++) {
                        this.d.lantern(i * CELL + 7, y0 + h - 2, j * CELL + 7, room.floor);
                    }
                }
            }
            default -> {
                for (int[] p : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
                    this.b.hang(cx + p[0], y0 + h - 2, cz + p[1], this.s.light(room.floor));
                }
            }
        }
        int[] corner = {x0 + 2, z0 + 2};
        if (this.b.get(corner[0], y0, corner[1]).isAir()) {
            this.chestAt(corner[0], y0, corner[1], Direction.SOUTH, ModLootTables.DUNGEON_ROOM);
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
        int h = DungeonBuilder.height(room);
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
        int h = DungeonBuilder.height(room);
        int x0 = DungeonBuilder.x0(room);
        int x1 = DungeonBuilder.x1(room);
        int z0 = DungeonBuilder.z0(room);
        int z1 = DungeonBuilder.z1(room);
        boolean alongX = room.width() > room.length();
        int length = alongX ? x1 - x0 : z1 - z0;
        // (die Säulen baut die Form der Halle) – Kronleuchter über der Mitte
        for (int k = 6; k < length - 2; k += 5) {
            int lx = alongX ? x0 + k : x0 + CELL / 2;
            int lz = alongX ? z0 + CELL / 2 : z0 + k;
            this.b.hang(lx, y0 + h - 3, lz, ModBlocks.CHANDELIER.get().defaultBlockState());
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
            this.strengthen(guardian, GUARDIAN_HEALTH + GUARDIAN_HEALTH_PER_FLOOR * room.floor, GUARDIAN_DAMAGE + GUARDIAN_DAMAGE_PER_FLOOR * room.floor);
            // seit 3.2.10: Wut der Wächter – doppelt so viel Leben
            if (this.d.has(DungeonBane.GUARDIANS_WRATH)) {
                var health = guardian.getAttribute(Attributes.MAX_HEALTH);
                if (health != null) {
                    health.addPermanentModifier(new AttributeModifier(DungeonBane.MODIFIER.withSuffix("_wrath"), 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                    guardian.setHealth(guardian.getMaxHealth());
                }
            }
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
        int h = DungeonBuilder.height(room);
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
                case TOMB -> {
                    // ein aufrechter Sarkophag aus Gold und Blau, davor eine Feuerschale
                    this.column(x, z, y0, 3, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
                    this.set(x, y0 + 1, z, Blocks.DYED_TERRACOTTA.pick(DyeColor.BLUE));
                    this.set(x, y0 + 3, z, Blocks.CHISELED_SANDSTONE);
                    this.set(x + (c[0] > 14 ? -2 : 2), y0, z + (c[1] > 14 ? -2 : 2), this.brazier());
                }
                case NEST -> {
                    // ein Pfeiler aus Seide, daneben ein liegender Kokon und ein leeres Gelege, Netze darüber
                    this.column(x, z, y0, 3, this.silk());
                    this.set(x, y0 + 3, z, Blocks.COBWEB);
                    int sx = c[0] > 14 ? -1 : 1;
                    int sz = c[1] > 14 ? -1 : 1;
                    this.set(x + sx, y0, z, this.cocoon(false, Direction.Axis.Z));
                    this.set(x, y0, z + sz, this.hatchedEggs());
                    this.set(x + sx, y0 + 1, z + sz, Blocks.COBWEB);
                    this.set(x + 2 * sx, y0, z + 2 * sz, this.brazier());
                }
                case FUNGAL -> {
                    // ein Riesenpilz: Stiel drei hoch, ein roter Hut darüber; am Fuß Leuchtpilze und ein Bovist, eine Feuerschale
                    int sx = c[0] > 14 ? -1 : 1;
                    int sz = c[1] > 14 ? -1 : 1;
                    this.column(x, z, y0, 3, Blocks.MUSHROOM_STEM.defaultBlockState());
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            this.set(x + dx, y0 + 3, z + dz, Blocks.RED_MUSHROOM_BLOCK.defaultBlockState());
                        }
                    }
                    this.set(x, y0 + 4, z, Blocks.RED_MUSHROOM_BLOCK.defaultBlockState());
                    this.set(x + sx, y0, z, ModBlocks.GLOWCAP.get().defaultBlockState());
                    this.set(x, y0, z + sz, FungalGear.PUFFBALL.get().defaultBlockState());
                    this.set(x + 2 * sx, y0, z + 2 * sz, this.brazier());
                }
                case CLOCKWORK -> {
                    // eine Standuhr, daneben ein Stapel Zahnräder mit einer Kupferlaterne darauf, eine Feuerschale
                    int sx = c[0] > 14 ? -1 : 1;
                    int sz = c[1] > 14 ? -1 : 1;
                    this.grandfatherClock(x, y0, z);
                    this.column(x + sx, z, y0, 2, ClockTower.CLOCKWORK.get().defaultBlockState());
                    this.set(x + sx, y0 + 2, z, Blocks.COPPER_LANTERN.waxed().unaffected().defaultBlockState());
                    this.set(x, y0, z + sz, ClockTower.CLOCK_BRONZE.slab().get().defaultBlockState());
                    this.set(x + 2 * sx, y0, z + 2 * sz, this.brazier());
                }
            }
        }
        Mob boss = this.create(this.bossType(), x0 + size / 2, y0, z0 + size / 2, 0.0f);
        if (boss != null) {
            boss.addTag(BOSS_TAG);
            boss.addTag(FLOOR_TAG + room.floor);
            this.strengthen(boss, BOSS_HEALTH, BOSS_DAMAGE);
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
    private EntityType<? extends Mob> mobType(RandomSource random) {
        return monster(this.theme, random);
    }

    /**
     * Ein gewöhnlicher Gegner dieser Dungeonart (auch für Manuels Zufallsbegegnung, seit 3.2.8). Seit 3.2.11 lauern dort auch die eigenen
     * Gegner der Dungeons – je Art vier, die schweren (Golems, Grabwächter, Frostpanzer) seltener.
     */
    public static EntityType<? extends Mob> monster(DungeonTheme theme, RandomSource random) {
        int r = random.nextInt(100);
        return switch (theme) {
            case CRYPT -> r < 25 ? ModEntities.ZOMBIE.get() : r < 40 ? ModEntities.SKELETON.get() : r < 52 ? ModEntities.GRAVE_WARDEN.get()
                    : r < 72 ? ModEntities.CRYPT_CRAWLER.get() : r < 86 ? ModEntities.BONE_CALLER.get() : ModEntities.WAILING_SPIRIT.get();
            case FORGE -> r < 22 ? net.minecraft.world.entity.EntityTypes.WITHER_SKELETON : r < 32 ? net.minecraft.world.entity.EntityTypes.BLAZE
                    : r < 40 ? net.minecraft.world.entity.EntityTypes.MAGMA_CUBE : r < 48 ? ModEntities.SLAG_GOLEM.get()
                    : r < 70 ? ModEntities.SPARK_IMP.get() : r < 82 ? ModEntities.HAMMER_THRALL.get() : ModEntities.SOOT_WING.get();
            case ICE -> r < 25 ? ModEntities.STRAY.get() : r < 30 ? ModEntities.CAVE_TROLL.get() : r < 47 ? ModEntities.FROST_SPIRIT.get()
                    : r < 69 ? ModEntities.ICE_SPIDER.get() : r < 84 ? ModEntities.RIME_WOLF.get() : ModEntities.FROST_TORTOISE.get();
            // seit 3.3.3: Mumien, vertrocknete Gerippe mit Bögen, Skarabäen (im Schwarm), Sandgeister – und selten ein Grabwächter
            case TOMB -> r < 28 ? ModEntities.HUSK.get() : r < 42 ? ModEntities.PARCHED.get() : r < 72 ? ModEntities.SCARAB.get()
                    : r < 90 ? ModEntities.SAND_WRAITH.get() : ModEntities.GRAVE_WARDEN.get();
            // seit 3.3.4: Spinnen und Höhlenspinnen, Spinnlinge (im Schwarm), Netzweberinnen – und selten ein Zombie, der sich losgerissen hat
            case NEST -> r < 22 ? ModEntities.SPIDER.get() : r < 38 ? ModEntities.CAVE_SPIDER.get() : r < 66 ? ModEntities.SPIDERLING.get()
                    : r < 90 ? ModEntities.WEB_WEAVER.get() : ModEntities.ZOMBIE.get();
            // seit 3.3.5: Sporenbläser, Schirmlinge, bemooste Gerippe und Schleime – und selten ein Wiedergänger voller Pilze
            case FUNGAL -> r < 32 ? ModEntities.SPORE_PUFFER.get() : r < 58 ? ModEntities.SHROOM_WALKER.get() : r < 74 ? ModEntities.BOGGED.get()
                    : r < 88 ? ModEntities.SLIME.get() : ModEntities.ZOMBIE.get();
            // seit 3.3.6: Aufziehsoldaten, Zahnradroller, Gerippe der alten Arbeiter, Funkenwichte im Getriebe – und selten ein Zombie
            case CLOCKWORK -> r < 34 ? ModEntities.CLOCKWORK_SOLDIER.get() : r < 60 ? ModEntities.GEAR_ROLLER.get()
                    : r < 75 ? ModEntities.SKELETON.get() : r < 88 ? ModEntities.SPARK_IMP.get() : ModEntities.ZOMBIE.get();
            case SUNKEN -> r < 22 ? ModEntities.DROWNED.get() : r < 35 ? ModEntities.BOGGED.get() : r < 57 ? ModEntities.SHELL_WARRIOR.get()
                    : r < 75 ? ModEntities.DEEP_EEL.get() : r < 83 ? ModEntities.CORAL_GOLEM.get() : ModEntities.SILT_KRAKEN.get();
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
            // seit 3.3.3: im Sandgrab wacht zweimal der Schakalwächter, dazwischen Minotaurus und Brutmutter
            case TOMB -> List.of(ModEntities.JACKAL_WARDEN.get(), ModEntities.MINOTAUR.get(), ModEntities.JACKAL_WARDEN.get(),
                    ModEntities.BROOD_MOTHER.get());
            // seit 3.3.4: im Spinnennest wacht zweimal der Spinnenritter, dazwischen die Brutmutter und der Minotaurus
            case NEST -> List.of(ModEntities.SPIDER_KNIGHT.get(), ModEntities.BROOD_MOTHER.get(), ModEntities.SPIDER_KNIGHT.get(),
                    ModEntities.MINOTAUR.get());
            // seit 3.3.5: in der Pilzhöhle wacht zweimal der Pilzkoloss, dazwischen der Trollvater und der Minotaurus
            case FUNGAL -> List.of(ModEntities.FUNGAL_COLOSSUS.get(), ModEntities.TROLL_FATHER.get(), ModEntities.FUNGAL_COLOSSUS.get(),
                    ModEntities.MINOTAUR.get());
            // seit 3.3.6: im Uhrwerk wacht zweimal der Messingwächter, dazwischen der Kettenfürst und der Minotaurus
            case CLOCKWORK -> List.of(ModEntities.BRASS_SENTINEL.get(), ModEntities.CHAIN_LORD.get(), ModEntities.BRASS_SENTINEL.get(),
                    ModEntities.MINOTAUR.get());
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
            case TOMB -> ModEntities.SAND_PHARAOH.get();
            case NEST -> ModEntities.SPIDER_QUEEN.get();
            case FUNGAL -> ModEntities.MYCELIUM_MOTHER.get();
            case CLOCKWORK -> ModEntities.CLOCKMAKER.get();
        };
    }

    /** Macht einen Wächter zäher und stärker (Anteile: 0,1 = zehn Prozent mehr). */
    private void strengthen(Mob mob, double health, double damage) {
        if (health > 0) {
            var attribute = mob.getAttribute(Attributes.MAX_HEALTH);
            if (attribute != null) {
                attribute.addPermanentModifier(new AttributeModifier(DEPTH_MODIFIER, health, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                mob.setHealth(mob.getMaxHealth());
            }
        }
        if (damage > 0) {
            var attribute = mob.getAttribute(Attributes.ATTACK_DAMAGE);
            if (attribute != null) {
                attribute.addPermanentModifier(new AttributeModifier(DEPTH_MODIFIER, damage, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    /**
     * Die Gegner eines Raums (seit 3.2.6 erst, wenn jemand in die Nähe kommt – siehe {@link DungeonWorlds}): in Kammern bis zu zwei, in
     * Wachräumen drei bis fünf, in Hallen vier bis sechs (in großen mehr), in Fallenräumen und Schatzkammern einer; auf Galerien,
     * Zwischengeschossen und Turmplattformen wartet dazu ein Schütze.
     */
    void populate(Room room, RandomSource random) {
        int count = switch (room.kind) {
            case CHAMBER -> random.nextInt(3);
            case GUARD -> 3 + random.nextInt(3);
            case HALL -> 4 + random.nextInt(3) + (room.cells() >= 4 ? 3 : 0);
            case TRAP -> {
                DungeonTraps.Layout layout = DungeonTraps.layout(this.d.plan, room, this.d.has(DungeonBane.TRAP_MASTER));
                yield layout != null && (layout.type() == DungeonTraps.Type.DART_GALLERY || layout.type() == DungeonTraps.Type.VENTS)
                        ? random.nextInt(2) : 0;
            }
            case TREASURE -> 1;
            case PASSAGE -> random.nextInt(5) == 0 ? 1 : 0;
            // (in der Dunkelkammer lauern mehr – man sieht sie nur nicht)
            case DARK -> 3 + random.nextInt(2);
            case LIBRARY -> random.nextInt(2);
            default -> 0;
        };
        this.mobs(room, count, random);
        if (room.form.upper && (room.kind == Kind.CHAMBER || room.kind == Kind.GUARD || room.kind == Kind.HALL)) {
            this.archer(room, random);
        }
        // seit 3.3.2: der Goblin-Händler hinter seinem Tresen
        if (room.kind == Kind.LANDING && goblinFloor(room.floor)) {
            this.goblin(room);
        }
        // seit 3.3.2: der Schattenpirscher – in jeder Dunkelkammer einer, tiefer unten selten auch in Kammern und Wachräumen
        if (room.kind == Kind.DARK || room.floor >= 2 && (room.kind == Kind.CHAMBER || room.kind == Kind.GUARD) && random.nextInt(10) == 0) {
            this.stalker(room, random);
        }
        // seit 3.2.10: Totenpriester – in zwei von drei Räumen mit Gegnern steht einer und heilt sie
        if (this.d.has(DungeonBane.DEATH_PRIEST) && count > 0 && room.id % 3 != 2
                && (room.kind == Kind.CHAMBER || room.kind == Kind.GUARD || room.kind == Kind.HALL)) {
            this.priest(room, random);
        }
    }

    /** Ein Totenpriester: ein Untoter in violetter Kapuze mit einer Seelenfackel statt einer Waffe, zäher als die anderen. */
    private void priest(Room room, RandomSource random) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = DungeonBuilder.x0(room);
        int z0 = DungeonBuilder.z0(room);
        int w = DungeonBuilder.x1(room) - x0;
        int l = DungeonBuilder.z1(room) - z0;
        for (int k = 0; k < 24; k++) {
            int x = x0 + 3 + random.nextInt(Math.max(1, w - 5));
            int z = z0 + 3 + random.nextInt(Math.max(1, l - 5));
            if (!this.b.get(x, y0, z).isAir() || !this.b.get(x, y0 + 1, z).isAir() || this.b.get(x, y0 - 1, z).isAir() || this.b.get(x, y0 - 1, z).liquid()) {
                continue;
            }
            EntityType<? extends Mob> type = switch (this.theme) {
                case CRYPT -> ModEntities.SKELETON.get();
                case FORGE -> ModEntities.WITHER_SKELETON.get();
                case ICE -> ModEntities.STRAY.get();
                case SUNKEN -> ModEntities.BOGGED.get();
                case TOMB -> ModEntities.PARCHED.get();
                case NEST -> ModEntities.SKELETON.get();
                case FUNGAL -> ModEntities.BOGGED.get();
                case CLOCKWORK -> ModEntities.SKELETON.get();
            };
            Mob priest = this.create(type, x, y0, z, random.nextFloat() * 360.0f);
            if (priest == null) {
                return;
            }
            net.minecraft.world.item.ItemStack hood = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET);
            hood.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(0x3A1F52));
            priest.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, hood);
            priest.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SOUL_TORCH));
            priest.setDropChance(net.minecraft.world.entity.EquipmentSlot.HEAD, 0.0f);
            priest.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0.0f);
            priest.setCustomName(net.minecraft.network.chat.Component.translatable("entity.kingdomsatwar.death_priest"));
            priest.addTag(DungeonCurses.PRIEST_TAG);
            var health = priest.getAttribute(Attributes.MAX_HEALTH);
            if (health != null) {
                health.addPermanentModifier(new AttributeModifier(DungeonBane.MODIFIER.withSuffix("_priest"), 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                priest.setHealth(priest.getMaxHealth());
            }
            this.b.spawn(priest);
            return;
        }
    }

    /** {@code count} Gegner im Raum (bei der Horde doppelt so viele), verteilt auf freie Stellen. */
    /** Hat der Fuß der Treppe auf dieser Ebene einen Goblin-Händler (seit 3.3.2)? Auf der zweiten und der vierten. */
    public static boolean goblinFloor(int floor) {
        return floor == 1 || floor == 3;
    }

    /** Wo der Goblin steht: in der Ecke gegenüber dem Wiederbelebungsschrein (drei Schritte von beiden Mauern) – Raumkoordinaten. */
    private int[] goblinSpot(Room room) {
        Direction wall = this.quietWall(room);
        if (wall == null) {
            return new int[] {room.i0 * CELL + CELL - 3, room.j0 * CELL + CELL - 3};
        }
        return onWall(room, wall.getOpposite(), 3, 3);
    }

    /** Der Stand des Goblins: ein Tresen aus Fässern zum Raum hin, darauf eine Laterne, hinter ihm Vorräte, unter ihm ein Teppich. */
    private void goblinStall(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int[] g = this.goblinSpot(room);
        int cx = room.i0 * CELL + CELL / 2;
        int cz = room.j0 * CELL + CELL / 2;
        int dx = Integer.signum(cx - g[0]);
        int dz = Integer.signum(cz - g[1]);
        BlockState barrel = barrel();
        this.set(g[0] + dx, y0, g[1], barrel);
        this.set(g[0], y0, g[1] + dz, barrel);
        this.set(g[0] + dx, y0, g[1] + dz, barrel);
        this.set(g[0] + dx, y0 + 1, g[1] + dz, Blocks.LANTERN.defaultBlockState());
        this.set(g[0] - dx, y0, g[1] - dz, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.NORTH));
        this.set(g[0] - dx, y0, g[1], barrel);
        this.set(g[0] - dx, y0 + 1, g[1], Blocks.DECORATED_POT.defaultBlockState());
        this.set(g[0], y0, g[1], Blocks.CARPET.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState());
    }

    /** Der Goblin selbst – hinter dem Tresen, den Blick in den Raum; er gehört nicht zu den Gegnern. */
    private void goblin(Room room) {
        int y0 = DungeonBuilder.y0(room);
        int[] g = this.goblinSpot(room);
        int cx = room.i0 * CELL + CELL / 2;
        int cz = room.j0 * CELL + CELL / 2;
        io.github.sirschrolli.kingdomsatwar.entity.dungeon.GoblinTrader goblin = ModEntities.GOBLIN_TRADER.get().create(this.d.level,
                EntitySpawnReason.STRUCTURE);
        if (goblin == null) {
            return;
        }
        BlockPos pos = this.b.world(g[0], y0, g[1]);
        float yaw = (float) (-Math.atan2(cx - g[0], cz - g[1]) * 180.0 / Math.PI);
        goblin.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0f);
        goblin.setYHeadRot(yaw);
        goblin.setYBodyRot(yaw);
        goblin.setup(room.floor, this.d.seed ^ room.id * 0x9E3779B97F4A7C15L);
        this.b.spawn(goblin);
    }

    /**
     * Ein Schattenpirscher (seit 3.3.2): fast unsichtbar, solange man ihn nicht ansieht, schneller als ein rennender Spieler – und er meidet
     * helles Licht, darum fühlt er sich in der Dunkelkammer am wohlsten. Er steht an einer freien Stelle nahe einer Ecke.
     */
    private void stalker(Room room, RandomSource random) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = DungeonBuilder.x0(room);
        int z0 = DungeonBuilder.z0(room);
        int w = DungeonBuilder.x1(room) - x0;
        int l = DungeonBuilder.z1(room) - z0;
        for (int k = 0; k < 16; k++) {
            int x = x0 + 2 + random.nextInt(Math.max(1, w - 3));
            int z = z0 + 2 + random.nextInt(Math.max(1, l - 3));
            if (this.b.get(x, y0, z).isAir() && this.b.get(x, y0 + 1, z).isAir() && this.b.get(x, y0 + 2, z).isAir()
                    && !this.b.get(x, y0 - 1, z).isAir() && !this.b.get(x, y0 - 1, z).liquid()) {
                Mob mob = this.create(ModEntities.SHADE_STALKER.get(), x, y0, z, random.nextFloat() * 360.0f);
                if (mob != null) {
                    this.b.spawn(mob);
                }
                return;
            }
        }
    }

    private void mobs(Room room, int count, RandomSource random) {
        // (die Trugbilder kommen zu den echten Gegnern hinzu: jeder zweite ist falsch)
        if (this.d.has(DungeonBane.HORDE)) {
            count *= 2;
        }
        if (this.d.has(DungeonBane.PHANTOMS)) {
            count *= 2;
        }
        int y0 = DungeonBuilder.y0(room);
        int x0 = DungeonBuilder.x0(room);
        int z0 = DungeonBuilder.z0(room);
        int w = DungeonBuilder.x1(room) - x0;
        int l = DungeonBuilder.z1(room) - z0;
        List<int[]> spots = new ArrayList<>();
        for (int k = 0; k < count * 8 && spots.size() < count; k++) {
            int x = x0 + 3 + random.nextInt(Math.max(1, w - 5));
            int z = z0 + 3 + random.nextInt(Math.max(1, l - 5));
            if (this.b.get(x, y0, z).isAir() && this.b.get(x, y0 + 1, z).isAir() && !this.b.get(x, y0 - 1, z).isAir()
                    && !this.b.get(x, y0 - 1, z).liquid()) {
                spots.add(new int[] {x, z});
            }
        }
        // seit 3.2.11: in manchem Raum wird einer zum Champion (höchstens einer, nie ein Trugbild)
        int champion = !spots.isEmpty() && DungeonChampions.roll(random, room.floor) ? random.nextInt(spots.size()) : -1;
        int k = 0;
        int index = 0;
        for (int[] spot : spots) {
            EntityType<? extends Mob> type = this.mobType(random);
            Mob mob = this.create(type, spot[0], y0, spot[1], random.nextFloat() * 360.0f);
            if (mob != null) {
                boolean phantom = this.d.has(DungeonBane.PHANTOMS) && k++ % 2 == 1;
                if (phantom) {
                    mob.addTag(DungeonHaunts.PHANTOM_TAG);
                } else if (index == champion) {
                    DungeonChampions.crown(mob, this.theme, room.floor);
                }
                this.b.spawn(mob);
                // Raureifwölfe jagen im Rudel: zwei, drei zusammen
                if (!phantom && type == ModEntities.RIME_WOLF.get()) {
                    this.pack(type, spot, y0, 1 + random.nextInt(2), random);
                }
                // seit 3.3.3: Skarabäen kommen zu dritt
                if (!phantom && type == ModEntities.SCARAB.get()) {
                    this.pack(type, spot, y0, io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.Scarab.SWARM - 1, random);
                }
                // seit 3.3.4: Spinnlinge auch
                if (!phantom && type == ModEntities.SPIDERLING.get()) {
                    this.pack(type, spot, y0, io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.Spiderling.SWARM - 1, random);
                }
            }
            index++;
        }
    }

    /** {@code count} weitere Wesen derselben Art dicht neben {@code spot} (ein Rudel), wo Platz ist. */
    private void pack(EntityType<? extends Mob> type, int[] spot, int y0, int count, RandomSource random) {
        for (int n = 0, tries = 0; n < count && tries < 12; tries++) {
            int x = spot[0] + random.nextInt(5) - 2;
            int z = spot[1] + random.nextInt(5) - 2;
            if ((x != spot[0] || z != spot[1]) && this.b.get(x, y0, z).isAir() && this.b.get(x, y0 + 1, z).isAir()
                    && !this.b.get(x, y0 - 1, z).isAir() && !this.b.get(x, y0 - 1, z).liquid()) {
                Mob mob = this.create(type, x, y0, z, random.nextFloat() * 360.0f);
                if (mob != null) {
                    this.b.spawn(mob);
                    n++;
                }
            }
        }
    }

    /** Ein Schütze oben (Galerie, Zwischengeschoss, Plattform): auf einem freien Platz mit Boden, möglichst weit oben. */
    private void archer(Room room, RandomSource random) {
        int y0 = DungeonBuilder.y0(room);
        int x0 = DungeonBuilder.x0(room);
        int z0 = DungeonBuilder.z0(room);
        int x1 = DungeonBuilder.x1(room);
        int z1 = DungeonBuilder.z1(room);
        for (int y = y0 + room.height - 3; y >= y0 + 5; y--) {
            for (int k = 0; k < 24; k++) {
                int x = x0 + 1 + random.nextInt(Math.max(1, x1 - x0 - 1));
                int z = z0 + 1 + random.nextInt(Math.max(1, z1 - z0 - 1));
                if (this.b.get(x, y, z).isAir() && this.b.get(x, y + 1, z).isAir() && this.b.get(x, y - 1, z).isFaceSturdy(this.d.level,
                        this.b.world(x, y - 1, z), Direction.UP)) {
                    EntityType<? extends Mob> type = switch (this.theme) {
                        case CRYPT -> ModEntities.SKELETON.get();
                        case FORGE -> net.minecraft.world.entity.EntityTypes.BLAZE;
                        case ICE -> ModEntities.STRAY.get();
                        case SUNKEN -> ModEntities.BOGGED.get();
                        case TOMB -> ModEntities.PARCHED.get();
                        // (im Nest lauert oben eine Netzweberin)
                        case NEST -> ModEntities.WEB_WEAVER.get();
                        // (in der Pilzhöhle ein bemoostes Gerippe mit Giftpfeilen)
                        case FUNGAL -> ModEntities.BOGGED.get();
                        // (im Uhrwerk ein Gerippe mit Bogen auf der Galerie)
                        case CLOCKWORK -> ModEntities.SKELETON.get();
                    };
                    Mob mob = this.create(type, x, y, z, random.nextFloat() * 360.0f);
                    if (mob != null) {
                        this.b.spawn(mob);
                    }
                    return;
                }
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
        if (this.d.has(DungeonBane.TOUGH_BROOD)) {
            var health = mob.getAttribute(Attributes.MAX_HEALTH);
            if (health != null) {
                health.addPermanentModifier(new AttributeModifier(DungeonBane.MODIFIER, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                mob.setHealth(mob.getMaxHealth());
            }
        }
        if (this.d.has(DungeonBane.FRENZY)) {
            var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) {
                speed.addPermanentModifier(new AttributeModifier(DungeonBane.MODIFIER, 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
            var damage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
            if (damage != null) {
                damage.addPermanentModifier(new AttributeModifier(DungeonBane.MODIFIER, 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
        // Manuels Stufe 2 und 3 (seit 3.2.8): halb so viel Leben mehr
        DungeonMastery.toughen(mob, this.d.mastery);
        // seit 3.2.10: Gepanzerte Feinde – wer Rüstung tragen kann, trägt Eisen (es fällt nicht ab); die anderen sind hart wie Eisen
        if (this.d.has(DungeonBane.ARMORED_FOES)) {
            armor(mob);
        }
        return mob;
    }

    /** Gepanzerte Feinde: Eisen auf jedem freien Platz (Untote in Menschengestalt), sonst zehn Punkte Rüstung. */
    static void armor(Mob mob) {
        if (mob instanceof net.minecraft.world.entity.monster.skeleton.AbstractSkeleton || mob instanceof net.minecraft.world.entity.monster.zombie.Zombie) {
            net.minecraft.world.entity.EquipmentSlot[] slots = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                    net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
            net.minecraft.world.item.Item[] items = {net.minecraft.world.item.Items.IRON_HELMET, net.minecraft.world.item.Items.IRON_CHESTPLATE,
                    net.minecraft.world.item.Items.IRON_LEGGINGS, net.minecraft.world.item.Items.IRON_BOOTS};
            for (int k = 0; k < slots.length; k++) {
                if (mob.getItemBySlot(slots[k]).isEmpty()) {
                    mob.setItemSlot(slots[k], new net.minecraft.world.item.ItemStack(items[k]));
                    mob.setDropChance(slots[k], 0.0f);
                }
            }
            return;
        }
        var armor = mob.getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.addPermanentModifier(new AttributeModifier(DungeonBane.MODIFIER.withSuffix("_armored"), 10.0, AttributeModifier.Operation.ADD_VALUE));
        }
    }
}
