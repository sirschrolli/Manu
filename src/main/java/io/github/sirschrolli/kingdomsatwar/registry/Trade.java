package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.trade.CaravanLeader;
import io.github.sirschrolli.kingdomsatwar.trade.MapTableBlock;
import io.github.sirschrolli.kingdomsatwar.trade.MapTableBlockEntity;
import io.github.sirschrolli.kingdomsatwar.trade.MapTableMenu;
import io.github.sirschrolli.kingdomsatwar.trade.MarketStallBlock;
import io.github.sirschrolli.kingdomsatwar.trade.MarketStallBlockEntity;
import io.github.sirschrolli.kingdomsatwar.trade.MarketStallMenu;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Der Handel (seit 2.3): der {@link MarketStallBlock Marktstand}, an dem Dorfbewohner und Bürger einkaufen, was man in die
 * Auslage legt, und (seit 2.3.1) der {@link MapTableBlock Kartentisch}, von dem aus Handelskarawanen in andere Dörfer ziehen.
 */
public final class Trade {
    private Trade() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredBlock<MarketStallBlock> MARKET_STALL = ModBlocks.blockWithItem("market_stall", MarketStallBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD).noOcclusion().ignitedByLava().pushReaction(PushReaction.POPPED),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("market_stall", 3)), ModItems.KINGDOM_TAB);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MarketStallBlockEntity>> MARKET_STALL_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("market_stall", () -> new BlockEntityType<>(MarketStallBlockEntity::new, MARKET_STALL.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<MarketStallMenu>> MARKET_STALL_MENU =
            ModMenus.MENUS.register("market_stall", () -> IMenuTypeExtension.create((id, inventory, buf) -> new MarketStallMenu(id, inventory)));

    // ---------------------------------------------------------------- Kartentisch und Karawane (2.3.1)
    public static final DeferredBlock<MapTableBlock> MAP_TABLE = ModBlocks.blockWithItem("map_table", MapTableBlock::new,
            p -> p.mapColor(MapColor.COLOR_BROWN).strength(2.5f).sound(SoundType.WOOD).noOcclusion().ignitedByLava(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("map_table", 3)), ModItems.KINGDOM_TAB);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MapTableBlockEntity>> MAP_TABLE_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("map_table", () -> new BlockEntityType<>(MapTableBlockEntity::new, MAP_TABLE.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<MapTableMenu>> MAP_TABLE_MENU =
            ModMenus.MENUS.register("map_table", () -> IMenuTypeExtension.create((id, inventory, buf) -> new MapTableMenu(id, inventory)));
    /** Der Karawanenführer mit seinen Packlamas – nur ein Bild der Fahrt, nie gespeichert. */
    public static final DeferredHolder<EntityType<?>, EntityType<CaravanLeader>> CARAVAN_LEADER = ModEntities.ENTITIES.registerEntityType(
            "caravan_leader", CaravanLeader::new, MobCategory.MISC, builder -> builder.sized(0.6f, ModEntities.PERSON).eyeHeight(1.62f).clientTrackingRange(10)
                    .noSave());
}
