package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.Basilisk;
import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.BasiliskEyeItem;
import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.StoneStatue;
import io.github.sirschrolli.kingdomsatwar.entity.creature.centaur.Centaur;
import io.github.sirschrolli.kingdomsatwar.entity.creature.giantturtle.GiantTurtle;
import io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.Kobold;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mammoth.Mammoth;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.Mimic;
import io.github.sirschrolli.kingdomsatwar.entity.creature.bloodhound.Bloodhound;
import io.github.sirschrolli.kingdomsatwar.entity.creature.pigeon.CarrierPigeon;
import io.github.sirschrolli.kingdomsatwar.entity.creature.trufflepig.TrufflePig;
import io.github.sirschrolli.kingdomsatwar.entity.creature.yeti.IceChunk;
import io.github.sirschrolli.kingdomsatwar.entity.creature.yeti.IceChunkItem;
import io.github.sirschrolli.kingdomsatwar.entity.creature.yeti.Yeti;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die neuen Wesen (seit 3.4): Wesenarten, Spawn-Eier, Werte und Regeln für ihr Auftreten.
 * <ul>
 *     <li><b>Basilisk</b> (3.4.0): der König der Schlangen – sein Blick versteinert langsam, ein Schild wirft ihn zurück; dazu die
 *     Steinbilder seiner Opfer und sein Auge.</li>
 *     <li><b>Mimik</b> (3.4.1): eine Truhe, die beißt – in dunklen Höhlen und aus verfluchten Dungeontruhen; mit Gold zu zähmen, dann
 *     eine Truhe auf Beinen.</li>
 *     <li><b>Kobold</b> (3.4.2): ein kleiner Dieb in den Höhlen – stiehlt Fackeln und Erz und greift Spielern in die Tasche.</li>
 *     <li><b>Yeti</b> (3.4.3): der Schneemensch der Gletscher – brüllt, trommelt sich auf die Brust und schleudert Eisbrocken; im
 *     Schneesturm auch am Tag unterwegs. Dazu die Eisbrocken.</li>
 *     <li><b>Mammut</b> (3.4.4): in Herden im Schnee – trägt zwei Reiter und Lasten, trampelt im Ansturm Feinde nieder.</li>
 *     <li><b>Riesenschildkröte</b> (3.4.5): in den warmen Meeren – trägt zwei Reiter, taucht, wohin man schaut, und zieht sich bei
 *     Gefahr in den Panzer zurück.</li>
 *     <li><b>Zentauren</b> (3.4.6): das Reitervolk der Steppen – Trupps mit Bögen, die Monster jagen und ihre Freunde verteidigen.</li>
 *     <li><b>Trüffelschwein</b> (3.4.7): in den Wäldern – mit Pilzen zu zähmen, gräbt an den Bäumen Trüffel aus; dazu die Trüffel
 *     und das Trüffelragout.</li>
 * </ul>
 */
public final class Legends {
    private Legends() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Der Basilisk: haust im alten Brunnen und in Tropfsteinhöhlen; sein Blick versteinert. */
    public static final DeferredHolder<EntityType<?>, EntityType<Basilisk>> BASILISK = ModEntities.ENTITIES.registerEntityType(
            "basilisk", Basilisk::new, MobCategory.MONSTER,
            builder -> builder.sized(1.5f, 1.2f).eyeHeight(1.0f).clientTrackingRange(10).notInPeaceful());

    /** Ein Steinbild: wer dem Blick des Basilisken begegnet ist (in seiner Zisterne; zerfällt unter einem Schlag). */
    public static final DeferredHolder<EntityType<?>, EntityType<StoneStatue>> STONE_STATUE = ModEntities.ENTITIES.registerEntityType(
            "stone_statue", StoneStatue::new, MobCategory.MISC,
            builder -> builder.sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10).fireImmune());

    /**
     * Die Mimik: steht als Truhe da und beißt (Größe einer Truhe; erwacht wächst sie auf ihren Beinen). Eine zahme gibt es auch im
     * Frieden – die wilden verschwinden dort von selbst.
     */
    public static final DeferredHolder<EntityType<?>, EntityType<Mimic>> MIMIC = ModEntities.ENTITIES.registerEntityType(
            "mimic", Mimic::new, MobCategory.MONSTER,
            builder -> builder.sized(0.875f, 0.875f).eyeHeight(0.6f).clientTrackingRange(10));

    /** Der Kobold: ein kleiner Dieb aus den Höhlen (gut drei Viertel eines Blocks groß, mit der Mütze fast einen). */
    public static final DeferredHolder<EntityType<?>, EntityType<Kobold>> KOBOLD = ModEntities.ENTITIES.registerEntityType(
            "kobold", Kobold::new, MobCategory.MONSTER,
            builder -> builder.sized(0.5f, 0.85f).eyeHeight(0.62f).clientTrackingRange(8).notInPeaceful());

    /** Der Yeti: der Schneemensch der Gletscher (gut zweieinhalb Blöcke groß, gebeugt, breite Schultern). */
    public static final DeferredHolder<EntityType<?>, EntityType<Yeti>> YETI = ModEntities.ENTITIES.registerEntityType(
            "yeti", Yeti::new, MobCategory.MONSTER,
            builder -> builder.sized(1.4f, 2.45f).eyeHeight(2.05f).clientTrackingRange(10).notInPeaceful());

    /** Das Mammut: in Herden im Schnee (zwei Blöcke breit, knapp drei hoch); zu zähmen, zu reiten und zu beladen. */
    public static final DeferredHolder<EntityType<?>, EntityType<Mammoth>> MAMMOTH = ModEntities.ENTITIES.registerEntityType(
            "mammoth", Mammoth::new, MobCategory.CREATURE,
            builder -> builder.sized(2.0f, 2.9f).eyeHeight(2.4f).clientTrackingRange(10));

    /** Die Riesenschildkröte: in den warmen Meeren (gut zwei Blöcke breit, über einen Block hoch); zu zähmen, zu reiten, taucht. */
    public static final DeferredHolder<EntityType<?>, EntityType<GiantTurtle>> GIANT_TURTLE = ModEntities.ENTITIES.registerEntityType(
            "giant_turtle", GiantTurtle::new, MobCategory.WATER_CREATURE,
            builder -> builder.sized(2.2f, 1.3f).eyeHeight(0.8f).clientTrackingRange(10));

    /** Der Zentaur: in Trupps in den Savannen (gut einen Block breit, zweieinhalb hoch); Bogenschützen zu Pferd. */
    public static final DeferredHolder<EntityType<?>, EntityType<Centaur>> CENTAUR = ModEntities.ENTITIES.registerEntityType(
            "centaur", Centaur::new, MobCategory.CREATURE,
            builder -> builder.sized(1.3f, 2.45f).eyeHeight(2.2f).clientTrackingRange(10));

    /** Das Trüffelschwein: in den Wäldern (etwas kleiner als ein Hausschwein); gräbt an den Bäumen Trüffel aus. */
    public static final DeferredHolder<EntityType<?>, EntityType<TrufflePig>> TRUFFLE_PIG = ModEntities.ENTITIES.registerEntityType(
            "truffle_pig", TrufflePig::new, MobCategory.CREATURE,
            builder -> builder.sized(0.8f, 0.85f).eyeHeight(0.6f).clientTrackingRange(10));

    /** Der Bluthund (3.4.8): ein großer Spürhund, der mit einem Steckbrief der Fährte einer Bande bis ins Lager folgt. */
    public static final DeferredHolder<EntityType<?>, EntityType<Bloodhound>> BLOODHOUND = ModEntities.ENTITIES.registerEntityType(
            "bloodhound", Bloodhound::new, MobCategory.CREATURE,
            builder -> builder.sized(0.7f, 0.95f).eyeHeight(0.75f).clientTrackingRange(10));

    /** Die Brieftaube (3.4.9): pickt auf den Ebenen; gezähmt trägt sie Briefe und Bündel zu Mitspielern. */
    public static final DeferredHolder<EntityType<?>, EntityType<CarrierPigeon>> CARRIER_PIGEON = ModEntities.ENTITIES.registerEntityType(
            "carrier_pigeon", CarrierPigeon::new, MobCategory.CREATURE,
            builder -> builder.sized(0.45f, 0.5f).eyeHeight(0.42f).clientTrackingRange(10));

    /** Ein Eisbrocken: vom Yeti geschleudert (oder klein aus der Hand eines Spielers). */
    public static final DeferredHolder<EntityType<?>, EntityType<IceChunk>> ICE_CHUNK = ModEntities.ENTITIES.registerEntityType(
            "ice_chunk", IceChunk::new, MobCategory.MISC,
            builder -> builder.sized(0.7f, 0.7f).noLootTable().clientTrackingRange(10).updateInterval(1));

    public static final DeferredItem<SpawnEggItem> BASILISK_SPAWN_EGG = ModItems.ITEMS.registerItem("basilisk_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(BASILISK.get()));

    public static final DeferredItem<SpawnEggItem> MIMIC_SPAWN_EGG = ModItems.ITEMS.registerItem("mimic_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(MIMIC.get()));

    public static final DeferredItem<SpawnEggItem> KOBOLD_SPAWN_EGG = ModItems.ITEMS.registerItem("kobold_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(KOBOLD.get()));

    public static final DeferredItem<SpawnEggItem> YETI_SPAWN_EGG = ModItems.ITEMS.registerItem("yeti_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(YETI.get()));

    public static final DeferredItem<SpawnEggItem> MAMMOTH_SPAWN_EGG = ModItems.ITEMS.registerItem("mammoth_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(MAMMOTH.get()));

    public static final DeferredItem<SpawnEggItem> GIANT_TURTLE_SPAWN_EGG = ModItems.ITEMS.registerItem("giant_turtle_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(GIANT_TURTLE.get()));

    public static final DeferredItem<SpawnEggItem> CENTAUR_SPAWN_EGG = ModItems.ITEMS.registerItem("centaur_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(CENTAUR.get()));

    public static final DeferredItem<SpawnEggItem> TRUFFLE_PIG_SPAWN_EGG = ModItems.ITEMS.registerItem("truffle_pig_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(TRUFFLE_PIG.get()));

    public static final DeferredItem<SpawnEggItem> BLOODHOUND_SPAWN_EGG = ModItems.ITEMS.registerItem("bloodhound_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(BLOODHOUND.get()));

    public static final DeferredItem<SpawnEggItem> CARRIER_PIGEON_SPAWN_EGG = ModItems.ITEMS.registerItem("carrier_pigeon_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(CARRIER_PIGEON.get()));

    /** Die Trüffel: was das Trüffelschwein ausgräbt – roh kaum sättigend, aber eine edle Zutat (auf dem Markt teuer). */
    public static final DeferredItem<Item> TRUFFLE = ModItems.ITEMS.registerSimpleItem("truffle", p -> p.food(new FoodProperties.Builder()
            .nutrition(2).saturationModifier(0.4f).build()).component(DataComponents.LORE, ModItems.lore("truffle", 1)));

    /** Trüffelragout: Pilze, Kartoffeln und gehobelte Trüffel – ein Festessen, das kräftigt. */
    public static final DeferredItem<Item> TRUFFLE_RAGOUT = ModItems.ITEMS.registerSimpleItem("truffle_ragout", p -> p.food(
            new FoodProperties.Builder().nutrition(10).saturationModifier(0.8f).build(), Consumables.defaultFood().consumeSeconds(1.6f)
                    .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0))).build())
            .usingConvertsTo(Items.BOWL).stacksTo(1).component(DataComponents.LORE, ModItems.lore("truffle_ragout", 1)));

    /** Ein Eisbrocken aus der Beute des Yetis: zum Werfen (Schaden, langsamer, frieren). */
    public static final DeferredItem<IceChunkItem> ICE_CHUNK_ITEM = ModItems.ITEMS.registerItem("ice_chunk", IceChunkItem::new,
            p -> p.stacksTo(16));

    /** Das Basiliskenauge: sein Blick, noch dreimal – wer es den Feinden entgegenhält, lässt sie für Augenblicke zu Stein werden. */
    public static final DeferredItem<BasiliskEyeItem> BASILISK_EYE = ModItems.ITEMS.registerItem("basilisk_eye", BasiliskEyeItem::new,
            p -> p.durability(BasiliskEyeItem.USES).rarity(Rarity.RARE).component(DataComponents.LORE, ModItems.lore("basilisk_eye", 2)));

    static {
        ModItems.DRAGON_TAB.add(BASILISK_SPAWN_EGG);
        ModItems.EQUIPMENT_TAB.add(BASILISK_EYE);
        ModItems.DRAGON_TAB.add(MIMIC_SPAWN_EGG);
        ModItems.DRAGON_TAB.add(KOBOLD_SPAWN_EGG);
        ModItems.DRAGON_TAB.add(YETI_SPAWN_EGG);
        ModItems.EQUIPMENT_TAB.add(ICE_CHUNK_ITEM);
        ModItems.DRAGON_TAB.add(MAMMOTH_SPAWN_EGG);
        ModItems.DRAGON_TAB.add(GIANT_TURTLE_SPAWN_EGG);
        ModItems.DRAGON_TAB.add(CENTAUR_SPAWN_EGG);
        ModItems.DRAGON_TAB.add(TRUFFLE_PIG_SPAWN_EGG);
        ModItems.FARMING_TAB.add(TRUFFLE);
        ModItems.FARMING_TAB.add(TRUFFLE_RAGOUT);
        ModItems.DRAGON_TAB.add(BLOODHOUND_SPAWN_EGG);
        ModItems.DRAGON_TAB.add(CARRIER_PIGEON_SPAWN_EGG);
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(BASILISK.get(), Basilisk.createAttributes().build());
        event.put(STONE_STATUE.get(), StoneStatue.createAttributes().build());
        event.put(MIMIC.get(), Mimic.createAttributes().build());
        event.put(KOBOLD.get(), Kobold.createAttributes().build());
        event.put(YETI.get(), Yeti.createAttributes().build());
        event.put(MAMMOTH.get(), Mammoth.createAttributes().build());
        event.put(GIANT_TURTLE.get(), GiantTurtle.createAttributes().build());
        event.put(CENTAUR.get(), Centaur.createAttributes().build());
        event.put(TRUFFLE_PIG.get(), TrufflePig.createAttributes().build());
        event.put(BLOODHOUND.get(), Bloodhound.createAttributes().build());
        event.put(CARRIER_PIGEON.get(), CarrierPigeon.createAttributes().build());
    }

    public static void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(BASILISK.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Basilisk::checkBasiliskSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(MIMIC.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Mimic::checkMimicSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(KOBOLD.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Kobold::checkKoboldSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(YETI.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Yeti::checkYetiSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(MAMMOTH.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Mammoth::checkMammothSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(GIANT_TURTLE.get(), SpawnPlacementTypes.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GiantTurtle::checkGiantTurtleSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(CENTAUR.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Centaur::checkCentaurSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(TRUFFLE_PIG.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                TrufflePig::checkTrufflePigSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(BLOODHOUND.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Bloodhound::checkBloodhoundSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(CARRIER_PIGEON.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                CarrierPigeon::checkPigeonSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
