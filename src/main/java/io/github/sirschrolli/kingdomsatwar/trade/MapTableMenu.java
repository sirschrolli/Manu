package io.github.sirschrolli.kingdomsatwar.trade;

import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Das Fenster des Kartentischs (seit 2.3.1): links die Landkarte (zeichnet das Spiel), rechts oben die Ladung (drei mal drei, nur
 * was der Markt nimmt), darunter die Kasse (nur zum Herausnehmen) und unten das Inventar. Die Knöpfe gehen als Klicks an den
 * Server: {@link #ESCORT} schaltet den Geleitschutz, {@link #DISPATCH} schickt die Karawane los, ab {@link #SELECT} wählt man ein
 * Dorf (Platz in der Liste).
 */
public class MapTableMenu extends AbstractContainerMenu {
    public static final int CARGO_X = 187;
    public static final int CARGO_Y = 18;
    public static final int COINS_X = 187;
    public static final int COINS_Y = 81;
    public static final int INVENTORY_X = 187;
    public static final int INVENTORY_Y = 114;
    public static final int ESCORT = 0;
    public static final int DISPATCH = 1;
    public static final int SELECT = 2;
    private static final int INVENTORY = MapTableBlockEntity.SLOTS;

    private final Container container;
    private final ContainerData data;
    private final @Nullable MapTableBlockEntity table;

    public MapTableMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(MapTableBlockEntity.SLOTS), new SimpleContainerData(MapTableBlockEntity.DATA), null);
    }

    public MapTableMenu(int id, Inventory inventory, Container container, ContainerData data, @Nullable MapTableBlockEntity table) {
        super(Trade.MAP_TABLE_MENU.get(), id);
        checkContainerSize(container, MapTableBlockEntity.SLOTS);
        checkContainerDataCount(data, MapTableBlockEntity.DATA);
        this.container = container;
        this.data = data;
        this.table = table;
        container.startOpen(inventory.player);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                this.addSlot(new Slot(container, row * 3 + col, CARGO_X + col * 18, CARGO_Y + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return MarketPrices.sellable(stack);
                    }
                });
            }
        }
        for (int i = 0; i < 3; i++) {
            this.addSlot(new Slot(container, MapTableBlockEntity.GOLD + i, COINS_X + i * 18, COINS_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        this.addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        this.addDataSlots(data);
    }

    /** Der Tisch dahinter (nur auf dem Server). */
    public @Nullable MapTableBlockEntity table() {
        return this.table;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (this.table == null || !(player instanceof ServerPlayer server)) {
            return false;
        }
        if (id == ESCORT) {
            if (this.table.trip() == null) {
                this.table.toggleEscort();
            }
            return true;
        }
        if (id == DISPATCH) {
            this.table.dispatch(server);
            return true;
        }
        return id >= SELECT && this.table.select(id - SELECT);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int end = INVENTORY + 36;
        if (index < INVENTORY) {
            if (!this.moveItemStackTo(stack, INVENTORY, end, true)) {
                return ItemStack.EMPTY;
            }
        } else if (MarketPrices.sellable(stack)) {
            if (!this.moveItemStackTo(stack, 0, MapTableBlockEntity.CARGO, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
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
        return this.container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.container.stopOpen(player);
    }

    /** Die Ladung (für die Schätzung im Fenster). */
    public ItemStack cargo(int i) {
        return this.container.getItem(i);
    }

    /** Wo die Karawane ist ({@link MapTableBlockEntity#IDLE} …). */
    public int phase() {
        return this.data.get(0);
    }

    /** Wie weit die Fahrt ist (0 bis 1). */
    public float progress() {
        return this.data.get(1) / 1000.0f;
    }

    public int secondsLeft() {
        return this.data.get(2);
    }

    /** Das gewählte Dorf (Platz in der Liste, −1: keins). */
    public int selected() {
        return this.data.get(3) - 1;
    }

    /** Das Ziel der laufenden Fahrt (Platz in der Liste, −1: keins). */
    public int target() {
        return this.data.get(4) - 1;
    }

    public boolean escort() {
        return this.data.get(5) != 0;
    }

    /** Was die letzte Fahrt heimbrachte (Bronze, −1: noch keine). */
    public int lastPayout() {
        return this.data.get(6);
    }

    public boolean lastRobbed() {
        return this.data.get(7) != 0;
    }

    /** Was die Waren der laufenden Fahrt im Dorf bringen (Bronze, ohne Überfall). */
    public int tripRevenue() {
        return this.data.get(8);
    }
}
