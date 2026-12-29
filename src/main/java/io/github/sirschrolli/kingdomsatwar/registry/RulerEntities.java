package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.ThrownScytheEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.WarRavenEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Was die Herrscher der Reiche in den Kampf mitbringen (seit 2.0): Morwens Kriegsraben und ihre geworfene Rabensense. */
public final class RulerEntities {
    private RulerEntities() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredHolder<EntityType<?>, EntityType<WarRavenEntity>> WAR_RAVEN = ModEntities.ENTITIES.registerEntityType(
            "war_raven", WarRavenEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(0.5f, 0.55f).eyeHeight(0.45f).noLootTable().noSave().clientTrackingRange(10));

    public static final DeferredHolder<EntityType<?>, EntityType<ThrownScytheEntity>> THROWN_SCYTHE = ModEntities.ENTITIES.registerEntityType(
            "thrown_scythe", ThrownScytheEntity::new, MobCategory.MISC,
            builder -> builder.sized(1.6f, 0.6f).fireImmune().noLootTable().noSave().noSummon().clientTrackingRange(10).updateInterval(1));

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(WAR_RAVEN.get(), WarRavenEntity.createAttributes().build());
    }
}
