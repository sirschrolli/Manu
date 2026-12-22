package io.github.sirschrolli.kingdomsatwar.advancement;

import static io.github.sirschrolli.kingdomsatwar.advancement.Make.drink;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.eat;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.harvests;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.icon;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.item;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.name;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.reach;

import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Goal;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Tab;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Words;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Item;

/** Küche und Keller: jedes Gericht der großen Küche, einfache Kost, Vorrat, Getränke, die Ernte aller Welten. */
final class KitchenTab {
    private KitchenTab() {}

    static void fill(Tab tab) {
        dishes(tab);
        plain(tab);
        drinks(tab);
        crops(tab);
        mastery(tab);
    }

    // =====================================================================================
    // Die große Küche
    // =====================================================================================

    /** Jedes Gericht einer Welt: gekostet; die Beschreibung nennt den Ort, an dem man es kocht. */
    private static void dishes(Group group, List<Dish.World> worlds) {
        for (Dish dish : Dishes.all()) {
            if (!worlds.contains(dish.world())) {
                continue;
            }
            Item item = dish.item();
            boolean drunk = dish.vessel() == Dish.Vessel.BOTTLE;
            group.add("dish_" + dish.id(), () -> item, dish.world() == Dish.World.LEGEND ? AdvancementType.CHALLENGE : AdvancementType.TASK,
                    Words.pattern(drunk ? "drink.title" : "eat.title", name(item)),
                    Words.pattern("dish.description", (Supplier<Component>) () -> Component.translatable(dish.station().translationKey())),
                    new Goal.Uses(item, 1));
        }
    }

    private static void dishes(Tab tab) {
        dishes(tab.group("dishes_overworld", icon("cheese_spaetzle"), "Home Cooking", "Gutbürgerlich", "Taste every dish of the Overworld",
                "Koste jedes Gericht der Oberwelt"), List.of(Dish.World.OVERWORLD, Dish.World.LEGEND));
        dishes(tab.group("dishes_nether", icon("ember_chili"), "Hot, Hotter, Hottest", "Scharf, schärfer, Nether", "Taste every dish of the Nether",
                "Koste jedes Gericht des Nethers"), List.of(Dish.World.NETHER));
        dishes(tab.group("dishes_end", icon("chorus_gratin"), "Star Cuisine", "Sterneküche", "Taste every dish of the End and the Void",
                "Koste jedes Gericht des Ends und der Leere"), List.of(Dish.World.END));
        dishes(tab.group("dishes_shadow", icon("shadow_plum_cake"), "Midnight Snack", "Mitternachtssnack", "Taste every dish of the Shadow World",
                "Koste jedes Gericht der Schattenwelt"), List.of(Dish.World.SHADOW));
        dishes(tab.group("dishes_fae", icon("fae_pancakes"), "Sweet as a Fairy Tale", "Süß wie im Märchen", "Taste every dish of the Fae Realm",
                "Koste jedes Gericht des Feenreichs"), List.of(Dish.World.FAE));
        dishes(tab.group("dishes_sea", icon("seafood_stew"), "Fresh from the Sea", "Fangfrisch", "Taste every dish of the Primordial Sea",
                "Koste jedes Gericht des Urmeers"), List.of(Dish.World.SEA));
        dishes(tab.group("dishes_abyss", icon("tangleroot_stew"), "Bottomless Appetite", "Bodenloser Appetit", "Taste every dish of the Abyss",
                "Koste jedes Gericht des Abgrunds"), List.of(Dish.World.ABYSS));
    }

    private static void eats(Group group, String items) {
        for (String item : items.trim().split("\\s+")) {
            if (Dishes.of(item(item)) == null) {
                eat(group, item);
            }
        }
    }

    // =====================================================================================
    // Einfache Kost und Vorrat
    // =====================================================================================

    private static void plain(Tab tab) {
        Group simple = tab.group("plain_fare", icon("bread"), "Plain Fare", "Einfache Kost", "Eat your way through the simple dishes",
                "Iss dich durch die einfachen Speisen");
        eats(simple, "bread apple cooked_beef cooked_porkchop cooked_mutton cooked_chicken cooked_rabbit cooked_venison baked_potato mushroom_stew rabbit_stew "
                + "beetroot_soup pumpkin_pie cookie melon_slice sweet_berries glow_berries dried_kelp honey_bottle chorus_fruit golden_carrot golden_apple");
        simple.task("taste_rotten_flesh", icon("rotten_flesh"), new Goal.Uses(item("rotten_flesh"), 1), "That Was a Mistake", "Das war ein Fehler",
                "Eat rotten flesh", "Iss verrottetes Fleisch");
        simple.task("taste_poisonous_potato", icon("poisonous_potato"), new Goal.Uses(item("poisonous_potato"), 1), "Bad Idea", "Schlechte Idee",
                "Eat a poisonous potato", "Iss eine giftige Kartoffel");
        simple.task("taste_pufferfish", icon("pufferfish"), new Goal.Uses(item("pufferfish"), 1), "Never Again", "Nie wieder", "Eat a pufferfish",
                "Iss einen Kugelfisch");
        simple.task("taste_spider_eye", icon("spider_eye"), new Goal.Uses(item("spider_eye"), 1), "It Is Watching You", "Es sieht dich an",
                "Eat a spider eye", "Iss ein Spinnenauge");

        Group tavern = tab.group("tavern_table", icon("meat_pie"), "At the Tavern Table", "Am Wirtshaustisch", "Taste everything that is served in the villages",
                "Koste alles, was in den Dörfern auf den Tisch kommt");
        eats(tavern, "bread_roll garlic_bread vegetable_stew meat_pie apple_pie cheese pretzel gingerbread rice_pudding field_stew sushi truffle_ragout "
                + "cooked_crab_meat fungus_skewer shadow_tuber_stew roasted_shadow_tuber dusk_bread dusk_porridge soul_berry_pie chaos_bean_stew "
                + "float_berry_tart fae_pancakes glimmer_cupcake star_candy candy_apple upside_down_cake chorus_jam ember_chili pilgrim_ration hardtack");

        Group pantry = tab.group("pantry", icon("smoked_ham"), "Well Stocked", "Volle Vorratskammer", "Taste everything from smokehouse and preserving jar",
                "Koste alles aus Räucherkammer und Einmachglas");
        eats(pantry, "smoked_meat smoked_ham smoked_sausage smoked_fish smoked_salmon sausage cured_meat salted_fish rollmops sauerkraut pickled_beets "
                + "pickled_onions pickled_garlic salted_potatoes preserved_berries apple_sauce");
    }

    // =====================================================================================
    // Getränke
    // =====================================================================================

    private static void drinks(Tab tab) {
        Group cellar = tab.group("cellar", icon("mead"), "Down in the Cellar", "Im tiefen Keller", "Taste every drink that ferments and distils",
                "Koste jedes Getränk aus Fass und Brennblase");
        for (String it : "ale wheat_beer dark_beer mead wine cider berry_wine cane_wine brandy grain_spirit fruit_spirit honey_spirit rum starfruit_juice".split(" ")) {
            if (Dishes.of(item(it)) == null) {
                drink(cellar, it);
            }
        }
        reach(cellar, "brewmaster", "brew_must", Meter.tally("kingdoms/brewmaster"), "Bottle %s five-star brews", "Fülle %s Sude mit fünf Sternen ab", 5,
                "Fine Palate", "Feine Zunge", 25, "The King's Brewer", "Hofbrauer des Königs");
        reach(cellar, "distiller", "glass_bottle", Meter.tally("kingdoms/distiller"), "Distil %s spirits", "Brenne %s Brände", 10, "Drop by Drop",
                "Tropfen für Tropfen", 50, "Spirit Master", "Meister der Geister");
        cellar.task("milk", icon("milk_bucket"), new Goal.Uses(item("milk_bucket"), 1), "Just Milk for Me", "Für mich nur Milch", "Drink a bucket of milk",
                "Trink einen Eimer Milch");
    }

    // =====================================================================================
    // Ernte (woher die Pflanzen kommen, steht in den Biomen: wilde Felder, Bäume und Sträucher)
    // =====================================================================================

    private static void crops(Tab tab) {
        Group garden = tab.group("garden", icon("tomato"), "Green Thumb", "Grüner Daumen", "Harvest every crop of the Overworld",
                "Ernte jede Feldfrucht der Oberwelt");
        harvests(garden, Where.FIELD, "wheat carrot potato beetroot pumpkin tomato onion garlic cabbage barley hops grapes");
        harvests(garden, Where.SHALLOWS, "rice");
        harvests(garden, Where.BANKS, "sugar_cane");
        harvests(garden, Where.JUNGLE, "melon cocoa_beans");
        harvests(garden, Where.WILD, "strawberries mint");
        harvests(garden, Where.FOREST, "sweet_berries truffle red_mushroom brown_mushroom");
        harvests(garden, Where.SWAMP, "bog_root");
        harvests(garden, Where.UNDERGROUND, "salt");
        Group strange = tab.group("strange_fruit", icon("starfruit"), "Forbidden Fruit", "Verbotene Früchte", "Harvest the plants of the other worlds",
                "Ernte die Pflanzen der anderen Welten");
        harvests(strange, Where.NETHER, "nether_wart ash_leek ember_pepper fire_figs");
        harvests(strange, Where.END, "chorus_fruit float_berries pearl_onions");
        harvests(strange, Where.SHADOW, "shadow_tuber shadow_plums soul_berries duskgrain moon_squash");
        harvests(strange, Where.FAE, "fae_berries fae_almonds sugar_caps");
        harvests(strange, Where.URMEER, "sea_lettuce sea_asparagus sea_grapes");
        harvests(strange, Where.VOID, "starfruit star_anise");
        harvests(strange, Where.ABYSS, "tangleroot glow_pears chaos_beans");
    }

    // =====================================================================================
    // Meisterschaft
    // =====================================================================================

    private static void mastery(Tab tab) {
        Group chef = tab.group("chef", icon("cheesecake"), "Chef of the Kingdoms", "Küchenchef der Königreiche", "Become a master of the stove",
                "Werde Meister am Herd");
        reach(chef, "cooked", "campfire", Meter.tally("kingdoms/first_dish"), "Cook %s times in the great kitchen", "Koche %s Mal in der großen Küche", 10,
                "Kitchen Hand", "Küchenhilfe", 50, "Cook", "Koch", 250, "Head Chef", "Küchenmeister", 1_000, "Culinary Legend", "Legende am Herd");
        reach(chef, "masterful", "cheesecake", Meter.tally("kingdoms/masterful_dish"), "Cook %s masterful dishes", "Koche %s meisterhafte Gerichte", 5,
                "Perfect Timing", "Auf den Punkt", 25, "Five Stars", "Fünf Sterne", 100, "Food of the Gods", "Speise der Götter");
        reach(chef, "tasted", "bowl", Meters.TASTED, "Taste %s different things", "Koste %s verschiedene Dinge", 25, "Good Appetite", "Guten Appetit", 75,
                "Connoisseur", "Kenner", 150, "The Tongue of the World", "Die Zunge der Welt");
        reach(chef, "recipes", "recipe_card", Meters.RECIPES, "Know %s recipes in this world", "Kenne in dieser Welt %s Rezepte", 25, "Recipe Collector",
                "Rezeptsammler", 60, "Family Cookbook", "Omas Kochbuch", 100, "The Great Cookbook", "Das große Kochbuch");
        chef.task("cake", icon("cake"), new Goal.Reach(Meter.stat(Stats.EAT_CAKE_SLICE), 1), "Piece of Cake", "Ein Stück Kuchen", "Eat a slice of cake",
                "Iss ein Stück Kuchen");
        chef.task("smoker", icon("smoker"), new Goal.Reach(Meter.stat(Stats.INTERACT_WITH_SMOKER), 1), "Where There's Smoke", "Wo Rauch ist", "Use a smoker",
                "Benutze einen Räucherofen");
    }
}
