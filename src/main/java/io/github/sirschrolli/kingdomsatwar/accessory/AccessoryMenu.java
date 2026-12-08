package io.github.sirschrolli.kingdomsatwar.accessory;

import io.github.sirschrolli.kingdomsatwar.registry.ModMenus;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Das Zubehörfenster (Taste I oder der Knopf im Inventar, seit 2.0): die acht Zubehörplätze rings um den Helden, darunter das
 * Inventar. Jeder Platz nimmt nur, was zu ihm passt, und nur ein Stück. Umschalt-Klick legt ein Teil aus dem Inventar auf den
 * ersten freien passenden Platz (oder nimmt es ab).
 */
public class AccessoryMenu extends AbstractContainerMenu {
    // Lage der Plätze im Fenster (siehe AccessoryScreen): links Amulette und Ringe, rechts Rücken, Armreife und Gürtel
    public static final int LEFT_X = 9;
    public static final int RIGHT_X = 153;
    public static final int TOP_Y = 23;
    public static final int ROW = 20;
    public static final int INVENTORY_X = 9;
    public static final int INVENTORY_Y = 143;
    /** Die Kleidung (seit 2.2): eine Reihe unter dem Helden. */
    public static final int CLOTHES_Y = 106;
    /** Platz -> (x, y) im Fenster. */
    public static final int[][] POSITIONS = {
            {RIGHT_X, TOP_Y},               // Rücken
            {LEFT_X, TOP_Y},                // Amulett 1
            {LEFT_X, TOP_Y + ROW},          // Amulett 2
            {LEFT_X, TOP_Y + 2 * ROW},      // Ring 1
            {LEFT_X, TOP_Y + 3 * ROW},      // Ring 2
            {RIGHT_X, TOP_Y + ROW},         // Armreif 1
            {RIGHT_X, TOP_Y + 2 * ROW},     // Armreif 2
            {RIGHT_X, TOP_Y + 3 * ROW},     // Gürtel
            {59, CLOTHES_Y},                // Kapuze
            {80, CLOTHES_Y},                // Wappenrock
            {101, CLOTHES_Y},               // Umhang
    };

    private final Container worn;

    /** Auf dem Bildschirm: der Inhalt kommt vom Server. */
    public AccessoryMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(AccessorySlot.SIZE));
    }

    public AccessoryMenu(int id, Inventory inventory, Container worn) {
        super(ModMenus.ACCESSORIES.get(), id);
        checkContainerSize(worn, AccessorySlot.SIZE);
        this.worn = worn;
        for (int i = 0; i < AccessorySlot.SIZE; i++) {
            this.addSlot(new WornSlot(worn, i, POSITIONS[i][0], POSITIONS[i][1]));
        }
        this.addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
    }

    /** Öffnet das Zubehörfenster. */
    public static void open(ServerPlayer player) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new AccessoryMenu(id, inventory, wornContainer(p)),
                Component.translatable("gui.kingdomsatwar.accessories.title")));
    }

    /** Die Plätze auf dem Server: das getragene Zubehör des Spielers als Behälter. */
    public static Container wornContainer(Player player) {
        return new WornContainer(player);
    }

    /** Was gerade auf den Plätzen liegt (auf dem Bildschirm die Abschrift vom Server). */
    public ItemStack worn(int index) {
        return this.worn.getItem(index);
    }

    /** Ein Zubehörplatz: nur Passendes, nur ein Stück, im leeren Zustand ein Umriss der Art. */
    public static final class WornSlot extends Slot {
        private final AccessorySlot type;

        WornSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
            this.type = AccessorySlot.of(index);
        }

        public AccessorySlot type() {
            return this.type;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return this.type.accepts(stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public @Nullable Identifier getNoItemIcon() {
            return this.type.icon();
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int inventoryStart = AccessorySlot.SIZE;
        int hotbarStart = inventoryStart + 27;
        int end = hotbarStart + 9;
        if (index < AccessorySlot.SIZE) {
            // abnehmen: erst ins Inventar, dann in die Schnellleiste
            if (!this.moveItemStackTo(stack, inventoryStart, end, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            AccessorySlot type = AccessorySlot.of(stack);
            boolean moved = false;
            if (type != null) {
                for (int i = type.first(); i < type.first() + type.count() && !moved; i++) {
                    Slot target = this.slots.get(i);
                    if (!target.hasItem() && target.mayPlace(stack)) {
                        target.setByPlayer(stack.split(1));
                        moved = true;
                    }
                }
            }
            if (!moved) {
                // wie im Inventar: zwischen Inventar und Schnellleiste hin und her
                if (index < hotbarStart) {
                    if (!this.moveItemStackTo(stack, hotbarStart, end, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!this.moveItemStackTo(stack, inventoryStart, hotbarStart, false)) {
                    return ItemStack.EMPTY;
                }
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isAlive();
    }

    /**
     * Die Plätze auf dem Server: lesen und schreiben direkt das getragene Zubehör des Spielers (jede Änderung setzt es neu –
     * so wird sie verschickt und die Werte stimmen sofort).
     */
    static final class WornContainer implements Container {
        private final Player player;

        WornContainer(Player player) {
            this.player = player;
        }

        private Worn worn() {
            return WornAccessories.of(this.player);
        }

        @Override
        public int getContainerSize() {
            return AccessorySlot.SIZE;
        }

        @Override
        public boolean isEmpty() {
            return this.worn().isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            return this.worn().get(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int count) {
            ItemStack current = this.worn().get(slot);
            if (current.isEmpty() || count <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack rest = current.copy();
            ItemStack taken = rest.split(count);
            WornAccessories.set(this.player, this.worn().with(slot, rest));
            return taken;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ItemStack current = this.worn().get(slot);
            WornAccessories.set(this.player, this.worn().with(slot, ItemStack.EMPTY));
            return current;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            WornAccessories.set(this.player, this.worn().with(slot, stack));
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            // falls ein Gegenstand an Ort und Stelle verändert wurde: neu setzen (Leeres fällt dabei heraus)
            WornAccessories.set(this.player, new Worn(this.worn().stacks()));
        }

        @Override
        public boolean stillValid(Player player) {
            return player == this.player && player.isAlive();
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return AccessorySlot.of(slot).accepts(stack);
        }

        @Override
        public void clearContent() {
            WornAccessories.set(this.player, Worn.EMPTY);
        }
    }
}
