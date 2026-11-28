package io.github.sirschrolli.kingdomsatwar.registry;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Mini-Bosse der Dimensionen (seit 2.0): je einer in einem Bauwerk des Nethers, des Ends, der Schattenwelt, der Leere,
 * des Abgrunds, des Urmeers und des Feenreichs. Hier stehen ihre Spawn-Eier (im Kreativ-Tab „Legenden“); die Wesen selbst
 * stehen in {@link ModEntities}, ihre Plätze in den Bauwerken in {@code worldgen.site}.
 */
public final class RealmLairs {
    private RealmLairs() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredItem<SpawnEggItem> GORRAK_SPAWN_EGG = egg("gorrak", () -> ModEntities.GORRAK.get());
    public static final DeferredItem<SpawnEggItem> CHORUS_WARDEN_SPAWN_EGG = egg("chorus_warden", () -> ModEntities.CHORUS_WARDEN.get());
    public static final DeferredItem<SpawnEggItem> SHADOW_ARCHIVIST_SPAWN_EGG = egg("shadow_archivist", () -> ModEntities.SHADOW_ARCHIVIST.get());
    public static final DeferredItem<SpawnEggItem> VOID_KEEPER_SPAWN_EGG = egg("void_keeper", () -> ModEntities.VOID_KEEPER.get());
    public static final DeferredItem<SpawnEggItem> CHAIN_LORD_SPAWN_EGG = egg("chain_lord", () -> ModEntities.CHAIN_LORD.get());
    public static final DeferredItem<SpawnEggItem> GHOST_CAPTAIN_SPAWN_EGG = egg("ghost_captain", () -> ModEntities.GHOST_CAPTAIN.get());
    public static final DeferredItem<SpawnEggItem> THORN_QUEEN_SPAWN_EGG = egg("thorn_queen", () -> ModEntities.THORN_QUEEN.get());

    public static List<DeferredItem<SpawnEggItem>> spawnEggs() {
        return List.of(GORRAK_SPAWN_EGG, CHORUS_WARDEN_SPAWN_EGG, SHADOW_ARCHIVIST_SPAWN_EGG, VOID_KEEPER_SPAWN_EGG, CHAIN_LORD_SPAWN_EGG,
                GHOST_CAPTAIN_SPAWN_EGG, THORN_QUEEN_SPAWN_EGG);
    }

    private static DeferredItem<SpawnEggItem> egg(String name, Supplier<EntityType<? extends Mob>> type) {
        DeferredItem<SpawnEggItem> item = ModItems.ITEMS.registerItem(name + "_spawn_egg", SpawnEggItem::new, p -> p.spawnEgg(type.get()));
        ForgeBlocks.TAB.add(item);
        return item;
    }
}
