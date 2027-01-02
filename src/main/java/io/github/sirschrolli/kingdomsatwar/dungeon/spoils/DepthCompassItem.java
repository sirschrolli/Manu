package io.github.sirschrolli.kingdomsatwar.dungeon.spoils;

import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import org.jspecify.annotations.Nullable;

/**
 * Der Kompass der Tiefe (Dungeonbeute, seit 3.2.7): ein Gehäuse aus Schwarzeisen um ein Zifferblatt aus Tiefenglas. In einem Dungeon
 * zeigt seine Nadel zum Tor in die Halle des Wächters der Ebene, auf der man steht – und ist der Wächter gefallen, weiter zur Treppe
 * hinab (zuunterst zur Schatzkammer). Außerhalb der Dungeons dreht sie sich ziellos. (Die Nadel dreht das Spiel selbst, wie beim
 * Kompass von Minecraft: Hier steht nur das Ziel als {@code lodestone_tracker} am Gegenstand.)
 */
public class DepthCompassItem extends Item {
    public DepthCompassItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if ((level.getGameTime() + owner.getId()) % 10 == 0) {
            update(stack, level, owner);
        }
    }

    /** Stellt das Ziel der Nadel für den, der den Kompass trägt (im Dungeon: Tor des Wächters oder Treppe; sonst keins). */
    public static void update(ItemStack stack, ServerLevel level, Entity owner) {
        BlockPos target = null;
        DungeonWorlds.Dungeon dungeon = DungeonWorlds.isRealm(level) ? DungeonWorlds.of(level.getServer()).at(owner) : null;
        if (dungeon != null) {
            target = target(dungeon, DungeonRealm.floorOf(owner.getY()));
        }
        LodestoneTracker now = stack.get(DataComponents.LODESTONE_TRACKER);
        if (target == null) {
            if (now != null) {
                stack.remove(DataComponents.LODESTONE_TRACKER);
            }
            return;
        }
        GlobalPos wanted = GlobalPos.of(level.dimension(), target);
        if (now == null || now.target().isEmpty() || !now.target().get().equals(wanted)) {
            stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(wanted), false));
        }
    }

    /**
     * Wohin die Nadel auf der Ebene {@code floor} zeigt: zum Tor in die Halle des Wächters, solange er lebt; dann zur Treppe hinab
     * (zuunterst zur Schatzkammer) – oder {@code null}.
     */
    public static @Nullable BlockPos target(DungeonWorlds.Dungeon dungeon, int floor) {
        DungeonPlan plan = dungeon.plan();
        if (floor < 0 || floor >= plan.floors) {
            return null;
        }
        int index = dungeon.index();
        if (!dungeon.gateOpen(floor)) {
            DungeonPlan.GateSpot door = plan.bossDoor(floor);
            if (door != null) {
                return DungeonRealm.cellCenter(index, floor, door.i(), door.j()).relative(door.dir(), DungeonRealm.CELL / 2);
            }
            DungeonPlan.Room lair = plan.lair(floor);
            return lair != null ? center(index, lair) : null;
        }
        int[] stairs = plan.stairs(floor);
        if (stairs != null) {
            return DungeonRealm.cellCenter(index, floor, stairs[0], stairs[1]);
        }
        DungeonPlan.Room vault = plan.first(DungeonPlan.Kind.VAULT);
        return vault != null && vault.floor == floor ? center(index, vault) : null;
    }

    /** Die Mitte eines Raums (auf Höhe des Bodens). */
    private static BlockPos center(int index, DungeonPlan.Room room) {
        BlockPos corner = DungeonRealm.corner(index);
        return new BlockPos(corner.getX() + (room.i0 + room.i1 + 1) * DungeonRealm.CELL / 2, DungeonRealm.floorY(room.floor),
                corner.getZ() + (room.j0 + room.j1 + 1) * DungeonRealm.CELL / 2);
    }
}
