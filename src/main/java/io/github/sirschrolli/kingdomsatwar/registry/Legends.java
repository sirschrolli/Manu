package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.Basilisk;
import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.BasiliskEyeItem;
import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.StoneStatue;
import io.github.sirschrolli.kingdomsatwar.entity.creature.kobold.Kobold;
import io.github.sirschrolli.kingdomsatwar.entity.creature.mimic.Mimic;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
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

    public static final DeferredItem<SpawnEggItem> BASILISK_SPAWN_EGG = ModItems.ITEMS.registerItem("basilisk_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(BASILISK.get()));

    public static final DeferredItem<SpawnEggItem> MIMIC_SPAWN_EGG = ModItems.ITEMS.registerItem("mimic_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(MIMIC.get()));

    public static final DeferredItem<SpawnEggItem> KOBOLD_SPAWN_EGG = ModItems.ITEMS.registerItem("kobold_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(KOBOLD.get()));

    /** Das Basiliskenauge: sein Blick, noch dreimal – wer es den Feinden entgegenhält, lässt sie für Augenblicke zu Stein werden. */
    public static final DeferredItem<BasiliskEyeItem> BASILISK_EYE = ModItems.ITEMS.registerItem("basilisk_eye", BasiliskEyeItem::new,
            p -> p.durability(BasiliskEyeItem.USES).rarity(Rarity.RARE).component(DataComponents.LORE, ModItems.lore("basilisk_eye", 2)));

    static {
        ModItems.DRAGON_TAB.add(BASILISK_SPAWN_EGG);
        ModItems.EQUIPMENT_TAB.add(BASILISK_EYE);
        ModItems.DRAGON_TAB.add(MIMIC_SPAWN_EGG);
        ModItems.DRAGON_TAB.add(KOBOLD_SPAWN_EGG);
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(BASILISK.get(), Basilisk.createAttributes().build());
        event.put(STONE_STATUE.get(), StoneStatue.createAttributes().build());
        event.put(MIMIC.get(), Mimic.createAttributes().build());
        event.put(KOBOLD.get(), Kobold.createAttributes().build());
    }

    public static void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(BASILISK.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Basilisk::checkBasiliskSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(MIMIC.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Mimic::checkMimicSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(KOBOLD.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Kobold::checkKoboldSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
