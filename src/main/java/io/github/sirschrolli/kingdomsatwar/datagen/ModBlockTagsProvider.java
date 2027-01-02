package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagAppender;
import net.minecraft.tags.BlockItemTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Block-Tags: Werkzeug zum Abbauen, benötigte Werkzeugstufe, Treppen/Stufen/Mauern, Erze usw.
 */
public class ModBlockTagsProvider extends BlockTagsProvider {
    private static final java.util.List<TagKey<Block>> ORE_TAGS = java.util.List.of(
            ModTags.Blocks.ORES_CARBON, ModTags.Blocks.ORES_GEMSTONE, ModTags.Blocks.ORES_KONTERIT,
            ModTags.Blocks.ORES_AETHERIT, ModTags.Blocks.ORES_DRACONIUM, ModTags.Blocks.ORES_WYVERNIT);

    public ModBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, lookupProvider, KingdomsAtWar.MODID);
    }

    @Override
    protected void addTags(HolderLookup.Provider registries) {
        motionBlocking();
        seaWoods();
        // --- Baublöcke ---
        for (BuildingSet set : ModBlocks.BUILDING_SETS) {
            TagKey<Block> tool = set.tool() == BuildingSet.Tool.AXE ? BlockTags.MINEABLE_WITH_AXE : BlockTags.MINEABLE_WITH_PICKAXE;
            set.all().forEach(block -> add(tool, block));
            add(BlockItemTags.STAIRS.block(), set.stairs());
            add(BlockItemTags.SLABS.block(), set.slab());
            if (set.wall() != null) {
                add(BlockItemTags.WALLS.block(), set.wall());
            }
        }
        ModBlocks.COPPER_ROOF.all().forEach(block -> add(BlockTags.NEEDS_STONE_TOOL, block));
        add(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.STONE_PILLAR);
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Honour.GUARDIAN_STATUE);
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Honour.MEMORIAL_TABLET);
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Honour.FIRE_BOWL);
        add(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.WAYSTONE);
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.DEEP_SEA_LANTERN);
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.VENT_ROCK);
        // die Spiegelwelt (3.2.2): Spiegelglas; die Spiegel selbst lassen sich erst abbauen, wenn sie einen Sprung haben – und
        // kein Drache, kein Wither zerbricht sie vorher
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Mirrors.MIRROR_GLASS,
                io.github.sirschrolli.kingdomsatwar.registry.Mirrors.ANCIENT_MIRROR, io.github.sirschrolli.kingdomsatwar.registry.Mirrors.RETURN_MIRROR);
        add(BlockTags.DRAGON_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.Mirrors.ANCIENT_MIRROR,
                io.github.sirschrolli.kingdomsatwar.registry.Mirrors.RETURN_MIRROR);
        add(BlockTags.WITHER_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.Mirrors.ANCIENT_MIRROR,
                io.github.sirschrolli.kingdomsatwar.registry.Mirrors.RETURN_MIRROR);
        // Geheimgänge (3.2.3): Steine mit der Spitzhacke, Regale mit der Axt
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_STONE_BRICKS,
                io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_MOSSY_STONE_BRICKS,
                io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_DEEPSLATE_BRICKS, io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_BRICKS,
                io.github.sirschrolli.kingdomsatwar.registry.Secrets.STEP_STONE, io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_STEP,
                io.github.sirschrolli.kingdomsatwar.registry.Secrets.CANDLE_SCONCE, io.github.sirschrolli.kingdomsatwar.registry.Secrets.TORCH_SCONCE);
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_SHELF,
                io.github.sirschrolli.kingdomsatwar.registry.Secrets.LOOSE_BOOK);
        // Kerker (3.2.4): Pult und Pritsche sind aus Holz
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Jails.JAIL_LEDGER,
                io.github.sirschrolli.kingdomsatwar.registry.Jails.PRISON_BUNK);
        // die Herberge (3.2.6): das Gästebuch ist aus Holz
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Inns.INN_REGISTER);
        // das Urmeer (0.89)
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.CHISELED_TIDE_STONE);
        add(BlockTags.PORTALS, io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.TIDE_GATE);
        add(BlockTags.DRAGON_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.TIDE_GATE);
        add(BlockTags.WITHER_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.TIDE_GATE);
        // der Grund des tiefen Urmeers (2.0)
        DeepBlocks.rocks().forEach(rock -> add(BlockTags.MINEABLE_WITH_PICKAXE, rock));
        add(BlockTags.MINEABLE_WITH_SHOVEL, DeepBlocks.BONE_SAND, DeepBlocks.LANTERN_SILT);
        add(BlockTags.NEEDS_IRON_TOOL, DeepBlocks.DEEP_AQUAMARINE_ORE, DeepBlocks.DEEP_SEA_SILVER_ORE);
        add(ModTags.Blocks.ORES_AQUAMARINE, DeepBlocks.DEEP_AQUAMARINE_ORE);
        add(ModTags.Blocks.ORES_SEA_SILVER, DeepBlocks.DEEP_SEA_SILVER_ORE);
        add(BlockItemTags.SAND.block(), DeepBlocks.BONE_SAND);
        add(BlockItemTags.SMELTS_TO_GLASS.block(), DeepBlocks.BONE_SAND);
        add(BlockTags.CRYSTAL_SOUND_BLOCKS, DeepBlocks.DEEP_CRYSTAL);
        tag(ModTags.Blocks.NATURAL_GROUND).add(DeepBlocks.PRESSURE_STONE.base().key(), DeepBlocks.BONE_SAND.key(), DeepBlocks.LANTERN_SILT.key(),
                DeepBlocks.DEEP_CRYSTAL.key());
        // Gezeitenstein bewusst nicht als natürlicher Fels der Oberwelt: sonst würfelten die Erzadern (Granit, Kies, Erde …) die
        // Säulen des Versunkenen Tempels durcheinander
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.SULFUR_CRUST);
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.HYDROTHERMAL_VENT);
        add(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.HEART_CRYSTAL_FORMATION);
        add(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.MANA_CRYSTAL_FORMATION);
        add(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.GOLD_LEAF_BLOCK);
        add(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.MAGIC_TABLE);
        add(BlockTags.MINEABLE_WITH_AXE, ModBlocks.TIMBER_BEAM, ModBlocks.TIMBER_FRAME,
                ModBlocks.TIMBER_FRAME_DIAGONAL, ModBlocks.TIMBER_FRAME_CROSS, ModBlocks.DARK_TIMBER_FRAME, ModBlocks.DARK_TIMBER_FRAME_DIAGONAL,
                ModBlocks.DARK_TIMBER_FRAME_CROSS, ModBlocks.TOWN_BANNER);
        // das Stadtbanner überlebt Drachen und Wither (die Siedlung hängt an ihm)
        add(BlockTags.DRAGON_IMMUNE, ModBlocks.TOWN_BANNER);
        add(BlockTags.WITHER_IMMUNE, ModBlocks.TOWN_BANNER);
        // Belagerungswaffen zerschlagen weder Stadtbanner noch Siegelkreis, Tore der Welten oder Bannsiegel
        this.tag(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Blocks.SIEGE_PROOF).addTag(BlockTags.WITHER_IMMUNE);
        add(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Blocks.SIEGE_PROOF, ModBlocks.TOWN_BANNER, ModBlocks.SEAL_SOCKET,
                ModBlocks.SEAL_PLATE, ModBlocks.SHADOW_PORTAL, ModBlocks.DRAGON_LAIR_CORE, ModBlocks.SHADOW_THRONE_CORE, ModBlocks.ARCANE_BARRIER);

        // --- Aschelande ---
        add(BlockTags.MINEABLE_WITH_SHOVEL, ModBlocks.ASH_BLOCK, ModBlocks.ASH_LAYER, ModBlocks.CINDER_SOIL);
        add(BlockTags.MINEABLE_WITH_SHOVEL, io.github.sirschrolli.kingdomsatwar.registry.Volcanic.FRESH_ASH);   // seit 3.7.1: die frische Asche
        // seit 3.7.4: der Waldbrand – das Waldfeuer ist Feuer (Tiere meiden es, Wasserflaschen löschen es), der Brandboden ist Erde
        add(BlockTags.FIRE, io.github.sirschrolli.kingdomsatwar.registry.Wildfire.WILDFIRE);
        add(BlockTags.DIRT, io.github.sirschrolli.kingdomsatwar.registry.Wildfire.BURNT_SOIL);
        add(BlockTags.MINEABLE_WITH_SHOVEL, io.github.sirschrolli.kingdomsatwar.registry.Wildfire.BURNT_SOIL);
        wildfire();
        add(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.GLOWING_VOLCANIC_ROCK, ModBlocks.EMBER_VENT);
        add(BlockTags.MINEABLE_WITH_AXE, ModBlocks.CHARRED_LOG);
        add(BlockTags.LOGS, ModBlocks.CHARRED_LOG);
        add(net.minecraft.tags.BlockItemTags.LOGS_THAT_BURN.block(), ModBlocks.CHARRED_LOG);
        // Bretter der eigenen Hölzer: wie Vanilla-Bretter für Stöcke, Werkbank, Truhe & Co.
        add(BlockItemTags.PLANKS.block(), ModBlocks.ANCIENT_PLANKS.base(), ModBlocks.CHARRED_PLANKS.base());
        add(BlockItemTags.WOODEN_STAIRS.block(), ModBlocks.ANCIENT_PLANKS.stairs(), ModBlocks.CHARRED_PLANKS.stairs());
        add(BlockItemTags.WOODEN_SLABS.block(), ModBlocks.ANCIENT_PLANKS.slab(), ModBlocks.CHARRED_PLANKS.slab());
        add(BlockTags.SUPPORTS_VEGETATION, ModBlocks.CINDER_SOIL);
        add(BlockTags.SUPPORTS_DRY_VEGETATION, ModBlocks.CINDER_SOIL);
        add(BlockTags.INFINIBURN_OVERWORLD, ModBlocks.GLOWING_VOLCANIC_ROCK, ModBlocks.EMBER_VENT);
        add(BlockTags.DRAGON_IMMUNE, ModBlocks.DRAGON_LAIR_CORE, io.github.sirschrolli.kingdomsatwar.registry.DragonWilds.WILD_LAIR_CORE);
        add(BlockTags.WITHER_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.DragonWilds.WILD_LAIR_CORE);
        add(BlockTags.MINEABLE_WITH_SHOVEL, io.github.sirschrolli.kingdomsatwar.registry.DragonWilds.COIN_PILE);
        add(BlockTags.WITHER_IMMUNE, ModBlocks.DRAGON_LAIR_CORE);
        add(BlockTags.DRAGON_IMMUNE, ModBlocks.SHADOW_THRONE_CORE);
        add(BlockTags.WITHER_IMMUNE, ModBlocks.SHADOW_THRONE_CORE);

        // --- Frostkessel ---
        add(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.FROST_CRYSTAL, ModBlocks.GLACIER_ICE, ModBlocks.ICICLE);
        add(BlockTags.MINEABLE_WITH_SHOVEL, ModBlocks.FROZEN_SOIL);
        add(BlockTags.ICE, ModBlocks.GLACIER_ICE);
        add(BlockTags.SUPPORTS_VEGETATION, ModBlocks.FROZEN_SOIL);

        // --- Uralter Hain ---
        add(BlockTags.MINEABLE_WITH_AXE, ModBlocks.ANCIENT_LOG, ModBlocks.GNARLED_ROOTS);
        add(BlockTags.LOGS, ModBlocks.ANCIENT_LOG);
        add(net.minecraft.tags.BlockItemTags.LOGS_THAT_BURN.block(), ModBlocks.ANCIENT_LOG);
        add(BlockTags.OVERWORLD_NATURAL_LOGS, ModBlocks.ANCIENT_LOG);
        add(BlockTags.LEAVES, ModBlocks.ANCIENT_LEAVES);
        add(BlockTags.MINEABLE_WITH_HOE, ModBlocks.ANCIENT_LEAVES, ModBlocks.GLOWING_MOSS);
        add(BlockTags.SWORD_EFFICIENT, ModBlocks.ANCIENT_LEAVES, ModBlocks.BRAMBLE, ModBlocks.GLOWCAP);
        // Spinnweben, die eine Klinge zerschneidet (seit 1.0 Beta 5)
        tag(ModTags.Blocks.WEBS).add(vanilla(net.minecraft.world.level.block.Blocks.COBWEB),
                io.github.sirschrolli.kingdomsatwar.registry.StarWeaver.STAR_WEB.key());
        add(BlockTags.SUPPORTS_VEGETATION, ModBlocks.GLOWING_MOSS);
        add(BlockTags.MOSS_BLOCKS, ModBlocks.GLOWING_MOSS);

        // --- Zerklüftete Weiten ---
        add(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.AMBER_CRYSTAL, ModBlocks.AMBER_CLUSTER, ModBlocks.RIFT_STONE,
                ModBlocks.CHARGED_STORMSTONE, ModBlocks.FULGURITE, ModBlocks.STORM_CRYSTAL, ModBlocks.NACRE_BLOCK);
        add(BlockTags.MINEABLE_WITH_SHOVEL, ModBlocks.ABYSSAL_SAND);
        add(BlockTags.MINEABLE_WITH_SHOVEL, ModBlocks.RUBBLE);

        // --- Eigene Oberwelt-Biome ---
        add(BlockTags.MINEABLE_WITH_SHOVEL, ModBlocks.PEAT);
        add(BlockTags.SWORD_EFFICIENT, ModBlocks.REEDS);
        // Schlacke, Frosterde und Torf sind Erde: Pflanzen wachsen darauf, Bäume ersetzen sie nicht durch Erde
        add(BlockTags.DIRT, ModBlocks.CINDER_SOIL, ModBlocks.FROZEN_SOIL, ModBlocks.PEAT);
        add(BlockTags.SUPPORTS_DRY_VEGETATION, ModBlocks.ASH_BLOCK);
        // Vulkangestein, Reifstein, Schiefer und Sturmstein sind gewachsener Fels wie Stein
        tag(BlockTags.BASE_STONE_OVERWORLD).add(ModBlocks.VOLCANIC_ROCK.base().key(), ModBlocks.RIME_STONE.base().key(),
                ModBlocks.SHALE.base().key(), ModBlocks.STORMSTONE.base().key());
        // natürlicher Boden: darauf dürfen Bäume, Felsen und Kristalle der eigenen Biome stehen
        tag(ModTags.Blocks.NATURAL_GROUND)
                .add(ModBlocks.VOLCANIC_ROCK.base().key(), ModBlocks.RIME_STONE.base().key(), ModBlocks.SHALE.base().key(),
                        ModBlocks.STORMSTONE.base().key(), ModBlocks.ABYSSAL_STONE.base().key())
                .add(ModBlocks.GLOWING_VOLCANIC_ROCK.key(), ModBlocks.CINDER_SOIL.key(), ModBlocks.ASH_BLOCK.key(), ModBlocks.FROZEN_SOIL.key(),
                        ModBlocks.GLACIER_ICE.key(), ModBlocks.RUBBLE.key(), ModBlocks.CHARGED_STORMSTONE.key(), ModBlocks.ABYSSAL_SAND.key(),
                        ModBlocks.NACRE_BLOCK.key(), ModBlocks.PEAT.key())
                .add(net.minecraft.world.level.block.Blocks.DRIPSTONE_BLOCK.builtInRegistryHolder().key(),
                        net.minecraft.world.level.block.Blocks.BASALT.builtInRegistryHolder().key(),
                        net.minecraft.world.level.block.Blocks.BLACKSTONE.builtInRegistryHolder().key());

        // --- Siegelkreis ---
        add(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.CRACKED_SEALSTONE_BRICKS, ModBlocks.MOSSY_SEALSTONE_BRICKS,
                ModBlocks.POLISHED_SEALSTONE, ModBlocks.CHISELED_SEALSTONE);
        add(BlockTags.DRAGON_IMMUNE, ModBlocks.SEAL_MONOLITH, ModBlocks.SEAL_RUNE, ModBlocks.SEAL_INLAY, ModBlocks.SEAL_SOCKET,
                ModBlocks.SEAL_PLATE, ModBlocks.SHADOW_PORTAL);
        add(BlockTags.WITHER_IMMUNE, ModBlocks.SEAL_MONOLITH, ModBlocks.SEAL_RUNE, ModBlocks.SEAL_INLAY, ModBlocks.SEAL_SOCKET,
                ModBlocks.SEAL_PLATE, ModBlocks.SHADOW_PORTAL);

        // --- Schattenwelt ---
        add(BlockTags.MINEABLE_WITH_PICKAXE, ShadowBlocks.CRACKED_SHADOW_STONE_BRICKS, ShadowBlocks.CHISELED_SHADOW_STONE,
                ShadowBlocks.DEEP_SHADOW_STONE, ShadowBlocks.NIGHT_CRYSTAL, ShadowBlocks.NIGHT_CRYSTAL_CLUSTER);
        add(BlockTags.MINEABLE_WITH_SHOVEL, ShadowBlocks.SHADOW_SOIL, ShadowBlocks.SHADOW_GRASS, ShadowBlocks.SHADOW_SAND,
                ShadowBlocks.ASH_SNOW_BLOCK, ShadowBlocks.ASH_SNOW);
        add(BlockTags.MINEABLE_WITH_AXE, ShadowBlocks.SHADOW_LOG, ShadowBlocks.SHADOW_WOOD, ShadowBlocks.STRIPPED_SHADOW_LOG,
                ShadowBlocks.STRIPPED_SHADOW_WOOD, ShadowBlocks.SHADOW_DOOR, ShadowBlocks.SHADOW_TRAPDOOR, ShadowBlocks.SHADOW_FENCE,
                ShadowBlocks.SHADOW_FENCE_GATE);
        add(BlockItemTags.WOODEN_DOORS.block(), ShadowBlocks.SHADOW_DOOR);
        add(BlockItemTags.WOODEN_TRAPDOORS.block(), ShadowBlocks.SHADOW_TRAPDOOR);
        add(BlockItemTags.WOODEN_FENCES.block(), ShadowBlocks.SHADOW_FENCE);
        add(BlockItemTags.FENCE_GATES.block(), ShadowBlocks.SHADOW_FENCE_GATE);
        add(BlockTags.MINEABLE_WITH_SHOVEL, ShadowBlocks.SHADOW_FARMLAND, ShadowBlocks.SHADOW_PATH);
        add(BlockTags.SUPPORTS_CROPS, ShadowBlocks.SHADOW_FARMLAND);
        add(BlockTags.CROPS, ShadowBlocks.DUSKGRAIN);
        add(BlockTags.MAINTAINS_FARMLAND, ShadowBlocks.DUSKGRAIN);
        add(BlockTags.MINEABLE_WITH_HOE, ShadowBlocks.SHADOW_LEAVES, ShadowBlocks.GLIMMER_MOSS);
        add(BlockTags.SWORD_EFFICIENT, ShadowBlocks.SHADOW_LEAVES, ShadowBlocks.SHADOW_SPROUTS, ShadowBlocks.PALE_GRASS,
                ShadowBlocks.GHOSTCAP, ShadowBlocks.MOON_FERN, ShadowBlocks.STAR_BLOSSOM, ShadowBlocks.SOUL_REEDS);
        add(ModTags.Blocks.SHADOW_LOGS, ShadowBlocks.SHADOW_LOG, ShadowBlocks.SHADOW_WOOD, ShadowBlocks.STRIPPED_SHADOW_LOG,
                ShadowBlocks.STRIPPED_SHADOW_WOOD);
        tag(BlockItemTags.LOGS_THAT_BURN.block()).addTag(ModTags.Blocks.SHADOW_LOGS);
        tag(BlockTags.LOGS).addTag(ModTags.Blocks.SHADOW_LOGS);
        add(BlockItemTags.PLANKS.block(), ShadowBlocks.SHADOW_PLANKS.base());
        add(BlockItemTags.WOODEN_STAIRS.block(), ShadowBlocks.SHADOW_PLANKS.stairs());
        add(BlockItemTags.WOODEN_SLABS.block(), ShadowBlocks.SHADOW_PLANKS.slab());
        add(BlockTags.LEAVES, ShadowBlocks.SHADOW_LEAVES);
        add(BlockItemTags.DIRT.block(), ShadowBlocks.SHADOW_SOIL, ShadowBlocks.SHADOW_GRASS);
        add(BlockItemTags.SAND.block(), ShadowBlocks.SHADOW_SAND, ModBlocks.ABYSSAL_SAND);
        add(BlockItemTags.SMELTS_TO_GLASS.block(), ShadowBlocks.SHADOW_SAND, ModBlocks.ABYSSAL_SAND);
        for (io.github.sirschrolli.kingdomsatwar.registry.StoneChains.Chain chain : io.github.sirschrolli.kingdomsatwar.registry.StoneChains.all()) {
            add(Tags.BlockItems.COBBLESTONES.block(), chain.cobble().base());
            add(ModTags.Blocks.COBBLED_STONES, chain.cobble().base());
        }
        add(BlockItemTags.MOSS_BLOCKS.block(), ShadowBlocks.GLIMMER_MOSS);
        add(BlockTags.SUPPORTS_VEGETATION, ShadowBlocks.SHADOW_SOIL, ShadowBlocks.SHADOW_GRASS, ShadowBlocks.GLIMMER_MOSS);

        // Die Leere
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.CRACKED_VOID_STONE_BRICKS,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.CHISELED_VOID_STONE,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.ASTRAL_PILLAR,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.CHISELED_ASTRAL_MARBLE,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_MOSS,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_CRYSTAL,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_CRYSTAL_CLUSTER,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.CRYSTAL_FOLIAGE);
        add(BlockTags.MINEABLE_WITH_SHOVEL, io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.STARDUST);
        add(BlockTags.SUPPORTS_VEGETATION, io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_MOSS,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.STARDUST);
        add(BlockTags.SWORD_EFFICIENT, io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_BLOOM,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.CRYSTAL_FOLIAGE);
        add(BlockTags.SMALL_FLOWERS, io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_BLOOM);
        add(BlockTags.CLIMBABLE, io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.STAR_VINES,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.STAR_VINES_PLANT);
        add(BlockTags.PORTALS, io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_RIFT,
                io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.ABYSS_RIFT);
        add(BlockTags.DRAGON_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_RIFT,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.THRONE_SEAL, io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.ABYSS_RIFT,
                io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.SEAL_SHARD, io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.HOARD_SEAL);
        add(BlockTags.WITHER_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_RIFT,
                io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.THRONE_SEAL, io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.ABYSS_RIFT,
                io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.SEAL_SHARD, io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.HOARD_SEAL);
        // Der Abgrund
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.CRACKED_CHAOS_STONE_BRICKS,
                io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.CHISELED_CHAOS_STONE,
                io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.WORLD_SEAM,
                io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.FLOAT_CRYSTAL,
                io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.LIFT_CRYSTAL,
                io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.WORLD_EATER_TROPHY);
        add(BlockTags.NEEDS_IRON_TOOL, io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.WORLD_SEAM);
        add(BlockTags.ANIMALS_SPAWNABLE_ON, ShadowBlocks.SHADOW_GRASS, ShadowBlocks.GLIMMER_MOSS);
        add(BlockTags.SUPPORTS_DRY_VEGETATION, ShadowBlocks.SHADOW_SAND, ShadowBlocks.SHADOW_SOIL, ShadowBlocks.ASH_SNOW_BLOCK);
        add(BlockTags.REPLACEABLE_BY_TREES, ShadowBlocks.SHADOW_SPROUTS, ShadowBlocks.PALE_GRASS, ShadowBlocks.MOON_FERN);
        add(BlockTags.REPLACEABLE_BY_MUSHROOMS, ShadowBlocks.SHADOW_SPROUTS, ShadowBlocks.PALE_GRASS);
        add(BlockTags.ENDERMAN_HOLDABLE, ShadowBlocks.SHADOW_SOIL, ShadowBlocks.SHADOW_GRASS, ShadowBlocks.SHADOW_SAND,
                ShadowBlocks.GHOSTCAP);
        add(BlockTags.CRYSTAL_SOUND_BLOCKS, ShadowBlocks.NIGHT_CRYSTAL);
        add(BlockTags.VIBRATION_RESONATORS, ShadowBlocks.NIGHT_CRYSTAL);
        tag(ModTags.Blocks.SHADOW_STONE_ORE_REPLACEABLES).add(ShadowBlocks.SHADOW_STONE.base().key());
        tag(ModTags.Blocks.DEEP_SHADOW_STONE_ORE_REPLACEABLES).add(ShadowBlocks.DEEP_SHADOW_STONE.key());
        add(BlockTags.BASE_STONE_OVERWORLD, ShadowBlocks.DEEP_SHADOW_STONE);
        // Schätze der Schattenwelt
        add(BlockTags.MINEABLE_WITH_PICKAXE, ShadowBlocks.MOONSILVER_ORE, ShadowBlocks.DEEP_MOONSILVER_ORE, ShadowBlocks.NIGHTSTEEL_ORE,
                ShadowBlocks.DEEP_NIGHTSTEEL_ORE, ShadowBlocks.SOUL_CRYSTAL_ORE, ShadowBlocks.ABYSSITE_ORE, ShadowBlocks.MOONSILVER_BLOCK,
                ShadowBlocks.NIGHTSTEEL_BLOCK, ShadowBlocks.SOUL_CRYSTAL_BLOCK, ShadowBlocks.ABYSSITE_BLOCK, ShadowBlocks.MOON_LANTERN);
        add(BlockTags.NEEDS_STONE_TOOL, ShadowBlocks.MOONSILVER_ORE, ShadowBlocks.DEEP_MOONSILVER_ORE, ShadowBlocks.MOONSILVER_BLOCK);
        add(BlockTags.NEEDS_IRON_TOOL, ShadowBlocks.NIGHTSTEEL_ORE, ShadowBlocks.DEEP_NIGHTSTEEL_ORE, ShadowBlocks.SOUL_CRYSTAL_ORE,
                ShadowBlocks.SOUL_CRYSTAL_BLOCK);
        add(BlockTags.NEEDS_DIAMOND_TOOL, ShadowBlocks.ABYSSITE_ORE, ShadowBlocks.NIGHTSTEEL_BLOCK, ShadowBlocks.ABYSSITE_BLOCK);
        add(ModTags.Blocks.ORES_MOONSILVER, ShadowBlocks.MOONSILVER_ORE, ShadowBlocks.DEEP_MOONSILVER_ORE);
        add(ModTags.Blocks.ORES_NIGHTSTEEL, ShadowBlocks.NIGHTSTEEL_ORE, ShadowBlocks.DEEP_NIGHTSTEEL_ORE);
        add(ModTags.Blocks.ORES_SOUL_CRYSTAL, ShadowBlocks.SOUL_CRYSTAL_ORE);
        add(ModTags.Blocks.ORES_ABYSSITE, ShadowBlocks.ABYSSITE_ORE);
        for (TagKey<Block> oreTag : List.of(ModTags.Blocks.ORES_MOONSILVER, ModTags.Blocks.ORES_NIGHTSTEEL, ModTags.Blocks.ORES_SOUL_CRYSTAL,
                ModTags.Blocks.ORES_ABYSSITE)) {
            tag(Tags.BlockItems.ORES.block()).addTag(oreTag);
            tag(BlockItemTags.ORES.block()).addTag(oreTag);
        }
        add(ModTags.Blocks.STORAGE_BLOCKS_MOONSILVER, ShadowBlocks.MOONSILVER_BLOCK);
        add(ModTags.Blocks.STORAGE_BLOCKS_NIGHTSTEEL, ShadowBlocks.NIGHTSTEEL_BLOCK);
        add(ModTags.Blocks.STORAGE_BLOCKS_SOUL_CRYSTAL, ShadowBlocks.SOUL_CRYSTAL_BLOCK);
        add(ModTags.Blocks.STORAGE_BLOCKS_ABYSSITE, ShadowBlocks.ABYSSITE_BLOCK);
        tag(Tags.BlockItems.STORAGE_BLOCKS.block()).addTag(ModTags.Blocks.STORAGE_BLOCKS_MOONSILVER)
                .addTag(ModTags.Blocks.STORAGE_BLOCKS_NIGHTSTEEL).addTag(ModTags.Blocks.STORAGE_BLOCKS_SOUL_CRYSTAL)
                .addTag(ModTags.Blocks.STORAGE_BLOCKS_ABYSSITE);
        add(BlockTags.BEACON_BASE_BLOCKS, ShadowBlocks.MOONSILVER_BLOCK, ShadowBlocks.NIGHTSTEEL_BLOCK, ShadowBlocks.ABYSSITE_BLOCK);
        add(BlockTags.DRAGON_IMMUNE, ShadowBlocks.ABYSSITE_ORE, ShadowBlocks.ABYSSITE_BLOCK);
        add(BlockTags.WITHER_IMMUNE, ShadowBlocks.ABYSSITE_ORE, ShadowBlocks.ABYSSITE_BLOCK);
        add(BlockItemTags.SAPLINGS.block(), ShadowBlocks.SHADOW_SAPLING);
        add(BlockTags.FLOWER_POTS, ShadowBlocks.POTTED_SHADOW_SAPLING);
        add(BlockItemTags.LANTERNS.block(), ShadowBlocks.MOON_LANTERN);
        add(BlockTags.CLIMBABLE, ShadowBlocks.GLIMMER_VINES, ShadowBlocks.GLIMMER_VINES_PLANT);
        add(BlockTags.SWORD_EFFICIENT, ShadowBlocks.SOUL_BERRY_BUSH, ShadowBlocks.GLIMMER_VINES, ShadowBlocks.GLIMMER_VINES_PLANT);
        add(BlockTags.BEE_GROWABLES, ShadowBlocks.DUSKGRAIN, ShadowBlocks.SOUL_BERRY_BUSH);
        // die Feldfrüchte der Welten (2.0)
        add(BlockTags.CROPS, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.RICE_PLANT, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SHADOW_TUBERS);
        add(BlockTags.MAINTAINS_FARMLAND, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.RICE_PLANT,
                io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SHADOW_TUBERS);
        add(BlockTags.BEE_GROWABLES, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.RICE_PLANT, io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SHADOW_TUBERS,
                io.github.sirschrolli.kingdomsatwar.registry.Cuisine.EMBER_PEPPERS);
        for (var bush : io.github.sirschrolli.kingdomsatwar.registry.Cuisine.bushes()) {
            add(BlockTags.BEE_GROWABLES, bush);
            add(BlockTags.SWORD_EFFICIENT, bush);
        }
        tag(BlockTags.BASE_STONE_OVERWORLD).add(ShadowBlocks.SHADOW_STONE.base().key());

        // --- Das Feenreich ---
        add(BlockTags.MINEABLE_WITH_PICKAXE, FaeBlocks.MOSSY_FAESTONE_BRICKS, FaeBlocks.CHISELED_MOONSTONE, FaeBlocks.MOONSTONE_ORE,
                FaeBlocks.MOONSTONE_BLOCK);
        add(BlockTags.NEEDS_IRON_TOOL, FaeBlocks.MOONSTONE_ORE, FaeBlocks.MOONSTONE_BLOCK);
        add(ModTags.Blocks.ORES_MOONSTONE, FaeBlocks.MOONSTONE_ORE);
        tag(Tags.BlockItems.ORES.block()).addTag(ModTags.Blocks.ORES_MOONSTONE);
        tag(BlockItemTags.ORES.block()).addTag(ModTags.Blocks.ORES_MOONSTONE);
        add(ModTags.Blocks.STORAGE_BLOCKS_MOONSTONE, FaeBlocks.MOONSTONE_BLOCK);
        tag(Tags.BlockItems.STORAGE_BLOCKS.block()).addTag(ModTags.Blocks.STORAGE_BLOCKS_MOONSTONE);
        add(BlockTags.CRYSTAL_SOUND_BLOCKS, FaeBlocks.MOONSTONE_BLOCK);
        // --- Aquamarin (0.97) ---
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE_ORE, io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE_BLOCK);
        add(BlockTags.NEEDS_IRON_TOOL, io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE_ORE, io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE_BLOCK);
        add(ModTags.Blocks.ORES_AQUAMARINE, io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE_ORE);
        tag(Tags.BlockItems.ORES.block()).addTag(ModTags.Blocks.ORES_AQUAMARINE);
        tag(BlockItemTags.ORES.block()).addTag(ModTags.Blocks.ORES_AQUAMARINE);
        add(ModTags.Blocks.STORAGE_BLOCKS_AQUAMARINE, io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE_BLOCK);
        tag(Tags.BlockItems.STORAGE_BLOCKS.block()).addTag(ModTags.Blocks.STORAGE_BLOCKS_AQUAMARINE);
        add(BlockTags.CRYSTAL_SOUND_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.SeaGear.AQUAMARINE_BLOCK);
        // Dämmerquarz (0.98)
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ_ORE, io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DEEP_DUSK_QUARTZ_ORE, io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ_BLOCK);
        add(BlockTags.NEEDS_IRON_TOOL, io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ_ORE, io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DEEP_DUSK_QUARTZ_ORE, io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ_BLOCK);
        add(ModTags.Blocks.ORES_DUSK_QUARTZ, io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ_ORE, io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DEEP_DUSK_QUARTZ_ORE);
        tag(Tags.BlockItems.ORES.block()).addTag(ModTags.Blocks.ORES_DUSK_QUARTZ);
        tag(BlockItemTags.ORES.block()).addTag(ModTags.Blocks.ORES_DUSK_QUARTZ);
        add(ModTags.Blocks.STORAGE_BLOCKS_DUSK_QUARTZ, io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ_BLOCK);
        tag(Tags.BlockItems.STORAGE_BLOCKS.block()).addTag(ModTags.Blocks.STORAGE_BLOCKS_DUSK_QUARTZ);
        add(BlockTags.CRYSTAL_SOUND_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.ShadowGear.DUSK_QUARTZ_BLOCK);
        // Himmelseisen (0.99)
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_ORE, io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_BLOCK);
        add(BlockTags.NEEDS_DIAMOND_TOOL, io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_ORE, io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_BLOCK);
        add(ModTags.Blocks.ORES_SKY_IRON, io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_ORE);
        tag(Tags.BlockItems.ORES.block()).addTag(ModTags.Blocks.ORES_SKY_IRON);
        tag(BlockItemTags.ORES.block()).addTag(ModTags.Blocks.ORES_SKY_IRON);
        add(ModTags.Blocks.STORAGE_BLOCKS_SKY_IRON, io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_BLOCK);
        tag(Tags.BlockItems.STORAGE_BLOCKS.block()).addTag(ModTags.Blocks.STORAGE_BLOCKS_SKY_IRON);
        add(BlockTags.BEACON_BASE_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.VoidGear.SKY_IRON_BLOCK);
        // die Erze von 2.0
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.DEEPSLATE_MITHRIL_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_BLOCK, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROCK_SALT_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.DEEPSLATE_ROCK_SALT_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.SALT_BLOCK,
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ_BLOCK, io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_BLOCK, io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_BLOCK);
        add(BlockTags.NEEDS_STONE_TOOL, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROCK_SALT_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.DEEPSLATE_ROCK_SALT_ORE);
        add(BlockTags.NEEDS_IRON_TOOL, io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.DEEPSLATE_MITHRIL_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_BLOCK, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ_BLOCK, io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_ORE,
                io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_BLOCK);
        add(BlockTags.NEEDS_DIAMOND_TOOL, io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_BLOCK);
        add(ModTags.Blocks.ORES_MITHRIL, io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.DEEPSLATE_MITHRIL_ORE);
        add(ModTags.Blocks.ORES_SALT, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROCK_SALT_ORE, io.github.sirschrolli.kingdomsatwar.registry.Minerals.DEEPSLATE_ROCK_SALT_ORE);
        add(ModTags.Blocks.ORES_ROSE_QUARTZ, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ_ORE);
        add(ModTags.Blocks.ORES_SEA_SILVER, io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_ORE);
        add(ModTags.Blocks.ORES_CHAOS_IRON, io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_ORE);
        for (var ores : java.util.List.of(ModTags.Blocks.ORES_MITHRIL, ModTags.Blocks.ORES_SALT, ModTags.Blocks.ORES_ROSE_QUARTZ, ModTags.Blocks.ORES_SEA_SILVER,
                ModTags.Blocks.ORES_CHAOS_IRON)) {
            tag(Tags.BlockItems.ORES.block()).addTag(ores);
            tag(BlockItemTags.ORES.block()).addTag(ores);
        }
        add(ModTags.Blocks.STORAGE_BLOCKS_MITHRIL, io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_BLOCK);
        add(ModTags.Blocks.STORAGE_BLOCKS_SALT, io.github.sirschrolli.kingdomsatwar.registry.Minerals.SALT_BLOCK);
        add(ModTags.Blocks.STORAGE_BLOCKS_ROSE_QUARTZ, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ_BLOCK);
        add(ModTags.Blocks.STORAGE_BLOCKS_SEA_SILVER, io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_BLOCK);
        add(ModTags.Blocks.STORAGE_BLOCKS_CHAOS_IRON, io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_BLOCK);
        for (var storage : java.util.List.of(ModTags.Blocks.STORAGE_BLOCKS_MITHRIL, ModTags.Blocks.STORAGE_BLOCKS_SALT, ModTags.Blocks.STORAGE_BLOCKS_ROSE_QUARTZ,
                ModTags.Blocks.STORAGE_BLOCKS_SEA_SILVER, ModTags.Blocks.STORAGE_BLOCKS_CHAOS_IRON)) {
            tag(Tags.BlockItems.STORAGE_BLOCKS.block()).addTag(storage);
        }
        add(BlockTags.BEACON_BASE_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.Minerals.MITHRIL_BLOCK, io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_BLOCK, io.github.sirschrolli.kingdomsatwar.registry.Minerals.CHAOS_IRON_BLOCK);
        add(BlockTags.CRYSTAL_SOUND_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.Minerals.ROSE_QUARTZ_BLOCK);
        // Chronit (seit 1.1)
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT_ORE, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT_BLOCK);
        add(BlockTags.NEEDS_DIAMOND_TOOL, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT_ORE, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT_BLOCK);
        add(ModTags.Blocks.ORES_CHRONIT, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT_ORE);
        tag(Tags.BlockItems.ORES.block()).addTag(ModTags.Blocks.ORES_CHRONIT);
        tag(BlockItemTags.ORES.block()).addTag(ModTags.Blocks.ORES_CHRONIT);
        add(ModTags.Blocks.STORAGE_BLOCKS_CHRONIT, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT_BLOCK);
        // der Uhrturm (1.1): Uhrwerk und Zifferblatt mit der Spitzhacke, die Uhrbronze ab Stein; das Herz übersteht Drachen und Wither
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCKWORK, io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCK_FACE);
        add(BlockTags.NEEDS_STONE_TOOL, io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCKWORK);
        io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCK_BRONZE.all().forEach(block -> add(BlockTags.NEEDS_STONE_TOOL, block));
        add(BlockTags.DRAGON_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCK_HEART);
        add(BlockTags.WITHER_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.ClockTower.CLOCK_HEART);
        tag(Tags.BlockItems.STORAGE_BLOCKS.block()).addTag(ModTags.Blocks.STORAGE_BLOCKS_CHRONIT);
        add(BlockTags.BEACON_BASE_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT_BLOCK);
        add(BlockTags.CRYSTAL_SOUND_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.AbyssGear.CHRONIT_BLOCK);
        // Feueropal (seit 1.1.6): im Netherrack und im Schwarzstein, ab einer Diamantspitzhacke
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL_ORE,
                io.github.sirschrolli.kingdomsatwar.registry.FlameGear.BLACKSTONE_FIRE_OPAL_ORE, io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL_BLOCK);
        add(BlockTags.NEEDS_DIAMOND_TOOL, io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL_ORE,
                io.github.sirschrolli.kingdomsatwar.registry.FlameGear.BLACKSTONE_FIRE_OPAL_ORE, io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL_BLOCK);
        add(ModTags.Blocks.ORES_FIRE_OPAL, io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL_ORE,
                io.github.sirschrolli.kingdomsatwar.registry.FlameGear.BLACKSTONE_FIRE_OPAL_ORE);
        tag(Tags.BlockItems.ORES.block()).addTag(ModTags.Blocks.ORES_FIRE_OPAL);
        tag(BlockItemTags.ORES.block()).addTag(ModTags.Blocks.ORES_FIRE_OPAL);
        add(Tags.Blocks.ORES_IN_GROUND_NETHERRACK, io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL_ORE);
        add(ModTags.Blocks.STORAGE_BLOCKS_FIRE_OPAL, io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL_BLOCK);
        tag(Tags.BlockItems.STORAGE_BLOCKS.block()).addTag(ModTags.Blocks.STORAGE_BLOCKS_FIRE_OPAL);
        add(BlockTags.BEACON_BASE_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL_BLOCK);
        add(BlockTags.CRYSTAL_SOUND_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.FlameGear.FIRE_OPAL_BLOCK);
        // Phasit (seit 1.4)
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT_ORE,
                io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT_BLOCK);
        add(BlockTags.NEEDS_DIAMOND_TOOL, io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT_ORE,
                io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT_BLOCK);
        add(ModTags.Blocks.ORES_PHASIT, io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT_ORE);
        tag(Tags.BlockItems.ORES.block()).addTag(ModTags.Blocks.ORES_PHASIT);
        tag(BlockItemTags.ORES.block()).addTag(ModTags.Blocks.ORES_PHASIT);
        add(ModTags.Blocks.STORAGE_BLOCKS_PHASIT, io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT_BLOCK);
        tag(Tags.BlockItems.STORAGE_BLOCKS.block()).addTag(ModTags.Blocks.STORAGE_BLOCKS_PHASIT);
        add(BlockTags.BEACON_BASE_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT_BLOCK);
        add(BlockTags.CRYSTAL_SOUND_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT_BLOCK);
        // Hallkristall (seit 1.6)
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL_ORE, io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL_BLOCK);
        add(BlockTags.NEEDS_DIAMOND_TOOL, io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL_ORE, io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL_BLOCK);
        add(ModTags.Blocks.ORES_ECHO_CRYSTAL, io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL_ORE);
        tag(Tags.BlockItems.ORES.block()).addTag(ModTags.Blocks.ORES_ECHO_CRYSTAL);
        tag(BlockItemTags.ORES.block()).addTag(ModTags.Blocks.ORES_ECHO_CRYSTAL);
        add(ModTags.Blocks.STORAGE_BLOCKS_ECHO_CRYSTAL, io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL_BLOCK);
        tag(Tags.BlockItems.STORAGE_BLOCKS.block()).addTag(ModTags.Blocks.STORAGE_BLOCKS_ECHO_CRYSTAL);
        add(BlockTags.BEACON_BASE_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL_BLOCK);
        add(BlockTags.CRYSTAL_SOUND_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.EchoGear.ECHO_CRYSTAL_BLOCK);
        add(BlockTags.MINEABLE_WITH_SHOVEL, FaeBlocks.FAE_SOIL, FaeBlocks.FAE_GRASS);
        add(BlockTags.MINEABLE_WITH_HOE, FaeBlocks.FAE_MOSS, FaeBlocks.ROSE_GLIMMER_LEAVES, FaeBlocks.AZURE_GLIMMER_LEAVES,
                FaeBlocks.THORN_HEDGE);
        add(BlockTags.MINEABLE_WITH_AXE, FaeBlocks.GLIMMERWOOD_LOG, FaeBlocks.GLIMMERWOOD_WOOD, FaeBlocks.STRIPPED_GLIMMERWOOD_LOG,
                FaeBlocks.STRIPPED_GLIMMERWOOD_WOOD, FaeBlocks.GLIMMERWOOD_DOOR, FaeBlocks.GLIMMERWOOD_TRAPDOOR, FaeBlocks.GLIMMERWOOD_FENCE,
                FaeBlocks.GLIMMERWOOD_FENCE_GATE, FaeBlocks.FAE_MUSHROOM_STEM, FaeBlocks.ROSE_MUSHROOM_CAP, FaeBlocks.AZURE_MUSHROOM_CAP,
                FaeBlocks.VIOLET_MUSHROOM_CAP);
        add(BlockTags.SWORD_EFFICIENT, FaeBlocks.ROSE_GLIMMER_LEAVES, FaeBlocks.AZURE_GLIMMER_LEAVES, FaeBlocks.FAE_SPROUTS,
                FaeBlocks.MOONBELL, FaeBlocks.FAE_ROSE, FaeBlocks.STARLACE, FaeBlocks.LANTERN_MUSHROOM, FaeBlocks.GLOW_VINES,
                FaeBlocks.GLOW_VINES_PLANT, FaeBlocks.THORNBRIAR, FaeBlocks.THORN_HEDGE, FaeBlocks.SILK_STRANDS);
        // der Mondhain: Mottenseide (wie Wolle), der Kokon ist unzerstörbar
        add(BlockItemTags.WOOL.block(), FaeBlocks.MOTH_SILK);
        add(BlockTags.DRAGON_IMMUNE, FaeBlocks.MOTH_COCOON);
        add(BlockTags.WITHER_IMMUNE, FaeBlocks.MOTH_COCOON);
        add(BlockTags.DRAGON_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.ForgeBlocks.GLUT_ANVIL);
        add(BlockTags.DRAGON_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.SeaWitch.WITCH_CAULDRON);
        add(BlockTags.WITHER_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.SeaWitch.WITCH_CAULDRON);
        add(BlockTags.DRAGON_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.SoulShepherd.SOUL_BELL);
        // das Sternennetz (0.99): das Gelege übersteht alles; Netze lassen sich mit dem Schwert schneller zerschneiden
        add(BlockTags.DRAGON_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.StarWeaver.WEAVER_NEST);
        add(BlockTags.WITHER_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.StarWeaver.WEAVER_NEST);
        add(BlockTags.SWORD_EFFICIENT, io.github.sirschrolli.kingdomsatwar.registry.StarWeaver.STAR_WEB, io.github.sirschrolli.kingdomsatwar.registry.StarWeaver.STAR_COCOON);
        add(BlockTags.WOOL, io.github.sirschrolli.kingdomsatwar.registry.StarWeaver.STAR_SILK, io.github.sirschrolli.kingdomsatwar.registry.StarWeaver.STAR_WEAVE);
        add(BlockTags.WITHER_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.SoulShepherd.SOUL_BELL);
        add(BlockTags.WITHER_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.ForgeBlocks.GLUT_ANVIL);
        add(BlockTags.DRAGON_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.StarBlocks.STARSTONE);
        add(BlockTags.WITHER_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.StarBlocks.STARSTONE);
        add(BlockTags.DRAGON_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.MystikBlocks.STAGE_HAT);
        add(BlockTags.WITHER_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.MystikBlocks.STAGE_HAT);
        add(BlockTags.DRAGON_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.AnniBlocks.ERROR_CORE);
        add(BlockTags.WITHER_IMMUNE, io.github.sirschrolli.kingdomsatwar.registry.AnniBlocks.ERROR_CORE);
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.AnniBlocks.MISSING_BLOCK,
                io.github.sirschrolli.kingdomsatwar.registry.AnniBlocks.STATIC_BLOCK);
        add(ModTags.Blocks.GLIMMERWOOD_LOGS, FaeBlocks.GLIMMERWOOD_LOG, FaeBlocks.GLIMMERWOOD_WOOD, FaeBlocks.STRIPPED_GLIMMERWOOD_LOG,
                FaeBlocks.STRIPPED_GLIMMERWOOD_WOOD);
        tag(BlockItemTags.LOGS_THAT_BURN.block()).addTag(ModTags.Blocks.GLIMMERWOOD_LOGS);
        tag(BlockTags.LOGS).addTag(ModTags.Blocks.GLIMMERWOOD_LOGS);
        add(BlockItemTags.PLANKS.block(), FaeBlocks.GLIMMERWOOD_PLANKS.base());
        add(BlockItemTags.WOODEN_STAIRS.block(), FaeBlocks.GLIMMERWOOD_PLANKS.stairs());
        add(BlockItemTags.WOODEN_SLABS.block(), FaeBlocks.GLIMMERWOOD_PLANKS.slab());
        add(BlockItemTags.WOODEN_DOORS.block(), FaeBlocks.GLIMMERWOOD_DOOR);
        add(BlockItemTags.WOODEN_TRAPDOORS.block(), FaeBlocks.GLIMMERWOOD_TRAPDOOR);
        add(BlockItemTags.WOODEN_FENCES.block(), FaeBlocks.GLIMMERWOOD_FENCE);
        add(BlockItemTags.FENCE_GATES.block(), FaeBlocks.GLIMMERWOOD_FENCE_GATE);
        add(BlockTags.LEAVES, FaeBlocks.ROSE_GLIMMER_LEAVES, FaeBlocks.AZURE_GLIMMER_LEAVES);
        add(BlockItemTags.SAPLINGS.block(), FaeBlocks.GLIMMERWOOD_SAPLING);
        add(BlockTags.FLOWER_POTS, FaeBlocks.POTTED_GLIMMERWOOD_SAPLING);
        add(BlockItemTags.DIRT.block(), FaeBlocks.FAE_SOIL, FaeBlocks.FAE_GRASS);
        add(BlockItemTags.MOSS_BLOCKS.block(), FaeBlocks.FAE_MOSS);
        add(BlockTags.SUPPORTS_VEGETATION, FaeBlocks.FAE_SOIL, FaeBlocks.FAE_GRASS, FaeBlocks.FAE_MOSS);
        // die End-Biome (2.0): Enderholz, Moos und Pflanzen
        add(ModTags.Blocks.ENDERWOOD_LOGS, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_LOG, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_WOOD, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STRIPPED_ENDERWOOD_LOG, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STRIPPED_ENDERWOOD_WOOD);
        tag(BlockItemTags.LOGS_THAT_BURN.block()).addTag(ModTags.Blocks.ENDERWOOD_LOGS);
        tag(BlockTags.LOGS).addTag(ModTags.Blocks.ENDERWOOD_LOGS);
        add(BlockItemTags.PLANKS.block(), io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_PLANKS.base());
        add(BlockItemTags.WOODEN_STAIRS.block(), io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_PLANKS.stairs());
        add(BlockItemTags.WOODEN_SLABS.block(), io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_PLANKS.slab());
        add(BlockItemTags.WOODEN_DOORS.block(), io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_DOOR);
        add(BlockItemTags.WOODEN_TRAPDOORS.block(), io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_TRAPDOOR);
        add(BlockItemTags.WOODEN_FENCES.block(), io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_FENCE);
        add(BlockItemTags.FENCE_GATES.block(), io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_FENCE_GATE);
        add(BlockTags.LEAVES, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_LEAVES);
        add(BlockItemTags.SAPLINGS.block(), io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_SAPLING);
        add(BlockTags.FLOWER_POTS, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.POTTED_ENDERWOOD_SAPLING, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.POTTED_ENDER_FERN, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.POTTED_ENDER_BELL);
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_LOG, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_WOOD, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STRIPPED_ENDERWOOD_LOG, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STRIPPED_ENDERWOOD_WOOD,
                io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_DOOR, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_TRAPDOOR, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_FENCE, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_FENCE_GATE);
        add(BlockTags.MINEABLE_WITH_HOE, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_LEAVES);
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_MOSS, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.CHORUS_MOSS,
                io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_MYCELIUM, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STAR_QUARTZ, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STAR_QUARTZ_CLUSTER);
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_MUSHROOM_CAP, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_MUSHROOM_STEM);
        add(BlockTags.FLOWER_POTS, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.POTTED_ENDER_SHROOM);
        add(BlockTags.SWORD_EFFICIENT, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_SHROOM);
        add(BlockTags.CRYSTAL_SOUND_BLOCKS, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STAR_QUARTZ, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.STAR_QUARTZ_CLUSTER);
        add(BlockTags.SWORD_EFFICIENT, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDERWOOD_LEAVES, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_FERN, io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_BELL);
        add(BlockItemTags.SMALL_FLOWERS.block(), io.github.sirschrolli.kingdomsatwar.registry.EndBlocks.ENDER_BELL);
        add(BlockTags.ANIMALS_SPAWNABLE_ON, FaeBlocks.FAE_GRASS, FaeBlocks.FAE_MOSS);
        add(BlockTags.RABBITS_SPAWNABLE_ON, FaeBlocks.FAE_GRASS, FaeBlocks.FAE_MOSS);
        add(BlockTags.FOXES_SPAWNABLE_ON, FaeBlocks.FAE_GRASS, FaeBlocks.FAE_MOSS);
        add(BlockTags.FROGS_SPAWNABLE_ON, FaeBlocks.FAE_GRASS, FaeBlocks.FAE_MOSS, FaeBlocks.FAE_SOIL);
        add(BlockTags.SMALL_FLOWERS, FaeBlocks.MOONBELL, FaeBlocks.FAE_ROSE);
        add(BlockTags.FLOWERS, FaeBlocks.STARLACE);
        add(BlockTags.REPLACEABLE_BY_TREES, FaeBlocks.FAE_SPROUTS, FaeBlocks.GLOW_VINES, FaeBlocks.GLOW_VINES_PLANT);
        add(BlockTags.REPLACEABLE_BY_MUSHROOMS, FaeBlocks.FAE_SPROUTS);
        add(BlockTags.CLIMBABLE, FaeBlocks.GLOW_VINES, FaeBlocks.GLOW_VINES_PLANT);
        add(BlockTags.ENDERMAN_HOLDABLE, FaeBlocks.FAE_SOIL, FaeBlocks.FAE_GRASS, FaeBlocks.LANTERN_MUSHROOM);
        add(BlockTags.PORTALS, FaeBlocks.FAE_PORTAL);
        add(BlockTags.DRAGON_IMMUNE, FaeBlocks.FAE_PORTAL);
        add(BlockTags.WITHER_IMMUNE, FaeBlocks.FAE_PORTAL);
        add(BlockTags.BASE_STONE_OVERWORLD, FaeBlocks.FAESTONE.base());
        add(ModTags.Blocks.NATURAL_GROUND, FaeBlocks.FAESTONE.base(), FaeBlocks.FAE_SOIL, FaeBlocks.FAE_GRASS, FaeBlocks.FAE_MOSS);

        // --- Einrichtung ---
        add(Tags.BlockItems.GLASS_BLOCKS.block(), ModBlocks.LEADED_GLASS);
        add(BlockTags.IMPERMEABLE, ModBlocks.LEADED_GLASS);
        add(Tags.BlockItems.GLASS_PANES.block(), ModBlocks.LEADED_GLASS_PANE);
        add(BlockItemTags.WOODEN_DOORS.block(), ModBlocks.CASTLE_DOOR);
        add(BlockItemTags.WOODEN_TRAPDOORS.block(), ModBlocks.GREEN_SHUTTERS, ModBlocks.RED_SHUTTERS);
        add(BlockTags.MINEABLE_WITH_AXE, ModBlocks.CASTLE_DOOR, ModBlocks.GREEN_SHUTTERS, ModBlocks.RED_SHUTTERS,
                ModBlocks.OAK_CHAIR, ModBlocks.OAK_BENCH, ModBlocks.OAK_TABLE, ModBlocks.THRONE, ModBlocks.COFFIN);
        add(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.STEEL_LANTERN, ModBlocks.AETHERIT_LANTERN, ModBlocks.CHANDELIER);
        add(BlockTags.MINEABLE_WITH_AXE, ModBlocks.BUILDER_SCAFFOLD);
        add(BlockTags.MINEABLE_WITH_AXE, ModBlocks.MERCENARY_BOARD);
        // Gärten und Statuen (3.2.1): Stein mit der Spitzhacke, Laub mit der Hacke, der Bogen mit der Axt
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Gardens.STATUE_PEDESTAL,
                io.github.sirschrolli.kingdomsatwar.registry.Gardens.KNIGHT_STATUE, io.github.sirschrolli.kingdomsatwar.registry.Gardens.KING_STATUE,
                io.github.sirschrolli.kingdomsatwar.registry.Gardens.DRAGON_STATUE, io.github.sirschrolli.kingdomsatwar.registry.Gardens.LION_STATUE);
        add(BlockTags.MINEABLE_WITH_HOE, io.github.sirschrolli.kingdomsatwar.registry.Gardens.TOPIARY_BALL,
                io.github.sirschrolli.kingdomsatwar.registry.Gardens.TOPIARY_CONE, io.github.sirschrolli.kingdomsatwar.registry.Gardens.TOPIARY_TIERS);
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Gardens.ROSE_ARCH);
        // die Blütenranken der Hängenden Gärten (2.0): daran klettert man
        for (var vine : io.github.sirschrolli.kingdomsatwar.registry.Gardens.BLOSSOM_VINES) {
            add(BlockTags.CLIMBABLE, vine);
            add(BlockTags.MINEABLE_WITH_HOE, vine);
        }
        // die Brauerei (2.2)
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Brewery.BREW_KETTLE,
                io.github.sirschrolli.kingdomsatwar.registry.Brewery.STILL, io.github.sirschrolli.kingdomsatwar.registry.Smithing.SMITHING_ANVIL);
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Brewery.FERMENTING_BARREL,
                io.github.sirschrolli.kingdomsatwar.registry.Pantry.SMOKEHOUSE, io.github.sirschrolli.kingdomsatwar.registry.Tailoring.TAILOR_TABLE);
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Glassworks.GLASS_BENCH);   // seit 3.2.14
        // die große Küche (seit 1.0 Beta 9, seit 2.0 fünfzehn Tische) und die Feldfrüchte der Burgküche
        for (var table : io.github.sirschrolli.kingdomsatwar.registry.Kitchen.stoneTables()) {
            add(BlockTags.MINEABLE_WITH_PICKAXE, table);
        }
        for (var table : io.github.sirschrolli.kingdomsatwar.registry.Kitchen.woodenTables()) {
            add(BlockTags.MINEABLE_WITH_AXE, table);
        }
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.KITCHEN_COUNTER, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.WALL_CABINET,
                io.github.sirschrolli.kingdomsatwar.registry.Kitchen.KITCHEN_SHELF, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.ICE_CHEST);
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.KITCHEN_SINK, io.github.sirschrolli.kingdomsatwar.registry.Kitchen.POT_RACK);
        for (var crop : io.github.sirschrolli.kingdomsatwar.registry.Provisions.crops()) {
            add(BlockTags.CROPS, crop);
            add(BlockTags.MAINTAINS_FARMLAND, crop);
            add(BlockTags.BEE_GROWABLES, crop);
        }
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Runes.RUNE_FORGE);         // seit 3.6.0
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Fortune.CRYSTAL_BALL);     // seit 3.6.1
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Trapping.ANIMAL_TRAP);         // seit 3.7.6
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Angling.GOLD_TROPHY,        // seit 3.7.8
                io.github.sirschrolli.kingdomsatwar.registry.Angling.SILVER_TROPHY, io.github.sirschrolli.kingdomsatwar.registry.Angling.BRONZE_TROPHY);
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.TRAP_PLATE,      // seit 3.3.0
                io.github.sirschrolli.kingdomsatwar.registry.TempleGear.DART_WALL, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.BRITTLE_TILE,
                io.github.sirschrolli.kingdomsatwar.registry.TempleGear.BOULDER_TRAP, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.PENDULUM,
                io.github.sirschrolli.kingdomsatwar.registry.TempleGear.GOLDEN_IDOL);
        add(BlockTags.MINEABLE_WITH_SHOVEL, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.QUICKSAND);       // seit 3.3.3
        add(BlockTags.MINEABLE_WITH_SHOVEL, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.QUAGMIRE);        // seit 3.3.7
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Archaeology.ANCIENT_CROWN,  // seit 3.3.9
                io.github.sirschrolli.kingdomsatwar.registry.Archaeology.STATUETTE);
        // seit 3.3.8: der Flugsand der wandernden Dünen – in allem wie Sand (Kakteen und verdorrte Büsche wachsen darauf, Kamele stapfen
        // darüber, die Wüste raunt); nicht im Sand-Merkmal selbst, das auch für Gegenstände gilt – einen Gegenstand hat er nicht
        for (TagKey<Block> tag : java.util.List.of(BlockTags.MINEABLE_WITH_SHOVEL, BlockTags.SUPPORTS_DRY_VEGETATION, BlockTags.SUPPORTS_CACTUS,
                BlockTags.CAMEL_SAND_STEP_SOUND_BLOCKS, BlockTags.TRIGGERS_AMBIENT_DESERT_SAND_BLOCK_SOUNDS)) {
            add(tag, io.github.sirschrolli.kingdomsatwar.registry.TempleGear.DRIFT_SAND);
        }
        // seit 3.3.4: die Seide des Spinnennests – wie Wolle (die Schere schneidet sie schnell, sie dämpft Erschütterungen)
        add(BlockTags.WOOL, io.github.sirschrolli.kingdomsatwar.registry.NestGear.SILK_BLOCK, io.github.sirschrolli.kingdomsatwar.registry.NestGear.SILK_COCOON);
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Trade.MARKET_STALL);
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Trade.MAP_TABLE);
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Bounty.WANTED_BOARD);
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Riddles.RIDDLE_STONE);
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Borders.BORDER_STONE);
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Tourneys.TILT);
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Tourneys.TOURNEY_BOARD);
        // das Heerlager (3.0.6)
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Camps.TENT);
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Camps.FIELD_KITCHEN);
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Camps.WAR_DRUM);
        add(BlockTags.MINEABLE_WITH_AXE, io.github.sirschrolli.kingdomsatwar.registry.Adventures.WAGON_WHEEL);
        // Meteoriten (2.4.2): nur mit Eisen abzubauen
        add(BlockTags.MINEABLE_WITH_PICKAXE, io.github.sirschrolli.kingdomsatwar.registry.Sky.METEORITE, io.github.sirschrolli.kingdomsatwar.registry.Sky.METEORIC_IRON_BLOCK);
        add(BlockTags.NEEDS_IRON_TOOL, io.github.sirschrolli.kingdomsatwar.registry.Sky.METEORITE, io.github.sirschrolli.kingdomsatwar.registry.Sky.METEORIC_IRON_BLOCK);
        ModBlocks.BATTLEMENTS.keySet().forEach(battlement -> add(BlockTags.MINEABLE_WITH_PICKAXE, battlement));

        // --- Erze ---
        add(BlockTags.MINEABLE_WITH_PICKAXE,
                ModBlocks.CARBON_ORE, ModBlocks.DEEPSLATE_CARBON_ORE,
                ModBlocks.GEMSTONE_ORE, ModBlocks.DEEPSLATE_GEMSTONE_ORE,
                ModBlocks.KONTERIT_ORE, ModBlocks.DEEPSLATE_KONTERIT_ORE,
                ModBlocks.AETHERIT_ORE, ModBlocks.DEEPSLATE_AETHERIT_ORE,
                ModBlocks.DRACONIUM_ORE, ModBlocks.DEEPSLATE_DRACONIUM_ORE,
                ModBlocks.WYVERNIT_ORE);
        add(BlockTags.NEEDS_IRON_TOOL,
                ModBlocks.GEMSTONE_ORE, ModBlocks.DEEPSLATE_GEMSTONE_ORE,
                ModBlocks.KONTERIT_ORE, ModBlocks.DEEPSLATE_KONTERIT_ORE,
                ModBlocks.AETHERIT_ORE, ModBlocks.DEEPSLATE_AETHERIT_ORE,
                ModBlocks.WYVERNIT_ORE);
        add(BlockTags.NEEDS_DIAMOND_TOOL, ModBlocks.DRACONIUM_ORE, ModBlocks.DEEPSLATE_DRACONIUM_ORE);

        add(ModTags.Blocks.ORES_CARBON, ModBlocks.CARBON_ORE, ModBlocks.DEEPSLATE_CARBON_ORE);
        add(ModTags.Blocks.ORES_GEMSTONE, ModBlocks.GEMSTONE_ORE, ModBlocks.DEEPSLATE_GEMSTONE_ORE);
        add(ModTags.Blocks.ORES_KONTERIT, ModBlocks.KONTERIT_ORE, ModBlocks.DEEPSLATE_KONTERIT_ORE);
        add(ModTags.Blocks.ORES_AETHERIT, ModBlocks.AETHERIT_ORE, ModBlocks.DEEPSLATE_AETHERIT_ORE);
        add(ModTags.Blocks.ORES_DRACONIUM, ModBlocks.DRACONIUM_ORE, ModBlocks.DEEPSLATE_DRACONIUM_ORE);
        add(ModTags.Blocks.ORES_WYVERNIT, ModBlocks.WYVERNIT_ORE);
        for (TagKey<Block> oreTag : ORE_TAGS) {
            tag(Tags.BlockItems.ORES.block()).addTag(oreTag);
            tag(BlockItemTags.ORES.block()).addTag(oreTag);
            tag(Tags.BlockItems.ORE_RATES_SINGULAR.block()).addTag(oreTag);
        }
        add(Tags.BlockItems.ORES_IN_GROUND_STONE.block(), ModBlocks.CARBON_ORE, ModBlocks.GEMSTONE_ORE, ModBlocks.KONTERIT_ORE,
                ModBlocks.AETHERIT_ORE, ModBlocks.DRACONIUM_ORE, ModBlocks.WYVERNIT_ORE);
        add(Tags.BlockItems.ORES_IN_GROUND_DEEPSLATE.block(), ModBlocks.DEEPSLATE_CARBON_ORE, ModBlocks.DEEPSLATE_GEMSTONE_ORE,
                ModBlocks.DEEPSLATE_KONTERIT_ORE, ModBlocks.DEEPSLATE_AETHERIT_ORE, ModBlocks.DEEPSLATE_DRACONIUM_ORE);

        // --- Speicherblöcke ---
        add(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.CARBON_BLOCK, ModBlocks.GEMSTONE_BLOCK, ModBlocks.KONTERIT_BLOCK,
                ModBlocks.AETHERIT_BLOCK, ModBlocks.DRACONIUM_BLOCK, ModBlocks.WYVERNIT_BLOCK, ModBlocks.STEEL_BLOCK);
        add(BlockTags.NEEDS_STONE_TOOL, ModBlocks.STEEL_BLOCK);
        add(BlockTags.NEEDS_IRON_TOOL, ModBlocks.GEMSTONE_BLOCK, ModBlocks.KONTERIT_BLOCK, ModBlocks.AETHERIT_BLOCK,
                ModBlocks.WYVERNIT_BLOCK);
        add(BlockTags.NEEDS_DIAMOND_TOOL, ModBlocks.DRACONIUM_BLOCK);
        add(BlockTags.BEACON_BASE_BLOCKS, ModBlocks.STEEL_BLOCK, ModBlocks.GEMSTONE_BLOCK, ModBlocks.DRACONIUM_BLOCK);

        add(ModTags.Blocks.STORAGE_BLOCKS_CARBON, ModBlocks.CARBON_BLOCK);
        add(ModTags.Blocks.STORAGE_BLOCKS_GEMSTONE, ModBlocks.GEMSTONE_BLOCK);
        add(ModTags.Blocks.STORAGE_BLOCKS_KONTERIT, ModBlocks.KONTERIT_BLOCK);
        add(ModTags.Blocks.STORAGE_BLOCKS_AETHERIT, ModBlocks.AETHERIT_BLOCK);
        add(ModTags.Blocks.STORAGE_BLOCKS_DRACONIUM, ModBlocks.DRACONIUM_BLOCK);
        add(ModTags.Blocks.STORAGE_BLOCKS_WYVERNIT, ModBlocks.WYVERNIT_BLOCK);
        add(ModTags.Blocks.STORAGE_BLOCKS_STEEL, ModBlocks.STEEL_BLOCK);
        tag(Tags.BlockItems.STORAGE_BLOCKS.block()).addTag(ModTags.Blocks.STORAGE_BLOCKS_CARBON)
                .addTag(ModTags.Blocks.STORAGE_BLOCKS_GEMSTONE).addTag(ModTags.Blocks.STORAGE_BLOCKS_KONTERIT)
                .addTag(ModTags.Blocks.STORAGE_BLOCKS_AETHERIT).addTag(ModTags.Blocks.STORAGE_BLOCKS_DRACONIUM)
                .addTag(ModTags.Blocks.STORAGE_BLOCKS_WYVERNIT).addTag(ModTags.Blocks.STORAGE_BLOCKS_STEEL);

        // --- Dracheneier ---
        ModBlocks.allDragonEggs().forEach(egg -> {
            add(ModTags.Blocks.DRAGON_EGGS, egg);
            add(BlockTags.MINEABLE_WITH_PICKAXE, egg);
        });
        tag(BlockTags.DRAGON_IMMUNE).addTag(ModTags.Blocks.DRAGON_EGGS);

        // --- Pflanzen ---
        ModBlocks.CROPS.forEach(crop -> {
            add(BlockTags.CROPS, crop);
            add(BlockTags.MAINTAINS_FARMLAND, crop);
            add(BlockTags.BEE_GROWABLES, crop);
        });
        ModBlocks.FLOWERS.forEach((flower, pot) -> {
            add(BlockItemTags.SMALL_FLOWERS.block(), flower);
            add(BlockTags.FLOWER_POTS, pot);
        });
        architect();
        kobolds();
        yetis();
    }

    /** Dragon Architect: was beim Vermessen nicht übernommen wird, was kostbar ist und was gewachsener Boden ist. */
    private void architect() {
        tag(ModTags.Blocks.ARCHITECT_UNBUILDABLE).addTag(ModTags.Blocks.SIEGE_PROOF)
                .add(vanilla(net.minecraft.world.level.block.Blocks.SPAWNER), vanilla(net.minecraft.world.level.block.Blocks.TRIAL_SPAWNER),
                        vanilla(net.minecraft.world.level.block.Blocks.VAULT), vanilla(net.minecraft.world.level.block.Blocks.BUDDING_AMETHYST),
                        vanilla(net.minecraft.world.level.block.Blocks.INFESTED_STONE), vanilla(net.minecraft.world.level.block.Blocks.INFESTED_COBBLESTONE),
                        vanilla(net.minecraft.world.level.block.Blocks.INFESTED_STONE_BRICKS),
                        vanilla(net.minecraft.world.level.block.Blocks.INFESTED_MOSSY_STONE_BRICKS),
                        vanilla(net.minecraft.world.level.block.Blocks.INFESTED_CRACKED_STONE_BRICKS),
                        vanilla(net.minecraft.world.level.block.Blocks.INFESTED_CHISELED_STONE_BRICKS),
                        vanilla(net.minecraft.world.level.block.Blocks.INFESTED_DEEPSLATE), vanilla(net.minecraft.world.level.block.Blocks.SUSPICIOUS_SAND),
                        vanilla(net.minecraft.world.level.block.Blocks.SUSPICIOUS_GRAVEL), vanilla(net.minecraft.world.level.block.Blocks.END_PORTAL_FRAME),
                        vanilla(net.minecraft.world.level.block.Blocks.END_PORTAL), vanilla(net.minecraft.world.level.block.Blocks.END_GATEWAY),
                        vanilla(net.minecraft.world.level.block.Blocks.NETHER_PORTAL), vanilla(net.minecraft.world.level.block.Blocks.STRUCTURE_VOID),
                        vanilla(net.minecraft.world.level.block.Blocks.BEDROCK), vanilla(net.minecraft.world.level.block.Blocks.BARRIER),
                        vanilla(net.minecraft.world.level.block.Blocks.LIGHT), vanilla(net.minecraft.world.level.block.Blocks.COMMAND_BLOCK),
                        vanilla(net.minecraft.world.level.block.Blocks.CHAIN_COMMAND_BLOCK),
                        vanilla(net.minecraft.world.level.block.Blocks.REPEATING_COMMAND_BLOCK),
                        vanilla(net.minecraft.world.level.block.Blocks.STRUCTURE_BLOCK), vanilla(net.minecraft.world.level.block.Blocks.JIGSAW),
                        vanilla(net.minecraft.world.level.block.Blocks.TEST_BLOCK), vanilla(net.minecraft.world.level.block.Blocks.TEST_INSTANCE_BLOCK),
                        vanilla(net.minecraft.world.level.block.Blocks.REINFORCED_DEEPSLATE), ModBlocks.BUILDER_SCAFFOLD.key(), ModBlocks.TOWN_BANNER.key());
        TagAppender<Block> precious = tag(ModTags.Blocks.ARCHITECT_PRECIOUS)
                .addTag(Tags.Blocks.ORES).addTag(Tags.Blocks.STORAGE_BLOCKS).addTag(Tags.Blocks.OBSIDIANS)
                .addTag(BlockTags.SHULKER_BOXES).addTag(BlockTags.ANVIL).addTag(ModTags.Blocks.DRAGON_EGGS);
        for (TagKey<Block> t : ORE_TAGS) {
            precious.addTag(t);
        }
        for (TagKey<Block> t : List.of(ModTags.Blocks.STORAGE_BLOCKS_CARBON, ModTags.Blocks.STORAGE_BLOCKS_GEMSTONE,
                ModTags.Blocks.STORAGE_BLOCKS_KONTERIT, ModTags.Blocks.STORAGE_BLOCKS_AETHERIT, ModTags.Blocks.STORAGE_BLOCKS_DRACONIUM,
                ModTags.Blocks.STORAGE_BLOCKS_WYVERNIT, ModTags.Blocks.STORAGE_BLOCKS_STEEL, ModTags.Blocks.STORAGE_BLOCKS_MOONSILVER,
                ModTags.Blocks.STORAGE_BLOCKS_NIGHTSTEEL, ModTags.Blocks.STORAGE_BLOCKS_SOUL_CRYSTAL, ModTags.Blocks.STORAGE_BLOCKS_ABYSSITE,
                ModTags.Blocks.ORES_MOONSILVER, ModTags.Blocks.ORES_NIGHTSTEEL, ModTags.Blocks.ORES_SOUL_CRYSTAL, ModTags.Blocks.ORES_ABYSSITE)) {
            precious.addTag(t);
        }
        for (Block b : List.of(net.minecraft.world.level.block.Blocks.BEACON, net.minecraft.world.level.block.Blocks.CONDUIT,
                net.minecraft.world.level.block.Blocks.ENCHANTING_TABLE, net.minecraft.world.level.block.Blocks.ENDER_CHEST,
                net.minecraft.world.level.block.Blocks.RESPAWN_ANCHOR, net.minecraft.world.level.block.Blocks.LODESTONE,
                net.minecraft.world.level.block.Blocks.TNT, net.minecraft.world.level.block.Blocks.GLOWSTONE,
                net.minecraft.world.level.block.Blocks.SEA_LANTERN, net.minecraft.world.level.block.Blocks.BREWING_STAND,
                net.minecraft.world.level.block.Blocks.JUKEBOX, net.minecraft.world.level.block.Blocks.CAULDRON,
                net.minecraft.world.level.block.Blocks.WATER_CAULDRON, net.minecraft.world.level.block.Blocks.HOPPER,
                net.minecraft.world.level.block.Blocks.BLAST_FURNACE, net.minecraft.world.level.block.Blocks.IRON_TRAPDOOR,
                net.minecraft.world.level.block.Blocks.BELL, net.minecraft.world.level.block.Blocks.POWERED_RAIL,
                net.minecraft.world.level.block.Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE, net.minecraft.world.level.block.Blocks.GILDED_BLACKSTONE,
                net.minecraft.world.level.block.Blocks.SCULK_SENSOR, net.minecraft.world.level.block.Blocks.CALIBRATED_SCULK_SENSOR,
                net.minecraft.world.level.block.Blocks.SCULK_SHRIEKER, net.minecraft.world.level.block.Blocks.SCULK_CATALYST,
                net.minecraft.world.level.block.Blocks.HEAVY_CORE, net.minecraft.world.level.block.Blocks.CRAFTER,
                net.minecraft.world.level.block.Blocks.DRAGON_EGG, net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK,
                net.minecraft.world.level.block.Blocks.BEEHIVE, net.minecraft.world.level.block.Blocks.BEE_NEST,
                net.minecraft.world.level.block.Blocks.CAKE, net.minecraft.world.level.block.Blocks.CREAKING_HEART)) {
            precious.add(vanilla(b));
        }
        tag(ModTags.Blocks.ARCHITECT_TERRAIN).addTag(BlockTags.SUBSTRATE_OVERWORLD).addTag(BlockTags.DIRT).addTag(BlockTags.NYLIUM)
                .addTag(BlockTags.SAND).addTag(BlockTags.SNOW).addTag(BlockTags.BASE_STONE_OVERWORLD).addTag(BlockTags.BASE_STONE_NETHER)
                .addTag(Tags.Blocks.SANDS).addTag(Tags.Blocks.GRAVELS).addTag(Tags.Blocks.NETHERRACKS).addTag(Tags.Blocks.END_STONES)
                .addTag(ModTags.Blocks.NATURAL_GROUND)
                .add(vanilla(net.minecraft.world.level.block.Blocks.SNOW_BLOCK), vanilla(net.minecraft.world.level.block.Blocks.SNOW),
                        vanilla(net.minecraft.world.level.block.Blocks.POWDER_SNOW), vanilla(net.minecraft.world.level.block.Blocks.ICE),
                        vanilla(net.minecraft.world.level.block.Blocks.PACKED_ICE), vanilla(net.minecraft.world.level.block.Blocks.BLUE_ICE),
                        vanilla(net.minecraft.world.level.block.Blocks.CLAY), vanilla(net.minecraft.world.level.block.Blocks.SOUL_SAND),
                        vanilla(net.minecraft.world.level.block.Blocks.SOUL_SOIL), vanilla(net.minecraft.world.level.block.Blocks.DIRT_PATH),
                        vanilla(net.minecraft.world.level.block.Blocks.FARMLAND), vanilla(net.minecraft.world.level.block.Blocks.CALCITE),
                        vanilla(net.minecraft.world.level.block.Blocks.SMOOTH_BASALT), vanilla(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK));
    }

    /** Kobolde (3.4.2): die Fackeln, die sie stehlen (nicht die Redstonefackel – sie sollen keine Schaltungen zerlegen). */
    private void kobolds() {
        tag(ModTags.Blocks.KOBOLD_TORCHES).add(vanilla(net.minecraft.world.level.block.Blocks.TORCH),
                vanilla(net.minecraft.world.level.block.Blocks.WALL_TORCH), vanilla(net.minecraft.world.level.block.Blocks.SOUL_TORCH),
                vanilla(net.minecraft.world.level.block.Blocks.SOUL_WALL_TORCH), vanilla(net.minecraft.world.level.block.Blocks.COPPER_TORCH),
                vanilla(net.minecraft.world.level.block.Blocks.COPPER_WALL_TORCH));
    }

    /** Yetis (3.4.3): Sie erscheinen auf Schnee, Eis, Gletschereis und dem Fels der Gipfel (Raureifstein gehört dazu). */
    private void yetis() {
        tag(ModTags.Blocks.YETI_GROUND).addTag(net.minecraft.tags.BlockTags.SNOW).addTag(net.minecraft.tags.BlockTags.ICE)
                .addTag(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD).add(ModBlocks.GLACIER_ICE.key());
    }

    /**
     * Der Waldbrand (3.7.4): das Unterholz, durch das er am Boden läuft (Gräser, Farne, Büsche, Laubstreu, Ranken, Blumen), und woran man
     * Gebautes erkennt – wo so etwas in der Nähe ist, greift er nicht hin (Bretter, Türen, Betten, Wolle, Zäune, Glas, Truhen, Fackeln,
     * Arbeitsblöcke, Ackerland und Wege).
     */
    private void wildfire() {
        tag(ModTags.Blocks.WILDFIRE_BRUSH).addTag(net.minecraft.tags.BlockTags.SMALL_FLOWERS)
                .add(vanilla(net.minecraft.world.level.block.Blocks.SHORT_GRASS), vanilla(net.minecraft.world.level.block.Blocks.TALL_GRASS),
                        vanilla(net.minecraft.world.level.block.Blocks.FERN), vanilla(net.minecraft.world.level.block.Blocks.LARGE_FERN),
                        vanilla(net.minecraft.world.level.block.Blocks.DEAD_BUSH), vanilla(net.minecraft.world.level.block.Blocks.BUSH),
                        vanilla(net.minecraft.world.level.block.Blocks.LEAF_LITTER), vanilla(net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH),
                        vanilla(net.minecraft.world.level.block.Blocks.VINE), vanilla(net.minecraft.world.level.block.Blocks.FIREFLY_BUSH),
                        vanilla(net.minecraft.world.level.block.Blocks.SHORT_DRY_GRASS), vanilla(net.minecraft.world.level.block.Blocks.TALL_DRY_GRASS),
                        vanilla(net.minecraft.world.level.block.Blocks.PINK_PETALS), vanilla(net.minecraft.world.level.block.Blocks.WILDFLOWERS),
                        vanilla(net.minecraft.world.level.block.Blocks.SUNFLOWER), vanilla(net.minecraft.world.level.block.Blocks.LILAC),
                        vanilla(net.minecraft.world.level.block.Blocks.ROSE_BUSH), vanilla(net.minecraft.world.level.block.Blocks.PEONY));
        tag(ModTags.Blocks.WILDFIRE_SHELTER).addTag(net.minecraft.tags.BlockTags.PLANKS).addTag(net.minecraft.tags.BlockTags.WOODEN_DOORS)
                .addTag(net.minecraft.tags.BlockTags.BEDS).addTag(net.minecraft.tags.BlockTags.WOOL).addTag(net.minecraft.tags.BlockTags.WOODEN_FENCES)
                .addTag(net.minecraft.tags.BlockTags.FENCE_GATES).addTag(net.minecraft.tags.BlockTags.WOODEN_STAIRS)
                .addTag(net.minecraft.tags.BlockTags.WOODEN_SLABS).addTag(net.minecraft.tags.BlockTags.WOODEN_TRAPDOORS)
                .addTag(net.minecraft.tags.BlockTags.CAMPFIRES).addTag(net.minecraft.tags.BlockTags.CANDLES)
                .addTag(net.minecraft.tags.BlockTags.ALL_SIGNS).addTag(net.neoforged.neoforge.common.Tags.Blocks.CHESTS)
                .addTag(net.neoforged.neoforge.common.Tags.Blocks.BARRELS).addTag(net.neoforged.neoforge.common.Tags.Blocks.GLASS_BLOCKS)
                .addTag(net.neoforged.neoforge.common.Tags.Blocks.GLASS_PANES)
                .add(vanilla(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE), vanilla(net.minecraft.world.level.block.Blocks.FURNACE),
                        vanilla(net.minecraft.world.level.block.Blocks.SMOKER), vanilla(net.minecraft.world.level.block.Blocks.BLAST_FURNACE),
                        vanilla(net.minecraft.world.level.block.Blocks.BOOKSHELF), vanilla(net.minecraft.world.level.block.Blocks.LECTERN),
                        vanilla(net.minecraft.world.level.block.Blocks.TORCH), vanilla(net.minecraft.world.level.block.Blocks.WALL_TORCH),
                        vanilla(net.minecraft.world.level.block.Blocks.LANTERN), vanilla(net.minecraft.world.level.block.Blocks.HAY_BLOCK),
                        vanilla(net.minecraft.world.level.block.Blocks.LADDER), vanilla(net.minecraft.world.level.block.Blocks.BELL),
                        vanilla(net.minecraft.world.level.block.Blocks.COMPOSTER), vanilla(net.minecraft.world.level.block.Blocks.LOOM),
                        vanilla(net.minecraft.world.level.block.Blocks.CARTOGRAPHY_TABLE), vanilla(net.minecraft.world.level.block.Blocks.FLETCHING_TABLE),
                        vanilla(net.minecraft.world.level.block.Blocks.SMITHING_TABLE), vanilla(net.minecraft.world.level.block.Blocks.STONECUTTER),
                        vanilla(net.minecraft.world.level.block.Blocks.GRINDSTONE), vanilla(net.minecraft.world.level.block.Blocks.FARMLAND),
                        vanilla(net.minecraft.world.level.block.Blocks.DIRT_PATH));
    }

    private static net.minecraft.resources.ResourceKey<Block> vanilla(Block block) {
        return block.builtInRegistryHolder().key();
    }

    /**
     * Seit 26.3 entscheiden Tags, welche Blöcke Bewegung aufhalten: Höhenkarten (worauf Bäume und Pflanzen gesetzt
     * werden), Ersticken, Wasserlauf, Teleport-Ziele. Alle festen Blöcke der Mod (außer Laub, das über
     * {@code #leaves} dazugehört) kommen deshalb in {@code #blocks_motion_no_leaves} – genau die, die nach der alten
     * Regel als fest galten.
     */
    private void motionBlocking() {
        TagAppender<Block> appender = tag(BlockTags.BLOCKS_MOTION_NO_LEAVES);
        int count = 0;
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            if (block instanceof net.minecraft.world.level.block.LeavesBlock) {
                continue;
            }
            net.minecraft.world.level.block.state.BlockState state = block.defaultBlockState();
            state.initCache();
            if (state.isSolid()) {
                appender.add(entry.getKey());
                count++;
            }
        }
        KingdomsAtWar.LOGGER.info("[Datagen] {} feste Blöcke in #blocks_motion_no_leaves", count);
    }

    /** Die Meereshölzer (0.92): wie Glimmerholz in alle Holz-Tags. */
    private void seaWoods() {
        for (io.github.sirschrolli.kingdomsatwar.registry.SeaWoods.SeaWood wood : io.github.sirschrolli.kingdomsatwar.registry.SeaWoods.ALL) {
            add(BlockTags.MINEABLE_WITH_HOE, wood.leaves);
            add(BlockTags.MINEABLE_WITH_AXE, wood.log, wood.wood, wood.strippedLog, wood.strippedWood, wood.door, wood.trapdoor, wood.fence,
                    wood.fenceGate);
            add(BlockTags.SWORD_EFFICIENT, wood.leaves, wood.sapling);
            add(wood.logsTag, wood.log, wood.wood, wood.strippedLog, wood.strippedWood);
            tag(BlockItemTags.LOGS_THAT_BURN.block()).addTag(wood.logsTag);
            tag(BlockTags.LOGS).addTag(wood.logsTag);
            add(BlockItemTags.PLANKS.block(), wood.planks.base());
            add(BlockItemTags.WOODEN_STAIRS.block(), wood.planks.stairs());
            add(BlockItemTags.WOODEN_SLABS.block(), wood.planks.slab());
            add(BlockItemTags.WOODEN_DOORS.block(), wood.door);
            add(BlockItemTags.WOODEN_TRAPDOORS.block(), wood.trapdoor);
            add(BlockItemTags.WOODEN_FENCES.block(), wood.fence);
            add(BlockItemTags.FENCE_GATES.block(), wood.fenceGate);
            add(BlockTags.LEAVES, wood.leaves);
            add(BlockItemTags.SAPLINGS.block(), wood.sapling);
            add(BlockTags.FLOWER_POTS, wood.pottedSapling);
        }
    }

    @SafeVarargs
    private void add(TagKey<Block> tag, DeferredBlock<? extends Block>... blocks) {
        TagAppender<Block> appender = tag(tag);
        for (DeferredBlock<? extends Block> block : blocks) {
            appender.add(block.key());
        }
    }
}
