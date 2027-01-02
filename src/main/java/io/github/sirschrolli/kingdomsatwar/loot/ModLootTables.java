package io.github.sirschrolli.kingdomsatwar.loot;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;

/** Schlüssel für eigene Loot-Tables, die nicht zu einem Block gehören. */
public final class ModLootTables {
    /** Samen, die beim Abbauen von Gras zusätzlich fallen können. */
    public static final ResourceKey<LootTable> GRASS_SEEDS =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("gameplay/grass_seeds"));
    /** Münzen von besiegten Monstern (über einen globalen Loot-Modifier). */
    public static final ResourceKey<LootTable> MONSTER_COINS =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("gameplay/monster_coins"));
    /** Froschlichter: frisst ein eigener Frosch einen kleinen Magmawürfel (über einen globalen Loot-Modifier). */
    public static final ResourceKey<LootTable> FROGLIGHTS =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("gameplay/froglights"));
    /** Ein Glücksfund (seit 2.0): liegt mitunter obendrauf, wenn ein Spieler mit Glück eine Truhe öffnet (siehe LuckLoot). */
    public static final ResourceKey<LootTable> LUCKY_FIND =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("gameplay/lucky_find"));
    /** Angeln (seit 0.79): die Truhe im Drill, wenn in Lava geangelt wird. */
    public static final ResourceKey<LootTable> FISHING_TREASURE_LAVA =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("gameplay/fishing/treasure_lava"));
    /** Angeln: die Truhe im Drill, wenn in der Leere geangelt wird. */
    public static final ResourceKey<LootTable> FISHING_TREASURE_VOID =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("gameplay/fishing/treasure_void"));
    /** Truhe in den Burgruinen. */
    public static final ResourceKey<LootTable> CASTLE_RUIN_CHEST =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/castle_ruin"));
    /** Truhe in der verfallenen Sturmwarte auf Voltarions Sturmgipfel. */
    public static final ResourceKey<LootTable> STORM_WATCHTOWER_CHEST =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/storm_watchtower"));
    /** Truhen am Thron der Tiefe in Thalassas Versunkener Grotte. */
    public static final ResourceKey<LootTable> SUNKEN_GROTTO_CHEST =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/sunken_grotto"));
    /** Truhen und Fässer in den Dörfern der Umbrer (Wohnhaus, Schmiede, Kräuterhütte, Seherturm). */
    /** Bauwerke der Schattenwelt. */
    /** Truhen in den schwerelosen Ruinen der Leere. */
    public static final ResourceKey<LootTable> VOID_RUIN_CHEST = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/void_ruin"));
    /** Truhen in den Ruinen des Feenreichs. */
    public static final ResourceKey<LootTable> FAE_RUIN_CHEST = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/fae_ruin"));
    /** Die Truhe in der Hütte des Vorarbeiters im alten Mondsteinbruch (seit 0.96). */
    public static final ResourceKey<LootTable> MOONSTONE_QUARRY_CHEST =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/moonstone_quarry"));
    public static final ResourceKey<LootTable> MOON_TEMPLE_CHEST = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/moon_temple"));
    /** Die Truhen der Hexengrotte (im Wrack und hinter dem Kessel, seit 0.97). */
    public static final ResourceKey<LootTable> WITCH_GROTTO_CHEST = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/witch_grotto"));
    /** Die Truhe in der Hütte des Seelenhirten (0.98). */
    public static final ResourceKey<LootTable> SOUL_PEN_CHEST = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/soul_pen"));
    public static final ResourceKey<LootTable> STAR_WEB_CHEST = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/star_web"));
    public static final ResourceKey<LootTable> CLOCK_TOWER_CHEST = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/clock_tower"));
    public static final ResourceKey<LootTable> MOON_TEMPLE_CRYPT = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/moon_temple_crypt"));
    public static final ResourceKey<LootTable> CRYSTAL_MINE_CHEST = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/crystal_mine"));
    public static final ResourceKey<LootTable> LIGHTHOUSE_CHEST = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/lighthouse"));
    public static final ResourceKey<LootTable> OLD_WORLD_RUIN_CHEST =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/old_world_ruin"));
    /** Truhen in den Türmen der Erzmagier: Eingangshalle, Bibliothek, Laboratorium, Kammer und Sanktum. */
    public static final ResourceKey<LootTable> MAGE_TOWER_HALL = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/mage_tower_hall"));
    public static final ResourceKey<LootTable> MAGE_TOWER_LIBRARY =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/mage_tower_library"));
    public static final ResourceKey<LootTable> MAGE_TOWER_LABORATORY =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/mage_tower_laboratory"));
    public static final ResourceKey<LootTable> MAGE_TOWER_QUARTERS =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/mage_tower_quarters"));
    public static final ResourceKey<LootTable> MAGE_TOWER_SANCTUM =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/mage_tower_sanctum"));
    /** Truhen in den Türmen der Schattenzitadelle. */
    public static final ResourceKey<LootTable> SHADOW_CITADEL_CHEST =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/shadow_citadel"));
    public static final ResourceKey<LootTable> UMBRER_HOUSE = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/umbrer_house"));
    public static final ResourceKey<LootTable> UMBRER_SMITHY = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/umbrer_smithy"));
    public static final ResourceKey<LootTable> UMBRER_HERBALIST =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/umbrer_herbalist"));
    public static final ResourceKey<LootTable> UMBRER_SEER = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/umbrer_seer"));
    public static final ResourceKey<LootTable> UMBRER_WORKSHOP =
            ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/umbrer_workshop"));
    /** Was man mit dem Pinsel aus dem Kies eines Drachennests ausgräbt (je Art). */
    public static final Map<DragonType, ResourceKey<LootTable>> DRAGON_NEST_ARCHAEOLOGY;

    /** Truhen und Fässer in den Dörfern der Oberwelt – je Gebäude eine eigene Beute. */
    public static final ResourceKey<LootTable> VILLAGE_HOUSE = village("house");
    public static final ResourceKey<LootTable> VILLAGE_SMITHY = village("smithy");
    public static final ResourceKey<LootTable> VILLAGE_BAKERY = village("bakery");
    public static final ResourceKey<LootTable> VILLAGE_TAVERN = village("tavern");
    public static final ResourceKey<LootTable> VILLAGE_SCRIPTORIUM = village("scriptorium");
    public static final ResourceKey<LootTable> VILLAGE_MAP_HOUSE = village("map_house");
    public static final ResourceKey<LootTable> VILLAGE_HERB_HOUSE = village("herb_house");
    public static final ResourceKey<LootTable> VILLAGE_BUTCHERY = village("butchery");
    public static final ResourceKey<LootTable> VILLAGE_TANNERY = village("tannery");
    public static final ResourceKey<LootTable> VILLAGE_MASONRY = village("masonry");
    public static final ResourceKey<LootTable> VILLAGE_BOWYER = village("bowyer");
    public static final ResourceKey<LootTable> VILLAGE_CHAPEL = village("chapel");
    public static final ResourceKey<LootTable> VILLAGE_FARM = village("farm");
    public static final ResourceKey<LootTable> VILLAGE_SHEPHERD = village("shepherd");
    public static final ResourceKey<LootTable> VILLAGE_FISHER = village("fisher");
    public static final ResourceKey<LootTable> VILLAGE_WATCHTOWER = village("watchtower");

    /** Truhen in den eigenen Bauwerken der Oberwelt (an Stelle der Vanilla-Bauwerke). */
    public static final ResourceKey<LootTable> SITE_FALLEN_STAR_CAMP = site("fallen_star_camp");
    public static final ResourceKey<LootTable> SITE_FALLEN_STAR_CORE = site("fallen_star_core");
    public static final ResourceKey<LootTable> SITE_AQUEDUCT_ALCOVE = site("aqueduct_alcove");
    public static final ResourceKey<LootTable> SITE_AQUEDUCT_CISTERN = site("aqueduct_cistern");
    public static final ResourceKey<LootTable> SITE_TIDE_SHRINE = site("tide_shrine");
    /** Die Gaben des Meervolks im Versunkenen Tempel (seit 0.89). */
    public static final ResourceKey<LootTable> SITE_SUNKEN_TEMPLE = site("sunken_temple");
    public static final ResourceKey<LootTable> SITE_FLAME_SANCTUARY = site("flame_sanctuary");
    public static final ResourceKey<LootTable> SITE_PHASE_SANCTUARY = site("phase_sanctuary");
    public static final ResourceKey<LootTable> SITE_SEA_DRAGON_MAP = site("sea_dragon_map");
    public static final ResourceKey<LootTable> SITE_SEA_DRAGON_CARGO = site("sea_dragon_cargo");
    public static final ResourceKey<LootTable> SITE_SEA_DRAGON_HOARD = site("sea_dragon_hoard");
    public static final ResourceKey<LootTable> SITE_CARAVANSERAI_TREASURE = site("caravanserai_treasure");
    public static final ResourceKey<LootTable> SITE_CARAVANSERAI_TRAVELER = site("caravanserai_traveler");
    public static final ResourceKey<LootTable> SITE_SERPENT_TEMPLE = site("serpent_temple");
    public static final ResourceKey<LootTable> SITE_WITCH_TREE = site("witch_tree");
    public static final ResourceKey<LootTable> SITE_FROST_GROTTO = site("frost_grotto");
    public static final ResourceKey<LootTable> SITE_FROST_GROTTO_CELLAR = site("frost_grotto_cellar");
    public static final ResourceKey<LootTable> SITE_BANDIT_CAMP = site("bandit_camp");
    /** Das Versteck einer gesuchten Bande (seit 2.3.2): karg – Vorräte, Pfeile, ein paar Münzen. */
    public static final ResourceKey<LootTable> BOUNTY_HIDEOUT = site("bounty_hideout");
    /**
     * Der Schatz einer Rätselkarte (seit 2.6.0): vergraben unter einem Kreuz aus grober Erde. Absichtlich nicht unter {@code chests/}:
     * Der Lohn einer langen Suche soll nicht vom Zufall der kargen Truhe abhängen – die Tabelle selbst ist knapp bemessen.
     */
    public static final ResourceKey<LootTable> RIDDLE_TREASURE = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("riddle/treasure"));
    /** Der Schatz im Nest der Elstern (seit 2.0), und was ihr Hehler an diesem Tag hat. */
    public static final ResourceKey<LootTable> MAGPIE_HOARD = site("magpie_hoard");
    public static final ResourceKey<LootTable> MAGPIE_WARES = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("magpie/wares"));
    public static final ResourceKey<LootTable> SITE_CHARCOAL_CAMP = site("charcoal_camp");
    public static final ResourceKey<LootTable> SITE_CHARCOAL_CAMP_SECRET = site("charcoal_camp_secret");
    public static final ResourceKey<LootTable> SITE_EMBER_GATE = site("ember_gate");
    public static final ResourceKey<LootTable> SITE_STARWATCH = site("starwatch");
    public static final ResourceKey<LootTable> SITE_ERROR_ZONE = site("error_zone");
    public static final ResourceKey<LootTable> SITE_CLAM_BIG = site("clam_big");
    public static final ResourceKey<LootTable> SITE_CLAM_SMALL = site("clam_small");
    public static final ResourceKey<LootTable> SITE_BURIED_ABBEY = site("buried_abbey");
    public static final ResourceKey<LootTable> SITE_CATHEDRAL = site("cathedral");
    public static final ResourceKey<LootTable> SITE_CATHEDRAL_RELIQUARY = site("cathedral_reliquary");
    public static final ResourceKey<LootTable> SITE_TRIAL_ARENA = site("trial_arena");
    public static final ResourceKey<LootTable> SITE_ROBBER_CASTLE = site("robber_castle");
    public static final ResourceKey<LootTable> SITE_ROBBER_CASTLE_HOARD = site("robber_castle_hoard");
    public static final ResourceKey<LootTable> SITE_ASH_FORGE = site("ash_forge");
    public static final ResourceKey<LootTable> SITE_ASH_FORGE_HOARD = site("ash_forge_hoard");
    /** Die Hallen der Tiefe (seit 1.15): Beinhäuser und Hort der Gruft, die Habe der Opfer in der Brutgrotte, Fässer und Stollen der
     * Zwergenhalle und ihre Schatzkammer, der Hort des Trollvaters. */
    public static final ResourceKey<LootTable> SITE_CRYPT = site("crypt");
    public static final ResourceKey<LootTable> SITE_CRYPT_HOARD = site("crypt_hoard");
    public static final ResourceKey<LootTable> SITE_BROOD_GROTTO = site("brood_grotto");
    public static final ResourceKey<LootTable> SITE_DWARF_HALL = site("dwarf_hall");
    public static final ResourceKey<LootTable> SITE_DWARF_HOARD = site("dwarf_hoard");
    public static final ResourceKey<LootTable> SITE_TROLL_DEN = site("troll_den");
    /** Der Drachenfels (seit 2.0): die Truhe hinten in der Nische und die beiden im Gold. */
    public static final ResourceKey<LootTable> SITE_DRAGON_CRAG = site("dragon_crag");
    public static final ResourceKey<LootTable> SITE_DRAGON_CRAG_HOARD = site("dragon_crag_hoard");
    /** Das Labyrinth (seit 3.1.1): der Hort des Minotaurus und die Habe der Verirrten in den Sackgassen. */
    public static final ResourceKey<LootTable> SITE_LABYRINTH = site("labyrinth");
    public static final ResourceKey<LootTable> SITE_LABYRINTH_LOST = site("labyrinth_lost");
    /** Die Spiegelwelt (seit 3.2.2): der Schatz hinter dem Spiegeltor und die Truhen der Kammern. */
    public static final ResourceKey<LootTable> MIRROR_TREASURE = site("mirror_treasure");
    public static final ResourceKey<LootTable> MIRROR_CACHE = site("mirror_cache");
    /** Geheimgänge (seit 3.2.3): das Versteck hinter einem Geheimgang (im Alchemistenturm, in der Raubritterburg). */
    public static final ResourceKey<LootTable> SECRET_CACHE = site("secret_cache");
    /**
     * Die Dungeons (seit 3.2.5): Truhen in den Kammern, die Schatzkammern in den Sackgassen, die verborgenen Kammern und der Schatz
     * hinter dem Endgegner. Alles darin trägt das Zeichen der Dungeonbeute (stirbt man im Dungeon, ist es fort).
     */
    public static final ResourceKey<LootTable> DUNGEON_ROOM = site("dungeon_room");
    public static final ResourceKey<LootTable> DUNGEON_TREASURE = site("dungeon_treasure");
    public static final ResourceKey<LootTable> DUNGEON_SECRET = site("dungeon_secret");
    public static final ResourceKey<LootTable> DUNGEON_VAULT = site("dungeon_vault");
    /** Die verschlossene Schatztruhe (seit 3.2.5): nur ein Gewölbeschlüssel öffnet sie, darin die beste Beute des Dungeons. */
    public static final ResourceKey<LootTable> DUNGEON_LOCKED = site("dungeon_locked");
    /** Der Fallentempel (seit 3.3.0): die Truhen der Schatzkammer. */
    public static final ResourceKey<LootTable> SITE_TRAP_TEMPLE = site("trap_temple");
    /** Die Dünenruine (seit 3.3.8): ihre Truhe und die Krüge (darin selten etwas). */
    public static final ResourceKey<LootTable> SITE_DUNE_RUIN = site("dune_ruin");
    public static final ResourceKey<LootTable> SITE_DUNE_RUIN_POT = site("dune_ruin_pot");
    /** Die Ausgrabung (seit 3.3.9): das Fass mit den Vorräten der Grabung. */
    public static final ResourceKey<LootTable> DIG_SITE_CAMP = site("dig_site_camp");
    /** Was man in einer Ausgrabung mit dem Pinsel freilegt (gewöhnlich und selten) und in einer Dünenruine. */
    public static final ResourceKey<LootTable> DIG_SITE = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("archaeology/dig_site"));
    public static final ResourceKey<LootTable> DIG_SITE_RARE = ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("archaeology/dig_site_rare"));
    public static final ResourceKey<LootTable> DUNE_RUIN_ARCHAEOLOGY = ResourceKey.create(Registries.LOOT_TABLE,
            KingdomsAtWar.id("archaeology/dune_ruin"));
    /** Die verschollene Expedition (seit 3.3.10): die Vorräte in ihren Lagern und Aldrics Truhe im letzten. */
    public static final ResourceKey<LootTable> SITE_EXPEDITION = site("expedition");
    public static final ResourceKey<LootTable> SITE_EXPEDITION_LAST = site("expedition_last");
    /** Das Geisterdorf (seit 3.3.11): was in den verlassenen Häusern blieb, und der Opferstock der Kapelle. */
    public static final ResourceKey<LootTable> SITE_GHOST_VILLAGE = site("ghost_village");
    public static final ResourceKey<LootTable> SITE_GHOST_CHAPEL = site("ghost_chapel");
    /** Der Basiliskenbrunnen (seit 3.4.0): der Hort im Nest – was seine Opfer bei sich trugen. */
    public static final ResourceKey<LootTable> SITE_BASILISK_HOARD = site("basilisk_hoard");
    /** Der Totenacker (seit 3.5.0): die Grabbeigaben in der Gruft. */
    public static final ResourceKey<LootTable> SITE_GRAVEYARD_CRYPT = site("graveyard_crypt");
    /** Die Truhe in der Höhle des Zyklopen (3.5.1): was von den Seefahrern übrig blieb. */
    public static final ResourceKey<LootTable> SITE_CYCLOPS_CAVE = site("cyclops_cave");
    /** Die Truhe im Wahrsagerzelt (3.6.1): Kerzen, Amethyst, Glas und Tinte, ein paar Münzen, selten eine Karte oder eine Kugel. */
    public static final ResourceKey<LootTable> SITE_FORTUNE_TENT = site("fortune_tent");
    /** Der Tiefe Kerker (seit 3.1.2): die Truhe jeder Ebene (mit der Tiefe besser) und die Schatzkammer zuunterst. */
    public static final ResourceKey<LootTable> SITE_DEEP_DUNGEON_1 = site("deep_dungeon_1");
    public static final ResourceKey<LootTable> SITE_DEEP_DUNGEON_2 = site("deep_dungeon_2");
    public static final ResourceKey<LootTable> SITE_DEEP_DUNGEON_3 = site("deep_dungeon_3");
    public static final ResourceKey<LootTable> SITE_DEEP_DUNGEON_VAULT = site("deep_dungeon_vault");
    /** Die Piraten (3.1.3): Laderaum und Kajüte des Schiffs, Schenke und Kapitänshaus der Bucht, der Schatz der Schatzinsel. */
    public static final ResourceKey<LootTable> SITE_PIRATE_SHIP = site("pirate_ship");
    public static final ResourceKey<LootTable> SITE_PIRATE_SHIP_CAPTAIN = site("pirate_ship_captain");
    public static final ResourceKey<LootTable> SITE_PIRATE_BAY = site("pirate_bay");
    public static final ResourceKey<LootTable> SITE_PIRATE_BAY_CAPTAIN = site("pirate_bay_captain");
    public static final ResourceKey<LootTable> SITE_TREASURE_ISLE = site("treasure_isle");

    /** Truhen in den Stammburgen der Reiche: Schatzkammer des Herrschers, Waffenkammer und Vorräte. */
    public static final ResourceKey<LootTable> REALM_TREASURY = realm("treasury");
    public static final ResourceKey<LootTable> REALM_ARMORY = realm("armory");
    public static final ResourceKey<LootTable> REALM_STORES = realm("stores");
    /** Seit 3.0: die Burgen der kleineren Reiche (es gibt viele davon, darum karger als die Stammburgen). */
    public static final ResourceKey<LootTable> REALM_LESSER_TREASURY = realm("lesser_treasury");
    public static final ResourceKey<LootTable> REALM_LESSER_ARMORY = realm("lesser_armory");
    /** Die Vorräte eines Reichs mit kargen Vorräten. */
    public static final ResourceKey<LootTable> REALM_MEAGRE_STORES = realm("meagre_stores");
    /** Seit 3.0.1: die Wachstube in einem Wachturm an der Grenze. */
    public static final ResourceKey<LootTable> REALM_WATCHTOWER = realm("watchtower");

    private static ResourceKey<LootTable> realm(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/realm/" + name));
    }

    private static ResourceKey<LootTable> site(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/site/" + name));
    }

    /** Eine Truhe eines der Bauwerke von 2.0 (sechs je Dimension): {@code chests/site/<name>}. */
    public static ResourceKey<LootTable> wonder(String name) {
        return site(name);
    }

    private static ResourceKey<LootTable> village(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("chests/village/" + name));
    }

    static {
        Map<DragonType, ResourceKey<LootTable>> nests = new EnumMap<>(DragonType.class);
        for (DragonType type : DragonType.values()) {
            nests.put(type, ResourceKey.create(Registries.LOOT_TABLE, KingdomsAtWar.id("archaeology/" + type.id() + "_dragon_nest")));
        }
        DRAGON_NEST_ARCHAEOLOGY = Collections.unmodifiableMap(nests);
    }

    private ModLootTables() {}
}
