package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.knight.ThrowingWeaponItem;
import io.github.sirschrolli.kingdomsatwar.knight.ThrownWeaponEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Ritter und Reiter (seit 2.5): die Wurfwaffen – Wurfmesser, Wurfbeil, Wurfspeer und Bola (seit 2.5.0).
 */
public final class Knights {
    private Knights() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    // =====================================================================================
    // Wurfwaffen (2.5.0)
    // =====================================================================================

    public static final DeferredItem<ThrowingWeaponItem> THROWING_KNIFE = weapon("throwing_knife", ThrowingWeaponItem.Kind.KNIFE, 1);
    public static final DeferredItem<ThrowingWeaponItem> THROWING_AXE = weapon("throwing_axe", ThrowingWeaponItem.Kind.AXE, 2);
    public static final DeferredItem<ThrowingWeaponItem> JAVELIN = weapon("javelin", ThrowingWeaponItem.Kind.JAVELIN, 2);
    public static final DeferredItem<ThrowingWeaponItem> BOLA = weapon("bola", ThrowingWeaponItem.Kind.BOLA, 2);

    /** Eine geworfene Wurfwaffe im Flug (oder steckend). */
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownWeaponEntity>> THROWN_WEAPON = ModEntities.ENTITIES.registerEntityType(
            "thrown_weapon", ThrownWeaponEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.4f, 0.4f).noLootTable().clientTrackingRange(4).updateInterval(20));

    /** Die Wurfwaffe dieser Art. */
    public static DeferredItem<ThrowingWeaponItem> weapon(ThrowingWeaponItem.Kind kind) {
        return switch (kind) {
            case KNIFE -> THROWING_KNIFE;
            case AXE -> THROWING_AXE;
            case JAVELIN -> JAVELIN;
            case BOLA -> BOLA;
        };
    }

    private static DeferredItem<ThrowingWeaponItem> weapon(String name, ThrowingWeaponItem.Kind kind, int lore) {
        DeferredItem<ThrowingWeaponItem> item = ModItems.ITEMS.registerItem(name, p -> new ThrowingWeaponItem(kind, p),
                () -> ThrowingWeaponItem.properties(kind).get().component(DataComponents.LORE, ModItems.lore(name, lore)));
        ModItems.EQUIPMENT_TAB.add(item);
        return item;
    }
}
