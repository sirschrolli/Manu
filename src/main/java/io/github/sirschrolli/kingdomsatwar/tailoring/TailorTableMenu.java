package io.github.sirschrolli.kingdomsatwar.tailoring;

import io.github.sirschrolli.kingdomsatwar.registry.Tailoring;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/**
 * Der Schneidertisch (seit 2.2): oben das Kleidungsstück, darunter ein Banner – heraus kommt das Stück in der Farbe des Banners
 * und mit seinem Wappen. Das Banner bleibt liegen (es ist nur die Vorlage); ein schlichtes Banner färbt nur um und nimmt ein
 * altes Wappen ab.
 */
public class TailorTableMenu extends AbstractContainerMenu {
    public static final int GARMENT = 0;
    public static final int BANNER = 1;
    public static final int RESULT = 2;
    private static final int INVENTORY = 3;

    private final ContainerLevelAccess access;
    private final Container input = new SimpleContainer(2) {
        @Override
        public void setChanged() {
            super.setChanged();
            TailorTableMenu.this.slotsChanged(this);
        }
    };
    private final ResultContainer result = new ResultContainer();

    public TailorTableMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    public TailorTableMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(Tailoring.TAILOR_TABLE_MENU.get(), id);
        this.access = access;
        this.addSlot(new Slot(this.input, GARMENT, 26, 22) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof GarmentItem;
            }
        });
        this.addSlot(new Slot(this.input, BANNER, 26, 48) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof BannerItem;
            }
        });
        this.addSlot(new Slot(this.result, 0, 134, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                TailorTableMenu.this.input.removeItem(GARMENT, 1);
                TailorTableMenu.this.access.execute((level, pos) -> level.playSound(null, pos, SoundEvents.UI_LOOM_TAKE_RESULT,
                        SoundSource.BLOCKS, 1.0f, 1.0f));
                if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                    io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(server, "kingdoms/tailor");
                    if (!GarmentItem.patterns(stack).layers().isEmpty()) {
                        io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(server, "kingdoms/coat_of_arms");
                    }
                }
                super.onTake(player, stack);
            }
        });
        this.addStandardInventorySlots(inventory, 8, 84);
    }

    /** Das Stück in Farbe und Wappen des Banners (oder nichts). */
    public static ItemStack tailor(ItemStack garment, ItemStack banner) {
        if (!(garment.getItem() instanceof GarmentItem) || !(banner.getItem() instanceof BannerItem bannerItem)) {
            return ItemStack.EMPTY;
        }
        ItemStack out = garment.copyWithCount(1);
        out.set(DataComponents.DYED_COLOR, new DyedItemColor(GarmentItem.rgb(bannerItem.getColor())));
        BannerPatternLayers patterns = banner.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
        if (patterns.layers().isEmpty()) {
            out.remove(DataComponents.BANNER_PATTERNS);
        } else {
            out.set(DataComponents.BANNER_PATTERNS, patterns);
        }
        return out;
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (container == this.input) {
            this.result.setItem(0, tailor(this.input.getItem(GARMENT), this.input.getItem(BANNER)));
            this.broadcastChanges();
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
        int end = INVENTORY + 36;
        if (index == RESULT) {
            if (!this.moveItemStackTo(stack, INVENTORY, end, true)) {
                return ItemStack.EMPTY;
            }
            slot.onQuickCraft(stack, original);
        } else if (index < INVENTORY) {
            if (!this.moveItemStackTo(stack, INVENTORY, end, false)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof GarmentItem) {
            if (!this.moveItemStackTo(stack, GARMENT, GARMENT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof BannerItem) {
            if (!this.moveItemStackTo(stack, BANNER, BANNER + 1, false)) {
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
    public void removed(Player player) {
        super.removed(player);
        this.access.execute((level, pos) -> this.clearContainer(player, this.input));
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, Tailoring.TAILOR_TABLE.get());
    }

    /** Was gerade im Bannerplatz liegt (für die Vorschau des Wappens). */
    public ItemStack banner() {
        return this.slots.get(BANNER).getItem();
    }

    public ItemStack garment() {
        return this.slots.get(GARMENT).getItem();
    }
}
