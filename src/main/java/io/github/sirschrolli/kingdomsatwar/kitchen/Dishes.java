package io.github.sirschrolli.kingdomsatwar.kitchen;

import static io.github.sirschrolli.kingdomsatwar.kitchen.CookGame.CHOP;
import static io.github.sirschrolli.kingdomsatwar.kitchen.CookGame.FLIP;
import static io.github.sirschrolli.kingdomsatwar.kitchen.CookGame.HEAT;
import static io.github.sirschrolli.kingdomsatwar.kitchen.CookGame.STIR;
import static io.github.sirschrolli.kingdomsatwar.kitchen.Dish.World.ABYSS;
import static io.github.sirschrolli.kingdomsatwar.kitchen.Dish.World.END;
import static io.github.sirschrolli.kingdomsatwar.kitchen.Dish.World.FAE;
import static io.github.sirschrolli.kingdomsatwar.kitchen.Dish.World.LEGEND;
import static io.github.sirschrolli.kingdomsatwar.kitchen.Dish.World.NETHER;
import static io.github.sirschrolli.kingdomsatwar.kitchen.Dish.World.OVERWORLD;
import static io.github.sirschrolli.kingdomsatwar.kitchen.Dish.World.SEA;
import static io.github.sirschrolli.kingdomsatwar.kitchen.Dish.World.SHADOW;

import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.EndBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.Minerals;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Pantry;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowItems;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jspecify.annotations.Nullable;

/**
 * Die Gerichte der großen Küche: einundsechzig seit 1.0 Beta 9 – aus der Oberwelt, dem Nether, End und Leere, der Schattenwelt,
 * dem Feenreich, dem Urmeer und dem Abgrund, dazu das Königliche Fischfestmahl aus einem legendären Fisch –, und seit 1.0 Beta 10
 * fünfzig weitere aus den neuen Pflanzen der Welten, mit Süßem und Getränken in Flaschen. Am Küchenherd entstehen Suppen, Eintöpfe,
 * Pfannengerichte, Tee und Punsch, im Backofen Brot, Kuchen, Braten und Aufläufe, am Schneidebrett Salate, Sushi, kalte Platten und
 * Säfte. Fischgerichte verlangen einen Fisch einer {@link FishGroup Gruppe} – welchen genau, wählt man am Herd.
 */
public final class Dishes {
    private static final Map<String, Dish> BY_ID = new LinkedHashMap<>();
    private static final List<Dish> ALL = new ArrayList<>();

    private Dishes() {}

    /** Lädt die Klasse, damit sich die Gerichte anmelden, bevor die Register gefüllt werden. */
    public static void init() {}

    // =====================================================================================
    // Oberwelt: Fisch
    // =====================================================================================

    public static final Dish RIVER_FISH_SOUP = stove("river_fish_soup", OVERWORLD, STIR).fish(FishGroup.FRESHWATER).need(v(Items.POTATO))
            .need(ModItems.ONION).bowls(2).food(8, 0.8f).effect(MobEffects.REGENERATION, 8, 0).add();
    public static final Dish FISH_MEUNIERE = stove("fish_meuniere", OVERWORLD, FLIP).fish(FishGroup.FRESHWATER).need(Cuisine.FLOUR)
            .need(Minerals.SALT).food(9, 0.9f).effect(MobEffects.SPEED, 90, 0).add();
    public static final Dish SALT_CRUSTED_FISH = oven("salt_crusted_fish", OVERWORLD, HEAT).fish(FishGroup.SEA).need(Minerals.SALT, 2)
            .need(eggs()).food(10, 1.0f).effect(MobEffects.LUCK, 180, 0).add();
    public static final Dish SEAFOOD_STEW = stove("seafood_stew", OVERWORLD, STIR).fish(FishGroup.SHELLFISH).need(ModItems.TOMATO)
            .need(ModItems.GARLIC).bowls(2).food(10, 0.8f).effect(MobEffects.DOLPHINS_GRACE, 60, 0).effect(MobEffects.WATER_BREATHING, 90, 0).add();
    public static final Dish MUSSELS_IN_WINE = stove("mussels_in_wine", OVERWORLD, STIR).fish(FishGroup.SHELLFISH).need(ModItems.WINE)
            .need(ModItems.GARLIC).bowls(1).food(9, 0.8f).effect(MobEffects.LUCK, 120, 0).effect(MobEffects.REGENERATION, 6, 0).add();
    public static final Dish SEAFOOD_SKEWER = stove("seafood_skewer", OVERWORLD, FLIP).fish(FishGroup.SHELLFISH).need(ModItems.GARLIC)
            .sticks(2).food(6, 0.7f).effect(MobEffects.SPEED, 45, 0).add();
    public static final Dish SUSHI_PLATTER = board("sushi_platter", OVERWORLD).fish(FishGroup.SEA).need(Cuisine.RICE, 2).need(v(Items.DRIED_KELP), 2)
            .food(12, 0.9f).effect(MobEffects.WATER_BREATHING, 120, 0).effect(MobEffects.DOLPHINS_GRACE, 45, 0).add();
    public static final Dish DEEP_SEA_GLOW_SOUP = stove("deep_sea_glow_soup", OVERWORLD, STIR, HEAT).fish(FishGroup.DEEP).need(v(Items.GLOW_BERRIES))
            .need(v(Items.KELP)).bowls(1).food(10, 0.8f).effect(MobEffects.NIGHT_VISION, 240, 0).effect(MobEffects.CONDUIT_POWER, 30, 0).add();
    public static final Dish CAVE_FISH_PAN = stove("cave_fish_pan", OVERWORLD, FLIP).fish(FishGroup.CAVE).need(v(Items.BROWN_MUSHROOM))
            .need(ModItems.ONION).food(9, 0.8f).effect(MobEffects.HASTE, 120, 0).effect(MobEffects.NIGHT_VISION, 60, 0).add();
    public static final Dish FISH_CAKES = stove("fish_cakes", OVERWORLD, FLIP).fish(FishGroup.ANY).need(eggs()).need(v(Items.BREAD))
            .portions(3).food(5, 0.7f).add();
    public static final Dish SMOKED_FISH_SALAD = board("smoked_fish_salad", OVERWORLD).need(Pantry.SMOKED_FISH).need(ModItems.CABBAGE)
            .need(ModItems.ONION).bowls(1).food(9, 0.8f).effect(MobEffects.ABSORPTION, 60, 0).add();
    public static final Dish FISH_PIE = oven("fish_pie", OVERWORLD, HEAT).fish(FishGroup.SEA).need(v(Items.POTATO), 2).need(Cuisine.FLOUR)
            .need(eggs()).portions(2).food(9, 0.8f).effect(MobEffects.RESISTANCE, 45, 0).add();
    public static final Dish PICKLED_FISH = board("pickled_fish", OVERWORLD).fish(FishGroup.SEA).need(Pantry.VINEGAR).need(ModItems.ONION)
            .portions(2).food(6, 0.6f).effect(MobEffects.WATER_BREATHING, 60, 0).add();

    // =====================================================================================
    // Oberwelt: Fleisch, Gemüse, Gebäck
    // =====================================================================================

    public static final Dish GOULASH = stove("goulash", OVERWORLD, STIR).need(v(Items.BEEF), 2).need(ModItems.ONION, 2).need(ModItems.TOMATO)
            .bowls(2).food(11, 0.9f).effect(MobEffects.STRENGTH, 60, 0).add();
    public static final Dish POTATO_SOUP = stove("potato_soup", OVERWORLD, STIR).need(v(Items.POTATO), 2).need(v(Items.CARROT))
            .need(ModItems.ONION).bowls(2).food(8, 0.7f).effect(MobEffects.REGENERATION, 6, 0).add();
    public static final Dish ONION_SOUP = stove("onion_soup", OVERWORLD, STIR, HEAT).need(ModItems.ONION, 3).need(Cuisine.CHEESE).need(v(Items.BREAD))
            .bowls(1).food(9, 0.8f).effect(MobEffects.RESISTANCE, 60, 0).add();
    public static final Dish FRIED_POTATOES = stove("fried_potatoes", OVERWORLD, FLIP).need(v(Items.POTATO), 2).need(ModItems.ONION)
            .need(v(Items.PORKCHOP)).portions(2).food(8, 0.8f).effect(MobEffects.HASTE, 60, 0).add();
    public static final Dish SCHNITZEL = stove("schnitzel", OVERWORLD, FLIP).need(v(Items.PORKCHOP)).need(eggs()).need(v(Items.BREAD))
            .food(10, 0.9f).effect(MobEffects.STRENGTH, 45, 0).add();
    public static final Dish PANCAKES = stove("pancakes", OVERWORLD, STIR, FLIP).need(Cuisine.FLOUR).need(eggs()).need(v(Items.MILK_BUCKET))
            .need(v(Items.SUGAR)).portions(3).food(5, 0.6f).effect(MobEffects.SPEED, 30, 0).add();
    public static final Dish VENISON_RAGOUT = stove("venison_ragout", OVERWORLD, STIR).need(ModItems.VENISON, 2).need(ModItems.ONION)
            .need(mushrooms()).need(ModItems.WINE).bowls(2).food(12, 0.9f).effect(MobEffects.STRENGTH, 90, 0).add();
    public static final Dish TRUFFLE_RISOTTO = stove("truffle_risotto", OVERWORLD, STIR).need(Cuisine.RICE, 2).need(Legends.TRUFFLE)
            .need(Cuisine.CHEESE).need(mushrooms()).bowls(1).food(12, 1.0f).effect(MobEffects.LUCK, 180, 0).effect(MobEffects.ABSORPTION, 60, 0).add();
    public static final Dish CABBAGE_ROLLS = oven("cabbage_rolls", OVERWORLD, HEAT).need(ModItems.CABBAGE).need(v(Items.PORKCHOP))
            .need(ModItems.ONION).need(Cuisine.RICE).portions(3).food(6, 0.8f).effect(MobEffects.HEALTH_BOOST, 120, 0).add();
    public static final Dish ROAST_CHICKEN = oven("roast_chicken", OVERWORLD, HEAT).need(v(Items.CHICKEN)).need(ModItems.GARLIC)
            .need(v(Items.POTATO)).portions(2).food(9, 0.9f).effect(MobEffects.REGENERATION, 10, 0).add();
    public static final Dish ROAST_PORK = oven("roast_pork", OVERWORLD, HEAT).need(v(Items.PORKCHOP), 2).need(ModItems.ONION).need(ModItems.ALE)
            .portions(2).food(11, 0.9f).effect(MobEffects.RESISTANCE, 90, 0).add();
    public static final Dish FARMHOUSE_BREAD = oven("farmhouse_bread", OVERWORLD, STIR, HEAT).need(Cuisine.FLOUR, 2).need(Minerals.SALT)
            .portions(3).food(6, 0.8f).add();
    public static final Dish ONION_TART = oven("onion_tart", OVERWORLD, HEAT).need(Cuisine.FLOUR).need(ModItems.ONION, 2).need(eggs())
            .portions(2).food(8, 0.7f).effect(MobEffects.ABSORPTION, 60, 0).add();
    public static final Dish APPLE_STRUDEL = oven("apple_strudel", OVERWORLD, HEAT).need(v(Items.APPLE), 2).need(Cuisine.FLOUR).need(v(Items.SUGAR))
            .portions(2).food(7, 0.6f).effect(MobEffects.SPEED, 60, 0).add();
    public static final Dish CHEESECAKE = oven("cheesecake", OVERWORLD, STIR, HEAT).need(Cuisine.CHEESE, 2).need(eggs()).need(v(Items.SUGAR))
            .need(Cuisine.FLOUR).portions(2).food(7, 0.7f).effect(MobEffects.ABSORPTION, 90, 0).add();
    public static final Dish HONEY_CAKE = oven("honey_cake", OVERWORLD, STIR, HEAT).need(v(Items.HONEY_BOTTLE)).need(Cuisine.FLOUR).need(eggs())
            .portions(2).food(6, 0.6f).effect(MobEffects.REGENERATION, 8, 0).add();
    public static final Dish FARMERS_SALAD = board("farmers_salad", OVERWORLD).need(ModItems.CABBAGE).need(ModItems.TOMATO).need(ModItems.ONION)
            .need(Cuisine.CHEESE).bowls(1).food(7, 0.6f).effect(MobEffects.HASTE, 90, 0).add();
    public static final Dish BREAD_PLATTER = board("bread_platter", OVERWORLD).need(v(Items.BREAD)).need(Cuisine.CHEESE).need(Pantry.SMOKED_HAM)
            .food(13, 0.9f).add();
    public static final Dish FRUIT_SALAD = board("fruit_salad", OVERWORLD).need(v(Items.APPLE)).need(v(Items.MELON_SLICE)).need(v(Items.SWEET_BERRIES))
            .need(ModItems.GRAPES).bowls(1).food(6, 0.6f).effect(MobEffects.SPEED, 45, 0).effect(MobEffects.JUMP_BOOST, 45, 0).add();

    // =====================================================================================
    // Nether
    // =====================================================================================

    public static final Dish EMBER_FISH_STEW = stove("ember_fish_stew", NETHER, STIR, HEAT).fish(FishGroup.LAVA).need(Cuisine.EMBER_PEPPER)
            .need(ModItems.TOMATO).bowls(1).food(10, 0.8f).effect(MobEffects.FIRE_RESISTANCE, 120, 0).effect(MobEffects.STRENGTH, 30, 0).add();
    public static final Dish GRILLED_LAVA_FISH = stove("grilled_lava_fish", NETHER, FLIP).fish(FishGroup.LAVA).need(Cuisine.EMBER_PEPPER)
            .food(9, 0.8f).effect(MobEffects.FIRE_RESISTANCE, 90, 0).add();
    public static final Dish NETHER_FUNGUS_PAN = stove("nether_fungus_pan", NETHER, FLIP).need(v(Items.CRIMSON_FUNGUS)).need(v(Items.WARPED_FUNGUS))
            .need(v(Items.PORKCHOP)).food(9, 0.8f).effect(MobEffects.STRENGTH, 45, 0).add();
    public static final Dish EMBER_BREAD = oven("ember_bread", NETHER, HEAT).need(Cuisine.FLOUR, 2).need(Cuisine.EMBER_PEPPER).need(v(Items.BLAZE_POWDER))
            .portions(2).food(6, 0.7f).effect(MobEffects.FIRE_RESISTANCE, 60, 0).add();
    public static final Dish FIRE_FISH_TARTARE = board("fire_fish_tartare", NETHER).fish(FishGroup.LAVA).need(Cuisine.EMBER_PEPPER).need(ModItems.ONION)
            .food(7, 0.7f).effect(MobEffects.STRENGTH, 60, 0).effect(MobEffects.FIRE_RESISTANCE, 30, 0).add();

    // =====================================================================================
    // End und Leere
    // =====================================================================================

    public static final Dish STAR_SUSHI = board("star_sushi", END).fish(FishGroup.END).need(Cuisine.RICE).need(Cuisine.STARFRUIT).portions(2)
            .food(6, 0.7f).effect(MobEffects.NIGHT_VISION, 120, 0).effect(MobEffects.SPEED, 30, 0).add();
    public static final Dish CHORUS_GRATIN = oven("chorus_gratin", END, HEAT).need(v(Items.CHORUS_FRUIT), 2).need(Cuisine.CHEESE).need(v(Items.POTATO))
            .portions(2).food(8, 0.7f).effect(MobEffects.SLOW_FALLING, 120, 0).add();
    public static final Dish FLOAT_BERRY_COMPOTE = stove("float_berry_compote", END, STIR).need(Cuisine.FLOAT_BERRIES, 3).need(v(Items.SUGAR))
            .bowls(1).food(6, 0.6f).effect(MobEffects.JUMP_BOOST, 90, 0).effect(MobEffects.SLOW_FALLING, 60, 0).add();
    public static final Dish STARFRUIT_SALAD = board("starfruit_salad", END).need(Cuisine.STARFRUIT, 2).need(Cuisine.FLOAT_BERRIES).bowls(1)
            .food(6, 0.6f).effect(MobEffects.SPEED, 90, 0).add();
    public static final Dish VOID_FISH_PAN = stove("void_fish_pan", END, FLIP).fish(FishGroup.END).need(EndBlocks.ENDER_SHROOM).food(9, 0.8f)
            .effect(MobEffects.RESISTANCE, 45, 0).effect(MobEffects.SLOW_FALLING, 45, 0).add();
    public static final Dish ENDER_SHROOM_SOUP = stove("ender_shroom_soup", END, STIR).need(EndBlocks.ENDER_SHROOM, 2).need(v(Items.CHORUS_FRUIT))
            .bowls(1).food(8, 0.7f).effect(MobEffects.NIGHT_VISION, 90, 0).effect(MobEffects.SLOW_FALLING, 60, 0).add();

    // =====================================================================================
    // Schattenwelt
    // =====================================================================================

    public static final Dish SHADOW_FISH_STEW = stove("shadow_fish_stew", SHADOW, STIR).fish(FishGroup.SHADOW).need(Cuisine.SHADOW_TUBER)
            .need(ShadowItems.DUSKGRAIN).bowls(1).food(10, 0.8f).effect(MobEffects.NIGHT_VISION, 240, 0).effect(MobEffects.RESISTANCE, 30, 0).add();
    public static final Dish SOUL_BERRY_PANCAKES = stove("soul_berry_pancakes", SHADOW, STIR, FLIP).need(ShadowItems.SOUL_BERRIES, 2)
            .need(ShadowItems.DUSKGRAIN).need(eggs()).portions(2).food(6, 0.6f).effect(MobEffects.NIGHT_VISION, 180, 0).add();
    public static final Dish TUBER_GRATIN = oven("tuber_gratin", SHADOW, HEAT).need(Cuisine.SHADOW_TUBER, 2).need(Cuisine.CHEESE).portions(2)
            .food(9, 0.8f).effect(MobEffects.RESISTANCE, 60, 0).add();
    public static final Dish SHADOW_FISH_CARPACCIO = board("shadow_fish_carpaccio", SHADOW).fish(FishGroup.SHADOW).need(ShadowItems.SOUL_BERRIES)
            .need(Minerals.SALT).food(6, 0.7f).effect(MobEffects.INVISIBILITY, 30, 0).effect(MobEffects.NIGHT_VISION, 60, 0).add();

    // =====================================================================================
    // Feenreich
    // =====================================================================================

    public static final Dish FAE_FISH_BLOSSOM_BUTTER = stove("fae_fish_blossom_butter", FAE, FLIP).fish(FishGroup.FAE).need(FaeBlocks.MOONBELL)
            .need(FaeBlocks.FAE_DUST).food(9, 0.8f).effect(MobEffects.REGENERATION, 12, 0).effect(MobEffects.LUCK, 120, 0).add();
    public static final Dish FAE_BERRY_COLD_SOUP = board("fae_berry_cold_soup", FAE).need(Cuisine.FAE_BERRIES, 3).need(v(Items.SUGAR)).bowls(1)
            .food(6, 0.6f).effect(MobEffects.REGENERATION, 8, 0).effect(MobEffects.SPEED, 60, 0).add();
    public static final Dish MOON_CAKE = oven("moon_cake", FAE, STIR, HEAT).need(FaeBlocks.MOONBELL).need(Cuisine.FAE_BERRIES, 2).need(Cuisine.FLOUR)
            .need(eggs()).need(v(Items.SUGAR)).portions(2).food(7, 0.7f).effect(MobEffects.LUCK, 180, 0).effect(MobEffects.JUMP_BOOST, 60, 0).add();
    public static final Dish BLOSSOM_SALAD = board("blossom_salad", FAE).need(FaeBlocks.FAE_ROSE).need(FaeBlocks.LANTERN_MUSHROOM)
            .need(Cuisine.FAE_BERRIES).bowls(1).food(6, 0.7f).effect(MobEffects.LUCK, 120, 0).effect(MobEffects.HASTE, 60, 0).add();
    public static final Dish FAE_FISH_PIE = oven("fae_fish_pie", FAE, HEAT).fish(FishGroup.FAE).need(Cuisine.FLOUR).need(FaeBlocks.FAE_DUST)
            .portions(2).food(8, 0.7f).effect(MobEffects.JUMP_BOOST, 90, 0).effect(MobEffects.REGENERATION, 6, 0).add();

    // =====================================================================================
    // Urmeer
    // =====================================================================================

    public static final Dish PRIMAL_FISH_POT = stove("primal_fish_pot", SEA, STIR).fish(FishGroup.PRIMAL).need(SeaBlocks.GIANT_KELP)
            .need(Cuisine.SEA_GRAPES).bowls(2).food(10, 0.8f).effect(MobEffects.WATER_BREATHING, 180, 0).effect(MobEffects.DOLPHINS_GRACE, 60, 0).add();
    public static final Dish CRAB_CAKES = stove("crab_cakes", SEA, FLIP).need(SeaBlocks.CRAB_MEAT).need(eggs()).need(Cuisine.FLOUR).portions(3)
            .food(5, 0.7f).effect(MobEffects.RESISTANCE, 30, 0).add();
    public static final Dish PRIMAL_SASHIMI = board("primal_sashimi", SEA).fish(FishGroup.PRIMAL).need(Cuisine.SEA_GRAPES).food(7, 0.8f)
            .effect(MobEffects.WATER_BREATHING, 120, 0).effect(MobEffects.DOLPHINS_GRACE, 90, 0).add();
    public static final Dish PRIMAL_PAELLA = stove("primal_paella", SEA, STIR, HEAT).fish(FishGroup.SHELLFISH).fish(FishGroup.PRIMAL)
            .need(Cuisine.RICE, 2).need(ModItems.TOMATO).portions(2).food(11, 0.9f).effect(MobEffects.DOLPHINS_GRACE, 120, 0)
            .effect(MobEffects.LUCK, 60, 0).add();
    public static final Dish KELP_WRAPS = board("kelp_wraps", SEA).need(SeaBlocks.GIANT_KELP).need(Cuisine.RICE).need(SeaBlocks.CRAB_MEAT)
            .portions(2).food(6, 0.7f).effect(MobEffects.WATER_BREATHING, 90, 0).add();

    // =====================================================================================
    // Abgrund
    // =====================================================================================

    public static final Dish ABYSS_FISH_RAGOUT = stove("abyss_fish_ragout", ABYSS, STIR).fish(FishGroup.ABYSS).need(Cuisine.CHAOS_BEANS)
            .need(ModItems.ONION).bowls(1).food(11, 0.9f).effect(MobEffects.STRENGTH, 60, 0).effect(MobEffects.RESISTANCE, 60, 0).add();
    public static final Dish FRIED_ABYSS_FISH = stove("fried_abyss_fish", ABYSS, FLIP).fish(FishGroup.ABYSS).need(Cuisine.FLOUR).need(Minerals.SALT)
            .food(9, 0.8f).effect(MobEffects.SLOW_FALLING, 90, 0).effect(MobEffects.RESISTANCE, 30, 0).add();
    public static final Dish CHAOS_BEAN_BAKE = oven("chaos_bean_bake", ABYSS, HEAT).need(Cuisine.CHAOS_BEANS, 2).need(Cuisine.CHEESE)
            .need(v(Items.POTATO)).portions(2).food(9, 0.8f).effect(MobEffects.SPEED, 60, 0).effect(MobEffects.HASTE, 60, 0).add();

    // =====================================================================================
    // Noch mehr Essen (1.0 Beta 10): fünfzig Gerichte, Süßes und Getränke aus den neuen Pflanzen der Welten – je Welt vier oder
    // fünf Gerichte und drei Süßes oder Getränke. Getränke kommen in Glasflaschen (die Flasche bleibt).
    // =====================================================================================

    // ---------------------------------------------------------------- Oberwelt: Erdbeeren und Minze

    public static final Dish ROAST_LAMB_MINT = oven("roast_lamb_mint", OVERWORLD, HEAT).need(v(Items.MUTTON), 2).need(Cuisine.MINT)
            .need(ModItems.GARLIC).need(v(Items.POTATO), 2).portions(2).food(11, 0.9f).effect(MobEffects.STRENGTH, 60, 0).add();
    public static final Dish HERB_QUARK_POTATOES = board("herb_quark_potatoes", OVERWORLD).need(v(Items.BAKED_POTATO), 2).need(v(Items.MILK_BUCKET))
            .need(Cuisine.MINT).need(ModItems.ONION).portions(2).food(9, 0.8f).effect(MobEffects.REGENERATION, 8, 0).add();
    public static final Dish BRATWURST_SAUERKRAUT = stove("bratwurst_sauerkraut", OVERWORLD, STIR, FLIP).need(Cuisine.RAW_SAUSAGE, 2)
            .need(ModItems.CABBAGE).need(ModItems.ONION).need(Minerals.SALT).portions(2).food(10, 0.8f).effect(MobEffects.RESISTANCE, 60, 0).add();
    public static final Dish TARTE_FLAMBEE = oven("tarte_flambee", OVERWORLD, HEAT).need(Cuisine.FLOUR).need(ModItems.ONION).need(v(Items.PORKCHOP))
            .need(v(Items.MILK_BUCKET)).portions(3).food(8, 0.7f).effect(MobEffects.HASTE, 60, 0).add();
    public static final Dish STRAWBERRY_CAKE = oven("strawberry_cake", OVERWORLD, STIR, HEAT).need(Cuisine.FLOUR).need(eggs()).need(v(Items.SUGAR), 2)
            .need(Cuisine.STRAWBERRIES, 3).need(v(Items.MILK_BUCKET)).portions(4).food(7, 0.6f).effect(MobEffects.SPEED, 60, 0).add();
    public static final Dish KAISERSCHMARRN = stove("kaiserschmarrn", OVERWORLD, STIR, FLIP).need(eggs()).need(Cuisine.FLOUR).need(v(Items.MILK_BUCKET))
            .need(v(Items.SUGAR)).need(ModItems.GRAPES).portions(2).food(8, 0.7f).effect(MobEffects.ABSORPTION, 60, 0).add();
    public static final Dish MINT_TEA = stove("mint_tea", OVERWORLD, HEAT).need(Cuisine.MINT, 2).need(v(Items.SUGAR)).bottles(2).food(2, 0.3f)
            .effect(MobEffects.HASTE, 90, 0).add();
    public static final Dish STRAWBERRY_MILK = board("strawberry_milk", OVERWORLD).need(v(Items.MILK_BUCKET)).need(Cuisine.STRAWBERRIES, 2)
            .need(v(Items.SUGAR)).bottles(3).food(3, 0.4f).effect(MobEffects.REGENERATION, 6, 0).add();

    // ---------------------------------------------------------------- Nether: Feuerfeigen und Aschenlauch

    public static final Dish HOGLIN_ROAST_FIGS = oven("hoglin_roast_figs", NETHER, HEAT).need(v(Items.PORKCHOP), 2).need(Cuisine.FIRE_FIGS, 2)
            .need(Cuisine.ASH_LEEK).portions(2).food(12, 0.9f).effect(MobEffects.STRENGTH, 45, 0).effect(MobEffects.FIRE_RESISTANCE, 60, 0).add();
    public static final Dish ASH_LEEK_SOUP = stove("ash_leek_soup", NETHER, STIR).need(Cuisine.ASH_LEEK, 2).need(v(Items.POTATO)).bowls(2).food(8, 0.7f)
            .effect(MobEffects.RESISTANCE, 60, 0).add();
    public static final Dish INFERNO_SKEWER = stove("inferno_skewer", NETHER, FLIP).need(v(Items.PORKCHOP)).need(Cuisine.EMBER_PEPPER)
            .need(Cuisine.ASH_LEEK).sticks(2).food(7, 0.7f).effect(MobEffects.FIRE_RESISTANCE, 90, 0).add();
    public static final Dish NETHER_WART_RISOTTO = stove("nether_wart_risotto", NETHER, STIR).need(Cuisine.RICE, 2).need(v(Items.NETHER_WART))
            .need(v(Items.CRIMSON_FUNGUS)).need(Cuisine.ASH_LEEK).bowls(2).food(10, 0.8f).effect(MobEffects.HASTE, 90, 0).add();
    public static final Dish FIRE_FIG_TART = oven("fire_fig_tart", NETHER, HEAT).need(Cuisine.FLOUR).need(v(Items.SUGAR)).need(eggs())
            .need(Cuisine.FIRE_FIGS, 3).portions(3).food(7, 0.6f).effect(MobEffects.FIRE_RESISTANCE, 60, 0).effect(MobEffects.SPEED, 30, 0).add();
    public static final Dish FIG_PUNCH = stove("fig_punch", NETHER, HEAT).need(Cuisine.FIRE_FIGS, 2).need(Cuisine.EMBER_PEPPER).need(v(Items.SUGAR))
            .bottles(2).food(3, 0.4f).effect(MobEffects.FIRE_RESISTANCE, 120, 0).add();
    public static final Dish BLAZE_CARAMELS = stove("blaze_caramels", NETHER, HEAT).need(v(Items.SUGAR), 2).need(v(Items.BLAZE_POWDER))
            .need(v(Items.MILK_BUCKET)).portions(4).food(3, 0.3f).effect(MobEffects.SPEED, 45, 0).add();

    // ---------------------------------------------------------------- End und Leere: Sternanis und Perlzwiebeln

    public static final Dish PEARL_ONION_STEW = stove("pearl_onion_stew", END, STIR).need(Cuisine.PEARL_ONIONS, 3).need(v(Items.BEEF))
            .need(v(Items.CHORUS_FRUIT)).bowls(2).food(10, 0.8f).effect(MobEffects.RESISTANCE, 60, 0).effect(MobEffects.SLOW_FALLING, 30, 0).add();
    public static final Dish GLAZED_PEARL_ONIONS = stove("glazed_pearl_onions", END, FLIP).need(Cuisine.PEARL_ONIONS, 3).need(v(Items.HONEY_BOTTLE))
            .portions(2).food(6, 0.6f).effect(MobEffects.JUMP_BOOST, 60, 0).add();
    public static final Dish STAR_ANISE_CHICKEN = oven("star_anise_chicken", END, HEAT).need(v(Items.CHICKEN)).need(Cuisine.STAR_ANISE)
            .need(v(Items.HONEY_BOTTLE)).need(Cuisine.RICE).portions(2).food(10, 0.9f).effect(MobEffects.NIGHT_VISION, 120, 0)
            .effect(MobEffects.SPEED, 30, 0).add();
    public static final Dish VOID_FISH_CURRY = stove("void_fish_curry", END, STIR, HEAT).fish(FishGroup.END).need(Cuisine.STAR_ANISE).need(Cuisine.RICE)
            .need(Cuisine.EMBER_PEPPER).bowls(2).food(11, 0.9f).effect(MobEffects.SLOW_FALLING, 60, 0).effect(MobEffects.RESISTANCE, 30, 0).add();
    public static final Dish STAR_ANISE_COOKIES = oven("star_anise_cookies", END, HEAT).need(Cuisine.FLOUR).need(v(Items.SUGAR)).need(Cuisine.STAR_ANISE)
            .need(eggs()).portions(6).food(2, 0.3f).add();
    public static final Dish CHORUS_LEMONADE = board("chorus_lemonade", END).need(v(Items.CHORUS_FRUIT), 2).need(v(Items.SUGAR)).bottles(3).food(2, 0.3f)
            .effect(MobEffects.JUMP_BOOST, 90, 0).effect(MobEffects.SLOW_FALLING, 30, 0).add();
    public static final Dish STAR_PUNCH = stove("star_punch", END, HEAT).need(Cuisine.STARFRUIT, 2).need(Cuisine.STAR_ANISE).need(v(Items.SUGAR))
            .bottles(2).food(3, 0.4f).effect(MobEffects.NIGHT_VISION, 180, 0).effect(MobEffects.SPEED, 30, 0).add();

    // ---------------------------------------------------------------- Schattenwelt: Mondkürbis und Schattenpflaumen

    public static final Dish MOON_SQUASH_SOUP = stove("moon_squash_soup", SHADOW, STIR).need(Cuisine.MOON_SQUASH, 2).need(ModItems.ONION)
            .need(v(Items.MILK_BUCKET)).bowls(3).food(8, 0.8f).effect(MobEffects.REGENERATION, 8, 0).effect(MobEffects.NIGHT_VISION, 60, 0).add();
    public static final Dish STUFFED_MOON_SQUASH = oven("stuffed_moon_squash", SHADOW, HEAT).need(Cuisine.MOON_SQUASH).need(Cuisine.RICE)
            .need(Cuisine.SHADOW_TUBER).need(v(Items.MUTTON)).portions(2).food(11, 0.9f).effect(MobEffects.RESISTANCE, 60, 0).add();
    public static final Dish UMBRER_STEW = stove("umbrer_stew", SHADOW, STIR).need(Cuisine.SHADOW_TUBER, 2).need(Cuisine.SHADOW_PLUMS)
            .need(v(Items.MUTTON)).need(ShadowItems.DUSKGRAIN).bowls(2).food(11, 0.9f).effect(MobEffects.STRENGTH, 45, 0)
            .effect(MobEffects.NIGHT_VISION, 90, 0).add();
    public static final Dish DUSKGRAIN_FLATBREAD = oven("duskgrain_flatbread", SHADOW, HEAT).need(ShadowItems.DUSKGRAIN, 2).need(Cuisine.MOON_SQUASH)
            .need(Minerals.SALT).portions(3).food(6, 0.7f).effect(MobEffects.HASTE, 60, 0).add();
    public static final Dish SHADOW_PLUM_DUMPLINGS = stove("shadow_plum_dumplings", SHADOW, STIR).need(Cuisine.SHADOW_TUBER, 2)
            .need(Cuisine.SHADOW_PLUMS, 2).need(v(Items.SUGAR)).portions(3).food(7, 0.7f).effect(MobEffects.NIGHT_VISION, 120, 0).add();
    public static final Dish SHADOW_PLUM_CAKE = oven("shadow_plum_cake", SHADOW, HEAT).need(Cuisine.FLOUR).need(v(Items.SUGAR)).need(eggs())
            .need(Cuisine.SHADOW_PLUMS, 3).portions(4).food(7, 0.6f).effect(MobEffects.ABSORPTION, 60, 0).add();
    public static final Dish SHADOW_TEA = stove("shadow_tea", SHADOW, HEAT).need(ShadowItems.SOUL_BERRIES, 2).need(Cuisine.SHADOW_PLUMS)
            .need(v(Items.SUGAR)).bottles(2).food(2, 0.3f).effect(MobEffects.INVISIBILITY, 30, 0).effect(MobEffects.NIGHT_VISION, 60, 0).add();

    // ---------------------------------------------------------------- Feenreich: Feenmandeln und Zuckerpilze

    public static final Dish ALMOND_CRUSTED_FAE_FISH = oven("almond_crusted_fae_fish", FAE, HEAT).fish(FishGroup.FAE).need(Cuisine.FAE_ALMONDS, 2)
            .need(v(Items.BREAD)).portions(2).food(10, 0.9f).effect(MobEffects.LUCK, 120, 0).effect(MobEffects.REGENERATION, 6, 0).add();
    public static final Dish SUGAR_CAP_OMELETTE = stove("sugar_cap_omelette", FAE, FLIP).need(eggs(), 2).need(Cuisine.SUGAR_CAPS, 2)
            .need(v(Items.MILK_BUCKET)).portions(2).food(8, 0.8f).effect(MobEffects.JUMP_BOOST, 60, 0).add();
    public static final Dish FAE_GARDEN_SKEWER = stove("fae_garden_skewer", FAE, FLIP).need(Cuisine.SUGAR_CAPS).need(v(Items.CARROT))
            .need(Cuisine.FAE_ALMONDS).sticks(2).food(6, 0.7f).effect(MobEffects.SPEED, 60, 0).add();
    public static final Dish SUGAR_CAP_SOUP = stove("sugar_cap_soup", FAE, STIR).need(Cuisine.SUGAR_CAPS, 2).need(v(Items.BROWN_MUSHROOM))
            .need(v(Items.MILK_BUCKET)).bowls(2).food(8, 0.8f).effect(MobEffects.REGENERATION, 8, 0).effect(MobEffects.LUCK, 60, 0).add();
    public static final Dish MARZIPAN = board("marzipan", FAE).need(Cuisine.FAE_ALMONDS, 3).need(v(Items.SUGAR), 2).portions(4).food(3, 0.4f)
            .effect(MobEffects.LUCK, 90, 0).add();
    public static final Dish ALMOND_MILK = board("almond_milk", FAE).need(Cuisine.FAE_ALMONDS, 2).need(v(Items.SUGAR)).bottles(2).food(2, 0.3f)
            .effect(MobEffects.REGENERATION, 6, 0).add();
    public static final Dish SUGAR_CAP_GUGELHUPF = oven("sugar_cap_gugelhupf", FAE, STIR, HEAT).need(Cuisine.FLOUR).need(eggs()).need(v(Items.SUGAR))
            .need(Cuisine.SUGAR_CAPS, 2).portions(4).food(7, 0.6f).effect(MobEffects.JUMP_BOOST, 90, 0).effect(MobEffects.SLOW_FALLING, 30, 0).add();

    // ---------------------------------------------------------------- Urmeer: Meersalat und Meerspargel

    public static final Dish KELP_SOUP = stove("kelp_soup", SEA, STIR).fish(FishGroup.PRIMAL).need(Cuisine.SEA_LETTUCE, 2).need(v(Items.DRIED_KELP))
            .bowls(2).food(9, 0.8f).effect(MobEffects.WATER_BREATHING, 120, 0).effect(MobEffects.DOLPHINS_GRACE, 30, 0).add();
    public static final Dish SHELLFISH_SEA_ASPARAGUS = stove("shellfish_sea_asparagus", SEA, FLIP).fish(FishGroup.SHELLFISH).need(Cuisine.SEA_ASPARAGUS, 2)
            .need(ModItems.GARLIC).food(11, 1.0f).effect(MobEffects.LUCK, 120, 0).effect(MobEffects.RESISTANCE, 30, 0).add();
    public static final Dish FISH_IN_SEA_LETTUCE = oven("fish_in_sea_lettuce", SEA, HEAT).fish(FishGroup.PRIMAL).need(Cuisine.SEA_LETTUCE, 2)
            .need(Cuisine.SEA_ASPARAGUS).food(10, 0.9f).effect(MobEffects.WATER_BREATHING, 90, 0).effect(MobEffects.REGENERATION, 6, 0).add();
    public static final Dish CRAB_SALAD = board("crab_salad", SEA).need(SeaBlocks.CRAB_MEAT).need(Cuisine.SEA_ASPARAGUS).need(eggs()).bowls(1)
            .food(8, 0.8f).effect(MobEffects.DOLPHINS_GRACE, 60, 0).add();
    public static final Dish PEARL_PUDDING = stove("pearl_pudding", SEA, STIR).need(v(Items.MILK_BUCKET)).need(v(Items.SUGAR)).need(Cuisine.SEA_GRAPES, 2)
            .bowls(2).food(6, 0.6f).effect(MobEffects.WATER_BREATHING, 90, 0).add();
    public static final Dish SEA_SALT_CARAMELS = stove("sea_salt_caramels", SEA, HEAT).need(v(Items.SUGAR), 2).need(v(Items.MILK_BUCKET))
            .need(Minerals.SALT).portions(4).food(3, 0.3f).effect(MobEffects.SPEED, 30, 0).add();
    public static final Dish KELP_TEA = stove("kelp_tea", SEA, HEAT).need(v(Items.DRIED_KELP), 2).need(Cuisine.SEA_LETTUCE).bottles(2).food(2, 0.3f)
            .effect(MobEffects.DOLPHINS_GRACE, 90, 0).effect(MobEffects.WATER_BREATHING, 60, 0).add();

    // ---------------------------------------------------------------- Abgrund: Wirrwurz und Glimmbirnen

    public static final Dish TANGLEROOT_STEW = stove("tangleroot_stew", ABYSS, STIR).need(Cuisine.TANGLEROOT, 2).need(v(Items.MUTTON))
            .need(Cuisine.CHAOS_BEANS).bowls(2).food(10, 0.8f).effect(MobEffects.RESISTANCE, 60, 0).effect(MobEffects.STRENGTH, 30, 0).add();
    public static final Dish ROOT_BREAD = oven("root_bread", ABYSS, HEAT).need(Cuisine.FLOUR, 2).need(Cuisine.TANGLEROOT).need(Minerals.SALT)
            .portions(3).food(6, 0.8f).add();
    public static final Dish PEARS_BEANS_BACON = stove("pears_beans_bacon", ABYSS, STIR).need(Cuisine.GLOW_PEARS).need(Cuisine.CHAOS_BEANS)
            .need(v(Items.PORKCHOP)).bowls(2).food(11, 0.9f).effect(MobEffects.STRENGTH, 45, 0).effect(MobEffects.NIGHT_VISION, 60, 0).add();
    public static final Dish ABYSS_FISH_TANGLEROOT = oven("abyss_fish_tangleroot", ABYSS, HEAT).fish(FishGroup.ABYSS).need(Cuisine.TANGLEROOT, 2)
            .need(ModItems.GARLIC).food(10, 0.9f).effect(MobEffects.SLOW_FALLING, 60, 0).effect(MobEffects.RESISTANCE, 45, 0).add();
    public static final Dish PEAR_HELENE = stove("pear_helene", ABYSS, STIR).need(Cuisine.GLOW_PEARS, 2).need(v(Items.COCOA_BEANS)).need(v(Items.SUGAR))
            .need(v(Items.MILK_BUCKET)).bowls(2).food(6, 0.6f).effect(MobEffects.NIGHT_VISION, 120, 0).effect(MobEffects.REGENERATION, 5, 0).add();
    public static final Dish GLOW_PEAR_JUICE = board("glow_pear_juice", ABYSS).need(Cuisine.GLOW_PEARS, 3).bottles(2).food(3, 0.4f)
            .effect(MobEffects.NIGHT_VISION, 180, 0).effect(MobEffects.SPEED, 30, 0).add();
    public static final Dish TANGLEROOT_CAKE = oven("tangleroot_cake", ABYSS, HEAT).need(Cuisine.FLOUR).need(v(Items.SUGAR)).need(eggs())
            .need(Cuisine.TANGLEROOT, 2).need(Cuisine.FAE_ALMONDS).portions(4).food(7, 0.6f).effect(MobEffects.HASTE, 60, 0).add();

    // =====================================================================================
    // Die Legende
    // =====================================================================================

    /** Das Königliche Fischfestmahl: aus einem legendären Fisch, mit Trüffel und Wein – vier Portionen für die ganze Tafel. */
    public static final Dish ROYAL_FISH_FEAST = oven("royal_fish_feast", LEGEND, STIR, HEAT).fish(FishGroup.LEGENDARY).need(Legends.TRUFFLE)
            .need(ModItems.WINE).need(v(Items.POTATO), 2).portions(4).food(14, 1.2f).rarity(Rarity.RARE).effect(MobEffects.REGENERATION, 20, 1)
            .effect(MobEffects.ABSORPTION, 120, 1).effect(MobEffects.LUCK, 300, 0).add();

    // =====================================================================================
    // Abfragen
    // =====================================================================================

    /** Alle Gerichte in der Reihenfolge der Küche. */
    public static List<Dish> all() {
        return Collections.unmodifiableList(ALL);
    }

    public static @Nullable Dish byId(String id) {
        return BY_ID.get(id);
    }

    /** Die Gerichte einer Kochstelle (in der Reihenfolge der Welten). */
    public static List<Dish> of(Station station) {
        List<Dish> list = new ArrayList<>();
        for (Dish.World world : Dish.World.values()) {
            for (Dish dish : ALL) {
                if (dish.station() == station && dish.world() == world) {
                    list.add(dish);
                }
            }
        }
        return list;
    }

    /** Das Gericht zu einem Gegenstand (oder nichts). */
    public static @Nullable Dish of(Item item) {
        return item instanceof DishItem dish ? dish.dish() : null;
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static Supplier<ItemLike> v(Item item) {
        return () -> item;
    }

    /** Ein Ei – weiß, blau oder braun. */
    private static List<Supplier<? extends ItemLike>> eggs() {
        return List.of(v(Items.EGG), v(Items.BROWN_EGG), v(Items.BLUE_EGG));
    }

    /** Ein Pilz – braun oder rot. */
    private static List<Supplier<? extends ItemLike>> mushrooms() {
        return List.of(v(Items.BROWN_MUSHROOM), v(Items.RED_MUSHROOM));
    }

    private static Builder stove(String id, Dish.World world, CookGame... games) {
        return new Builder(id, world, Station.STOVE, games);
    }

    private static Builder oven(String id, Dish.World world, CookGame... games) {
        return new Builder(id, world, Station.OVEN, games);
    }

    /** Am Schneidebrett gibt es nur ein Spiel: Schneiden und Würzen. */
    private static Builder board(String id, Dish.World world) {
        return new Builder(id, world, Station.BOARD, new CookGame[] {CHOP});
    }

    private static final class Builder {
        private final String id;
        private final Dish.World world;
        private final Station station;
        private final List<CookGame> games;
        private final List<Dish.Need> needs = new ArrayList<>();
        private final List<Dish.Effect> effects = new ArrayList<>();
        private int portions = 1;
        private Dish.Vessel vessel = Dish.Vessel.NONE;
        private int nutrition;
        private float saturation;
        private Rarity rarity = Rarity.COMMON;

        Builder(String id, Dish.World world, Station station, CookGame[] games) {
            this.id = id;
            this.world = world;
            this.station = station;
            this.games = List.of(games);
        }

        Builder need(Supplier<? extends ItemLike> item) {
            return this.need(item, 1);
        }

        Builder need(Supplier<? extends ItemLike> item, int count) {
            this.needs.add(new Dish.Need(List.of(item), null, count));
            return this;
        }

        Builder need(List<Supplier<? extends ItemLike>> anyOf) {
            return this.need(anyOf, 1);
        }

        Builder need(List<Supplier<? extends ItemLike>> anyOf, int count) {
            this.needs.add(new Dish.Need(anyOf, null, count));
            return this;
        }

        Builder fish(FishGroup group) {
            this.needs.add(new Dish.Need(List.of(), group, 1));
            return this;
        }

        Builder portions(int portions) {
            this.portions = portions;
            return this;
        }

        /** In der Schüssel: so viele Portionen, so viele Schüsseln. */
        Builder bowls(int portions) {
            this.portions = portions;
            this.vessel = Dish.Vessel.BOWL;
            return this;
        }

        /** Am Spieß: so viele Portionen, so viele Stöcke. */
        Builder sticks(int portions) {
            this.portions = portions;
            this.vessel = Dish.Vessel.STICK;
            return this;
        }

        /** In der Flasche (ein Getränk): so viele Portionen, so viele Glasflaschen. */
        Builder bottles(int portions) {
            this.portions = portions;
            this.vessel = Dish.Vessel.BOTTLE;
            return this;
        }

        Builder food(int nutrition, float saturation) {
            this.nutrition = nutrition;
            this.saturation = saturation;
            return this;
        }

        Builder effect(Holder<MobEffect> effect, int seconds, int amplifier) {
            this.effects.add(new Dish.Effect(effect, seconds, amplifier));
            return this;
        }

        Builder rarity(Rarity rarity) {
            this.rarity = rarity;
            return this;
        }

        Dish add() {
            List<Dish.Need> all = new ArrayList<>(this.needs);
            if (this.vessel == Dish.Vessel.BOWL) {
                all.add(new Dish.Need(List.of(v(Items.BOWL)), null, this.portions));
            } else if (this.vessel == Dish.Vessel.STICK) {
                all.add(new Dish.Need(List.of(v(Items.STICK)), null, this.portions));
            } else if (this.vessel == Dish.Vessel.BOTTLE) {
                all.add(new Dish.Need(List.of(v(Items.GLASS_BOTTLE)), null, this.portions));
            }
            Dish dish = new Dish(this.id, this.world, this.station, this.games, all, this.portions, this.vessel, this.nutrition, this.saturation,
                    this.effects);
            Rarity rarity = this.rarity;
            DeferredItem<DishItem> item = ModItems.ITEMS.registerItem(this.id, p -> new DishItem(dish, p), () -> {
                Item.Properties properties = new Item.Properties().food(dish.food(DishQuality.SIMPLE), dish.consumable(DishQuality.SIMPLE))
                        .rarity(rarity);
                return switch (dish.vessel()) {
                    case BOWL -> properties.usingConvertsTo(Items.BOWL).stacksTo(16);
                    case STICK -> properties.usingConvertsTo(Items.STICK);
                    case BOTTLE -> properties.usingConvertsTo(Items.GLASS_BOTTLE).stacksTo(16);
                    case NONE -> properties;
                };
            });
            dish.bind(item);
            if (BY_ID.put(this.id, dish) != null) {
                throw new IllegalStateException("Gericht doppelt: " + this.id);
            }
            ALL.add(dish);
            return dish;
        }
    }
}
