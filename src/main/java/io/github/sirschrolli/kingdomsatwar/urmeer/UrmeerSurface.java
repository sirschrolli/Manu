package io.github.sirschrolli.kingdomsatwar.urmeer;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.material.VanillaMaterialConditions;
import net.minecraft.data.worldgen.material.VanillaMaterialRules;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.material.MaterialRules;
import net.minecraft.world.level.levelgen.material.condition.MaterialCondition;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;

/**
 * Die Oberflächen des Urmeers: Sand mit Flecken aus Kies und Ton auf dem weiten Grund, heller Sand und Kalkstein auf den
 * Korallenbänken, Abgrundsand und Abgrundstein in den Gräben; auf den Inseln Strände aus Sand, darüber Gras, an steilen
 * Hängen nackter Fels. Seit 2.0 auch ganz unten: Schlotgestein und Schwefel, Knochensand, Leuchtschlick und Kristall, darunter Druckstein.
 */
public final class UrmeerSurface {
    public static final ResourceKey<MaterialRule> SURFACE = ResourceKey.create(Registries.MATERIAL_RULE, KingdomsAtWar.id("urmeer"));

    private UrmeerSurface() {}

    private static MaterialRule state(Block block) {
        return MaterialRules.state(block.defaultBlockState());
    }

    public static void bootstrap(BootstrapContext<MaterialRule> context) {
        HolderGetter<MaterialRule> rules = context.lookup(Registries.MATERIAL_RULE);
        HolderGetter<MaterialCondition> conditions = context.lookup(Registries.MATERIAL_CONDITION);
        HolderGetter<Biome> biomes = context.lookup(Registries.BIOME);

        MaterialRule stone = state(SeaBlocks.TIDE_STONE.base().get());
        MaterialRule sand = state(Blocks.SAND);
        MaterialRule sandstone = state(Blocks.SANDSTONE);
        MaterialRule gravel = state(Blocks.GRAVEL);
        MaterialRule clay = state(Blocks.CLAY);
        MaterialRule calcite = state(Blocks.CALCITE);
        MaterialRule grass = state(Blocks.GRASS_BLOCK);
        MaterialRule dirt = state(Blocks.DIRT);
        MaterialRule abyssSand = state(ModBlocks.ABYSSAL_SAND.get());
        MaterialRule abyssStone = state(ModBlocks.ABYSSAL_STONE.base().get());

        MaterialCondition onFloor = MaterialRules.getCondition(conditions, VanillaMaterialConditions.ON_FLOOR);
        MaterialCondition underFloor = MaterialRules.getCondition(conditions, VanillaMaterialConditions.UNDER_FLOOR);
        MaterialCondition notUnderwater = MaterialRules.getCondition(conditions, VanillaMaterialConditions.NOT_UNDERWATER);
        MaterialCondition steep = MaterialRules.steep();
        // Strand: bis drei Blöcke über dem Meeresspiegel
        MaterialCondition beachHigh = MaterialRules.not(MaterialRules.yBlockCheck(VerticalAnchor.absolute(UrmeerTerrain.SEA_LEVEL + 3), 0));
        MaterialCondition deepDown = MaterialRules.not(MaterialRules.yBlockCheck(VerticalAnchor.absolute(UrmeerTerrain.FLOOR - 18), 0));

        MaterialRule seabed = MaterialRules.sequence(
                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(UrmeerTerrain.PATCHES, 0.5), clay),
                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(UrmeerTerrain.SURFACE, -0.3, 0.12), gravel),
                sand);
        MaterialRule reefBed = MaterialRules.sequence(
                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(UrmeerTerrain.PATCHES, 0.45), calcite),
                sand);
        // die Perlmuttgründe (0.92): heller Sand mit Kalkflecken
        MaterialRule pearlBed = MaterialRules.sequence(
                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(UrmeerTerrain.PATCHES, 0.2), calcite),
                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(UrmeerTerrain.SURFACE, 0.35, 0.6), state(Blocks.SMOOTH_SANDSTONE)),
                sand);
        MaterialRule trenchBed = MaterialRules.sequence(
                MaterialRules.ifTrue(steep, abyssStone),
                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(UrmeerTerrain.PATCHES, 0.35), abyssStone),
                abyssSand);
        // ganz unten (2.0): jede Landschaft hat ihren eigenen Grund; steile Wände und Findlinge sind nackter Druckstein
        MaterialRule pressure = state(DeepBlocks.PRESSURE_STONE.base().get());
        MaterialRule ventBed = MaterialRules.sequence(
                MaterialRules.ifTrue(steep, pressure),
                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(UrmeerTerrain.PATCHES, 0.42), state(SeaBlocks.SULFUR_CRUST.get())),
                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(UrmeerTerrain.SURFACE, -0.15, 0.3), state(Blocks.SMOOTH_BASALT)),
                state(SeaBlocks.VENT_ROCK.get()));
        MaterialRule boneBed = MaterialRules.sequence(
                MaterialRules.ifTrue(steep, pressure),
                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(UrmeerTerrain.PATCHES, 0.5), abyssSand),
                state(DeepBlocks.BONE_SAND.get()));
        MaterialRule lanternBed = MaterialRules.sequence(
                MaterialRules.ifTrue(steep, abyssStone),
                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(UrmeerTerrain.SURFACE, 0.1, 0.55), abyssSand),
                state(DeepBlocks.LANTERN_SILT.get()));
        MaterialRule crystalBed = MaterialRules.sequence(
                MaterialRules.ifTrue(steep, pressure),
                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(UrmeerTerrain.PATCHES, 0.62), state(DeepBlocks.DEEP_CRYSTAL.get())),
                MaterialRules.ifTrue(MaterialRules.noiseCondition2d(UrmeerTerrain.SURFACE, 0.3, 0.7), abyssSand),
                pressure);
        MaterialRule island = MaterialRules.sequence(
                MaterialRules.ifTrue(steep, stone),
                MaterialRules.ifTrue(beachHigh, sand),
                MaterialRules.ifTrue(notUnderwater, grass),
                sand);

        MaterialRule floor = MaterialRules.sequence(
                MaterialRules.ifTrue(MaterialRules.isBiome(biomes, UrmeerBiomes.VENT_FIELDS), ventBed),
                MaterialRules.ifTrue(MaterialRules.isBiome(biomes, UrmeerBiomes.BONE_FIELDS), boneBed),
                MaterialRules.ifTrue(MaterialRules.isBiome(biomes, UrmeerBiomes.LANTERN_GARDENS), lanternBed),
                MaterialRules.ifTrue(MaterialRules.isBiome(biomes, UrmeerBiomes.CRYSTAL_CHASM), crystalBed),
                MaterialRules.ifTrue(MaterialRules.isBiome(biomes, UrmeerBiomes.TRENCH, UrmeerBiomes.GLOW_DEPTHS), trenchBed),
                MaterialRules.ifTrue(deepDown, trenchBed),
                MaterialRules.ifTrue(notUnderwater, island),
                MaterialRules.ifTrue(steep, stone),
                MaterialRules.ifTrue(MaterialRules.isBiome(biomes, UrmeerBiomes.REEF, UrmeerBiomes.CORAL_GARDEN), reefBed),
                MaterialRules.ifTrue(MaterialRules.isBiome(biomes, UrmeerBiomes.PEARL_GROUNDS), pearlBed),
                seabed);
        MaterialRule under = MaterialRules.sequence(
                // unter dem Sand und dem Schlick der Tiefe liegt ihr Fels (im Übergang entscheidet die Höhe, siehe unten)
                MaterialRules.ifTrue(MaterialRules.isBiome(biomes, UrmeerBiomes.BONE_FIELDS), MaterialRules.ifTrue(MaterialRules.not(steep), state(DeepBlocks.BONE_SAND.get()))),
                MaterialRules.ifTrue(MaterialRules.isBiome(biomes, UrmeerBiomes.LANTERN_GARDENS), abyssStone),
                MaterialRules.ifTrue(MaterialRules.isBiome(biomes, UrmeerBiomes.VENT_FIELDS, UrmeerBiomes.CRYSTAL_CHASM), pressure),
                MaterialRules.ifTrue(steep, stone),
                MaterialRules.ifTrue(MaterialRules.isBiome(biomes, UrmeerBiomes.TRENCH, UrmeerBiomes.GLOW_DEPTHS), abyssStone),
                MaterialRules.ifTrue(deepDown, abyssStone),
                MaterialRules.ifTrue(MaterialRules.isBiome(biomes, UrmeerBiomes.ISLES), MaterialRules.sequence(
                        MaterialRules.ifTrue(beachHigh, sandstone), dirt)),
                sandstone);

        context.register(SURFACE, MaterialRules.sequence(
                MaterialRules.getRule(rules, VanillaMaterialRules.BEDROCK_FLOOR),
                MaterialRules.ifTrue(onFloor, floor),
                MaterialRules.ifTrue(underFloor, under),
                // ab hier hat das Meer den Gezeitenstein zu Druckstein zusammengepresst
                MaterialRules.ifTrue(MaterialRules.verticalGradient("kingdomsatwar:pressure_stone", VerticalAnchor.absolute(UrmeerBiomes.MIDNIGHT),
                        VerticalAnchor.absolute(UrmeerBiomes.MIDNIGHT + 24)), pressure)));
    }
}
