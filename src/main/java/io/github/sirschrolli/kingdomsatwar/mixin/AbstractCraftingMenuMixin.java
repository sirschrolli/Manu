package io.github.sirschrolli.kingdomsatwar.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.sirschrolli.kingdomsatwar.enchant.ExactIngredients;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;

/** Wer im Rezeptbuch auf ein Rezept klickt, bekommt nur ins Feld gelegt, was wirklich passt ({@link ExactIngredients}). */
@Mixin(AbstractCraftingMenu.class)
public abstract class AbstractCraftingMenuMixin {
    @WrapMethod(method = "handlePlacement")
    private RecipeBookMenu.PostPlaceAction kingdomsatwar$exactIngredients(boolean useMaxItems, boolean isCreative, RecipeHolder<?> recipe,
            ServerLevel level, Inventory inventory, Operation<RecipeBookMenu.PostPlaceAction> original) {
        return ExactIngredients.placing(recipe.value(), () -> original.call(useMaxItems, isCreative, recipe, level, inventory));
    }
}
