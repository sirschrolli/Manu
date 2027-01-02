package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.court.CourtierEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Hof halten (seit 2.0). */
public final class Courtiers {
    private Courtiers() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Wer in die Audienz kommt, wer vor Gericht steht, und der Herold. (Nicht gespeichert: Nach einem Neustart kommen sie einfach wieder durch die Tür.) */
    public static final DeferredHolder<EntityType<?>, EntityType<CourtierEntity>> COURTIER = ModEntities.ENTITIES.registerEntityType(
            "courtier", CourtierEntity::new, MobCategory.MISC, builder -> builder.sized(0.6f, ModEntities.PERSON).eyeHeight(1.62f).clientTrackingRange(10).noSave());
}
