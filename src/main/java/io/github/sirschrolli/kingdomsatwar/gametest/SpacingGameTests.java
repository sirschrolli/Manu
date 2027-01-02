package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.worldgen.StructureSpacing;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Bauwerke halten Abstand (seit 1.0 Beta 17): In einer echten Oberwelt – mit ihrem Gelände und ihren Biomen, nur ohne Blöcke – werden in
 * einem weiten Gebiet alle Bauwerke aufgesucht, die wirklich entstünden, einmal ohne und einmal mit dem Abstandswächter
 * ({@link StructureSpacing}). Mit {@code -Dkingdomsatwar.spacing=WEITE} wird das Gebiet größer (halbe Seite in Chunks), dazu kommen die
 * anderen Dimensionen, und im Protokoll steht, wie weit jede Art von Bauwerk reicht und was die Platzsuche kostet.
 */
final class SpacingGameTests {
    private static final Identifier PLATFORM = KingdomsAtWar.id("test_platform");
    private static final int MEASURE = Integer.getInteger("kingdomsatwar.spacing", 0);
    /** Halbe Seite des abgesuchten Gebiets in Chunks. */
    private static final int AREA = MEASURE > 0 ? MEASURE : 60;
    private static final int GAP = 5;
    private static final long SEED = Long.getLong("kingdomsatwar.spacing.seed", 20_261_222L);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OVERWORLD = ModGameTests.TEST_FUNCTIONS.register("structure_spacing",
            () -> SpacingGameTests::spacing);

    private SpacingGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        event.registerTest(OVERWORLD.getId(), new FunctionGameTestInstance(OVERWORLD.getKey(),
                new TestData<>(environment, Level.OVERWORLD, PLATFORM, 200, 0, true, Rotation.NONE, false, 1, 1, false, 0)));
    }

    private record World(String name, ChunkGeneratorStructureState state, ChunkGenerator generator, LevelHeightAccessor heights) {}

    private static World world(MinecraftServer server, String name, ChunkGenerator generator, long seed) {
        RegistryAccess registries = server.registryAccess();
        NoiseGeneratorSettings settings = ((NoiseBasedChunkGenerator) generator).generatorSettings().value();
        RandomState random = RandomState.create(registries.lookupOrThrow(Registries.NOISE), seed, settings);
        ChunkGeneratorStructureState state = ChunkGeneratorStructureState.createForNormal(random, seed, ChunkPos.ZERO, generator.getBiomeSource(),
                registries.lookupOrThrow(Registries.STRUCTURE_SET));
        state.ensureStructuresGenerated();
        LevelHeightAccessor heights = LevelHeightAccessor.create(settings.noiseSettings().minY(), settings.noiseSettings().height());
        StructureSpacing.bind(state, new StructureSpacing.Ground(registries, generator, server.getStructureTemplateManager(), heights));
        return new World(name, state, generator, heights);
    }

    /** Zu nahe Paare: weniger Platz zwischen den Rändern, als die Regel verlangt (feste Bauwerke untereinander zählen nicht). */
    private static List<String> tooClose(ChunkGeneratorStructureState state, List<StructureSpacing.Site> sites) {
        List<String> pairs = new ArrayList<>();
        for (int i = 0; i < sites.size(); i++) {
            for (int j = i + 1; j < sites.size(); j++) {
                StructureSpacing.Site a = sites.get(i);
                StructureSpacing.Site b = sites.get(j);
                // gleiche Bauwerke hält ihr Raster auseinander – nur die ohne Raster brauchen die Regel
                if (a.fixed() && b.fixed() || a.id().equals(b.id()) && a.grid()) {
                    continue;
                }
                double distance = Math.hypot(a.x() - b.x(), a.z() - b.z());
                if (distance < a.radius() + b.radius() + GAP && StructureSpacing.compete(state, a.id(), b.id())) {
                    pairs.add(shorten(a.id()) + " – " + shorten(b.id()) + " (" + Math.round(distance * 16) + " Blöcke)");
                }
            }
        }
        return pairs;
    }

    private static String shorten(String id) {
        return id.replace("kingdomsatwar:", "").replace("minecraft:", "mc:");
    }

    private static Map<String, Integer> count(List<StructureSpacing.Site> sites) {
        Map<String, Integer> counts = new TreeMap<>();
        sites.forEach(site -> counts.merge(shorten(site.id()), 1, Integer::sum));
        return counts;
    }

    private static void spacing(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        RegistryAccess registries = server.registryAccess();
        List<World> worlds = new ArrayList<>();
        worlds.add(world(server, "Oberwelt", WorldPresets.getNormalOverworld(registries).generator(), SEED));
        if (MEASURE > 0) {
            WorldPresets.createNormalWorldDimensions(registries).dimensions().forEach((key, stem) -> {
                if (!key.identifier().getPath().equals("overworld") && stem.generator() instanceof NoiseBasedChunkGenerator) {
                    worlds.add(world(server, key.identifier().toString(), stem.generator(), SEED));
                }
            });
            registries.lookup(Registries.LEVEL_STEM).ifPresent(stems -> stems.listElements().forEach(stem -> {
                if (stem.key().identifier().getNamespace().equals(KingdomsAtWar.MODID) && stem.value().generator() instanceof NoiseBasedChunkGenerator) {
                    worlds.add(world(server, stem.key().identifier().toString(), stem.value().generator(), SEED));
                }
            }));
        }
        int before = 0;
        int after = 0;
        int closeBefore = 0;
        for (World world : worlds) {
            long start = System.nanoTime();
            List<StructureSpacing.Site> free = StructureSpacing.withGap(0, () -> StructureSpacing.survey(world.state(), -AREA, -AREA, AREA, AREA));
            List<String> close = tooClose(world.state(), free);
            List<StructureSpacing.Site> ruled = StructureSpacing.withGap(GAP, () -> StructureSpacing.survey(world.state(), -AREA, -AREA, AREA, AREA));
            List<String> left = tooClose(world.state(), ruled);
            KingdomsAtWar.LOGGER.info("[Abstände] {}: ohne Regel {} Bauwerke, {} Paare zu nah; mit Regel {} Bauwerke, {} Paare zu nah ({} ms)",
                    world.name(), free.size(), close.size(), ruled.size(), left.size(), (System.nanoTime() - start) / 1_000_000L);
            KingdomsAtWar.LOGGER.info("[Abstände] vorher:  {}", count(free));
            KingdomsAtWar.LOGGER.info("[Abstände] nachher: {}", count(ruled));
            if (MEASURE > 0) {
                KingdomsAtWar.LOGGER.info("[Abstände] Kosten: {}", StructureSpacing.costs(world.state()));
                KingdomsAtWar.LOGGER.info("[Abstände] Ausdehnung (Chunks): {}", extents(server, world, free));
            }
            StructureSpacing.forget(world.state());
            helper.assertTrue(left.isEmpty(), "Trotz der Regel zu nah: " + left.stream().limit(6).toList());
            before += free.size();
            after += ruled.size();
            closeBefore += close.size();
        }
        helper.assertTrue(closeBefore > 0, "Ohne die Regel stünde nichts zu nah – der Test prüft nichts");
        helper.assertTrue(after * 2 >= before, "Die Regel lässt zu wenig stehen: " + after + " von " + before);
        helper.succeed();
    }

    /** Wie weit die Bauwerke von ihrem Startchunk aus wirklich reichen (größter Wert aus bis zu vier Beispielen je Art). */
    private static Map<String, String> extents(MinecraftServer server, World world, List<StructureSpacing.Site> sites) {
        var sets = server.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
        Map<String, Integer> samples = new HashMap<>();
        Map<String, Double> reach = new TreeMap<>();
        Map<String, Integer> known = new HashMap<>();
        for (StructureSpacing.Site site : sites) {
            known.put(site.id(), site.radius());
            var set = sets.get(ResourceKey.create(Registries.STRUCTURE_SET, Identifier.parse(site.id()))).orElse(null);
            if (set == null || samples.merge(site.id(), 1, Integer::sum) > 4) {
                continue;
            }
            ChunkPos chunk = new ChunkPos(site.x(), site.z());
            for (var entry : set.value().structures()) {
                var structure = entry.structure().value();
                StructureStart start = structure.generate(entry.structure(), Level.OVERWORLD, server.registryAccess(), world.generator(),
                        world.generator().getBiomeSource(), world.state().randomState().createClimateSampler(SamplerContext.builder().enableCaches().build()),
                        world.state().randomState(), server.getStructureTemplateManager(), world.state().getLevelSeed(), chunk, 0, world.heights(),
                        structure.biomes()::contains);
                if (start.isValid()) {
                    BoundingBox box = start.getBoundingBox();
                    double cx = chunk.getMiddleBlockX();
                    double cz = chunk.getMiddleBlockZ();
                    double far = Math.max(Math.max(cx - box.minX(), box.maxX() - cx), Math.max(cz - box.minZ(), box.maxZ() - cz)) / 16.0;
                    reach.merge(shorten(entry.structure().unwrapKey().map(key -> key.identifier().toString()).orElse("?")) + "@" + shorten(site.id()), far, Math::max);
                }
            }
        }
        Map<String, String> result = new TreeMap<>();
        reach.forEach((name, far) -> {
            String set = name.substring(name.indexOf('@') + 1);
            Integer radius = known.getOrDefault("kingdomsatwar:" + set, known.getOrDefault("minecraft:" + set.replace("mc:", ""), 0));
            result.put(name, String.format(java.util.Locale.ROOT, "%.1f (gilt %d)%s", far, radius, far > radius + 1.0 ? " !!" : ""));
        });
        return result;
    }
}
