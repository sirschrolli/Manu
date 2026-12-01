package io.github.sirschrolli.kingdomsatwar.brewing;

import io.github.sirschrolli.kingdomsatwar.registry.Pantry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Der Inhalt der Räucherkammer (seit 2.2): neun Plätze. Über einem brennenden Lagerfeuer räuchert jeder Platz seinen Stapel:
 * {@link #ticksFor} Ticks, dann ist alles darin geräuchert (ein Stück gut eine halbe Minute, ein voller Stapel einige
 * Minuten). Was nicht räuchert, hängt nur ab. Was darin hängt, sehen alle durch die Lattentür.
 */
public class SmokehouseBlockEntity extends BlockEntity implements Container, MenuProvider {
    public static final int SLOTS = 9;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private final int[] progress = new int[SLOTS];

    public SmokehouseBlockEntity(BlockPos pos, BlockState state) {
        super(Pantry.SMOKEHOUSE_ENTITY.get(), pos, state);
    }

    /** So lange (Ticks) räuchert ein Stapel von {@code count} Stück. */
    public static int ticksFor(int count) {
        return 500 + 80 * count;
    }

    /** Brennt darunter ein Lagerfeuer? */
    public static boolean lit(ServerLevel level, BlockPos pos) {
        return CampfireBlock.isLitCampfire(level.getBlockState(pos.below()));
    }

    public void serverTick(ServerLevel level) {
        boolean lit = lit(level, this.worldPosition);
        boolean smoking = false;
        boolean done = false;
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack stack = this.items.get(slot);
            Item out = stack.isEmpty() ? null : Pantry.smoked(stack.getItem());
            if (out == null) {
                this.progress[slot] = 0;
                continue;
            }
            if (!lit) {
                continue;
            }
            if (++this.progress[slot] >= ticksFor(stack.getCount())) {
                this.items.set(slot, new ItemStack(out, stack.getCount()));
                this.progress[slot] = 0;
                done = true;
            } else {
                smoking = true;
            }
        }
        BlockState state = this.getBlockState();
        if (state.getValue(SmokehouseBlock.SMOKING) != smoking) {
            level.setBlock(this.worldPosition, state.setValue(SmokehouseBlock.SMOKING, smoking), Block.UPDATE_CLIENTS);
        }
        if (done) {
            level.playSound(null, this.worldPosition, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.8f, 0.8f);
            this.setChanged();
        }
    }

    /** Für Tests: alles auf einmal fertig räuchern (über Feuer). */
    public void smokeAll(ServerLevel level) {
        for (int i = 0; i < 4000 && this.items.stream().anyMatch(s -> !s.isEmpty() && Pantry.smoked(s.getItem()) != null); i++) {
            this.serverTick(level);
        }
    }

    // =====================================================================================
    // Fenster und Inhalt
    // =====================================================================================

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.kingdomsatwar.smokehouse");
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
            if (this.items.get(slot).isEmpty()) {
                this.progress[slot] = 0;
            }
            this.setChanged();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        this.progress[slot] = 0;
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (!ItemStack.isSameItem(this.items.get(slot), stack)) {
            this.progress[slot] = 0;
        }
        this.items.set(slot, stack);
        stack.limitSize(this.getMaxStackSize(stack));
        this.setChanged();
    }

    /** Trichter hängen nur ein, was sich räuchern lässt. */
    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return Pantry.smoked(stack.getItem()) != null;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.items.clear();
    }

    /** Was hängt, sieht man – jede Änderung geht an die Spieler in der Nähe. */
    @Override
    public void setChanged() {
        super.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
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
        int[] saved = input.getIntArray("progress").orElse(new int[0]);
        for (int i = 0; i < SLOTS; i++) {
            this.progress[i] = i < saved.length ? saved[i] : 0;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, this.items, true);
        output.putIntArray("progress", this.progress.clone());
    }

    @Override
    public @Nullable ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(this.problemPath(),
                org.slf4j.LoggerFactory.getLogger(SmokehouseBlockEntity.class))) {
            TagValueOutput output = TagValueOutput.createWithContext(reporter, registries);
            ContainerHelper.saveAllItems(output, this.items, true);
            return output.buildResult();
        }
    }

    /** Die Stücke, die hängen (für das Bild). */
    public NonNullList<ItemStack> items() {
        return this.items;
    }
}
