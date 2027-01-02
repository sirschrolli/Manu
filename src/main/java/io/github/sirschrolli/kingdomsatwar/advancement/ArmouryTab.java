package io.github.sirschrolli.kingdomsatwar.advancement;

import static io.github.sirschrolli.kingdomsatwar.advancement.Make.finds;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.icon;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.name;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.once;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.owns;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.reach;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.suit;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.trophy;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Goal;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Tab;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Words;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Die Waffenkammer: Erze und Metalle, Waffen, Rüstungen, Schmuck, Runen, Relikte und die Beute der Bosse. */
final class ArmouryTab {
    private static final Goal GRANTED = new Goal.Granted();

    private ArmouryTab() {}

    static void fill(Tab tab) {
        ores(tab);
        materials(tab);
        weapons(tab);
        suits(tab);
        jewels(tab);
        magic(tab);
        treasures(tab);
        craft(tab);
    }

    // =====================================================================================
    // Erze und Metalle
    // =====================================================================================

    /** Ein Erz in jedem Gestein: im Stein, im Tiefenschiefer, im Schwarzstein. */
    private static void ore(Group group, String ore, Where where) {
        List<Block> blocks = new ArrayList<>();
        blocks.add(Make.block(ore));
        for (String stone : List.of("deepslate_", "deep_", "blackstone_")) {
            for (Identifier id : List.of(KingdomsAtWar.id(stone + ore), Identifier.withDefaultNamespace(stone + ore))) {
                if (BuiltInRegistries.BLOCK.containsKey(id)) {
                    blocks.add(BuiltInRegistries.BLOCK.getValue(id));
                }
            }
        }
        Block shown = blocks.getFirst();
        group.add("mine_" + ore, icon(ore), AdvancementType.TASK, Words.pattern("mine.title", (Supplier<Component>) shown::getName),
                Words.pattern("mine.description", (Supplier<Component>) where::text), new Goal.Mines(List.copyOf(blocks), 1));
    }

    private static void ores(Tab tab) {
        Group ores = tab.group("ores", icon("iron_pickaxe"), "Miner's Eye", "Bergmannsblick", "Mine every ore of every world", "Baue jedes Erz aller Welten ab");
        ore(ores, "coal_ore", Where.UNDERGROUND);
        ore(ores, "copper_ore", Where.UNDERGROUND);
        ore(ores, "iron_ore", Where.UNDERGROUND);
        ore(ores, "gold_ore", Where.UNDERGROUND);
        ore(ores, "lapis_ore", Where.UNDERGROUND);
        ore(ores, "redstone_ore", Where.UNDERGROUND);
        ore(ores, "emerald_ore", Where.HILLS);
        ore(ores, "diamond_ore", Where.UNDERGROUND);
        ore(ores, "carbon_ore", Where.UNDERGROUND);
        ore(ores, "rock_salt_ore", Where.UNDERGROUND);
        ore(ores, "mithril_ore", Where.UNDERGROUND);
        ore(ores, "gemstone_ore", Where.UNDERGROUND);
        ore(ores, "aetherit_ore", Where.UNDERGROUND);
        ore(ores, "konterit_ore", Where.HILLS);
        ore(ores, "wyvernit_ore", Where.HILLS);
        ore(ores, "draconium_ore", Where.UNDERGROUND);
        ore(ores, "echo_crystal_ore", Where.DEEP_DARK);
        ore(ores, "nether_quartz_ore", Where.NETHER);
        ore(ores, "nether_gold_ore", Where.NETHER);
        ore(ores, "ancient_debris", Where.NETHER);
        ore(ores, "fire_opal_ore", Where.NETHER);
        ore(ores, "phasit_ore", Where.END);
        ore(ores, "abyssite_ore", Where.SHADOW);
        ore(ores, "nightsteel_ore", Where.SHADOW);
        ore(ores, "moonsilver_ore", Where.SHADOW);
        ore(ores, "soul_crystal_ore", Where.SHADOW);
        ore(ores, "dusk_quartz_ore", Where.SHADOW);
        ore(ores, "moonstone_ore", Where.FAE);
        ore(ores, "rose_quartz_ore", Where.FAE);
        ore(ores, "aquamarine_ore", Where.URMEER);
        ore(ores, "sea_silver_ore", Where.URMEER);
        ore(ores, "sky_iron_ore", Where.VOID);
        ore(ores, "chronit_ore", Where.ABYSS);
        ore(ores, "chaos_iron_ore", Where.ABYSS);
        reach(ores, "stone", "iron_pickaxe", Meters.STONE, "Mine %s blocks of rock", "Baue %s Blöcke Gestein ab", 1_000, "Rock Breaker", "Steinbrecher", 10_000,
                "Mole", "Maulwurf", 50_000, "Mover of Mountains", "Bergeversetzer");
        reach(ores, "diamonds", "diamond", Meters.DIAMONDS, "Mine %s diamond ores", "Baue %s Diamanterze ab", 10, "Sparkling Eyes", "Funkelnde Augen", 100,
                "Diamond Baron", "Diamantenbaron");
        reach(ores, "wood", "iron_axe", Meters.WOOD, "Chop %s logs", "Schlage %s Stämme", 500, "Timber!", "Baum fällt!", 5_000, "Lord of the Sawdust",
                "Herr der Späne");
    }

    private static void materials(Tab tab) {
        // die Edelsteine aus den Erzen stehen schon unter den Erzen; hier folgt, was man schmilzt, fertigt oder anders findet
        Group metals = tab.group("metals", icon("steel_ingot"), "Smelted and Refined", "Geschmolzen und veredelt", "Hold every precious material in your hands",
                "Halte jeden edlen Stoff in Händen");
        owns(metals, "metal", "steel_blend steel_ingot mithril_ingot abyssite_ingot nightsteel_ingot moonsilver_ingot sea_silver_ingot sky_iron_ingot "
                + "chaos_iron_ingot meteoric_iron_ingot netherite_ingot reinforced_leather reinforced_handle aether_core");
        finds(metals, Where.SHELLS, "pearl");
        finds(metals, Where.SHADOW, "night_crystal_shard");
        finds(metals, Where.VOID, "void_shard");

        Group trophies = tab.group("trophies", icon("werewolf_claw"), "Trophy Wall", "Trophäenwand", "Collect the trophies of the monsters",
                "Sammle die Trophäen der Ungeheuer");
        trophy(trophies, "werewolf_claw", "werewolf");
        trophy(trophies, "werewolf_pelt", "werewolf");
        trophy(trophies, "blood_vial", "vampire");
        trophy(trophies, "troll_club", "cave_troll");
        trophy(trophies, "basilisk_eye", "basilisk");
        trophy(trophies, "bog_heart", "mire_shambler");
        trophy(trophies, "ember_fang", "ember_wyrm");
        trophy(trophies, "ember_scale", "ember_wyrm");
        trophy(trophies, "ash_veil", "ash_wraith");
        trophy(trophies, "shark_tooth", "shark");
        trophy(trophies, "crab_claw", "giant_crab");
        trophy(trophies, "glow_jelly", "glow_jellyfish");
        trophy(trophies, "angler_lure", "anglerfish");
        trophy(trophies, "wisp_dust", "will_o_wisp");
        trophy(trophies, "soul_ash", "ash_wraith");
        finds(trophies, Where.BLOOD_MOON, "blood_moon_shard");
        trophy(trophies, "fire_dragon_scale", "fire_dragon_boss");
        trophy(trophies, "ice_dragon_scale", "ice_dragon_boss");
        trophy(trophies, "lightning_dragon_scale", "lightning_dragon_boss");
        trophy(trophies, "nature_dragon_scale", "nature_dragon_boss");
        trophy(trophies, "earth_dragon_scale", "earth_dragon_boss");
        trophy(trophies, "water_dragon_scale", "water_dragon_boss");
        trophy(trophies, "shadow_heart", "shadow_dragon_boss");
        trophy(trophies, "star_shard", "asteria");
        trophy(trophies, "iridia_scale", "iridia");
    }

    // =====================================================================================
    // Waffen
    // =====================================================================================

    private static void weapons(Tab tab) {
        Group blades = tab.group("blades", icon("abyssite_greatsword"), "Forest of Blades", "Klingenwald", "Own every sword and every dagger",
                "Besitze jedes Schwert und jeden Dolch");
        owns(blades, "weapon", "steel_sword mithril_sword abyssite_sword abyssite_greatsword draconium_sword nightsteel_sword nightsteel_dagger moonsilver_blade "
                + "cutlass claw_blade ember_fang_blade meteor_blade");
        Group heavy = tab.group("heavy", icon("draconium_warhammer"), "Heavy Metal", "Schweres Gerät", "Own every axe, hammer and club",
                "Besitze jede Axt, jeden Hammer und jede Keule");
        owns(heavy, "weapon", "steel_axe steel_double_axe mithril_axe abyssite_axe draconium_axe nightsteel_axe draconium_warhammer bog_club miner_hammer");
        Group reach = tab.group("polearms", icon("steel_halberd"), "Keep Your Distance", "Auf Abstand", "Own every polearm, bow and thrown weapon",
                "Besitze jede Stangenwaffe, jeden Bogen und jede Wurfwaffe");
        owns(reach, "weapon", "steel_halberd knight_lance soul_scythe javelin throwing_axe throwing_knife bola meteor_crossbow");
        owns(reach, "gear", "steel_arrow silver_arrow fire_arrow barbed_arrow");
        Group arts = tab.group("fighting_arts", icon("steel_rapier"), "Arts of War", "Kampfkünste", "Master rapier, staff, blowgun and blunderbuss",
                "Meistere Rapier, Kampfstab, Blasrohr und Donnerbüchse");
        owns(arts, "weapon", "steel_rapier battle_staff blowgun blunderbuss");
        owns(arts, "gear", "blow_dart poison_dart sleep_dart powder_charge");
        reach(arts, "ripostes", "steel_rapier", Meter.tally("kingdoms/riposte"), "Parry %s blows with the rapier", "Pariere %s Hiebe mit dem Rapier", 5, "En Garde",
                "En garde", 25, "Fencer", "Fechter", 100, "Master of the Blade", "Fechtmeister");
        reach(arts, "deflected", "battle_staff", Meter.tally("kingdoms/deflect"), "Deflect %s projectiles with the whirling staff",
                "Wehre %s Geschosse mit dem wirbelnden Stab ab", 5, "Nothing Gets Past", "Hier kommt nichts durch", 50, "Wall of Wood", "Wand aus Holz");
        reach(arts, "slumbers", "sleep_dart", Meter.tally("kingdoms/slumber"), "Put %s creatures to sleep", "Schläfere %s Wesen ein", 5, "Nodding Off",
                "Eingenickt", 50, "Sandman", "Sandmann");
        reach(arts, "blasted", "blunderbuss", Meter.tally("kingdoms/blunderbuss"), "Hit %s foes with the blunderbuss", "Triff %s Gegner mit der Donnerbüchse", 10,
                "Thunder and Smoke", "Donner und Rauch", 100, "Everyone Heard That", "Das haben alle gehört");
        arts.challenge("triple_shot", icon("powder_charge"), GRANTED, "Three with One Shot", "Drei mit einem Schuss", "Hit three foes with a single shot of the blunderbuss",
                "Triff mit einem einzigen Schuss der Donnerbüchse drei Gegner");
        Group bones = tab.group("dragonbone", icon("fire_dragonbone_sword"), "Bred in the Bone", "Bis auf die Knochen", "Own every weapon made of dragonbone",
                "Besitze jede Waffe aus Drachenknochen");
        for (String type : List.of("fire", "ice", "lightning", "nature", "earth", "water")) {
            owns(bones, "weapon", type + "_dragonbone_sword " + type + "_dragonbone_axe " + type + "_dragonbone_spear " + type + "_dragonbone_bow");
        }
        Group boss = tab.group("legendary", icon("star_lance"), "Legends in Steel", "Legenden aus Stahl", "Win the weapon of every boss",
                "Erringe die Waffe jedes Bosses");
        trophy(boss, "tide_spear", "reef_colossus");
        trophy(boss, "glut_spear", "glutschmied");
        trophy(boss, "flame_whip", "ignara");
        trophy(boss, "star_lance", "asteria");
        trophy(boss, "phase_blade", "phasmor");
        trophy(boss, "star_bow", "star_weaver");
        trophy(boss, "minute_hand", "hour_warden");
        trophy(boss, "world_spear", "world_eater");
        trophy(boss, "keeper_maul", "stone_keeper");
        trophy(boss, "mystic_deck", "miss_mystik");
        trophy(boss, "shepherd_crook", "soul_shepherd");
        trophy(boss, "sea_witch_staff", "sea_witch");
        trophy(boss, "storm_trident", "ventor");
        trophy(boss, "gladiator_net", "ventor");
        trophy(boss, "morning_star", "robber_knight");
        trophy(boss, "labrys", "minotaur");
        trophy(boss, "serpent_fang", "quetzara");
        trophy(boss, "tuning_fork", "sordin");
        trophy(boss, "bannhammer", "anni_troll");
        trophy(boss, "master_die", "dungeon_master");
        trophy(boss, "iridia_blade", "iridia");
        trophy(boss, "creator_scepter", "schrolli");
        trophy(boss, "heaven_spear", "schrolli");
        trophy(boss, "light_blade", "schrolli");
        Group spoils = tab.group("dungeon_arms", icon("crypt_blade"), "Forged in the Deep", "In der Tiefe geschmiedet", "Find every weapon of the dungeons",
                "Finde jede Waffe der Dungeons");
        finds(spoils, Where.DUNGEONS, "crypt_blade ember_hammer frost_spear tide_dagger tide_anchor khopesh venom_fang spore_club grave_sickle rime_bow");
    }

    // =====================================================================================
    // Rüstungen
    // =====================================================================================

    private static String four(String name) {
        return name + "_helmet " + name + "_chestplate " + name + "_leggings " + name + "_boots";
    }

    private static void suits(Tab tab) {
        Group suits = tab.group("suits", icon("steel_chestplate"), "Dressed for War", "Gewappnet", "Wear every complete suit of armour",
                "Trage jede vollständige Rüstung");
        suit(suits, "leather", four("leather"), "Leatherneck", "In Leder gekleidet");
        suit(suits, "copper", four("copper"), "Copper Coat", "Kupferrock");
        suit(suits, "chainmail", four("chainmail"), "Link by Link", "Ring um Ring");
        suit(suits, "iron", four("iron"), "Man of Iron", "In Eisen gehüllt");
        suit(suits, "golden", four("golden"), "Golden Fool", "Goldener Narr");
        suit(suits, "steel", four("steel"), "Nerves of Steel", "Stählern");
        suit(suits, "diamond", four("diamond"), "Hard as Diamond", "Diamanthart");
        suit(suits, "netherite", four("netherite"), "Dressed in Embers", "Aus der Glut gehoben");
        suit(suits, "abyssite", four("abyssite"), "Abyssite Clad", "In Abyssit gerüstet");
        suit(suits, "konterit", four("konterit"), "Konterit Clad", "In Konterit gerüstet");
        suit(suits, "nightsteel", four("nightsteel"), "Knight of the Night", "Ritter der Nacht");
        suit(suits, "werewolf_pelt", four("werewolf_pelt"), "Wolf's Clothing", "Im Wolfspelz");
        suit(suits, "ember_scale", four("ember_scale"), "Scales of the Wyrm", "Schuppen des Glutwurms");
        suit(suits, "fire_dragon", four("fire_dragon_scale"), "Scales of Fire", "Schuppen des Feuers");
        suit(suits, "ice_dragon", four("ice_dragon_scale"), "Scales of Ice", "Schuppen des Eises");
        suit(suits, "lightning_dragon", four("lightning_dragon_scale"), "Scales of Lightning", "Schuppen des Blitzes");
        suit(suits, "nature_dragon", four("nature_dragon_scale"), "Scales of Nature", "Schuppen der Natur");
        suit(suits, "earth_dragon", four("earth_dragon_scale"), "Scales of Earth", "Schuppen der Erde");
        suit(suits, "water_dragon", four("water_dragon_scale"), "Scales of Water", "Schuppen des Wassers");
        suit(suits, "moonstone", four("moonstone"), "Moonstruck", "Mondsüchtig");
        suit(suits, "aquamarine", four("aquamarine"), "Deep Diver", "Tieftaucher");
        suit(suits, "dusk", "dusk_hood dusk_cloak dusk_leggings dusk_boots", "One with the Dusk", "Eins mit der Dämmerung");
        suit(suits, "emberwalker", four("emberwalker"), "Emberwalker", "Glutwandler");
        suit(suits, "voidwalker", four("voidwalker"), "Voidwalker", "Leerwandler");
        suit(suits, "starwalker", four("starwalker"), "Starwalker", "Sternwandler");
        suit(suits, "timewarden", four("timewarden"), "Warden of Time", "Wächter der Zeit");
        suit(suits, "listener", four("listener"), "All Ears", "Ganz Ohr");
        suit(suits, "dungeon_warden", four("dungeon_warden"), "Warden of the Dungeons", "Wächter der Dungeons");
        suit(suits, "creator", "creator_diadem creator_cuirass creator_kilt creator_greaves", "Clad Like the Creator", "Gerüstet wie der Schöpfer");

        Group gear = tab.group("shields_and_wings", icon("dragon_shield"), "Shields and Wings", "Schilde und Schwingen",
                "Own every shield, every pair of wings and every barding", "Besitze jeden Schild, jedes Paar Schwingen und jeden Rossharnisch");
        owns(gear, "gear", "shield steel_buckler tower_shield dragon_shield mirror_shield wyvernit_glider chain_barding steel_barding mithril_barding steel_dragon_armor "
                + "draconium_dragon_armor hood tabard cloak");
        trophy(gear, "fae_elytra", "moth_queen");
        trophy(gear, "star_wings", "asteria");
        trophy(gear, "glitch_wings", "anni_troll");
        trophy(gear, "iridia_wings", "iridia");
        trophy(gear, "creator_wings", "schrolli");
        trophy(gear, "creator_halo", "schrolli");
        trophy(gear, "creator_rings", "schrolli");
        trophy(gear, "world_orb", "schrolli");
        trophy(gear, "mystic_top_hat", "miss_mystik");
    }

    // =====================================================================================
    // Schmuck
    // =====================================================================================

    /** Je ein Eintrag für jedes Stück eines Platzes – die Beschreibung sagt, woher es kommt. */
    private static void jewels(Group group, AccessorySlot slot) {
        for (Accessory accessory : Accessory.values()) {
            if (accessory.slot() != slot) {
                continue;
            }
            Item item = AccessoryItems.get(accessory);
            SiteKind.World world = accessory.world();
            String origin = accessory.origin().name().toLowerCase(Locale.ROOT);
            Words description = world == null || accessory.origin() != io.github.sirschrolli.kingdomsatwar.accessory.AccessoryOrigin.FOUND
                    ? Words.pattern("jewel." + origin) : Words.pattern("jewel.found_in", (Supplier<Component>) where(world)::text);
            group.add("jewel_" + accessory.id(), () -> item, AdvancementType.TASK, Words.pattern("jewel.title", name(item)), description,
                    new Goal.Holds(List.of(item)));
        }
    }

    static Where where(SiteKind.World world) {
        return switch (world) {
            case OVERWORLD -> Where.OVERWORLD;
            case NETHER -> Where.NETHER;
            case END -> Where.END;
            case SHADOW -> Where.SHADOW;
            case VOID -> Where.VOID;
            case ABYSS -> Where.ABYSS;
            case URMEER -> Where.URMEER;
            case FAE -> Where.FAE;
        };
    }

    private static void jewels(Tab tab) {
        jewels(tab.group("rings", icon("strength_ring"), "A Ring for Every Finger", "Ein Ring für jeden Finger", "Collect every ring", "Sammle jeden Ring"),
                AccessorySlot.RING);
        jewels(tab.group("amulets", icon("heart_amulet"), "Close to the Heart", "Nah am Herzen", "Collect every amulet", "Sammle jedes Amulett"),
                AccessorySlot.NECKLACE);
        jewels(tab.group("bracelets", icon("force_bracelet"), "Up One's Sleeve", "Im Ärmel", "Collect every bracelet", "Sammle jeden Armreif"),
                AccessorySlot.BRACELET);
        jewels(tab.group("belts", icon("power_belt"), "Tighten Your Belt", "Den Gürtel enger schnallen", "Collect every belt", "Sammle jeden Gürtel"),
                AccessorySlot.BELT);
        Group worn = tab.group("adorned", icon("golden_helmet"), "Finely Adorned", "Fein herausgeputzt", "Master the art of wearing jewels",
                "Meistere die Kunst, Schmuck zu tragen");
        once(worn, "jewels_1", "gold_nugget", Meters.JEWELS_WORN, "A Touch of Gold", "Ein Hauch von Gold", "Wear a piece of jewellery", "Trage ein Schmuckstück");
        reach(worn, "jewels", "gold_nugget", Meters.JEWELS_WORN, "Wear %s pieces of jewellery at the same time", "Trage %s Schmuckstücke zugleich", 4, "Glittering",
                "Glitzernd", 7, "Jingling with Every Step", "Es klimpert bei jedem Schritt");
        reach(worn, "jewels_found", "jade_ring", Meters.JEWELS, "Collect %s different pieces of jewellery", "Sammle %s verschiedene Schmuckstücke", 10,
                "Magpie", "Diebische Elster", 40, "Jeweller", "Juwelier", 80, "Treasure Chamber", "Schatzkammer");
    }

    // =====================================================================================
    // Magie
    // =====================================================================================

    private static void enchanted(Group group, String enchantment, String icon, Where where) {
        ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key = ResourceKey.create(Registries.ENCHANTMENT, KingdomsAtWar.id(enchantment));
        group.add("enchanted_" + enchantment, icon(icon), AdvancementType.TASK,
                Words.pattern("enchanted.title", (Supplier<Component>) () -> Component.translatable("enchantment.kingdomsatwar." + enchantment)),
                Words.pattern("enchanted.description", (Supplier<Component>) where::text), new Goal.Enchanted(key));
    }

    private static void magic(Tab tab) {
        Group runes = tab.group("runes", icon("ansuz_rune_stone"), "Signs of Power", "Zeichen der Macht", "Collect every rune and every spell tablet",
                "Sammle jede Rune und jede Zaubertafel");
        owns(runes, "gear", "aetherit_staff");
        owns(runes, "rune", "blank_rune_stone thurisaz_rune_stone kenaz_rune_stone isa_rune_stone ansuz_rune_stone berkano_rune_stone uruz_rune_stone "
                + "ehwaz_rune_stone laguz_rune_stone");
        finds(runes, Where.TOWERS, "fire_spell_tablet ice_spell_tablet lightning_spell_tablet nature_spell_tablet earth_spell_tablet water_spell_tablet");
        Group spells = tab.group("enchantments", icon("enchanted_book"), "Old Words", "Alte Worte", "Hold every enchantment of the kingdoms in your hands",
                "Halte jede Verzauberung der Königreiche in Händen");
        enchanted(spells, "thunderstrike", "lightning_rod", Where.ENCHANTING);
        enchanted(spells, "venom", "spider_eye", Where.ENCHANTING);
        enchanted(spells, "vitality", "golden_apple", Where.ENCHANTING);
        enchanted(spells, "steadfast", "iron_boots", Where.ENCHANTING);
        enchanted(spells, "leaping", "rabbit_foot", Where.ENCHANTING);
        enchanted(spells, "owl_eye", "ender_eye", Where.ENCHANTING);
        enchanted(spells, "angler", "fishing_rod", Where.ENCHANTING);
        enchanted(spells, "armor_breaker", "iron_axe", Where.CASTLES);
        enchanted(spells, "volley", "arrow", Where.CASTLES);
        enchanted(spells, "lifesteal", "blood_vial", Where.CASTLES);
        enchanted(spells, "windstride", "feather", Where.TOWERS);
        enchanted(spells, "frostbite", "ice_chunk", Where.TOWERS);
        enchanted(spells, "dragonslayer", "draconium_sword", Where.HOARD);
        enchanted(spells, "dragonscale", "fire_dragon_scale", Where.HOARD);
        enchanted(spells, "trap_sense", "tripwire_hook", Where.DUNGEONS);
        enchanted(spells, "guardian_bane", "prismarine_shard", Where.DUNGEONS);
        enchanted(spells, "mirror_strike", "mirror_shard", Where.DUNGEONS);
        enchanted(spells, "grave_rest", "soul_lantern", Where.DUNGEONS);
        once(spells, "enchanting_1", "enchanting_table", Meter.stat(Stats.ENCHANT_ITEM), "A Little Magic", "Ein bisschen Magie", "Enchant an item",
                "Verzaubere einen Gegenstand");
        reach(spells, "enchanting", "enchanting_table", Meter.stat(Stats.ENCHANT_ITEM), "Enchant %s items", "Verzaubere %s Gegenstände", 25, "Scholar of Signs",
                "Schriftgelehrter", 100, "Archmage's Apprentice", "Lehrling der Erzmagier");
    }

    // =====================================================================================
    // Schätze
    // =====================================================================================

    private static void treasures(Tab tab) {
        Group relics = tab.group("relics", icon("totem_ember"), "Relics and Wonders", "Relikte und Wunder", "Own every totem and every apple of power",
                "Besitze jedes Totem und jeden Apfel der Macht");
        owns(relics, "relic", "totem_ember totem_frost totem_storm totem_stone totem_grove totem_tide totem_shadow totem_void totem_creator dragon_apple star_apple "
                + "shadow_apple immortal_apple");
        Group crowns = tab.group("crowns", icon("gemstone_crown"), "Heavy Is the Head", "Schwer ist das Haupt", "Collect crowns, keys and the treasures of old kings",
                "Sammle Kronen, Schlüssel und die Schätze alter Könige");
        finds(crowns, Where.CASTLES, "gemstone_crown");
        trophy(crowns, "shattered_crown", "shattered_king");
        trophy(crowns, "rift_key", "shattered_king");
        trophy(crowns, "quetzal_feather", "quetzara");
        trophy(crowns, "captain_ring", "bandit_captain");
        trophy(crowns, "raven_signet", "robber_knight");
        finds(crowns, Where.DIG, "crown_circlet crown_gem crown_lily crown_spike clay_tablet ancient_coin");
        finds(crowns, Where.DUNGEONS, "vault_key wind_key soul_chime return_scroll");
        finds(crowns, Where.OVERWORLD, "riddle_map mirror_shard glitch_shard");
        Group instruments = tab.group("instruments", icon("dragon_horn"), "Tools of a Traveller", "Werkzeug für unterwegs", "Own everything a traveller needs",
                "Besitze alles, was ein Reisender braucht");
        owns(instruments, "travel", "dragon_compass waystone_compass dragon_horn star_chart backpack large_backpack bandage shackles quintain surveyors_rod command_baton "
                + "glass_pipe");
        finds(instruments, Where.SEA, "tide_horn");
        finds(instruments, Where.DUNGEONS, "depth_compass");
    }

    // =====================================================================================
    // Handwerk
    // =====================================================================================

    private static void craft(Tab tab) {
        Group tools = tab.group("tools", icon("mithril_pickaxe"), "The Right Tool", "Das richtige Werkzeug", "Own every tool", "Besitze jedes Werkzeug");
        owns(tools, "tool", "steel_pickaxe steel_shovel steel_hoe mithril_pickaxe mithril_shovel mithril_hoe abyssite_pickaxe abyssite_shovel abyssite_hoe "
                + "nightsteel_pickaxe nightsteel_shovel nightsteel_hoe ember_pickaxe vein_breaker ore_seeker");
        Group siege = tab.group("siege", icon("trebuchet"), "Engines of War", "Kriegsmaschinen", "Build every siege engine", "Baue jede Belagerungsmaschine");
        owns(siege, "engine", "battering_ram ballista ballista_bolt catapult trebuchet siege_stone siege_tower wagon");
        Group smith = tab.group("masterhand", icon("anvil"), "Master Hands", "Meisterhand", "Become a master of every craft", "Werde Meister in jedem Handwerk");
        reach(smith, "forged", "iron_sword", Meter.tally("kingdoms/forge"), "Forge %s pieces at the smithing anvil", "Schmiede %s Stücke am Schmiedeamboss", 5,
                "Striker", "Zuschläger", 25, "Journeyman Smith", "Schmiedegeselle", 100, "Master Smith", "Schmiedemeister");
        reach(smith, "masterworks", "diamond_sword", Meter.tally("kingdoms/masterwork"), "Forge %s masterworks", "Schmiede %s Meisterstücke", 5, "Steady Hand",
                "Ruhige Hand", 25, "Famous Smith", "Berühmter Schmied");
        reach(smith, "runes_set", "blank_rune_stone", Meter.tally("kingdoms/runes"), "Set %s runes", "Setze %s Runen", 5, "Rune Carver", "Runenritzer", 25,
                "Rune Master", "Runenmeister");
        reach(smith, "tailored", "white_wool", Meter.tally("kingdoms/tailor"), "Tailor %s pieces at the tailor's table", "Schneidere %s Stücke am Schneidertisch", 5,
                "Needle and Thread", "Nadel und Faden", 25, "Court Tailor", "Hofschneider");
        reach(smith, "windows", "glass_pane", Meter.tally("kingdoms/glassblower"), "Blow %s stained glass windows", "Blase %s Buntglasfenster", 10,
                "Colourful Breath", "Bunter Atem", 50, "Cathedral Glazier", "Dombauglaser");
        reach(smith, "tools_used_up", "stick", Meters.BROKEN, "Wear out %s tools or weapons", "Verbrauche %s Werkzeuge oder Waffen", 10, "Used to the Last",
                "Bis zum Letzten benutzt", 100, "Scrap Dealer", "Schrotthändler");
        smith.goal("full_kit", icon("lodestone"), GRANTED, "Fully Equipped", "Voll ausgerüstet",
                "Wear armour, a weapon, a shield and at least four pieces of jewellery at once",
                "Trage Rüstung, Waffe, Schild und mindestens vier Schmuckstücke zugleich");
    }
}
