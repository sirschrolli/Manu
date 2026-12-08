package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.tailoring.Garment;
import io.github.sirschrolli.kingdomsatwar.tailoring.GarmentItem;
import io.github.sirschrolli.kingdomsatwar.tailoring.TailorTableBlock;
import io.github.sirschrolli.kingdomsatwar.tailoring.TailorTableMenu;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Schneiderei (seit 2.2): der {@link TailorTableBlock Schneidertisch} und die Kleidung – {@link Garment Kapuze, Wappenrock
 * und Umhang} –, gefärbt wie Leder und mit dem Wappen eines Banners.
 */
public final class Tailoring {
    private Tailoring() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredBlock<TailorTableBlock> TAILOR_TABLE = ModBlocks.blockWithItem("tailor_table", TailorTableBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD).noOcclusion().ignitedByLava(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("tailor_table", 2)), ModItems.EQUIPMENT_TAB);

    public static final DeferredHolder<MenuType<?>, MenuType<TailorTableMenu>> TAILOR_TABLE_MENU =
            ModMenus.MENUS.register("tailor_table", () -> IMenuTypeExtension.create((id, inventory, buf) -> new TailorTableMenu(id, inventory)));

    private static final Map<Garment, DeferredItem<GarmentItem>> GARMENTS = new EnumMap<>(Garment.class);

    static {
        for (Garment garment : Garment.values()) {
            DeferredItem<GarmentItem> item = ModItems.ITEMS.registerItem(garment.id(), p -> new GarmentItem(garment, p),
                    () -> new net.minecraft.world.item.Item.Properties().stacksTo(1));
            ModItems.EQUIPMENT_TAB.add(item);
            GARMENTS.put(garment, item);
        }
    }

    public static DeferredItem<GarmentItem> get(Garment garment) {
        return GARMENTS.get(garment);
    }

    public static List<DeferredItem<GarmentItem>> garments() {
        return List.copyOf(GARMENTS.values());
    }
}
