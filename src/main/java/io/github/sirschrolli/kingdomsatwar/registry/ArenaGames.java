package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.games.ArenaBook;
import io.github.sirschrolli.kingdomsatwar.games.ArenaPropEntity;
import io.github.sirschrolli.kingdomsatwar.games.CrowdEntity;
import io.github.sirschrolli.kingdomsatwar.games.GladiatorEntity;
import io.github.sirschrolli.kingdomsatwar.games.ThrownAxeEntity;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Die Spiele in der Großen Arena (seit 2.0): die Menge auf den Rängen, wer dort kämpft und was es zu gewinnen gibt. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class ArenaGames {
    private ArenaGames() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Die Menge: ein Wesen, daraus gezeichnet gut dreihundert Zuschauer. */
    public static final DeferredHolder<EntityType<?>, EntityType<CrowdEntity>> CROWD = ModEntities.ENTITIES.registerEntityType(
            "arena_crowd", CrowdEntity::new, MobCategory.MISC, builder -> builder.sized(0.5f, 0.5f).noLootTable().clientTrackingRange(10).updateInterval(10).fireImmune().noSave());

    /** Die Kämpfer und der Arenameister. */
    public static final DeferredHolder<EntityType<?>, EntityType<GladiatorEntity>> GLADIATOR = ModEntities.ENTITIES.registerEntityType(
            "gladiator", GladiatorEntity::new, MobCategory.MISC, builder -> builder.sized(0.6f, ModEntities.PERSON).eyeHeight(1.62f).ridingOffset(-0.7f).noLootTable().clientTrackingRange(10)
                    .updateInterval(1).noSave());
    /** Eine Axt der Nordfrau im Flug. */
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownAxeEntity>> THROWN_AXE = ModEntities.ENTITIES.registerEntityType(
            "arena_axe", ThrownAxeEntity::new, MobCategory.MISC, builder -> builder.sized(0.6f, 0.4f).noLootTable().clientTrackingRange(8).updateInterval(1).fireImmune().noSave());
    /** Gong und Gittertore. */
    public static final DeferredHolder<EntityType<?>, EntityType<ArenaPropEntity>> PROP = ModEntities.ENTITIES.registerEntityType(
            "arena_prop", ArenaPropEntity::new, MobCategory.MISC, builder -> builder.sized(1.2f, 2.3f).noLootTable().clientTrackingRange(8).updateInterval(20).fireImmune().noSave());

    /** Ruhm der Arenen und wie weit jeder Spieler ist (liegt bei der Oberwelt). */
    public static final Supplier<AttachmentType<ArenaBook>> BOOK = ModAttachments.ATTACHMENTS.register("arenas",
            () -> AttachmentType.builder(() -> new ArenaBook()).serialize(ArenaBook.CODEC.fieldOf("arenas")).build());

    @SubscribeEvent
    static void attributes(EntityAttributeCreationEvent event) {
        event.put(GLADIATOR.get(), GladiatorEntity.createAttributes().build());
    }

    /** Der Siegerkranz aus vergoldetem Lorbeer. */
    public static final DeferredItem<Item> LAUREL = ModItems.ITEMS.registerSimpleItem("arena_laurel", p -> p.stacksTo(1).rarity(Rarity.EPIC)
            .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD).setEquipSound(SoundEvents.ARMOR_EQUIP_GOLD).build())
            .attributes(ItemAttributeModifiers.builder()
                    .add(Attributes.MAX_HEALTH, new AttributeModifier(KingdomsAtWar.id("arena_laurel_health"), 4.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD)
                    .add(Attributes.LUCK, new AttributeModifier(KingdomsAtWar.id("arena_laurel_luck"), 1.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD).build())
            .component(DataComponents.LORE, ModItems.lore("arena_laurel", 2)));

    static {
        ModItems.EQUIPMENT_TAB.add(LAUREL);
    }

    // ------------------------------------------------------------------ Klänge

    public static final DeferredHolder<SoundEvent, SoundEvent> CROWD_MURMUR = sound("crowd.murmur");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROWD_CHEER = sound("crowd.cheer");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROWD_CLAP = sound("crowd.clap");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROWD_BOO = sound("crowd.boo");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROWD_GASP = sound("crowd.gasp");
    public static final DeferredHolder<SoundEvent, SoundEvent> CROWD_STOMP = sound("crowd.stomp");
    public static final DeferredHolder<SoundEvent, SoundEvent> GONG = sound("gong");
    public static final DeferredHolder<SoundEvent, SoundEvent> GATE_UP = sound("gate_up");
    public static final DeferredHolder<SoundEvent, SoundEvent> GATE_DOWN = sound("gate_down");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return ModSounds.SOUNDS.register("games." + name, SoundEvent::createVariableRangeEvent);
    }
}
