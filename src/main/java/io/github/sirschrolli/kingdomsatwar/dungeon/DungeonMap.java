package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Link;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jspecify.annotations.Nullable;

/**
 * Der Segen „Kartograph“ (seit 3.2.5): Beim Betreten bekommt man eine Karte des Dungeons – die ganze Ebene, auf der man steht, Raum
 * für Raum (sie zeichnet sich neu, wenn man hinabsteigt): Gänge und Kammern hell, die Ankunft und die Treppen farbig, Fallenräume
 * orange, Schatzkammern golden, die Halle des Wächters rot mit einem Kreuz darauf. Verborgene Kammern zeigt auch sie nicht. Die Karte
 * gehört zum Dungeon: Beim Hinausgehen bleibt sie zurück.
 */
public final class DungeonMap {
    /** Woran man die Karte erkennt (und zu welchem Dungeon sie gehört). */
    static final String MAP_TAG = "kaw_dungeon_map";
    private static final String GOAL = "kaw_goal";
    private static final int CELL = DungeonRealm.CELL;
    /** Welche Ebene auf der Karte jedes Spielers gerade gezeichnet ist. */
    private static final Map<UUID, Integer> PAINTED = new HashMap<>();
    /** Wer seine Karte bei diesem Besuch schon bekam (wirft er sie weg, kommt keine neue). */
    private static final Set<UUID> GIVEN = new HashSet<>();

    private DungeonMap() {}

    /** Aus {@link DungeonBaneEvents#tick} (alle zehn Ticks). */
    static void tick(ServerPlayer player) {
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(player.level().getServer()).at(player);
        int floor = DungeonRealm.floorOf(player.getY() + 0.1);
        if (dungeon == null || floor < 0 || floor >= dungeon.floorsBuilt() || player.isSpectator()) {
            return;
        }
        ItemStack map = find(player, dungeon.index());
        if (map == null) {
            if (!GIVEN.add(player.getUUID())) {
                return;
            }
            map = create(player.level(), dungeon);
            if (map.isEmpty()) {
                return;
            }
            paint(player.level(), map, dungeon, floor);
            PAINTED.put(player.getUUID(), floor);
            if (!player.getInventory().add(map)) {
                player.spawnAtLocation(player.level(), map);
            }
            return;
        }
        Integer painted = PAINTED.get(player.getUUID());
        if (painted == null || painted != floor) {
            paint(player.level(), map, dungeon, floor);
            PAINTED.put(player.getUUID(), floor);
        }
    }

    /** Für die Vorführung: eine fertig gezeichnete Karte der Ebene {@code floor}. */
    public static ItemStack mapFor(ServerLevel level, DungeonWorlds.Dungeon dungeon, int floor) {
        ItemStack stack = create(level, dungeon);
        if (!stack.isEmpty()) {
            paint(level, stack, dungeon, floor);
        }
        return stack;
    }

    /** Beim Hinausgehen: Die Karte bleibt im Dungeon. */
    static void forget(ServerPlayer player) {
        PAINTED.remove(player.getUUID());
        GIVEN.remove(player.getUUID());
        Inventory inventory = player.getInventory();
        for (int k = 0; k < inventory.getContainerSize(); k++) {
            if (index(inventory.getItem(k)) >= 0) {
                inventory.setItem(k, ItemStack.EMPTY);
            }
        }
    }

    /** Zu welchem Dungeon diese Karte gehört (−1: keine Karte eines Dungeons). */
    public static int index(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? -1 : data.copyTag().getIntOr(MAP_TAG, -1);
    }

    private static @Nullable ItemStack find(ServerPlayer player, int index) {
        Inventory inventory = player.getInventory();
        for (int k = 0; k < inventory.getContainerSize(); k++) {
            ItemStack stack = inventory.getItem(k);
            if (stack.is(Items.FILLED_MAP) && index(stack) == index) {
                return stack;
            }
        }
        return null;
    }

    /**
     * Eine neue, feste Karte (sie zeichnet die Welt nicht selbst nach), genau über dem Raster des Dungeons; zwei Blöcke je Punkt – bei
     * den gigantischen (über 256 Blöcke breit, seit 3.2.6) vier.
     */
    static ItemStack create(ServerLevel level, DungeonWorlds.Dungeon dungeon) {
        DungeonPlan plan = dungeon.plan();
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int size = plan.grid * CELL;
        CompoundTag tag = new CompoundTag();
        tag.putString("dimension", level.dimension().identifier().toString());
        tag.putInt("xCenter", corner.getX() + size / 2);
        tag.putInt("zCenter", corner.getZ() + size / 2);
        tag.putByte("scale", (byte) (size > 256 ? 2 : 1));
        tag.putByteArray("colors", new byte[16384]);
        tag.putBoolean("trackingPosition", true);
        tag.putBoolean("unlimitedTracking", false);
        tag.putBoolean("locked", true);
        MapItemSavedData data = MapItemSavedData.CODEC.parse(NbtOps.INSTANCE, tag).result().orElse(null);
        if (data == null) {
            return ItemStack.EMPTY;
        }
        MapId id = level.getFreeMapId();
        level.setMapData(id, data);
        ItemStack stack = new ItemStack(Items.FILLED_MAP);
        stack.set(DataComponents.MAP_ID, id);
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.kingdomsatwar.dungeon_map", DungeonNames.name(dungeon.theme(), dungeon.seed())));
        CompoundTag marker = new CompoundTag();
        marker.putInt(MAP_TAG, dungeon.index());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(marker));
        return stack;
    }

    /** Zeichnet die Ebene {@code floor} auf die Karte – und ein rotes Kreuz auf die Halle, zu der man muss. */
    static void paint(ServerLevel level, ItemStack stack, DungeonWorlds.Dungeon dungeon, int floor) {
        MapItemSavedData data = MapItem.getSavedData(stack, level);
        if (data == null) {
            return;
        }
        DungeonPlan plan = dungeon.plan();
        BlockPos corner = DungeonRealm.corner(dungeon.index());
        int step = 1 << data.scale;
        for (int px = 0; px < 128; px++) {
            for (int pz = 0; pz < 128; pz++) {
                int x = data.centerX + (px - 64) * step - corner.getX();
                int z = data.centerZ + (pz - 64) * step - corner.getZ();
                data.updateColor(px, pz, (byte) (step <= 2 ? pixel(plan, floor, x, z, step) : coarse(plan, floor, x, z, step)));
            }
        }
        // das Ziel: die Halle des Wächters (unten des Endgegners)
        Room goal = plan.lair(floor);
        data.removeDecoration(GOAL);
        stack.set(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY);
        if (goal != null) {
            BlockPos at = corner.offset((DungeonBuilder.x0(goal) + DungeonBuilder.x1(goal)) / 2, DungeonRealm.floorY(floor),
                    (DungeonBuilder.z0(goal) + DungeonBuilder.z1(goal)) / 2);
            MapItemSavedData.addTargetDecoration(stack, at, GOAL, MapDecorationTypes.RED_X);
        }
    }

    private static final int WALL = MapColor.COLOR_BLACK.getPackedId(MapColor.Brightness.NORMAL) & 0xFF;

    /** Ein Punkt der Karte (zwei Blöcke breit): Mauer, wenn irgendwo darin Mauer ist, sonst der Boden. */
    private static int pixel(DungeonPlan plan, int floor, int x, int z, int step) {
        int color = 0;
        for (int dx = 0; dx < step; dx++) {
            for (int dz = 0; dz < step; dz++) {
                int c = cell(plan, floor, x + dx, z + dz);
                if (c == WALL) {
                    return WALL;
                } else if (c != 0 && color == 0) {
                    color = c;
                }
            }
        }
        return color;
    }

    /**
     * Ein Punkt der Karte eines gigantischen Dungeons (vier Blöcke breit): Die Mauern zwischen den Feldern bleiben sichtbar, die
     * Durchgänge darin auch – und schmale Gänge gewinnen gegen den Fels um sie herum.
     */
    private static int coarse(DungeonPlan plan, int floor, int x, int z, int step) {
        int doorway = 0;
        boolean lineWall = false;
        int inner = 0;
        boolean innerWall = false;
        for (int dx = 0; dx < step; dx++) {
            for (int dz = 0; dz < step; dz++) {
                int bx = x + dx;
                int bz = z + dz;
                int c = cell(plan, floor, bx, bz);
                if (c == 0) {
                    continue;
                }
                boolean line = Math.floorMod(bx, CELL) == 0 || Math.floorMod(bz, CELL) == 0;
                if (line) {
                    if (c == WALL) {
                        lineWall = true;
                    } else if (doorway == 0) {
                        doorway = c;
                    }
                } else if (c == WALL) {
                    innerWall = true;
                } else if (inner == 0) {
                    inner = c;
                }
            }
        }
        if (doorway != 0) {
            return doorway;
        }
        if (lineWall) {
            return WALL;
        }
        if (inner != 0) {
            return inner;
        }
        return innerWall ? WALL : 0;
    }

    /** Die Farbe eines Blocks der Ebene (Ortskoordinaten im Raster): 0 nichts, {@link #WALL} Mauer, sonst der Boden des Raums. */
    private static int cell(DungeonPlan plan, int floor, int x, int z) {
        int i = Math.floorDiv(x, CELL);
        int j = Math.floorDiv(z, CELL);
        int bx = x - i * CELL;
        int bz = z - j * CELL;
        if (bx == 0 || bz == 0) {
            // auf einer Mauerlinie: Mauer, Durchgang oder (zwischen zwei Feldern einer Halle) Boden
            if (bx == 0 && bz == 0) {
                return any(plan, floor, i - 1, j - 1, i, j) ? WALL : 0;
            }
            int ai = bx == 0 ? i - 1 : i;
            int aj = bx == 0 ? j : j - 1;
            Room a = visible(plan.roomAt(floor, ai, aj));
            Room b = visible(plan.roomAt(floor, i, j));
            if (a == null && b == null) {
                return 0;
            }
            if (a != null && a == b) {
                return floorColor(a);
            }
            Link link = plan.link(floor, ai, aj, bx == 0 ? Direction.EAST : Direction.SOUTH);
            int along = bx == 0 ? bz : bx;
            int half = link == Link.BOSS ? 2 : 1;
            if (a != null && b != null && link != null && link != Link.SECRET && Math.abs(along - CELL / 2) <= half) {
                return floorColor(b);
            }
            return WALL;
        }
        Room room = visible(plan.roomAt(floor, i, j));
        if (room == null) {
            return 0;
        }
        if (room.kind == Kind.PASSAGE) {
            boolean center = Math.abs(bx - CELL / 2) <= 1 && Math.abs(bz - CELL / 2) <= 1;
            boolean east = Math.abs(bz - CELL / 2) <= 1 && bx > CELL / 2 && plan.link(floor, i, j, Direction.EAST) != null;
            boolean west = Math.abs(bz - CELL / 2) <= 1 && bx < CELL / 2 && plan.link(floor, i, j, Direction.WEST) != null;
            boolean south = Math.abs(bx - CELL / 2) <= 1 && bz > CELL / 2 && plan.link(floor, i, j, Direction.SOUTH) != null;
            boolean north = Math.abs(bx - CELL / 2) <= 1 && bz < CELL / 2 && plan.link(floor, i, j, Direction.NORTH) != null;
            return center || east || west || south || north ? floorColor(room) : WALL;
        }
        return floorColor(room);
    }

    private static @Nullable Room visible(@Nullable Room room) {
        return room == null || room.kind == Kind.SECRET ? null : room;
    }

    private static boolean any(DungeonPlan plan, int floor, int i0, int j0, int i1, int j1) {
        for (int i = i0; i <= i1; i++) {
            for (int j = j0; j <= j1; j++) {
                if (visible(plan.roomAt(floor, i, j)) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int floorColor(Room room) {
        MapColor color = switch (room.kind) {
            case START, LANDING -> MapColor.COLOR_LIGHT_GREEN;
            case STAIRS -> MapColor.COLOR_LIGHT_BLUE;
            case TRAP -> MapColor.COLOR_ORANGE;
            case TREASURE, VAULT -> MapColor.GOLD;
            case LAIR, BOSS -> MapColor.COLOR_RED;
            case MIRROR -> MapColor.COLOR_LIGHT_GRAY;
            case SHRINE -> MapColor.COLOR_PURPLE;
            case DARK -> MapColor.COLOR_BLACK;
            case LIBRARY -> MapColor.COLOR_BROWN;
            case ALTAR -> MapColor.CRIMSON_NYLIUM;
            case WELL -> MapColor.WATER;
            default -> MapColor.SAND;
        };
        return color.getPackedId(MapColor.Brightness.HIGH) & 0xFF;
    }
}
