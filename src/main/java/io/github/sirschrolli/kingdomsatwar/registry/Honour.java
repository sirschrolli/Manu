package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.war.honour.FireBowlBlock;
import io.github.sirschrolli.kingdomsatwar.war.honour.GuardianStatueBlock;
import io.github.sirschrolli.kingdomsatwar.war.honour.MemorialTabletBlock;
import io.github.sirschrolli.kingdomsatwar.war.honour.MemorialTabletBlockEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Ehre den Tapferen und den Gefallenen (seit 2.0, Teil 10): der Orden, und die Teile des Ehrenmals – der Wächter aus Bronze, die Namenstafeln und die Feuerschale. */
public final class Honour {
    /** Ein Orden: Man gibt ihn einem Soldaten, der eine Heldentat vollbracht hat ({@link io.github.sirschrolli.kingdomsatwar.war.honour.Honours}). */
    public static final DeferredItem<Item> MEDAL = ModItems.ITEMS.registerSimpleItem("medal_of_honour",
            p -> p.stacksTo(16).rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("medal_of_honour", 2)));

    public static final DeferredBlock<GuardianStatueBlock> GUARDIAN_STATUE = ModBlocks.blockWithItem("guardian_statue", GuardianStatueBlock::new,
            p -> p.mapColor(MapColor.WARPED_STEM).strength(3.0f, 8.0f).sound(SoundType.COPPER).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("guardian_statue", 1)), ModBlocks.BUILDING_TAB);
    public static final DeferredBlock<MemorialTabletBlock> MEMORIAL_TABLET = ModBlocks.blockWithItem("memorial_tablet", MemorialTabletBlock::new,
            p -> p.mapColor(MapColor.STONE).strength(2.5f, 8.0f).sound(SoundType.STONE).requiresCorrectToolForDrops().pushReaction(PushReaction.IMMOVEABLE),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("memorial_tablet", 2)), ModBlocks.BUILDING_TAB);
    public static final DeferredBlock<FireBowlBlock> FIRE_BOWL = ModBlocks.blockWithItem("fire_bowl", FireBowlBlock::new,
            p -> p.mapColor(MapColor.WARPED_STEM).strength(2.0f, 6.0f).sound(SoundType.COPPER).noOcclusion().requiresCorrectToolForDrops().lightLevel(FireBowlBlock::light),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("fire_bowl", 1)), ModBlocks.BUILDING_TAB);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MemorialTabletBlockEntity>> MEMORIAL_TABLET_ENTITY = ModBlockEntities.BLOCK_ENTITIES.register("memorial_tablet",
            () -> new BlockEntityType<>(MemorialTabletBlockEntity::new, MEMORIAL_TABLET.get()));

    private Honour() {}

    /** Lädt die Klasse, damit alles angemeldet wird. */
    public static void init() {
        ModItems.KINGDOM_TAB.add(MEDAL);
    }
}
