package io.github.sirschrolli.kingdomsatwar.mixin;

import io.github.sirschrolli.kingdomsatwar.kitchen.HomeCooking;
import java.util.Collection;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Essen gibt es nur noch an den Kochstellen (seit 1.1): Ehe Minecraft aus seinen Rezepten die Listen für Werkbank, Öfen und Rezeptbuch
 * baut, nimmt {@link HomeCooking} alle heraus, die Essen ergeben – Minecrafts eigene, unsere und die anderer Mods –, und macht daraus
 * die Gerichte der einfachen Küche.
 */
@Mixin(RecipeManager.class)
public abstract class RecipeManagerMixin {
    @Shadow
    @Final
    @Mutable
    private RecipeMap recipes;
    @Shadow
    @Final
    @Mutable
    private Collection<RecipeHolder<?>> learnableRecipes;
    /** Alle Rezepte, wie sie geladen wurden (die Einstellung zum Lagerfeuer steht erst fest, wenn die Welt beginnt – dann wird neu sortiert). */
    @Unique
    private @Nullable RecipeMap kingdomsatwar$all;

    @Inject(method = "finalizeRecipeLoading", at = @At("HEAD"))
    private void kingdomsatwar$foodOnlyAtStations(FeatureFlagSet enabledFlags, CallbackInfo info) {
        if (this.kingdomsatwar$all == null) {
            this.kingdomsatwar$all = this.recipes;
        }
        this.recipes = HomeCooking.sort(this.kingdomsatwar$all);
        this.learnableRecipes = this.recipes.values().stream().filter(recipe -> !recipe.value().isSpecial()).toList();
    }
}
