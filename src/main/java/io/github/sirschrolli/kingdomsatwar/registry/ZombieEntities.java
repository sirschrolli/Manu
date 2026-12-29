package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.BilePuddle;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.GraveHands;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.SeveredLimb;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Was die Zombies hinterlassen (seit 2.0): abgefallene Glieder, Pfützen aus Galle und Hände, die aus dem Boden greifen. Nichts davon wird gespeichert. */
public final class ZombieEntities {
    private ZombieEntities() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredHolder<EntityType<?>, EntityType<SeveredLimb>> SEVERED_LIMB = ModEntities.ENTITIES.registerEntityType(
            "severed_limb", SeveredLimb::new, MobCategory.MISC,
            builder -> builder.sized(0.4f, 0.25f).noLootTable().noSave().noSummon().clientTrackingRange(4).updateInterval(1));

    public static final DeferredHolder<EntityType<?>, EntityType<BilePuddle>> BILE_PUDDLE = ModEntities.ENTITIES.registerEntityType(
            "bile_puddle", BilePuddle::new, MobCategory.MISC,
            builder -> builder.sized(1.0f, 0.1f).fireImmune().noLootTable().noSave().noSummon().clientTrackingRange(5).updateInterval(20));

    public static final DeferredHolder<EntityType<?>, EntityType<GraveHands>> GRAVE_HANDS = ModEntities.ENTITIES.registerEntityType(
            "grave_hands", GraveHands::new, MobCategory.MISC,
            builder -> builder.sized(1.5f, 0.85f).noLootTable().noSave().noSummon().clientTrackingRange(5).updateInterval(20));
}
