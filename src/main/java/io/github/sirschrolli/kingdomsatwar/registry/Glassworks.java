package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.glass.GlassBenchBlock;
import io.github.sirschrolli.kingdomsatwar.glass.GlassBenchMenu;
import io.github.sirschrolli.kingdomsatwar.glass.StainedWindowBlock;
import io.github.sirschrolli.kingdomsatwar.glass.StainedWindowItem;
import io.github.sirschrolli.kingdomsatwar.glass.WindowPattern;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Glasbläserei (seit 3.2.14): das {@link StainedWindowBlock Buntglasfenster} in zwölf Mustern und allen Farben, der
 * {@link GlassBenchBlock Glasbläsertisch}, an dem es entsteht, und die Glasmacherpfeife, mit der der Glasbläser der Siedlung arbeitet.
 */
public final class Glassworks {
    private Glassworks() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredBlock<StainedWindowBlock> STAINED_WINDOW = ModBlocks.BLOCKS.registerBlock("stained_window", StainedWindowBlock::new,
            () -> BlockBehaviour.Properties.of().instrument(NoteBlockInstrument.HAT).strength(0.3f).sound(SoundType.GLASS).noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false).isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos, box) -> false));

    /** Das Fenster als Gegenstand – im Kreativ-Tab einmal je Muster (siehe {@link #windows()}). */
    public static final DeferredItem<StainedWindowItem> STAINED_WINDOW_ITEM = ModItems.ITEMS.registerItem("stained_window",
            p -> new StainedWindowItem(STAINED_WINDOW.get(), p), Item.Properties::useBlockDescriptionPrefix);

    public static final DeferredBlock<GlassBenchBlock> GLASS_BENCH = ModBlocks.blockWithItem("glass_bench", GlassBenchBlock::new,
            p -> p.mapColor(MapColor.COLOR_RED).instrument(NoteBlockInstrument.BASEDRUM).strength(2.5f).sound(SoundType.STONE).noOcclusion()
                    .lightLevel(state -> 9),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("glass_bench", 2)), ModItems.EQUIPMENT_TAB);

    /** Die Glasmacherpfeife: ein Eisenrohr, an dessen Ende der Glasposten glüht – Werkzeug des Glasbläsers und Teil seines Tischs. */
    public static final DeferredItem<Item> GLASS_PIPE = ModItems.ITEMS.registerItem("glass_pipe", Item::new,
            p -> p.stacksTo(1).component(DataComponents.LORE, ModItems.lore("glass_pipe", 1)));

    public static final DeferredHolder<MenuType<?>, MenuType<GlassBenchMenu>> GLASS_BENCH_MENU =
            ModMenus.MENUS.register("glass_bench", () -> IMenuTypeExtension.create((id, inventory, buf) -> new GlassBenchMenu(id, inventory)));

    static {
        ModItems.EQUIPMENT_TAB.add(GLASS_PIPE);
    }

    /** Je Muster ein Fenster in seinen Farben (für den Kreativ-Tab „Bauen“). */
    public static List<ItemStack> windows() {
        List<ItemStack> list = new ArrayList<>();
        for (WindowPattern pattern : WindowPattern.values()) {
            list.add(StainedWindowItem.of(pattern));
        }
        return list;
    }
}
