package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.festival.fair.FairPropEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.HorseshoeEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.HorseshoeItem;
import io.github.sirschrolli.kingdomsatwar.festival.fair.KeeperEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.MarketEntity;
import io.github.sirschrolli.kingdomsatwar.festival.fair.Revel;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Das Dorffest mit Tanz und Spielen (seit 2.0). */
public final class Fairground {
    private Fairground() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Die Festgäste: Tänzer, Spielleute, Gaukler. (Nicht gespeichert: Solange gefeiert wird, kommen immer genug.) */
    public static final DeferredHolder<EntityType<?>, EntityType<RevellerEntity>> REVELLER = ModEntities.ENTITIES.registerEntityType(
            "reveller", RevellerEntity::new, MobCategory.MISC, builder -> builder.sized(0.6f, ModEntities.PERSON).eyeHeight(1.62f).clientTrackingRange(10).updateInterval(1).noSave());
    /** Die Spiele auf dem Platz: gezeichnet vom Spiel, an den Blöcken des Dorfs ändert sich nichts. */
    public static final DeferredHolder<EntityType<?>, EntityType<FairPropEntity>> PROP = ModEntities.ENTITIES.registerEntityType(
            "fair_prop", FairPropEntity::new, MobCategory.MISC, builder -> builder.sized(1.0f, 1.0f).noLootTable().clientTrackingRange(10).updateInterval(20).fireImmune().noSave());
    /** Der Platz am Markttag (wie der Festplatz gespeichert: So stehen die Buden nach dem Laden wieder da). */
    public static final DeferredHolder<EntityType<?>, EntityType<MarketEntity>> MARKET = ModEntities.ENTITIES.registerEntityType(
            "market", MarketEntity::new, MobCategory.MISC, builder -> builder.sized(0.5f, 0.5f).noLootTable().clientTrackingRange(10).updateInterval(100).fireImmune());
    /** Die Händler auf dem Jahrmarkt. */
    public static final DeferredHolder<EntityType<?>, EntityType<KeeperEntity>> KEEPER = ModEntities.ENTITIES.registerEntityType(
            "market_keeper", KeeperEntity::new, MobCategory.MISC, builder -> builder.sized(0.6f, ModEntities.PERSON).eyeHeight(1.62f).clientTrackingRange(10).updateInterval(1).noSave());
    public static final DeferredHolder<EntityType<?>, EntityType<HorseshoeEntity>> THROWN_HORSESHOE = ModEntities.ENTITIES.registerEntityType(
            "horseshoe", HorseshoeEntity::new, MobCategory.MISC, builder -> builder.sized(0.3f, 0.12f).noLootTable().clientTrackingRange(6).updateInterval(1).noSave());

    /** Was ein Spieler gerade mitmacht: Alle sehen es. */
    public static final Supplier<AttachmentType<Revel>> REVEL = ModAttachments.ATTACHMENTS.register("revel",
            () -> AttachmentType.builder(() -> Revel.NONE).sync((holder, to) -> true, Revel.STREAM_CODEC).build());

    /** Wer wann zum Hofball geladen hat (an der Oberwelt). */
    public static final Supplier<AttachmentType<io.github.sirschrolli.kingdomsatwar.festival.ball.Balls.Book>> BALLS = ModAttachments.ATTACHMENTS.register("balls",
            () -> AttachmentType.builder(() -> new io.github.sirschrolli.kingdomsatwar.festival.ball.Balls.Book())
                    .serialize(io.github.sirschrolli.kingdomsatwar.festival.ball.Balls.Book.CODEC.fieldOf("balls")).build());

    /** Die Musik zum Reigen: hundert Sekunden, gesetzt in tools/audio/fest_music.py; danach richtet sich {@code Choreography}. */
    public static final DeferredHolder<SoundEvent, SoundEvent> DANCE_MUSIC = ModSounds.SOUNDS.register("fair.dance", SoundEvent::createVariableRangeEvent);
    /** Die Musik zum Hofball. */
    public static final DeferredHolder<SoundEvent, SoundEvent> BALL_MUSIC = ModSounds.SOUNDS.register("fair.ball", SoundEvent::createVariableRangeEvent);

    /** Die Drehleier auf dem Jahrmarkt. */
    public static final DeferredHolder<SoundEvent, SoundEvent> MARKET_MUSIC = ModSounds.SOUNDS.register("fair.market", SoundEvent::createVariableRangeEvent);

    /** Hufeisen: der Preis beim Hufeisenwerfen, selbst zum Werfen. */
    public static final DeferredItem<HorseshoeItem> HORSESHOE = ModItems.ITEMS.registerItem("horseshoe", HorseshoeItem::new,
            () -> new Item.Properties().stacksTo(16).component(DataComponents.LORE, ModItems.lore("horseshoe", 1)));
    /** Blumenkranz: der Preis beim Sackhüpfen. Auf dem Kopf zu tragen; wer ihn trägt, hat ein wenig Glück. */
    public static final DeferredItem<Item> FLOWER_WREATH = ModItems.ITEMS.registerSimpleItem("flower_wreath", p -> p.stacksTo(1)
            .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD).setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER).build())
            .attributes(ItemAttributeModifiers.builder().add(Attributes.LUCK,
                    new AttributeModifier(KingdomsAtWar.id("flower_wreath_luck"), 1.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD).build())
            .component(DataComponents.LORE, ModItems.lore("flower_wreath", 1)));
    /** Lebkuchenherz: der Preis beim Lukas und beim Wettessen. */
    public static final DeferredItem<Item> GINGERBREAD_HEART = ModItems.ITEMS.registerItem("gingerbread_heart", Item::new,
            () -> new Item.Properties().stacksTo(16).food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.7f).build(),
                    Consumables.defaultFood().onConsume(new ApplyStatusEffectsConsumeEffect(List.of(new MobEffectInstance(MobEffects.REGENERATION, 160, 0)))).build())
                    .component(DataComponents.LORE, ModItems.lore("gingerbread_heart", 1)));

    static {
        ModItems.FARMING_TAB.add(GINGERBREAD_HEART);
        ModItems.FARMING_TAB.add(FLOWER_WREATH);
        ModItems.FARMING_TAB.add(HORSESHOE);
    }
}
