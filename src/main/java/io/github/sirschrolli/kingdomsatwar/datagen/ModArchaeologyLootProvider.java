package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Archaeology;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.UniformContainerBase;
import net.minecraft.world.level.storage.loot.functions.ListOperation;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.functions.SetLoreFunction;
import net.minecraft.world.level.storage.loot.functions.SetNameFunction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Was man mit dem Pinsel freilegt:
 * <ul>
 *   <li>aus dem Kies (bzw. Sand) eines Drachennests Schuppen der Art, Eierschalen-Fragmente, Goldkrümel aus dem Drachenhort,
 *   Knochen – und selten die Rune des Elements;</li>
 *   <li>seit 3.3.9 in einer Ausgrabung der alten Königreiche Knochen, Scherben, Ziegel, alte Münzen, die Tontafeln mit der
 *   Geschichte der alten Könige und – selten – ein Bruchstück ihrer Krone oder eine Statuette; in den zwei besonderen Blöcken
 *   jeder Grabung eher die Kostbarkeiten. Etwa ein Bruchstück je Grabung: Für die ganze Krone braucht es einige Grabungen.</li>
 *   <li>in den Dünenruinen dasselbe mit dem Sand der Wüste (Lapis, Goldkrümel, seltener ein Bruchstück).</li>
 * </ul>
 */
public class ModArchaeologyLootProvider implements LootTableSubProvider {
    /** So viele Zeilen Text hat jede Tontafel (unter der Zeile „Tafel n von 6“). */
    public static final int TABLET_LINES = 3;

    private final LootTableSubProvider.Context output;

    public ModArchaeologyLootProvider(LootTableSubProvider.Context output) {
        this.output = output;
    }

    @Override
    public void run() {
        ModLootTables.DRAGON_NEST_ARCHAEOLOGY.forEach((type, key) -> this.output.accept(key, LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(ContextIntProviders.exactly(1))
                        .add(LootItem.lootTableItem(ModItems.DRAGON_SCALES.get(type).get()).setWeight(5))
                        .add(LootItem.lootTableItem(ModItems.DRACONIUM.get()).setWeight(2))
                        .add(LootItem.lootTableItem(Items.GOLD_NUGGET).setWeight(4))
                        .add(LootItem.lootTableItem(ModItems.GEMSTONE.get()).setWeight(2))
                        .add(LootItem.lootTableItem(Items.BONE).setWeight(4))
                        .add(LootItem.lootTableItem(ModItems.BRONZE_COIN.get()).setWeight(2)
                                .apply(SetItemCountFunction.setCount(ContextIntProviders.between(2, 5)))))));

        // die Ausgrabung (3.3.9): gewöhnlich – meist Knochen, Scherben, Ziegel und Münzen; je Block etwa jedes zwölfte Mal ein
        // Bruchstück der Krone (Reif, Zacke, Edelstein, Lilie gleich oft), jedes achte Mal eine Tontafel
        LootPool.Builder common = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(item(Items.BONE, 8, 1, 2))
                .add(item(Items.GOLD_NUGGET, 5, 1, 3))
                .add(item(Items.BRICK, 4, 1, 2))
                .add(item(Items.COAL, 3, 1, 2))
                .add(item(Items.FLOWER_POT, 2, 1, 1))
                .add(item(ModItems.BRONZE_COIN.get(), 4, 2, 4))
                .add(item(Archaeology.ANCIENT_COIN.get(), 6, 1, 1))
                .add(item(Items.ARMS_UP_POTTERY_SHERD, 1, 1, 1))
                .add(item(Items.HEART_POTTERY_SHERD, 1, 1, 1))
                .add(item(Items.PRIZE_POTTERY_SHERD, 1, 1, 1))
                .add(item(Items.SHEAF_POTTERY_SHERD, 1, 1, 1))
                .add(item(Items.EMERALD, 1, 1, 1))
                .add(item(Archaeology.STATUETTE.get(), 1, 1, 1));
        tablets(common, 1);
        fragments(common, 1);
        this.output.accept(ModLootTables.DIG_SITE, LootTable.lootTable().withPool(common));

        // die zwei besonderen Blöcke jeder Grabung (über der Ecke des Mosaiks, in der Wand am Grab): eher die Kostbarkeiten
        LootPool.Builder rare = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(item(Archaeology.STATUETTE.get(), 3, 1, 1))
                .add(item(Archaeology.ANCIENT_COIN.get(), 4, 1, 2))
                .add(item(ModItems.GEMSTONE.get(), 2, 1, 1))
                .add(item(Items.EMERALD, 2, 1, 1))
                .add(item(Items.GOLD_INGOT, 1, 1, 1));
        tablets(rare, 1);
        fragments(rare, 3);
        this.output.accept(ModLootTables.DIG_SITE_RARE, LootTable.lootTable().withPool(rare));

        // die Dünenruine: was die alten Königreiche im Sand der Wüste zurückließen
        LootPool.Builder dune = LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                .add(item(Items.BONE, 6, 1, 2))
                .add(item(Items.GOLD_NUGGET, 6, 1, 3))
                .add(item(Items.LAPIS_LAZULI, 3, 1, 2))
                .add(item(Archaeology.ANCIENT_COIN.get(), 4, 1, 1))
                .add(item(Items.ARCHER_POTTERY_SHERD, 1, 1, 1))
                .add(item(Items.SKULL_POTTERY_SHERD, 1, 1, 1))
                .add(item(Items.DANGER_POTTERY_SHERD, 1, 1, 1))
                .add(item(Items.EMERALD, 1, 1, 1));
        tablets(dune, 1);
        fragments(dune, 1);
        this.output.accept(ModLootTables.DUNE_RUIN_ARCHAEOLOGY, LootTable.lootTable().withPool(dune));
    }

    private static UniformContainerBase.Builder<?> item(ItemLike item, int weight, int min, int max) {
        UniformContainerBase.Builder<?> entry = LootItem.lootTableItem(item).setWeight(weight);
        return min == 1 && max == 1 ? entry : entry.apply(SetItemCountFunction.setCount(ContextIntProviders.between(min, max)));
    }

    /** Die sechs Tontafeln, jede mit diesem Gewicht. */
    static LootPool.Builder tablets(LootPool.Builder pool, int weight) {
        for (int i = 1; i <= Archaeology.TABLETS; i++) {
            pool.add(tablet(i).setWeight(weight));
        }
        return pool;
    }

    /** Die vier Bruchstücke der Krone, jedes mit diesem Gewicht. */
    private static LootPool.Builder fragments(LootPool.Builder pool, int weight) {
        for (DeferredItem<Item> fragment : Archaeology.fragments()) {
            pool.add(LootItem.lootTableItem(fragment.get()).setWeight(weight));
        }
        return pool;
    }

    /**
     * Die Tontafel {@code i} (1 bis 6): ihr Titel als Name („Tontafel: Die Gründung“), statt der allgemeinen Beschreibung „Tafel i von
     * 6“ und ihre drei Zeilen der Geschichte.
     */
    static UniformContainerBase.Builder<?> tablet(int i) {
        SetLoreFunction.Builder lore = SetLoreFunction.setLore().setMode(ListOperation.ReplaceAll.INSTANCE)
                .addLine(Component.translatable("lore.kingdomsatwar.clay_tablet.number", i, Archaeology.TABLETS)
                        .withStyle(style -> style.withColor(0x8C8C8C).withItalic(false)));
        for (int line = 1; line <= TABLET_LINES; line++) {
            lore.addLine(Component.translatable("lore.kingdomsatwar.clay_tablet." + i + "." + line)
                    .withStyle(style -> style.withColor(0xD2BE96).withItalic(true)));
        }
        return LootItem.lootTableItem(Archaeology.CLAY_TABLET.get())
                .apply(SetNameFunction.setName(Component.translatable("item.kingdomsatwar.clay_tablet." + i), SetNameFunction.Target.ITEM_NAME))
                .apply(lore);
    }
}
