package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.ghost.VillageGhost;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Das Geisterdorf (seit 3.3.11): die Geister der fünf Bewohner von Nebelgrund, die nachts ihre Geschichte erzählen, bis jemand die
 * Glocke des Dorfs für sie läutet.
 */
public final class Ghosts {
    private Ghosts() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredHolder<EntityType<?>, EntityType<VillageGhost>> VILLAGE_GHOST = ModEntities.ENTITIES.registerEntityType(
            "village_ghost", VillageGhost::new, MobCategory.MISC,
            builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10).fireImmune());

    public static final DeferredItem<SpawnEggItem> VILLAGE_GHOST_SPAWN_EGG = ModItems.ITEMS.registerItem("village_ghost_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(VILLAGE_GHOST.get()));

    static {
        ModItems.KINGDOM_TAB.add(VILLAGE_GHOST_SPAWN_EGG);
    }
}
