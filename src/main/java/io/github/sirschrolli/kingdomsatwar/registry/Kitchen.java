package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.DishQuality;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenStationBlock;
import io.github.sirschrolli.kingdomsatwar.kitchen.ServingBlock;
import io.github.sirschrolli.kingdomsatwar.kitchen.ServingBlockEntity;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die große Küche (1.0 Beta 9): Küchenherd, Backofen und Schneidebrett, an denen man mit Minispielen kocht, die Güte der Gerichte
 * und die einundsechzig {@link Dishes Gerichte} aus allen Welten – alle im eigenen Kreativ-Tab „Küche“. Seit 2.0 dazu die zwölf Tische der
 * Burgküche und ihre Vorräte ({@link Provisions}).
 */
public final class Kitchen {
    private Kitchen() {}

    /** Was im Kreativ-Tab „Küche“ steht: die drei Kochstellen, dann die Gerichte. */
    static final List<Supplier<? extends ItemLike>> TAB = new ArrayList<>();

    /** Lädt die Klasse (und die Gerichte), damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {
        Provisions.init();
        Dishes.init();
    }

    /** Die Güte eines Gerichts (1 gut … 3 meisterhaft; einfach steht nicht dabei). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> DISH_QUALITY =
            ModDataComponents.COMPONENTS.registerComponentType("dish_quality", builder -> builder
                    .persistent(com.mojang.serialization.Codec.intRange(0, DishQuality.values().length - 1))
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    public static final DeferredBlock<KitchenStationBlock> KITCHEN_STOVE = ModBlocks.blockWithItem("kitchen_stove",
            p -> new KitchenStationBlock(Station.STOVE, p),
            p -> p.mapColor(MapColor.COLOR_RED).instrument(NoteBlockInstrument.BASEDRUM).strength(3.0f, 6.0f).requiresCorrectToolForDrops()
                    .sound(SoundType.STONE).noOcclusion().lightLevel(KitchenStationBlock::light),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("kitchen_stove", 2)), TAB);

    public static final DeferredBlock<KitchenStationBlock> BAKE_OVEN = ModBlocks.blockWithItem("bake_oven",
            p -> new KitchenStationBlock(Station.OVEN, p),
            p -> p.mapColor(MapColor.TERRACOTTA_ORANGE).instrument(NoteBlockInstrument.BASEDRUM).strength(3.0f, 6.0f).requiresCorrectToolForDrops()
                    .sound(SoundType.MUD_BRICKS).noOcclusion().lightLevel(KitchenStationBlock::light),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("bake_oven", 2)), TAB);

    public static final DeferredBlock<KitchenStationBlock> CUTTING_BOARD = ModBlocks.blockWithItem("cutting_board",
            p -> new KitchenStationBlock(Station.BOARD, p),
            p -> p.mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(1.0f).sound(SoundType.WOOD).noOcclusion()
                    .pushReaction(PushReaction.POPPED),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("cutting_board", 2)), TAB);

    // ---------------------------------------------------------------- die zwölf Tische der Burgküche (2.0)

    public static final DeferredBlock<KitchenStationBlock> GRILL = table(Station.GRILL, true, MapColor.STONE, SoundType.STONE);
    public static final DeferredBlock<KitchenStationBlock> GREAT_CAULDRON = table(Station.CAULDRON, true, MapColor.COLOR_BLACK, SoundType.LANTERN);
    public static final DeferredBlock<KitchenStationBlock> STONE_OVEN = table(Station.STONE_OVEN, true, MapColor.TERRACOTTA_ORANGE, SoundType.STONE);
    public static final DeferredBlock<KitchenStationBlock> ROASTING_SPIT = table(Station.SPIT, true, MapColor.STONE, SoundType.STONE);
    public static final DeferredBlock<KitchenStationBlock> DOUGH_TABLE = table(Station.DOUGH_TABLE, false, MapColor.WOOD, SoundType.WOOD);
    public static final DeferredBlock<KitchenStationBlock> HAND_MILL = table(Station.MILL, false, MapColor.STONE, SoundType.WOOD);
    public static final DeferredBlock<KitchenStationBlock> BUTTER_CHURN = table(Station.CHURN, false, MapColor.WOOD, SoundType.WOOD);
    public static final DeferredBlock<KitchenStationBlock> FISH_TABLE = table(Station.FISH_TABLE, false, MapColor.COLOR_LIGHT_GRAY, SoundType.WOOD);
    public static final DeferredBlock<KitchenStationBlock> CONFECTIONERY = table(Station.CONFECTIONERY, false, MapColor.QUARTZ, SoundType.WOOD);
    public static final DeferredBlock<KitchenStationBlock> COOLING_BARREL = table(Station.COOLING_BARREL, false, MapColor.WOOD, SoundType.WOOD);
    public static final DeferredBlock<KitchenStationBlock> JUICE_PRESS = table(Station.JUICE_PRESS, false, MapColor.WOOD, SoundType.WOOD);
    public static final DeferredBlock<KitchenStationBlock> HERB_TABLE = table(Station.HERB_TABLE, false, MapColor.WOOD, SoundType.WOOD);

    /** Ein Tisch der Burgküche: die am Feuer aus Stein und Eisen (Spitzhacke), die anderen aus Holz. */
    private static DeferredBlock<KitchenStationBlock> table(Station station, boolean stone, MapColor color, SoundType sound) {
        return ModBlocks.blockWithItem(station.block(), p -> new KitchenStationBlock(station, p), p -> {
            p.mapColor(color).instrument(stone ? NoteBlockInstrument.BASEDRUM : NoteBlockInstrument.BASS).strength(stone ? 3.0f : 2.0f, stone ? 6.0f : 3.0f).sound(sound)
                    .noOcclusion().lightLevel(KitchenStationBlock::light);
            return stone ? p.requiresCorrectToolForDrops() : p;
        }, ip -> ip.component(DataComponents.LORE, ModItems.lore(station.block(), 2)), TAB);
    }

    /** Die Kochstellen aus Stein und Eisen (Spitzhacke) … */
    public static List<DeferredBlock<KitchenStationBlock>> stoneTables() {
        return List.of(KITCHEN_STOVE, BAKE_OVEN, GRILL, GREAT_CAULDRON, STONE_OVEN, ROASTING_SPIT);
    }

    /** … und die aus Holz (Axt). */
    public static List<DeferredBlock<KitchenStationBlock>> woodenTables() {
        return List.of(CUTTING_BOARD, DOUGH_TABLE, HAND_MILL, BUTTER_CHURN, FISH_TABLE, CONFECTIONERY, COOLING_BARREL, JUICE_PRESS, HERB_TABLE);
    }

    /** Alle Kochstellen in der Reihenfolge von {@link Station}. */
    public static List<KitchenStationBlock> stations() {
        return java.util.Arrays.stream(Station.values()).map(Kitchen::block).toList();
    }

    /** Was gerade auf einer Kochstelle liegt (2.0). */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<io.github.sirschrolli.kingdomsatwar.kitchen.KitchenStationBlockEntity>> STATION_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("kitchen_station", () -> new BlockEntityType<>(
                    io.github.sirschrolli.kingdomsatwar.kitchen.KitchenStationBlockEntity::new, stations().toArray(net.minecraft.world.level.block.Block[]::new)));

    // ---------------------------------------------------------------- die Möbel der Küche (2.0): Aus den Schränken nehmen die Kochstellen ihre Zutaten

    /** Küchenschrank mit Arbeitsplatte: wird zur Zeile und läuft um die Ecke. */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.kitchen.CounterBlock> KITCHEN_COUNTER = furniture("kitchen_counter",
            io.github.sirschrolli.kingdomsatwar.kitchen.CounterBlock::new, MapColor.WOOD, SoundType.WOOD);
    /** Hängeschrank. */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.kitchen.CupboardBlock> WALL_CABINET = furniture("wall_cabinet",
            p -> new io.github.sirschrolli.kingdomsatwar.kitchen.CupboardBlock(net.minecraft.world.phys.shapes.Shapes.or(net.minecraft.world.level.block.Block.box(0, 2.8, 7, 16, 16, 16),
                    net.minecraft.world.level.block.Block.box(1, 0, 8, 15, 2.8, 11)), net.minecraft.sounds.SoundEvents.BARREL_OPEN, p), MapColor.WOOD, SoundType.WOOD);
    /** Küchenregal: Was daraufsteht, sieht man. */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.kitchen.ShelfBlock> KITCHEN_SHELF = furniture("kitchen_shelf",
            io.github.sirschrolli.kingdomsatwar.kitchen.ShelfBlock::new, MapColor.WOOD, SoundType.WOOD);
    /** Hängetöpfe unter der Decke. */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.kitchen.PotRackBlock> POT_RACK = furniture("pot_rack",
            io.github.sirschrolli.kingdomsatwar.kitchen.PotRackBlock::new, MapColor.METAL, SoundType.LANTERN);
    /** Spüle mit Handpumpe: Wasser, so viel man will. */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.kitchen.SinkBlock> KITCHEN_SINK = furniture("kitchen_sink",
            io.github.sirschrolli.kingdomsatwar.kitchen.SinkBlock::new, MapColor.STONE, SoundType.STONE);
    /** Eisschrank. */
    public static final DeferredBlock<io.github.sirschrolli.kingdomsatwar.kitchen.CupboardBlock> ICE_CHEST = furniture("ice_chest",
            p -> new io.github.sirschrolli.kingdomsatwar.kitchen.CupboardBlock(net.minecraft.world.level.block.Block.box(0, 0, 0.4, 16, 17, 16),
                    net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN, p), MapColor.WOOD, SoundType.WOOD);

    private static <T extends net.minecraft.world.level.block.Block> DeferredBlock<T> furniture(String name,
            java.util.function.Function<net.minecraft.world.level.block.state.BlockBehaviour.Properties, T> make, MapColor color, SoundType sound) {
        return ModBlocks.blockWithItem(name, make, p -> p.mapColor(color).instrument(NoteBlockInstrument.BASS).strength(2.0f, 3.0f).sound(sound).noOcclusion(),
                ip -> ip.component(DataComponents.LORE, ModItems.lore(name, 1)), TAB);
    }

    /** Alle Möbel der Küche (für Beute, Modelle und Tests). */
    public static List<DeferredBlock<? extends net.minecraft.world.level.block.Block>> furniture() {
        return List.of(KITCHEN_COUNTER, WALL_CABINET, KITCHEN_SHELF, POT_RACK, KITCHEN_SINK, ICE_CHEST);
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<io.github.sirschrolli.kingdomsatwar.kitchen.CupboardBlockEntity>> CUPBOARD_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("kitchen_cupboard", () -> new BlockEntityType<>(
                    io.github.sirschrolli.kingdomsatwar.kitchen.CupboardBlockEntity::new, KITCHEN_COUNTER.get(), WALL_CABINET.get(), ICE_CHEST.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<io.github.sirschrolli.kingdomsatwar.kitchen.ShelfBlockEntity>> SHELF_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("kitchen_shelf", () -> new BlockEntityType<>(
                    io.github.sirschrolli.kingdomsatwar.kitchen.ShelfBlockEntity::new, KITCHEN_SHELF.get()));

    /** So viele Stücke einer großen Platte sind schon gegessen (2.0; nur am gedeckten Tisch – danach richtet sich das Modell). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> DISH_EATEN =
            ModDataComponents.COMPONENTS.registerComponentType("dish_eaten", builder -> builder
                    .persistent(com.mojang.serialization.Codec.intRange(0, 16)).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /** Was auf dem Tisch steht (2.0): Teller, Krüge, Braten und Torten ({@link ServingBlock}). Es gibt ihn nicht als Gegenstand – man stellt die Speisen hin. */
    public static final DeferredBlock<ServingBlock> SERVED_DISH = ModBlocks.BLOCKS.registerBlock("served_dish", ServingBlock::new,
            p -> p.mapColor(MapColor.NONE).instabreak().sound(SoundType.WOOD).noOcclusion().noCollision().dynamicShape().noLootTable().lightLevel(ServingBlock::light)
                    .pushReaction(PushReaction.POPPED));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ServingBlockEntity>> SERVED_DISH_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("served_dish", () -> new BlockEntityType<>(ServingBlockEntity::new, SERVED_DISH.get()));

    static {
        TAB.addAll(Provisions.TAB);
        for (Dish dish : Dishes.all()) {
            TAB.add(dish.holder());
        }
    }

    /**
     * Die Rezeptkarte (1.0 Beta 11): lehrt ein Gericht ({@link io.github.sirschrolli.kingdomsatwar.kitchen.RecipeCardItem}); welches,
     * steht in {@link ModDataComponents#DISH}. Im Kreativ-Tab „Küche“ hinter den Gerichten, je Gericht eine.
     */
    public static final net.neoforged.neoforge.registries.DeferredItem<io.github.sirschrolli.kingdomsatwar.kitchen.RecipeCardItem> RECIPE_CARD =
            ModItems.ITEMS.registerItem("recipe_card", io.github.sirschrolli.kingdomsatwar.kitchen.RecipeCardItem::new,
                    () -> new net.minecraft.world.item.Item.Properties().stacksTo(16));

    /** Die Kochstelle als Block. */
    public static KitchenStationBlock block(Station station) {
        return switch (station) {
            case STOVE -> KITCHEN_STOVE.get();
            case OVEN -> BAKE_OVEN.get();
            case BOARD -> CUTTING_BOARD.get();
            case GRILL -> GRILL.get();
            case CAULDRON -> GREAT_CAULDRON.get();
            case STONE_OVEN -> STONE_OVEN.get();
            case SPIT -> ROASTING_SPIT.get();
            case DOUGH_TABLE -> DOUGH_TABLE.get();
            case MILL -> HAND_MILL.get();
            case CHURN -> BUTTER_CHURN.get();
            case FISH_TABLE -> FISH_TABLE.get();
            case CONFECTIONERY -> CONFECTIONERY.get();
            case COOLING_BARREL -> COOLING_BARREL.get();
            case JUICE_PRESS -> JUICE_PRESS.get();
            case HERB_TABLE -> HERB_TABLE.get();
        };
    }
}
