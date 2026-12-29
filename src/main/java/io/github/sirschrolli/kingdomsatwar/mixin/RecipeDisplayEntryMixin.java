package io.github.sirschrolli.kingdomsatwar.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.sirschrolli.kingdomsatwar.enchant.ExactIngredients;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Machbar ist ein Rezept im Rezeptbuch erst, wenn alles wirklich passt ({@link ExactIngredients}). */
@Mixin(RecipeDisplayEntry.class)
public abstract class RecipeDisplayEntryMixin {
    @Shadow
    public abstract Optional<List<Ingredient>> craftingRequirements();

    @ModifyReturnValue(method = "canCraft", at = @At("RETURN"))
    private boolean kingdomsatwar$exactIngredients(boolean craftable) {
        return craftable && ExactIngredients.available(this.craftingRequirements());
    }
}
