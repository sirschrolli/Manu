package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMaps;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading.Offer;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import io.github.sirschrolli.kingdomsatwar.registry.HeroArms;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.Provisions;
import io.github.sirschrolli.kingdomsatwar.registry.Sky;
import io.github.sirschrolli.kingdomsatwar.registry.Tailoring;
import io.github.sirschrolli.kingdomsatwar.tailoring.Garment;
import io.github.sirschrolli.kingdomsatwar.tailoring.GarmentItem;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * Was die Händler auf dem Jahrmarkt dabeihaben (seit 2.0): an jeder Bude ein fester Grundstock und dazu, was der Tag auswürfelt – eine Meisterwaffe, ein seltenes Tier, ein Rezept aus einer
 * anderen Welt, ein Schmuckstück. Preise in Bronze, vor Rabatt und Härte; billig ist hier nichts, dafür bekommt man manches sonst nirgends.
 */
final class Stalls {
    private Stalls() {}

    /** Die Aufmachung des Händlers (aus dem Kleiderschrank der Leute). */
    static String trade(FairProp kind) {
        return switch (kind) {
            case SPICES -> "spice_dealer";
            case ARMS -> "arms_dealer";
            case ANIMALS -> "animal_dealer";
            case CLOTH -> "cloth_dealer";
            case MAPS -> "map_dealer";
            case FORTUNE -> "fortune_teller";
            case STAGE -> "puppeteer";
            default -> "confectioner";
        };
    }

    static List<Offer> goods(ServerLevel level, FairProp kind, long seed) {
        RandomSource random = RandomSource.create(seed * 31L + kind.ordinal());
        random.nextInt();
        List<Offer> list = new ArrayList<>();
        switch (kind) {
            case SWEETS -> sweets(level, list, random);
            case SPICES -> spices(list, random);
            case ARMS -> arms(level, list, random);
            case ANIMALS -> Pets.offers(list, random);
            case CLOTH -> cloth(list, random);
            case MAPS -> maps(list, random);
            default -> {}
        }
        return List.copyOf(list);
    }

    private static void dish(List<Offer> list, String id, int count, int price) {
        Dish dish = Dishes.byId(id);
        if (dish != null) {
            list.add(Offer.buy(dish.item(), count, price));
        }
    }

    /** Die Leckereien aller vier Feste, Kuchen und Gebäck – und ein Rezept aus einer anderen Welt, das man noch nicht kann. */
    private static void sweets(ServerLevel level, List<Offer> list, RandomSource random) {
        list.add(Offer.buy(Fairground.GINGERBREAD_HEART.get(), 1, 9));
        list.add(Offer.buy(Sky.CANDIED_ALMONDS.get(), 1, 6));
        list.add(Offer.buy(Sky.CANDY_APPLE.get(), 1, 5));
        list.add(Offer.buy(Sky.STICK_BREAD.get(), 2, 5));
        list.add(Offer.buy(Sky.MAY_PUNCH.get(), 1, 6));
        List<String> cakes = new ArrayList<>(List.of("marzipan", "star_anise_cookies", "honey_waffles", "honey_cake", "almond_tart", "strawberry_cake"));
        shuffle(cakes, random);
        for (String cake : cakes.subList(0, 3)) {
            dish(list, cake, 1, 9);
        }
        list.add(Offer.buy(Items.HONEY_BOTTLE, 2, 7));
        List<Dish.World> worlds = new ArrayList<>(Dish.World.realms());
        shuffle(worlds, random);
        List<Offer> recipes = Trading.recipeOffers(level.getServer(), null, worlds, 0, 60);
        if (!recipes.isEmpty()) {
            list.add(recipes.get(random.nextInt(recipes.size())));
        }
    }

    /** Gewürze aus fernen Ländern und Saatgut, das in keinem Dorfgarten wächst. */
    private static void spices(List<Offer> list, RandomSource random) {
        list.add(Offer.buy(Provisions.CASTLE_SPICE.get(), 2, 9));
        list.add(Offer.buy(Provisions.GINGERBREAD_SPICE.get(), 2, 9));
        list.add(Offer.buy(Cuisine.STAR_ANISE.get(), 4, 14));
        list.add(Offer.buy(Items.SUGAR, 8, 6));
        List<Offer> seeds = new ArrayList<>(List.of(Offer.buy(ModItems.TOMATO_SEEDS.get(), 6, 7), Offer.buy(ModItems.CABBAGE_SEEDS.get(), 6, 7), Offer.buy(ModItems.BARLEY_SEEDS.get(), 6, 8),
                Offer.buy(ModItems.HOPS.get(), 4, 9), Offer.buy(Provisions.PEAS.get(), 6, 8), Offer.buy(Provisions.LENTILS.get(), 6, 8), Offer.buy(Provisions.MILLET.get(), 6, 8),
                Offer.buy(Items.MELON_SEEDS, 6, 8), Offer.buy(Items.PUMPKIN_SEEDS, 6, 8), Offer.buy(Items.COCOA_BEANS, 8, 9)));
        shuffle(seeds, random);
        list.addAll(seeds.subList(0, 5));
        list.add(Offer.sell(Items.SWEET_BERRIES, 16, 5));
        list.add(Offer.sell(Items.BROWN_MUSHROOM, 12, 5));
        list.add(Offer.sell(Items.COCOA_BEANS, 16, 6));
    }

    /** Waffen, die nicht an jeder Schmiede hängen, und dazu jedes Mal ein Meisterstück. */
    private static void arms(ServerLevel level, List<Offer> list, RandomSource random) {
        list.add(Offer.buy(masterpiece(level, random), 210));
        list.add(Offer.buy(HeroArms.STEEL_RAPIER.get(), 1, 90));
        list.add(Offer.buy(HeroArms.BATTLE_STAFF.get(), 1, 70));
        list.add(Offer.buy(HeroArms.BLOWGUN.get(), 1, 45));
        list.add(Offer.buy(HeroArms.BLOW_DART.get(), 8, 8));
        list.add(Offer.buy(HeroArms.POISON_DART.get(), 4, 12));
        list.add(Offer.buy(HeroArms.SLEEP_DART.get(), 4, 14));
        list.add(Offer.buy(HeroArms.BLUNDERBUSS.get(), 1, 150));
        list.add(Offer.buy(HeroArms.POWDER_CHARGE.get(), 4, 14));
        list.add(Offer.sell(ModItems.STEEL_INGOT.get(), 2, 8));
        list.add(Offer.sell(Items.GUNPOWDER, 8, 7));
    }

    /** Das Meisterstück: eine Stahlwaffe mit Namen und gleich mehreren guten Verzauberungen. */
    static ItemStack masterpiece(ServerLevel level, RandomSource random) {
        List<Item> blades = List.of(ModItems.STEEL_SWORD.get(), ModItems.STEEL_AXE.get(), HeroArms.STEEL_RAPIER.get());
        Item item = blades.get(random.nextInt(blades.size()));
        var registries = level.registryAccess();
        var tradeable = registries.lookupOrThrow(Registries.ENCHANTMENT).get(EnchantmentTags.ON_TRADED_EQUIPMENT);
        ItemStack stack = EnchantmentHelper.enchantItem(random, new ItemStack(item), 30 + random.nextInt(8), registries, tradeable);
        stack.set(DataComponents.CUSTOM_NAME, Component.translatable("fair.kingdomsatwar.masterpiece." + (1 + random.nextInt(8))).withStyle(style -> style.withItalic(false).withColor(0xFFD45A)));
        return stack;
    }

    /** Gewänder in Farben, die es sonst nur mit viel Mühe gibt, dazu Stoffe und Taschen. */
    private static void cloth(List<Offer> list, RandomSource random) {
        List<DyeColor> colors = new ArrayList<>(List.of(DyeColor.values()));
        shuffle(colors, random);
        int i = 0;
        for (Garment garment : Garment.values()) {
            ItemStack stack = new ItemStack(Tailoring.get(garment).get());
            stack.set(DataComponents.DYED_COLOR, new DyedItemColor(GarmentItem.rgb(colors.get(i++))));
            list.add(Offer.buy(stack, garment == Garment.CLOAK ? 48 : 34));
        }
        ItemStack second = new ItemStack(Tailoring.get(Garment.CLOAK).get());
        second.set(DataComponents.DYED_COLOR, new DyedItemColor(GarmentItem.rgb(colors.get(i++))));
        list.add(Offer.buy(second, 48));
        list.add(Offer.buy(Items.WOOL.pick(colors.get(i)), 16, 14));
        list.add(Offer.buy(Items.CARPET.pick(colors.get(i++)), 24, 14));
        list.add(Offer.buy(Items.CARPET.pick(colors.get(i++)), 24, 14));
        list.add(Offer.buy(Items.BANNER.pick(colors.get(i)), 2, 12));
        list.add(Offer.buy(Items.BUNDLE, 1, 24));
        list.add(Offer.sell(Items.STRING, 16, 6));
        list.add(Offer.sell(Items.LEATHER, 6, 8));
        list.add(Offer.sell(Items.RABBIT_HIDE, 6, 8));
    }

    /** Karten zu Orten, die nicht jeder kennt, und Kuriositäten – darunter jedes Mal ein Schmuckstück. */
    private static void maps(List<Offer> list, RandomSource random) {
        list.add(Offer.special("tower_map", Trading.named(Items.FILLED_MAP, "item.kingdomsatwar.map.mage_tower"), 45));
        list.add(Offer.special("dig_map", Trading.named(Items.FILLED_MAP, "item.kingdomsatwar.map.dig_site"), 45));
        list.add(Offer.special("village_map", Trading.named(Items.FILLED_MAP, "item.kingdomsatwar.map.village"), 25));
        list.add(Offer.special(DungeonMaps.OFFER, Trading.named(Items.FILLED_MAP, "item.kingdomsatwar.map.dungeon"), 80));
        list.add(Offer.special("nest_map", Trading.named(Items.FILLED_MAP, "item.kingdomsatwar.map.nest"), 110));
        list.add(Offer.special("realm_map", Trading.named(Items.FILLED_MAP, "item.kingdomsatwar.map.realm"), 140));
        List<Accessory> jewels = new ArrayList<>(List.of(Accessory.JADE_RING, Accessory.AMBER_AMULET, Accessory.SILVER_BRACELET, Accessory.MERCHANT_BELT, Accessory.HEWER_RING, Accessory.FENCER_AMULET,
                Accessory.HUNTER_BRACELET, Accessory.RANGER_BELT));
        shuffle(jewels, random);
        list.add(Offer.buy(AccessoryItems.get(jewels.get(0)), 1, 170));
        list.add(Offer.buy(AccessoryItems.get(jewels.get(1)), 1, 170));
        list.add(Offer.buy(Items.SPYGLASS, 1, 25));
        list.add(Offer.buy(ModItems.WAYSTONE_COMPASS.get(), 1, 18));
        list.add(Offer.buy(Items.NAME_TAG, 1, 36));
        list.add(Offer.sell(Items.AMETHYST_SHARD, 8, 8));
        list.add(Offer.sell(Items.NAUTILUS_SHELL, 1, 12));
    }

    /** Gemischt mit dem Würfel des Tages: So bleibt die Reihenfolge, bis der Markt vorbei ist. */
    static void shuffle(List<?> list, RandomSource random) {
        for (int i = list.size() - 1; i > 0; i--) {
            Collections.swap(list, i, random.nextInt(i + 1));
        }
    }
}
