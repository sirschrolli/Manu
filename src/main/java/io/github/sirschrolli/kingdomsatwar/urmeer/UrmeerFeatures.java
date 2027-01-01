package io.github.sirschrolli.kingdomsatwar.urmeer;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.SeaGear;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.BlackSmokerFeature;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.CrystalSpireFeature;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.LanternForestFeature;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.SeaArchFeature;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.SeabedPatchFeature;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.WallCrystalFeature;
import io.github.sirschrolli.kingdomsatwar.urmeer.feature.WhaleFallFeature;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.feature.BlockReplacement;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.HeightmapPlacement;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;

/**
 * Was im Urmeer zusätzlich entsteht (seit 0.97): Adern aus Aquamarinerz im Gezeitenstein – überall unter dem Grund, offen an
 * Felsnadeln, steilen Hängen und Inseln – und auf dem Meeresgrund Findlinge aus Gezeitenstein, aus denen Aquamarin schimmert. Seit 2.0 auch alles, was
 * ganz unten steht: schwarze Raucher, Walgerippe, Laternenhaine und Kristalltürme.
 */
public final class UrmeerFeatures {
    public static final ResourceKey<Feature> ORE_AQUAMARINE = ResourceKey.create(Registries.FEATURE, KingdomsAtWar.id("urmeer/ore_aquamarine"));
    public static final ResourceKey<PlacedFeature> ORE_AQUAMARINE_PLACED = ResourceKey.create(Registries.PLACED_FEATURE,
            KingdomsAtWar.id("urmeer/ore_aquamarine"));
    public static final ResourceKey<Feature> AQUAMARINE_ROCKS = ResourceKey.create(Registries.FEATURE, KingdomsAtWar.id("urmeer/aquamarine_rocks"));
    public static final ResourceKey<PlacedFeature> AQUAMARINE_ROCKS_PLACED = ResourceKey.create(Registries.PLACED_FEATURE,
            KingdomsAtWar.id("urmeer/aquamarine_rocks"));
    /** Seesilber (seit 2.0): kleine Adern im Gezeitenstein am Grund. */
    public static final ResourceKey<Feature> ORE_SEA_SILVER = ResourceKey.create(Registries.FEATURE, KingdomsAtWar.id("urmeer/ore_sea_silver"));
    public static final ResourceKey<PlacedFeature> ORE_SEA_SILVER_PLACED = ResourceKey.create(Registries.PLACED_FEATURE,
            KingdomsAtWar.id("urmeer/ore_sea_silver"));
    // ---- ganz unten (seit 2.0)
    public static final Deep BLACK_SMOKERS = deep("black_smokers");
    public static final Deep WHALE_FALLS = deep("whale_falls");
    public static final Deep LANTERN_FORESTS = deep("lantern_forests");
    public static final Deep LANTERN_MEADOWS = deep("lantern_meadows");
    public static final Deep CRYSTAL_SPIRES = deep("crystal_spires");
    public static final Deep CRYSTAL_BEDS = deep("crystal_beds");
    public static final Deep WALL_CRYSTALS = deep("wall_crystals");
    public static final Deep BONE_CORALS = deep("bone_corals");
    public static final Deep WORM_BEDS = deep("worm_beds");
    public static final Deep SPARSE_LANTERNS = deep("sparse_lanterns");
    // ---- im Tiefseegraben und in der Leuchtenden Tiefe (die Felder der flachen Meere wachsen nur bis 64 Blöcke unter den Wellen)
    public static final Deep SEA_ARCHES = deep("sea_arches");
    public static final Deep LONE_WHALE_FALLS = deep("lone_whale_falls");
    public static final Deep GLOW_MEADOWS = deep("glow_meadows");
    public static final Deep VENT_CLUSTERS = deep("vent_clusters");
    public static final Deep TWILIGHT_FERNS = deep("twilight_ferns");

    /** Ein Landschaftsteil und wo er entsteht (beide heißen gleich). */
    public record Deep(ResourceKey<Feature> feature, ResourceKey<PlacedFeature> placed) {}

    private static Deep deep(String name) {
        return new Deep(ResourceKey.create(Registries.FEATURE, KingdomsAtWar.id("urmeer/" + name)),
                ResourceKey.create(Registries.PLACED_FEATURE, KingdomsAtWar.id("urmeer/" + name)));
    }

    /** Adern je Chunk und ihre Größe: im ganzen Wasserstein, unten im Druckstein etwas dichter. */
    public static final int VEINS = 12;
    public static final int VEIN_SIZE = 6;

    private UrmeerFeatures() {}

    private static void place(BootstrapContext<PlacedFeature> context, HolderGetter<Feature> features, Deep what, List<PlacementModifier> where) {
        context.register(what.placed(), new PlacedFeature(features.getOrThrow(what.feature()), where));
    }

    public static void bootstrapFeatures(BootstrapContext<Feature> context) {
        context.register(ORE_AQUAMARINE, new OreFeature(List.of(
                BlockReplacement.replace(new BlockMatchTest(SeaBlocks.TIDE_STONE.base().get()), SeaGear.AQUAMARINE_ORE.get().defaultBlockState()),
                BlockReplacement.replace(new BlockMatchTest(DeepBlocks.PRESSURE_STONE.base().get()), DeepBlocks.DEEP_AQUAMARINE_ORE.get().defaultBlockState())),
                VEIN_SIZE, 0.0f));
        context.register(ORE_SEA_SILVER, new OreFeature(List.of(
                BlockReplacement.replace(new BlockMatchTest(SeaBlocks.TIDE_STONE.base().get()),
                        io.github.sirschrolli.kingdomsatwar.registry.Minerals.SEA_SILVER_ORE.get().defaultBlockState()),
                BlockReplacement.replace(new BlockMatchTest(DeepBlocks.PRESSURE_STONE.base().get()), DeepBlocks.DEEP_SEA_SILVER_ORE.get().defaultBlockState())),
                5, 0.0f));
        // Findlinge am Grund: Gezeitenstein, darin hier und da Aquamarinerz
        context.register(AQUAMARINE_ROCKS, new io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.BoulderFeature(
                SeaBlocks.TIDE_STONE.base().get().defaultBlockState(), SeaBlocks.TIDE_STONE.base().get().defaultBlockState(), 0.0f,
                SeaGear.AQUAMARINE_ORE.get().defaultBlockState(), 0.16f, Blocks.AIR.defaultBlockState(), 1.3f, 2.3f, true));
        // ganz unten (2.0)
        context.register(BLACK_SMOKERS.feature(), new BlackSmokerFeature());
        context.register(WHALE_FALLS.feature(), new WhaleFallFeature());
        context.register(LANTERN_FORESTS.feature(), new LanternForestFeature());
        context.register(LANTERN_MEADOWS.feature(), patch(26, 6, DeepBlocks.SPIRAL_FERN, DeepBlocks.SPIRAL_FERN, DeepBlocks.GLOW_BELL));
        context.register(CRYSTAL_SPIRES.feature(), new CrystalSpireFeature());
        context.register(CRYSTAL_BEDS.feature(), patch(12, 5, DeepBlocks.DEEP_CRYSTAL_CLUSTER));
        context.register(WALL_CRYSTALS.feature(), new WallCrystalFeature(12));
        context.register(BONE_CORALS.feature(), patch(14, 6, DeepBlocks.BONE_CORAL));
        context.register(WORM_BEDS.feature(), patch(16, 4, DeepBlocks.GIANT_TUBE_WORMS));
        context.register(SPARSE_LANTERNS.feature(), patch(9, 6, DeepBlocks.GLOW_BELL, DeepBlocks.SPIRAL_FERN));
        context.register(SEA_ARCHES.feature(), new SeaArchFeature(SeaBlocks.TIDE_STONE.base().get().defaultBlockState(), ModBlocks.ABYSSAL_STONE.base().get().defaultBlockState()));
        context.register(LONE_WHALE_FALLS.feature(), new WhaleFallFeature());
        context.register(GLOW_MEADOWS.feature(), new io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.GlowFieldFeature());
        context.register(VENT_CLUSTERS.feature(), new io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature.VentFieldFeature());
        context.register(TWILIGHT_FERNS.feature(), patch(13, 6, DeepBlocks.SPIRAL_FERN, DeepBlocks.SPIRAL_FERN, DeepBlocks.SPIRAL_FERN, DeepBlocks.GLOW_BELL));
    }

    @SafeVarargs
    private static SeabedPatchFeature patch(int tries, int spread, Supplier<? extends Block>... plants) {
        return new SeabedPatchFeature(Arrays.stream(plants).map(p -> p.get().defaultBlockState()).toList(), tries, spread);
    }

    /** Am Grund der Tiefe, im eigenen Biom: {@code count} Mal je Chunk oder seltener. */
    private static List<PlacementModifier> floor(PlacementModifier often) {
        return List.of(often, InSquarePlacement.spread(), HeightmapPlacement.onHeightmap(Heightmap.Types.OCEAN_FLOOR), BiomeFilter.biome());
    }

    public static void bootstrapPlacedFeatures(BootstrapContext<PlacedFeature> context) {
        HolderGetter<Feature> features = context.lookup(Registries.FEATURE);
        place(context, features, BLACK_SMOKERS, floor(RarityFilter.onAverageOnceEvery(4)));
        place(context, features, WHALE_FALLS, floor(RarityFilter.onAverageOnceEvery(7)));
        place(context, features, LANTERN_FORESTS, floor(CountPlacement.of(1)));
        place(context, features, LANTERN_MEADOWS, floor(CountPlacement.of(1)));
        place(context, features, CRYSTAL_SPIRES, floor(RarityFilter.onAverageOnceEvery(2)));
        place(context, features, CRYSTAL_BEDS, floor(RarityFilter.onAverageOnceEvery(2)));
        place(context, features, BONE_CORALS, floor(CountPlacement.of(1)));
        place(context, features, WORM_BEDS, floor(RarityFilter.onAverageOnceEvery(2)));
        place(context, features, SPARSE_LANTERNS, floor(RarityFilter.onAverageOnceEvery(3)));
        place(context, features, SEA_ARCHES, floor(RarityFilter.onAverageOnceEvery(4)));
        place(context, features, LONE_WHALE_FALLS, floor(RarityFilter.onAverageOnceEvery(60)));
        place(context, features, GLOW_MEADOWS, floor(RarityFilter.onAverageOnceEvery(3)));
        place(context, features, VENT_CLUSTERS, floor(RarityFilter.onAverageOnceEvery(14)));
        place(context, features, TWILIGHT_FERNS, floor(CountPlacement.of(1)));
        // (irgendwo im Wasser der Tiefe: von dort sucht sich die Druse ihre Wand)
        place(context, features, WALL_CRYSTALS, List.of(CountPlacement.of(14), InSquarePlacement.spread(),
                HeightRangePlacement.uniform(VerticalAnchor.absolute(UrmeerTerrain.MIN_Y + 10), VerticalAnchor.absolute(UrmeerBiomes.MIDNIGHT)), BiomeFilter.biome()));
        context.register(ORE_AQUAMARINE_PLACED, new PlacedFeature(features.getOrThrow(ORE_AQUAMARINE), List.of(CountPlacement.of(VEINS),
                InSquarePlacement.spread(), HeightRangePlacement.uniform(VerticalAnchor.absolute(UrmeerTerrain.MIN_Y + 4),
                        VerticalAnchor.absolute(UrmeerTerrain.SEA_LEVEL + 16)), BiomeFilter.biome())));
        context.register(ORE_SEA_SILVER_PLACED, new PlacedFeature(features.getOrThrow(ORE_SEA_SILVER), List.of(CountPlacement.of(6),
                InSquarePlacement.spread(), HeightRangePlacement.triangle(VerticalAnchor.absolute(UrmeerTerrain.MIN_Y + 4),
                        VerticalAnchor.absolute(UrmeerTerrain.SEA_LEVEL - 20)), BiomeFilter.biome())));
        context.register(AQUAMARINE_ROCKS_PLACED, new PlacedFeature(features.getOrThrow(AQUAMARINE_ROCKS), List.of(
                RarityFilter.onAverageOnceEvery(2), InSquarePlacement.spread(), HeightmapPlacement.onHeightmap(Heightmap.Types.OCEAN_FLOOR),
                BiomeFilter.biome())));
    }
}
