package io.github.sirschrolli.kingdomsatwar.registry;

import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Erze von 2.0:
 * <ul>
 *     <li><b>Mithril</b> – tief in der Oberwelt (im Tiefenschiefer, selten): ein helles, leichtes Silbermetall mit einem
 *     Schimmer wie Mondlicht auf Wasser. Daraus schnelle, leichte Werkzeuge (zwischen Eisen und Diamant, aber so hart wie
 *     Diamant zu brauchen) – und der Rahmen des Rucksacks.</li>
 *     <li><b>Steinsalz</b> – in der Oberwelt in mittlerer Tiefe, häufig: rosig-weiße Kristalle im Stein. Gibt Salz für die
 *     Küche (Salzfisch, Pökelfleisch, Salzkartoffeln) und für den Trank der Steinhaut.</li>
 *     <li><b>Rosenquarz</b> – im Feenstein des Feenreichs: blassrosa Kristalle, die leise leuchten. Zutat des Trankes der
 *     Läuterung.</li>
 *     <li><b>Seesilber</b> – im Gezeitenstein am Grund des Urmeers: ein blaugrünes Silber, das nie rostet.</li>
 *     <li><b>Chaoseisen</b> – im Chaosgestein des Abgrunds: schwarzes Eisen mit violett glimmenden Adern, schwer und zäh.
 *     Seesilber und Chaoseisen machen aus dem Rucksack den großen Rucksack.</li>
 * </ul>
 */
public final class Minerals {
    private Minerals() {}

    /** Lädt die Klasse (Registrierung der Blöcke und Gegenstände). */
    public static void init() {}

    // =====================================================================================
    // Mithril
    // =====================================================================================

    public static final DeferredBlock<DropExperienceBlock> MITHRIL_ORE = ore("mithril_ore", false, 2, 5, 0, 4.0f);
    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_MITHRIL_ORE = ore("deepslate_mithril_ore", true, 2, 5, 0, 5.5f);
    public static final DeferredItem<Item> RAW_MITHRIL = item("raw_mithril", UnaryOperator.identity());
    public static final DeferredItem<Item> MITHRIL_INGOT = item("mithril_ingot", p -> p.rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> MITHRIL_NUGGET = item("mithril_nugget", UnaryOperator.identity());
    public static final DeferredBlock<Block> MITHRIL_BLOCK = storage("mithril_block", MapColor.QUARTZ, SoundType.METAL, 0);

    /** Mithril: leicht und schnell (Abbau wie Diamant, Haltbarkeit zwischen Eisen und Diamant, gut zu verzaubern). */
    public static final ToolMaterial MITHRIL_TOOLS = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1100, 9.5f, 2.5f, 22,
            ModTags.Items.MITHRIL_TOOL_MATERIALS);
    public static final DeferredItem<Item> MITHRIL_SWORD = tool("mithril_sword", p -> p.sword(MITHRIL_TOOLS, 3.0f, -2.2f));
    public static final DeferredItem<Item> MITHRIL_PICKAXE = tool("mithril_pickaxe", p -> p.pickaxe(MITHRIL_TOOLS, 1.0f, -2.6f));
    public static final DeferredItem<Item> MITHRIL_AXE = tool("mithril_axe", p -> p.axe(MITHRIL_TOOLS, 5.5f, -2.9f));
    public static final DeferredItem<Item> MITHRIL_SHOVEL = tool("mithril_shovel", p -> p.shovel(MITHRIL_TOOLS, 1.5f, -2.8f));
    public static final DeferredItem<Item> MITHRIL_HOE = tool("mithril_hoe", p -> p.hoe(MITHRIL_TOOLS, -2.5f, 0.0f));

    /** Die Mithrilwerkzeuge. */
    public static List<DeferredItem<Item>> mithrilTools() {
        return List.of(MITHRIL_SWORD, MITHRIL_PICKAXE, MITHRIL_AXE, MITHRIL_SHOVEL, MITHRIL_HOE);
    }

    // =====================================================================================
    // Steinsalz
    // =====================================================================================

    public static final DeferredBlock<DropExperienceBlock> ROCK_SALT_ORE = ore("rock_salt_ore", false, 0, 2, 0, 2.5f);
    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_ROCK_SALT_ORE = ore("deepslate_rock_salt_ore", true, 0, 2, 0, 4.0f);
    public static final DeferredItem<Item> SALT = item("salt", UnaryOperator.identity());
    public static final DeferredBlock<Block> SALT_BLOCK = ModBlocks.blockWithItem("salt_block", Block::new,
            p -> p.mapColor(MapColor.TERRACOTTA_WHITE).instrument(NoteBlockInstrument.BASEDRUM).strength(1.2f, 3.0f).sound(SoundType.CALCITE),
            UnaryOperator.identity(), ModBlocks.RESOURCE_TAB);

    // =====================================================================================
    // Rosenquarz
    // =====================================================================================

    public static final DeferredBlock<DropExperienceBlock> ROSE_QUARTZ_ORE = ModBlocks.blockWithItem("rose_quartz_ore",
            p -> new DropExperienceBlock(UniformInt.of(3, 6), p),
            p -> p.mapColor(MapColor.COLOR_PINK).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(3.0f, 3.0f)
                    .sound(SoundType.CALCITE).lightLevel(s -> 4),
            UnaryOperator.identity(), ModBlocks.RESOURCE_TAB);
    public static final DeferredItem<Item> ROSE_QUARTZ = item("rose_quartz", p -> p.rarity(Rarity.UNCOMMON));
    public static final DeferredBlock<Block> ROSE_QUARTZ_BLOCK = ModBlocks.blockWithItem("rose_quartz_block", Block::new,
            p -> p.mapColor(MapColor.COLOR_PINK).instrument(NoteBlockInstrument.CHIME).requiresCorrectToolForDrops().strength(3.0f, 6.0f)
                    .sound(SoundType.AMETHYST).lightLevel(s -> 6),
            UnaryOperator.identity(), ModBlocks.RESOURCE_TAB);

    // =====================================================================================
    // Seesilber
    // =====================================================================================

    public static final DeferredBlock<DropExperienceBlock> SEA_SILVER_ORE = ModBlocks.blockWithItem("sea_silver_ore",
            p -> new DropExperienceBlock(UniformInt.of(1, 4), p),
            p -> p.mapColor(MapColor.COLOR_CYAN).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(3.5f, 4.0f),
            UnaryOperator.identity(), ModBlocks.RESOURCE_TAB);
    public static final DeferredItem<Item> RAW_SEA_SILVER = item("raw_sea_silver", UnaryOperator.identity());
    public static final DeferredItem<Item> SEA_SILVER_INGOT = item("sea_silver_ingot", p -> p.rarity(Rarity.UNCOMMON));
    public static final DeferredBlock<Block> SEA_SILVER_BLOCK = storage("sea_silver_block", MapColor.COLOR_CYAN, SoundType.METAL, 0);

    // =====================================================================================
    // Chaoseisen
    // =====================================================================================

    public static final DeferredBlock<DropExperienceBlock> CHAOS_IRON_ORE = ModBlocks.blockWithItem("chaos_iron_ore",
            p -> new DropExperienceBlock(UniformInt.of(2, 6), p),
            p -> p.mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(4.5f, 9.0f)
                    .sound(SoundType.DEEPSLATE).lightLevel(s -> 3),
            UnaryOperator.identity(), ModBlocks.RESOURCE_TAB);
    public static final DeferredItem<Item> RAW_CHAOS_IRON = item("raw_chaos_iron", UnaryOperator.identity());
    public static final DeferredItem<Item> CHAOS_IRON_INGOT = item("chaos_iron_ingot", p -> p.rarity(Rarity.RARE));
    public static final DeferredBlock<Block> CHAOS_IRON_BLOCK = storage("chaos_iron_block", MapColor.COLOR_BLACK, SoundType.NETHERITE_BLOCK, 2);

    // =====================================================================================

    private static DeferredBlock<DropExperienceBlock> ore(String name, boolean deepslate, int minXp, int maxXp, int light, float hardness) {
        return ModBlocks.blockWithItem(name, p -> new DropExperienceBlock(UniformInt.of(minXp, maxXp), p),
                p -> p.mapColor(deepslate ? MapColor.DEEPSLATE : MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
                        .strength(hardness, 3.0f).sound(deepslate ? SoundType.DEEPSLATE : SoundType.STONE).lightLevel(s -> light),
                UnaryOperator.identity(), ModBlocks.RESOURCE_TAB);
    }

    private static DeferredBlock<Block> storage(String name, MapColor color, SoundType sound, int light) {
        return ModBlocks.blockWithItem(name, Block::new,
                p -> p.mapColor(color).instrument(NoteBlockInstrument.IRON_XYLOPHONE).requiresCorrectToolForDrops().strength(5.0f, 6.0f)
                        .sound(sound).lightLevel(s -> light),
                UnaryOperator.identity(), ModBlocks.RESOURCE_TAB);
    }

    private static DeferredItem<Item> item(String name, UnaryOperator<Item.Properties> properties) {
        DeferredItem<Item> item = ModItems.ITEMS.registerSimpleItem(name, properties);
        ModItems.RESOURCE_TAB.add(item);
        return item;
    }

    private static DeferredItem<Item> tool(String name, UnaryOperator<Item.Properties> properties) {
        DeferredItem<Item> item = ModItems.ITEMS.registerSimpleItem(name, p -> properties.apply(p).rarity(Rarity.UNCOMMON));
        ModItems.EQUIPMENT_TAB.add(item);
        return item;
    }
}
