package io.github.sirschrolli.kingdomsatwar.mixin;

import io.github.sirschrolli.kingdomsatwar.lock.BarrelLocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Fassschloss (seit 1.1): Aus einem verschlossenen Fass ziehen Trichter und Trichterloren nichts heraus, und sie, Spender und Werkautomaten
 * schieben nichts hinein. (Beides fragt Minecraft den Behälter; im Fenster eines Spielers fragt es nicht.)
 */
@Mixin(BarrelBlockEntity.class)
public abstract class BarrelBlockEntityMixin extends RandomizableContainerBlockEntity {
    private BarrelBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return !BarrelLocks.locked(this) && super.canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItem(Container into, int slot, ItemStack stack) {
        return !BarrelLocks.locked(this) && super.canTakeItem(into, slot, stack);
    }
}
