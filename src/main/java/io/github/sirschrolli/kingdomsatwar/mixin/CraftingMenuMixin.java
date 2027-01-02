package io.github.sirschrolli.kingdomsatwar.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonLoot;
import io.github.sirschrolli.kingdomsatwar.enchant.CopyingRecipe;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeCooking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Beute bleibt Beute (seit 3.2.7): Was aus gezeichneter Dungeonbeute hergestellt wird, trägt ebenfalls das Zeichen – siehe
 * {@link DungeonLoot#crafted}. Das Feld im Inventar und die Werkbank rechnen beide hier aus, was herauskommt; so ist das Ergebnis
 * schon gezeichnet, bevor es jemand nimmt (auch mit Umschalt-Klick, Stapel für Stapel).
 *
 * <p>Seit 1.1 entsteht Essen nur noch an den Kochstellen: Liegen seine Zutaten in der Werkbank, sagt eine Zeile, wo ({@link HomeCooking#hint}).
 * Ebenso, wenn beim Abschreiben ein Buch im Feld liegt, das sich nicht abschreiben lässt ({@link CopyingRecipe#hint}).
 */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuMixin {
    @ModifyArg(method = "slotChangedCraftingGrid", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/ResultContainer;setItem(ILnet/minecraft/world/item/ItemStack;)V"), index = 1)
    private static ItemStack kingdomsatwar$dungeonLoot(ItemStack result, @Local(argsOnly = true) CraftingContainer grid) {
        return DungeonLoot.crafted(grid, result);
    }

    @Inject(method = "slotChangedCraftingGrid", at = @At("TAIL"))
    private static void kingdomsatwar$whereToCook(AbstractContainerMenu menu, ServerLevel level, Player player, CraftingContainer container,
            ResultContainer resultSlots, @Nullable RecipeHolder<CraftingRecipe> recipeHint, CallbackInfo info) {
        if (resultSlots.getItem(0).isEmpty() && !container.isEmpty() && player instanceof ServerPlayer cook) {
            HomeCooking.hint(cook, container.asCraftInput());
            CopyingRecipe.hint(cook, container.asCraftInput());
        }
    }
}
