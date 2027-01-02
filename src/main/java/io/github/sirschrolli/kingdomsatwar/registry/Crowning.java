package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.festival.crown.CanopyEntity;
import io.github.sirschrolli.kingdomsatwar.festival.crown.CrownFeastEntity;
import io.github.sirschrolli.kingdomsatwar.festival.crown.CrownFlightEntity;
import io.github.sirschrolli.kingdomsatwar.festival.crown.Crownings;
import io.github.sirschrolli.kingdomsatwar.festival.crown.RoyalMantleItem;
import io.github.sirschrolli.kingdomsatwar.festival.crown.SkyShowEntity;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Die Große Krönung mit Umzug, Musik und Feuerwerk (seit 2.0). */
public final class Crowning {
    private Crowning() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Ein Feuerwerk. */
    public static final DeferredHolder<EntityType<?>, EntityType<SkyShowEntity>> SKY_SHOW = ModEntities.ENTITIES.registerEntityType(
            "sky_show", SkyShowEntity::new, MobCategory.MISC, builder -> builder.sized(0.5f, 0.5f).noLootTable().clientTrackingRange(14).updateInterval(20).fireImmune().noSave());
    /** Der Himmel über dem König. */
    public static final DeferredHolder<EntityType<?>, EntityType<CanopyEntity>> CANOPY = ModEntities.ENTITIES.registerEntityType(
            "canopy", CanopyEntity::new, MobCategory.MISC, builder -> builder.sized(2.6f, 3.6f).noLootTable().clientTrackingRange(10).updateInterval(1).fireImmune().noSave());
    /** Die Krone auf ihrem Weg vom Kissen auf sein Haupt. */
    public static final DeferredHolder<EntityType<?>, EntityType<CrownFlightEntity>> CROWN_FLIGHT = ModEntities.ENTITIES.registerEntityType(
            "crown_flight", CrownFlightEntity::new, MobCategory.MISC, builder -> builder.sized(0.6f, 0.5f).noLootTable().clientTrackingRange(8).updateInterval(20).fireImmune().noSave());
    /** Der Festplatz rund um das Banner (gespeichert wie die anderen). */
    public static final DeferredHolder<EntityType<?>, EntityType<CrownFeastEntity>> FEAST = ModEntities.ENTITIES.registerEntityType(
            "crown_feast", CrownFeastEntity::new, MobCategory.MISC, builder -> builder.sized(0.5f, 0.5f).noLootTable().clientTrackingRange(10).updateInterval(100).fireImmune());

    /** Wer wann gekrönt wurde und wem noch ein Feuerwerk zusteht (an der Oberwelt). */
    public static final Supplier<AttachmentType<Crownings.Book>> CROWNINGS = ModAttachments.ATTACHMENTS.register("crownings",
            () -> AttachmentType.builder(() -> new Crownings.Book()).serialize(Crownings.Book.CODEC.fieldOf("crownings")).build());
    /** Während der Feier liegt seine Krone auf dem Kissen: Auf seinem Kopf sieht man sie nicht (alle Spiele wissen das; gespeichert wird es nicht). */
    public static final Supplier<AttachmentType<Boolean>> BARE = ModAttachments.ATTACHMENTS.register("bareheaded",
            () -> AttachmentType.builder(() -> Boolean.FALSE).sync((holder, to) -> true, ByteBufCodecs.BOOL).build());

    /** Die Musik: im Thronsaal, zum Umzug, zum Feuerwerk (tools/audio/crown_music.py; der Ablauf folgt ihren Takten). */
    public static final DeferredHolder<SoundEvent, SoundEvent> RITE = ModSounds.SOUNDS.register("crown.rite", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> MARCH = ModSounds.SOUNDS.register("crown.march", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> NIGHT = ModSounds.SOUNDS.register("crown.night", SoundEvent::createVariableRangeEvent);

    /** Der Krönungsmantel: roter Samt mit Hermelin, mit einer Schleppe, die über den Boden zieht. Getragen auf dem Platz des Umhangs. */
    public static final DeferredItem<RoyalMantleItem> ROYAL_MANTLE = ModItems.ITEMS.registerItem("royal_mantle", RoyalMantleItem::new,
            () -> new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).component(DataComponents.LORE, ModItems.lore("royal_mantle", 2)));

    static {
        ModItems.EQUIPMENT_TAB.add(ROYAL_MANTLE);
    }
}
