package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.ModChestLootProvider.coins;
import static io.github.sirschrolli.kingdomsatwar.datagen.ModChestLootProvider.crystals;
import static io.github.sirschrolli.kingdomsatwar.datagen.ModChestLootProvider.item;
import static io.github.sirschrolli.kingdomsatwar.datagen.ModChestLootProvider.pool;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemDamageFunction;
import net.minecraft.world.level.storage.loot.functions.SetPotionFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.floats.ContextFloatProviders;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

/**
 * Die Truhen der Bauwerke von 2.0: in jedem, was dort hingehört – Käse in der Sennhütte, Rum und Gold bei den Schmugglern,
 * Honig in der Imkerei, Grabbeigaben im Hünengrab, Tränke im Alchemistenturm, Fleisch und Felle in der Jagdhütte. Herzkristalle
 * nur selten, Münzen karg.
 */
final class WonderLoot {
    private final LootTableSubProvider.Context output;
    private final HolderGetter<Enchantment> enchantments;

    private WonderLoot(LootTableSubProvider.Context output, HolderGetter<Enchantment> enchantments) {
        this.output = output;
        this.enchantments = enchantments;
    }

    static void register(LootTableSubProvider.Context output, HolderGetter<Enchantment> enchantments) {
        WonderLoot loot = new WonderLoot(output, enchantments);
        loot.overworld();
        loot.nether();
        loot.end();
        loot.shadow();
        loot.voidRealm();
        loot.abyss();
        loot.urmeer();
        loot.fae();
    }

    private void accept(String name, LootTable.Builder table) {
        this.output.accept(ModLootTables.wonder(name), table);
    }

    /** Mit {@code chance} ein verzaubertes Buch. */
    private LootPool.Builder book(float chance) {
        return LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(Items.BOOK).apply(EnchantRandomlyFunction.randomApplicableEnchantment(this.enchantments)))
                .when(LootItemRandomChanceCondition.randomChance(chance));
    }

    private static LootItem.Builder<?> potion(Holder<Potion> potion, int weight) {
        return LootItem.lootTableItem(Items.POTION).setWeight(weight).apply(SetPotionFunction.setPotion(potion));
    }

    private void overworld() {
        // Sennhütte: der Käsekeller und die Speisekammer
        this.accept("senn_hut", coins(LootTable.lootTable().withPool(crystals(5, 5)), 2, 7, 0, 2, 0.05f)
                .withPool(pool(1, 2, item(Cuisine.CHEESE_WHEEL.get(), 1, 1, 2)))
                .withPool(pool(3, 6, item(Cuisine.CHEESE.get(), 8, 2, 6), item(Cuisine.PRETZEL.get(), 6, 2, 4), item(Cuisine.SAUSAGE.get(), 5, 1, 3),
                        item(Cuisine.CHEESE_SPAETZLE.get(), 2, 1, 1), item(Items.MILK_BUCKET, 2, 1, 1), item(Items.LEATHER, 4, 1, 3),
                        item(Items.WOOL.pick(DyeColor.WHITE), 3, 1, 3), item(Items.BELL, 1, 1, 1), item(Items.EMERALD, 2, 1, 2),
                        item(Items.SPRUCE_SAPLING, 2, 1, 2))));
        this.accept("senn_hut_pantry", LootTable.lootTable()
                .withPool(pool(3, 6, item(Cuisine.FLOUR.get(), 6, 2, 6), item(Items.BREAD, 5, 1, 3), item(Cuisine.RAW_SAUSAGE.get(), 4, 1, 3),
                        item(Items.EGG, 4, 1, 4), item(Items.SUGAR, 3, 1, 3), item(Cuisine.CHEESE.get(), 5, 1, 4), item(ModItems.ONION.get(), 3, 1, 3),
                        item(Items.POTATO, 4, 2, 5))));
        // Schmugglerhöhle: das Lager und der Schatz
        this.accept("smuggler_cove", coins(LootTable.lootTable().withPool(crystals(8, 6)), 3, 10, 1, 3, 0.15f)
                .withPool(pool(3, 6, item(Cuisine.RUM.get(), 8, 1, 4), item(ModItems.WINE.get(), 4, 1, 2), item(Items.GUNPOWDER, 5, 2, 5),
                        item(Items.GOLD_NUGGET, 5, 3, 9), item(Items.STRING, 4, 2, 6), item(Items.SUGAR, 4, 2, 5), item(Items.COCOA_BEANS, 3, 2, 5),
                        item(Items.LEAD, 2, 1, 2), item(ModItems.WAYSTONE_COMPASS.get(), 2, 1, 1), item(Items.MAP, 2, 1, 1), item(Items.SPYGLASS, 1, 1, 1),
                        item(Cuisine.HARDTACK.get(), 4, 2, 5), item(Cuisine.RICE.get(), 4, 2, 6))));
        this.accept("smuggler_cove_hoard", coins(LootTable.lootTable().withPool(crystals(12, 10)), 6, 16, 3, 7, 0.4f)
                .withPool(pool(3, 5, item(Items.GOLD_INGOT, 6, 2, 5), item(Items.EMERALD, 4, 1, 4), item(ModItems.GEMSTONE.get(), 3, 1, 2),
                        item(Items.DIAMOND, 1, 1, 1), item(Items.HEART_OF_THE_SEA, 1, 1, 1), item(Cuisine.RUM.get(), 4, 1, 3),
                        item(Items.NAUTILUS_SHELL, 2, 1, 1), item(Items.GOLDEN_APPLE, 1, 1, 1)))
                .withPool(this.book(0.5f)));
        // Imkerei
        this.accept("apiary", coins(LootTable.lootTable().withPool(crystals(4, 6)), 1, 6, 0, 2, 0.05f)
                .withPool(pool(3, 6, item(Items.HONEY_BOTTLE, 8, 1, 3), item(Items.HONEYCOMB, 8, 2, 6), item(ModItems.MEAD.get(), 5, 1, 2),
                        item(Cuisine.GINGERBREAD.get(), 5, 2, 4), item(Items.CANDLE, 4, 1, 3), item(Items.DYED_CANDLE.pick(DyeColor.YELLOW), 4, 1, 3),
                        item(Items.GLASS_BOTTLE, 4, 1, 4), item(Items.SUGAR, 3, 1, 3), item(Items.CORNFLOWER, 3, 1, 3), item(Items.ALLIUM, 3, 1, 3),
                        item(Items.SUNFLOWER, 2, 1, 2), item(Items.HONEY_BLOCK, 1, 1, 1))));
        // Hünengrab: was man den Toten mitgab, und der Schatz des Fürsten
        this.accept("barrow", coins(LootTable.lootTable().withPool(crystals(6, 6)), 1, 6, 0, 2, 0.05f)
                .withPool(pool(2, 5, item(Items.BONE, 6, 2, 6), item(Items.ARROW, 4, 3, 9), item(Items.IRON_NUGGET, 4, 2, 6),
                        item(Items.CANDLE, 3, 1, 3), item(Items.SKELETON_SKULL, 1, 1, 1), item(Items.GOLD_NUGGET, 4, 2, 6),
                        item(Items.ARCHER_POTTERY_SHERD, 1, 1, 1), item(Items.SKULL_POTTERY_SHERD, 1, 1, 1), item(Items.FLINT, 3, 1, 3)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(Items.IRON_SWORD).apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.2f, 0.6f))))
                        .add(LootItem.lootTableItem(Items.IRON_AXE).apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.2f, 0.6f))))
                        .add(EmptyLootItem.emptyItem().setWeight(3))));
        this.accept("barrow_hoard", coins(LootTable.lootTable().withPool(crystals(14, 10)), 6, 14, 2, 6, 0.4f)
                .withPool(pool(3, 5, item(Items.GOLD_INGOT, 6, 2, 5), item(Items.GOLD_NUGGET, 5, 4, 10), item(ModItems.GEMSTONE.get(), 3, 1, 2),
                        item(Items.AMETHYST_SHARD, 3, 2, 5), item(Items.EMERALD, 3, 1, 3), item(Items.GOLDEN_HELMET, 1, 1, 1),
                        item(Items.GOLDEN_APPLE, 1, 1, 1), item(Items.DIAMOND, 1, 1, 1)))
                .withPool(this.book(0.5f)));
        // Kristallgrotte (unter der Erde): die Truhe der verschollenen Forscher und ihre Vorräte
        this.accept("crystal_grotto", coins(LootTable.lootTable().withPool(crystals(10, 8)), 2, 8, 1, 3, 0.15f)
                .withPool(pool(3, 6, item(Items.AMETHYST_SHARD, 8, 3, 8), item(Items.TORCH, 6, 4, 12), item(Items.IRON_INGOT, 5, 2, 5),
                        item(Items.GOLD_INGOT, 3, 1, 3), item(Items.REDSTONE, 4, 3, 9), item(Items.LAPIS_LAZULI, 4, 3, 9), item(Items.SPYGLASS, 1, 1, 1),
                        item(ModItems.WAYSTONE_COMPASS.get(), 2, 1, 1), item(Items.MAP, 2, 1, 1), item(Items.DIAMOND, 1, 1, 2), item(ModItems.GEMSTONE.get(), 2, 1, 2),
                        item(Items.GLOW_BERRIES, 4, 2, 6)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(Items.IRON_PICKAXE).apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.3f, 0.7f))))
                        .add(LootItem.lootTableItem(Items.DIAMOND_PICKAXE).apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.5f, 0.9f)))
                                .setWeight(1))
                        .add(EmptyLootItem.emptyItem().setWeight(3)))
                .withPool(this.book(0.3f)));
        this.accept("crystal_grotto_supplies", LootTable.lootTable()
                .withPool(pool(2, 5, item(Items.BREAD, 6, 1, 4), item(Items.COOKED_BEEF, 3, 1, 3), item(Items.TORCH, 6, 3, 10),
                        item(Items.STRING, 4, 2, 6), item(Items.COAL, 5, 2, 6), item(Items.LANTERN, 2, 1, 1),
                        item(Items.LEAD, 2, 1, 1), item(Items.GLASS_BOTTLE, 2, 1, 3))));
        // Vergessenes Gewölbe (unter der Erde): was in den Zellen blieb – und der Schatz des Burgherrn
        this.accept("forgotten_vault_cell", LootTable.lootTable()
                .withPool(pool(1, 4, item(Items.BONE, 8, 1, 4), item(Items.ROTTEN_FLESH, 6, 1, 3), item(Items.STRING, 4, 1, 3),
                        item(Items.IRON_NUGGET, 4, 1, 5), item(Items.BREAD, 2, 1, 1), item(Items.CANDLE, 2, 1, 2), item(Items.PAPER, 3, 1, 3),
                        item(Items.GOLD_NUGGET, 2, 1, 4), item(Items.IRON_CHAIN, 3, 1, 2))));
        this.accept("forgotten_vault", coins(LootTable.lootTable().withPool(crystals(14, 10)), 6, 14, 2, 6, 0.35f)
                .withPool(pool(3, 6, item(Items.GOLD_INGOT, 6, 2, 6), item(Items.GOLD_NUGGET, 5, 4, 10), item(Items.EMERALD, 4, 1, 4),
                        item(ModItems.GEMSTONE.get(), 3, 1, 3), item(Items.DIAMOND, 2, 1, 2), item(Items.GOLDEN_APPLE, 1, 1, 1),
                        item(Items.NAME_TAG, 2, 1, 1), item(Items.SADDLE, 2, 1, 1), item(Items.GOLDEN_HORSE_ARMOR, 1, 1, 1),
                        item(Items.MUSIC_DISC_13, 1, 1, 1)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(Items.IRON_SWORD).apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.1f, 0.4f))))
                        .add(LootItem.lootTableItem(Items.CHAINMAIL_CHESTPLATE)
                                .apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.2f, 0.6f))))
                        .add(LootItem.lootTableItem(Items.CROSSBOW).apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.2f, 0.6f))))
                        .add(EmptyLootItem.emptyItem().setWeight(2)))
                .withPool(this.book(0.6f)));
        // Alchemistenturm: Zutaten im Labor, Tränke und Seltenes in der Truhe der Alchemistin
        this.accept("alchemist_tower", LootTable.lootTable()
                .withPool(pool(3, 6, item(Items.GLASS_BOTTLE, 6, 1, 4), item(Items.GLOWSTONE_DUST, 5, 1, 4), item(Items.REDSTONE, 5, 1, 4),
                        item(Items.NETHER_WART, 4, 1, 3), item(Items.SUGAR, 4, 1, 3), item(Items.SPIDER_EYE, 4, 1, 2),
                        item(Items.FERMENTED_SPIDER_EYE, 2, 1, 1), item(Items.BLAZE_POWDER, 2, 1, 2), item(Items.GUNPOWDER, 3, 1, 2),
                        item(Items.RABBIT_FOOT, 1, 1, 1), item(Items.PHANTOM_MEMBRANE, 2, 1, 1), item(Items.AMETHYST_SHARD, 3, 1, 3),
                        item(ModItems.WISP_DUST.get(), 2, 1, 2)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.between(1, 2))
                        .add(potion(Potions.HEALING, 3)).add(potion(Potions.STRENGTH, 2)).add(potion(Potions.SWIFTNESS, 2))
                        .add(potion(Potions.FIRE_RESISTANCE, 2)).add(potion(Potions.NIGHT_VISION, 2)).add(EmptyLootItem.emptyItem().setWeight(3))));
        this.accept("alchemist_hoard", coins(LootTable.lootTable().withPool(crystals(10, 16)), 3, 9, 1, 4, 0.25f)
                .withPool(pool(2, 4, item(Items.ENDER_PEARL, 4, 1, 2), item(Items.GHAST_TEAR, 2, 1, 1), item(Items.GOLDEN_CARROT, 3, 1, 3),
                        item(Items.GLISTERING_MELON_SLICE, 3, 1, 2), item(ModItems.GEMSTONE.get(), 3, 1, 2), item(Items.EXPERIENCE_BOTTLE, 4, 1, 4),
                        item(Items.BREWING_STAND, 1, 1, 1)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.between(1, 3))
                        .add(potion(Potions.STRONG_HEALING, 2)).add(potion(Potions.LONG_STRENGTH, 2)).add(potion(Potions.REGENERATION, 2))
                        .add(potion(Potions.LONG_INVISIBILITY, 1)).add(potion(Potions.TURTLE_MASTER, 1)))
                .withPool(this.book(0.6f)));
        // Jagdhütte und Räucherkammer
        this.accept("hunting_lodge", coins(LootTable.lootTable().withPool(crystals(5, 5)), 2, 7, 0, 2, 0.05f)
                .withPool(pool(3, 6, item(Items.LEATHER, 6, 2, 5), item(Items.RABBIT_HIDE, 4, 1, 4), item(Items.ARROW, 6, 4, 12),
                        item(Items.FEATHER, 4, 2, 6), item(Items.STRING, 4, 1, 4), item(ModItems.COOKED_VENISON.get(), 4, 1, 3),
                        item(Cuisine.SAUSAGE.get(), 3, 1, 3), item(Items.SPYGLASS, 1, 1, 1), item(Items.CROSSBOW, 1, 1, 1),
                        item(Items.LEAD, 2, 1, 1), item(Items.WOOL.pick(DyeColor.BROWN), 3, 1, 2)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(Items.BOW).apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.3f, 0.8f))))
                        .add(EmptyLootItem.emptyItem().setWeight(2))));
        this.accept("hunting_lodge_smokehouse", LootTable.lootTable()
                .withPool(pool(3, 6, item(ModItems.COOKED_VENISON.get(), 6, 1, 4), item(Cuisine.SAUSAGE.get(), 6, 2, 5),
                        item(Items.COOKED_PORKCHOP, 4, 1, 3), item(Items.COOKED_MUTTON, 4, 1, 3), item(Cuisine.RAW_SAUSAGE.get(), 3, 1, 3),
                        item(Items.CHARCOAL, 4, 2, 6), item(ModItems.VENISON.get(), 3, 1, 3))));
    }

    /** Mit {@code chance} ein beschädigtes Stück {@code item} (Waffe, Werkzeug). */
    private static LootPool.Builder worn(net.minecraft.world.level.ItemLike item, float chance) {
        return LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(item).apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.2f, 0.7f))))
                .when(LootItemRandomChanceCondition.randomChance(chance));
    }

    private void nether() {
        // Glutkerker: die Wachstube, die Zellen und die Truhe des Kerkermeisters
        this.accept("ember_dungeon", coins(LootTable.lootTable().withPool(crystals(6, 6)), 2, 8, 0, 3, 0.1f)
                .withPool(pool(3, 6, item(Items.GOLD_NUGGET, 6, 3, 9), item(Items.IRON_INGOT, 4, 1, 3), item(Items.BONE, 5, 2, 5),
                        item(Items.COAL, 5, 2, 6), item(Items.IRON_CHAIN, 3, 1, 3), item(Items.SOUL_TORCH, 4, 2, 6), item(Items.MAGMA_CREAM, 3, 1, 2),
                        item(Cuisine.EMBER_PEPPER.get(), 4, 1, 4), item(Items.ARROW, 4, 3, 9)))
                .withPool(worn(Items.IRON_SWORD, 0.35f)));
        this.accept("ember_dungeon_cell", LootTable.lootTable()
                .withPool(pool(2, 5, item(Items.BONE, 8, 1, 4), item(Items.ROTTEN_FLESH, 6, 1, 3), item(Items.STRING, 4, 1, 3),
                        item(Items.IRON_NUGGET, 4, 1, 4), item(Items.SOUL_SAND, 3, 1, 3), item(Items.COAL, 3, 1, 3), item(Items.IRON_CHAIN, 2, 1, 2),
                        item(Items.GOLD_NUGGET, 2, 1, 3), item(Items.SKELETON_SKULL, 1, 1, 1))));
        this.accept("ember_dungeon_vault", coins(LootTable.lootTable().withPool(crystals(14, 12)), 6, 16, 3, 7, 0.4f)
                .withPool(pool(3, 5, item(Items.GOLD_INGOT, 6, 2, 6), item(Items.GOLD_BLOCK, 1, 1, 1), item(Items.DIAMOND, 2, 1, 2),
                        item(Items.NETHERITE_SCRAP, 1, 1, 1), item(Items.GOLDEN_APPLE, 2, 1, 1), item(Items.BLAZE_ROD, 3, 1, 3),
                        item(Items.EXPERIENCE_BOTTLE, 3, 1, 3), item(Items.WITHER_SKELETON_SKULL, 1, 1, 1), item(Items.MAGMA_CREAM, 3, 1, 3)))
                .withPool(this.book(0.6f)));
        // Schreiterhof: Sattelzeug und Futter, in der Speisekammer Scharfes
        this.accept("strider_ranch", coins(LootTable.lootTable().withPool(crystals(5, 5)), 2, 7, 0, 2, 0.05f)
                .withPool(pool(3, 6, item(Items.SADDLE, 3, 1, 1), item(Items.WARPED_FUNGUS_ON_A_STICK, 4, 1, 1), item(Items.WARPED_FUNGUS, 6, 2, 6),
                        item(Items.CRIMSON_FUNGUS, 4, 1, 4), item(Items.STRING, 4, 2, 5), item(Items.LEAD, 3, 1, 2), item(Items.MAGMA_CREAM, 3, 1, 3),
                        item(Items.GOLD_NUGGET, 5, 2, 8), item(Cuisine.EMBER_PEPPER.get(), 6, 2, 6), item(Items.LEATHER, 3, 1, 3))));
        this.accept("strider_ranch_pantry", LootTable.lootTable()
                .withPool(pool(3, 6, item(Cuisine.EMBER_PEPPER.get(), 8, 2, 6), item(Cuisine.EMBER_CHILI.get(), 4, 1, 1),
                        item(Cuisine.FUNGUS_SKEWER.get(), 5, 1, 3), item(Items.COOKED_PORKCHOP, 4, 1, 3), item(Items.CRIMSON_FUNGUS, 4, 1, 4),
                        item(Items.WARPED_FUNGUS, 4, 1, 4), item(Items.BOWL, 2, 1, 2))));
        // Warzenbrauerei: die Stube des Braumeisters und der Gärkeller
        this.accept("wart_brewery", coins(LootTable.lootTable().withPool(crystals(6, 10)), 2, 8, 1, 3, 0.1f)
                .withPool(pool(3, 6, item(Items.NETHER_WART, 8, 2, 8), item(Items.BLAZE_POWDER, 4, 1, 3), item(Items.GLOWSTONE_DUST, 5, 1, 5),
                        item(Items.MAGMA_CREAM, 4, 1, 3), item(Items.GLASS_BOTTLE, 5, 1, 4), item(Items.FERMENTED_SPIDER_EYE, 2, 1, 2),
                        item(Items.GLISTERING_MELON_SLICE, 2, 1, 2), item(Items.BREWING_STAND, 1, 1, 1), item(ModItems.ALE.get(), 3, 1, 2)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.between(1, 3))
                        .add(potion(Potions.FIRE_RESISTANCE, 4)).add(potion(Potions.STRENGTH, 2)).add(potion(Potions.HEALING, 3))
                        .add(potion(Potions.REGENERATION, 2)).add(potion(Potions.LONG_FIRE_RESISTANCE, 2)).add(EmptyLootItem.emptyItem().setWeight(2)))
                .withPool(this.book(0.3f)));
        this.accept("wart_brewery_cellar", LootTable.lootTable()
                .withPool(pool(3, 6, item(Items.NETHER_WART, 8, 2, 6), item(ModItems.ALE.get(), 5, 1, 2), item(ModItems.WINE.get(), 3, 1, 2),
                        item(Cuisine.RUM.get(), 3, 1, 2), item(Items.SUGAR, 4, 1, 4), item(Items.GLASS_BOTTLE, 5, 1, 4),
                        item(Items.SPIDER_EYE, 3, 1, 2), item(Cuisine.EMBER_CHILI.get(), 2, 1, 1)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(potion(Potions.AWKWARD, 4)).add(potion(Potions.FIRE_RESISTANCE, 2)).add(potion(Potions.SWIFTNESS, 2))
                        .add(EmptyLootItem.emptyItem().setWeight(3))));
        // Seelenkapelle: die Gruft und der Altar
        this.accept("soul_chapel", coins(LootTable.lootTable().withPool(crystals(10, 10)), 3, 10, 1, 4, 0.2f)
                .withPool(pool(3, 6, item(Items.BONE, 6, 2, 6), item(Items.QUARTZ, 5, 2, 8), item(Items.SOUL_LANTERN, 3, 1, 2),
                        item(Items.SOUL_TORCH, 4, 2, 6), item(Items.GOLD_INGOT, 4, 1, 3), item(Items.GHAST_TEAR, 2, 1, 1),
                        item(Items.DYED_CANDLE.pick(DyeColor.BLACK), 3, 1, 3), item(Items.SKELETON_SKULL, 1, 1, 1),
                        item(Items.EXPERIENCE_BOTTLE, 2, 1, 3), item(ModItems.GEMSTONE.get(), 1, 1, 1)))
                .withPool(this.book(0.45f)));
        this.accept("soul_chapel_altar", LootTable.lootTable()
                .withPool(pool(2, 5, item(Items.DYED_CANDLE.pick(DyeColor.BLACK), 5, 1, 3), item(Items.CANDLE, 4, 1, 3), item(Items.SOUL_SAND, 4, 1, 4),
                        item(Items.BONE_MEAL, 4, 2, 6), item(Items.QUARTZ, 4, 1, 4), item(Items.GOLD_NUGGET, 4, 2, 6), item(Items.GHAST_TEAR, 1, 1, 1))));
        // Goldmine der Borstlinge: die Truhe des Aufsehers und die Lore voller Erz
        this.accept("gold_mine", coins(LootTable.lootTable().withPool(crystals(6, 6)), 3, 10, 1, 4, 0.2f)
                .withPool(pool(3, 6, item(Items.GOLD_INGOT, 6, 2, 6), item(Items.GOLD_NUGGET, 6, 4, 12), item(Items.RAW_GOLD, 5, 2, 5),
                        item(Items.GILDED_BLACKSTONE, 3, 1, 3), item(Items.QUARTZ, 4, 2, 6), item(Items.GOLDEN_CARROT, 2, 1, 3),
                        item(Items.GOLDEN_HELMET, 1, 1, 1), item(Items.GOLD_BLOCK, 1, 1, 1)))
                .withPool(worn(Items.GOLDEN_PICKAXE, 0.5f)));
        this.accept("gold_mine_cart", LootTable.lootTable()
                .withPool(pool(3, 6, item(Items.RAW_GOLD, 6, 2, 6), item(Items.NETHER_GOLD_ORE, 5, 2, 6), item(Items.GOLD_NUGGET, 6, 3, 10),
                        item(Items.GILDED_BLACKSTONE, 3, 1, 3), item(Items.QUARTZ, 4, 2, 6), item(Items.COAL, 4, 2, 6), item(Items.BLACKSTONE, 3, 2, 6))));
        // Zerbrochene Brücke: die Zollstube und das Zollgut im Torhaus
        this.accept("broken_bridge", coins(LootTable.lootTable().withPool(crystals(8, 8)), 4, 12, 2, 5, 0.25f)
                .withPool(pool(3, 6, item(Items.GOLD_INGOT, 5, 1, 4), item(Items.IRON_INGOT, 4, 1, 4), item(Items.QUARTZ, 4, 2, 6),
                        item(Items.ARROW, 4, 4, 10), item(Items.CROSSBOW, 1, 1, 1), item(Items.BLAZE_ROD, 3, 1, 2), item(Items.MAGMA_CREAM, 3, 1, 2),
                        item(Items.EMERALD, 2, 1, 2), item(Cuisine.RUM.get(), 2, 1, 2)))
                .withPool(this.book(0.4f)));
        this.accept("broken_bridge_toll", LootTable.lootTable()
                .withPool(pool(2, 5, item(Items.GOLD_NUGGET, 6, 2, 8), item(ModItems.BRONZE_COIN.get(), 5, 1, 4), item(Items.QUARTZ, 4, 1, 4),
                        item(Cuisine.EMBER_CHILI.get(), 2, 1, 1), item(Cuisine.EMBER_PEPPER.get(), 4, 1, 4), item(Items.LEATHER, 3, 1, 2),
                        item(Items.STRING, 3, 1, 3))));
    }

    private void end() {
        var phasit = io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT.get();
        // Luftschiffwrack: die Kajüte des Kapitäns und die Ladung im Bauch
        this.accept("airship_wreck", coins(LootTable.lootTable().withPool(crystals(8, 8)), 3, 10, 1, 4, 0.2f)
                .withPool(pool(3, 6, item(ModItems.WAYSTONE_COMPASS.get(), 2, 1, 1), item(Items.MAP, 3, 1, 1), item(Items.SPYGLASS, 2, 1, 1), item(Items.CLOCK, 1, 1, 1),
                        item(Items.PAPER, 4, 2, 6), item(Items.STRING, 4, 2, 6), item(Items.PHANTOM_MEMBRANE, 3, 1, 3), item(Items.GOLD_INGOT, 3, 1, 3),
                        item(Items.ENDER_PEARL, 3, 1, 2), item(Cuisine.HARDTACK.get(), 4, 2, 5), item(Cuisine.RUM.get(), 3, 1, 2),
                        item(Cuisine.FLOAT_BERRIES.get(), 3, 1, 4)))
                .withPool(this.book(0.4f)));
        this.accept("airship_wreck_cargo", LootTable.lootTable()
                .withPool(pool(3, 6, item(Cuisine.HARDTACK.get(), 6, 2, 6), item(Cuisine.RUM.get(), 4, 1, 2), item(Items.STRING, 5, 2, 6),
                        item(Items.LEATHER, 4, 1, 3), item(Items.IRON_INGOT, 3, 1, 3), item(Items.COAL, 4, 2, 6), item(Items.GUNPOWDER, 3, 1, 3),
                        item(Items.FIREWORK_ROCKET, 3, 1, 4), item(Items.CHORUS_FRUIT, 4, 2, 6), item(Cuisine.FLOAT_BERRIES.get(), 3, 2, 5))));
        // Chorusgarten: die Truhe des Gärtners und die Vorratskammer
        this.accept("chorus_garden", coins(LootTable.lootTable().withPool(crystals(5, 6)), 2, 7, 0, 2, 0.05f)
                .withPool(pool(3, 6, item(Items.CHORUS_FRUIT, 6, 2, 6), item(Items.CHORUS_FLOWER, 3, 1, 2), item(Items.POPPED_CHORUS_FRUIT, 4, 2, 5),
                        item(Cuisine.FLOAT_BERRIES.get(), 6, 2, 6), item(Cuisine.CHORUS_JAM.get(), 4, 1, 2), item(Cuisine.FLOAT_BERRY_TART.get(), 2, 1, 1),
                        item(Items.BONE_MEAL, 4, 2, 6), item(Items.ENDER_PEARL, 2, 1, 1), item(Items.END_ROD, 3, 1, 3),
                        item(Items.DYE.pick(DyeColor.PURPLE), 3, 1, 3)))
                .withPool(worn(Items.IRON_HOE, 0.4f)));
        this.accept("chorus_garden_pantry", LootTable.lootTable()
                .withPool(pool(3, 6, item(Cuisine.CHORUS_JAM.get(), 5, 1, 3), item(Cuisine.FLOAT_BERRIES.get(), 7, 2, 6),
                        item(Cuisine.FLOAT_BERRY_TART.get(), 3, 1, 2), item(Items.POPPED_CHORUS_FRUIT, 4, 2, 5), item(Items.CHORUS_FRUIT, 5, 2, 6),
                        item(Items.SUGAR, 3, 1, 4), item(Items.GLASS_BOTTLE, 3, 1, 3), item(Items.BOWL, 2, 1, 2))));
        // Purpurwarte: die Truhe des Wächters oben auf der Plattform
        this.accept("purpur_watchtower", coins(LootTable.lootTable().withPool(crystals(8, 8)), 3, 9, 1, 3, 0.15f)
                .withPool(pool(3, 6, item(Items.ARROW, 5, 4, 12), item(Items.SPECTRAL_ARROW, 3, 2, 6), item(Items.END_ROD, 4, 1, 4),
                        item(Items.ENDER_PEARL, 4, 1, 3), item(Items.SPYGLASS, 2, 1, 1), item(Items.SHULKER_SHELL, 1, 1, 1),
                        item(Items.POPPED_CHORUS_FRUIT, 3, 1, 4), item(phasit, 2, 1, 2), item(Items.GOLD_INGOT, 3, 1, 3),
                        item(Items.EXPERIENCE_BOTTLE, 3, 1, 3), item(Cuisine.HARDTACK.get(), 3, 1, 3)))
                .withPool(worn(Items.CROSSBOW, 0.35f))
                .withPool(this.book(0.35f)));
        // Leerenangler: die Truhe in der Hütte und der Fang am Ende des Stegs
        this.accept("void_angler", coins(LootTable.lootTable().withPool(crystals(4, 6)), 2, 7, 0, 2, 0.05f)
                .withPool(pool(3, 6, item(Items.STRING, 5, 2, 6), item(io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies.ENDER_SALMON.item(), 5, 1, 3),
                        item(io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies.CHORUS_FISH.item(), 3, 1, 2),
                        item(io.github.sirschrolli.kingdomsatwar.registry.FishingItems.COOKED_FILLET.get(), 4, 1, 4), item(Cuisine.HARDTACK.get(), 4, 1, 4),
                        item(Cuisine.FLOAT_BERRIES.get(), 3, 1, 4), item(Items.ENDER_PEARL, 2, 1, 2), item(Items.LEAD, 2, 1, 1),
                        item(Items.LANTERN, 2, 1, 1), item(Items.CHORUS_FRUIT, 3, 1, 4)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(Items.FISHING_ROD).setWeight(3)
                                .apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.3f, 0.8f))))
                        .add(LootItem.lootTableItem(io.github.sirschrolli.kingdomsatwar.registry.FishingItems.rod(
                                io.github.sirschrolli.kingdomsatwar.fishing.RodType.IRON)).setWeight(1)
                                .apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.3f, 0.8f))))
                        .add(EmptyLootItem.emptyItem().setWeight(3))));
        this.accept("void_angler_catch", LootTable.lootTable()
                .withPool(pool(3, 6, item(io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies.ENDER_SALMON.item(), 7, 1, 3),
                        item(io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies.CHORUS_FISH.item(), 4, 1, 2),
                        item(io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies.VOID_RAY.item(), 1, 1, 1),
                        item(io.github.sirschrolli.kingdomsatwar.registry.FishingItems.COOKED_FILLET.get(), 3, 1, 3), item(Items.STRING, 3, 1, 3),
                        item(Items.CHORUS_FRUIT, 4, 1, 4), item(Items.BONE_MEAL, 2, 1, 3))));
        // Endsteinbruch: die Truhe der Steinmetze und die beladene Lore
        this.accept("end_quarry", coins(LootTable.lootTable().withPool(crystals(5, 5)), 2, 8, 0, 3, 0.1f)
                .withPool(pool(3, 6, item(phasit, 3, 1, 2), item(Items.END_STONE_BRICKS, 6, 4, 12), item(Items.PURPUR_BLOCK, 4, 2, 8),
                        item(Items.OBSIDIAN, 3, 1, 3), item(Items.IRON_INGOT, 4, 1, 3), item(Items.ENDER_PEARL, 2, 1, 1), item(Items.END_ROD, 3, 1, 3),
                        item(Cuisine.HARDTACK.get(), 3, 1, 3), item(Items.CRYING_OBSIDIAN, 1, 1, 1), item(Items.TORCH, 3, 2, 6)))
                .withPool(worn(Items.IRON_PICKAXE, 0.5f)));
        this.accept("end_quarry_cart", LootTable.lootTable()
                .withPool(pool(3, 6, item(Items.END_STONE, 8, 8, 24), item(Items.END_STONE_BRICKS, 6, 4, 12),
                        item(io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT_ORE.get(), 2, 1, 2), item(phasit, 2, 1, 2),
                        item(Items.OBSIDIAN, 4, 1, 4), item(Items.GRAVEL, 3, 2, 6), item(Items.PURPUR_BLOCK, 3, 2, 6))));
        // Drachengrab: die Gaben am Schrein neben dem Schädel
        LootPool.Builder scales = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).add(EmptyLootItem.emptyItem().setWeight(8));
        for (var scale : ModItems.DRAGON_SCALES.values()) {
            scales.add(LootItem.lootTableItem(scale.get()).setWeight(1));
        }
        this.accept("dragon_grave", coins(LootTable.lootTable().withPool(crystals(14, 14)), 4, 12, 2, 6, 0.3f)
                .withPool(pool(3, 5, item(Items.DRAGON_BREATH, 4, 1, 3), item(Items.ENDER_PEARL, 4, 1, 3), item(phasit, 3, 1, 3),
                        item(Items.EXPERIENCE_BOTTLE, 4, 1, 4), item(Items.BONE, 5, 2, 6), item(Items.BONE_BLOCK, 2, 1, 2),
                        item(Items.CRYING_OBSIDIAN, 2, 1, 2), item(Items.END_CRYSTAL, 1, 1, 1), item(Items.GOLDEN_APPLE, 1, 1, 1),
                        item(Items.SHULKER_SHELL, 1, 1, 1)))
                .withPool(scales)
                .withPool(this.book(0.6f)));
    }

    private void shadow() {
        // Inselkloster: die Sakristei hinter dem Altar, die Vorräte der Mönche, die Schreibstube
        this.accept("island_monastery", coins(LootTable.lootTable().withPool(crystals(10, 10)), 3, 10, 1, 4, 0.2f)
                .withPool(pool(3, 6, item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.MOONSILVER_INGOT.get(), 4, 1, 3),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.MOONSILVER_NUGGET.get(), 6, 2, 6),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.NIGHT_CRYSTAL_SHARD.get(), 4, 1, 3),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.SOUL_CRYSTAL.get(), 2, 1, 1), item(Items.CANDLE, 4, 1, 3),
                        item(Items.BOOK, 4, 1, 3), item(Items.PAPER, 3, 2, 5), item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.DUSK_BREAD.get(), 4, 1, 3),
                        item(Items.EXPERIENCE_BOTTLE, 2, 1, 2), item(Items.GOLDEN_APPLE, 1, 1, 1)))
                .withPool(this.book(0.5f)));
        this.accept("island_monastery_cellar", LootTable.lootTable()
                .withPool(pool(3, 6, item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.DUSK_BREAD.get(), 6, 1, 4),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.DUSKGRAIN.get(), 6, 2, 6),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.SOUL_BERRIES.get(), 5, 2, 5), item(Cuisine.SHADOW_TUBER.get(), 4, 1, 4),
                        item(Cuisine.SOUL_BERRY_PIE.get(), 2, 1, 1), item(Cuisine.DUSK_PORRIDGE.get(), 3, 1, 2), item(Cuisine.SHADOW_TUBER_STEW.get(), 2, 1, 1),
                        item(Items.CANDLE, 3, 1, 3), item(Items.WOOL.pick(DyeColor.GRAY), 2, 1, 2), item(Items.HONEY_BOTTLE, 2, 1, 2))));
        this.accept("island_monastery_scriptorium", LootTable.lootTable()
                .withPool(pool(3, 6, item(Items.PAPER, 6, 2, 8), item(Items.BOOK, 5, 1, 3), item(Items.INK_SAC, 4, 1, 3), item(Items.FEATHER, 4, 1, 3),
                        item(Items.WRITABLE_BOOK, 2, 1, 1), item(Items.MAP, 2, 1, 1), item(Items.CANDLE, 3, 1, 2), item(Items.GLOW_INK_SAC, 2, 1, 2)))
                .withPool(this.book(0.45f)));
        // Nachtkarawane: die Truhe des Händlers und die Waren aus allen Welten
        this.accept("night_caravan", coins(LootTable.lootTable().withPool(crystals(6, 6)), 4, 12, 2, 6, 0.3f)
                .withPool(pool(3, 6, item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.MOONSILVER_INGOT.get(), 4, 1, 3),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.NIGHT_CRYSTAL_SHARD.get(), 4, 1, 4),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ.get(), 4, 1, 4),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.SOUL_CRYSTAL.get(), 2, 1, 1), item(Items.EMERALD, 3, 1, 3),
                        item(Items.WOOL.pick(DyeColor.PURPLE), 3, 1, 3), item(Items.DYE.pick(DyeColor.PURPLE), 2, 1, 3), item(Items.LEAD, 2, 1, 1),
                        item(Items.SADDLE, 1, 1, 1), item(Items.SPYGLASS, 1, 1, 1),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.SHADOW_ESSENCE.get(), 2, 1, 2))));
        this.accept("night_caravan_goods", LootTable.lootTable()
                .withPool(pool(3, 6, item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.DUSK_BREAD.get(), 5, 1, 4),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.SOUL_BERRIES.get(), 5, 2, 5), item(Cuisine.SOUL_BERRY_PIE.get(), 2, 1, 1),
                        item(Cuisine.SHADOW_TUBER_STEW.get(), 2, 1, 1), item(Cuisine.RICE.get(), 3, 2, 5), item(Cuisine.EMBER_PEPPER.get(), 3, 1, 4),
                        item(Cuisine.FLOAT_BERRIES.get(), 3, 1, 4), item(Cuisine.HARDTACK.get(), 3, 1, 4), item(Items.SUGAR, 3, 1, 4),
                        item(Cuisine.RUM.get(), 2, 1, 2))));
        // Mondbrunnen: die Opfergaben auf dem Absatz
        this.accept("moon_well", coins(LootTable.lootTable().withPool(crystals(8, 10)), 3, 9, 1, 3, 0.15f)
                .withPool(pool(3, 5, item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.MOONSILVER_NUGGET.get(), 6, 3, 9),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.MOONSILVER_INGOT.get(), 3, 1, 2),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.NIGHT_CRYSTAL_SHARD.get(), 4, 1, 3),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.SOUL_CRYSTAL.get(), 2, 1, 1),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.STAR_BLOSSOM.get(), 3, 1, 3), item(Items.CANDLE, 3, 1, 3),
                        item(Items.EMERALD, 2, 1, 2), item(Items.GLISTERING_MELON_SLICE, 2, 1, 2)))
                .withPool(this.book(0.3f)));
        // Kräuterhütte: die Truhe der Kräuterkundigen und ihr Regal
        this.accept("herb_hut", coins(LootTable.lootTable().withPool(crystals(4, 8)), 2, 7, 0, 2, 0.05f)
                .withPool(pool(3, 6, item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.SOUL_BERRIES.get(), 6, 2, 6),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.GHOSTCAP.get(), 5, 1, 4),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.STAR_BLOSSOM.get(), 3, 1, 3), item(Cuisine.SHADOW_TUBER.get(), 4, 1, 4),
                        item(Items.GLASS_BOTTLE, 4, 1, 4), item(Items.GLOWSTONE_DUST, 3, 1, 3), item(Items.SUGAR, 3, 1, 3),
                        item(Items.FERMENTED_SPIDER_EYE, 2, 1, 1), item(Cuisine.DUSK_PORRIDGE.get(), 2, 1, 1),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.SHADOW_ESSENCE.get(), 2, 1, 2)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.between(1, 2))
                        .add(potion(Potions.HEALING, 3)).add(potion(Potions.REGENERATION, 2)).add(potion(Potions.NIGHT_VISION, 3))
                        .add(potion(Potions.SLOW_FALLING, 2)).add(EmptyLootItem.emptyItem().setWeight(3))));
        this.accept("herb_hut_shelf", LootTable.lootTable()
                .withPool(pool(3, 6, item(io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.GHOSTCAP.get(), 5, 1, 4),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.SOUL_BERRIES.get(), 5, 2, 5),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.DUSKGRAIN.get(), 4, 2, 6), item(Cuisine.SHADOW_TUBER.get(), 4, 1, 4),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.SOUL_REEDS.get(), 3, 1, 4),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.STAR_BLOSSOM.get(), 3, 1, 3), item(Items.BONE_MEAL, 3, 2, 6),
                        item(Items.BOWL, 2, 1, 2))));
        // Schattenbibliothek: die Truhe auf der Galerie und das Pult unten
        this.accept("shadow_library", coins(LootTable.lootTable().withPool(crystals(8, 16)), 3, 9, 1, 3, 0.15f)
                .withPool(pool(2, 4, item(Items.BOOK, 5, 2, 5), item(Items.PAPER, 4, 3, 8), item(Items.MAP, 2, 1, 1), item(Items.INK_SAC, 3, 1, 3),
                        item(Items.GLOW_INK_SAC, 2, 1, 2), item(Items.EXPERIENCE_BOTTLE, 4, 1, 4), item(Items.LAPIS_LAZULI, 4, 2, 6),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.SHADOW_ESSENCE.get(), 2, 1, 2), item(Items.AMETHYST_SHARD, 2, 1, 3)))
                .withPool(this.book(0.8f))
                .withPool(this.book(0.4f)));
        this.accept("shadow_library_desk", LootTable.lootTable()
                .withPool(pool(3, 6, item(Items.PAPER, 6, 2, 8), item(Items.BOOK, 5, 1, 3), item(Items.FEATHER, 4, 1, 3), item(Items.INK_SAC, 4, 1, 3),
                        item(Items.CANDLE, 3, 1, 2), item(Items.WRITABLE_BOOK, 1, 1, 1), item(Items.LAPIS_LAZULI, 2, 1, 3))));
        // Schwebende Einsiedelei: die Truhe des Sterndeuters
        this.accept("sky_hermitage", coins(LootTable.lootTable().withPool(crystals(8, 8)), 3, 9, 1, 3, 0.15f)
                .withPool(pool(3, 6, item(Items.SPYGLASS, 2, 1, 1), item(Items.MAP, 3, 1, 1), item(ModItems.WAYSTONE_COMPASS.get(), 2, 1, 1), item(Items.CLOCK, 1, 1, 1),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.STAR_BLOSSOM.get(), 3, 1, 3),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.MOONSILVER_NUGGET.get(), 4, 2, 6),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.NIGHT_CRYSTAL_SHARD.get(), 3, 1, 3), item(Items.PHANTOM_MEMBRANE, 2, 1, 2),
                        item(Items.FEATHER, 4, 2, 6), item(io.github.sirschrolli.kingdomsatwar.registry.ShadowItems.DUSK_BREAD.get(), 4, 1, 3),
                        item(Items.ENDER_PEARL, 1, 1, 1)))
                .withPool(this.book(0.4f)));
    }

    private void voidRealm() {
        var skyIron = io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_INGOT.get();
        var rawSkyIron = io.github.sirschrolli.kingdomsatwar.registry.VoidGear.RAW_SKY_IRON.get();
        var shard = io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_SHARD.get();
        // Leuchtfeuer: die Truhe des Wärters und das Lampenöl
        this.accept("void_beacon", coins(LootTable.lootTable().withPool(crystals(8, 8)), 3, 9, 1, 3, 0.15f)
                .withPool(pool(3, 6, item(skyIron, 3, 1, 2), item(rawSkyIron, 4, 1, 3), item(shard, 3, 1, 3), item(Items.GLOWSTONE_DUST, 4, 2, 6),
                        item(Items.MAP, 2, 1, 1), item(Items.SPYGLASS, 1, 1, 1), item(ModItems.WAYSTONE_COMPASS.get(), 2, 1, 1), item(Items.CANDLE, 3, 1, 3),
                        item(Cuisine.STAR_CANDY.get(), 3, 1, 3), item(Cuisine.STARFRUIT.get(), 4, 1, 3), item(Cuisine.PILGRIM_RATION.get(), 2, 1, 2)))
                .withPool(this.book(0.35f)));
        this.accept("void_beacon_oil", LootTable.lootTable()
                .withPool(pool(3, 6, item(Items.GLOWSTONE_DUST, 6, 2, 8), item(Items.GLOWSTONE, 2, 1, 2), item(Items.COAL, 4, 2, 6),
                        item(Items.GLASS_BOTTLE, 3, 1, 3), item(Items.SEA_LANTERN, 1, 1, 1), item(Items.PRISMARINE_CRYSTALS, 2, 1, 3),
                        item(Items.CANDLE, 3, 1, 3))));
        // Weltenarchiv: die Truhe des Archivars (mit Saatgut aus allen Welten) und das Fass mit Proben
        this.accept("world_archive", coins(LootTable.lootTable().withPool(crystals(12, 18)), 4, 12, 2, 6, 0.3f)
                .withPool(pool(2, 4, item(Items.BOOK, 5, 2, 5), item(Items.PAPER, 4, 3, 8), item(Items.MAP, 2, 1, 1), item(skyIron, 3, 1, 2),
                        item(shard, 3, 1, 3), item(Items.AMETHYST_SHARD, 3, 2, 5), item(Items.EXPERIENCE_BOTTLE, 4, 1, 4)))
                .withPool(pool(2, 4, item(Cuisine.RICE.get(), 3, 1, 4), item(Cuisine.EMBER_PEPPER.get(), 3, 1, 3), item(Cuisine.FLOAT_BERRIES.get(), 3, 1, 3),
                        item(Cuisine.SHADOW_TUBER.get(), 3, 1, 3), item(Cuisine.STARFRUIT.get(), 3, 1, 3), item(Cuisine.CHAOS_BEANS.get(), 2, 1, 3),
                        item(Cuisine.FAE_BERRIES.get(), 3, 1, 3), item(Cuisine.SEA_GRAPES.get(), 3, 1, 3)))
                .withPool(this.book(0.8f))
                .withPool(this.book(0.5f)));
        this.accept("world_archive_case", LootTable.lootTable()
                .withPool(pool(3, 6, item(Items.GRASS_BLOCK, 4, 1, 3), item(Items.SAND, 4, 1, 4), item(Items.PACKED_ICE, 3, 1, 3), item(Items.NETHERRACK, 3, 1, 4),
                        item(Items.END_STONE, 3, 1, 4), item(Items.PRISMARINE_SHARD, 3, 1, 4), item(Items.MYCELIUM, 2, 1, 2), item(Items.AMETHYST_SHARD, 3, 1, 3),
                        item(io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.SHADOW_GRASS.get(), 2, 1, 2))));
        // Sternenfloß: die Truhe des Steuermanns und die Ladung
        this.accept("star_raft", coins(LootTable.lootTable().withPool(crystals(6, 6)), 3, 9, 1, 3, 0.15f)
                .withPool(pool(3, 6, item(ModItems.WAYSTONE_COMPASS.get(), 2, 1, 1), item(Items.MAP, 3, 1, 1), item(Items.SPYGLASS, 1, 1, 1), item(Cuisine.STAR_CANDY.get(), 3, 1, 3),
                        item(Cuisine.STARFRUIT.get(), 4, 1, 3), item(Cuisine.HARDTACK.get(), 4, 1, 4), item(Cuisine.RUM.get(), 3, 1, 2), item(skyIron, 2, 1, 2),
                        item(Items.STRING, 3, 2, 5), item(Items.LEAD, 2, 1, 1))));
        this.accept("star_raft_cargo", LootTable.lootTable()
                .withPool(pool(3, 6, item(Cuisine.STARFRUIT.get(), 6, 2, 6), item(Cuisine.STARFRUIT_JUICE.get(), 3, 1, 2), item(Cuisine.STAR_CANDY.get(), 4, 1, 3),
                        item(Cuisine.PILGRIM_RATION.get(), 3, 1, 2), item(Cuisine.HARDTACK.get(), 4, 1, 4), item(Items.STRING, 3, 2, 5),
                        item(Items.LEATHER, 3, 1, 3), item(rawSkyIron, 2, 1, 2))));
        // Himmelstreppe: der Schatz im Pavillon hoch über der Leere
        LootPool.Builder boots = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(io.github.sirschrolli.kingdomsatwar.registry.VoidGear.STARWALKER_BOOTS.get()).setWeight(1)).add(EmptyLootItem.emptyItem().setWeight(7));
        this.accept("sky_stairs", coins(LootTable.lootTable().withPool(crystals(14, 14)), 5, 14, 3, 7, 0.4f)
                .withPool(pool(3, 5, item(skyIron, 4, 1, 3), item(shard, 3, 1, 3), item(Items.EXPERIENCE_BOTTLE, 4, 2, 5), item(Items.GOLDEN_APPLE, 2, 1, 1),
                        item(Items.DIAMOND, 1, 1, 1), item(Items.PHANTOM_MEMBRANE, 2, 1, 2), item(Items.ENDER_PEARL, 2, 1, 2)))
                .withPool(boots)
                .withPool(this.book(0.7f)));
        // Sternbrunnen: was die Reisenden in den Wunschbrunnen warfen
        this.accept("star_fountain", coins(LootTable.lootTable().withPool(crystals(10, 10)), 8, 20, 4, 10, 0.5f)
                .withPool(pool(2, 4, item(Items.EMERALD, 4, 1, 3), item(Items.AMETHYST_SHARD, 4, 2, 5), item(Items.GOLD_NUGGET, 5, 3, 9), item(Items.DIAMOND, 1, 1, 1),
                        item(shard, 2, 1, 2), item(Items.LAPIS_LAZULI, 3, 2, 5))));
        // Gestrandetes Lager: die Habe der Gestrandeten
        this.accept("stranded_camp", LootTable.lootTable().withPool(crystals(4, 4))
                .withPool(pool(3, 6, item(Items.WRITABLE_BOOK, 2, 1, 1), item(Items.MAP, 2, 1, 1), item(ModItems.WAYSTONE_COMPASS.get(), 2, 1, 1), item(Items.BREAD, 5, 1, 4),
                        item(Items.APPLE, 4, 1, 3), item(Items.COOKED_BEEF, 3, 1, 2), item(Items.TORCH, 4, 2, 8), item(Items.IRON_INGOT, 3, 1, 3),
                        item(Items.FLINT_AND_STEEL, 2, 1, 1), item(Items.OBSIDIAN, 2, 1, 3)))
                .withPool(worn(Items.IRON_SWORD, 0.4f)));
        this.accept("stranded_camp_crate", LootTable.lootTable()
                .withPool(pool(3, 6, item(Items.COAL, 4, 2, 6), item(Items.STRING, 3, 1, 4), item(Items.WOOL.pick(DyeColor.WHITE), 3, 1, 3),
                        item(Items.WHEAT_SEEDS, 4, 2, 6), item(Items.POTATO, 3, 1, 4), item(Items.CARROT, 3, 1, 4), item(Items.BONE_MEAL, 3, 2, 5),
                        item(Items.BREAD, 3, 1, 3), item(Items.OAK_SAPLING, 2, 1, 2))));
    }

    private void abyss() {
        // Verkehrtes Haus: die Truhe an der Decke und die Speisekammer
        this.accept("inverted_house", coins(LootTable.lootTable().withPool(crystals(6, 6)), 2, 8, 0, 3, 0.1f)
                .withPool(pool(3, 6, item(Items.BOOK, 3, 1, 2), item(Items.BREAD, 4, 1, 3), item(Items.APPLE, 4, 1, 3), item(Items.CANDLE, 3, 1, 3),
                        item(Items.STRING, 3, 1, 4), item(Items.IRON_INGOT, 3, 1, 3), item(Items.CLOCK, 1, 1, 1), item(ModItems.WAYSTONE_COMPASS.get(), 1, 1, 1),
                        item(Items.MAP, 2, 1, 1), item(Items.SLIME_BALL, 2, 1, 3), item(Items.GOLDEN_CARROT, 1, 1, 2)))
                .withPool(this.book(0.35f)));
        this.accept("inverted_house_pantry", LootTable.lootTable()
                .withPool(pool(3, 6, item(Items.BREAD, 5, 1, 4), item(Items.POTATO, 4, 1, 4), item(Items.CARROT, 4, 1, 4), item(Items.BEETROOT, 3, 1, 3),
                        item(Items.WHEAT, 3, 1, 4), item(Items.SUGAR, 3, 1, 3), item(Items.EGG, 3, 1, 3), item(Items.CAKE, 1, 1, 1))));
        // Kettenfeste: Rüstkammer, Zellen und der Hort des Kettenfürsten
        this.accept("chain_keep", coins(LootTable.lootTable().withPool(crystals(8, 6)), 3, 10, 1, 4, 0.2f)
                .withPool(pool(3, 6, item(Items.CHAINMAIL_HELMET, 2, 1, 1), item(Items.CHAINMAIL_CHESTPLATE, 2, 1, 1), item(Items.CHAINMAIL_LEGGINGS, 2, 1, 1),
                        item(Items.CHAINMAIL_BOOTS, 2, 1, 1), item(Items.IRON_INGOT, 4, 1, 3), item(Items.ARROW, 5, 4, 12), item(Items.IRON_CHAIN, 4, 1, 4),
                        item(Items.CROSSBOW, 1, 1, 1), item(Items.SHIELD, 2, 1, 1)))
                .withPool(worn(Items.IRON_SWORD, 0.4f)));
        this.accept("chain_keep_cell", LootTable.lootTable()
                .withPool(pool(2, 5, item(Items.BONE, 6, 1, 4), item(Items.ROTTEN_FLESH, 5, 1, 3), item(Items.IRON_NUGGET, 4, 1, 5), item(Items.IRON_CHAIN, 3, 1, 2),
                        item(Items.STRING, 3, 1, 3), item(Items.SKELETON_SKULL, 1, 1, 1))));
        this.accept("chain_keep_hoard", coins(LootTable.lootTable().withPool(crystals(14, 12)), 6, 16, 3, 7, 0.45f)
                .withPool(pool(3, 5, item(Items.GOLD_INGOT, 5, 2, 5), item(Items.DIAMOND, 2, 1, 2), item(Items.EMERALD, 3, 1, 3), item(Items.GOLDEN_APPLE, 1, 1, 1),
                        item(Items.NETHERITE_SCRAP, 1, 1, 1), item(Items.IRON_BLOCK, 1, 1, 1), item(Items.IRON_CHAIN, 3, 2, 5)))
                .withPool(this.book(0.6f)));
        // Pilgerrast: die Truhe des Wirts und die Speisekammer
        this.accept("pilgrim_rest", coins(LootTable.lootTable().withPool(crystals(5, 5)), 2, 8, 0, 3, 0.1f)
                .withPool(pool(3, 6, item(Cuisine.PILGRIM_RATION.get(), 6, 1, 4), item(Items.BREAD, 4, 1, 3), item(Items.MAP, 2, 1, 1), item(ModItems.WAYSTONE_COMPASS.get(), 2, 1, 1),
                        item(Items.TORCH, 4, 2, 6), item(Items.CANDLE, 3, 1, 3), item(Items.LEAD, 1, 1, 1), item(Items.HONEY_BOTTLE, 2, 1, 2),
                        item(Cuisine.HARDTACK.get(), 3, 1, 3)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(potion(Potions.WATER, 3)).add(potion(Potions.HEALING, 1)).add(potion(Potions.SLOW_FALLING, 2)).add(EmptyLootItem.emptyItem().setWeight(3))));
        this.accept("pilgrim_rest_pantry", LootTable.lootTable()
                .withPool(pool(3, 6, item(Cuisine.PILGRIM_RATION.get(), 5, 1, 3), item(Items.BREAD, 5, 1, 4), item(Items.APPLE, 4, 1, 3), item(Items.BAKED_POTATO, 4, 1, 4),
                        item(Items.COOKED_CHICKEN, 3, 1, 2), item(Cuisine.CHAOS_BEANS.get(), 2, 1, 3), item(Items.SWEET_BERRIES, 3, 2, 5))));
        // Glockenstuhl: die Truhe des Glöckners
        this.accept("bell_tower", coins(LootTable.lootTable().withPool(crystals(6, 6)), 3, 9, 1, 3, 0.15f)
                .withPool(pool(3, 6, item(Items.BELL, 1, 1, 1), item(Items.CANDLE, 3, 1, 3), item(Items.STRING, 3, 2, 5), item(Items.IRON_INGOT, 3, 1, 3),
                        item(Items.GOLD_NUGGET, 4, 2, 6), item(Items.AMETHYST_SHARD, 2, 1, 3), item(Items.NOTE_BLOCK, 1, 1, 1), item(Items.GOAT_HORN, 1, 1, 1),
                        item(Cuisine.PILGRIM_RATION.get(), 2, 1, 2)))
                .withPool(this.book(0.3f)));
        // Zerrissene Brücke: die Wachstube im Torhaus und der Zoll
        this.accept("torn_bridge", coins(LootTable.lootTable().withPool(crystals(8, 8)), 4, 12, 2, 5, 0.25f)
                .withPool(pool(3, 6, item(Items.GOLD_NUGGET, 5, 2, 8), item(Items.IRON_INGOT, 4, 1, 3), item(Items.ARROW, 5, 4, 10), item(Items.CROSSBOW, 1, 1, 1),
                        item(Items.STRING, 3, 1, 4), item(Items.LEATHER, 3, 1, 3), item(Items.EMERALD, 2, 1, 2), item(Cuisine.RUM.get(), 2, 1, 2)))
                .withPool(this.book(0.35f)));
        this.accept("torn_bridge_toll", LootTable.lootTable()
                .withPool(pool(2, 5, item(ModItems.BRONZE_COIN.get(), 5, 1, 4), item(Items.GOLD_NUGGET, 5, 2, 6), item(Items.IRON_NUGGET, 4, 2, 6),
                        item(Items.STRING, 3, 1, 3), item(Items.LEATHER, 3, 1, 2), item(Items.BREAD, 3, 1, 2))));
        // Schwebegarten: die Truhe des Gärtners auf der kleinen Insel
        this.accept("floating_garden", coins(LootTable.lootTable().withPool(crystals(6, 8)), 2, 7, 0, 2, 0.05f)
                .withPool(pool(3, 6, item(Cuisine.CHAOS_BEANS.get(), 5, 2, 5), item(Cuisine.FLOAT_BERRIES.get(), 4, 2, 5), item(Cuisine.FAE_BERRIES.get(), 4, 2, 5),
                        item(Cuisine.STARFRUIT.get(), 3, 1, 3), item(Items.HONEYCOMB, 3, 1, 3), item(Items.HONEY_BOTTLE, 3, 1, 2), item(Items.BONE_MEAL, 4, 2, 6),
                        item(Items.CHERRY_SAPLING, 2, 1, 1), item(Items.PINK_PETALS, 2, 1, 4), item(Cuisine.CHAOS_BEAN_STEW.get(), 2, 1, 1)))
                .withPool(worn(Items.SHEARS, 0.4f)));
    }
    private void urmeer() {
        // Galeone: die Truhe in der Kajüte des Kapitäns und die Ladung im Bauch
        this.accept("galleon", coins(LootTable.lootTable().withPool(crystals(10, 8)), 5, 14, 2, 6, 0.35f)
                .withPool(pool(3, 6, item(Items.GOLD_INGOT, 5, 2, 6), item(Items.EMERALD, 3, 1, 3), item(SeaBlocks.PEARL.get(), 4, 1, 3),
                        item(Items.HEART_OF_THE_SEA, 1, 1, 1), item(Items.NAUTILUS_SHELL, 3, 1, 2), item(Items.MAP, 2, 1, 1), item(ModItems.WAYSTONE_COMPASS.get(), 2, 1, 1),
                        item(Items.SPYGLASS, 1, 1, 1), item(Cuisine.RUM.get(), 3, 1, 2), item(Items.GOLDEN_APPLE, 1, 1, 1)))
                .withPool(worn(Items.TRIDENT, 0.08f))
                .withPool(this.book(0.5f)));
        this.accept("galleon_cargo", LootTable.lootTable()
                .withPool(pool(3, 6, item(Items.GUNPOWDER, 4, 2, 5), item(Items.IRON_INGOT, 3, 1, 3), item(Items.GOLD_NUGGET, 5, 3, 8),
                        item(Cuisine.HARDTACK.get(), 4, 1, 4), item(Cuisine.RUM.get(), 3, 1, 2), item(Items.STRING, 3, 2, 5), item(Items.PAPER, 3, 2, 5),
                        item(Items.COCOA_BEANS, 2, 2, 4), item(Items.SUGAR, 2, 1, 4), item(SeaBlocks.PEARL.get(), 2, 1, 2))));
        // Fischerinsel: die Truhe des Fischers und sein Fang
        this.accept("fisher_isle", coins(LootTable.lootTable().withPool(crystals(5, 5)), 2, 7, 0, 2, 0.05f)
                .withPool(pool(3, 6, item(Items.COD, 4, 1, 4), item(Items.SALMON, 4, 1, 3), item(Cuisine.SEA_GRAPES.get(), 4, 2, 5),
                        item(Cuisine.FISH_SOUP.get(), 2, 1, 2), item(Cuisine.SUSHI.get(), 2, 1, 2), item(Items.STRING, 3, 2, 5), item(Items.DRIED_KELP, 3, 2, 6),
                        item(Items.LEAD, 1, 1, 1), item(SeaBlocks.CRAB_MEAT.get(), 2, 1, 3), item(Items.NAME_TAG, 1, 1, 1)))
                .withPool(worn(Items.FISHING_ROD, 0.5f))
                .withPool(this.book(0.25f)));
        this.accept("fisher_isle_catch", LootTable.lootTable()
                .withPool(pool(3, 6, item(Items.COD, 5, 2, 5), item(Items.SALMON, 4, 1, 4), item(Items.TROPICAL_FISH, 2, 1, 2), item(Items.PUFFERFISH, 1, 1, 1),
                        item(Items.DRIED_KELP, 4, 3, 8), item(Cuisine.SEA_GRAPES.get(), 3, 2, 4), item(SeaBlocks.CRAB_MEAT.get(), 2, 1, 2), item(Items.INK_SAC, 2, 1, 3))));
        // Taucherglocke: die Kiste des Tauchers, seine Ausrüstung und die Vorräte draußen
        this.accept("diving_bell", coins(LootTable.lootTable().withPool(crystals(6, 6)), 3, 9, 1, 3, 0.15f)
                .withPool(pool(3, 6, item(Items.TURTLE_HELMET, 1, 1, 1), item(Items.COPPER_INGOT, 4, 2, 6), item(Items.IRON_INGOT, 3, 1, 3),
                        item(SeaBlocks.PEARL.get(), 3, 1, 2), item(SeaBlocks.GLOW_JELLY.get(), 3, 1, 3), item(Items.MAP, 2, 1, 1), item(ModItems.WAYSTONE_COMPASS.get(), 2, 1, 1),
                        item(Items.CLOCK, 1, 1, 1), item(Items.PRISMARINE_CRYSTALS, 3, 1, 4), item(Items.NAUTILUS_SHELL, 2, 1, 1)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(potion(Potions.WATER_BREATHING, 3)).add(potion(Potions.LONG_WATER_BREATHING, 2)).add(potion(Potions.NIGHT_VISION, 2))
                        .add(EmptyLootItem.emptyItem().setWeight(2))));
        this.accept("diving_bell_gear", LootTable.lootTable()
                .withPool(pool(2, 5, item(Items.COPPER_INGOT, 4, 2, 5), item(Items.IRON_CHAIN, 3, 1, 3), item(Items.LEAD, 2, 1, 2), item(Items.STRING, 3, 2, 5),
                        item(Items.GLASS, 3, 2, 5), item(Items.LANTERN, 2, 1, 2), item(Items.TORCH, 3, 2, 6), item(Cuisine.HARDTACK.get(), 3, 1, 3),
                        item(Items.DRIED_KELP, 3, 2, 5))));
        this.accept("diving_bell_crate", LootTable.lootTable()
                .withPool(pool(2, 5, item(Cuisine.HARDTACK.get(), 4, 1, 4), item(Items.DRIED_KELP, 4, 2, 6), item(Items.COPPER_INGOT, 3, 1, 4),
                        item(Items.COAL, 3, 1, 4), item(Items.STRING, 3, 1, 3), item(Cuisine.RUM.get(), 2, 1, 1))));
        // Forscherkuppel: die Truhe der Forscherin und ihre Proben (mit Meertrauben zum Anpflanzen)
        this.accept("research_dome", coins(LootTable.lootTable().withPool(crystals(6, 8)), 2, 8, 0, 3, 0.1f)
                .withPool(pool(3, 6, item(Items.BOOK, 4, 1, 3), item(Items.WRITABLE_BOOK, 2, 1, 1), item(Items.PAPER, 3, 2, 5), item(Items.GLASS_BOTTLE, 3, 1, 4),
                        item(SeaBlocks.GLOW_JELLY.get(), 4, 1, 3), item(SeaBlocks.PEARL.get(), 3, 1, 2), item(Items.PRISMARINE_CRYSTALS, 3, 1, 4),
                        item(Items.PRISMARINE_SHARD, 3, 1, 4), item(Items.SPYGLASS, 1, 1, 1), item(Items.EXPERIENCE_BOTTLE, 2, 1, 3), item(Cuisine.SEA_GRAPES.get(), 3, 2, 4)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(potion(Potions.WATER_BREATHING, 3)).add(potion(Potions.NIGHT_VISION, 2)).add(potion(Potions.SWIFTNESS, 1))
                        .add(EmptyLootItem.emptyItem().setWeight(2)))
                .withPool(this.book(0.45f)));
        this.accept("research_dome_samples", LootTable.lootTable()
                .withPool(pool(3, 6, item(Cuisine.SEA_GRAPES.get(), 5, 2, 6), item(Items.SEA_PICKLE, 3, 1, 3), item(Items.KELP, 3, 2, 5), item(Items.SEAGRASS, 2, 1, 3),
                        item(Items.TUBE_CORAL, 2, 1, 2), item(Items.BRAIN_CORAL_FAN, 2, 1, 2), item(SeaBlocks.GLOW_JELLY.get(), 3, 1, 2),
                        item(SeaBlocks.SHARK_TOOTH.get(), 2, 1, 2), item(Items.SPONGE, 1, 1, 1), item(Items.TURTLE_SCUTE, 1, 1, 1))));
        // Gezeitensäulen: die Opfergaben vor dem Altar
        this.accept("tide_pillars", coins(LootTable.lootTable().withPool(crystals(8, 8)), 4, 12, 1, 5, 0.3f)
                .withPool(pool(3, 6, item(SeaBlocks.PEARL.get(), 5, 1, 4), item(Items.NAUTILUS_SHELL, 3, 1, 2), item(Items.PRISMARINE_CRYSTALS, 3, 2, 5),
                        item(Items.GOLD_INGOT, 3, 1, 3), item(Items.EMERALD, 2, 1, 2), item(Items.HEART_OF_THE_SEA, 1, 1, 1), item(Items.DIAMOND, 1, 1, 1),
                        item(Items.SEA_LANTERN, 2, 1, 2), item(SeaBlocks.SHARK_TOOTH.get(), 2, 1, 2)))
                .withPool(this.book(0.5f)));
        // Treibgutfloß: was der Schiffbrüchige retten konnte, und eine treibende Kiste
        this.accept("drift_raft", coins(LootTable.lootTable().withPool(crystals(4, 5)), 1, 6, 0, 2, 0.05f)
                .withPool(pool(3, 6, item(Cuisine.HARDTACK.get(), 4, 1, 3), item(Cuisine.RUM.get(), 3, 1, 2), item(Items.STRING, 3, 2, 4), item(Items.STICK, 3, 2, 6),
                        item(Items.PAPER, 2, 1, 3), item(Items.MAP, 2, 1, 1), item(ModItems.WAYSTONE_COMPASS.get(), 2, 1, 1), item(Items.COD, 3, 1, 3), item(Items.DRIED_KELP, 3, 2, 5),
                        item(Items.BOWL, 2, 1, 2)))
                .withPool(worn(Items.STONE_AXE, 0.4f)));
        this.accept("drift_raft_crate", LootTable.lootTable()
                .withPool(pool(2, 5, item(Cuisine.HARDTACK.get(), 4, 1, 3), item(Items.STRING, 3, 1, 3), item(Items.COAL, 2, 1, 3), item(Items.GOLD_NUGGET, 3, 2, 5),
                        item(Items.GUNPOWDER, 2, 1, 2), item(Items.LEATHER, 2, 1, 2), item(Cuisine.RUM.get(), 2, 1, 1), item(Items.SUGAR, 2, 1, 3))));
    }
    private void fae() {
        // Pilzteestube: die Truhe der Wirte und die Speisekammer
        this.accept("mushroom_tea_house", coins(LootTable.lootTable().withPool(crystals(5, 6)), 2, 7, 0, 2, 0.05f)
                .withPool(pool(3, 6, item(Cuisine.FAE_TEA.get(), 5, 1, 3), item(Cuisine.GLIMMER_CUPCAKE.get(), 4, 1, 3), item(Cuisine.FAE_PANCAKES.get(), 3, 1, 2),
                        item(Items.CAKE, 1, 1, 1), item(Items.COOKIE, 4, 2, 6), item(Items.SUGAR, 3, 1, 4), item(Items.HONEY_BOTTLE, 2, 1, 2),
                        item(FaeBlocks.LANTERN_MUSHROOM.get(), 3, 1, 4), item(FaeBlocks.FAE_DUST.get(), 2, 1, 2)))
                .withPool(this.book(0.25f)));
        this.accept("mushroom_tea_house_pantry", LootTable.lootTable()
                .withPool(pool(3, 6, item(Cuisine.FAE_BERRIES.get(), 4, 2, 5), item(Items.SUGAR, 4, 2, 5), item(Items.EGG, 3, 1, 3), item(Items.WHEAT, 3, 2, 5),
                        item(Items.HONEY_BOTTLE, 2, 1, 2), item(Items.BROWN_MUSHROOM, 3, 1, 4), item(Items.RED_MUSHROOM, 3, 1, 4), item(Cuisine.FLOUR.get(), 3, 1, 4))));
        // Seepavillon: die Truhe der Feen
        this.accept("lake_pavilion", coins(LootTable.lootTable().withPool(crystals(6, 8)), 2, 8, 0, 3, 0.1f)
                .withPool(pool(3, 6, item(FaeBlocks.MOON_LILY_ITEM.get(), 4, 1, 3), item(FaeBlocks.MOONSTONE.get(), 3, 1, 3), item(FaeBlocks.FAE_DUST.get(), 4, 1, 4),
                        item(Cuisine.FAE_TEA.get(), 3, 1, 2), item(Items.AMETHYST_SHARD, 3, 1, 4), item(Items.GLOW_INK_SAC, 2, 1, 3), item(Items.NAME_TAG, 1, 1, 1),
                        item(Items.BOOK, 2, 1, 2)))
                .withPool(this.book(0.4f)));
        // Lebkuchenhaus: die Truhe im Käfig und die Vorräte der Hexe
        this.accept("gingerbread_house", coins(LootTable.lootTable().withPool(crystals(6, 6)), 3, 9, 1, 3, 0.15f)
                .withPool(pool(3, 6, item(Cuisine.GINGERBREAD.get(), 6, 2, 6), item(Items.COOKIE, 4, 3, 8), item(Items.SUGAR, 3, 2, 5), item(Cuisine.STAR_CANDY.get(), 3, 1, 3),
                        item(Cuisine.GLIMMER_CUPCAKE.get(), 3, 1, 2), item(Items.CAKE, 1, 1, 1), item(Items.GOLDEN_APPLE, 1, 1, 1), item(Items.EMERALD, 2, 1, 2)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(potion(Potions.HEALING, 2)).add(potion(Potions.SWIFTNESS, 2)).add(potion(Potions.INVISIBILITY, 1)).add(potion(Potions.LEAPING, 1))
                        .add(EmptyLootItem.emptyItem().setWeight(2)))
                .withPool(this.book(0.35f)));
        this.accept("gingerbread_house_pantry", LootTable.lootTable()
                .withPool(pool(3, 6, item(Items.SUGAR, 5, 2, 6), item(Items.EGG, 3, 1, 3), item(Items.WHEAT, 3, 2, 5), item(Items.COCOA_BEANS, 3, 1, 4),
                        item(Items.HONEY_BOTTLE, 2, 1, 2), item(Cuisine.FLOUR.get(), 4, 2, 5), item(Cuisine.GINGERBREAD.get(), 3, 1, 3))));
        // Feenmarkt: die Kasse am Edelsteinstand und die Ware der Händler
        this.accept("fae_market", coins(LootTable.lootTable().withPool(crystals(6, 8)), 4, 12, 1, 4, 0.2f)
                .withPool(pool(3, 6, item(FaeBlocks.MOONSTONE.get(), 4, 1, 4), item(Items.AMETHYST_SHARD, 4, 2, 6), item(Items.EMERALD, 3, 1, 3),
                        item(FaeBlocks.FAE_DUST.get(), 4, 2, 5), item(Items.GOLD_INGOT, 2, 1, 2), item(Items.DIAMOND, 1, 1, 1), item(Cuisine.FAE_TEA.get(), 2, 1, 2)))
                .withPool(this.book(0.4f)));
        this.accept("fae_market_goods", LootTable.lootTable()
                .withPool(pool(3, 6, item(Items.BREAD, 4, 1, 4), item(Cuisine.FAE_PANCAKES.get(), 3, 1, 2), item(Cuisine.GLIMMER_CUPCAKE.get(), 3, 1, 3),
                        item(Items.CAKE, 1, 1, 1), item(Items.MELON_SLICE, 4, 2, 6), item(Items.PUMPKIN_PIE, 3, 1, 2), item(Cuisine.FAE_BERRIES.get(), 4, 2, 5),
                        item(Items.SUGAR, 3, 1, 4), item(Items.COOKIE, 3, 2, 5))));
        // Kürbiskutsche: die Truhe der Reisenden und ihr Koffer
        this.accept("pumpkin_carriage", coins(LootTable.lootTable().withPool(crystals(6, 6)), 3, 10, 1, 3, 0.2f)
                .withPool(pool(3, 6, item(Items.PUMPKIN_PIE, 5, 1, 3), item(Items.PUMPKIN_SEEDS, 4, 2, 5), item(Items.GOLDEN_CARROT, 3, 1, 3),
                        item(Items.GOLD_NUGGET, 4, 3, 8), item(Items.GLASS_BOTTLE, 2, 1, 2), item(FaeBlocks.FAE_DUST.get(), 3, 1, 3), item(Items.CLOCK, 2, 1, 1),
                        item(Items.CAKE, 1, 1, 1)))
                .withPool(worn(Items.GOLDEN_BOOTS, 0.25f))
                .withPool(this.book(0.3f)));
        this.accept("pumpkin_carriage_trunk", LootTable.lootTable()
                .withPool(pool(2, 5, item(Items.LEATHER, 3, 1, 3), item(Items.STRING, 3, 1, 4), item(Items.BREAD, 4, 1, 3), item(Items.APPLE, 3, 1, 3),
                        item(Items.PAPER, 2, 1, 3), item(Items.FEATHER, 2, 1, 3), item(Cuisine.FAE_BERRIES.get(), 3, 1, 4))));
        // Dornenschloss: die Truhe in den Kammern, der Keller und der Schatz der Dornenkönigin
        this.accept("thorn_castle", coins(LootTable.lootTable().withPool(crystals(8, 8)), 4, 12, 1, 4, 0.25f)
                .withPool(pool(3, 6, item(Items.GOLD_INGOT, 4, 1, 4), item(Items.EMERALD, 3, 1, 3), item(FaeBlocks.MOONSTONE.get(), 3, 1, 3),
                        item(Items.AMETHYST_SHARD, 3, 2, 5), item(Items.BOOK, 3, 1, 3), item(Items.CANDLE, 3, 1, 3), item(Items.NAME_TAG, 1, 1, 1),
                        item(Items.GOLDEN_APPLE, 1, 1, 1)))
                .withPool(this.book(0.5f)));
        this.accept("thorn_castle_cellar", LootTable.lootTable()
                .withPool(pool(2, 5, item(Items.BREAD, 4, 1, 3), item(Cuisine.FAE_BERRIES.get(), 3, 2, 5), item(Items.GLASS_BOTTLE, 2, 1, 3), item(Items.COAL, 3, 1, 4),
                        item(Items.STRING, 2, 1, 3), item(Items.BONE, 2, 1, 3), item(Cuisine.FAE_TEA.get(), 2, 1, 1))));
        this.accept("thorn_castle_treasury", coins(LootTable.lootTable().withPool(crystals(14, 12)), 6, 16, 3, 7, 0.45f)
                .withPool(pool(3, 5, item(Items.DIAMOND, 2, 1, 2), item(Items.GOLD_INGOT, 5, 2, 6), item(Items.EMERALD, 4, 2, 4), item(FaeBlocks.MOONSTONE.get(), 4, 2, 5),
                        item(Items.GOLDEN_APPLE, 2, 1, 1), item(Items.TOTEM_OF_UNDYING, 1, 1, 1)))
                .withPool(this.book(0.7f)));
    }
}
