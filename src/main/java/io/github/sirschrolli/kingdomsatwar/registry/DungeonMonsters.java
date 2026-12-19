package io.github.sirschrolli.kingdomsatwar.registry;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Gegner der Dungeons (seit 3.2.11): je Dungeonart vier. Hier stehen ihre Spawn-Eier (im Kreativ-Tab der Wesen); die Wesen selbst
 * stehen in {@link ModEntities}, ihre Künste in {@code entity.dungeon.monster}, die Champions in {@code dungeon.DungeonChampions}.
 */
public final class DungeonMonsters {
    private DungeonMonsters() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    // Gruft
    public static final DeferredItem<SpawnEggItem> GRAVE_WARDEN_SPAWN_EGG = egg("grave_warden", () -> ModEntities.GRAVE_WARDEN.get());
    public static final DeferredItem<SpawnEggItem> CRYPT_CRAWLER_SPAWN_EGG = egg("crypt_crawler", () -> ModEntities.CRYPT_CRAWLER.get());
    public static final DeferredItem<SpawnEggItem> BONE_CALLER_SPAWN_EGG = egg("bone_caller", () -> ModEntities.BONE_CALLER.get());
    public static final DeferredItem<SpawnEggItem> WAILING_SPIRIT_SPAWN_EGG = egg("wailing_spirit", () -> ModEntities.WAILING_SPIRIT.get());
    // Schmiede
    public static final DeferredItem<SpawnEggItem> SLAG_GOLEM_SPAWN_EGG = egg("slag_golem", () -> ModEntities.SLAG_GOLEM.get());
    public static final DeferredItem<SpawnEggItem> SPARK_IMP_SPAWN_EGG = egg("spark_imp", () -> ModEntities.SPARK_IMP.get());
    public static final DeferredItem<SpawnEggItem> HAMMER_THRALL_SPAWN_EGG = egg("hammer_thrall", () -> ModEntities.HAMMER_THRALL.get());
    public static final DeferredItem<SpawnEggItem> SOOT_WING_SPAWN_EGG = egg("soot_wing", () -> ModEntities.SOOT_WING.get());
    // Eis
    public static final DeferredItem<SpawnEggItem> FROST_SPIRIT_SPAWN_EGG = egg("frost_spirit", () -> ModEntities.FROST_SPIRIT.get());
    public static final DeferredItem<SpawnEggItem> ICE_SPIDER_SPAWN_EGG = egg("ice_spider", () -> ModEntities.ICE_SPIDER.get());
    public static final DeferredItem<SpawnEggItem> RIME_WOLF_SPAWN_EGG = egg("rime_wolf", () -> ModEntities.RIME_WOLF.get());
    public static final DeferredItem<SpawnEggItem> FROST_TORTOISE_SPAWN_EGG = egg("frost_tortoise", () -> ModEntities.FROST_TORTOISE.get());
    // Versunken
    public static final DeferredItem<SpawnEggItem> SHELL_WARRIOR_SPAWN_EGG = egg("shell_warrior", () -> ModEntities.SHELL_WARRIOR.get());
    public static final DeferredItem<SpawnEggItem> DEEP_EEL_SPAWN_EGG = egg("deep_eel", () -> ModEntities.DEEP_EEL.get());
    public static final DeferredItem<SpawnEggItem> CORAL_GOLEM_SPAWN_EGG = egg("coral_golem", () -> ModEntities.CORAL_GOLEM.get());
    public static final DeferredItem<SpawnEggItem> SILT_KRAKEN_SPAWN_EGG = egg("silt_kraken", () -> ModEntities.SILT_KRAKEN.get());
    // Sandgrab (seit 3.3.3)
    public static final DeferredItem<SpawnEggItem> SCARAB_SPAWN_EGG = egg("scarab", () -> ModEntities.SCARAB.get());
    public static final DeferredItem<SpawnEggItem> SAND_WRAITH_SPAWN_EGG = egg("sand_wraith", () -> ModEntities.SAND_WRAITH.get());
    // die Herren des Sandgrabs (seit 3.3.3)
    public static final DeferredItem<SpawnEggItem> JACKAL_WARDEN_SPAWN_EGG = egg("jackal_warden", () -> ModEntities.JACKAL_WARDEN.get());
    public static final DeferredItem<SpawnEggItem> SAND_PHARAOH_SPAWN_EGG = egg("sand_pharaoh", () -> ModEntities.SAND_PHARAOH.get());
    // Spinnennest (seit 3.3.4)
    public static final DeferredItem<SpawnEggItem> SPIDERLING_SPAWN_EGG = egg("spiderling", () -> ModEntities.SPIDERLING.get());
    public static final DeferredItem<SpawnEggItem> WEB_WEAVER_SPAWN_EGG = egg("web_weaver", () -> ModEntities.WEB_WEAVER.get());
    // die Herren des Spinnennests (seit 3.3.4)
    public static final DeferredItem<SpawnEggItem> SPIDER_KNIGHT_SPAWN_EGG = egg("spider_knight", () -> ModEntities.SPIDER_KNIGHT.get());
    public static final DeferredItem<SpawnEggItem> SPIDER_QUEEN_SPAWN_EGG = egg("spider_queen", () -> ModEntities.SPIDER_QUEEN.get());
    // Pilzhöhle (seit 3.3.5)
    public static final DeferredItem<SpawnEggItem> SPORE_PUFFER_SPAWN_EGG = egg("spore_puffer", () -> ModEntities.SPORE_PUFFER.get());
    public static final DeferredItem<SpawnEggItem> SHROOM_WALKER_SPAWN_EGG = egg("shroom_walker", () -> ModEntities.SHROOM_WALKER.get());
    // die Herren der Pilzhöhle (seit 3.3.5)
    public static final DeferredItem<SpawnEggItem> FUNGAL_COLOSSUS_SPAWN_EGG = egg("fungal_colossus", () -> ModEntities.FUNGAL_COLOSSUS.get());
    public static final DeferredItem<SpawnEggItem> MYCELIUM_MOTHER_SPAWN_EGG = egg("mycelium_mother", () -> ModEntities.MYCELIUM_MOTHER.get());
    // Uhrwerk (seit 3.3.6)
    public static final DeferredItem<SpawnEggItem> CLOCKWORK_SOLDIER_SPAWN_EGG = egg("clockwork_soldier", () -> ModEntities.CLOCKWORK_SOLDIER.get());
    public static final DeferredItem<SpawnEggItem> GEAR_ROLLER_SPAWN_EGG = egg("gear_roller", () -> ModEntities.GEAR_ROLLER.get());
    // die Herren des Uhrwerks (seit 3.3.6)
    public static final DeferredItem<SpawnEggItem> BRASS_SENTINEL_SPAWN_EGG = egg("brass_sentinel", () -> ModEntities.BRASS_SENTINEL.get());
    public static final DeferredItem<SpawnEggItem> CLOCKMAKER_SPAWN_EGG = egg("clockmaker", () -> ModEntities.CLOCKMAKER.get());

    public static List<DeferredItem<SpawnEggItem>> spawnEggs() {
        return List.of(GRAVE_WARDEN_SPAWN_EGG, CRYPT_CRAWLER_SPAWN_EGG, BONE_CALLER_SPAWN_EGG, WAILING_SPIRIT_SPAWN_EGG, SLAG_GOLEM_SPAWN_EGG,
                SPARK_IMP_SPAWN_EGG, HAMMER_THRALL_SPAWN_EGG, SOOT_WING_SPAWN_EGG, FROST_SPIRIT_SPAWN_EGG, ICE_SPIDER_SPAWN_EGG, RIME_WOLF_SPAWN_EGG,
                FROST_TORTOISE_SPAWN_EGG, SHELL_WARRIOR_SPAWN_EGG, DEEP_EEL_SPAWN_EGG, CORAL_GOLEM_SPAWN_EGG, SILT_KRAKEN_SPAWN_EGG,
                SCARAB_SPAWN_EGG, SAND_WRAITH_SPAWN_EGG, JACKAL_WARDEN_SPAWN_EGG, SAND_PHARAOH_SPAWN_EGG, SPIDERLING_SPAWN_EGG,
                WEB_WEAVER_SPAWN_EGG, SPIDER_KNIGHT_SPAWN_EGG, SPIDER_QUEEN_SPAWN_EGG, SPORE_PUFFER_SPAWN_EGG, SHROOM_WALKER_SPAWN_EGG,
                FUNGAL_COLOSSUS_SPAWN_EGG, MYCELIUM_MOTHER_SPAWN_EGG, CLOCKWORK_SOLDIER_SPAWN_EGG, GEAR_ROLLER_SPAWN_EGG, BRASS_SENTINEL_SPAWN_EGG,
                CLOCKMAKER_SPAWN_EGG);
    }

    private static DeferredItem<SpawnEggItem> egg(String name, Supplier<EntityType<? extends Mob>> type) {
        DeferredItem<SpawnEggItem> item = ModItems.ITEMS.registerItem(name + "_spawn_egg", SpawnEggItem::new, p -> p.spawnEgg(type.get()));
        ModItems.DRAGON_TAB.add(item);
        return item;
    }
}
