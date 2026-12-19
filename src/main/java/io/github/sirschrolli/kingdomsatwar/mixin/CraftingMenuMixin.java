package io.github.sirschrolli.kingdomsatwar.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonLoot;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Beute bleibt Beute (seit 3.2.7): Was aus gezeichneter Dungeonbeute hergestellt wird, trägt ebenfalls das Zeichen – siehe
 * {@link DungeonLoot#crafted}. Das Feld im Inventar und die Werkbank rechnen beide hier aus, was herauskommt; so ist das Ergebnis
 * schon gezeichnet, bevor es jemand nimmt (auch mit Umschalt-Klick, Stapel für Stapel).
 */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuMixin {
    @ModifyArg(method = "slotChangedCraftingGrid", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/ResultContainer;setItem(ILnet/minecraft/world/item/ItemStack;)V"), index = 1)
    private static ItemStack kingdomsatwar$dungeonLoot(ItemStack result, @Local(argsOnly = true) CraftingContainer grid) {
        return DungeonLoot.crafted(grid, result);
    }
}
