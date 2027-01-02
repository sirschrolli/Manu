package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleEntity;
import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleKind;
import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleSounds;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Die fünf Wale (seit 2.0) mit ihren Spawn-Eiern und Lauten. */
public final class Whales {
    private static final Map<WhaleKind, DeferredHolder<EntityType<?>, EntityType<WhaleEntity>>> TYPES = new EnumMap<>(WhaleKind.class);
    private static final Map<WhaleKind, DeferredItem<SpawnEggItem>> EGGS = new EnumMap<>(WhaleKind.class);

    static {
        for (WhaleKind kind : WhaleKind.values()) {
            // (MISC: Sie zählen nicht gegen die Obergrenze für Delfine und Kalmare; wo sie auftauchen, entscheidet WhalePods)
            DeferredHolder<EntityType<?>, EntityType<WhaleEntity>> type = ModEntities.ENTITIES.registerEntityType(kind.id, (t, level) -> new WhaleEntity(t, level, kind),
                    MobCategory.MISC, builder -> builder.sized(kind.width, kind.height).eyeHeight(kind.height * 0.55f).clientTrackingRange(14));
            TYPES.put(kind, type);
            DeferredItem<SpawnEggItem> egg = ModItems.ITEMS.registerItem(kind.id + "_spawn_egg", SpawnEggItem::new, p -> p.spawnEgg(type.get()));
            SeaBlocks.TAB.add(egg);
            EGGS.put(kind, egg);
        }
    }

    private Whales() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {
        WhaleSounds.init();
    }

    public static EntityType<WhaleEntity> type(WhaleKind kind) {
        return TYPES.get(kind).get();
    }

    public static Map<WhaleKind, DeferredItem<SpawnEggItem>> eggs() {
        return Collections.unmodifiableMap(EGGS);
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        for (WhaleKind kind : WhaleKind.values()) {
            event.put(type(kind), WhaleEntity.createAttributes(kind).build());
        }
    }
}
