package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.WonderGround;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.Wonders;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Bauwerke von 2.0: Jedes Musterstück wird auf seinem Grund gebaut (weit draußen, jedes an seinem Platz) und muss
 * seine Truhen haben – mit Beute, die es gibt – und seine Kennzeichen: die Käselaibe der Sennhütte, das Boot und die
 * Schmuggler in der Höhle, die Bienenstöcke der Imkerei, den Spawner im Hünengrab, Braustände und Bücher im Alchemistenturm,
 * die Räucheröfen der Jagdhütte …
 */
final class WonderGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();

    /** Ein Kennzeichen: so viele Blöcke dieser Art mindestens. */
    private record Mark(Supplier<Block> block, int min) {}

    /** Bewohner: so viele Wesen dieser Art mindestens. */
    private record Dweller(Supplier<EntityType<?>> type, int min) {}

    private static final Map<SiteKind, List<Mark>> MARKS = new EnumMap<>(SiteKind.class);
    private static final Map<SiteKind, List<Dweller>> DWELLERS = new EnumMap<>(SiteKind.class);

    static {
        MARKS.put(SiteKind.SENN_HUT, List.of(new Mark(() -> Cuisine.CHEESE_WHEEL.get(), 10), new Mark(() -> Blocks.BELL, 1),
                new Mark(() -> Blocks.WATER_CAULDRON, 1)));
        DWELLERS.put(SiteKind.SENN_HUT, List.of(new Dweller(() -> ModEntities.CATTLE.get(), 2), new Dweller(() -> ModEntities.FARM_GOAT.get(), 1)));
        MARKS.put(SiteKind.SMUGGLER_COVE, List.of(new Mark(() -> Blocks.WATER, 40), new Mark(() -> Blocks.CARTOGRAPHY_TABLE, 1),
                new Mark(() -> Blocks.STONE_BRICK_STAIRS, 8)));
        DWELLERS.put(SiteKind.SMUGGLER_COVE, List.of(new Dweller(() -> ModEntities.BANDIT.get(), 2),
                new Dweller(() -> ModEntities.BANDIT_ARCHER.get(), 1), new Dweller(() -> net.minecraft.world.entity.EntityTypes.OAK_BOAT, 1)));
        // unter der Erde (seit 2.0)
        MARKS.put(SiteKind.CRYSTAL_GROTTO, List.of(new Mark(() -> Blocks.AMETHYST_BLOCK, 30), new Mark(() -> Blocks.CALCITE, 60),
                new Mark(() -> Blocks.WATER, 8), new Mark(() -> Blocks.POINTED_DRIPSTONE, 2)));
        DWELLERS.put(SiteKind.CRYSTAL_GROTTO, List.of(new Dweller(() -> ModEntities.ZOMBIE.get(), 1), new Dweller(() -> ModEntities.BAT.get(), 2)));
        MARKS.put(SiteKind.FORGOTTEN_VAULT, List.of(new Mark(() -> Blocks.IRON_BARS, 12), new Mark(() -> Blocks.SPAWNER, 1),
                new Mark(() -> Blocks.CRACKED_STONE_BRICKS, 4), new Mark(() -> Blocks.STONE_BRICK_STAIRS, 10)));
        DWELLERS.put(SiteKind.FORGOTTEN_VAULT, List.of(new Dweller(() -> ModEntities.SKELETON.get(), 2), new Dweller(() -> ModEntities.ZOMBIE.get(), 1)));
        MARKS.put(SiteKind.APIARY, List.of(new Mark(() -> Blocks.BEEHIVE, 6), new Mark(() -> Blocks.HONEYCOMB_BLOCK, 2),
                new Mark(() -> Blocks.HAY_BLOCK, 8)));
        DWELLERS.put(SiteKind.APIARY, List.of(new Dweller(() -> ModEntities.BEE.get(), 3)));
        MARKS.put(SiteKind.BARROW, List.of(new Mark(() -> Blocks.SPAWNER, 1), new Mark(() -> Blocks.DECORATED_POT, 3),
                new Mark(() -> Blocks.SKELETON_SKULL, 2), new Mark(() -> Blocks.TUFF, 10)));
        MARKS.put(SiteKind.ALCHEMIST_TOWER, List.of(new Mark(() -> Blocks.BREWING_STAND, 2), new Mark(() -> Blocks.BOOKSHELF, 6),
                new Mark(() -> Blocks.LAVA_CAULDRON, 1), new Mark(() -> Blocks.NETHER_WART, 2)));
        DWELLERS.put(SiteKind.ALCHEMIST_TOWER, List.of(new Dweller(() -> ModEntities.WITCH.get(), 1)));
        MARKS.put(SiteKind.HUNTING_LODGE, List.of(new Mark(() -> Blocks.SMOKER, 2), new Mark(() -> Blocks.FLETCHING_TABLE, 1),
                new Mark(() -> Blocks.LADDER, 4), new Mark(() -> Blocks.STRAW_BED, 2)));
        // Unterwelt
        MARKS.put(SiteKind.EMBER_DUNGEON, List.of(new Mark(() -> Blocks.IRON_BARS, 20), new Mark(() -> Blocks.SOUL_CAMPFIRE, 4),
                new Mark(() -> Blocks.SPAWNER, 1), new Mark(() -> Blocks.LAVA_CAULDRON, 2)));
        DWELLERS.put(SiteKind.EMBER_DUNGEON, List.of(new Dweller(() -> ModEntities.WITHER_SKELETON.get(), 2), new Dweller(() -> ModEntities.GORRAK.get(), 1)));
        MARKS.put(SiteKind.STRIDER_RANCH, List.of(new Mark(() -> Cuisine.EMBER_PEPPERS.get(), 6), new Mark(() -> Blocks.NETHER_BRICK_FENCE, 20),
                new Mark(() -> Blocks.LAVA_CAULDRON, 1)));
        DWELLERS.put(SiteKind.STRIDER_RANCH, List.of(new Dweller(() -> ModEntities.STRIDER.get(), 3), new Dweller(() -> ModEntities.PIGLIN.get(), 1)));
        MARKS.put(SiteKind.WART_BREWERY, List.of(new Mark(() -> Blocks.NETHER_WART, 20), new Mark(() -> Blocks.BREWING_STAND, 2),
                new Mark(() -> Blocks.WATER_CAULDRON, 2)));
        DWELLERS.put(SiteKind.WART_BREWERY, List.of(new Dweller(() -> ModEntities.PIGLIN.get(), 2)));
        MARKS.put(SiteKind.SOUL_CHAPEL, List.of(new Mark(() -> Blocks.BELL, 1), new Mark(() -> Blocks.SOUL_CAMPFIRE, 2),
                new Mark(() -> Blocks.CRIMSON_STAIRS, 12)));
        DWELLERS.put(SiteKind.SOUL_CHAPEL, List.of(new Dweller(() -> ModEntities.SKELETON.get(), 2)));
        MARKS.put(SiteKind.GOLD_MINE, List.of(new Mark(() -> Blocks.NETHER_GOLD_ORE, 10), new Mark(() -> Blocks.BLAST_FURNACE, 2),
                new Mark(() -> Blocks.RAIL, 5), new Mark(() -> Blocks.GOLD_BLOCK, 2)));
        DWELLERS.put(SiteKind.GOLD_MINE, List.of(new Dweller(() -> ModEntities.PIGLIN.get(), 3), new Dweller(() -> ModEntities.PIGLIN_BRUTE.get(), 1),
                new Dweller(() -> net.minecraft.world.entity.EntityTypes.CHEST_MINECART, 1)));
        MARKS.put(SiteKind.BROKEN_BRIDGE, List.of(new Mark(() -> Blocks.NETHER_BRICK_FENCE, 20), new Mark(() -> Blocks.RED_NETHER_BRICKS, 30),
                new Mark(() -> Blocks.SOUL_LANTERN, 8)));
        DWELLERS.put(SiteKind.BROKEN_BRIDGE, List.of(new Dweller(() -> ModEntities.BLAZE.get(), 2), new Dweller(() -> ModEntities.WITHER_SKELETON.get(), 1)));
        // End
        MARKS.put(SiteKind.AIRSHIP_WRECK, List.of(new Mark(() -> Blocks.CARTOGRAPHY_TABLE, 1), new Mark(() -> Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE), 10),
                new Mark(() -> Blocks.STRIPPED_DARK_OAK_LOG, 6)));
        DWELLERS.put(SiteKind.AIRSHIP_WRECK, List.of(new Dweller(() -> ModEntities.ENDERMAN.get(), 2), new Dweller(() -> ModEntities.ENDERMITE.get(), 2)));
        MARKS.put(SiteKind.CHORUS_GARDEN, List.of(new Mark(() -> Cuisine.FLOAT_BERRY_BUSH.get(), 4), new Mark(() -> Blocks.CHORUS_PLANT, 5),
                new Mark(() -> Blocks.PURPUR_PILLAR, 4), new Mark(() -> Blocks.END_ROD, 4)));
        DWELLERS.put(SiteKind.CHORUS_GARDEN, List.of(new Dweller(() -> ModEntities.ENDERMAN.get(), 1), new Dweller(() -> ModEntities.CHORUS_WARDEN.get(), 1)));
        MARKS.put(SiteKind.PURPUR_WATCHTOWER, List.of(new Mark(() -> Blocks.PURPUR_STAIRS, 20), new Mark(() -> Blocks.PURPUR_PILLAR, 30),
                new Mark(() -> Blocks.END_ROD, 8), new Mark(() -> Blocks.STAINED_GLASS_PANE.pick(net.minecraft.world.item.DyeColor.MAGENTA), 6)));
        DWELLERS.put(SiteKind.PURPUR_WATCHTOWER, List.of(new Dweller(() -> ModEntities.SHULKER.get(), 2)));
        MARKS.put(SiteKind.VOID_ANGLER, List.of(new Mark(() -> Blocks.SPRUCE_PLANKS, 20), new Mark(() -> Blocks.SMOKER, 1), new Mark(() -> Blocks.IRON_CHAIN, 10),
                new Mark(() -> Blocks.SOUL_LANTERN, 4)));
        DWELLERS.put(SiteKind.VOID_ANGLER, List.of(new Dweller(() -> ModEntities.ENDERMAN.get(), 1), new Dweller(() -> ModEntities.ENDERMITE.get(), 1)));
        MARKS.put(SiteKind.END_QUARRY, List.of(new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.PhaseGear.PHASIT_ORE.get(), 3),
                new Mark(() -> Blocks.STONECUTTER, 2), new Mark(() -> Blocks.RAIL, 5), new Mark(() -> Blocks.LADDER, 8)));
        DWELLERS.put(SiteKind.END_QUARRY, List.of(new Dweller(() -> ModEntities.ENDERMAN.get(), 2),
                new Dweller(() -> net.minecraft.world.entity.EntityTypes.CHEST_MINECART, 1)));
        MARKS.put(SiteKind.DRAGON_GRAVE, List.of(new Mark(() -> Blocks.BONE_BLOCK, 150), new Mark(() -> Blocks.CRYING_OBSIDIAN, 2),
                new Mark(() -> Blocks.OBSIDIAN, 20), new Mark(() -> Blocks.END_ROD, 5)));
        DWELLERS.put(SiteKind.DRAGON_GRAVE, List.of(new Dweller(() -> ModEntities.ENDERMITE.get(), 3), new Dweller(() -> ModEntities.RIFT_HOUND.get(), 1)));
        // Schattenwelt
        MARKS.put(SiteKind.ISLAND_MONASTERY, List.of(new Mark(() -> Blocks.BELL, 1), new Mark(() -> Blocks.LECTERN, 3), new Mark(() -> Blocks.BOOKSHELF, 6),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.DUSKGRAIN.get(), 4)));
        DWELLERS.put(SiteKind.ISLAND_MONASTERY, List.of(new Dweller(() -> ModEntities.UMBRER.get(), 2)));
        MARKS.put(SiteKind.NIGHT_CARAVAN, List.of(new Mark(() -> Blocks.SOUL_CAMPFIRE, 1), new Mark(() -> Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.PURPLE), 8),
                new Mark(() -> Blocks.HAY_BLOCK, 2)));
        DWELLERS.put(SiteKind.NIGHT_CARAVAN, List.of(new Dweller(() -> ModEntities.UMBRER.get(), 2), new Dweller(() -> ModEntities.UMBRER_GUARD.get(), 2),
                new Dweller(() -> ModEntities.MOON_STAG.get(), 2)));
        MARKS.put(SiteKind.MOON_WELL, List.of(new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.MOONSILVER_BLOCK.get(), 10),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.MOON_LANTERN.get(), 12), new Mark(() -> Blocks.WATER, 20)));
        DWELLERS.put(SiteKind.MOON_WELL, List.of(new Dweller(() -> ModEntities.GLIMMER_MOTH.get(), 2)));
        MARKS.put(SiteKind.HERB_HUT, List.of(new Mark(() -> Blocks.BREWING_STAND, 1), new Mark(() -> Blocks.WATER_CAULDRON, 2),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.SOUL_BERRY_BUSH.get(), 4),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.GLIMMER_VINES.get(), 3)));
        DWELLERS.put(SiteKind.HERB_HUT, List.of(new Dweller(() -> ModEntities.GLIMMER_MOTH.get(), 2), new Dweller(() -> ModEntities.UMBRER.get(), 1)));
        MARKS.put(SiteKind.SHADOW_LIBRARY, List.of(new Mark(() -> Blocks.BOOKSHELF, 150), new Mark(() -> Blocks.ENCHANTING_TABLE, 1),
                new Mark(() -> Blocks.LECTERN, 4), new Mark(() -> Blocks.DEEPSLATE_TILE_STAIRS, 60)));
        DWELLERS.put(SiteKind.SHADOW_LIBRARY, List.of(new Dweller(() -> ModEntities.SHADE_STALKER.get(), 1), new Dweller(() -> ModEntities.GLIMMER_MOTH.get(), 2),
                new Dweller(() -> ModEntities.SHADOW_ARCHIVIST.get(), 1)));
        MARKS.put(SiteKind.SKY_HERMITAGE, List.of(new Mark(() -> Blocks.LIGHTNING_ROD.waxed().unaffected(), 2), new Mark(() -> Blocks.CARTOGRAPHY_TABLE, 1),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks.SHADOW_STONE.base().get(), 200)));
        DWELLERS.put(SiteKind.SKY_HERMITAGE, List.of(new Dweller(() -> ModEntities.UMBRER.get(), 1), new Dweller(() -> ModEntities.GLIMMER_MOTH.get(), 2)));
        // Leere
        MARKS.put(SiteKind.VOID_BEACON, List.of(new Mark(() -> Blocks.SEA_LANTERN, 2), new Mark(() -> Blocks.IRON_BARS, 20),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.ASTRAL_PILLAR.get(), 20), new Mark(() -> Blocks.SOUL_CAMPFIRE, 2)));
        DWELLERS.put(SiteKind.VOID_BEACON, List.of(new Dweller(() -> ModEntities.STAR_RAY.get(), 2), new Dweller(() -> ModEntities.DISTORTLING.get(), 1),
                new Dweller(() -> ModEntities.VOID_KEEPER.get(), 1)));
        MARKS.put(SiteKind.WORLD_ARCHIVE, List.of(new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.ASTRAL_PILLAR.get(), 40), new Mark(() -> Blocks.GLASS, 10),
                new Mark(() -> Blocks.CHISELED_BOOKSHELF, 5), new Mark(() -> Blocks.MOSS_BLOCK, 3)));
        DWELLERS.put(SiteKind.WORLD_ARCHIVE, List.of(new Dweller(() -> ModEntities.SHARD_WARDEN.get(), 1), new Dweller(() -> ModEntities.DISTORTLING.get(), 2)));
        MARKS.put(SiteKind.STAR_RAFT, List.of(new Mark(() -> Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE), 10),
                new Mark(() -> Blocks.DARK_OAK_LOG, 60), new Mark(() -> Blocks.IRON_CHAIN, 10), new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_CRYSTAL.get(), 2)));
        DWELLERS.put(SiteKind.STAR_RAFT, List.of(new Dweller(() -> ModEntities.STAR_RAY.get(), 2)));
        MARKS.put(SiteKind.SKY_STAIRS, List.of(new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.ASTRAL_MARBLE_BRICKS.base().get(), 150), new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_CRYSTAL.get(), 1),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.STAR_VINES.get(), 3)));
        DWELLERS.put(SiteKind.SKY_STAIRS, List.of(new Dweller(() -> ModEntities.SHARD_WARDEN.get(), 1), new Dweller(() -> ModEntities.STAR_RAY.get(), 2)));
        MARKS.put(SiteKind.STAR_FOUNTAIN, List.of(new Mark(() -> Blocks.WATER, 40), new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.ASTRAL_PILLAR.get(), 30),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_BLOOM.get(), 6), new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks.VOID_CRYSTAL.get(), 1)));
        DWELLERS.put(SiteKind.STAR_FOUNTAIN, List.of(new Dweller(() -> ModEntities.DISTORTLING.get(), 2)));
        MARKS.put(SiteKind.STRANDED_CAMP, List.of(new Mark(() -> Blocks.OBSIDIAN, 8), new Mark(() -> Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE), 30),
                new Mark(() -> Blocks.CAMPFIRE, 1), new Mark(() -> Blocks.FARMLAND, 10)));
        DWELLERS.put(SiteKind.STRANDED_CAMP, List.of(new Dweller(() -> ModEntities.SKELETON.get(), 1), new Dweller(() -> ModEntities.DISTORTLING.get(), 1)));
        // Abgrund
        MARKS.put(SiteKind.INVERTED_HOUSE, List.of(new Mark(() -> Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.WHITE), 20), new Mark(() -> Blocks.BOOKSHELF, 4), new Mark(() -> Blocks.LADDER, 6),
                new Mark(() -> Blocks.GRASS_BLOCK, 30)));
        DWELLERS.put(SiteKind.INVERTED_HOUSE, List.of(new Dweller(() -> ModEntities.VEX.get(), 2)));
        MARKS.put(SiteKind.CHAIN_KEEP, List.of(new Mark(() -> Blocks.IRON_CHAIN, 40), new Mark(() -> Blocks.IRON_BARS, 10), new Mark(() -> Blocks.ANVIL, 1),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.CHISELED_CHAOS_STONE.get(), 2)));
        DWELLERS.put(SiteKind.CHAIN_KEEP, List.of(new Dweller(() -> ModEntities.SKELETON.get(), 3), new Dweller(() -> ModEntities.CHAIN_LORD.get(), 1)));
        MARKS.put(SiteKind.PILGRIM_REST, List.of(new Mark(() -> Blocks.CAKE, 1), new Mark(() -> Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.WHITE), 20), new Mark(() -> Blocks.CAMPFIRE, 2),
                new Mark(() -> Blocks.BED.pick(net.minecraft.world.item.DyeColor.BROWN), 4)));
        DWELLERS.put(SiteKind.PILGRIM_REST, List.of(new Dweller(() -> ModEntities.UMBRER.get(), 1)));
        MARKS.put(SiteKind.BELL_TOWER, List.of(new Mark(() -> Blocks.BELL, 5), new Mark(() -> Blocks.LADDER, 10), new Mark(() -> Blocks.STRIPPED_DARK_OAK_LOG, 30),
                new Mark(() -> Blocks.CUT_COPPER.waxed().exposed(), 8)));
        DWELLERS.put(SiteKind.BELL_TOWER, List.of(new Dweller(() -> ModEntities.VEX.get(), 2)));
        MARKS.put(SiteKind.TORN_BRIDGE, List.of(new Mark(() -> Blocks.SOUL_LANTERN, 5), new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.CHAOS_STONE_BRICKS.base().get(), 100),
                new Mark(() -> Blocks.CAVE_VINES, 4), new Mark(() -> Blocks.IRON_CHAIN, 10)));
        DWELLERS.put(SiteKind.TORN_BRIDGE, List.of(new Dweller(() -> ModEntities.SKELETON.get(), 2), new Dweller(() -> ModEntities.PHANTOM.get(), 1)));
        MARKS.put(SiteKind.FLOATING_GARDEN, List.of(new Mark(() -> Blocks.CHERRY_LEAVES, 20), new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks.LIFT_CRYSTAL.get(), 1),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.Cuisine.CHAOS_BEAN_BUSH.get(), 4), new Mark(() -> Blocks.WATER, 10)));
        MARKS.put(SiteKind.GALLEON, List.of(new Mark(() -> Blocks.DARK_OAK_PLANKS, 60), new Mark(() -> Blocks.POLISHED_BASALT, 8),
                new Mark(() -> Blocks.STRIPPED_DARK_OAK_LOG, 20)));
        DWELLERS.put(SiteKind.GALLEON, List.of(new Dweller(() -> ModEntities.DROWNED.get(), 2), new Dweller(() -> ModEntities.SHARK.get(), 1),
                new Dweller(() -> ModEntities.GHOST_CAPTAIN.get(), 1)));
        MARKS.put(SiteKind.FISHER_ISLE, List.of(new Mark(() -> Blocks.SAND, 100), new Mark(() -> Blocks.JUNGLE_LOG, 10),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SEA_GRAPE_PLANT.get(), 8), new Mark(() -> Blocks.COBWEB, 4)));
        DWELLERS.put(SiteKind.FISHER_ISLE, List.of(new Dweller(() -> ModEntities.MERMAID.get(), 1)));
        MARKS.put(SiteKind.DIVING_BELL, List.of(new Mark(() -> Blocks.CUT_COPPER.waxed().oxidized(), 15), new Mark(() -> Blocks.LADDER, 4),
                new Mark(() -> Blocks.GLASS, 8), new Mark(() -> Blocks.DARK_OAK_PLANKS, 20)));
        MARKS.put(SiteKind.RESEARCH_DOME, List.of(new Mark(() -> Blocks.GLASS, 100), new Mark(() -> Blocks.BOOKSHELF, 10), new Mark(() -> Blocks.IRON_DOOR, 2),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.Cuisine.SEA_GRAPE_PLANT.get(), 8)));
        DWELLERS.put(SiteKind.RESEARCH_DOME, List.of(new Dweller(() -> ModEntities.GLOW_JELLYFISH.get(), 1)));
        MARKS.put(SiteKind.TIDE_PILLARS, List.of(new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.TIDE_STONE_BRICKS.base().get(), 150),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks.CHISELED_TIDE_STONE.get(), 10)));
        DWELLERS.put(SiteKind.TIDE_PILLARS, List.of(new Dweller(() -> ModEntities.MERMAID.get(), 1), new Dweller(() -> ModEntities.TRITON.get(), 1)));
        MARKS.put(SiteKind.DRIFT_RAFT, List.of(new Mark(() -> Blocks.SPRUCE_LOG, 20), new Mark(() -> Blocks.CAMPFIRE, 1)));
        DWELLERS.put(SiteKind.DRIFT_RAFT, List.of(new Dweller(() -> ModEntities.SHARK.get(), 2)));
        MARKS.put(SiteKind.MUSHROOM_TEA_HOUSE, List.of(new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.ROSE_MUSHROOM_CAP.get(), 150),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.FAE_MUSHROOM_STEM.get(), 60), new Mark(() -> Blocks.CAKE, 2)));
        DWELLERS.put(SiteKind.MUSHROOM_TEA_HOUSE, List.of(new Dweller(() -> ModEntities.MUSHROOMLING.get(), 2)));
        MARKS.put(SiteKind.LAKE_PAVILION, List.of(new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.ROSE_GLIMMER_LEAVES.get(), 40),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.CHISELED_MOONSTONE.get(), 8),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.MOON_LILY.get(), 2)));
        DWELLERS.put(SiteKind.LAKE_PAVILION, List.of(new Dweller(() -> ModEntities.FAIRY.get(), 2)));
        MARKS.put(SiteKind.GINGERBREAD_HOUSE, List.of(new Mark(() -> Blocks.TERRACOTTA, 60), new Mark(() -> Blocks.IRON_BARS, 10),
                new Mark(() -> Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.RED), 6)));
        DWELLERS.put(SiteKind.GINGERBREAD_HOUSE, List.of(new Dweller(() -> ModEntities.WITCH.get(), 1)));
        MARKS.put(SiteKind.FAE_MARKET, List.of(new Mark(() -> Blocks.BREWING_STAND, 1), new Mark(() -> Blocks.JUKEBOX, 1), new Mark(() -> Blocks.CAKE, 2),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.CHISELED_MOONSTONE.get(), 4)));
        DWELLERS.put(SiteKind.FAE_MARKET, List.of(new Dweller(() -> ModEntities.FAIRY.get(), 3)));
        MARKS.put(SiteKind.PUMPKIN_CARRIAGE, List.of(new Mark(() -> Blocks.PUMPKIN, 80), new Mark(() -> Blocks.ATTACHED_PUMPKIN_STEM, 4),
                new Mark(() -> Blocks.GLAZED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.YELLOW), 4)));
        DWELLERS.put(SiteKind.PUMPKIN_CARRIAGE, List.of(new Dweller(() -> ModEntities.HARE.get(), 2), new Dweller(() -> ModEntities.FAIRY.get(), 1)));
        MARKS.put(SiteKind.THORN_CASTLE, List.of(new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks.THORN_HEDGE.get(), 40),
                // (seit 1.0 Beta 12 Schieferschindeln statt Tiefenschieferfliesen)
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.DARK_SLATE_SHINGLES.base().get(), 60),
                new Mark(() -> io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.DARK_SLATE_SHINGLES.stairs().get(), 100)));
        DWELLERS.put(SiteKind.THORN_CASTLE, List.of(new Dweller(() -> ModEntities.THORN_WIGHT.get(), 3), new Dweller(() -> ModEntities.THORN_QUEEN.get(), 1)));
        for (Wonders.Wonder wonder : Wonders.all()) {
            TESTS.add(ModGameTests.TEST_FUNCTIONS.register("wonder_" + wonder.kind().id(), () -> helper -> test(helper, wonder)));
        }
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("wonder_air_pockets", () -> WonderGameTests::airPockets));
    }

    private WonderGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void test(GameTestHelper helper, Wonders.Wonder wonder) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = new BlockPos(48000 + wonder.kind().ordinal() * 160, 140, 48000);
        SitePiece piece = WonderGround.build(level, wonder, origin);
        BoundingBox box = piece.getBoundingBox();
        BuildAudit.log(level, box, piece.origin(), "Wunder " + wonder.kind().id());
        // zur Fehlersuche: die Karte der Begehbarkeit (-Dkingdomsatwar.walkmap=id1,id2)
        if (List.of(System.getProperty("kingdomsatwar.walkmap", "").split(",")).contains(wonder.kind().id())) {
            List<String> rows = WalkAudit.map(level, box);
            BlockPos o = piece.origin();
            KingdomsAtWar.LOGGER.info("[Karte] {}: x {}..{} (Ursprung {}), y ab {} (Ursprung {})", wonder.kind().id(), box.minX() - o.getX(),
                    box.maxX() - o.getX(), o.getX(), box.minY() - o.getY(), o.getY());
            for (int i = 0; i < rows.size(); i++) {
                KingdomsAtWar.LOGGER.info("[Karte] {} z={} {}", wonder.kind().id(), box.minZ() + i - o.getZ(), rows.get(i));
            }
        }
        // Truhen und Fässer mit Beute, die es gibt
        int containers = 0;
        Map<Block, Integer> counts = new java.util.HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            Block block = level.getBlockState(pos).getBlock();
            counts.merge(block, 1, Integer::sum);
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity instanceof RandomizableContainer container && container.getLootTable() != null) {
                ResourceKey<LootTable> key = container.getLootTable();
                helper.assertTrue(level.getServer().reloadableRegistries().getLootTable(key) != LootTable.EMPTY,
                        wonder.kind().id() + ": Beute fehlt: " + key.identifier());
                containers++;
            }
        }
        helper.assertTrue(containers >= 1, wonder.kind().id() + ": keine Truhe mit Beute");
        helper.assertTrue(counts.getOrDefault(Blocks.AIR, 0) < box.getXSpan() * box.getYSpan() * box.getZSpan(), wonder.kind().id() + ": nichts gebaut");
        for (Mark mark : MARKS.getOrDefault(wonder.kind(), List.of())) {
            int n = counts.getOrDefault(mark.block().get(), 0);
            helper.assertTrue(n >= mark.min(), wonder.kind().id() + ": " + n + "× " + mark.block().get() + " (mindestens " + mark.min() + ")");
        }
        AABB area = AABB.of(box).inflate(2.0);
        for (Dweller dweller : DWELLERS.getOrDefault(wonder.kind(), List.of())) {
            int n = level.getEntities((Entity) null, area, e -> e.getType() == dweller.type().get()).size();
            helper.assertTrue(n >= dweller.min(), wonder.kind().id() + ": " + n + "× " + dweller.type().get().getDescription().getString()
                    + " (mindestens " + dweller.min() + ")");
        }
        // aufräumen: die Wesen fort (sie sollen keine anderen Tests stören)
        for (Entity e : level.getEntities((Entity) null, area, e -> !(e instanceof net.minecraft.world.entity.player.Player))) {
            e.discard();
        }
        helper.succeed();
    }
    private static Wonders.Wonder wonder(SiteKind kind) {
        return Wonders.all().stream().filter(w -> w.kind() == kind).findFirst().orElseThrow();
    }

    /**
     * Die Luftblasen im Urmeer bleiben trocken: In der Taucherglocke (unten offen) und in der Forscherkuppel (Eisentür) steht
     * auch nach hundert Ticks kein Wasser – unten in der Glocke aber schon, und im Becken der Kuppel auch.
     */
    private static void airPockets(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos bell = new BlockPos(48000, 140, 48800);
        BlockPos dome = new BlockPos(48160, 140, 48800);
        WonderGround.build(level, wonder(SiteKind.DIVING_BELL), bell);
        WonderGround.build(level, wonder(SiteKind.RESEARCH_DOME), dome);
        helper.runAfterDelay(100, () -> {
            for (int[] p : new int[][] {{1, 5, 0}, {0, 7, 0}, {-1, 6, 1}, {2, 5, -1}, {0, 9, 0}, {0, 4, -1}, {1, 8, -1}}) {
                helper.assertTrue(level.getFluidState(bell.offset(p[0], p[1], p[2])).isEmpty(), "Taucherglocke geflutet bei " + java.util.Arrays.toString(p));
            }
            helper.assertTrue(level.getFluidState(bell.offset(1, 3, 1)).is(net.minecraft.tags.FluidTags.WATER), "Taucherglocke unten nicht offen");
            for (int[] p : new int[][] {{4, 1, 0}, {0, 1, 5}, {0, 1, 8}, {0, 2, 10}, {-3, 2, -3}, {0, 6, 0}, {3, 6, 3}, {-5, 3, 3}}) {
                helper.assertTrue(level.getFluidState(dome.offset(p[0], p[1], p[2])).isEmpty(), "Forscherkuppel geflutet bei " + java.util.Arrays.toString(p));
            }
            helper.assertTrue(level.getFluidState(dome.offset(0, 2, 0)).is(net.minecraft.tags.FluidTags.WATER), "Becken der Forscherkuppel leer");
            AABB area = new AABB(bell).inflate(80);
            for (Entity e : level.getEntities((Entity) null, area.minmax(new AABB(dome).inflate(80)), e -> !(e instanceof net.minecraft.world.entity.player.Player))) {
                e.discard();
            }
            helper.succeed();
        });
    }
}
