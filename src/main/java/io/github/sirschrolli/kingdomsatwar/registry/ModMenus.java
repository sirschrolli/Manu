package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.magic.MagicTableMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Fenster mit Inventar (Menüs) der Mod. */
public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, KingdomsAtWar.MODID);

    /** Magietisch: Zaubertafeln in den Aetherit-Stab einschreiben. */
    public static final DeferredHolder<MenuType<?>, MenuType<MagicTableMenu>> MAGIC_TABLE =
            MENUS.register("magic_table", () -> IMenuTypeExtension.create(MagicTableMenu::new));

    /** Zubehör: Rücken, Amulette, Ringe, Armreife, Gürtel (seit 2.0). */
    public static final DeferredHolder<MenuType<?>, MenuType<io.github.sirschrolli.kingdomsatwar.accessory.AccessoryMenu>> ACCESSORIES =
            MENUS.register("accessories", () -> IMenuTypeExtension.create((id, inventory, buf) ->
                    new io.github.sirschrolli.kingdomsatwar.accessory.AccessoryMenu(id, inventory)));

    /** Das Drachenfenster (seit 2.0): Panzer, Sattel, Satteltaschen, Befehle. */
    public static final DeferredHolder<MenuType<?>, MenuType<io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonMenu>> DRAGON =
            MENUS.register("dragon", () -> IMenuTypeExtension.create(io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonMenu::new));

    private ModMenus() {}
}
