package io.github.sirschrolli.kingdomsatwar.glass;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.registry.Glassworks;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Der Glasbläsertisch (seit 3.2.14): oben Glasscheiben (schlichte oder Bleiglas), darunter zwei Farbstoffe – links der für das
 * Grundglas, rechts der für das Motiv. In der Mitte wählt man eines der zwölf Muster ({@link #clickMenuButton}); rechts liegen
 * dann bis zu vier Fenster. Jedes Fenster kostet eine Scheibe, und jedes Mal, wenn man Fenster nimmt, je einen Farbstoff.
 */
public class GlassBenchMenu extends AbstractContainerMenu {
    public static final int GLASS = 0;
    public static final int GROUND = 1;
    public static final int FIGURE = 2;
    public static final int RESULT = 3;
    private static final int INVENTORY = 4;
    /** So viele Fenster entstehen höchstens auf einmal (wie aus einem Farbstoff acht gefärbte Glasblöcke werden – nur weniger). */
    public static final int BATCH = 4;

    private final ContainerLevelAccess access;
    private final DataSlot selected = DataSlot.standalone();
    private final Container input = new SimpleContainer(3) {
        @Override
        public void setChanged() {
            super.setChanged();
            GlassBenchMenu.this.slotsChanged(this);
        }
    };
    private final ResultContainer result = new ResultContainer();

    public GlassBenchMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    public GlassBenchMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(Glassworks.GLASS_BENCH_MENU.get(), id);
        this.access = access;
        this.selected.set(-1);
        this.addSlot(new Slot(this.input, GLASS, 17, 19) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return isGlass(stack);
            }
        });
        this.addSlot(new Slot(this.input, GROUND, 8, 45) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return dye(stack) != null;
            }
        });
        this.addSlot(new Slot(this.input, FIGURE, 26, 45) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return dye(stack) != null;
            }
        });
        this.addSlot(new Slot(this.result, 0, 144, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                GlassBenchMenu.this.consume(player, stack.getCount());
                super.onTake(player, stack);
            }
        });
        this.addStandardInventorySlots(inventory, 8, 84);
        this.addDataSlot(this.selected);
    }

    /** Taugt das als Scheibe? Schlichte Glasscheiben und Bleiglasscheiben. */
    public static boolean isGlass(ItemStack stack) {
        return stack.is(Items.GLASS_PANE) || stack.is(ModBlocks.LEADED_GLASS_PANE.get().asItem());
    }

    /** Die Farbe eines Farbstoffs (oder {@code null}, wenn es keiner ist). */
    public static @Nullable DyeColor dye(ItemStack stack) {
        return stack.getItem() instanceof DyeItem ? stack.get(DataComponents.DYE) : null;
    }

    /** Was der Tisch aus diesen Zutaten im Muster {@code pattern} macht (oder nichts). */
    public static ItemStack craft(ItemStack glass, ItemStack ground, ItemStack figure, @Nullable WindowPattern pattern) {
        DyeColor g = dye(ground);
        DyeColor f = dye(figure);
        if (pattern == null || !isGlass(glass) || g == null || f == null) {
            return ItemStack.EMPTY;
        }
        return StainedWindowItem.of(pattern, g, f, Math.min(BATCH, glass.getCount()));
    }

    /** Das gewählte Muster (oder {@code null}). */
    public @Nullable WindowPattern selected() {
        return WindowPattern.byIndex(this.selected.get());
    }

    public ItemStack ground() {
        return this.slots.get(GROUND).getItem();
    }

    public ItemStack figure() {
        return this.slots.get(FIGURE).getItem();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (WindowPattern.byIndex(id) == null) {
            return false;
        }
        if (this.selected.get() != id) {
            this.selected.set(id);
            this.setupResult();
        }
        return true;
    }

    private void setupResult() {
        this.result.setItem(0, craft(this.input.getItem(GLASS), this.input.getItem(GROUND), this.input.getItem(FIGURE), this.selected()));
        this.broadcastChanges();
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (container == this.input) {
            this.setupResult();
        }
    }

    /** {@code windows} Fenster sind genommen: so viele Scheiben und je ein Farbstoff gehen drauf. */
    private void consume(Player player, int windows) {
        if (windows <= 0) {
            return;
        }
        this.input.removeItem(GLASS, windows);
        this.input.removeItem(GROUND, 1);
        this.input.removeItem(FIGURE, 1);
        this.access.execute((level, pos) -> level.playSound(null, pos, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 0.8f, 1.4f));
        if (player instanceof ServerPlayer server) {
            Achievements.grant(server, "kingdoms/glassblower");
            io.github.sirschrolli.kingdomsatwar.advancement.Tally.add(server, "kingdoms/glassblower", windows - 1);   // jedes Fenster zählt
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
            // nur was wirklich ins Inventar ging, kostet Scheiben; der Rest wird aus den übrigen Zutaten neu gelegt
            int moved = original.getCount() - stack.getCount();
            slot.set(ItemStack.EMPTY);
            this.consume(player, moved);
            return original.copyWithCount(moved);
        }
        if (index < INVENTORY) {
            if (!this.moveItemStackTo(stack, INVENTORY, end, false)) {
                return ItemStack.EMPTY;
            }
        } else if (isGlass(stack)) {
            if (!this.moveItemStackTo(stack, GLASS, GLASS + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (dye(stack) != null) {
            // erst in den Grund, dann ins Motiv – einer allein füllt nur den freien Platz
            if (!this.moveItemStackTo(stack, GROUND, FIGURE + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (index < INVENTORY + 27) {
            if (!this.moveItemStackTo(stack, INVENTORY + 27, end, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveItemStackTo(stack, INVENTORY, INVENTORY + 27, false)) {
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
        this.result.removeItemNoUpdate(0);
        this.access.execute((level, pos) -> this.clearContainer(player, this.input));
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, Glassworks.GLASS_BENCH.get());
    }
}
