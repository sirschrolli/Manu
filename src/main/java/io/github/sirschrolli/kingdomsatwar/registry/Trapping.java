package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.trapping.AnimalTrapBlock;
import io.github.sirschrolli.kingdomsatwar.trapping.PeltRugBlock;
import io.github.sirschrolli.kingdomsatwar.trapping.SnareBlock;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Der Fallensteller (seit 3.7.6): Schlingen für Hasen und Kastenfallen mit Köder für Hasen und Füchse, die Fuchsfelle (Rotfuchs,
 * Silberfuchs, Polarfuchs, Wüstenfuchs) und die Fellteppiche daraus. Der Gerber verkauft Schlingen und Fallen und kauft die Felle.
 */
public final class Trapping {
    private Trapping() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Die Schlinge: ein Pflock mit einer Schlaufe aus Schnur – für Hasen. */
    public static final DeferredBlock<SnareBlock> SNARE = ModBlocks.blockWithItem("snare", SnareBlock::new,
            p -> p.mapColor(MapColor.WOOD).noCollision().noOcclusion().instabreak().sound(SoundType.WOOD).randomTicks()
                    .pushReaction(PushReaction.POPPED),
            p -> p.component(DataComponents.LORE, ModItems.lore("snare", 2)), ModBlocks.FARMING_TAB);

    /** Die Kastenfalle: ein Drahtkäfig mit Falltür – mit Köder für Hasen und Füchse. */
    public static final DeferredBlock<AnimalTrapBlock> ANIMAL_TRAP = ModBlocks.blockWithItem("animal_trap", AnimalTrapBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(1.5f).sound(SoundType.WOOD).noOcclusion().randomTicks().ignitedByLava()
                    .pushReaction(PushReaction.POPPED),
            p -> p.component(DataComponents.LORE, ModItems.lore("animal_trap", 3)), ModBlocks.FARMING_TAB);

    public static final DeferredItem<Item> FOX_PELT = pelt("fox_pelt", Rarity.COMMON);
    public static final DeferredItem<Item> SILVER_FOX_PELT = pelt("silver_fox_pelt", Rarity.UNCOMMON);
    public static final DeferredItem<Item> ARCTIC_FOX_PELT = pelt("arctic_fox_pelt", Rarity.COMMON);
    public static final DeferredItem<Item> DESERT_FOX_PELT = pelt("desert_fox_pelt", Rarity.COMMON);

    public static final DeferredBlock<PeltRugBlock> FOX_RUG = rug("fox_rug", MapColor.COLOR_ORANGE);
    public static final DeferredBlock<PeltRugBlock> SILVER_FOX_RUG = rug("silver_fox_rug", MapColor.COLOR_GRAY);
    public static final DeferredBlock<PeltRugBlock> ARCTIC_FOX_RUG = rug("arctic_fox_rug", MapColor.SNOW);
    public static final DeferredBlock<PeltRugBlock> DESERT_FOX_RUG = rug("desert_fox_rug", MapColor.SAND);

    /** Die vier Felle: Rotfuchs, Silberfuchs, Polarfuchs, Wüstenfuchs. */
    public static List<DeferredItem<Item>> pelts() {
        return List.of(FOX_PELT, SILVER_FOX_PELT, ARCTIC_FOX_PELT, DESERT_FOX_PELT);
    }

    /** Die vier Teppiche, in der Reihenfolge der Felle. */
    public static List<DeferredBlock<PeltRugBlock>> rugs() {
        return List.of(FOX_RUG, SILVER_FOX_RUG, ARCTIC_FOX_RUG, DESERT_FOX_RUG);
    }

    private static DeferredItem<Item> pelt(String name, Rarity rarity) {
        DeferredItem<Item> item = ModItems.ITEMS.registerSimpleItem(name,
                p -> p.rarity(rarity).component(DataComponents.LORE, ModItems.lore(name, 1)));
        ModItems.RESOURCE_TAB.add(item);
        return item;
    }

    private static DeferredBlock<PeltRugBlock> rug(String name, MapColor color) {
        return ModBlocks.blockWithItem(name, PeltRugBlock::new,
                p -> p.mapColor(color).strength(0.1f).sound(SoundType.WOOL).noOcclusion().ignitedByLava(),
                UnaryOperator.identity(), ModBlocks.BUILDING_TAB);
    }
}
