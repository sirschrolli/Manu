package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.FirePoolEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.FirePotEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.PaviseEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Was die Truppen der Reiche mit ins Feld bringen (seit 2.0): Feuertöpfe, die Lachen aus Feuer, die sie hinterlassen, und Setzschilde. */
public final class TroopEntities {
    private TroopEntities() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredHolder<EntityType<?>, EntityType<FirePotEntity>> FIRE_POT = ModEntities.ENTITIES.registerEntityType(
            "fire_pot", FirePotEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.35f, 0.35f).noLootTable().noSave().noSummon().clientTrackingRange(6).updateInterval(2));

    public static final DeferredHolder<EntityType<?>, EntityType<FirePoolEntity>> FIRE_POOL = ModEntities.ENTITIES.registerEntityType(
            "fire_pool", FirePoolEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.5f, 0.2f).fireImmune().noLootTable().noSave().noSummon().clientTrackingRange(6).updateInterval(20));

    public static final DeferredHolder<EntityType<?>, EntityType<PaviseEntity>> PAVISE = ModEntities.ENTITIES.registerEntityType(
            "pavise", PaviseEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.9f, 1.5f).noLootTable().noSummon().clientTrackingRange(8).updateInterval(4));
}
