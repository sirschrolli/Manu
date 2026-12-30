package io.github.sirschrolli.kingdomsatwar.kitchen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;

/**
 * Die bewegten Teile der Kochtische (2.0): Spieß, Läuferstein, Stampfer, Pressschraube, Paddel, die Suppe im Kessel. Jedes ist ein eigenes Modell ({@code
 * models/block/kitchen/…}, gezeichnet von {@code tools/kueche/tische.py}) und wird als Gegenstand mit diesem Aussehen gezeigt – im Spiel gibt es ihn nicht.
 */
public final class KitchenParts {
    private KitchenParts() {}

    /** Das Teil {@code name} zum Zeigen. */
    public static ItemStack part(String name) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, id(name));
        return stack;
    }

    /** Das Teil in dieser Farbe (die Suppe). */
    public static ItemStack part(String name, int rgb) {
        ItemStack stack = part(name);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(), List.of(0xFF000000 | rgb)));
        return stack;
    }

    public static Identifier id(String name) {
        return KingdomsAtWar.id("kitchen_part/" + name);
    }

    /** Was sich am Spieß dreht: Ferkel, Gans, Keule oder Lamm. */
    public static ItemStack roast(Meal meal) {
        return part(spit(meal));
    }

    /** Derselbe Braten, noch roh. */
    public static ItemStack raw(Meal meal) {
        return part(spit(meal) + "_raw");
    }

    private static String spit(Meal meal) {
        String id = meal.id();
        return id.contains("goose") || id.contains("chicken") || id.contains("rabbit") ? "spit_goose"
                : id.contains("haunch") || id.contains("venison") || id.contains("beef") ? "spit_haunch"
                : id.contains("lamb") || id.contains("mutton") ? "spit_lamb" : "spit_pig";
    }

    /** Die Farbe dessen, was im Topf ist: Brühe, Teig oder Kompott – je nach Gericht und Welt. */
    public static int soup(Meal meal) {
        String id = meal.id();
        if (!(meal instanceof Dish dish)) {
            // die einfache Küche (seit 1.1): Rote Bete, Pilze, Gemüse, Süßes
            return id.contains("beetroot") ? 0xA82A3A : id.contains("mushroom") || id.contains("suspicious") ? 0xC49A74 : id.contains("chili") || id.contains("tomato") ? 0xC8402A
                    : id.contains("jam") || id.contains("berries") ? 0xB03A78 : id.contains("tea") ? 0xB8C86C : id.contains("pudding") || id.contains("candy") ? 0xF2E2B6 : 0xD08A40;
        }
        return switch (dish.id()) {
            case "pancakes", "soul_berry_pancakes", "farmhouse_bread", "cheesecake", "honey_cake", "honey_waffles", "krapfen" -> 0xF2E2B6;
            case "moon_cake" -> 0xE8D0F0;
            case "royal_fish_feast" -> 0xF0C860;
            case "truffle_risotto", "millet_porridge" -> 0xE6D6A6;
            case "potato_soup" -> 0xE8CC80;
            case "goulash", "knights_stew" -> 0x9A3818;
            case "venison_ragout", "sauerbraten" -> 0x74301A;
            case "onion_soup", "beer_soup" -> 0xB87A34;
            case "pea_soup" -> 0x8FA83C;
            case "lentil_stew" -> 0x8A5A2C;
            case "deep_sea_glow_soup" -> 0x3CB0C8;
            case "seafood_stew" -> 0xDA6C3C;
            case "mussels_in_wine" -> 0xE8DCA4;
            case "float_berry_compote" -> 0xC89AE8;
            case "spiced_wine", "elder_wine" -> 0x7A1C34;
            case "herb_tea", "mint_tea", "kelp_tea" -> 0xA8B850;
            case "honey_milk" -> 0xF6E8C0;
            default -> switch (dish.world()) {
                case OVERWORLD -> 0xD08A40;
                case NETHER -> 0xC8402A;
                case END -> 0xB88CD8;
                case SHADOW -> 0x7C6CC0;
                case FAE -> 0xF0A6CC;
                case SEA -> 0x4CBCAA;
                case ABYSS -> 0xB24E9E;
                case LEGEND -> 0xE8C060;
            };
        };
    }
}
