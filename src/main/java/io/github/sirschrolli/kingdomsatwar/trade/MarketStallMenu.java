package io.github.sirschrolli.kingdomsatwar.trade;

import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

/**
 * Das Fenster des Marktstands (seit 2.3): oben die Auslage (neun Plätze, nur was der Markt nimmt), darunter links die Kasse
 * (Gold, Silber, Bronze – nur zum Herausnehmen), rechts daneben, wie es auf dem Markt steht, und unten das Inventar.
 */
public class MarketStallMenu extends AbstractContainerMenu {
    public static final int GOODS_Y = 32;
    public static final int COINS_Y = 66;
    public static final int INVENTORY_Y = 104;
    private static final int INVENTORY = MarketStallBlockEntity.SLOTS;

    private final Container container;
    private final ContainerData data;

    public MarketStallMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(MarketStallBlockEntity.SLOTS), new SimpleContainerData(MarketStallBlockEntity.DATA));
    }

    public MarketStallMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(Trade.MARKET_STALL_MENU.get(), id);
        checkContainerSize(container, MarketStallBlockEntity.SLOTS);
        checkContainerDataCount(data, MarketStallBlockEntity.DATA);
        this.container = container;
        this.data = data;
        container.startOpen(inventory.player);
        for (int i = 0; i < MarketStallBlockEntity.GOODS; i++) {
            this.addSlot(new Slot(container, i, 8 + i * 18, GOODS_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return MarketPrices.sellable(stack);
                }
            });
        }
        for (int i = 0; i < 3; i++) {
            this.addSlot(new Slot(container, MarketStallBlockEntity.GOLD + i, 8 + i * 18, COINS_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        this.addStandardInventorySlots(inventory, 8, INVENTORY_Y);
        this.addDataSlots(data);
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
            // aus Auslage oder Kasse ins Inventar
            if (!this.moveItemStackTo(stack, INVENTORY, end, true)) {
                return ItemStack.EMPTY;
            }
        } else if (MarketPrices.sellable(stack)) {
            if (!this.moveItemStackTo(stack, 0, MarketStallBlockEntity.GOODS, false)) {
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

    /** Was der Stand gerade tut ({@link MarketStallBlockEntity#OPEN} …). */
    public int status() {
        return this.data.get(0);
    }

    public int customers() {
        return this.data.get(1);
    }

    public int salesToday() {
        return this.data.get(2);
    }

    public int earnedToday() {
        return this.data.get(3);
    }

    public DyeColor color() {
        return DyeColor.byId(this.data.get(4));
    }

    /** Sekunden bis zum nächsten Kunden (0: einer ist gerade unterwegs). */
    public int waitSeconds() {
        return this.data.get(5);
    }
}
