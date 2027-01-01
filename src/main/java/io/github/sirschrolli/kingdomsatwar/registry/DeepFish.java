package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.GulperEntity;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.StormEelEntity;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Die beiden bösen Fische des tiefen Urmeers (seit 2.0) mit ihren Spawn-Eiern und Lauten. */
public final class DeepFish {
    public static final DeferredHolder<EntityType<?>, EntityType<GulperEntity>> GULPER = ModEntities.ENTITIES.registerEntityType("gulper", GulperEntity::new,
            MobCategory.MONSTER, builder -> builder.sized(2.0f, 1.8f).eyeHeight(1.0f).notInPeaceful().clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<StormEelEntity>> STORM_EEL = ModEntities.ENTITIES.registerEntityType("storm_eel", StormEelEntity::new,
            MobCategory.MONSTER, builder -> builder.sized(0.9f, 0.7f).eyeHeight(0.4f).notInPeaceful().clientTrackingRange(10));

    public static final DeferredItem<SpawnEggItem> GULPER_SPAWN_EGG = egg("gulper", () -> GULPER.get());
    public static final DeferredItem<SpawnEggItem> STORM_EEL_SPAWN_EGG = egg("storm_eel", () -> STORM_EEL.get());

    // ---- Laute (tools/audio/tiefsee_klang.py)
    public static final DeferredHolder<SoundEvent, SoundEvent> GULPER_AMBIENT = sound("entity.gulper.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> GULPER_WARN = sound("entity.gulper.warn");
    public static final DeferredHolder<SoundEvent, SoundEvent> GULPER_SNAP = sound("entity.gulper.snap");
    public static final DeferredHolder<SoundEvent, SoundEvent> GULPER_HOLD = sound("entity.gulper.hold");
    public static final DeferredHolder<SoundEvent, SoundEvent> GULPER_HURT = sound("entity.gulper.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> GULPER_DEATH = sound("entity.gulper.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_EEL_AMBIENT = sound("entity.storm_eel.ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_EEL_CHARGE = sound("entity.storm_eel.charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_EEL_SHOCK = sound("entity.storm_eel.shock");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_EEL_BITE = sound("entity.storm_eel.bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_EEL_HURT = sound("entity.storm_eel.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> STORM_EEL_DEATH = sound("entity.storm_eel.death");

    private DeepFish() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static List<DeferredItem<SpawnEggItem>> eggs() {
        return List.of(GULPER_SPAWN_EGG, STORM_EEL_SPAWN_EGG);
    }

    private static DeferredItem<SpawnEggItem> egg(String name, Supplier<EntityType<? extends Mob>> type) {
        DeferredItem<SpawnEggItem> egg = ModItems.ITEMS.registerItem(name + "_spawn_egg", SpawnEggItem::new, p -> p.spawnEgg(type.get()));
        SeaBlocks.TAB.add(egg);
        return egg;
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return ModSounds.SOUNDS.register(name, id -> SoundEvent.createVariableRangeEvent(id));
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(GULPER.get(), GulperEntity.createAttributes().build());
        event.put(STORM_EEL.get(), StormEelEntity.createAttributes().build());
    }

    public static void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(GULPER.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, GulperEntity::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(STORM_EEL.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, StormEelEntity::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
