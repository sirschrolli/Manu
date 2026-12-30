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
 * und die einundsechzig {@link Dishes Gerichte} aus allen Welten – alle im eigenen Kreativ-Tab „Küche“.
 */
public final class Kitchen {
    private Kitchen() {}

    /** Was im Kreativ-Tab „Küche“ steht: die drei Kochstellen, dann die Gerichte. */
    static final List<Supplier<? extends ItemLike>> TAB = new ArrayList<>();

    /** Lädt die Klasse (und die Gerichte), damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {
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

    /** So viele Stücke einer großen Platte sind schon gegessen (2.0; nur am gedeckten Tisch – danach richtet sich das Modell). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> DISH_EATEN =
            ModDataComponents.COMPONENTS.registerComponentType("dish_eaten", builder -> builder
                    .persistent(com.mojang.serialization.Codec.intRange(0, 16)).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /** Was auf dem Tisch steht (2.0): Teller, Krüge, Braten und Torten ({@link ServingBlock}). Es gibt ihn nicht als Gegenstand – man stellt die Speisen hin. */
    public static final DeferredBlock<ServingBlock> SERVED_DISH = ModBlocks.BLOCKS.registerBlock("served_dish", ServingBlock::new,
            p -> p.mapColor(MapColor.NONE).instabreak().sound(SoundType.WOOD).noOcclusion().noCollision().dynamicShape().noLootTable()
                    .pushReaction(PushReaction.POPPED));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ServingBlockEntity>> SERVED_DISH_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("served_dish", () -> new BlockEntityType<>(ServingBlockEntity::new, SERVED_DISH.get()));

    static {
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
        };
    }
}
