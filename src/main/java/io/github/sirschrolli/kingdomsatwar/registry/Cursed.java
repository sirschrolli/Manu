package io.github.sirschrolli.kingdomsatwar.registry;

import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.curse.CurseFunction;
import io.github.sirschrolli.kingdomsatwar.curse.CursedItem;
import io.github.sirschrolli.kingdomsatwar.curse.PriestEntity;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Die verfluchten Gegenstände (seit 3.6.3): der Fluch am Stück (eine Datenkomponente), die Beutefunktion, die Waffen und Rüstungsteile in
 * den Truhen verflucht, und der {@link PriestEntity Priester} in den Dorfkapellen, der einen Fluch lösen kann – mit seinem Spawn-Ei.
 */
public final class Cursed {
    private Cursed() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Der Fluch an einer Waffe oder einem Rüstungsteil. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CursedItem>> CURSE =
            ModDataComponents.COMPONENTS.registerComponentType("curse", builder -> builder
                    .persistent(CursedItem.CODEC)
                    .networkSynchronized(CursedItem.STREAM_CODEC));

    /** Die eigenen Beutefunktionen. */
    public static final DeferredRegister<MapCodec<? extends LootItemFunction>> FUNCTIONS =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, KingdomsAtWar.MODID);

    /** „kingdomsatwar:curse“: verflucht eine Waffe oder ein Rüstungsteil mit einem passenden Fluch (zufällig). */
    public static final DeferredHolder<MapCodec<? extends LootItemFunction>, MapCodec<CurseFunction>> CURSE_FUNCTION =
            FUNCTIONS.register("curse", () -> CurseFunction.MAP_CODEC);

    /** Der Priester: so groß wie ein Mensch; er bleibt in seiner Kapelle. */
    public static final DeferredHolder<EntityType<?>, EntityType<PriestEntity>> PRIEST = ModEntities.ENTITIES.registerEntityType(
            "priest", PriestEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.62f).noLootTable().clientTrackingRange(10));

    public static final DeferredItem<SpawnEggItem> PRIEST_SPAWN_EGG = ModItems.ITEMS.registerItem("priest_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(PRIEST.get()));

    static {
        ModItems.DRAGON_TAB.add(PRIEST_SPAWN_EGG);
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(PRIEST.get(), PriestEntity.createAttributes().build());
    }
}
