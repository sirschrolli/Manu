package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.Aftermath;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperShot;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CrystalSpear;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.GasCloud;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.KelpRope;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.RootSnare;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Was die Kriecher werfen und zurücklassen (seit 2.0): Felder am Boden, Samen und Stacheln, Wurzeln, Kristallspeere, Tangseile, Faulgas. Nichts davon wird gespeichert. */
public final class CreeperEntities {
    private CreeperEntities() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredHolder<EntityType<?>, EntityType<Aftermath>> AFTERMATH = ModEntities.ENTITIES.registerEntityType(
            "creeper_aftermath", Aftermath::new, MobCategory.MISC,
            builder -> builder.sized(1.0f, 0.2f).fireImmune().noLootTable().noSave().noSummon().clientTrackingRange(5).updateInterval(20));

    public static final DeferredHolder<EntityType<?>, EntityType<CreeperShot>> CREEPER_SHOT = ModEntities.ENTITIES.registerEntityType(
            "creeper_shot", CreeperShot::new, MobCategory.MISC,
            builder -> builder.sized(0.42f, 0.42f).fireImmune().noLootTable().noSave().noSummon().clientTrackingRange(5).updateInterval(1));

    public static final DeferredHolder<EntityType<?>, EntityType<RootSnare>> ROOT_SNARE = ModEntities.ENTITIES.registerEntityType(
            "root_snare", RootSnare::new, MobCategory.MISC,
            builder -> builder.sized(1.4f, 0.9f).noLootTable().noSave().noSummon().clientTrackingRange(5).updateInterval(20));

    public static final DeferredHolder<EntityType<?>, EntityType<CrystalSpear>> CRYSTAL_SPEAR = ModEntities.ENTITIES.registerEntityType(
            "crystal_spear", CrystalSpear::new, MobCategory.MISC,
            builder -> builder.sized(0.9f, 1.9f).fireImmune().noLootTable().noSave().noSummon().clientTrackingRange(5).updateInterval(20));

    public static final DeferredHolder<EntityType<?>, EntityType<KelpRope>> KELP_ROPE = ModEntities.ENTITIES.registerEntityType(
            "kelp_rope", KelpRope::new, MobCategory.MISC,
            builder -> builder.sized(0.3f, 0.3f).fireImmune().noLootTable().noSave().noSummon().clientTrackingRange(5).updateInterval(1));

    public static final DeferredHolder<EntityType<?>, EntityType<GasCloud>> GAS_CLOUD = ModEntities.ENTITIES.registerEntityType(
            "gas_cloud", GasCloud::new, MobCategory.MISC,
            builder -> builder.sized(1.0f, 1.0f).fireImmune().noLootTable().noSave().noSummon().clientTrackingRange(5).updateInterval(2));
}
