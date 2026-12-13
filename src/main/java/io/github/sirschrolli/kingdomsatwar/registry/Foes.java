package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.miniboss.NecromancerEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die neuen Gegner (seit 3.5): Wesenarten, Spawn-Eier und Werte.
 * <ul>
 *     <li><b>Der Nekromant</b> (3.5.0): Malachor schläft auf dem Totenacker vor seiner Gruft – wer ihn weckt, gegen den erhebt sich der
 *     ganze Friedhof.</li>
 * </ul>
 */
public final class Foes {
    private Foes() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Malachor, der Nekromant: ein Mini-Boss (im Spiel 1,15-fach – der Rahmen wächst mit). */
    public static final DeferredHolder<EntityType<?>, EntityType<NecromancerEntity>> NECROMANCER = ModEntities.ENTITIES.registerEntityType(
            "necromancer", NecromancerEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(0.7f, 2.1f).eyeHeight(1.85f).notInPeaceful().clientTrackingRange(12).updateInterval(2));

    /** Das Spawn-Ei des Nekromanten (im Kreativ-Tab „Legenden“ bei den anderen Mini-Bossen). */
    public static final DeferredItem<SpawnEggItem> NECROMANCER_SPAWN_EGG = ModItems.ITEMS.registerItem("necromancer_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(NECROMANCER.get()));

    static {
        ForgeBlocks.TAB.add(NECROMANCER_SPAWN_EGG);
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(NECROMANCER.get(), NecromancerEntity.createAttributes().build());
    }
}
