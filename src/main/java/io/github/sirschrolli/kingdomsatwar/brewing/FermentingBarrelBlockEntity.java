package io.github.sirschrolli.kingdomsatwar.brewing;

import io.github.sirschrolli.kingdomsatwar.registry.Brewery;
import io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Der Inhalt des Gärfasses (seit 2.2): neun Plätze. Jede Sekunde zählt das Fass bei jeder Flasche mit, wie lange sie schon
 * darin liegt (in der Flasche selbst, so sieht man es im Tooltip): Ein Sud wird nach {@link Brew#FERMENT_TICKS} zu seinem
 * Getränk; Wein, Met, Beerenwein und alle Brände werden alle {@link Brew#AGE_TICKS} um einen Stern besser (höchstens
 * {@link Brew#MAX_AGED}-mal). Gepanschter Sud wird zu Essig.
 */
public class FermentingBarrelBlockEntity extends BlockEntity implements Container, MenuProvider {
    public static final int SLOTS = 9;
    /** So oft (Ticks) sieht das Fass nach seinen Flaschen. */
    static final int STEP = 20;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);

    public FermentingBarrelBlockEntity(BlockPos pos, BlockState state) {
        super(Brewery.FERMENTING_BARREL_ENTITY.get(), pos, state);
    }

    // =====================================================================================
    // Gären und Reifen
    // =====================================================================================

    public void serverTick(ServerLevel level) {
        if (level.getGameTime() % STEP != 0) {
            return;
        }
        this.advance(level, STEP);
    }

    /** Lässt alle Flaschen {@code ticks} weiter gären und reifen (auch für Tests); true, wenn eine fertig wurde. */
    public boolean advance(ServerLevel level, int ticks) {
        boolean done = false;
        boolean changed = false;
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack stack = this.items.get(slot);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack next = step(stack, ticks);
            if (next != stack) {
                this.items.set(slot, next);
                if (!ItemStack.isSameItem(next, stack) || Brew.quality(next) != Brew.quality(stack)) {
                    done = true;
                }
                changed = true;
            } else if (next.has(ModDataComponents.BREW.get())) {
                changed = true;
            }
        }
        if (done) {
            level.playSound(null, this.worldPosition, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.7f, 0.7f);
            level.sendParticles(ParticleTypes.BUBBLE_POP, this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 1.0,
                    this.worldPosition.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.0);
        }
        if (changed) {
            this.setChanged();
        }
        return done;
    }

    /** Eine Flasche, {@code ticks} weiter: dieselbe (verändert), oder eine neue, wenn sie fertig gegoren oder gereift ist. */
    static ItemStack step(ItemStack stack, int ticks) {
        Brew brew = stack.get(ModDataComponents.BREW.get());
        // ein Sud gärt zu seinem Getränk
        if (stack.is(Brewery.BREW_MUST.get())) {
            if (brew == null) {
                return stack;
            }
            // gepanschter Sud wird zu Essig (seit 2.2)
            if (brew.kind().isEmpty()) {
                int age = brew.age() + ticks;
                if (age >= Brew.FERMENT_TICKS) {
                    return new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.Pantry.VINEGAR.get(), stack.getCount());
                }
                stack.set(ModDataComponents.BREW.get(), brew.withAge(age));
                return stack;
            }
            int age = brew.age() + ticks;
            if (age >= Brew.FERMENT_TICKS) {
                ItemStack drink = Brew.drink(brew.kind().get().drink(), brew.quality(), 0);
                drink.setCount(stack.getCount());
                return drink;
            }
            stack.set(ModDataComponents.BREW.get(), brew.withAge(age));
            return stack;
        }
        // Weine, Met und Brände reifen
        if (!ages(stack.getItem())) {
            return stack;
        }
        if (brew == null) {
            brew = new Brew(Optional.empty(), 3, 0, 0);
        }
        if (brew.aged() >= Brew.MAX_AGED || brew.quality() >= Brew.MAX_QUALITY) {
            return stack;
        }
        int age = brew.age() + ticks;
        if (age >= Brew.AGE_TICKS) {
            return Brew.withQuality(stack, brew.quality() + 1, brew.aged() + 1);
        }
        stack.set(ModDataComponents.BREW.get(), brew.withAge(age));
        return stack;
    }

    /** Wird dieses Getränk im Fass besser? */
    public static boolean ages(Item item) {
        BrewKind kind = BrewKind.ofDrink(item);
        return kind != null && kind.ages() || Drinks.isSpirit(item);
    }

    // =====================================================================================
    // Fenster und Inhalt
    // =====================================================================================

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.kingdomsatwar.fermenting_barrel");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new ChestMenu(MenuType.GENERIC_9x1, id, inventory, this, 1);
    }

    @Override
    public int getContainerSize() {
        return SLOTS;
    }

    @Override
    public boolean isEmpty() {
        return this.items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack removed = ContainerHelper.removeItem(this.items, slot, count);
        if (!removed.isEmpty()) {
            this.setChanged();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.items.set(slot, stack);
        stack.limitSize(this.getMaxStackSize(stack));
        this.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.items.clear();
    }

    @Override
    public void stopOpen(net.minecraft.world.entity.ContainerUser user) {
        if (this.level != null && !this.level.isClientSide()) {
            this.level.playSound(null, this.worldPosition, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.6f, 0.9f);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null) {
            Containers.dropContents(this.level, pos, this.items);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.clear();
        ContainerHelper.loadAllItems(input, this.items);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items, true);
    }
}
