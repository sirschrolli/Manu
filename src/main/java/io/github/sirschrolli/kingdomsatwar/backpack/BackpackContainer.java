package io.github.sirschrolli.kingdomsatwar.backpack;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/** Das Fach eines Rucksacks: liest seinen Inhalt aus dem Gegenstand und schreibt jede Änderung gleich zurück. */
public final class BackpackContainer extends SimpleContainer {
    private final ItemStack stack;
    private boolean loading;

    public BackpackContainer(ItemStack stack, int rows) {
        super(rows * 9);
        this.stack = stack;
        NonNullList<ItemStack> items = NonNullList.withSize(rows * 9, ItemStack.EMPTY);
        stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
        this.loading = true;
        for (int i = 0; i < items.size(); i++) {
            this.setItem(i, items.get(i));
        }
        this.loading = false;
    }

    /**
     * Darf das in einen Rucksack? Alles, was auch in eine Shulkerkiste dürfte – also keine Shulkerkisten und keine Rucksäcke
     * (sonst ließe sich Platz ohne Ende ineinanderstapeln).
     */
    public static boolean allowed(ItemStack stack) {
        return stack.isEmpty() || stack.canFitInsideContainerItems();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return allowed(stack);
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (!this.loading) {
            this.stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(this.getItems()));
        }
    }
}
