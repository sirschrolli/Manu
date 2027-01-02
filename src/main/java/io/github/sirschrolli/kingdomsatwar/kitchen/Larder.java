package io.github.sirschrolli.kingdomsatwar.kitchen;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.ArrayDeque;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Woraus gekocht wird (2.0): das Inventar, die zweite Hand – und die Schränke der Küche, die mit der Kochstelle verbunden sind ({@link Cupboard}). Auf dem Server sind es
 * die Fächer selbst, im Fenster des Spielers eine Abschrift, die der Server schickt.
 */
public final class Larder {
    /** So weit reicht eine Küche: so viele Schränke, so weit von der Kochstelle. */
    private static final int CUPBOARDS = 40;
    private static final int REACH = 9;

    /** Ein Möbel der Küche: Es gibt die Verbindung weiter; hat es Fächer, kocht man daraus. */
    public interface Cupboard {}

    private interface Slot {
        ItemStack get();

        ItemStack take(int count);
    }

    private final List<Slot> slots = new ArrayList<>();
    /** Ab hier sind es Fächer der Schränke. */
    private final int own;

    private Larder(Player player, List<Slot> more) {
        Inventory inventory = player.getInventory();
        for (int slot : Cooking.slots()) {
            this.slots.add(new Slot() {
                @Override
                public ItemStack get() {
                    return inventory.getItem(slot);
                }

                @Override
                public ItemStack take(int count) {
                    return inventory.removeItem(slot, count);
                }
            });
        }
        this.own = this.slots.size();
        this.slots.addAll(more);
    }

    /** Nur was {@code player} bei sich trägt. */
    public static Larder of(Player player) {
        return new Larder(player, List.of());
    }

    /** Im Fenster: dazu die Abschrift dessen, was in den Schränken liegt. */
    public static Larder of(Player player, List<ItemStack> cupboards) {
        List<Slot> more = new ArrayList<>();
        for (ItemStack stack : cupboards) {
            more.add(new Slot() {
                @Override
                public ItemStack get() {
                    return stack;
                }

                @Override
                public ItemStack take(int count) {
                    return stack.split(count);
                }
            });
        }
        return new Larder(player, more);
    }

    /** Auf dem Server: dazu die Schränke, die mit der Kochstelle bei {@code pos} verbunden sind, und das Wasser aus der Spüle (es wird nicht weniger). */
    public static Larder of(Player player, Level level, BlockPos pos) {
        List<Slot> more = new ArrayList<>();
        if (water(level, pos)) {
            more.add(new Slot() {
                @Override
                public ItemStack get() {
                    return tap();
                }

                /** (nichts genommen: So bleibt auch kein leerer Eimer übrig) */
                @Override
                public ItemStack take(int count) {
                    return ItemStack.EMPTY;
                }
            });
        }
        for (Container box : cupboards(level, pos)) {
            for (int i = 0; i < box.getContainerSize(); i++) {
                int slot = i;
                more.add(new Slot() {
                    @Override
                    public ItemStack get() {
                        return box.getItem(slot);
                    }

                    @Override
                    public ItemStack take(int count) {
                        ItemStack taken = box.removeItem(slot, count);
                        box.setChanged();
                        return taken;
                    }
                });
            }
        }
        return new Larder(player, more);
    }

    public int size() {
        return this.slots.size();
    }

    public ItemStack get(int index) {
        return this.slots.get(index).get();
    }

    public ItemStack take(int index, int count) {
        return this.slots.get(index).take(count);
    }

    /** Liegt dieses Fach in einem Schrank (und nicht im Inventar)? */
    public boolean stored(int index) {
        return index >= this.own;
    }

    /** Was in den Schränken liegt (für das Fenster): Gleiches zusammengefasst, höchstens so viele verschiedene Sachen, wie die Nachricht trägt. */
    public static List<ItemStack> copy(Level level, BlockPos pos) {
        List<ItemStack> all = new ArrayList<>();
        if (water(level, pos)) {
            all.add(tap());
        }
        for (Container box : cupboards(level, pos)) {
            for (int i = 0; i < box.getContainerSize(); i++) {
                ItemStack stack = box.getItem(i);
                if (stack.isEmpty()) {
                    continue;
                }
                boolean merged = false;
                for (ItemStack other : all) {
                    if (ItemStack.isSameItemSameComponents(other, stack) && other.getCount() + stack.getCount() <= 99) {
                        other.grow(stack.getCount());
                        merged = true;
                        break;
                    }
                }
                if (!merged && all.size() < 256) {
                    all.add(stack.copy());
                }
            }
        }
        return all;
    }

    /**
     * Die Schränke der Küche: Von der Kochstelle aus geht es über alles weiter, was zur Küche gehört und sich berührt – Arbeitsplatten, Hängeschränke, Eisschrank, Spüle,
     * andere Kochstellen –, auch um die Ecke und nach oben.
     */
    public static List<Container> cupboards(Level level, BlockPos pos) {
        List<Container> found = new ArrayList<>();
        walk(level, pos, found);
        return found;
    }

    /** Gehört eine Spüle zur Küche? */
    private static boolean water(Level level, BlockPos pos) {
        return walk(level, pos, new ArrayList<>()).stream().anyMatch(at -> level.getBlockState(at).getBlock() instanceof SinkBlock);
    }

    /** Wasser, so viel man braucht. */
    private static ItemStack tap() {
        return new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET, 64);
    }

    /** Geht die ganze Küche ab, sammelt die Schränke in {@code found} und gibt alle Stellen zurück, die dazugehören. */
    private static Set<BlockPos> walk(Level level, BlockPos pos, List<Container> found) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(pos.immutable());
        seen.add(pos.immutable());
        while (!open.isEmpty() && found.size() < CUPBOARDS && seen.size() < 600) {
            BlockPos at = open.removeFirst();
            if (level.getBlockEntity(at) instanceof BlockEntity entity && entity instanceof Container box && level.getBlockState(at).getBlock() instanceof Cupboard) {
                found.add(box);
            }
            for (BlockPos next : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                // nur Flächen und Kanten, keine Ecken; über den Hängeschränken ist oft ein Block Luft
                int steps = Math.abs(next.getX() - at.getX()) + Math.abs(next.getY() - at.getY()) + Math.abs(next.getZ() - at.getZ());
                if (steps == 0 || steps > 2 || !next.closerThan(pos, REACH) || !level.isLoaded(next)) {
                    continue;
                }
                BlockPos there = next.immutable();
                if (seen.contains(there) || !(level.getBlockState(there).getBlock() instanceof Cupboard)) {
                    continue;
                }
                seen.add(there);
                open.add(there);
            }
            BlockPos above = at.above(2);
            if (!seen.contains(above) && above.closerThan(pos, REACH) && level.isLoaded(above) && level.getBlockState(above).getBlock() instanceof Cupboard) {
                seen.add(above);
                open.add(above);
            }
        }
        return seen;
    }
}
