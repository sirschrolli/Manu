package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteTerrain;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillagePiece;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillageStructure;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageLayout;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageRelief;
import io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Dörfer im echten Gelände der Oberwelt (seit 1.0 Beta 17), ohne dafür eine Welt zu erzeugen: Der Generator einer neuen Welt sagt, wie hoch
 * das Land liegt, darin werden viele Dörfer geplant (Verteilung der Anlagen, Dauer) und einzelne auch gebaut – auf nachgebautem Gelände,
 * Chunk für Chunk wie beim Erzeugen der Welt. „plan_dump“ mit {@code dorf:timber:1} (Bauweise, das wievielte, auf Wunsch die Anlage)
 * schreibt ein ganzes Dorf für {@code tools/plan_preview.py}.
 */
final class VillageSiteGameTests {
    private static final Identifier PLATFORM = KingdomsAtWar.id("test_platform");

    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();

    static {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("village_survey", () -> VillageSiteGameTests::survey));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("village_relief", () -> VillageSiteGameTests::relief));
    }

    private VillageSiteGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, PLATFORM, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Das Land
    // =====================================================================================

    /** Die Oberwelt einer neuen Welt mit dem Startwert {@code seed}: Höhen, Biome und alles, was das Planen eines Bauwerks braucht. */
    static final class Land {
        final ServerLevel level;
        final ChunkGenerator generator;
        final RandomState random;
        final LevelHeightAccessor height;
        final Climate.Sampler sampler;
        final long seed;

        Land(ServerLevel level, long seed) {
            this.level = level;
            this.seed = seed;
            var registries = level.getServer().registryAccess();
            this.generator = WorldPresets.getNormalOverworld(registries).generator();
            NoiseGeneratorSettings settings = ((NoiseBasedChunkGenerator) this.generator).generatorSettings().value();
            this.random = RandomState.create(registries.lookupOrThrow(Registries.NOISE), seed, settings);
            this.height = LevelHeightAccessor.create(settings.noiseSettings().minY(), settings.noiseSettings().height());
            this.sampler = this.random.createClimateSampler(SamplerContext.builder().enableCaches().build());
        }

        Structure.GenerationContext context(Structure structure, ChunkPos chunk) {
            return new Structure.GenerationContext(this.level.registryAccess(), this.generator, this.generator.getBiomeSource(), this.sampler, this.random,
                    this.level.getStructureTemplateManager(), this.seed, chunk, this.height, structure.biomes()::contains);
        }

        Structure structure(VillageStyle style, boolean night) {
            ResourceKey<Structure> key = night ? ModStructures.VAMPIRE_VILLAGE : ModStructures.village(style);
            return this.level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(key).value();
        }
    }

    /** Der {@code n}-te Ort des Rasters, spiralförmig von der Mitte aus (Dörfer liegen auch im Spiel 34 Chunks auseinander). */
    private static ChunkPos place(int n) {
        int x = 0;
        int z = 0;
        int dx = 1;
        int dz = 0;
        int run = 1;
        int left = 1;
        int turns = 0;
        for (int i = 0; i < n; i++) {
            x += dx;
            z += dz;
            if (--left == 0) {
                int t = dx;
                dx = -dz;
                dz = t;
                if (++turns % 2 == 0) {
                    run++;
                }
                left = run;
            }
        }
        return new ChunkPos(x * 34 + Math.floorMod(x * 31 + z * 17, 26), z * 34 + Math.floorMod(x * 13 + z * 29, 26));
    }

    /**
     * Die chunkweise gerechneten Höhen, mit denen der Planer arbeitet, sind genau die, die der Generator Säule für Säule nennt – sonst
     * schwebten Häuser oder steckten im Hang. Nebenbei steht im Protokoll, wie lange beides dauert.
     */
    private static void relief(GameTestHelper helper) {
        Land land = new Land(helper.getLevel(), 20_261_222L);
        Structure structure = land.structure(VillageStyle.TIMBER, false);
        RandomSource random = RandomSource.create(5);
        List<String> problems = new ArrayList<>();
        long chunkTime = 0;
        long columnTime = 0;
        int chunks = 0;
        int columns = 0;
        int wet = 0;
        for (int n = 0; n < 24; n++) {
            ChunkPos chunk = place(n);
            VillageRelief relief = new VillageRelief(land.context(structure, chunk));
            long start = System.nanoTime();
            for (int cx = 0; cx < 3; cx++) {
                relief.floor(chunk.getMinBlockX() + cx * 16, chunk.getMinBlockZ());
            }
            chunkTime += System.nanoTime() - start;
            chunks += 3;
            for (int i = 0; i < 24; i++) {
                int x = chunk.getMinBlockX() + random.nextInt(48);
                int z = chunk.getMinBlockZ() + random.nextInt(16);
                start = System.nanoTime();
                int[] exact = SiteTerrain.heights(land.generator, x, z, land.height, land.random);
                columnTime += System.nanoTime() - start;
                columns++;
                if (exact[1] > exact[0]) {
                    wet++;
                }
                // tiefer Meeresgrund und hohes Gebirge sind abgeschnitten: dort baut niemand
                boolean cut = exact[0] <= land.generator.getSeaLevel() - 40 || relief.beyond(x, z);
                if (!cut && (relief.floor(x, z) != exact[0] || relief.surface(x, z) != exact[1])) {
                    problems.add("(" + x + ", " + z + "): " + relief.floor(x, z) + "/" + relief.surface(x, z) + " statt " + exact[0] + "/" + exact[1]);
                }
            }
        }
        KingdomsAtWar.LOGGER.info("[Test] Höhen: {} ms je Chunk, {} ms je einzelner Säule, {} von {} Säulen unter Wasser",
                String.format(Locale.ROOT, "%.2f", chunkTime / 1e6 / chunks), String.format(Locale.ROOT, "%.2f", columnTime / 1e6 / columns), wet, columns);
        helper.assertTrue(problems.isEmpty(), problems.size() + " Höhen stimmen nicht: " + String.join("; ", problems.subList(0, Math.min(8, problems.size()))));
        helper.succeed();
    }

    // =====================================================================================
    // Viele Dörfer planen
    // =====================================================================================

    /**
     * Plant viele Dörfer im echten Gelände und schreibt ins Protokoll, welche Anlagen herauskommen, wie viele Orte nicht taugen und wie lange
     * das Planen dauert. {@code -Dkingdomsatwar.survey=60}: so viele Orte je Bauweise (sonst 10).
     */
    private static void survey(GameTestHelper helper) {
        int wanted = Integer.getInteger("kingdomsatwar.survey", 10);
        Land land = new Land(helper.getLevel(), 20_261_222L);
        Map<String, Integer> reasons = new TreeMap<>();
        Map<String, Integer> kinds = new TreeMap<>();
        KingdomVillageStructure.debug(line -> {
            if (line.startsWith("village ")) {
                for (String kind : line.substring(line.indexOf("kinds ") + 6, line.indexOf(" rejected ")).split(",")) {
                    kinds.merge(kind, 1, Integer::sum);
                }
            } else {
                reasons.merge(line.split(":")[0], 1, Integer::sum);
            }
        }, false);
        StringBuilder out = new StringBuilder();
        int bad = 0;
        try {
            for (int kind = 0; kind <= VillageStyle.values().length; kind++) {
                boolean night = kind == VillageStyle.values().length;
                VillageStyle style = night ? VillageStyle.TIMBER : VillageStyle.values()[kind];
                Structure structure = land.structure(style, night);
                Map<String, Integer> layouts = new TreeMap<>();
                Map<String, Integer> trades = new TreeMap<>();
                List<String> problems = new ArrayList<>();
                int sites = 0;
                int villages = 0;
                int buildings = 0;
                long timeGood = 0;
                long timeBad = 0;
                for (int n = 0; n < 40 * wanted && sites < wanted; n++) {
                    ChunkPos chunk = place(n);
                    var context = land.context(structure, chunk);
                    if (!context.couldValidBiomeExistOnTopOfChunkCenter()) {
                        continue;
                    }
                    sites++;
                    long start = System.nanoTime();
                    List<KingdomVillagePiece> pieces = KingdomVillageStructure.planIn(context, style, null, night);
                    long time = System.nanoTime() - start;
                    if (pieces.isEmpty()) {
                        timeBad += time;
                        continue;
                    }
                    timeGood += time;
                    villages++;
                    layouts.merge(pieces.getFirst().layout().id(), 1, Integer::sum);
                    trades.merge(pieces.getFirst().trade().id(), 1, Integer::sum);
                    buildings += VillageLayoutGameTests.check((night ? "vampire" : style.id()) + " bei " + chunk, pieces, pieces.getFirst().layout(), night,
                            problems);
                }
                out.append(String.format(Locale.ROOT, "%n  %s: %d Orte, %d Dörfer, %.1f Gebäude je Dorf, %.1f ms je Dorf, %.1f ms je abgelehntem Ort, Anlagen %s, Gewerbe %s",
                        night ? "vampire" : style.id(), sites, villages, buildings / (double) Math.max(1, villages), timeGood / 1e6 / Math.max(1, villages),
                        timeBad / 1e6 / Math.max(1, sites - villages), layouts, trades));
                for (String problem : problems) {
                    out.append("\n    ").append(problem);
                }
                // im Gelände darf auch einmal die Schmiede oder das Söldnerhaus keinen Platz finden, aber nichts darf sich überschneiden
                long overlaps = problems.stream().filter(p -> p.contains("über") || p.contains("steht")).count();
                bad += (int) overlaps;
            }
        } finally {
            KingdomVillageStructure.debug(null);
        }
        KingdomsAtWar.LOGGER.info("[Test] Dörfer im Gelände:{}\n  abgelehnt: {}\n  Gebäude: {}", out, reasons, kinds);
        helper.assertTrue(bad == 0, bad + "-mal überschneidet sich etwas (siehe Protokoll)");
        helper.succeed();
    }

    // =====================================================================================
    // Ein Dorf bauen
    // =====================================================================================

    /** Ein gebautes Dorf: seine Teile und die Fläche samt Umland. */
    record Built(List<KingdomVillagePiece> pieces, BoundingBox box, String name) {}

    /** Plant das {@code number}-te Dorf dieser Bauweise (ab 1) und baut es auf nachgebautem Gelände; {@code null}, wenn keins zu finden ist. */
    static Built build(Land land, VillageStyle style, boolean night, int number, VillageLayout layout) {
        Structure structure = land.structure(style, night);
        int found = 0;
        for (int n = 0; n < 600; n++) {
            var context = land.context(structure, place(n));
            if (!context.couldValidBiomeExistOnTopOfChunkCenter()) {
                continue;
            }
            List<KingdomVillagePiece> pieces = KingdomVillageStructure.planIn(context, style, layout, night);
            if (pieces.isEmpty() || layout != null && pieces.getFirst().layout() != layout || ++found < number) {
                continue;
            }
            return build(land, pieces, 6);
        }
        return null;
    }

    static Built build(Land land, List<KingdomVillagePiece> pieces, int margin) {
        BoundingBox box = null;
        for (KingdomVillagePiece piece : pieces) {
            box = box == null ? piece.getBoundingBox() : BoundingBox.encapsulating(box, piece.getBoundingBox());
        }
        KingdomVillagePiece square = pieces.getFirst();
        box = box.inflatedBy(margin, 0, margin);
        ServerLevel level = land.level;
        // das Gelände: Fels, Erde, oben Gras, Sand oder Schlamm, darüber Wasser
        var resolver = land.generator.getBiomeSource().createResolver(land.sampler);
        int[][] heights = new int[box.getXSpan() * box.getZSpan()][];
        int low = Integer.MAX_VALUE;
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                int[] h = SiteTerrain.heights(land.generator, x, z, land.height, land.random);
                heights[(x - box.minX()) * box.getZSpan() + z - box.minZ()] = h;
                low = Math.min(low, h[0]);
            }
        }
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                int[] h = heights[(x - box.minX()) * box.getZSpan() + z - box.minZ()];
                Holder<Biome> biome = resolver.getNoiseBiome(x >> 2, h[1] >> 2, z >> 2);
                boolean sand = biome.is(Biomes.DESERT) || biome.is(Biomes.BEACH);
                BlockState top = sand ? Blocks.SAND.defaultBlockState() : h[1] > h[0] ? Blocks.DIRT.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
                BlockState under = sand ? Blocks.SANDSTONE.defaultBlockState() : Blocks.DIRT.defaultBlockState();
                for (int y = Math.max(low - 3, level.getMinY()); y < h[0]; y++) {
                    level.setBlock(pos.set(x, y, z), y == h[0] - 1 ? top : y >= h[0] - 4 ? under : Blocks.STONE.defaultBlockState(), flags);
                }
                for (int y = h[0]; y < h[1]; y++) {
                    level.setBlock(pos.set(x, y, z), Blocks.WATER.defaultBlockState(), flags);
                }
            }
        }
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                BoundingBox chunk = new BoundingBox(cx << 4, level.getMinY() + 1, cz << 4, (cx << 4) + 15, level.getMaxY(), (cz << 4) + 15);
                for (KingdomVillagePiece piece : pieces) {
                    if (piece.getBoundingBox().intersects(chunk)) {
                        piece.postProcess(level, level.structureManager(), land.generator, RandomSource.create(7), chunk, new ChunkPos(cx, cz), square.center());
                    }
                }
            }
        }
        return new Built(pieces, new BoundingBox(box.minX(), low - 1, box.minZ(), box.maxX(), box.maxY(), box.maxZ()), square.villageName());
    }

    /** Beschreibt eine Stelle des Dorfs: das Gebäude (oder der Weg, der Platz) samt Stelle darin. */
    static Function<BlockPos, String> where(Built village) {
        return pos -> {
            for (KingdomVillagePiece piece : village.pieces()) {
                if (piece.building() != null && piece.getBoundingBox().isInside(pos)) {
                    Rotation back = switch (piece.rotation()) {
                        case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
                        case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
                        default -> piece.rotation();
                    };
                    BlockPos l = pos.subtract(piece.origin()).rotate(back);
                    return piece.building().id() + " (" + l.getX() + ", " + l.getY() + ", " + l.getZ() + ")";
                }
            }
            BlockPos l = pos.subtract(village.pieces().getFirst().center());
            return "Dorf (" + l.getX() + ", " + l.getY() + ", " + l.getZ() + ")";
        };
    }

    /** Für „plan_dump“: {@code dorf:STIL:NUMMER[:ANLAGE]} – Stil auch {@code vampire}; mit {@code :pruefen} am Ende auch die Bauprüfung. */
    static void dump(GameTestHelper helper, Path dir, String[] part) throws IOException {
        boolean night = part[1].equals("vampire");
        VillageStyle style = night ? VillageStyle.TIMBER : VillageStyle.valueOf(part[1].toUpperCase(Locale.ROOT));
        int number = part.length > 2 ? Integer.parseInt(part[2]) : 1;
        boolean check = part[part.length - 1].equals("pruefen");
        VillageLayout layout = part.length > 3 && !part[3].equals("pruefen") ? VillageLayout.valueOf(part[3].toUpperCase(Locale.ROOT)) : null;
        Land land = new Land(helper.getLevel(), Long.getLong("kingdomsatwar.dump.seed", 20_261_222L));
        long start = System.nanoTime();
        Built village = build(land, style, night, number, layout);
        String name = "dorf_" + part[1] + "_" + number + (layout == null ? "" : "_" + layout.id());
        if (village == null) {
            KingdomsAtWar.LOGGER.warn("[Dorf] {}: keins gefunden", name);
            return;
        }
        KingdomVillagePiece square = village.pieces().getFirst();
        KingdomsAtWar.LOGGER.info("[Dorf] {}: „{}“, {} bei {}, {} Gebäude, {} ms", name, village.name(), square.layout().id(), square.center().toShortString(),
                village.pieces().stream().filter(p -> p.building() != null).count(), (System.nanoTime() - start) / 1_000_000);
        if (check) {
            for (String problem : BuildAudit.check(land.level, village.box(), where(village))) {
                KingdomsAtWar.LOGGER.warn("[Bauprüfung] {}: {}", name, problem);
            }
        }
        BlockPos origin = square.center();
        BoundingBox b = village.box();
        PlanDumpGameTests.write(land.level, dir.resolve(name + ".txt"), origin, new BoundingBox(b.minX() - origin.getX(), b.minY() - origin.getY(),
                b.minZ() - origin.getZ(), b.maxX() - origin.getX(), Math.min(b.maxY() - origin.getY(), 40), b.maxZ() - origin.getZ()), 0, "");
        land.level.getEntitiesOfClass(Entity.class, AABB.of(b).inflate(8.0)).forEach(Entity::discard);
    }
}
