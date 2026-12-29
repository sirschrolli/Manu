package io.github.sirschrolli.kingdomsatwar.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.sirschrolli.kingdomsatwar.enchant.ExactIngredients;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Danach richtet sich das Rezeptbuch, wenn es zählt und nimmt, was im Inventar liegt ({@link ExactIngredients}). */
@Mixin(Inventory.class)
public abstract class InventoryMixin {
    @ModifyReturnValue(method = "isUsableForCrafting", at = @At("RETURN"))
    private static boolean kingdomsatwar$exactIngredients(boolean usable, ItemStack stack) {
        return usable && ExactIngredients.fits(stack);
    }
}
