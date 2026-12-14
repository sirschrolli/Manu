package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.hunt.GhostHoundEntity;
import io.github.sirschrolli.kingdomsatwar.entity.hunt.GhostRiderEntity;
import io.github.sirschrolli.kingdomsatwar.entity.hunt.WildHuntsmanEntity;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.CyclopsEntity;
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
 *     <li><b>Der Zyklop</b> (3.5.1): Polyphem haust auf einer einsamen Insel im Meer, wirft Felsen und ist verwundbar, wenn man ihn
 *     blendet.</li>
 *     <li><b>Die Wilde Jagd</b> (3.5.2): In Gewitternächten reitet der Wilde Jäger mit Geisterreitern und Geisterhunden über den
 *     Himmel.</li>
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

    /** Polyphem, der Zyklop: ein Mini-Boss, gut dreieinhalb Blöcke groß. */
    public static final DeferredHolder<EntityType<?>, EntityType<CyclopsEntity>> CYCLOPS = ModEntities.ENTITIES.registerEntityType(
            "cyclops", CyclopsEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(1.8f, 3.7f).eyeHeight(3.35f).notInPeaceful().clientTrackingRange(12).updateInterval(2));

    /** Das Spawn-Ei des Zyklopen. */
    public static final DeferredItem<SpawnEggItem> CYCLOPS_SPAWN_EGG = ModItems.ITEMS.registerItem("cyclops_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(CYCLOPS.get()));

    /** Der Wilde Jäger: ein Mini-Boss zu Ross (im Spiel 1,15-fach – der Rahmen ist schon so groß). */
    public static final DeferredHolder<EntityType<?>, EntityType<WildHuntsmanEntity>> WILD_HUNTSMAN = ModEntities.ENTITIES.registerEntityType(
            "wild_huntsman", WildHuntsmanEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(1.5f, 2.9f).eyeHeight(2.55f).fireImmune().notInPeaceful().clientTrackingRange(10).updateInterval(1));

    /** Ein Geisterreiter aus seinem Gefolge. */
    public static final DeferredHolder<EntityType<?>, EntityType<GhostRiderEntity>> GHOST_RIDER = ModEntities.ENTITIES.registerEntityType(
            "ghost_rider", GhostRiderEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(1.3f, 2.6f).eyeHeight(2.25f).fireImmune().notInPeaceful().clientTrackingRange(10).updateInterval(1));

    /** Ein Geisterhund seiner Meute. */
    public static final DeferredHolder<EntityType<?>, EntityType<GhostHoundEntity>> GHOST_HOUND = ModEntities.ENTITIES.registerEntityType(
            "ghost_hound", GhostHoundEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(0.7f, 1.0f).eyeHeight(0.8f).fireImmune().notInPeaceful().clientTrackingRange(10).updateInterval(1));

    public static final DeferredItem<SpawnEggItem> WILD_HUNTSMAN_SPAWN_EGG = ModItems.ITEMS.registerItem("wild_huntsman_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(WILD_HUNTSMAN.get()));
    public static final DeferredItem<SpawnEggItem> GHOST_RIDER_SPAWN_EGG = ModItems.ITEMS.registerItem("ghost_rider_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(GHOST_RIDER.get()));
    public static final DeferredItem<SpawnEggItem> GHOST_HOUND_SPAWN_EGG = ModItems.ITEMS.registerItem("ghost_hound_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(GHOST_HOUND.get()));

    static {
        ForgeBlocks.TAB.add(NECROMANCER_SPAWN_EGG);
        ForgeBlocks.TAB.add(CYCLOPS_SPAWN_EGG);
        ForgeBlocks.TAB.add(WILD_HUNTSMAN_SPAWN_EGG);
        ForgeBlocks.TAB.add(GHOST_RIDER_SPAWN_EGG);
        ForgeBlocks.TAB.add(GHOST_HOUND_SPAWN_EGG);
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(NECROMANCER.get(), NecromancerEntity.createAttributes().build());
        event.put(CYCLOPS.get(), CyclopsEntity.createAttributes().build());
        event.put(WILD_HUNTSMAN.get(), WildHuntsmanEntity.createAttributes().build());
        event.put(GHOST_RIDER.get(), GhostRiderEntity.createAttributes().build());
        event.put(GHOST_HOUND.get(), GhostHoundEntity.createAttributes().build());
    }
}
