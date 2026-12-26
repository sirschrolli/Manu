package io.github.sirschrolli.kingdomsatwar.end;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.end.feature.EndGroundCoverFeature;
import io.github.sirschrolli.kingdomsatwar.end.feature.EnderTreeFeature;
import io.github.sirschrolli.kingdomsatwar.registry.EndBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BiomeDefaultFeatures;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.features.EndFeatures;
import net.minecraft.data.worldgen.placement.EndPlacements;
import net.minecraft.data.worldgen.placement.PlacementUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ARGB;
import net.minecraft.world.attribute.AmbientParticle;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.SimpleBlockFeature;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.BlockPredicateFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.OffsetPlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jspecify.annotations.Nullable;

/**
 * Die End-Biome (seit 2.0) – auf den äußeren Inseln des Endes, in großen Gebieten zwischen den Biomen von Minecraft:
 * <ul>
 *     <li><b>Enderwald</b> – auf den Hochländern: dichter Wald aus Enderholz-Schirmbäumen über Endermoos, Enderfarne und
 *     leuchtende Enderglocken, ein tealfarbener Dunst und schwebende Sporen;</li>
 *     <li><b>Perlenhain</b> – an den Hängen desselben Gebiets: lichte Wiesen aus Endermoos voller Enderglocken, einzelne
 *     junge Bäume und Chorus;</li>
 *     <li><b>Chorusdickicht</b> – Hochland und Hänge voller Chorus über fliederfarbenem Chorusmoos, in purpurnem Dunst;</li>
 *     <li><b>Sternquarzklüfte</b> (seit 2.0) – blanker Endstein, aus dem Spitzen aus leuchtendem Sternquarz wachsen, Drusen
 *     am Boden, ein kalter, blauer Dunst mit treibenden Lichtfunken;</li>
 *     <li><b>Enderpilzwald</b> (seit 2.0) – Riesenpilze mit flachen, violetten Hüten über Endermyzel, dazwischen kleine
 *     leuchtende Enderpilze und fallende Sporen.</li>
 * </ul>
 * Die Verteilung: Die äußeren Inseln teilen sich in Gebiete (Voronoi-Zellen von etwa 700 Blöcken); jedes ist Minecraft (10 %),
 * Quarzland (15 %), Pilzland (15 %), Enderland (35 %: Enderwald und Perlenhain) oder Chorusland (25 %) – Enderland und
 * Chorusland liegen dabei dort, wo sie vor 2.0 lagen; Quarz- und Pilzland nehmen sich Gebiete, die bis dahin Minecraft waren. Ödland und kleine Inseln bleiben, wie sie sind, die
 * Hauptinsel auch. Die Lage der Gebiete hängt am Startwert der Welt. So bekommen auch bestehende
 * Welten die Biome – in Chunks, die noch nicht erzeugt sind (siehe mixin.TheEndBiomeSourceMixin).
 */
public final class EndRealms {
    private EndRealms() {}

    public static final ResourceKey<Biome> ENDER_FOREST = key("ender_forest");
    public static final ResourceKey<Biome> PEARL_GROVE = key("pearl_grove");
    public static final ResourceKey<Biome> CHORUS_THICKET = key("chorus_thicket");
    public static final ResourceKey<Biome> STAR_QUARTZ_RIFTS = key("star_quartz_rifts");
    public static final ResourceKey<Biome> ENDER_MUSHROOM_WOODS = key("ender_mushroom_woods");
    public static final List<ResourceKey<Biome>> ALL = List.of(ENDER_FOREST, PEARL_GROVE, CHORUS_THICKET, STAR_QUARTZ_RIFTS, ENDER_MUSHROOM_WOODS);

    private static ResourceKey<Biome> key(String name) {
        return ResourceKey.create(Registries.BIOME, KingdomsAtWar.id(name));
    }

    // =====================================================================================
    // Die Verteilung (für den Mixin in TheEndBiomeSource)
    // =====================================================================================

    /** Gebiete: Minecraft, Enderland, Chorusland, Quarzland, Pilzland. */
    public enum Theme { VANILLA, ENDER, CHORUS, QUARTZ, FUNGAL }

    private static final int CELL = 704;

    private record Holders(Object source, Holder<Biome> forest, Holder<Biome> grove, Holder<Biome> thicket, Holder<Biome> rifts,
            Holder<Biome> mushrooms) {}

    private static volatile @Nullable Holders holders;

    /**
     * Die eigenen Biome aus derselben Registry wie {@code vanilla} (über deren Besitzer); ohne den Besitzer aus der Registry des
     * laufenden Servers. {@code null}, wenn es (noch) keine gibt.
     */
    @SuppressWarnings("unchecked")
    private static @Nullable Holders holders(@Nullable Holder<Biome> vanilla) {
        Object source = null;
        HolderGetter<Biome> getter = null;
        if (vanilla instanceof Holder.Reference<Biome> reference
                && ((io.github.sirschrolli.kingdomsatwar.mixin.HolderReferenceAccess) (Object) reference).kingdomsatwar$owner()
                instanceof HolderGetter<?> owner) {
            source = owner;
            getter = (HolderGetter<Biome>) owner;
        } else {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                source = server.registryAccess();
                getter = server.registryAccess().lookupOrThrow(Registries.BIOME);
            }
        }
        if (getter == null) {
            return null;
        }
        Holders cached = holders;
        if (cached != null && cached.source() == source) {
            return cached;
        }
        Optional<Holder.Reference<Biome>> forest = getter.get(ENDER_FOREST);
        Optional<Holder.Reference<Biome>> grove = getter.get(PEARL_GROVE);
        Optional<Holder.Reference<Biome>> thicket = getter.get(CHORUS_THICKET);
        Optional<Holder.Reference<Biome>> rifts = getter.get(STAR_QUARTZ_RIFTS);
        Optional<Holder.Reference<Biome>> mushrooms = getter.get(ENDER_MUSHROOM_WOODS);
        if (forest.isEmpty() || grove.isEmpty() || thicket.isEmpty() || rifts.isEmpty() || mushrooms.isEmpty()) {
            return null;
        }
        cached = new Holders(source, forest.get(), grove.get(), thicket.get(), rifts.get(), mushrooms.get());
        holders = cached;
        return cached;
    }

    /** Für Fehlermeldungen: wem ein Registry-Eintrag gehört. */
    public static String debugOwner(Holder<Biome> holder) {
        if (holder instanceof Holder.Reference<Biome> reference) {
            Object owner = ((io.github.sirschrolli.kingdomsatwar.mixin.HolderReferenceAccess) (Object) reference).kingdomsatwar$owner();
            return owner == null ? "null" : owner.getClass().getName() + " (HolderGetter: " + (owner instanceof HolderGetter<?>) + ")";
        }
        return holder.getClass().getName();
    }

    /** Die eigenen Biome für die Liste der möglichen Biome der Quelle ({@code vanilla}: irgendein Biom der Quelle). */
    public static Stream<Holder<Biome>> possible(@Nullable Holder<Biome> vanilla) {
        Holders h = holders(vanilla);
        return h == null ? Stream.empty() : Stream.of(h.forest(), h.grove(), h.thicket(), h.rifts(), h.mushrooms());
    }

    /** Ein Wert aus dem Startwert der Welt (ohne laufenden Server 0: dann liegen die Gebiete in jeder Welt gleich). */
    private static long salt() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        net.minecraft.server.level.ServerLevel overworld = server == null ? null : server.getLevel(net.minecraft.world.level.Level.OVERWORLD);
        long seed = overworld == null ? 0L : overworld.getSeed();
        return mix(seed ^ 0x6A09E667F3BCC909L);
    }

    private static long mix(long h) {
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return h;
    }

    /** Das Gebiet an einer Stelle (Blockkoordinaten), mit gegebenem Startwert-Salz. */
    public static Theme theme(long salt, int blockX, int blockZ) {
        int cx = Math.floorDiv(blockX, CELL);
        int cz = Math.floorDiv(blockZ, CELL);
        double best = Double.MAX_VALUE;
        long owner = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int gx = cx + dx;
                int gz = cz + dz;
                long h = mix(salt ^ (gx * 0x9E3779B97F4A7C15L) ^ (gz * 0xC2B2AE3D27D4EB4FL));
                double px = (gx + 0.15 + 0.7 * ((h & 0xFFFF) / 65535.0)) * CELL;
                double pz = (gz + 0.15 + 0.7 * (((h >>> 16) & 0xFFFF) / 65535.0)) * CELL;
                double d = (px - blockX) * (px - blockX) + (pz - blockZ) * (pz - blockZ);
                if (d < best) {
                    best = d;
                    owner = h;
                }
            }
        }
        int pick = (int) Long.remainderUnsigned(owner >>> 32, 100);
        // Ender- und Chorusland wie vor 2.0; das frühere Minecraft-Land teilen sich Quarz- und Pilzland mit Minecraft
        return pick < 10 ? Theme.VANILLA : pick < 25 ? Theme.QUARTZ : pick < 40 ? Theme.FUNGAL : pick < 75 ? Theme.ENDER : Theme.CHORUS;
    }

    /**
     * Ersetzt ein Hochland oder eine Mittellandschaft von Minecraft durch ein eigenes Biom, wenn das Gebiet es will; sonst
     * {@code null} (dann bleibt das von Minecraft).
     */
    public static @Nullable Holder<Biome> replace(Holder<Biome> vanilla, int quartX, int quartZ, Climate.Sampler sampler) {
        boolean highlands = vanilla.is(Biomes.END_HIGHLANDS);
        if (!highlands && !vanilla.is(Biomes.END_MIDLANDS)) {
            return null;
        }
        Holders h = holders(vanilla);
        if (h == null) {
            return null;
        }
        // je Chunk ein Gebiet (wie bei Minecraft: die Mitte des Chunks zählt)
        int chunkX = SectionPos.blockToSectionCoord(QuartPos.toBlock(quartX));
        int chunkZ = SectionPos.blockToSectionCoord(QuartPos.toBlock(quartZ));
        Theme theme = theme(salt(), chunkX * 16 + 8, chunkZ * 16 + 8);
        return switch (theme) {
            case VANILLA -> null;
            case ENDER -> highlands ? h.forest() : h.grove();
            case CHORUS -> h.thicket();
            case QUARTZ -> h.rifts();
            case FUNGAL -> h.mushrooms();
        };
    }

    // =====================================================================================
    // Features
    // =====================================================================================

    record Entry(GenerationStep.Decoration step, String name, Supplier<Feature> feature, List<PlacementModifier> placement) {
        ResourceKey<Feature> featureKey() {
            return ResourceKey.create(Registries.FEATURE, KingdomsAtWar.id("end/" + this.name));
        }

        ResourceKey<PlacedFeature> placedKey() {
            return ResourceKey.create(Registries.PLACED_FEATURE, KingdomsAtWar.id("end/" + this.name));
        }
    }

    private static final List<Entry> ENTRIES = new ArrayList<>();

    private static Entry entry(GenerationStep.Decoration step, String name, Supplier<Feature> feature, List<PlacementModifier> placement) {
        Entry entry = new Entry(step, name, feature, placement);
        ENTRIES.add(entry);
        return entry;
    }

    private static List<PlacementModifier> ground(PlacementModifier frequency) {
        return List.of(frequency, InSquarePlacement.spread(), PlacementUtils.HEIGHTMAP, BiomeFilter.biome());
    }

    private static List<PlacementModifier> patch(PlacementModifier frequency, int tries, int spread) {
        return List.of(frequency, InSquarePlacement.spread(), PlacementUtils.HEIGHTMAP, BiomeFilter.biome(), CountPlacement.of(tries),
                OffsetPlacement.ofTriangle(spread, 2), BlockPredicateFilter.forPredicate(BlockPredicate.ONLY_IN_AIR_PREDICATE));
    }

    private static Supplier<Feature> block(Supplier<? extends Block> block) {
        return () -> new SimpleBlockFeature(BlockStateProvider.of(block.get()));
    }

    /** Das Moos zuletzt: Chorus wurzelt nur auf blankem Endstein, Farne und Glocken bekommen ihr Moos darunter. */
    private static final GenerationStep.Decoration TOP = GenerationStep.Decoration.TOP_LAYER_MODIFICATION;
    private static final GenerationStep.Decoration VEGETATION = GenerationStep.Decoration.VEGETAL_DECORATION;

    // --- der Boden (einmal je Chunk) ---
    static final Entry ENDER_MOSS = entry(TOP, "ender_moss", () -> new EndGroundCoverFeature(
            EndBlocks.ENDER_MOSS.get().defaultBlockState(), 0.88f), List.of(BiomeFilter.biome()));
    static final Entry ENDER_MOSS_SPARSE = entry(TOP, "ender_moss_sparse", () -> new EndGroundCoverFeature(
            EndBlocks.ENDER_MOSS.get().defaultBlockState(), 0.68f), List.of(BiomeFilter.biome()));
    static final Entry CHORUS_MOSS = entry(TOP, "chorus_moss", () -> new EndGroundCoverFeature(
            EndBlocks.CHORUS_MOSS.get().defaultBlockState(), 0.78f), List.of(BiomeFilter.biome()));

    // --- Bäume ---
    static final Entry FOREST_TREES = entry(VEGETATION, "ender_trees", () -> new EnderTreeFeature(EnderTreeFeature.Kind.LARGE),
            ground(CountPlacement.of(3)));
    static final Entry FOREST_YOUNG_TREES = entry(VEGETATION, "young_ender_trees", () -> new EnderTreeFeature(EnderTreeFeature.Kind.SMALL),
            ground(CountPlacement.of(2)));
    static final Entry GROVE_TREES = entry(VEGETATION, "grove_ender_trees", () -> new EnderTreeFeature(EnderTreeFeature.Kind.LARGE),
            ground(RarityFilter.onAverageOnceEvery(3)));
    static final Entry GROVE_YOUNG_TREES = entry(VEGETATION, "grove_young_ender_trees", () -> new EnderTreeFeature(EnderTreeFeature.Kind.SMALL),
            ground(CountPlacement.of(1)));

    // --- Pflanzen ---
    static final Entry FERNS = entry(VEGETATION, "ender_ferns", block(EndBlocks.ENDER_FERN), patch(CountPlacement.of(4), 28, 5));
    static final Entry FERNS_SPARSE = entry(VEGETATION, "ender_ferns_sparse", block(EndBlocks.ENDER_FERN), patch(CountPlacement.of(1), 16, 4));
    static final Entry BELLS = entry(VEGETATION, "ender_bells", block(EndBlocks.ENDER_BELL), patch(CountPlacement.of(2), 16, 5));
    static final Entry BELLS_MEADOW = entry(VEGETATION, "ender_bells_meadow", block(EndBlocks.ENDER_BELL), patch(CountPlacement.of(3), 24, 6));

    // --- Sternquarzklüfte und Enderpilzwald (seit 2.0) ---
    static final Entry ENDER_MYCELIUM = entry(TOP, "ender_mycelium", () -> new EndGroundCoverFeature(
            EndBlocks.ENDER_MYCELIUM.get().defaultBlockState(), 0.86f), List.of(BiomeFilter.biome()));
    static final Entry QUARTZ_SPIRES = entry(VEGETATION, "star_quartz_spires",
            io.github.sirschrolli.kingdomsatwar.end.feature.StarQuartzSpireFeature::new, ground(CountPlacement.of(2)));
    static final Entry QUARTZ_CLUSTERS = entry(VEGETATION, "star_quartz_clusters", block(EndBlocks.STAR_QUARTZ_CLUSTER),
            patch(CountPlacement.of(2), 10, 4));
    static final Entry HUGE_MUSHROOMS = entry(VEGETATION, "huge_ender_mushrooms",
            io.github.sirschrolli.kingdomsatwar.end.feature.HugeEnderMushroomFeature::new, ground(CountPlacement.of(3)));
    static final Entry SHROOMS = entry(VEGETATION, "ender_shrooms", block(EndBlocks.ENDER_SHROOM), patch(CountPlacement.of(3), 20, 5));

    /** Für die Setzlinge: die Baumformen als eigene Features. */
    public static final ResourceKey<Feature> ENDER_TREE = FOREST_TREES.featureKey();
    public static final ResourceKey<Feature> SMALL_ENDER_TREE = FOREST_YOUNG_TREES.featureKey();

    /** Dichter Chorus (das Chorus-Feature von Minecraft, öfter). */
    public static final ResourceKey<PlacedFeature> DENSE_CHORUS = ResourceKey.create(Registries.PLACED_FEATURE, KingdomsAtWar.id("end/dense_chorus"));

    public static void bootstrapFeatures(BootstrapContext<Feature> context) {
        for (Entry entry : ENTRIES) {
            context.register(entry.featureKey(), entry.feature().get());
        }
    }

    public static void bootstrapPlacedFeatures(BootstrapContext<PlacedFeature> context) {
        HolderGetter<Feature> features = context.lookup(Registries.FEATURE);
        for (Entry entry : ENTRIES) {
            context.register(entry.placedKey(), new PlacedFeature(features.getOrThrow(entry.featureKey()), entry.placement()));
        }
        context.register(DENSE_CHORUS, new PlacedFeature(features.getOrThrow(EndFeatures.CHORUS_PLANT),
                List.of(CountPlacement.of(net.minecraft.util.valueproviders.UniformInt.of(5, 9)), InSquarePlacement.spread(),
                        PlacementUtils.HEIGHTMAP, BiomeFilter.biome())));
    }

    /** Alle platzierten Features (für Tests). */
    public static List<ResourceKey<PlacedFeature>> placedKeys() {
        List<ResourceKey<PlacedFeature>> keys = new ArrayList<>(ENTRIES.stream().map(Entry::placedKey).toList());
        keys.add(DENSE_CHORUS);
        return keys;
    }

    // =====================================================================================
    // Die Biome
    // =====================================================================================

    public static void bootstrapBiomes(BootstrapContext<Biome> context) {
        HolderGetter<PlacedFeature> placed = context.lookup(Registries.PLACED_FEATURE);
        HolderGetter<WorldCarver> carvers = context.lookup(Registries.CARVER);
        BiomeGenerationSettings.Builder forest = new BiomeGenerationSettings.Builder(placed, carvers)
                .addFeature(GenerationStep.Decoration.SURFACE_STRUCTURES, EndPlacements.END_GATEWAY_RETURN);
        add(forest, ENDER_MOSS, FOREST_TREES, FOREST_YOUNG_TREES, FERNS, BELLS);
        context.register(ENDER_FOREST, biome(forest, 0x0E2A26, ParticleTypes.WARPED_SPORE, 0.012f));

        BiomeGenerationSettings.Builder grove = new BiomeGenerationSettings.Builder(placed, carvers);
        add(grove, ENDER_MOSS_SPARSE, GROVE_TREES, GROVE_YOUNG_TREES, FERNS_SPARSE, BELLS_MEADOW);
        grove.addFeature(VEGETATION, EndPlacements.CHORUS_PLANT);
        context.register(PEARL_GROVE, biome(grove, 0x122427, ParticleTypes.END_ROD, 0.0016f));

        BiomeGenerationSettings.Builder thicket = new BiomeGenerationSettings.Builder(placed, carvers)
                .addFeature(GenerationStep.Decoration.SURFACE_STRUCTURES, EndPlacements.END_GATEWAY_RETURN);
        add(thicket, CHORUS_MOSS, FERNS_SPARSE);
        thicket.addFeature(VEGETATION, DENSE_CHORUS);
        context.register(CHORUS_THICKET, biome(thicket, 0x24152E, ParticleTypes.REVERSE_PORTAL, 0.006f));

        BiomeGenerationSettings.Builder rifts = new BiomeGenerationSettings.Builder(placed, carvers)
                .addFeature(GenerationStep.Decoration.SURFACE_STRUCTURES, EndPlacements.END_GATEWAY_RETURN);
        add(rifts, QUARTZ_SPIRES, QUARTZ_CLUSTERS, FERNS_SPARSE);
        context.register(STAR_QUARTZ_RIFTS, biome(rifts, 0x151A3C, ParticleTypes.END_ROD, 0.0035f));

        BiomeGenerationSettings.Builder mushrooms = new BiomeGenerationSettings.Builder(placed, carvers)
                .addFeature(GenerationStep.Decoration.SURFACE_STRUCTURES, EndPlacements.END_GATEWAY_RETURN);
        add(mushrooms, ENDER_MYCELIUM, HUGE_MUSHROOMS, SHROOMS);
        context.register(ENDER_MUSHROOM_WOODS, biome(mushrooms, 0x24163A, ParticleTypes.SPORE_BLOSSOM_AIR, 0.004f));
    }

    /** Fügt die Features in der Reihenfolge der Liste ENTRIES hinzu (gleiche Reihenfolge in allen Biomen). */
    private static void add(BiomeGenerationSettings.Builder builder, Entry... chosen) {
        List<Entry> wanted = List.of(chosen);
        for (Entry entry : ENTRIES) {
            if (wanted.contains(entry)) {
                builder.addFeature(entry.step(), entry.placedKey());
            }
        }
    }

    private static Biome biome(BiomeGenerationSettings.Builder generation, int fog, net.minecraft.core.particles.ParticleOptions particle,
            float density) {
        MobSpawnSettings.Builder mobs = new MobSpawnSettings.Builder();
        BiomeDefaultFeatures.endSpawns(mobs);
        return new Biome.BiomeBuilder()
                .hasPrecipitation(false)
                .temperature(0.5f)
                .downfall(0.5f)
                .specialEffects(new BiomeSpecialEffects.Builder().waterColor(0x3F76E4).build())
                .setAttribute(EnvironmentAttributes.FOG_COLOR, ARGB.vector3fFromRGB24(fog))
                .setAttribute(EnvironmentAttributes.AMBIENT_PARTICLES, List.of(new AmbientParticle(particle, density)))
                .mobSpawnSettings(mobs.build())
                .generationSettings(generation.build())
                .build();
    }
}
