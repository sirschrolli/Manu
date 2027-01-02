package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Spawn-Eier der Truppen der Reiche (seit 2.0): für jede Rolle eines, dazu Kriegshund, Streitwagen und Herrscher (im Kreativ-Tab
 * „Königreich“). Wer daraus kommt, dient einem zufälligen der vier großen Reiche.
 */
public final class RealmEggs {
    private RealmEggs() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    private static final Map<WarriorRole, DeferredItem<SpawnEggItem>> EGGS = new EnumMap<>(WarriorRole.class);

    static {
        for (WarriorRole role : WarriorRole.values()) {
            DeferredItem<SpawnEggItem> egg = ModItems.ITEMS.registerItem(role.entityId() + "_spawn_egg", SpawnEggItem::new,
                    p -> p.spawnEgg(ModEntities.REALM_WARRIORS.get(role).get()));
            ModItems.KINGDOM_TAB.add(egg);
            EGGS.put(role, egg);
        }
    }

    public static Map<WarriorRole, DeferredItem<SpawnEggItem>> all() {
        return Collections.unmodifiableMap(EGGS);
    }
}
