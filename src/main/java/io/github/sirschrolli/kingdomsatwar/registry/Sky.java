package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.item.sky.MeteorBladeItem;
import io.github.sirschrolli.kingdomsatwar.sky.MeteoriteEntity;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Himmel und Jahreszeiten: der Blutmondsplitter (seit 2.4.0); Meteoriten, Meteoreisen und die Meteorklinge (seit 2.4.2).
 */
public final class Sky {
    private Sky() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Ein Splitter des Blutmonds: manchmal die Beute eines Monsters, das in einer Blutmondnacht erschien. */
    public static final DeferredItem<Item> BLOOD_MOON_SHARD = tab(ModItems.ITEMS.registerItem("blood_moon_shard", Item::new,
            () -> new Item.Properties().rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("blood_moon_shard", 2))));

    // =====================================================================================
    // Meteoriten (2.4.2)
    // =====================================================================================

    /** Was die Meteorklinge ausbessert. */
    public static final TagKey<Item> REPAIRS_METEOR_BLADE = TagKey.create(Registries.ITEM, KingdomsAtWar.id("repairs_meteor_blade"));

    /**
     * Ein Meteorit: schwarzes, schweres Gestein mit glühenden Rissen, das in einer Sternschnuppennacht vom Himmel fiel – nur mit
     * einer Eisenspitzhacke abzubauen, dann bleibt ein Brocken Meteoreisen.
     */
    public static final DeferredBlock<Block> METEORITE = block("meteorite", () -> Block.Properties.of().mapColor(MapColor.COLOR_BLACK)
            .instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(12.0f, 1200.0f).sound(SoundType.ANCIENT_DEBRIS)
            .lightLevel(state -> 5), Rarity.UNCOMMON);
    /** Ein Block aus Meteoreisen: neun Barren, dunkel und mit feinen Mustern. */
    public static final DeferredBlock<Block> METEORIC_IRON_BLOCK = block("meteoric_iron_block", () -> Block.Properties.of()
            .mapColor(MapColor.COLOR_GRAY).instrument(NoteBlockInstrument.IRON_XYLOPHONE).requiresCorrectToolForDrops().strength(6.0f, 8.0f)
            .sound(SoundType.METAL), Rarity.UNCOMMON);

    public static final DeferredItem<Item> RAW_METEORIC_IRON = tab(ModItems.ITEMS.registerItem("raw_meteoric_iron", Item::new,
            () -> new Item.Properties().rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("raw_meteoric_iron", 1))));
    public static final DeferredItem<Item> METEORIC_IRON_INGOT = tab(ModItems.ITEMS.registerItem("meteoric_iron_ingot", Item::new,
            () -> new Item.Properties().rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("meteoric_iron_ingot", 1))));

    /** Meteoreisen: fester als Diamant, nicht ganz so zäh wie Netherit. */
    public static final ToolMaterial METEOR_MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1900, 8.0f, 4.0f, 15,
            REPAIRS_METEOR_BLADE);
    /** Die Meteorklinge: schwer und dunkel; wer mit ihr aus dem Sprung zuschlägt, schlägt ein wie ein Meteorit. */
    public static final DeferredItem<MeteorBladeItem> METEOR_BLADE = ModItems.ITEMS.registerItem("meteor_blade", MeteorBladeItem::new,
            () -> new Item.Properties().sword(METEOR_MATERIAL, 3.0f, -2.6f).rarity(Rarity.EPIC).fireResistant()
                    .component(DataComponents.LORE, ModItems.lore("meteor_blade", 2)));

    static {
        ModItems.EQUIPMENT_TAB.add(METEOR_BLADE);
    }

    /** Der fallende Meteorit: eine glühende Kugel mit Feuerschweif, die vom Himmel stürzt und einschlägt. */
    public static final DeferredHolder<EntityType<?>, EntityType<MeteoriteEntity>> METEORITE_ENTITY = ModEntities.ENTITIES.registerEntityType(
            "meteorite", MeteoriteEntity::new, MobCategory.MISC,
            builder -> builder.sized(1.2f, 1.2f).noLootTable().clientTrackingRange(16).updateInterval(1).fireImmune());

    private static DeferredBlock<Block> block(String name, Supplier<Block.Properties> properties, Rarity rarity) {
        DeferredBlock<Block> block = ModBlocks.BLOCKS.registerBlock(name, Block::new, properties);
        ModItems.ITEMS.registerSimpleBlockItem(name, block, p -> p.rarity(rarity));
        ModItems.RESOURCE_TAB.add(block);
        return block;
    }

    private static <T extends Supplier<? extends ItemLike>> T tab(T entry) {
        ModItems.RESOURCE_TAB.add(entry);
        return entry;
    }
}
