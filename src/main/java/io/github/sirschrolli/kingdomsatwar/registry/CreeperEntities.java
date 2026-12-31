package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.Aftermath;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperShot;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CrystalSpear;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.GasCloud;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.KelpRope;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.RootSnare;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.UrkriecherEntity;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Alles um die Kriecher (seit 2.0): was sie werfen und zurücklassen – Felder am Boden, Samen und Stacheln, Wurzeln, Kristallspeere, Tangseile, Faulgas (nichts
 * davon wird gespeichert) –, der Urkriecher und die Spawn-Eier der elf Arten.
 */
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

    /** Der Urkriecher: ein Mini-Boss, der als Hügel im Wald schläft (im Spiel 1,2-fach – der Rahmen wächst mit). */
    public static final DeferredHolder<EntityType<?>, EntityType<UrkriecherEntity>> URKRIECHER = ModEntities.ENTITIES.registerEntityType(
            "urkriecher", UrkriecherEntity::new, MobCategory.MONSTER,
            builder -> builder.sized(1.4f, 3.6f).eyeHeight(3.05f).notInPeaceful().clientTrackingRange(12).updateInterval(2));

    public static final DeferredItem<SpawnEggItem> URKRIECHER_SPAWN_EGG = ModItems.ITEMS.registerItem("urkriecher_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(URKRIECHER.get()));

    private static final Map<PlantCreeper.Look, DeferredItem<SpawnEggItem>> EGGS = new EnumMap<>(PlantCreeper.Look.class);

    static {
        // je Art ein eigenes Ei (das alte „Kriecher-Spawn-Ei“ gibt weiter den, der dort zu Hause ist)
        for (PlantCreeper.Look look : PlantCreeper.Look.values()) {
            DeferredItem<SpawnEggItem> egg = ModItems.ITEMS.registerItem("creeper_" + look.id() + "_spawn_egg", SpawnEggItem::new, p -> {
                CompoundTag tag = new CompoundTag();
                tag.putString("Look", look.id());
                return p.spawnEgg(ModEntities.CREEPER.get()).component(DataComponents.ENTITY_DATA, TypedEntityData.of(ModEntities.CREEPER.get(), tag));
            });
            ForgeBlocks.TAB.add(egg);
            EGGS.put(look, egg);
        }
        ForgeBlocks.TAB.add(URKRIECHER_SPAWN_EGG);
    }

    /** Die Eier der elf Arten. */
    public static Map<PlantCreeper.Look, DeferredItem<SpawnEggItem>> eggs() {
        return Collections.unmodifiableMap(EGGS);
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(URKRIECHER.get(), UrkriecherEntity.createAttributes().build());
    }
}
