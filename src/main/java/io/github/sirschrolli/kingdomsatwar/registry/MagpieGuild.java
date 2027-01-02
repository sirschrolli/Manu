package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.magpie.BellStringBlock;
import io.github.sirschrolli.kingdomsatwar.magpie.DenPropEntity;
import io.github.sirschrolli.kingdomsatwar.magpie.FeatherFlightEntity;
import io.github.sirschrolli.kingdomsatwar.magpie.FlockEntity;
import io.github.sirschrolli.kingdomsatwar.magpie.Guild;
import io.github.sirschrolli.kingdomsatwar.magpie.MagpieEntity;
import io.github.sirschrolli.kingdomsatwar.magpie.MagpieFeatherItem;
import io.github.sirschrolli.kingdomsatwar.magpie.MagpieNestBlock;
import io.github.sirschrolli.kingdomsatwar.magpie.SmokeBallEntity;
import io.github.sirschrolli.kingdomsatwar.magpie.SmokeBallItem;
import io.github.sirschrolli.kingdomsatwar.magpie.ThiefEntity;
import io.github.sirschrolli.kingdomsatwar.magpie.TrinketBlock;
import io.github.sirschrolli.kingdomsatwar.magpie.TrinketBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;

/** Die Diebesgilde „Die Elstern“ (seit 2.0): Diebe, ihre Anführerin, ihr Nest und was darin hängt. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class MagpieGuild {
    private MagpieGuild() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    // ------------------------------------------------------------------ Wesen

    /** Ein Dieb der Gilde (gespeichert wird nur, wer gefangen ist). */
    public static final DeferredHolder<EntityType<?>, EntityType<ThiefEntity>> THIEF = ModEntities.ENTITIES.registerEntityType(
            "thief", ThiefEntity::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, ModEntities.PERSON).eyeHeight(1.62f).ridingOffset(-0.7f).clientTrackingRange(10).updateInterval(2));
    /** Die Elster selbst. */
    public static final DeferredHolder<EntityType<?>, EntityType<MagpieEntity>> MAGPIE = ModEntities.ENTITIES.registerEntityType(
            "magpie_mistress", MagpieEntity::new, MobCategory.MONSTER, builder -> builder.sized(0.6f, ModEntities.PERSON).eyeHeight(1.62f).ridingOffset(-0.7f).clientTrackingRange(10).updateInterval(1).noSave());
    /** Die Vögel: auf dem Baum und im Schwarm (gezeichnet, keine Tiere). */
    public static final DeferredHolder<EntityType<?>, EntityType<FlockEntity>> FLOCK = ModEntities.ENTITIES.registerEntityType(
            "magpie_flock", FlockEntity::new, MobCategory.MISC, builder -> builder.sized(0.5f, 0.5f).noLootTable().clientTrackingRange(12).updateInterval(20).fireImmune().noSave());
    /** Was im Nest steht: Sessel, Würfeltisch, Bude, Hängematte, Zielscheibe. */
    public static final DeferredHolder<EntityType<?>, EntityType<DenPropEntity>> PROP = ModEntities.ENTITIES.registerEntityType(
            "den_prop", DenPropEntity::new, MobCategory.MISC, builder -> builder.sized(1.0f, 1.0f).noLootTable().clientTrackingRange(8).updateInterval(40).fireImmune().noSave());
    /** Die Feder, die den Weg weist. */
    public static final DeferredHolder<EntityType<?>, EntityType<FeatherFlightEntity>> FEATHER_FLIGHT = ModEntities.ENTITIES.registerEntityType(
            "feather_flight", FeatherFlightEntity::new, MobCategory.MISC, builder -> builder.sized(0.25f, 0.25f).noLootTable().clientTrackingRange(6).updateInterval(1).fireImmune().noSave());
    public static final DeferredHolder<EntityType<?>, EntityType<SmokeBallEntity>> THROWN_SMOKE_BALL = ModEntities.ENTITIES.registerEntityType(
            "smoke_ball", SmokeBallEntity::new, MobCategory.MISC, builder -> builder.sized(0.25f, 0.25f).noLootTable().clientTrackingRange(4).updateInterval(10));

    // ------------------------------------------------------------------ Dinge

    /** Die Feder der Elstern: Sie fliegt ein Stück voraus, in die Richtung ihres Nests. Wer mit ihnen im Bund ist, ruft damit jemanden herbei. */
    public static final DeferredItem<MagpieFeatherItem> FEATHER = ModItems.ITEMS.registerItem("magpie_feather", MagpieFeatherItem::new,
            () -> new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("magpie_feather", 2)));
    /** Rauchkugel: Wo sie platzt, sieht vier Sekunden lang niemand etwas. */
    public static final DeferredItem<SmokeBallItem> SMOKE_BALL = ModItems.ITEMS.registerItem("smoke_ball", SmokeBallItem::new,
            () -> new Item.Properties().stacksTo(16).component(DataComponents.LORE, ModItems.lore("smoke_ball", 2)));

    /** Glänzendes an einer Schnur: Löffel, Schlüssel, Münzen … Was es ist, hängt davon ab, wo es hängt. */
    public static final DeferredBlock<TrinketBlock> TRINKET = ModBlocks.blockWithItem("trinket", TrinketBlock::new,
            p -> p.mapColor(MapColor.NONE).strength(0.2f).sound(SoundType.CHAIN).noOcclusion().noCollision().pushReaction(PushReaction.POPPED),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("trinket", 1)), ModBlocks.BUILDING_TAB);
    /** Eine Schnur mit Glöckchen: Nur wer sich duckt, kommt darunter durch, ohne dass es läutet. */
    public static final DeferredBlock<BellStringBlock> BELL_STRING = ModBlocks.blockWithItem("bell_string", BellStringBlock::new,
            p -> p.mapColor(MapColor.NONE).strength(0.2f).sound(SoundType.CHAIN).noOcclusion().noCollision().pushReaction(PushReaction.POPPED),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("bell_string", 1)), ModBlocks.BUILDING_TAB);
    /** Ein Elsternnest: Was darin glänzt, darf man nehmen. */
    public static final DeferredBlock<MagpieNestBlock> NEST = ModBlocks.blockWithItem("magpie_nest", MagpieNestBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(0.6f).sound(SoundType.GRASS).noOcclusion().pushReaction(PushReaction.POPPED).ignitedByLava(),
            ip -> ip.component(DataComponents.LORE, ModItems.lore("magpie_nest", 1)), ModBlocks.BUILDING_TAB);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrinketBlockEntity>> TRINKET_ENTITY = ModBlockEntities.BLOCK_ENTITIES.register("trinket",
            () -> new BlockEntityType<>(TrinketBlockEntity::new, TRINKET.get(), BELL_STRING.get()));

    // ------------------------------------------------------------------ Klänge (tools/audio/diebe_klang.py)

    public static final DeferredHolder<SoundEvent, SoundEvent> WHISTLE = sound("whistle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SMOKE_BURST = sound("smoke");
    public static final DeferredHolder<SoundEvent, SoundEvent> JINGLE = sound("jingle");
    public static final DeferredHolder<SoundEvent, SoundEvent> BELLS = sound("bells");
    public static final DeferredHolder<SoundEvent, SoundEvent> COIN = sound("coin");
    public static final DeferredHolder<SoundEvent, SoundEvent> FEATHER_RISES = sound("feather");
    public static final DeferredHolder<SoundEvent, SoundEvent> SWARM = sound("swarm");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return ModSounds.SOUNDS.register("magpie." + name, SoundEvent::createVariableRangeEvent);
    }

    // ------------------------------------------------------------------ Gedächtnis

    /** Wie die Gilde zu wem steht (an der Oberwelt). */
    public static final Supplier<AttachmentType<Guild.Book>> BOOK = ModAttachments.ATTACHMENTS.register("magpies",
            () -> AttachmentType.builder(() -> new Guild.Book()).serialize(Guild.Book.CODEC.fieldOf("guilds")).build());

    @SubscribeEvent
    static void attributes(EntityAttributeCreationEvent event) {
        event.put(THIEF.get(), ThiefEntity.createAttributes().build());
        event.put(MAGPIE.get(), MagpieEntity.createAttributes().build());
    }

    static {
        ModItems.KINGDOM_TAB.add(FEATHER);
        ModItems.KINGDOM_TAB.add(SMOKE_BALL);
    }
}
