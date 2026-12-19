package io.github.sirschrolli.kingdomsatwar.backpack;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Das Fenster des Rucksacks – auf dem Server; der Spieler sieht das gewöhnliche Truhenfenster (drei oder sechs Reihen). Der
 * Rucksack selbst bleibt, wo er ist (sein Platz ist gesperrt, und mit den Zifferntasten lässt er sich nicht wegtauschen), und
 * was nicht hinein darf (Rucksäcke, Shulkerkisten), nehmen die Plätze gar nicht erst an. Liegt der Rucksack nicht mehr in der
 * Hand, schließt sich das Fenster.
 *
 * <p>Seit 2.0 auch für den Rucksack auf dem Rücken ({@code hand} null, Taste B): Er liegt dann gar nicht im Inventar, und das
 * Fenster schließt sich, sobald er nicht mehr auf dem Rücken hängt.
 */
public class BackpackMenu extends ChestMenu {
    private final ItemStack stack;
    private final @Nullable InteractionHand hand;
    private final int selected;
    private final int heldSlot;

    public BackpackMenu(int id, Inventory inventory, ItemStack stack, @Nullable InteractionHand hand, int selected, int rows) {
        super(rows == 6 ? MenuType.GENERIC_9x6 : MenuType.GENERIC_9x3, id, inventory, new BackpackContainer(stack, rows), rows);
        this.stack = stack;
        this.hand = hand;
        this.selected = selected;
        // die Plätze: erst das Fach (rows * 9), dann das Inventar (27), dann die Schnellleiste (9)
        this.heldSlot = selected < 0 ? -1 : rows * 9 + 27 + selected;
        for (int i = 0; i < rows * 9; i++) {
            Slot old = this.slots.get(i);
            this.replace(i, new Slot(old.container, old.getContainerSlot(), old.x, old.y) {
                @Override
                public boolean mayPlace(ItemStack item) {
                    return BackpackContainer.allowed(item);
                }
            });
        }
        if (this.heldSlot >= 0) {
            Slot old = this.slots.get(this.heldSlot);
            this.replace(this.heldSlot, new Slot(old.container, old.getContainerSlot(), old.x, old.y) {
                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }

                @Override
                public boolean mayPlace(ItemStack item) {
                    return false;
                }
            });
        }
    }

    private void replace(int index, Slot slot) {
        slot.index = index;
        this.slots.set(index, slot);
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.stack.isEmpty()) {
            return false;
        }
        return this.hand == null ? io.github.sirschrolli.kingdomsatwar.accessory.WornAccessories.back(player) == this.stack
                : player.getItemInHand(this.hand) == this.stack;
    }

    @Override
    public void clicked(int slotIndex, int buttonNum, ContainerInput input, Player player) {
        if (slotIndex >= 0 && slotIndex == this.heldSlot) {
            return;
        }
        // Zifferntaste der Schnellleiste (bzw. F für die zweite Hand): der Rucksack selbst würde den Platz wechseln
        if (input == ContainerInput.SWAP && (buttonNum == this.selected || buttonNum == Inventory.SLOT_OFFHAND && this.hand == InteractionHand.OFF_HAND)) {
            return;
        }
        super.clicked(slotIndex, buttonNum, input, player);
    }
}
