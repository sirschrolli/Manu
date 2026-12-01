package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModPotions;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.BrewingProvider;
import net.minecraft.data.recipes.BrewingRecipeBuilder;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;

/**
 * Die Braurezepte der Tränke von 2.0 (seit 26.x sind Braurezepte Daten): eine Zutat aus den Welten in einen seltsamen Trank, mit
 * Redstone länger, mit Glowstone stärker; mit Schießpulver zum Wurftrank, mit Drachenatem zum Verweiltrank – für jeden der drei
 * Behälter. Alle Rezepte im Namensraum der Mod.
 */
final class ModBrewing extends BrewingProvider {
    private final RecipeOutput out;

    ModBrewing(RecipeOutput output) {
        super(output);
        this.out = output;
    }

    @Override
    protected void addContainers() {
        this.addContainer(Items.LINGERING_POTION);
        this.addContainer(Items.POTION);
        this.addContainer(Items.SPLASH_POTION);
    }

    @Override
    protected void addContainerTransformations() {
        this.addContainerTransformation(Items.POTION, Items.GUNPOWDER, Items.SPLASH_POTION);
        this.addContainerTransformation(Items.SPLASH_POTION, Items.DRAGON_BREATH, Items.LINGERING_POTION);
    }

    @Override
    protected void buildMixes() {
        this.three(io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.GLOW_JELLY.get(), ModPotions.DEEP_BREATH, ModPotions.LONG_DEEP_BREATH,
                ModPotions.STRONG_DEEP_BREATH);
        this.three(io.github.sirschrolli.kingdomsatwar.registry.Minerals.SALT.get(), ModPotions.STONE_SKIN, ModPotions.LONG_STONE_SKIN,
                ModPotions.STRONG_STONE_SKIN);
        this.three(io.github.sirschrolli.kingdomsatwar.registry.Cuisine.CHAOS_BEANS.get(), ModPotions.CHAOS_FRENZY, ModPotions.LONG_CHAOS_FRENZY,
                ModPotions.STRONG_CHAOS_FRENZY);
        this.three(io.github.sirschrolli.kingdomsatwar.registry.Cuisine.STARFRUIT.get(), ModPotions.STAR_STRIDE, ModPotions.LONG_STAR_STRIDE,
                ModPotions.STRONG_STAR_STRIDE);
        this.three(io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_DUST.get(), ModPotions.FAE_FORTUNE, ModPotions.LONG_FAE_FORTUNE,
                ModPotions.STRONG_FAE_FORTUNE);
        this.three(io.github.sirschrolli.kingdomsatwar.registry.Cuisine.EMBER_PEPPER.get(), ModPotions.EMBER_SKIN, ModPotions.LONG_EMBER_SKIN,
                ModPotions.STRONG_EMBER_SKIN);
        this.three(io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ.get(), ModPotions.PURIFICATION, ModPotions.LONG_PURIFICATION,
                ModPotions.STRONG_PURIFICATION);
    }

    private void three(Item reagent, Holder<Potion> base, Holder<Potion> longer, Holder<Potion> stronger) {
        this.buildMix(Potions.AWKWARD, reagent, base);
        this.buildMix(base, Items.REDSTONE, longer);
        this.buildMix(base, Items.GLOWSTONE_DUST, stronger);
    }

    /** Nur für die eigenen Tränke (die Vanilla-Tränke hat Minecraft schon). */
    @Override
    protected void buildTransformations() {
        for (Holder<Potion> potion : ModPotions.all()) {
            this.save(BrewingRecipeBuilder.brewingContainerTransform(Items.POTION, potion, Items.GUNPOWDER, Items.SPLASH_POTION));
            this.save(BrewingRecipeBuilder.brewingContainerTransform(Items.SPLASH_POTION, potion, Items.DRAGON_BREATH, Items.LINGERING_POTION));
        }
    }

    @Override
    protected void save(BrewingRecipeBuilder builder) {
        builder.save(this.out, ResourceKey.create(Registries.RECIPE, KingdomsAtWar.id(builder.defaultId().identifier().getPath())));
    }
}
