package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.item.ParoleItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Verhandeln (seit 3.0.2): der {@link RealmEnvoyEntity Gesandte} an jedem Hof, das {@link ParoleItem Ehrenwort} eines Ritters, der sich
 * ergeben hat, und die Urkunde, die der Gesandte in der Hand hält.
 */
public final class Envoys {
    private Envoys() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Wer sein Ehrenwort gegeben hat (Reich, Rang, Name). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ParoleItem.Parole>> PAROLE_INFO =
            ModDataComponents.COMPONENTS.registerComponentType("parole", builder -> builder.persistent(ParoleItem.Parole.CODEC)
                    .networkSynchronized(ParoleItem.Parole.STREAM_CODEC));

    public static final DeferredItem<ParoleItem> PAROLE = ModItems.ITEMS.registerItem("parole", ParoleItem::new,
            () -> new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    /** Die Urkunde des Gesandten (eine gesiegelte Schriftrolle). */
    public static final DeferredItem<Item> CHARTER = ModItems.ITEMS.registerItem("charter", Item::new,
            () -> new Item.Properties().stacksTo(1).component(DataComponents.LORE, ModItems.lore("charter", 1)));

    public static final DeferredHolder<EntityType<?>, EntityType<RealmEnvoyEntity>> REALM_ENVOY = ModEntities.ENTITIES.registerEntityType(
            "realm_envoy", RealmEnvoyEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.6f, ModEntities.PERSON).eyeHeight(1.62f).clientTrackingRange(10));

    /** Ein Bote, der für den Krieg der Reiche um einen Spieler wirbt (seit 2.0, Teil 10). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.war.feud.MessengerEntity>> MESSENGER = ModEntities.ENTITIES.registerEntityType(
            "realm_messenger", io.github.sirschrolli.kingdomsatwar.war.feud.MessengerEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.6f, ModEntities.PERSON).eyeHeight(1.62f).clientTrackingRange(10));

    /** Der Statthalter einer eroberten Burg und die Bauern, die sich gegen ihren neuen Herrn erheben (seit 2.0, Teil 10). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.war.holding.StewardEntity>> STEWARD = ModEntities.ENTITIES.registerEntityType(
            "castle_steward", io.github.sirschrolli.kingdomsatwar.war.holding.StewardEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.6f, ModEntities.PERSON).eyeHeight(1.62f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.sirschrolli.kingdomsatwar.war.holding.InsurgentEntity>> INSURGENT = ModEntities.ENTITIES.registerEntityType(
            "castle_insurgent", io.github.sirschrolli.kingdomsatwar.war.holding.InsurgentEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.6f, ModEntities.PERSON).eyeHeight(1.62f).clientTrackingRange(10));
}
