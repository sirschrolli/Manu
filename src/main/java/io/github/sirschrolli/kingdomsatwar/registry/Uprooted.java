package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.war.ruin.DisplacedEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Flüchtlinge und geplünderte Dörfer (seit 2.0, Teil 10). */
public final class Uprooted {
    private Uprooted() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Flüchtlinge, ihre Kinder, der Dorfälteste eines geplünderten Dorfs und die Zimmerleute. */
    public static final DeferredHolder<EntityType<?>, EntityType<DisplacedEntity>> DISPLACED = ModEntities.ENTITIES.registerEntityType(
            "refugee", DisplacedEntity::new, MobCategory.MISC, builder -> builder.sized(0.6f, ModEntities.PERSON).eyeHeight(1.62f).clientTrackingRange(10));
}
