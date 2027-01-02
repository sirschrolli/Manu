package io.github.sirschrolli.kingdomsatwar.mixin;

import io.github.sirschrolli.kingdomsatwar.lock.BarrelLocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Fassschloss (seit 1.1): Aus einem verschlossenen Fass ziehen Trichter und Trichterloren nichts heraus, und sie, Spender und Werkautomaten
 * schieben nichts hinein. (Beides fragt Minecraft den Behälter; im Fenster eines Spielers fragt es nicht.)
 *
 * <p>Und wer es im Kreativmodus samt Inhalt aufnimmt (Strg und Mitteltaste), bekommt ein leeres Fass ohne Schloss: Der Gegenstand geht mit
 * allem, was darin steht, an seinen Client – die PIN und den Inhalt erfährt der nie.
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

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        if (BarrelLocks.locked(this)) {
            output.discard(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (BarrelLocks.locked(this)) {
            components.set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        }
    }
}
