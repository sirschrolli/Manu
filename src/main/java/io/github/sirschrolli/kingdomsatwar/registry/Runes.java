package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.rune.Rune;
import io.github.sirschrolli.kingdomsatwar.rune.RuneForgeBlock;
import io.github.sirschrolli.kingdomsatwar.rune.RuneForgeMenu;
import io.github.sirschrolli.kingdomsatwar.rune.RuneStoneItem;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Runenschmiede (seit 3.6.0): der {@link RuneForgeBlock Zwergenamboss aus Tiefenschiefer}, an dem man {@link Rune Runen} in
 * Waffen und Rüstungsteile setzt, die Runensteine und ihr Rohling, und die Rune am Stück (eine Datenkomponente).
 */
public final class Runes {
    private Runes() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredBlock<RuneForgeBlock> RUNE_FORGE = ModBlocks.blockWithItem("rune_forge", RuneForgeBlock::new,
            p -> p.mapColor(MapColor.DEEPSLATE).instrument(NoteBlockInstrument.BASEDRUM).strength(5.0f, 1200.0f).requiresCorrectToolForDrops()
                    .sound(SoundType.DEEPSLATE_TILES).noOcclusion().lightLevel(s -> 6),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("rune_forge", 2)), ModItems.EQUIPMENT_TAB);

    public static final DeferredHolder<MenuType<?>, MenuType<RuneForgeMenu>> RUNE_FORGE_MENU =
            ModMenus.MENUS.register("rune_forge", () -> IMenuTypeExtension.create((id, inventory, buf) -> new RuneForgeMenu(id, inventory)));

    /** Die Rune an einer Waffe oder einem Rüstungsteil. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Rune>> RUNE =
            ModDataComponents.COMPONENTS.registerComponentType("rune", builder -> builder
                    .persistent(Rune.CODEC)
                    .networkSynchronized(Rune.STREAM_CODEC));

    /** Der Runenrohling: eine glatte Scheibe aus Tiefenschiefer mit Amethyst – mit einer Zutat wird daraus ein Runenstein. */
    public static final DeferredItem<Item> BLANK = ModItems.ITEMS.registerItem("blank_rune_stone", Item::new,
            () -> new Item.Properties().stacksTo(16).component(DataComponents.LORE, ModItems.lore("blank_rune_stone", 2)));

    private static final Map<Rune, DeferredItem<RuneStoneItem>> STONES_MUTABLE = new EnumMap<>(Rune.class);
    /** Die acht Runensteine. */
    public static final Map<Rune, DeferredItem<RuneStoneItem>> STONES = Collections.unmodifiableMap(STONES_MUTABLE);

    static {
        ModItems.EQUIPMENT_TAB.add(BLANK);
        for (Rune rune : Rune.values()) {
            DeferredItem<RuneStoneItem> stone = ModItems.ITEMS.registerItem(rune.id() + "_rune_stone", p -> new RuneStoneItem(rune, p),
                    () -> new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
            ModItems.EQUIPMENT_TAB.add(stone);
            STONES_MUTABLE.put(rune, stone);
        }
    }

    public static DeferredItem<RuneStoneItem> stone(Rune rune) {
        return STONES.get(rune);
    }
}
