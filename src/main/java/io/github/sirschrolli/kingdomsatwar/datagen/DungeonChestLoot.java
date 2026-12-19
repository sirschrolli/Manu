package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.ModChestLootProvider.coins;
import static io.github.sirschrolli.kingdomsatwar.datagen.ModChestLootProvider.crystals;
import static io.github.sirschrolli.kingdomsatwar.datagen.ModChestLootProvider.cursed;
import static io.github.sirschrolli.kingdomsatwar.datagen.ModChestLootProvider.item;
import static io.github.sirschrolli.kingdomsatwar.datagen.ModChestLootProvider.pool;
import static io.github.sirschrolli.kingdomsatwar.datagen.ModChestLootProvider.riddleMap;

import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessoryItem;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.spoils.DungeonEnchantments;
import io.github.sirschrolli.kingdomsatwar.loot.DungeonDepthCondition;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction;
import net.minecraft.world.level.storage.loot.functions.EnchantWithLevelsFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemDamageFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.floats.ContextFloatProviders;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;

/**
 * Die Truhen der Dungeons (seit 3.2.5; seit 3.2.7 Etage für Etage besser). Oben ist es karg: Eisen, Pfeile, Proviant, in den
 * Schatzkammern etwas Gold. Jede Ebene tiefer legt etwas drauf (ein Pool je Ebene, der dort und tiefer gezogen wird – siehe
 * {@link DungeonDepthCondition}): mehr Gold und Edelsteine, Diamanten, zuunterst Netheritschrott, verzauberte Ausrüstung erst aus
 * Eisen, tiefer aus Diamant und immer stärker verzaubert, Bücher, die Bücher der Tiefe – und die Beute der Dungeonart, die es nur in
 * ihren eigenen Dungeons gibt (Gruft, Schmiede, Eis, Versunkenes: je eine Waffe und ein Kleinod, dazu die alten Waffen in ihrer
 * Heimat). Sehr selten und nur tief unten: die Grabesruhe, der Ring der Spiegelbilder, der Talisman der Wahrheit. (Was die Truhen
 * oben karg macht, mildert {@link io.github.sirschrolli.kingdomsatwar.loot.LeanLootModifier} Ebene für Ebene.)
 */
final class DungeonChestLoot {
    /** Die tiefste mögliche Ebene. */
    static final int DEEPEST = DungeonPlan.MAX_FLOORS - 1;

    private final LootTableSubProvider.Context output;
    private final HolderGetter<Enchantment> enchantments;

    DungeonChestLoot(LootTableSubProvider.Context output, HolderGetter<Enchantment> enchantments) {
        this.output = output;
        this.enchantments = enchantments;
    }

    void register() {
        var mark = net.minecraft.world.level.storage.loot.functions.SetComponentsFunction.setComponent(
                io.github.sirschrolli.kingdomsatwar.registry.Dungeons.DUNGEON_LOOT.get(), net.minecraft.util.Unit.INSTANCE);

        // ---- die Kammern: oben Eisen, Pfeile, Proviant – tiefer mehr Gold, Edelsteine, verzaubertes Eisen und Diamant
        LootTable.Builder room = coins(LootTable.lootTable().withPool(crystals(3, 4)), 1, 6, 0, 1, 0.0f)
                .withPool(pool(2, 4, item(Items.IRON_INGOT, 5, 1, 3), item(Items.IRON_NUGGET, 5, 2, 7), item(Items.GOLD_NUGGET, 4, 2, 6),
                        item(Items.ARROW, 5, 3, 9), item(Items.BREAD, 4, 1, 3), item(Items.COOKED_BEEF, 3, 1, 2), item(Items.TORCH, 4, 2, 6),
                        item(Items.BONE, 4, 1, 4), item(Items.STRING, 3, 1, 3), item(Items.COAL, 3, 1, 4), item(Items.GUNPOWDER, 2, 1, 3),
                        item(ModItems.STEEL_INGOT.get(), 2, 1, 1), item(Items.GOLDEN_CARROT, 1, 1, 2)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(Items.IRON_SWORD).setWeight(2).apply(SetItemDamageFunction.setDamage(ContextFloatProviders.between(0.3f, 0.8f))))
                        .add(LootItem.lootTableItem(Items.CHAINMAIL_HELMET).setWeight(1))
                        .add(LootItem.lootTableItem(Items.SHIELD).setWeight(1))
                        .add(EmptyLootItem.emptyItem().setWeight(12)))
                .withPool(this.minorSpoils(0.06f, 0))
                .withPool(rare(DungeonSpoils.DEPTH_COMPASS.get(), 0.008f));
        perFloor(room, 1, k -> coinPool(k, 0.4f));
        perFloor(room, 1, k -> hoard(k, 0.3f));
        perFloor(room, 3, k -> this.gear(k, 0.03f));
        perFloor(room, 3, k -> this.book(k, 0.04f));
        perFloor(room, 3, k -> this.majorSpoils(0.004f));
        themedPerFloor(room, 3, 0.0015f);
        this.output.accept(ModLootTables.DUNGEON_ROOM, room.apply(mark));

        // ---- die Schatzkammern in den Sackgassen: Gold, Edelsteine, mitunter ein Buch – je tiefer, desto reicher
        LootTable.Builder treasure = coins(LootTable.lootTable().withPool(crystals(8, 6)), 3, 9, 1, 3, 0.1f)
                .withPool(pool(3, 5, item(Items.GOLD_INGOT, 5, 1, 4), item(Items.EMERALD, 4, 1, 3), item(ModItems.GEMSTONE.get(), 3, 1, 2),
                        item(Items.DIAMOND, 1, 1, 1), item(Items.EXPERIENCE_BOTTLE, 3, 1, 4), item(Items.IRON_INGOT, 4, 2, 5),
                        item(Items.GOLDEN_APPLE, 1, 1, 1), item(Items.ENDER_PEARL, 2, 1, 2), item(Items.AMETHYST_SHARD, 2, 2, 5)))
                .withPool(chance(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(Items.BOOK).apply(EnchantRandomlyFunction.randomApplicableEnchantment(this.enchantments))), 0.25f))
                .withPool(riddleMap(0.08f))
                .withPool(this.minorSpoils(0.35f, 4))
                .withPool(this.majorSpoils(0.04f))
                .withPool(rare(DungeonSpoils.DEPTH_COMPASS.get(), 0.03f))
                .withPool(cursed(0.08f));   // seit 3.6.3: verfluchte Waffen und Rüstungen (die Kargheit nimmt die meisten wieder)
        perFloor(treasure, 1, k -> coinPool(k, 0.7f));
        perFloor(treasure, 1, k -> hoard(k, 0.55f));
        perFloor(treasure, 1, k -> this.gear(k, 0.05f));
        perFloor(treasure, 2, k -> this.book(k, 0.06f));
        perFloor(treasure, 2, k -> this.depthBook(0.015f));
        perFloor(treasure, 2, k -> crystals(2, 2));
        perFloor(treasure, 1, k -> this.majorSpoils(0.01f));
        themedPerFloor(treasure, 1, 0.008f);
        perFloor(treasure, 3, k -> rare(AccessoryItems.get(Accessory.MIRROR_RING), 0.002f));
        perFloor(treasure, 4, k -> this.graveRest(0.0025f));
        this.output.accept(ModLootTables.DUNGEON_TREASURE, treasure.apply(mark));

        // ---- die verborgenen Kammern: mehr als in den Schatzkammern
        LootTable.Builder secret = coins(LootTable.lootTable().withPool(crystals(10, 8)), 4, 12, 2, 4, 0.2f)
                .withPool(pool(3, 6, item(Items.GOLD_INGOT, 5, 2, 5), item(Items.EMERALD, 4, 2, 4), item(ModItems.GEMSTONE.get(), 3, 1, 3),
                        item(Items.DIAMOND, 2, 1, 2), item(Items.EXPERIENCE_BOTTLE, 3, 2, 5), item(Items.ENDER_PEARL, 2, 1, 2),
                        item(Items.AMETHYST_SHARD, 3, 2, 6), item(io.github.sirschrolli.kingdomsatwar.registry.Mirrors.MIRROR_SHARD.get(), 2, 1, 2),
                        item(Items.GOLDEN_APPLE, 2, 1, 1)))
                .withPool(chance(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(Items.BOOK).apply(this.enchanted(12, 24))), 0.5f))
                .withPool(this.minorSpoils(0.5f, 5))
                .withPool(this.majorSpoils(0.08f))
                .withPool(rare(DungeonSpoils.RETURN_SCROLL.get(), 0.02f))
                .withPool(rare(DungeonSpoils.DEPTH_COMPASS.get(), 0.05f))
                .withPool(cursed(0.12f));
        perFloor(secret, 1, k -> coinPool(k, 0.7f));
        perFloor(secret, 1, k -> hoard(k, 0.6f));
        perFloor(secret, 1, k -> this.gear(k, 0.08f));
        perFloor(secret, 2, k -> this.book(k, 0.08f));
        perFloor(secret, 2, k -> this.depthBook(0.02f));
        perFloor(secret, 2, k -> crystals(2, 2));
        perFloor(secret, 1, k -> this.majorSpoils(0.015f));
        themedPerFloor(secret, 1, 0.012f);
        perFloor(secret, 3, k -> rare(AccessoryItems.get(Accessory.MIRROR_RING), 0.004f));
        perFloor(secret, 3, k -> this.graveRest(0.003f));
        perFloor(secret, 4, k -> rare(AccessoryItems.get(Accessory.TRUTH_TALISMAN), 0.003f));
        this.output.accept(ModLootTables.DUNGEON_SECRET, secret.apply(mark));

        // ---- die verschlossene Schatztruhe (seit 3.2.5): nur mit einem Gewölbeschlüssel – darin das Beste der Ebene
        LootTable.Builder locked = coins(LootTable.lootTable().withPool(crystals(14, 10)), 5, 14, 3, 6, 0.3f)
                .withPool(pool(3, 5, item(Items.GOLD_INGOT, 5, 2, 6), item(Items.DIAMOND, 3, 1, 3), item(Items.EMERALD, 4, 2, 5),
                        item(ModItems.GEMSTONE.get(), 4, 1, 3), item(Items.EXPERIENCE_BOTTLE, 3, 2, 6), item(Items.GOLDEN_APPLE, 2, 1, 1)))
                .withPool(this.majorSpoils(0.4f))
                .withPool(this.minorSpoils(1.0f, 5))
                .withPool(rare(DungeonSpoils.RETURN_SCROLL.get(), 0.06f))
                .withPool(rare(DungeonSpoils.DEPTH_COMPASS.get(), 0.06f))
                .withPool(cursed(0.1f));
        themedPools(locked, 0, 0.05f);
        perFloor(locked, 1, k -> coinPool(k, 0.8f));
        perFloor(locked, 1, k -> hoard(k, 0.7f));
        perFloor(locked, 1, k -> this.gear(k, 0.12f));
        perFloor(locked, 1, k -> this.book(k, 0.1f));
        perFloor(locked, 1, k -> this.depthBook(0.03f));
        perFloor(locked, 2, k -> crystals(2, 2));
        perFloor(locked, 1, k -> this.majorSpoils(0.04f));
        themedPerFloor(locked, 1, 0.02f);
        perFloor(locked, 3, k -> rare(AccessoryItems.get(Accessory.MIRROR_RING), 0.005f));
        perFloor(locked, 2, k -> this.graveRest(0.005f));
        perFloor(locked, 4, k -> rare(AccessoryItems.get(Accessory.TRUTH_TALISMAN), 0.004f));
        this.output.accept(ModLootTables.DUNGEON_LOCKED, locked.apply(mark));

        // ---- die Schatzkammer hinter dem Endgegner (die wird nicht gekürzt): viel – und je tiefer der Dungeon, desto mehr
        LootTable.Builder vault = coins(LootTable.lootTable().withPool(crystals(16, 12)), 6, 16, 3, 7, 0.5f)
                .withPool(pool(4, 7, item(Items.GOLD_INGOT, 5, 3, 7), item(Items.DIAMOND, 3, 1, 3), item(Items.EMERALD, 4, 2, 6),
                        item(ModItems.GEMSTONE.get(), 4, 1, 3), item(Items.EXPERIENCE_BOTTLE, 3, 3, 8), item(Items.GOLDEN_APPLE, 2, 1, 2),
                        item(Items.NETHERITE_SCRAP, 1, 1, 1), item(Items.GOLD_BLOCK, 1, 1, 1)))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(Items.BOOK).apply(this.enchanted(20, 30))))
                .withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(Items.DIAMOND_SWORD).setWeight(2).apply(this.enchanted(15, 28)))
                        .add(LootItem.lootTableItem(Items.DIAMOND_AXE).setWeight(1).apply(this.enchanted(15, 28)))
                        .add(LootItem.lootTableItem(Items.DIAMOND_HELMET).setWeight(1).apply(this.enchanted(15, 28)))
                        .add(LootItem.lootTableItem(Items.DIAMOND_LEGGINGS).setWeight(1).apply(this.enchanted(15, 28)))
                        .add(LootItem.lootTableItem(Items.CROSSBOW).setWeight(1).apply(this.enchanted(15, 28)))
                        .add(EmptyLootItem.emptyItem().setWeight(6)))
                .withPool(rare(Items.ENCHANTED_GOLDEN_APPLE, 0.04f))
                .withPool(this.majorSpoils(1.0f))
                .withPool(this.minorSpoils(1.0f, 4))
                .withPool(rare(DungeonSpoils.RETURN_SCROLL.get(), 0.05f))
                .withPool(rare(AccessoryItems.get(Accessory.MIRROR_RING), 0.01f))
                .withPool(this.graveRest(0.01f))
                .withPool(rare(AccessoryItems.get(Accessory.TRUTH_TALISMAN), 0.008f))
                .withPool(cursed(0.2f));
        themedPools(vault, 0, 0.15f);
        perFloor(vault, 1, k -> coinPool(k, 0.9f));
        perFloor(vault, 1, k -> hoard(k, 0.8f));
        perFloor(vault, 3, k -> this.gear(k, 0.2f));
        perFloor(vault, 3, k -> this.book(k, 0.15f));
        perFloor(vault, 2, k -> this.depthBook(0.04f));
        perFloor(vault, 2, k -> crystals(2, 2));
        themedPerFloor(vault, 2, 0.04f);
        perFloor(vault, 5, k -> this.majorSpoils(0.5f));
        perFloor(vault, 4, k -> rare(AccessoryItems.get(Accessory.MIRROR_RING), 0.003f));
        perFloor(vault, 4, k -> this.graveRest(0.004f));
        perFloor(vault, 5, k -> rare(AccessoryItems.get(Accessory.TRUTH_TALISMAN), 0.004f));
        this.output.accept(ModLootTables.DUNGEON_VAULT, vault.apply(mark));
    }

    // =====================================================================================
    // Etage für Etage
    // =====================================================================================

    /** Ein Pool je Ebene ab {@code from} (wenigstens der zweiten): Er wird dort und auf allen tieferen gezogen. */
    private static void perFloor(LootTable.Builder table, int from, IntFunction<LootPool.Builder> pool) {
        for (int k = Math.max(1, from); k <= DEEPEST; k++) {
            LootPool.Builder built = pool.apply(k);
            if (built != null) {
                table.withPool(built.when(DungeonDepthCondition.deep(k)));
            }
        }
    }

    /** Die Beute der Dungeonart: je Ebene ab {@code from} ein Pool je Art (nur in ihren eigenen Dungeons). */
    private static void themedPerFloor(LootTable.Builder table, int from, float chance) {
        for (int k = Math.max(1, from); k <= DEEPEST; k++) {
            for (DungeonTheme theme : DungeonTheme.values()) {
                table.withPool(themed(theme, chance).when(DungeonDepthCondition.deep(k, theme)));
            }
        }
    }

    /** Die Beute der Dungeonart auf jeder Ebene (ab {@code from}). */
    private static void themedPools(LootTable.Builder table, int from, float chance) {
        for (DungeonTheme theme : DungeonTheme.values()) {
            table.withPool(themed(theme, chance).when(DungeonDepthCondition.deep(from, theme)));
        }
    }

    /** Ein paar Bronzemünzen mehr, die Ebene {@code k} drauflegt. */
    private static LootPool.Builder coinPool(int k, float chance) {
        return chance(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).add(item(ModItems.BRONZE_COIN.get(), 1, 1, 1 + k)), chance);
    }

    /**
     * Gold und Edelsteine, die Ebene {@code k} drauflegt: oben noch Eisen, Redstone und Lapis, dann immer mehr Edelsteine und Diamanten,
     * ab der vierten Ebene Goldblöcke, zuunterst Netheritschrott.
     */
    static LootPool.Builder hoard(int k, float chance) {
        LootPool.Builder pool = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(item(Items.GOLD_INGOT, 8 - k, 1, 1 + (k + 1) / 2))
                .add(item(Items.EMERALD, 5, 1, 1 + k / 2))
                .add(item(Items.EXPERIENCE_BOTTLE, 4, 1, 1 + k / 2))
                .add(item(ModItems.GEMSTONE.get(), 1 + k, 1, 1 + k / 3))
                .add(item(Items.AMETHYST_SHARD, 3, 2, 3 + k));
        if (k <= 2) {
            pool.add(item(Items.IRON_INGOT, 4, 1, 3)).add(item(Items.REDSTONE, 3, 2, 6)).add(item(Items.LAPIS_LAZULI, 3, 2, 6));
        }
        if (k >= 2) {
            pool.add(item(Items.DIAMOND, k - 1, 1, 1 + k / 4));
        }
        if (k >= 3) {
            pool.add(item(Items.GOLDEN_APPLE, 1, 1, 1));
        }
        if (k >= 4) {
            pool.add(item(Items.GOLD_BLOCK, k - 3, 1, 1));
        }
        if (k >= 5) {
            pool.add(item(Items.NETHERITE_SCRAP, k - 4, 1, 1));
        }
        return chance(pool, chance);
    }

    /**
     * Ein verzaubertes Stück der Ebene {@code k}: oben aus Eisen, ab der dritten Ebene auch aus Diamant, ab der fünften nur noch Diamant –
     * und je tiefer, desto stärker verzaubert (Stufen {@code 5 + 4k} bis {@code 12 + 5k}, höchstens 39).
     */
    private LootPool.Builder gear(int k, float chance) {
        int min = 5 + 4 * k;
        int max = Math.min(39, 12 + 5 * k);
        List<Item> pieces = k <= 2
                ? List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS,
                        Items.BOW, Items.CROSSBOW)
                : k <= 4
                ? List.of(Items.DIAMOND_SWORD, Items.DIAMOND_HELMET, Items.DIAMOND_BOOTS, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS,
                        Items.IRON_AXE, Items.BOW, Items.CROSSBOW)
                : List.of(Items.DIAMOND_SWORD, Items.DIAMOND_AXE, Items.DIAMOND_PICKAXE, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE,
                        Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, Items.BOW, Items.CROSSBOW);
        LootPool.Builder pool = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1));
        for (Item piece : pieces) {
            pool.add(LootItem.lootTableItem(piece).apply(this.enchanted(min, max)));
        }
        return chance(pool, chance);
    }

    /** Ein verzaubertes Buch der Ebene {@code k} (wie am Zaubertisch, je tiefer, desto mehr Stufen). */
    private LootPool.Builder book(int k, float chance) {
        return chance(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(Items.BOOK).apply(this.enchanted(5 + 4 * k, Math.min(39, 10 + 5 * k)))), chance);
    }

    /** Ein Buch der Tiefe – alle außer der Grabesruhe (die liegt nur für sich, siehe {@link #graveRest}). */
    private LootPool.Builder depthBook(float chance) {
        return chance(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(Items.BOOK).apply(EnchantRandomlyFunction.randomEnchantment()
                        .withOneOf(this.enchantments.getOrThrow(ModTags.Enchantments.LOOT_DUNGEON_COMMON)))), chance);
    }

    /** Seit 3.2.7 sehr selten und nur tief unten: das Buch der Grabesruhe. */
    private LootPool.Builder graveRest(float chance) {
        return chance(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(Items.BOOK).apply(EnchantRandomlyFunction.randomEnchantment()
                        .withOneOf(HolderSet.direct(this.enchantments.getOrThrow(DungeonEnchantments.GRAVE_REST))))), chance);
    }

    /** Die Beute einer Dungeonart: die Waffen (Gewicht 3) und das Kleinod (Gewicht 2). */
    static LootPool.Builder themed(DungeonTheme theme, float chance) {
        LootPool.Builder pool = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1));
        for (Item item : DungeonSpoils.themed(theme)) {
            pool.add(LootItem.lootTableItem(item).setWeight(item instanceof AccessoryItem ? 2 : 3));
        }
        return chance(pool, chance);
    }

    /**
     * Die großen Stücke, die es in allen Dungeons gibt (seit 3.2.5): ein Teil der Wächterrüstung, das Seelenglöckchen, das
     * Fallenfinder-Amulett. (Seit 3.2.7 liegen die Waffen bei ihrer Dungeonart, der Ring der Spiegelbilder und der Talisman der
     * Wahrheit für sich und nur tief unten.)
     */
    private LootPool.Builder majorSpoils(float chance) {
        LootPool.Builder pool = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(DungeonSpoils.SOUL_CHIME.get()).setWeight(2))
                .add(LootItem.lootTableItem(AccessoryItems.get(Accessory.TRAP_FINDER_AMULET)).setWeight(2));
        for (var piece : DungeonSpoils.wardenSet()) {
            pool.add(LootItem.lootTableItem(piece.get()).setWeight(2));
        }
        return chance(pool, chance);
    }

    /** Die Schätze der Dungeons (Goldkelch, Edelsteinschatulle, Juwelenkrone) und – mit Gewicht {@code books} – ein Buch der Tiefe. */
    private LootPool.Builder minorSpoils(float chance, int books) {
        LootPool.Builder pool = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(LootItem.lootTableItem(DungeonSpoils.GOLDEN_CHALICE.get()).setWeight(4))
                .add(LootItem.lootTableItem(DungeonSpoils.GEM_CASKET.get()).setWeight(3))
                .add(LootItem.lootTableItem(DungeonSpoils.JEWELED_CROWN.get()).setWeight(2));
        if (books > 0) {
            pool.add(LootItem.lootTableItem(Items.BOOK).setWeight(books).apply(EnchantRandomlyFunction.randomEnchantment()
                    .withOneOf(this.enchantments.getOrThrow(ModTags.Enchantments.LOOT_DUNGEON_COMMON))));
        }
        return chance(pool, chance);
    }

    /** Ein seltenes Stück, mit {@code chance}. */
    private static LootPool.Builder rare(ItemLike item, float chance) {
        return chance(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1)).add(LootItem.lootTableItem(item)), chance);
    }

    private static LootPool.Builder chance(LootPool.Builder pool, float chance) {
        return chance < 1.0f ? pool.when(LootItemRandomChanceCondition.randomChance(chance)) : pool;
    }

    /** Verzaubert wie am Zaubertisch mit {@code min}–{@code max} Stufen. */
    private EnchantWithLevelsFunction.Builder enchanted(int min, int max) {
        return EnchantWithLevelsFunction.enchantWithLevels(this.enchantments, ContextIntProviders.between(min, max));
    }
}
