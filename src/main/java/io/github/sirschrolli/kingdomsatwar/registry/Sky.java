package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.festival.FestivalEntity;
import io.github.sirschrolli.kingdomsatwar.item.sky.MeteorBladeItem;
import io.github.sirschrolli.kingdomsatwar.sky.MeteoriteEntity;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jspecify.annotations.Nullable;

/**
 * Himmel und Jahreszeiten: der Blutmondsplitter (seit 2.4.0); Meteoriten, Meteoreisen und die Meteorklinge (seit 2.4.2); die
 * Leckereien der Dorffeste und der Festplatz (seit 2.4.3).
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

    /**
     * Die Meteorarmbrust (1.0 Beta 11, beim Testen gewünscht): doppelt so haltbar wie eine gewöhnliche, schwerer zu spannen, ihre
     * Bolzen glühen und schlagen mit einer kleinen Druckwelle ein (siehe {@link io.github.sirschrolli.kingdomsatwar.item.sky.MeteorGear}).
     */
    public static final DeferredItem<io.github.sirschrolli.kingdomsatwar.item.sky.MeteorCrossbowItem> METEOR_CROSSBOW = ModItems.ITEMS.registerItem(
            "meteor_crossbow", io.github.sirschrolli.kingdomsatwar.item.sky.MeteorCrossbowItem::new,
            () -> new Item.Properties().durability(930).repairable(REPAIRS_METEOR_BLADE).enchantable(1).rarity(Rarity.EPIC).fireResistant()
                    .component(DataComponents.CHARGED_PROJECTILES, net.minecraft.world.item.component.ChargedProjectiles.EMPTY)
                    .component(DataComponents.LORE, ModItems.lore("meteor_crossbow", 2)));

    static {
        ModItems.EQUIPMENT_TAB.add(METEOR_BLADE);
        ModItems.EQUIPMENT_TAB.add(METEOR_CROSSBOW);
    }

    /** Der fallende Meteorit: eine glühende Kugel mit Feuerschweif, die vom Himmel stürzt und einschlägt. */
    public static final DeferredHolder<EntityType<?>, EntityType<MeteoriteEntity>> METEORITE_ENTITY = ModEntities.ENTITIES.registerEntityType(
            "meteorite", MeteoriteEntity::new, MobCategory.MISC,
            builder -> builder.sized(1.2f, 1.2f).noLootTable().clientTrackingRange(16).updateInterval(1).fireImmune());

    // =====================================================================================
    // Dorffeste (2.4.3)
    // =====================================================================================

    /** Maibowle vom Maifest: Waldmeister, Erdbeeren und Most – anderthalb Minuten beschwingt (schneller, leichter auf den Beinen). */
    public static final DeferredItem<Item> MAY_PUNCH = treat("may_punch", 3, 0.4f, true, Items.GLASS_BOTTLE,
            new MobEffectInstance(MobEffects.SPEED, 1800, 0), new MobEffectInstance(MobEffects.JUMP_BOOST, 1800, 0));
    /** Stockbrot vom Sonnwendfest: über dem Feuer gebacken, sättigt gut; der Stecken bleibt. */
    public static final DeferredItem<Item> STICK_BREAD = treat("stick_bread", 7, 0.8f, false, Items.STICK);
    /** Liebesapfel vom Erntedankfest: bringt fünf Minuten Glück; das Stäbchen bleibt. */
    public static final DeferredItem<Item> CANDY_APPLE = treat("candy_apple", 4, 0.3f, false, Items.STICK,
            new MobEffectInstance(MobEffects.LUCK, 6000, 0));
    /** Gebrannte Mandeln vom Lichterfest: warm und süß, sie wärmen (eine Weile Regeneration). */
    public static final DeferredItem<Item> CANDIED_ALMONDS = treat("candied_almonds", 5, 0.6f, false, null,
            new MobEffectInstance(MobEffects.REGENERATION, 200, 0));

    /** Der Festplatz: unsichtbar in der Mitte des Dorfplatzes, solange gefeiert wird; er trägt den Schmuck und das Feuerwerk. */
    public static final DeferredHolder<EntityType<?>, EntityType<FestivalEntity>> FESTIVAL = ModEntities.ENTITIES.registerEntityType(
            "festival", FestivalEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.5f, 0.5f).noLootTable().clientTrackingRange(10).updateInterval(100).fireImmune());

    /** Eine Leckerei der Dorffeste (zu kaufen am Festtag bei Bäcker und Wirt). */
    private static DeferredItem<Item> treat(String name, int nutrition, float saturation, boolean drink, @Nullable Item rest,
            MobEffectInstance... effects) {
        Consumable.Builder consumable = drink ? Consumables.defaultDrink() : Consumables.defaultFood();
        if (effects.length > 0) {
            consumable.onConsume(new ApplyStatusEffectsConsumeEffect(List.of(effects)));
        }
        FoodProperties.Builder food = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation);
        if (drink) {
            food.alwaysEdible();
        }
        DeferredItem<Item> item = ModItems.ITEMS.registerItem(name, Item::new, () -> {
            Item.Properties properties = new Item.Properties().food(food.build(), consumable.build())
                    .component(DataComponents.LORE, ModItems.lore(name, 1));
            if (drink) {
                properties.stacksTo(16);
            }
            return rest == null ? properties : properties.usingConvertsTo(rest);
        });
        ModItems.FARMING_TAB.add(item);
        return item;
    }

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
