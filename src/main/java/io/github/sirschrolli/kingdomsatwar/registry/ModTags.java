package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;

/**
 * Eigene Tags. Die {@code c:}-Tags sind die gemeinsamen Tags aller NeoForge-Mods –
 * so können andere Mods im Modpack unsere Erze und Rohstoffe erkennen.
 */
public final class ModTags {
    public static final class Blocks {
        public static final TagKey<Block> DRAGON_EGGS = mod("dragon_eggs");
        /** Spinnweben, die eine Klinge zerschneidet (seit 1.0 Beta 5): die von Minecraft und die Sternenspinnweben. */
        public static final TagKey<Block> WEBS = mod("webs");
        /** Natürlicher Boden der eigenen Biome (Vulkangestein, Asche, Reifstein, Torf …): darauf dürfen Bäume und Felsen stehen. */
        public static final TagKey<Block> NATURAL_GROUND = mod("natural_ground");
        /** Stämme und Holz der Schattenbäume (für die Bretter). */
        public static final TagKey<Block> SHADOW_LOGS = mod("shadow_logs");
        /** Glimmerholz-Stämme (Feenreich). */
        public static final TagKey<Block> GLIMMERWOOD_LOGS = mod("glimmerwood_logs");
        public static final TagKey<Block> ENDERWOOD_LOGS = mod("enderwood_logs");
        /** Bruchstein aus eigenem Gestein (für Steinwerkzeuge, Öfen und Braustände). */
        public static final TagKey<Block> COBBLED_STONES = mod("cobbled_stones");
        /** Gestein der Schattenwelt, in dem Erze entstehen können. */
        public static final TagKey<Block> SHADOW_STONE_ORE_REPLACEABLES = mod("shadow_stone_ore_replaceables");
        public static final TagKey<Block> DEEP_SHADOW_STONE_ORE_REPLACEABLES = mod("deep_shadow_stone_ore_replaceables");
        public static final TagKey<Block> ORES_MOONSILVER = common("ores/moonsilver");
        public static final TagKey<Block> ORES_NIGHTSTEEL = common("ores/nightsteel");
        public static final TagKey<Block> ORES_SOUL_CRYSTAL = common("ores/soul_crystal");
        public static final TagKey<Block> ORES_ABYSSITE = common("ores/abyssite");
        /** Mondsteinerz (Feenreich, seit 0.96). */
        public static final TagKey<Block> ORES_MOONSTONE = common("ores/moonstone");
        public static final TagKey<Block> ORES_AQUAMARINE = common("ores/aquamarine");
        // seit 2.0
        public static final TagKey<Block> ORES_MITHRIL = common("ores/mithril");
        public static final TagKey<Block> ORES_SALT = common("ores/salt");
        public static final TagKey<Block> ORES_ROSE_QUARTZ = common("ores/rose_quartz");
        public static final TagKey<Block> ORES_SEA_SILVER = common("ores/sea_silver");
        public static final TagKey<Block> ORES_CHAOS_IRON = common("ores/chaos_iron");
        public static final TagKey<Block> STORAGE_BLOCKS_MITHRIL = common("storage_blocks/mithril");
        public static final TagKey<Block> STORAGE_BLOCKS_SALT = common("storage_blocks/salt");
        public static final TagKey<Block> STORAGE_BLOCKS_ROSE_QUARTZ = common("storage_blocks/rose_quartz");
        public static final TagKey<Block> STORAGE_BLOCKS_SEA_SILVER = common("storage_blocks/sea_silver");
        public static final TagKey<Block> STORAGE_BLOCKS_CHAOS_IRON = common("storage_blocks/chaos_iron");
        public static final TagKey<Block> ORES_DUSK_QUARTZ = common("ores/dusk_quartz");
        public static final TagKey<Block> ORES_SKY_IRON = common("ores/sky_iron");
        /** Chronit-Erz (Abgrund, seit 1.1). */
        public static final TagKey<Block> ORES_CHRONIT = common("ores/chronit");
        public static final TagKey<Block> ORES_FIRE_OPAL = common("ores/fire_opal");
        public static final TagKey<Block> ORES_PHASIT = common("ores/phasit");
        public static final TagKey<Block> ORES_ECHO_CRYSTAL = common("ores/echo_crystal");
        public static final TagKey<Block> STORAGE_BLOCKS_MOONSILVER = common("storage_blocks/moonsilver");
        public static final TagKey<Block> STORAGE_BLOCKS_NIGHTSTEEL = common("storage_blocks/nightsteel");
        public static final TagKey<Block> STORAGE_BLOCKS_SOUL_CRYSTAL = common("storage_blocks/soul_crystal");
        public static final TagKey<Block> STORAGE_BLOCKS_ABYSSITE = common("storage_blocks/abyssite");
        public static final TagKey<Block> STORAGE_BLOCKS_MOONSTONE = common("storage_blocks/moonstone");
        public static final TagKey<Block> STORAGE_BLOCKS_AQUAMARINE = common("storage_blocks/aquamarine");
        public static final TagKey<Block> STORAGE_BLOCKS_DUSK_QUARTZ = common("storage_blocks/dusk_quartz");
        public static final TagKey<Block> STORAGE_BLOCKS_SKY_IRON = common("storage_blocks/sky_iron");
        public static final TagKey<Block> STORAGE_BLOCKS_CHRONIT = common("storage_blocks/chronit");
        public static final TagKey<Block> STORAGE_BLOCKS_FIRE_OPAL = common("storage_blocks/fire_opal");
        public static final TagKey<Block> STORAGE_BLOCKS_PHASIT = common("storage_blocks/phasit");
        public static final TagKey<Block> STORAGE_BLOCKS_ECHO_CRYSTAL = common("storage_blocks/echo_crystal");
        public static final TagKey<Block> ORES_CARBON = common("ores/carbon");
        public static final TagKey<Block> ORES_GEMSTONE = common("ores/gemstone");
        public static final TagKey<Block> ORES_KONTERIT = common("ores/konterit");
        public static final TagKey<Block> ORES_AETHERIT = common("ores/aetherit");
        public static final TagKey<Block> ORES_DRACONIUM = common("ores/draconium");
        public static final TagKey<Block> ORES_WYVERNIT = common("ores/wyvernit");
        public static final TagKey<Block> STORAGE_BLOCKS_CARBON = common("storage_blocks/carbon");
        public static final TagKey<Block> STORAGE_BLOCKS_GEMSTONE = common("storage_blocks/gemstone");
        public static final TagKey<Block> STORAGE_BLOCKS_KONTERIT = common("storage_blocks/konterit");
        public static final TagKey<Block> STORAGE_BLOCKS_AETHERIT = common("storage_blocks/aetherit");
        public static final TagKey<Block> STORAGE_BLOCKS_DRACONIUM = common("storage_blocks/draconium");
        public static final TagKey<Block> STORAGE_BLOCKS_WYVERNIT = common("storage_blocks/wyvernit");
        public static final TagKey<Block> STORAGE_BLOCKS_STEEL = common("storage_blocks/steel");

        /** Was Belagerungswaffen nie zerschlagen (Stadtbanner, Siegelkreis, Tore der Welten, Bannsiegel der Magier …). */
        public static final TagKey<Block> SIEGE_PROOF = mod("siege_proof");
        /** Dragon Architect: was beim Vermessen nicht in den Bauplan kommt (Spawner, Portale, Grundgestein, Stadtbanner …). */
        public static final TagKey<Block> ARCHITECT_UNBUILDABLE = mod("architect/unbuildable");
        /**
         * Dragon Architect: Kostbares, das der Baumeister nicht aus Baustoff-Einheiten macht, sondern genau so aus dem Lager
         * nimmt (Erze, Edelstein- und Metallblöcke, Obsidian, Amboss, Leuchtfeuer …).
         */
        public static final TagKey<Block> ARCHITECT_PRECIOUS = mod("architect/precious");
        /** Dragon Architect: gewachsener Boden (Erde, Gras, Fels, Sand, Kies …) – unter der Bodenlinie bleibt er, wie er ist. */
        public static final TagKey<Block> ARCHITECT_TERRAIN = mod("architect/terrain");
        /** Kobolde (seit 3.4.2): die Fackeln, die sie von Wänden und Böden stehlen (Fackel, Seelenfackel, Kupferfackel). */
        public static final TagKey<Block> KOBOLD_TORCHES = mod("kobold_torches");
        /** Yetis (seit 3.4.3): der Boden, auf dem sie erscheinen – Schnee, Eis, Gletschereis, Raureifstein und Fels. */
        public static final TagKey<Block> YETI_GROUND = mod("yeti_ground");
        /** Der Waldbrand (seit 3.7.4): das Unterholz, durch das er am Boden läuft – Gräser, Farne, Büsche, Blumen, Laubstreu. */
        public static final TagKey<Block> WILDFIRE_BRUSH = mod("wildfire/brush");
        /**
         * Der Waldbrand (seit 3.7.4): woran man Gebautes erkennt (Bretter, Türen, Betten, Glas, Truhen, Zäune, Fackeln …) – wo so etwas
         * in der Nähe ist, greift er nicht hin: Häuser und Siedlungen bleiben verschont.
         */
        public static final TagKey<Block> WILDFIRE_SHELTER = mod("wildfire/shelter");

        private static TagKey<Block> mod(String path) {
            return TagKey.create(Registries.BLOCK, KingdomsAtWar.id(path));
        }

        private static TagKey<Block> common(String path) {
            return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", path));
        }

        private Blocks() {}
    }

    public static final class EntityTypes {
        /** Wesen der Schattenwelt (die Mondsilberklinge trifft sie besonders hart). */
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> SHADOW_CREATURES = TagKey.create(Registries.ENTITY_TYPE,
                KingdomsAtWar.id("shadow_creatures"));
        /** Wovor das Meervolk flieht und was die Tritonwachen vom Dorf fernhalten (seit 0.93): Haie, Ertrunkene, Wächter … */
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> MERFOLK_THREATS = TagKey.create(Registries.ENTITY_TYPE,
                KingdomsAtWar.id("merfolk_threats"));
        /** Monster, die Münzen fallen lassen, wenn ein Spieler sie besiegt. */
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> DROPS_COINS = TagKey.create(Registries.ENTITY_TYPE,
                KingdomsAtWar.id("drops_coins"));
        /** Drachen aller Art: Drachen, Drachen-Bosse, Lindwürmer (Drachentöter trifft sie hart, Drachenschuppe schützt vor ihnen). */
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> DRAGONS = TagKey.create(Registries.ENTITY_TYPE,
                KingdomsAtWar.id("dragons"));
        /** Wesen des Feenreichs (Feen, Irrlichter, Pilzlinge, Dornwichte …). */
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> FAE_CREATURES = TagKey.create(Registries.ENTITY_TYPE,
                KingdomsAtWar.id("fae_creatures"));
        /** Werwesen (der Werwolf): Mondsilber trifft sie besonders hart. */
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> WEREBEASTS = TagKey.create(Registries.ENTITY_TYPE,
                KingdomsAtWar.id("werebeasts"));
        /** Wer sich an Dornenhecken nicht sticht (die Wesen der Dornenwildnis). */
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> THORN_IMMUNE = TagKey.create(Registries.ENTITY_TYPE,
                KingdomsAtWar.id("thorn_immune"));
        /** Wesen ohne Blut (Golems, Schleime, Glutgeister …): Widerhaken lassen sie nicht bluten – Untote ohnehin nicht (seit 3.7.5). */
        public static final TagKey<net.minecraft.world.entity.EntityType<?>> BLOODLESS = TagKey.create(Registries.ENTITY_TYPE,
                KingdomsAtWar.id("bloodless"));

        private EntityTypes() {}
    }

    /** Verzauberungs-Tags: wo die Verzauberungen der Mod als Beute liegen. */
    public static final class Enchantments {
        /** Schatzkammern und Herrscher der Reiche: Lebensraub, Rüstungsbrecher, Pfeilhagel, Windschritt. */
        public static final TagKey<net.minecraft.world.item.enchantment.Enchantment> LOOT_REALM = TagKey.create(Registries.ENCHANTMENT,
                KingdomsAtWar.id("loot/realm"));
        /** Drachen: Drachentöter und Drachenschuppe. */
        public static final TagKey<net.minecraft.world.item.enchantment.Enchantment> LOOT_DRAGON = TagKey.create(Registries.ENCHANTMENT,
                KingdomsAtWar.id("loot/dragon"));
        /** Erzmagier und ihre Türme: Frostklinge, Lebensraub, Windschritt. */
        public static final TagKey<net.minecraft.world.item.enchantment.Enchantment> LOOT_ARCANE = TagKey.create(Registries.ENCHANTMENT,
                KingdomsAtWar.id("loot/arcane"));
        /** Die Dungeons (seit 3.2.5): die Bücher der Tiefe – Fallengespür, Spiegelschlag, Grabesruhe, Wächterbann. */
        public static final TagKey<net.minecraft.world.item.enchantment.Enchantment> LOOT_DUNGEON = TagKey.create(Registries.ENCHANTMENT,
                KingdomsAtWar.id("loot/dungeon"));
        /** Seit 3.2.7: die Bücher der Tiefe, die in den Truhen öfter liegen – alle außer der seltenen Grabesruhe. */
        public static final TagKey<net.minecraft.world.item.enchantment.Enchantment> LOOT_DUNGEON_COMMON = TagKey.create(Registries.ENCHANTMENT,
                KingdomsAtWar.id("loot/dungeon_common"));

        private Enchantments() {}
    }

    /** Bauwerk-Tags der Mod. */
    public static final class Structures {
        /** Wohin die Schatzkarten der Piraten führen (seit 3.1.3): zur Schatzinsel. */
        public static final TagKey<net.minecraft.world.level.levelgen.structure.Structure> ON_PIRATE_MAPS = TagKey.create(Registries.STRUCTURE,
                KingdomsAtWar.id("on_pirate_maps"));

        private Structures() {}
    }

    public static final class Biomes {
        /** Hier ziehen nachts Banditen umher. */
        public static final TagKey<Biome> HAS_BANDITS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_bandits"));
        /** Eigene Hof- und Weidetiere (wo Vanilla die entsprechenden Tiere hatte, mit gleichen Gewichten). */
        public static final TagKey<Biome> HAS_CATTLE = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_cattle"));
        public static final TagKey<Biome> HAS_MUSHROOM_CATTLE = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_mushroom_cattle"));
        public static final TagKey<Biome> HAS_PIGS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_pigs"));
        public static final TagKey<Biome> HAS_SHEEP = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_sheep"));
        public static final TagKey<Biome> HAS_FEW_SHEEP = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_few_sheep"));
        public static final TagKey<Biome> HAS_CHICKENS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_chickens"));
        public static final TagKey<Biome> HAS_HORSES = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_horses"));
        public static final TagKey<Biome> HAS_FEW_HORSES = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_few_horses"));
        public static final TagKey<Biome> HAS_DONKEYS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_donkeys"));
        public static final TagKey<Biome> HAS_GOATS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_goats"));
        public static final TagKey<Biome> HAS_FEW_GOATS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_few_goats"));
        public static final TagKey<Biome> HAS_MANY_HARES = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_many_hares"));
        public static final TagKey<Biome> HAS_HARES = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_hares"));
        public static final TagKey<Biome> HAS_FEW_HARES = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_few_hares"));
        /** Hier werden die Vanilla-Hoftiere aus den Spawn-Listen genommen (die eigenen treten an ihre Stelle). */
        public static final TagKey<Biome> REPLACES_VANILLA_ANIMALS = TagKey.create(Registries.BIOME,
                KingdomsAtWar.id("replaces_vanilla_animals"));
        public static final TagKey<Biome> HAS_WILD_BOARS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_wild_boars"));
        public static final TagKey<Biome> HAS_DEER = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_deer"));
        /** Tiere der eigenen Biome (0.85). */
        public static final TagKey<Biome> HAS_SNOW_LEOPARDS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_snow_leopards"));
        public static final TagKey<Biome> HAS_PRIMEVAL_ELKS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_primeval_elks"));
        public static final TagKey<Biome> HAS_STORM_GULLS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_storm_gulls"));
        public static final TagKey<Biome> HAS_GRIFFINS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_griffins"));
        public static final TagKey<Biome> HAS_EMBER_SALAMANDERS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_ember_salamanders"));
        public static final TagKey<Biome> HAS_MIRE_SNAPPERS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_mire_snappers"));
        public static final TagKey<Biome> HAS_FLAMINGOS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_flamingos"));
        public static final TagKey<Biome> HAS_BUTTERFLIES = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_butterflies"));
        /** Die neuen Begleiter (2.5.4): Raben in dunklen Wäldern, Taigas und windigen Höhen, Eulen in den Wäldern und im Schnee. */
        public static final TagKey<Biome> HAS_RAVENS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_ravens"));
        public static final TagKey<Biome> HAS_OWLS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_owls"));
        public static final TagKey<Biome> HAS_GEESE = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_geese"));
        public static final TagKey<Biome> HAS_WILL_O_WISPS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_will_o_wisps"));
        public static final TagKey<Biome> HAS_CAVE_TROLLS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_cave_trolls"));
        public static final TagKey<Biome> HAS_LINDWORMS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_lindworms"));
        /** Wo tief unten Basilisken hausen (seit 3.4.0): die Tropfsteinhöhlen. */
        public static final TagKey<Biome> HAS_BASILISKS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_basilisks"));
        /** Wo Kobolde in den Höhlen stehlen (seit 3.4.2): überall in der Oberwelt (die Spawnregel will Tiefe und Dunkel). */
        public static final TagKey<Biome> HAS_KOBOLDS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_kobolds"));
        public static final TagKey<Biome> HAS_WEREWOLVES = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_werewolves"));
        /** Wo im Vampir-Modus nachts Vampire umgehen (2.0): fast überall in der Oberwelt, nur nicht auf den Pilzinseln. */
        public static final TagKey<Biome> HAS_VAMPIRES = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_vampires"));
        public static final TagKey<Biome> HAS_MIRE_SHAMBLERS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_mire_shamblers"));
        public static final TagKey<Biome> HAS_EMBER_WYRMS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_ember_wyrms"));
        public static final TagKey<Biome> HAS_ASH_WRAITHS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_ash_wraiths"));
        public static final TagKey<Biome> HAS_RIFT_HOUNDS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_rift_hounds"));
        public static final TagKey<Biome> HAS_CHORUS_MAWS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_chorus_maws"));
        /** Biome, in denen eigene Bauwerke entstehen: Dort räumt nach dem Bewuchs {@code structure_tidy} in ihnen auf (2.0). */
        public static final TagKey<Biome> HAS_STRUCTURE_TIDY = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_structure_tidy"));
        /** Wo Drachennester der jeweiligen Art entstehen. */
        public static final java.util.Map<io.github.sirschrolli.kingdomsatwar.dragon.DragonType, TagKey<Biome>> HAS_DRAGON_NESTS = nestTags();
        public static final TagKey<Biome> HAS_CASTLE_RUINS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_castle_ruins"));
        /** Wo der Turm des Erzmagiers eines Elements stehen kann. */
        public static final java.util.Map<io.github.sirschrolli.kingdomsatwar.dragon.DragonType, TagKey<Biome>> HAS_MAGE_TOWERS = towerTags();
        /** Wo der Siegelkreis liegen kann (ebenes, offenes Land). */
        public static final TagKey<Biome> HAS_SEAL_CIRCLE = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_seal_circle"));
        /** Wo die Stammburgen der fremden Reiche stehen dürfen (ebenes, offenes Land). */
        public static final TagKey<Biome> HAS_REALM_CASTLE = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_realm_castle"));
        /** Wo die Sitze der kleineren Reiche stehen können (seit 3.0): fast überall an Land, nicht im Meer, im Fluss, im Sumpf, auf Gipfeln. */
        public static final TagKey<Biome> HAS_REALM_SEAT = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_realm_seat"));
        /** Wo in der Schattenwelt Dörfer der Umbrer liegen können. */
        public static final TagKey<Biome> HAS_UMBRER_VILLAGE = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_umbrer_village"));
        /** Wo Nyxars Schattenzitadelle stehen kann (weites, festes Land der Schattenwelt). */
        /** Bauwerke der Schattenwelt: verlassene Mondtempel, Kristallminen, Leuchttürme an der Küste, Ruinen der alten Welt. */
        public static final TagKey<Biome> HAS_MOON_TEMPLE = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_moon_temple"));
        public static final TagKey<Biome> HAS_CRYSTAL_MINE = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_crystal_mine"));
        public static final TagKey<Biome> HAS_LIGHTHOUSE = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_lighthouse"));
        public static final TagKey<Biome> HAS_OLD_WORLD_RUIN = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_old_world_ruin"));
        public static final TagKey<Biome> HAS_SHADOW_CITADEL = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_shadow_citadel"));
        /** Wo der Thron der Alten schweben kann (alle Biome der Leere – er schwebt frei über allem). */
        public static final TagKey<Biome> HAS_VOID_THRONE = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_void_throne"));
        public static final TagKey<Biome> HAS_WORLD_EATER_HOARD = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_world_eater_hoard"));
        /** Wo das Versunkene Atoll liegen kann (Meere). */
        public static final TagKey<Biome> HAS_SUNKEN_ATOLL = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_sunken_atoll"));
        /** Wo der Krakenschlund liegen kann (0.91): das offene, tiefe Urmeer. */
        public static final TagKey<Biome> HAS_KRAKEN_MAW = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_kraken_maw"));
        /** Wo Meeresdörfer stehen (seit 0.93): die Landschaften unter Wasser und die offenen Weiten des Urmeers. */
        public static final TagKey<Biome> HAS_SEA_VILLAGE = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_sea_village"));
        public static final TagKey<Biome> HAS_WITCH_GROTTO = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_witch_grotto"));
        public static final TagKey<Biome> HAS_SOUL_PEN = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_soul_pen"));
        public static final TagKey<Biome> HAS_STAR_WEB = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_star_web"));
        /** Wo der Uhrturm (seit 1.1) treiben kann: alle Biome des Abgrunds. */
        public static final TagKey<Biome> HAS_CLOCK_TOWER = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_clock_tower"));
        /** Wo Dörfer der jeweiligen Bauweise entstehen (Fachwerk, nordisch, Lehm, Pfahlbau). */
        public static final java.util.Map<io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle, TagKey<Biome>> HAS_VILLAGE = villageTags();
        /**
         * Wo es Sandstürme gibt (seit 3.3.8): Wüste und Tafelberge – wenn es anderswo regnet, weht dort der Sand (siehe
         * {@link io.github.sirschrolli.kingdomsatwar.world.sandstorm.Sandstorm}).
         */
        public static final TagKey<Biome> HAS_SANDSTORMS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_sandstorms"));
        /**
         * Wo es Schneestürme gibt (seit 3.4.3): auf den Gletschern der Frostgipfel, den Eis- und Zackengipfeln, an den verschneiten
         * Hängen und bei den Eiszapfen – wenn es dort schneit, stürmt es (siehe
         * {@link io.github.sirschrolli.kingdomsatwar.world.snowstorm.Snowstorm}).
         */
        public static final TagKey<Biome> HAS_SNOWSTORMS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_snowstorms"));
        /** Wo Yetis leben (seit 3.4.3): dieselben Gletscher und Gipfel. */
        public static final TagKey<Biome> HAS_YETIS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_yetis"));
        /** Wo Mammutherden ziehen (seit 3.4.4): die verschneiten Ebenen und Taigas, der Hain und die Eiszapfen. */
        public static final TagKey<Biome> HAS_MAMMOTHS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_mammoths"));
        /** Wo Riesenschildkröten schwimmen (seit 3.4.5): die warmen und lauen Meere und die Korallenküste. */
        public static final TagKey<Biome> HAS_GIANT_TURTLES = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_giant_turtles"));
        /** Wo die Zentauren reiten (seit 3.4.6): die Steppen – Savanne, Savannenhochebene und zerzauste Savanne. */
        public static final TagKey<Biome> HAS_CENTAURS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_centaurs"));
        /** Wo Trüffelschweine wühlen (seit 3.4.7): die Laub- und Birkenwälder, der dunkle Wald und die Blumenwiese im Wald. */
        public static final TagKey<Biome> HAS_TRUFFLE_PIGS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_truffle_pigs"));
        /** Wo Bluthunde streifen (seit 3.4.8): die Taigas – die gewöhnliche, die verschneite und die alten Fichten- und Kiefernwälder. */
        public static final TagKey<Biome> HAS_BLOODHOUNDS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_bloodhounds"));
        /** Wo Brieftauben picken (seit 3.4.9): die offenen Ebenen – Ebene, Sonnenblumenebene und Bergwiese. */
        public static final TagKey<Biome> HAS_CARRIER_PIGEONS = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_carrier_pigeons"));
        /** Wo die eigenen Bauwerke der Oberwelt stehen können (je Art). */
        public static final java.util.Map<io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind, TagKey<Biome>> HAS_SITE = siteTags();
        /** Wo Vampirdörfer stehen (seit 2.1, nur im Vampir-Modus): dunkle Wälder, der fahle Garten, alte Fichten- und Kiefernwälder. */
        public static final TagKey<Biome> HAS_VAMPIRE_VILLAGE = TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_village/vampire"));
        /** Alle Biome, in denen Dörfer stehen können – dort halten Bäume und Felsen Abstand zu den Häusern und Wegen. */
        public static final TagKey<Biome> VILLAGE_GROUND = TagKey.create(Registries.BIOME, KingdomsAtWar.id("village_ground"));

        private static java.util.Map<io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind, TagKey<Biome>> siteTags() {
            java.util.Map<io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind, TagKey<Biome>> tags =
                    new java.util.EnumMap<>(io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind.class);
            for (var kind : io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind.values()) {
                tags.put(kind, TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_site/" + kind.id())));
            }
            return java.util.Collections.unmodifiableMap(tags);
        }

        private static java.util.Map<io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle, TagKey<Biome>> villageTags() {
            java.util.Map<io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle, TagKey<Biome>> tags =
                    new java.util.EnumMap<>(io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle.class);
            for (var style : io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle.values()) {
                tags.put(style, TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_village/" + style.id())));
            }
            return java.util.Collections.unmodifiableMap(tags);
        }

        private static java.util.Map<io.github.sirschrolli.kingdomsatwar.dragon.DragonType, TagKey<Biome>> nestTags() {
            java.util.Map<io.github.sirschrolli.kingdomsatwar.dragon.DragonType, TagKey<Biome>> tags =
                    new java.util.EnumMap<>(io.github.sirschrolli.kingdomsatwar.dragon.DragonType.class);
            for (io.github.sirschrolli.kingdomsatwar.dragon.DragonType type : io.github.sirschrolli.kingdomsatwar.dragon.DragonType.values()) {
                tags.put(type, TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_" + type.id() + "_dragon_nests")));
            }
            return java.util.Collections.unmodifiableMap(tags);
        }

        private static java.util.Map<io.github.sirschrolli.kingdomsatwar.dragon.DragonType, TagKey<Biome>> towerTags() {
            java.util.Map<io.github.sirschrolli.kingdomsatwar.dragon.DragonType, TagKey<Biome>> tags =
                    new java.util.EnumMap<>(io.github.sirschrolli.kingdomsatwar.dragon.DragonType.class);
            for (io.github.sirschrolli.kingdomsatwar.dragon.DragonType type : io.github.sirschrolli.kingdomsatwar.dragon.DragonType.values()) {
                tags.put(type, TagKey.create(Registries.BIOME, KingdomsAtWar.id("has_" + type.id() + "_mage_tower")));
            }
            return java.util.Collections.unmodifiableMap(tags);
        }

        private Biomes() {}
    }

    public static final class Items {
        /**
         * Alles mit Klinge (seit 1.0 Beta 5): die Schwerter von Minecraft, dazu Schwerter, Klingen, Säbel, Dolche, Sicheln und Sensen der
         * Mod – sie zerschneiden Spinnweben ({@link io.github.sirschrolli.kingdomsatwar.item.Blades}).
         */
        public static final TagKey<Item> BLADES = mod("blades");
        /**
         * Wie man eine Waffe führt (seit 2.0, {@code client/moves/HeroStyle}): Dolch, Degen, Keule, Großschwert, Hammer, Sense, Stange, Kampfstab, Zauberstab,
         * Peitsche. Was in keinem steht, wird nach den Tags von Minecraft geführt (Schwerter, Äxte, Speere, Werkzeuge).
         */
        public static final TagKey<Item> MOVES_DAGGER = mod("moves/dagger");
        public static final TagKey<Item> MOVES_RAPIER = mod("moves/rapier");
        public static final TagKey<Item> MOVES_CLUB = mod("moves/club");
        public static final TagKey<Item> MOVES_GREAT = mod("moves/great");
        public static final TagKey<Item> MOVES_HAMMER = mod("moves/hammer");
        public static final TagKey<Item> MOVES_SCYTHE = mod("moves/scythe");
        public static final TagKey<Item> MOVES_POLE = mod("moves/pole");
        public static final TagKey<Item> MOVES_STAFF = mod("moves/staff");
        public static final TagKey<Item> MOVES_MAGIC = mod("moves/magic");
        public static final TagKey<Item> MOVES_WHIP = mod("moves/whip");
        public static final TagKey<Item> MOVES_GUN = mod("moves/gun");
        public static final TagKey<Item> MOVES_BLOWPIPE = mod("moves/blowpipe");
        /** Knochen der Drachen (seit 2.0), je Art einer: Daraus werden Waffen, und damit lassen sie sich ausbessern. */
        public static final TagKey<Item> DRAGON_BONES = mod("dragon_bones");
        public static final TagKey<Item> STEEL_TOOL_MATERIALS = mod("steel_tool_materials");
        public static final TagKey<Item> DRACONIUM_TOOL_MATERIALS = mod("draconium_tool_materials");
        public static final TagKey<Item> REPAIRS_STEEL_ARMOR = mod("repairs_steel_armor");
        public static final TagKey<Item> REPAIRS_KONTERIT_ARMOR = mod("repairs_konterit_armor");
        public static final TagKey<Item> REPAIRS_CROWN = mod("repairs_gemstone_crown");
        public static final TagKey<Item> REPAIRS_SHATTERED_CROWN = mod("repairs_shattered_crown");
        public static final TagKey<Item> REPAIRS_TIDE_SPEAR = mod("repairs_tide_spear");
        public static final TagKey<Item> REPAIRS_GLIDER = mod("repairs_wyvernit_glider");
        public static final TagKey<Item> REPAIRS_FAE_ELYTRA = mod("repairs_fae_elytra");
        public static final TagKey<Item> REPAIRS_IRIDIA = mod("repairs_iridia");
        /** Mondstein repariert die Mondsteinrüstung und den Hüterhammer (seit 0.96). */
        public static final TagKey<Item> REPAIRS_MOONSTONE_ARMOR = mod("repairs_moonstone_armor");
        public static final TagKey<Item> REPAIRS_KEEPER_MAUL = mod("repairs_keeper_maul");
        public static final TagKey<Item> REPAIRS_AQUAMARINE_ARMOR = mod("repairs_aquamarine_armor");
        public static final TagKey<Item> REPAIRS_DUSK_ARMOR = mod("repairs_dusk_armor");
        public static final TagKey<Item> REPAIRS_STARWALKER_ARMOR = mod("repairs_starwalker_armor");
        public static final TagKey<Item> REPAIRS_TIMEWARDEN_ARMOR = mod("repairs_timewarden_armor");
        public static final TagKey<Item> REPAIRS_EMBERWALKER_ARMOR = mod("repairs_emberwalker_armor");
        public static final TagKey<Item> REPAIRS_VOIDWALKER_ARMOR = mod("repairs_voidwalker_armor");
        public static final TagKey<Item> REPAIRS_LISTENER_ARMOR = mod("repairs_listener_armor");
        public static final TagKey<Item> REPAIRS_FLAME_WHIP = mod("repairs_flame_whip");
        /** Womit sich die Phasenklinge (1.5) ausbessern lässt: Phasit. */
        public static final TagKey<Item> REPAIRS_PHASE_BLADE = mod("repairs_phase_blade");
        public static final TagKey<Item> REPAIRS_TUNING_FORK = mod("repairs_tuning_fork");
        public static final TagKey<Item> REPAIRS_MORNING_STAR = mod("repairs_morning_star");
        /** Womit sich der Sturmdreizack ausbessern lässt (Böenruten). */
        public static final TagKey<Item> REPAIRS_STORM_TRIDENT = mod("repairs_storm_trident");
        /** Womit sich der Schlangenzahn ausbessern lässt (Quetzalfedern). */
        public static final TagKey<Item> REPAIRS_SERPENT_FANG = mod("repairs_serpent_fang");
        public static final TagKey<Item> REPAIRS_MINUTE_HAND = mod("repairs_minute_hand");
        public static final TagKey<Item> REPAIRS_STAR_BOW = mod("repairs_star_bow");
        public static final TagKey<Item> REPAIRS_SHEPHERD_CROOK = mod("repairs_shepherd_crook");
        public static final TagKey<Item> REPAIRS_SEA_WITCH_STAFF = mod("repairs_sea_witch_staff");
        /** Reparieren die Waffen und Rüstungen aus Monsterteilen (0.70). */
        public static final TagKey<Item> REPAIRS_CLAW_BLADE = mod("repairs_claw_blade");
        public static final TagKey<Item> REPAIRS_BOG_CLUB = mod("repairs_bog_club");
        public static final TagKey<Item> REPAIRS_EMBER_FANG = mod("repairs_ember_fang");
        public static final TagKey<Item> REPAIRS_SOUL_SCYTHE = mod("repairs_soul_scythe");
        public static final TagKey<Item> REPAIRS_PELT_ARMOR = mod("repairs_werewolf_pelt_armor");
        public static final TagKey<Item> REPAIRS_EMBER_ARMOR = mod("repairs_ember_scale_armor");
        /** Womit sich der Glutspeer reparieren lässt (Netheritschrott). */
        public static final TagKey<Item> REPAIRS_GLUT_SPEAR = mod("repairs_glut_spear");
        /** Repariert die Sternenlanze (Sternsplitter). */
        public static final TagKey<Item> REPAIRS_STAR_LANCE = mod("repairs_star_lance");
        public static final TagKey<Item> REPAIRS_WORLD_SPEAR = mod("repairs_world_spear");
        /** Repariert die Sternenschwingen (Phantomhaut, Sternsplitter). */
        public static final TagKey<Item> REPAIRS_STAR_WINGS = mod("repairs_star_wings");
        /** Repariert Kartendeck und Zylinder der Mystik (Feenstaub). */
        public static final TagKey<Item> REPAIRS_MYSTIC_GEAR = mod("repairs_mystic_gear");
        /** Repariert Bannhammer und Fehlerflügel (Fehlersplitter). */
        public static final TagKey<Item> REPAIRS_GLITCH_GEAR = mod("repairs_glitch_gear");
        public static final TagKey<Item> REPAIRS_DRACONIUM = mod("repairs_draconium");
        /** Alle Rüstungsteile aus Drachenschuppen. */
        public static final TagKey<Item> DRAGON_SCALE_ARMOR = mod("dragon_scale_armor");

        public static TagKey<Item> scaleArmorRepair(io.github.sirschrolli.kingdomsatwar.dragon.DragonType type) {
            return mod("repairs_" + type.id() + "_dragon_scale_armor");
        }

        public static final TagKey<Item> DRAGON_EGGS = mod("dragon_eggs");
        /** Essen, das Bürger und Soldaten nicht nehmen: Verdorbenes, Giftiges, rohes Huhn und Kostbares. */
        public static final TagKey<Item> UNFIT_FOOD = mod("unfit_food");
        public static final TagKey<Item> SHADOW_LOGS = mod("shadow_logs");
        public static final TagKey<Item> GLIMMERWOOD_LOGS = mod("glimmerwood_logs");
        public static final TagKey<Item> ENDERWOOD_LOGS = mod("enderwood_logs");
        /** Bruchstein aus eigenem Gestein (für Steinwerkzeuge, Öfen und Braustände). */
        public static final TagKey<Item> COBBLED_STONES = mod("cobbled_stones");
        public static final TagKey<Item> NIGHTSTEEL_TOOL_MATERIALS = mod("nightsteel_tool_materials");
        public static final TagKey<Item> ABYSSITE_TOOL_MATERIALS = mod("abyssite_tool_materials");
        public static final TagKey<Item> MOONSILVER_TOOL_MATERIALS = mod("moonsilver_tool_materials");
        public static final TagKey<Item> REPAIRS_NIGHTSTEEL_ARMOR = mod("repairs_nightsteel_armor");
        public static final TagKey<Item> REPAIRS_ABYSSITE_ARMOR = mod("repairs_abyssite_armor");
        public static final TagKey<Item> ORES_MOONSILVER = common("ores/moonsilver");
        public static final TagKey<Item> ORES_NIGHTSTEEL = common("ores/nightsteel");
        public static final TagKey<Item> ORES_SOUL_CRYSTAL = common("ores/soul_crystal");
        public static final TagKey<Item> ORES_ABYSSITE = common("ores/abyssite");
        public static final TagKey<Item> ORES_MOONSTONE = common("ores/moonstone");
        public static final TagKey<Item> ORES_AQUAMARINE = common("ores/aquamarine");
        // seit 2.0
        public static final TagKey<Item> ORES_MITHRIL = common("ores/mithril");
        public static final TagKey<Item> ORES_SALT = common("ores/salt");
        public static final TagKey<Item> ORES_ROSE_QUARTZ = common("ores/rose_quartz");
        public static final TagKey<Item> ORES_SEA_SILVER = common("ores/sea_silver");
        public static final TagKey<Item> ORES_CHAOS_IRON = common("ores/chaos_iron");
        public static final TagKey<Item> STORAGE_BLOCKS_MITHRIL = common("storage_blocks/mithril");
        public static final TagKey<Item> STORAGE_BLOCKS_SALT = common("storage_blocks/salt");
        public static final TagKey<Item> STORAGE_BLOCKS_ROSE_QUARTZ = common("storage_blocks/rose_quartz");
        public static final TagKey<Item> STORAGE_BLOCKS_SEA_SILVER = common("storage_blocks/sea_silver");
        public static final TagKey<Item> STORAGE_BLOCKS_CHAOS_IRON = common("storage_blocks/chaos_iron");
        public static final TagKey<Item> RAW_MATERIALS_MITHRIL = common("raw_materials/mithril");
        public static final TagKey<Item> RAW_MATERIALS_SEA_SILVER = common("raw_materials/sea_silver");
        public static final TagKey<Item> RAW_MATERIALS_CHAOS_IRON = common("raw_materials/chaos_iron");
        public static final TagKey<Item> INGOTS_MITHRIL = common("ingots/mithril");
        public static final TagKey<Item> INGOTS_SEA_SILVER = common("ingots/sea_silver");
        public static final TagKey<Item> INGOTS_CHAOS_IRON = common("ingots/chaos_iron");
        public static final TagKey<Item> NUGGETS_MITHRIL = common("nuggets/mithril");
        public static final TagKey<Item> GEMS_ROSE_QUARTZ = common("gems/rose_quartz");
        public static final TagKey<Item> DUSTS_SALT = common("dusts/salt");
        public static final TagKey<Item> MITHRIL_TOOL_MATERIALS = mod("mithril_tool_materials");
        public static final TagKey<Item> ORES_DUSK_QUARTZ = common("ores/dusk_quartz");
        public static final TagKey<Item> ORES_SKY_IRON = common("ores/sky_iron");
        public static final TagKey<Item> ORES_CHRONIT = common("ores/chronit");
        public static final TagKey<Item> GEMS_CHRONIT = common("gems/chronit");
        public static final TagKey<Item> STORAGE_BLOCKS_CHRONIT = common("storage_blocks/chronit");
        public static final TagKey<Item> ORES_FIRE_OPAL = common("ores/fire_opal");
        public static final TagKey<Item> GEMS_FIRE_OPAL = common("gems/fire_opal");
        public static final TagKey<Item> STORAGE_BLOCKS_FIRE_OPAL = common("storage_blocks/fire_opal");
        public static final TagKey<Item> ORES_PHASIT = common("ores/phasit");
        public static final TagKey<Item> GEMS_PHASIT = common("gems/phasit");
        public static final TagKey<Item> STORAGE_BLOCKS_PHASIT = common("storage_blocks/phasit");
        public static final TagKey<Item> ORES_ECHO_CRYSTAL = common("ores/echo_crystal");
        public static final TagKey<Item> GEMS_ECHO_CRYSTAL = common("gems/echo_crystal");
        public static final TagKey<Item> STORAGE_BLOCKS_ECHO_CRYSTAL = common("storage_blocks/echo_crystal");
        public static final TagKey<Item> RAW_MATERIALS_SKY_IRON = common("raw_materials/sky_iron");
        public static final TagKey<Item> INGOTS_SKY_IRON = common("ingots/sky_iron");
        public static final TagKey<Item> INGOTS_MOONSILVER = common("ingots/moonsilver");
        public static final TagKey<Item> INGOTS_NIGHTSTEEL = common("ingots/nightsteel");
        public static final TagKey<Item> INGOTS_ABYSSITE = common("ingots/abyssite");
        public static final TagKey<Item> NUGGETS_MOONSILVER = common("nuggets/moonsilver");
        public static final TagKey<Item> RAW_MATERIALS_MOONSILVER = common("raw_materials/moonsilver");
        public static final TagKey<Item> RAW_MATERIALS_NIGHTSTEEL = common("raw_materials/nightsteel");
        public static final TagKey<Item> GEMS_SOUL_CRYSTAL = common("gems/soul_crystal");
        public static final TagKey<Item> GEMS_MOONSTONE = common("gems/moonstone");
        public static final TagKey<Item> GEMS_AQUAMARINE = common("gems/aquamarine");
        public static final TagKey<Item> GEMS_DUSK_QUARTZ = common("gems/dusk_quartz");
        public static final TagKey<Item> STORAGE_BLOCKS_MOONSILVER = common("storage_blocks/moonsilver");
        public static final TagKey<Item> STORAGE_BLOCKS_NIGHTSTEEL = common("storage_blocks/nightsteel");
        public static final TagKey<Item> STORAGE_BLOCKS_SOUL_CRYSTAL = common("storage_blocks/soul_crystal");
        public static final TagKey<Item> STORAGE_BLOCKS_ABYSSITE = common("storage_blocks/abyssite");
        public static final TagKey<Item> STORAGE_BLOCKS_MOONSTONE = common("storage_blocks/moonstone");
        public static final TagKey<Item> STORAGE_BLOCKS_AQUAMARINE = common("storage_blocks/aquamarine");
        public static final TagKey<Item> STORAGE_BLOCKS_DUSK_QUARTZ = common("storage_blocks/dusk_quartz");
        public static final TagKey<Item> STORAGE_BLOCKS_SKY_IRON = common("storage_blocks/sky_iron");
        public static final TagKey<Item> DRAGON_SCALES = mod("dragon_scales");
        /** Die Rossharnische der Mod (2.5.1): Gefärbt tragen sie eine Schabracke. */
        public static final TagKey<Item> BARDINGS = mod("bardings");
        public static final TagKey<Item> ORES_CARBON = common("ores/carbon");
        public static final TagKey<Item> ORES_GEMSTONE = common("ores/gemstone");
        public static final TagKey<Item> ORES_KONTERIT = common("ores/konterit");
        public static final TagKey<Item> ORES_AETHERIT = common("ores/aetherit");
        public static final TagKey<Item> ORES_DRACONIUM = common("ores/draconium");
        public static final TagKey<Item> ORES_WYVERNIT = common("ores/wyvernit");
        public static final TagKey<Item> STORAGE_BLOCKS_CARBON = common("storage_blocks/carbon");
        public static final TagKey<Item> STORAGE_BLOCKS_GEMSTONE = common("storage_blocks/gemstone");
        public static final TagKey<Item> STORAGE_BLOCKS_KONTERIT = common("storage_blocks/konterit");
        public static final TagKey<Item> STORAGE_BLOCKS_AETHERIT = common("storage_blocks/aetherit");
        public static final TagKey<Item> STORAGE_BLOCKS_DRACONIUM = common("storage_blocks/draconium");
        public static final TagKey<Item> STORAGE_BLOCKS_WYVERNIT = common("storage_blocks/wyvernit");
        public static final TagKey<Item> STORAGE_BLOCKS_STEEL = common("storage_blocks/steel");
        public static final TagKey<Item> GEMS_GEMSTONE = common("gems/gemstone");
        public static final TagKey<Item> GEMS_KONTERIT = common("gems/konterit");
        public static final TagKey<Item> GEMS_AETHERIT = common("gems/aetherit");
        public static final TagKey<Item> GEMS_DRACONIUM = common("gems/draconium");
        public static final TagKey<Item> GEMS_WYVERNIT = common("gems/wyvernit");
        public static final TagKey<Item> INGOTS_STEEL = common("ingots/steel");
        public static final TagKey<Item> CROPS_TOMATO = common("crops/tomato");
        public static final TagKey<Item> CROPS_CABBAGE = common("crops/cabbage");
        public static final TagKey<Item> CROPS_ONION = common("crops/onion");
        public static final TagKey<Item> CROPS_BARLEY = common("crops/barley");
        public static final TagKey<Item> CROPS_HOPS = common("crops/hops");
        public static final TagKey<Item> CROPS_GRAPE = common("crops/grape");
        public static final TagKey<Item> CROPS_GARLIC = common("crops/garlic");
        public static final TagKey<Item> SEEDS_TOMATO = common("seeds/tomato");
        public static final TagKey<Item> SEEDS_CABBAGE = common("seeds/cabbage");
        public static final TagKey<Item> SEEDS_BARLEY = common("seeds/barley");

        /** Die eigenen Fische des Angelns (seit 0.79): Aus jedem wird gebraten ein Fischfilet. */
        public static final TagKey<Item> FISH = mod("fish");

        /** Was Kobolde (seit 3.4.2) Spielern aus der Tasche stehlen: Fackeln, Kohle, rohes Erz und Erzblöcke. */
        public static final TagKey<Item> KOBOLD_LOOT = mod("kobold_loot");

        /** Was eine Brieftaube (seit 3.4.9) trägt: Briefe (Papier, Bücher, Karten) und kleine Päckchen (Bündel). */
        public static final TagKey<Item> PIGEON_MAIL = mod("pigeon_mail");

        /** Womit sich eine Angel der Mod am Amboss ausbessern lässt (seit 0.87). */
        public static TagKey<Item> rodRepair(io.github.sirschrolli.kingdomsatwar.fishing.RodType type) {
            return mod("repairs_" + type.id());
        }

        private static TagKey<Item> mod(String path) {
            return TagKey.create(Registries.ITEM, KingdomsAtWar.id(path));
        }

        private static TagKey<Item> common(String path) {
            return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", path));
        }

        private Items() {}
    }

    private ModTags() {}
}
