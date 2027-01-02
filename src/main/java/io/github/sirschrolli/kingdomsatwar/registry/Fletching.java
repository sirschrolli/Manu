package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.fletching.ArrowKind;
import io.github.sirschrolli.kingdomsatwar.fletching.CraftedArrowEntity;
import io.github.sirschrolli.kingdomsatwar.fletching.CraftedArrowItem;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Der Pfeilmacher (seit 3.7.5): vier Pfeile mit besonderer Spitze – Stahl (trifft härter), Silber (gegen Untote, Werwesen und
 * Schattenwesen), Widerhaken (das Ziel blutet, siehe {@link ModEffects#BLEEDING}) und Brandsatz (es brennt). Im Flug sind alle vier
 * derselbe {@link CraftedArrowEntity Pfeil}; was er kann, sagt seine {@link ArrowKind Art}. Den Pfeilmacher im Dorf gibt es schon – er
 * verkauft sie jetzt auch.
 */
public final class Fletching {
    private Fletching() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredItem<CraftedArrowItem> STEEL_ARROW = arrow(ArrowKind.STEEL);
    public static final DeferredItem<CraftedArrowItem> SILVER_ARROW = arrow(ArrowKind.SILVER);
    public static final DeferredItem<CraftedArrowItem> BARBED_ARROW = arrow(ArrowKind.BARBED);
    public static final DeferredItem<CraftedArrowItem> FIRE_ARROW = arrow(ArrowKind.FIRE);

    /** Alle vier, in der Reihenfolge ihrer Art. */
    public static List<DeferredItem<CraftedArrowItem>> arrows() {
        return List.of(STEEL_ARROW, SILVER_ARROW, BARBED_ARROW, FIRE_ARROW);
    }

    /** Ein Pfeil des Pfeilmachers im Flug (wie die Pfeile von Minecraft). */
    public static final DeferredHolder<EntityType<?>, EntityType<CraftedArrowEntity>> CRAFTED_ARROW = ModEntities.ENTITIES.registerEntityType(
            "crafted_arrow", CraftedArrowEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.5f, 0.5f).eyeHeight(0.13f).noLootTable().clientTrackingRange(4).updateInterval(20));

    private static DeferredItem<CraftedArrowItem> arrow(ArrowKind kind) {
        DeferredItem<CraftedArrowItem> item = ModItems.ITEMS.registerItem(kind.id(), p -> new CraftedArrowItem(p, kind),
                p -> p.component(DataComponents.LORE, ModItems.lore(kind.id(), 1)));
        ModItems.EQUIPMENT_TAB.add(item);
        return item;
    }

    /** Spender schießen die vier wie gewöhnliche Pfeile (beim Start, nach dem Füllen der Register). */
    public static void registerDispensers() {
        for (DeferredItem<CraftedArrowItem> item : arrows()) {
            DispenserBlock.registerProjectileBehavior(item.get());
        }
    }
}
