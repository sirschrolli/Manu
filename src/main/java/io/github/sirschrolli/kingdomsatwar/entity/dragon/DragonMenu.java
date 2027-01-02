package io.github.sirschrolli.kingdomsatwar.entity.dragon;

import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Das Drachenfenster (seit 2.0): was der Drache trägt (Panzer, Sattel, Satteltaschen), was in den Taschen steckt, wie es ihm geht und was er tun soll. Es öffnet sich mit der
 * Inventartaste, wenn man auf ihm sitzt, und mit einem Klick, solange er zum Reiten zu jung ist. Wer nur mitfliegt, darf hineinschauen, aber nichts ändern.
 */
public class DragonMenu extends AbstractContainerMenu {
    public static final int WIDTH = 350;
    public static final int HEIGHT = 232;
    /** Plätze: Panzer, Sattel, Taschen (links neben dem Drachen), die Taschen rechts unten, das eigene Inventar links unten. */
    public static final int WORN_X = 13;
    public static final int WORN_Y = 25;
    public static final int WORN_ROW = 22;
    public static final int BAG_X = 180;
    public static final int BAG_Y = 148;
    public static final int INVENTORY_X = 9;
    public static final int INVENTORY_Y = 148;

    /** Wachstum bis zur nächsten Stufe (Promille), Befehl, Taschen (0/1), darf er ändern (0/1). */
    public static final int DATA = 4;
    private static final int WORN = 4;
    private static final int BAGS_END = WORN + DragonEntity.BAG_SLOTS;

    private final @Nullable DragonEntity dragon;
    private final Container worn;
    private final Container bags;
    private final ContainerData data;

    /** Auf dem Bildschirm: Der Inhalt kommt vom Server. */
    public DragonMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(id, inventory, inventory.player.level().getEntity(buf.readVarInt()) instanceof DragonEntity d ? d : null, new SimpleContainer(WORN),
                new SimpleContainer(DragonEntity.BAG_SLOTS), new SimpleContainerData(DATA));
    }


    private DragonMenu(int id, Inventory inventory, @Nullable DragonEntity dragon, Container worn, Container bags, ContainerData data) {
        super(ModMenus.DRAGON.get(), id);
        this.dragon = dragon;
        this.worn = worn;
        this.bags = bags;
        this.data = data;
        for (int i = 0; i < WORN; i++) {
            this.addSlot(new WornSlot(this, i, WORN_X, WORN_Y + i * WORN_ROW));
        }
        for (int i = 0; i < DragonEntity.BAG_SLOTS; i++) {
            this.addSlot(new BagSlot(this, i, BAG_X + (i % 9) * 18, BAG_Y + (i / 9) * 18));
        }
        this.addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
        this.addDataSlots(data);
    }

    /** Öffnet das Fenster für diesen Spieler. */
    public static void open(ServerPlayer player, DragonEntity dragon) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> of(id, inventory, dragon), dragon.getDisplayName()), buf -> buf.writeVarInt(dragon.getId()));
    }

    /** Das Fenster dieses Drachen, wie der Server es führt. */
    public static DragonMenu of(int id, Inventory inventory, DragonEntity dragon) {
        boolean owner = dragon.isOwnedBy(inventory.player);
        ContainerData data = new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> Math.round(dragon.getGrowthProgress() * 1000.0f);
                    case 1 -> dragon.wishedMode();
                    case 2 -> dragon.hasBags() ? 1 : 0;
                    default -> owner ? 1 : 0;
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA;
            }
        };
        return new DragonMenu(id, inventory, dragon, new Worn(dragon), dragon.bags(), data);
    }

    public @Nullable DragonEntity dragon() {
        return this.dragon;
    }

    public float growth() {
        return this.data.get(0) / 1000.0f;
    }

    public int mode() {
        return this.data.get(1);
    }

    public boolean hasBags() {
        return this.data.get(2) != 0;
    }

    public boolean mayChange() {
        return this.data.get(3) != 0;
    }

    /** Knöpfe 0 bis 2: folgen, bleiben, frei umherstreifen. */
    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (this.dragon == null || button < 0 || button > 2 || !this.mayChange()) {
            return false;
        }
        if (!player.level().isClientSide()) {
            this.dragon.command(button);
        }
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.dragon != null && this.dragon.isAlive() && player.distanceToSqr(this.dragon) < 12.0 * 12.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int hotbar = BAGS_END + 27;
        int end = hotbar + 9;
        if (index < BAGS_END) {
            if (!this.moveItemStackTo(stack, BAGS_END, end, index >= WORN)) {
                return ItemStack.EMPTY;
            }
        } else {
            boolean moved = false;
            for (int i = 0; i < WORN && !moved; i++) {
                Slot target = this.slots.get(i);
                if (!target.hasItem() && target.mayPlace(stack)) {
                    target.setByPlayer(stack.split(1));
                    moved = true;
                }
            }
            if (!moved && this.hasBags() && this.mayChange()) {
                moved = this.moveItemStackTo(stack, WORN, BAGS_END, false);
            }
            if (!moved && !(index < hotbar ? this.moveItemStackTo(stack, hotbar, end, false) : this.moveItemStackTo(stack, BAGS_END, hotbar, false))) {
                return ItemStack.EMPTY;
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

    /** Ein Platz am Leib des Drachen. */
    public static final class WornSlot extends Slot {
        private final DragonMenu menu;

        WornSlot(DragonMenu menu, int index, int x, int y) {
            super(menu.worn, index, x, y);
            this.menu = menu;
        }

        /** 0 Panzer, 1 Sattel, 2 Satteltaschen, 3 Banner. */
        public int kind() {
            return this.getContainerSlot();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            DragonEntity dragon = this.menu.dragon;
            if (dragon == null || !this.menu.mayChange()) {
                return false;
            }
            return switch (this.kind()) {
                case 0 -> dragon.isEquippableInSlot(stack, EquipmentSlot.BODY);
                case 1 -> dragon.isEquippableInSlot(stack, EquipmentSlot.SADDLE);
                case 2 -> stack.is(ModItems.DRAGON_SADDLEBAGS.get()) && dragon.isSaddled();
                default -> stack.getItem() instanceof BannerItem && dragon.isSaddled();
            };
        }

        /** Die Taschen gehen erst ab, wenn sie leer sind; der Sattel erst, wenn weder Taschen noch Banner daran hängen und niemand mitfliegt. */
        @Override
        public boolean mayPickup(Player player) {
            DragonEntity dragon = this.menu.dragon;
            if (dragon == null || !this.menu.mayChange()) {
                return false;
            }
            return switch (this.kind()) {
                case 1 -> !this.menu.hasBags() && this.menu.worn.getItem(3).isEmpty() && dragon.getPassengers().size() < 2;
                case 2 -> this.menu.bags.isEmpty();
                default -> true;
            };
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    /** Ein Platz in den Satteltaschen (nur da, wenn er welche trägt). */
    public static final class BagSlot extends Slot {
        private final DragonMenu menu;

        BagSlot(DragonMenu menu, int index, int x, int y) {
            super(menu.bags, index, x, y);
            this.menu = menu;
        }

        @Override
        public boolean isActive() {
            return this.menu.hasBags();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return this.menu.hasBags() && this.menu.mayChange();
        }

        @Override
        public boolean mayPickup(Player player) {
            return this.menu.mayChange();
        }
    }

    /** Was er am Leib trägt, als Behälter mit vier Plätzen. */
    private record Worn(DragonEntity dragon) implements Container {
        private static final EquipmentSlot[] SLOTS = {EquipmentSlot.BODY, EquipmentSlot.SADDLE};

        @Override
        public int getContainerSize() {
            return WORN;
        }

        @Override
        public boolean isEmpty() {
            return this.getItem(0).isEmpty() && this.getItem(1).isEmpty() && this.getItem(2).isEmpty() && this.getItem(3).isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            return slot < 2 ? this.dragon.getItemBySlot(SLOTS[slot]) : slot == 3 ? this.dragon.banner()
                    : this.dragon.hasBags() ? new ItemStack(ModItems.DRAGON_SADDLEBAGS.get()) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack stack = this.getItem(slot);
            if (amount <= 0 || stack.isEmpty()) {
                return ItemStack.EMPTY;
            }
            return this.removeItemNoUpdate(slot);
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ItemStack stack = this.getItem(slot);
            this.setItem(slot, ItemStack.EMPTY);
            return stack;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slot < 2) {
                this.dragon.wear(SLOTS[slot], stack);
            } else if (slot == 3) {
                if (this.dragon.level() instanceof ServerLevel) {
                    this.dragon.fly(stack);
                }
            } else if (stack.isEmpty()) {
                if (this.dragon.level() instanceof ServerLevel) {
                    this.dragon.takeBags();
                }
            } else {
                this.dragon.attachBags();
            }
        }

        @Override
        public void setChanged() {}

        @Override
        public boolean stillValid(Player player) {
            return this.dragon.isAlive();
        }

        @Override
        public void clearContent() {}
    }
}
