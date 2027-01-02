package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;

import io.github.sirschrolli.kingdomsatwar.gardens.ButterfliesEntity;
import io.github.sirschrolli.kingdomsatwar.gardens.GardenBook;
import io.github.sirschrolli.kingdomsatwar.gardens.GardenerEntity;
import io.github.sirschrolli.kingdomsatwar.gardens.ScentEffect;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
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

/** Die Hängenden Gärten (seit 2.0): die Gärtnerin, was zwischen den Blumen fliegt, der Blütenduft, der Blumenstrauß und die Blütenkrone. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class HangingGardens {
    private HangingGardens() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredHolder<EntityType<?>, EntityType<GardenerEntity>> GARDENER = ModEntities.ENTITIES.registerEntityType(
            "gardener", GardenerEntity::new, MobCategory.MISC, builder -> builder.sized(0.6f, ModEntities.PERSON).eyeHeight(1.62f).ridingOffset(-0.7f).noLootTable().clientTrackingRange(8)
                    .updateInterval(2).noSave());
    /** Falter und Glühwürmchen: ein Wesen, daraus gezeichnet der ganze Schwarm. */
    public static final DeferredHolder<EntityType<?>, EntityType<ButterfliesEntity>> BUTTERFLIES = ModEntities.ENTITIES.registerEntityType(
            "garden_butterflies", ButterfliesEntity::new, MobCategory.MISC, builder -> builder.sized(0.5f, 0.5f).noLootTable().clientTrackingRange(8).updateInterval(20).fireImmune().noSave());

    /** Das Herbarium: was in welchen Gärten wächst (liegt bei der Oberwelt). */
    public static final Supplier<AttachmentType<GardenBook>> BOOK = ModAttachments.ATTACHMENTS.register("gardens",
            () -> AttachmentType.builder(() -> new GardenBook()).serialize(GardenBook.CODEC.fieldOf("gardens")).build());

    @SubscribeEvent
    static void attributes(EntityAttributeCreationEvent event) {
        event.put(GARDENER.get(), GardenerEntity.createAttributes().build());
    }

    /** Blütenduft: Wer durch die Gärten geht, dem heilen langsam die Wunden – je mehr Blumen blühen, desto länger hält er an. */
    public static final DeferredHolder<MobEffect, MobEffect> SCENT = ModEffects.EFFECTS.register("blossom_scent", () -> new ScentEffect(0xF0A0C8));

    /** Ein Strauß aus den Gärten: für Gesandte und Herrscher, Bürger und Freunde. */
    public static final DeferredItem<Item> BOUQUET = ModItems.ITEMS.registerSimpleItem("blossom_bouquet", p -> p.stacksTo(8).rarity(Rarity.UNCOMMON)
            .component(DataComponents.LORE, ModItems.lore("blossom_bouquet", 2)));

    /** Die Blütenkrone: für jeden, der zu den zwanzig Blumen beigetragen hat. */
    public static final DeferredItem<Item> CROWN = ModItems.ITEMS.registerSimpleItem("blossom_crown", p -> p.stacksTo(1).rarity(Rarity.EPIC)
            .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD).setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER).build())
            .attributes(ItemAttributeModifiers.builder()
                    .add(Attributes.MAX_HEALTH, new AttributeModifier(KingdomsAtWar.id("blossom_crown_health"), 4.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HEAD)
                    .build())
            .component(DataComponents.LORE, ModItems.lore("blossom_crown", 2)));

    static {
        ModItems.EQUIPMENT_TAB.add(CROWN);
        ModItems.EQUIPMENT_TAB.add(BOUQUET);
    }

    // ------------------------------------------------------------------ Klänge

    /** Wasser aus der Gießkanne. */
    public static final DeferredHolder<SoundEvent, SoundEvent> POUR = sound("pour");
    /** Eine neue Blume ist angewachsen: ein paar helle Saiten. */
    public static final DeferredHolder<SoundEvent, SoundEvent> BLOOMED = sound("bloomed");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return ModSounds.SOUNDS.register("gardens." + name, SoundEvent::createVariableRangeEvent);
    }
}
