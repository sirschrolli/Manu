package io.github.sirschrolli.kingdomsatwar.client.model;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.client.model.geom.ModelLayerLocation;

/** Modell-Ebenen der Mob-Modelle. */
public final class ModModelLayers {
    public static final ModelLayerLocation DRAGON = new ModelLayerLocation(KingdomsAtWar.id("dragon"), "main");
    /** Drachenpanzer (gleiche Knochen wie der Drache). */
    public static final ModelLayerLocation DRAGON_ARMOR = new ModelLayerLocation(KingdomsAtWar.id("dragon"), "armor");
    /** Soldaten und Banditen. */
    public static final ModelLayerLocation SOLDIER = new ModelLayerLocation(KingdomsAtWar.id("soldier"), "main");
    /** Rangabzeichen der Soldaten (Schärpe, Ärmelstreifen, Schulterstücke) knapp über der Rüstung. */
    public static final ModelLayerLocation SOLDIER_RANK = new ModelLayerLocation(KingdomsAtWar.id("soldier"), "rank");
    /** Bürger der eigenen Siedlung. */
    public static final ModelLayerLocation CITIZEN = new ModelLayerLocation(KingdomsAtWar.id("citizen"), "main");

    /** Eigene Hof- und Weidetiere. */
    public static final ModelLayerLocation CATTLE = new ModelLayerLocation(KingdomsAtWar.id("cattle"), "main");
    public static final ModelLayerLocation FARM_PIG = new ModelLayerLocation(KingdomsAtWar.id("pig"), "main");
    public static final ModelLayerLocation FARM_SHEEP = new ModelLayerLocation(KingdomsAtWar.id("sheep"), "main");
    public static final ModelLayerLocation FARM_CHICKEN = new ModelLayerLocation(KingdomsAtWar.id("chicken"), "main");
    public static final ModelLayerLocation FARM_GOAT = new ModelLayerLocation(KingdomsAtWar.id("goat"), "main");
    public static final ModelLayerLocation HARE = new ModelLayerLocation(KingdomsAtWar.id("hare"), "main");
    public static final ModelLayerLocation FARM_HORSE = new ModelLayerLocation(KingdomsAtWar.id("horse"), "main");
    public static final ModelLayerLocation FARM_DONKEY = new ModelLayerLocation(KingdomsAtWar.id("donkey"), "main");
    public static final ModelLayerLocation FARM_MULE = new ModelLayerLocation(KingdomsAtWar.id("mule"), "main");

    public static final ModelLayerLocation WILD_BOAR = new ModelLayerLocation(KingdomsAtWar.id("wild_boar"), "main");
    public static final ModelLayerLocation DEER = new ModelLayerLocation(KingdomsAtWar.id("deer"), "main");
    public static final ModelLayerLocation GOOSE = new ModelLayerLocation(KingdomsAtWar.id("goose"), "main");
    public static final ModelLayerLocation WILL_O_WISP = new ModelLayerLocation(KingdomsAtWar.id("will_o_wisp"), "main");
    // Feenreich
    public static final ModelLayerLocation FAIRY = new ModelLayerLocation(KingdomsAtWar.id("fairy"), "main");
    public static final ModelLayerLocation MUSHROOMLING = new ModelLayerLocation(KingdomsAtWar.id("mushroomling"), "main");
    public static final ModelLayerLocation THORN_WIGHT = new ModelLayerLocation(KingdomsAtWar.id("thorn_wight"), "main");
    public static final ModelLayerLocation MOTH_QUEEN = new ModelLayerLocation(KingdomsAtWar.id("moth_queen"), "main");
    // Legenden
    public static final ModelLayerLocation GLUTSCHMIED = new ModelLayerLocation(KingdomsAtWar.id("glutschmied"), "main");
    public static final ModelLayerLocation IGNARA = new ModelLayerLocation(KingdomsAtWar.id("ignara"), "main");
    public static final ModelLayerLocation ASTERIA = new ModelLayerLocation(KingdomsAtWar.id("asteria"), "main");
    public static final ModelLayerLocation MISS_MYSTIK = new ModelLayerLocation(KingdomsAtWar.id("miss_mystik"), "main");
    public static final ModelLayerLocation ANNI_TROLL = new ModelLayerLocation(KingdomsAtWar.id("anni_troll"), "main");
    public static final ModelLayerLocation LIGHT_DOVE = new ModelLayerLocation(KingdomsAtWar.id("light_dove"), "main");
    public static final ModelLayerLocation MAGIC_SWORD = new ModelLayerLocation(KingdomsAtWar.id("magic_sword"), "main");
    public static final ModelLayerLocation CAVE_TROLL = new ModelLayerLocation(KingdomsAtWar.id("cave_troll"), "main");
    public static final ModelLayerLocation MINOTAUR = new ModelLayerLocation(KingdomsAtWar.id("minotaur"), "main");
    public static final ModelLayerLocation LINDWORM = new ModelLayerLocation(KingdomsAtWar.id("lindworm"), "main");
    public static final ModelLayerLocation WEREWOLF = new ModelLayerLocation(KingdomsAtWar.id("werewolf"), "main");
    public static final ModelLayerLocation VAMPIRE = new ModelLayerLocation(KingdomsAtWar.id("vampire"), "main");
    public static final ModelLayerLocation MIRE_SHAMBLER = new ModelLayerLocation(KingdomsAtWar.id("mire_shambler"), "main");
    /** Schlammbatzen des Moorschlurfers (1.12.1). */
    public static final ModelLayerLocation MUD_BALL = new ModelLayerLocation(KingdomsAtWar.id("mud_ball"), "main");
    public static final ModelLayerLocation EMBER_WYRM = new ModelLayerLocation(KingdomsAtWar.id("ember_wyrm"), "main");
    public static final ModelLayerLocation ASH_WRAITH = new ModelLayerLocation(KingdomsAtWar.id("ash_wraith"), "main");
    public static final ModelLayerLocation SOUL_HERON = new ModelLayerLocation(KingdomsAtWar.id("soul_heron"), "main");
    public static final ModelLayerLocation NIGHT_RAM = new ModelLayerLocation(KingdomsAtWar.id("night_ram"), "main");
    public static final ModelLayerLocation RIFT_HOUND = new ModelLayerLocation(KingdomsAtWar.id("rift_hound"), "main");
    public static final ModelLayerLocation CHORUS_MAW = new ModelLayerLocation(KingdomsAtWar.id("chorus_maw"), "main");
    // Tiere der eigenen Biome (0.85)
    public static final ModelLayerLocation SNOW_LEOPARD = new ModelLayerLocation(KingdomsAtWar.id("snow_leopard"), "main");
    public static final ModelLayerLocation PRIMEVAL_ELK = new ModelLayerLocation(KingdomsAtWar.id("primeval_elk"), "main");
    public static final ModelLayerLocation STORM_GULL = new ModelLayerLocation(KingdomsAtWar.id("storm_gull"), "main");
    public static final ModelLayerLocation GRIFFIN = new ModelLayerLocation(KingdomsAtWar.id("griffin"), "main");
    /** Der Sattel des Greifen (2.5.3): dieselben Knochen, nur Satteldecke, Sitz, Gurt und Taschen am Leib. */
    public static final ModelLayerLocation GRIFFIN_SADDLE = new ModelLayerLocation(KingdomsAtWar.id("griffin"), "saddle");
    public static final ModelLayerLocation EMBER_SALAMANDER = new ModelLayerLocation(KingdomsAtWar.id("ember_salamander"), "main");
    public static final ModelLayerLocation MIRE_SNAPPER = new ModelLayerLocation(KingdomsAtWar.id("mire_snapper"), "main");
    public static final ModelLayerLocation FLAMINGO = new ModelLayerLocation(KingdomsAtWar.id("flamingo"), "main");
    public static final ModelLayerLocation BUTTERFLY = new ModelLayerLocation(KingdomsAtWar.id("butterfly"), "main");
    /** Die neuen Begleiter (2.5.4). */
    public static final ModelLayerLocation RAVEN = new ModelLayerLocation(KingdomsAtWar.id("raven"), "main");
    public static final ModelLayerLocation OWL = new ModelLayerLocation(KingdomsAtWar.id("owl"), "main");

    /** Zauberwirkungen und Zaubergeschosse. */
    public static final ModelLayerLocation PHOENIX = new ModelLayerLocation(KingdomsAtWar.id("phoenix"), "main");
    public static final ModelLayerLocation ICE_LANCE = new ModelLayerLocation(KingdomsAtWar.id("ice_lance"), "main");
    public static final ModelLayerLocation ICICLE = new ModelLayerLocation(KingdomsAtWar.id("icicle"), "main");
    public static final ModelLayerLocation ICE_PRISON = new ModelLayerLocation(KingdomsAtWar.id("ice_prison"), "main");
    /** Das Netzgefängnis der Spinnen des Nests (3.3.4). */
    public static final ModelLayerLocation WEB_COCOON = new ModelLayerLocation(KingdomsAtWar.id("web_cocoon"), "main");
    public static final ModelLayerLocation STONE_SPIKE = new ModelLayerLocation(KingdomsAtWar.id("stone_spike"), "main");
    public static final ModelLayerLocation MOON_CRYSTAL = new ModelLayerLocation(KingdomsAtWar.id("moon_crystal"), "main");
    public static final ModelLayerLocation STONE_KEEPER = new ModelLayerLocation(KingdomsAtWar.id("stone_keeper"), "main");
    public static final ModelLayerLocation SEA_WITCH = new ModelLayerLocation(KingdomsAtWar.id("sea_witch"), "main");
    public static final ModelLayerLocation SOUL_SHEPHERD = new ModelLayerLocation(KingdomsAtWar.id("soul_shepherd"), "main");

    public static final ModelLayerLocation HOUR_WARDEN = new ModelLayerLocation(KingdomsAtWar.id("hour_warden"), "main");
    public static final ModelLayerLocation CLOCK_GEAR = new ModelLayerLocation(KingdomsAtWar.id("clock_gear"), "main");
    public static final ModelLayerLocation CLOCK_PENDULUM = new ModelLayerLocation(KingdomsAtWar.id("clock_pendulum"), "main");
    public static final ModelLayerLocation KEEPER_BOULDER = new ModelLayerLocation(KingdomsAtWar.id("keeper_boulder"), "main");
    public static final ModelLayerLocation STONE_FIST = new ModelLayerLocation(KingdomsAtWar.id("stone_fist"), "main");
    public static final ModelLayerLocation THORN_VINE = new ModelLayerLocation(KingdomsAtWar.id("thorn_vine"), "main");
    public static final ModelLayerLocation POISON_FLOWER = new ModelLayerLocation(KingdomsAtWar.id("poison_flower"), "main");

    /** Belagerungswaffen und ihre Geschosse. */
    public static final ModelLayerLocation CATAPULT = new ModelLayerLocation(KingdomsAtWar.id("catapult"), "main");
    public static final ModelLayerLocation TREBUCHET = new ModelLayerLocation(KingdomsAtWar.id("trebuchet"), "main");
    public static final ModelLayerLocation BALLISTA = new ModelLayerLocation(KingdomsAtWar.id("ballista"), "main");
    public static final ModelLayerLocation BATTERING_RAM = new ModelLayerLocation(KingdomsAtWar.id("battering_ram"), "main");
    public static final ModelLayerLocation SIEGE_TOWER = new ModelLayerLocation(KingdomsAtWar.id("siege_tower"), "main");
    public static final ModelLayerLocation WAGON = new ModelLayerLocation(KingdomsAtWar.id("wagon"), "main");
    public static final ModelLayerLocation SIEGE_STONE = new ModelLayerLocation(KingdomsAtWar.id("siege_stone"), "main");
    public static final ModelLayerLocation BALLISTA_BOLT = new ModelLayerLocation(KingdomsAtWar.id("ballista_bolt"), "main");

    /** Drachen-Bosse. */
    public static final ModelLayerLocation NYXAR = new ModelLayerLocation(KingdomsAtWar.id("shadow_dragon_boss"), "main");
    public static final ModelLayerLocation PYRRHON = new ModelLayerLocation(KingdomsAtWar.id("fire_dragon_boss"), "main");
    public static final ModelLayerLocation GLACIARA = new ModelLayerLocation(KingdomsAtWar.id("ice_dragon_boss"), "main");
    public static final ModelLayerLocation VERDANTIS = new ModelLayerLocation(KingdomsAtWar.id("nature_dragon_boss"), "main");
    public static final ModelLayerLocation TERRAGON = new ModelLayerLocation(KingdomsAtWar.id("earth_dragon_boss"), "main");
    public static final ModelLayerLocation VOLTARION = new ModelLayerLocation(KingdomsAtWar.id("lightning_dragon_boss"), "main");
    public static final ModelLayerLocation THALASSA = new ModelLayerLocation(KingdomsAtWar.id("water_dragon_boss"), "main");
    /** Rankling (Diener von Verdantis). */
    public static final ModelLayerLocation VINELING = new ModelLayerLocation(KingdomsAtWar.id("vineling"), "main");
    // Kreaturen der Schattenwelt
    public static final ModelLayerLocation SHADE_STALKER = new ModelLayerLocation(KingdomsAtWar.id("shade_stalker"), "main");
    public static final ModelLayerLocation CRYSTAL_CRAWLER = new ModelLayerLocation(KingdomsAtWar.id("crystal_crawler"), "main");
    public static final ModelLayerLocation NIGHT_WING = new ModelLayerLocation(KingdomsAtWar.id("night_wing"), "main");
    public static final ModelLayerLocation GLIMMER_MOTH = new ModelLayerLocation(KingdomsAtWar.id("glimmer_moth"), "main");
    public static final ModelLayerLocation UMBRER = new ModelLayerLocation(KingdomsAtWar.id("umbrer"), "main");
    /** Das Meervolk (seit 0.93): Meerjungfrauen und Tritonwachen. */
    public static final ModelLayerLocation MERMAID = new ModelLayerLocation(KingdomsAtWar.id("mermaid"), "main");
    // Wesen der Leere
    public static final ModelLayerLocation VOID_MAW = new ModelLayerLocation(KingdomsAtWar.id("void_maw"), "main");
    public static final ModelLayerLocation SHARD_WARDEN = new ModelLayerLocation(KingdomsAtWar.id("shard_warden"), "main");
    public static final ModelLayerLocation DISTORTLING = new ModelLayerLocation(KingdomsAtWar.id("distortling"), "main");
    public static final ModelLayerLocation STAR_RAY = new ModelLayerLocation(KingdomsAtWar.id("star_ray"), "main");
    public static final ModelLayerLocation WARDEN_SHARD = new ModelLayerLocation(KingdomsAtWar.id("warden_shard"), "main");
    public static final ModelLayerLocation SHATTERED_KING = new ModelLayerLocation(KingdomsAtWar.id("shattered_king"), "main");
    public static final ModelLayerLocation WORLD_EATER = new ModelLayerLocation(KingdomsAtWar.id("world_eater"), "main");
    public static final ModelLayerLocation WORLD_EATER_SEGMENT = new ModelLayerLocation(KingdomsAtWar.id("world_eater"), "segment");
    public static final ModelLayerLocation WORLD_EATER_TAIL = new ModelLayerLocation(KingdomsAtWar.id("world_eater"), "tail");
    public static final ModelLayerLocation WORLD_CHUNK = new ModelLayerLocation(KingdomsAtWar.id("world_chunk"), "main");
    public static final ModelLayerLocation MANTA_RAY = new ModelLayerLocation(KingdomsAtWar.id("manta_ray"), "main");
    public static final ModelLayerLocation GLOW_JELLYFISH = new ModelLayerLocation(KingdomsAtWar.id("glow_jellyfish"), "main");
    public static final ModelLayerLocation SHARK = new ModelLayerLocation(KingdomsAtWar.id("shark"), "main");
    public static final ModelLayerLocation ANGLERFISH = new ModelLayerLocation(KingdomsAtWar.id("anglerfish"), "main");
    public static final ModelLayerLocation GIANT_CRAB = new ModelLayerLocation(KingdomsAtWar.id("giant_crab"), "main");
    public static final ModelLayerLocation REEF_COLOSSUS = new ModelLayerLocation(KingdomsAtWar.id("reef_colossus"), "main");
    public static final ModelLayerLocation KRAKEN = new ModelLayerLocation(KingdomsAtWar.id("kraken"), "main");
    public static final ModelLayerLocation KRAKEN_TENTACLE = new ModelLayerLocation(KingdomsAtWar.id("kraken_tentacle"), "main");
    public static final ModelLayerLocation SHATTERED_CROWN = new ModelLayerLocation(KingdomsAtWar.id("shattered_crown"), "main");
    /** Erzmagier (alle Elemente, Zubehör je Element). */
    public static final ModelLayerLocation MAGE = new ModelLayerLocation(KingdomsAtWar.id("mage"), "main");
    /** Der Basilisk (seit 3.4.0). */
    public static final ModelLayerLocation BASILISK = new ModelLayerLocation(KingdomsAtWar.id("basilisk"), "main");
    public static final ModelLayerLocation MIMIC = new ModelLayerLocation(KingdomsAtWar.id("mimic"), "main");
    /** Der Kobold (seit 3.4.2). */
    public static final ModelLayerLocation KOBOLD = new ModelLayerLocation(KingdomsAtWar.id("kobold"), "main");
    /** Der Yeti (seit 3.4.3). */
    public static final ModelLayerLocation YETI = new ModelLayerLocation(KingdomsAtWar.id("yeti"), "main");
    /** Das Mammut (seit 3.4.4). */
    public static final ModelLayerLocation MAMMOTH = new ModelLayerLocation(KingdomsAtWar.id("mammoth"), "main");
    /** Die Riesenschildkröte (seit 3.4.5). */
    public static final ModelLayerLocation GIANT_TURTLE = new ModelLayerLocation(KingdomsAtWar.id("giant_turtle"), "main");
    /** Der Zentaur (seit 3.4.6). */
    public static final ModelLayerLocation CENTAUR = new ModelLayerLocation(KingdomsAtWar.id("centaur"), "main");
    /** Das Trüffelschwein (seit 3.4.7). */
    public static final ModelLayerLocation TRUFFLE_PIG = new ModelLayerLocation(KingdomsAtWar.id("truffle_pig"), "main");
    public static final ModelLayerLocation BLOODHOUND = new ModelLayerLocation(KingdomsAtWar.id("bloodhound"), "main");
    /** Seit 2.0: der Kriegshund der Reiche. */
    public static final ModelLayerLocation WAR_HOUND = new ModelLayerLocation(KingdomsAtWar.id("war_hound"), "main");
    public static final ModelLayerLocation WAR_CHARIOT = new ModelLayerLocation(KingdomsAtWar.id("war_chariot"), "main");
    /** Die Brieftaube (seit 3.4.9). */
    public static final ModelLayerLocation CARRIER_PIGEON = new ModelLayerLocation(KingdomsAtWar.id("carrier_pigeon"), "main");
    /** Der Nekromant (seit 3.5.0). */
    public static final ModelLayerLocation NECROMANCER = new ModelLayerLocation(KingdomsAtWar.id("necromancer"), "main");
    /** Der Zyklop (seit 3.5.1). */
    public static final ModelLayerLocation CYCLOPS = new ModelLayerLocation(KingdomsAtWar.id("cyclops"), "main");
    /** Die Wilde Jagd (seit 3.5.2): Ross mit Reiter, und die Geisterhunde. */
    public static final ModelLayerLocation WILD_HUNT = new ModelLayerLocation(KingdomsAtWar.id("wild_hunt"), "main");
    public static final ModelLayerLocation GHOST_HOUND = new ModelLayerLocation(KingdomsAtWar.id("ghost_hound"), "main");

    /** Die Truppen der Reiche (seit 2.0): ihre Ausrüstung und die Leute darin. */
    public static final ModelLayerLocation TROOP_GEAR = new ModelLayerLocation(KingdomsAtWar.id("troop"), "gear");
    public static final ModelLayerLocation TROOP_FOLK = new ModelLayerLocation(KingdomsAtWar.id("troop"), "folk");
    public static final ModelLayerLocation TROOP_OWN = new ModelLayerLocation(KingdomsAtWar.id("troop"), "own");
    public static final ModelLayerLocation TROOP_ROGUE = new ModelLayerLocation(KingdomsAtWar.id("troop"), "rogue");
    public static final ModelLayerLocation TROOP_ARENA = new ModelLayerLocation(KingdomsAtWar.id("troop"), "arena");
    public static final ModelLayerLocation TROOP_CIVIL = new ModelLayerLocation(KingdomsAtWar.id("troop"), "civil");

    /** Ein Herrscher der Reiche (seit 2.0): harald, morwen, kasimir, ansgar. */
    public static ModelLayerLocation ruler(String look) {
        return new ModelLayerLocation(KingdomsAtWar.id("ruler/" + look), "main");
    }

    private ModModelLayers() {}
}
