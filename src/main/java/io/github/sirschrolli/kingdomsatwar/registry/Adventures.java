package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.block.WagonWheelBlock;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Abenteuer (seit 3.1): was zu den Questreihen gehört – die Schatulle der Karawane, die der Hauptmann einer Bande bei sich trägt,
 * und das Wagenrad (bei der überfallenen Karawane, zum Bauen); seit 3.1.1 die Labrys des Minotaurus und sein Spawn-Ei (das Wesen
 * selbst steht in {@link ModEntities}, sein Labyrinth in {@code worldgen.site}).
 */
public final class Adventures {
    private Adventures() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Die Schatulle der Karawane: das Diebesgut, das der Hauptmann der Bande bei sich trug – zurück zum Gildenherold damit. */
    public static final DeferredItem<Item> CARAVAN_CASKET = add(ModItems.ITEMS.registerSimpleItem("caravan_casket",
            p -> p.stacksTo(1).rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("caravan_casket", 2))));

    /** Ein Wagenrad: liegt, lehnt oder hängt. */
    public static final DeferredBlock<WagonWheelBlock> WAGON_WHEEL = ModBlocks.blockWithItem("wagon_wheel", WagonWheelBlock::new,
            p -> p.mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(1.5f).sound(SoundType.WOOD).noOcclusion().ignitedByLava(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("wagon_wheel", 1)), ModBlocks.KINGDOM_TAB);

    // =====================================================================================
    // Labyrinth und Minotaurus (3.1.1)
    // =====================================================================================

    /** Werkstoff der Labrys: Bronze und Stahl – wie Eisen zu schärfen, aber zäher. */
    public static final ToolMaterial LABRYS_MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 820, 6.5f, 3.0f, 14,
            ItemTags.IRON_TOOL_MATERIALS);

    /**
     * Die Labrys: die Doppelaxt des Minotaurus – eine Axt (fällt Bäume, schält Stämme), schwer und langsam, jeder Hieb sitzt; sie
     * spaltet Schilde (fünf Sekunden lang taugen sie nichts).
     */
    public static final DeferredItem<Item> LABRYS = gear(ModItems.ITEMS.registerSimpleItem("labrys",
            p -> p.axe(LABRYS_MATERIAL, 8.0f, -3.25f).rarity(Rarity.RARE).component(DataComponents.LORE, ModItems.lore("labrys", 2))));

    /** Das Spawn-Ei des Minotaurus (im Kreativ-Tab „Legenden“ bei den anderen Mini-Bossen). */
    public static final DeferredItem<SpawnEggItem> MINOTAUR_SPAWN_EGG = legend(ModItems.ITEMS.registerItem("minotaur_spawn_egg", SpawnEggItem::new,
            p -> p.spawnEgg(ModEntities.MINOTAUR.get())));

    // =====================================================================================
    // Piraten (3.1.3)
    // =====================================================================================

    /** Werkstoff des Entermessers: Eisen – kurz und breit, schnell geführt. */
    public static final ToolMaterial CUTLASS_MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 300, 6.0f, 2.0f, 14,
            ItemTags.IRON_TOOL_MATERIALS);

    /**
     * Das Entermesser: der kurze, breite, leicht gebogene Säbel der Piraten mit Korb um die Hand – ein Schwert, so stark wie eines
     * aus Eisen, dafür schneller geführt und haltbarer. Selten bei Piraten zu finden; seit 1.0 Beta 11 (beim Testen gewünscht) auch an
     * der Werkbank herzustellen (zwei Eisenbarren schräg, ein Goldbarren als Korb, ein Stock).
     */
    public static final DeferredItem<Item> CUTLASS = gear(ModItems.ITEMS.registerSimpleItem("cutlass",
            p -> p.sword(CUTLASS_MATERIAL, 3.0f, -2.2f).rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("cutlass", 1))));

    /** Die Spawn-Eier der Piraten (im Tab der Königreiche bei den Banditen). */
    public static final DeferredItem<SpawnEggItem> PIRATE_SPAWN_EGG = addTo(ModItems.ITEMS.registerItem("pirate_spawn_egg", SpawnEggItem::new,
            p -> p.spawnEgg(ModEntities.PIRATE.get())));
    public static final DeferredItem<SpawnEggItem> PIRATE_CAPTAIN_SPAWN_EGG = addTo(ModItems.ITEMS.registerItem("pirate_captain_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(ModEntities.PIRATE_CAPTAIN.get())));

    private static <T extends Item> DeferredItem<T> addTo(DeferredItem<T> item) {
        ModItems.KINGDOM_TAB.add(item);
        return item;
    }

    private static <T extends Item> DeferredItem<T> gear(DeferredItem<T> item) {
        ModItems.EQUIPMENT_TAB.add(item);
        return item;
    }

    private static <T extends Item> DeferredItem<T> legend(DeferredItem<T> item) {
        ForgeBlocks.TAB.add(item);
        return item;
    }

    private static DeferredItem<Item> add(DeferredItem<Item> item) {
        ModItems.KINGDOM_TAB.add(item);
        return item;
    }
}
