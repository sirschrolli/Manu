package io.github.sirschrolli.kingdomsatwar.trade;

import java.util.concurrent.CompletableFuture;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Util;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.common.Tags;

/**
 * Die Landkarte des Kartentischs (seit 2.3.1): {@value #SIZE} × {@value #SIZE} Punkte, jeder {@value #STEP} Blöcke breit – also
 * gut 8000 Blöcke weit um den Tisch (die Dörfer liegen weit auseinander – ein Dorf auf gut 1000 × 1000 Blöcke, und nur wo das Land
 * passt). Im Fenster ist jeder Punkt ein Pixel. Für jeden Punkt die Landschaft (Meer, Fluss, Strand, Wiese, Wald, Taiga, Dschungel, Sumpf,
 * Savanne, Wüste, Tafelberge, Schnee, Gebirge …) und die Höhe des Geländes, aus der eine Schummerung wird (Hänge nach
 * Nordwesten hell, nach Südosten dunkel). Gezeichnet wird aus dem Weltgenerator, ohne dass ein Chunk erzeugt werden muss – in
 * einem eigenen Faden, damit der Server nicht stockt.
 *
 * <p>Jeder Punkt ist ein Byte: die Landschaft ({@code 0–31}) und die Schummerung ({@code 0} dunkel, {@code 1} eben, {@code 2} hell)
 * in den Bits 5–6.
 */
public final class TerrainMap {
    public static final int SIZE = 168;
    public static final int STEP = 48;

    // die Landschaften
    public static final int DEEP_WATER = 0;
    public static final int WATER = 1;
    public static final int RIVER = 2;
    public static final int BEACH = 3;
    public static final int PLAINS = 4;
    public static final int FOREST = 5;
    public static final int DARK_FOREST = 6;
    public static final int TAIGA = 7;
    public static final int JUNGLE = 8;
    public static final int SWAMP = 9;
    public static final int SAVANNA = 10;
    public static final int DESERT = 11;
    public static final int BADLANDS = 12;
    public static final int SNOW = 13;
    public static final int MOUNTAIN = 14;
    public static final int MUSHROOM = 15;
    public static final int GLOOM = 16;
    public static final int MAGIC = 17;

    private TerrainMap() {}

    /** Ist diese Landschaft Wasser? */
    public static boolean water(int kind) {
        return kind == DEEP_WATER || kind == WATER || kind == RIVER;
    }

    /** Zeichnet die Karte um ({@code cx}, {@code cz}) in einem eigenen Faden. */
    public static CompletableFuture<byte[]> render(ServerLevel level, int cx, int cz) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        RandomState random = level.getChunkSource().randomState();
        BiomeSource biomes = generator.getBiomeSource();
        int seaLevel = level.getSeaLevel();
        return CompletableFuture.supplyAsync(() -> draw(level, generator, random, biomes, seaLevel, cx, cz), Util.backgroundExecutor());
    }

    /** Zeichnet die Karte gleich (für Tests). */
    public static byte[] renderNow(ServerLevel level, int cx, int cz) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        return draw(level, generator, level.getChunkSource().randomState(), generator.getBiomeSource(), level.getSeaLevel(), cx, cz);
    }

    private static byte[] draw(ServerLevel level, ChunkGenerator generator, RandomState random, BiomeSource biomes, int seaLevel, int cx, int cz) {
        int[] heights = new int[SIZE * SIZE];
        int[] kinds = new int[SIZE * SIZE];
        // ein eigener Biom-Löser für diesen Faden (ohne Zwischenspeicher, wie die Welt ihn für ungeladene Chunks nutzt)
        var resolver = biomes.createUncachedResolver(random);
        int x0 = cx - SIZE * STEP / 2;
        int z0 = cz - SIZE * STEP / 2;
        for (int pz = 0; pz < SIZE; pz++) {
            for (int px = 0; px < SIZE; px++) {
                int x = x0 + px * STEP + STEP / 2;
                int z = z0 + pz * STEP + STEP / 2;
                int height;
                try {
                    height = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                } catch (RuntimeException e) {
                    height = seaLevel;
                }
                heights[pz * SIZE + px] = height;
                Holder<Biome> biome = resolver.getNoiseBiome(x >> 2, Math.max(height, seaLevel) >> 2, z >> 2);
                int kind = kind(biome);
                // was unter dem Meeresspiegel liegt und kein Fluss ist, ist Wasser (auch wenn das Biom Land meint)
                if (height < seaLevel - 1 && !water(kind)) {
                    kind = height < seaLevel - 12 ? DEEP_WATER : WATER;
                }
                kinds[pz * SIZE + px] = kind;
            }
        }
        byte[] map = new byte[SIZE * SIZE];
        for (int pz = 0; pz < SIZE; pz++) {
            for (int px = 0; px < SIZE; px++) {
                int i = pz * SIZE + px;
                int shade = 1;
                if (!water(kinds[i]) && px > 0 && pz > 0) {
                    int diff = heights[i] - heights[(pz - 1) * SIZE + px - 1];
                    shade = diff > 2 ? 2 : diff < -2 ? 0 : 1;
                }
                map[i] = (byte) (kinds[i] | shade << 5);
            }
        }
        return map;
    }

    /** Welche Landschaft ein Biom auf der Karte ist (über die Biom-Schlagwörter, sonst über Wärme und Regen). */
    static int kind(Holder<Biome> biome) {
        if (biome.is(BiomeTags.IS_DEEP_OCEAN)) {
            return DEEP_WATER;
        }
        if (biome.is(BiomeTags.IS_OCEAN) || biome.is(Tags.Biomes.IS_OCEAN)) {
            return WATER;
        }
        if (biome.is(BiomeTags.IS_RIVER) || biome.is(Tags.Biomes.IS_RIVER)) {
            return RIVER;
        }
        if (biome.is(BiomeTags.IS_BEACH) || biome.is(Tags.Biomes.IS_BEACH)) {
            return BEACH;
        }
        if (biome.is(Tags.Biomes.IS_MUSHROOM)) {
            return MUSHROOM;
        }
        if (biome.is(Tags.Biomes.IS_SNOWY) || biome.is(Tags.Biomes.IS_ICY)) {
            return SNOW;
        }
        if (biome.is(BiomeTags.IS_BADLANDS) || biome.is(Tags.Biomes.IS_BADLANDS)) {
            return BADLANDS;
        }
        if (biome.is(Tags.Biomes.IS_DESERT)) {
            return DESERT;
        }
        if (biome.is(BiomeTags.IS_MOUNTAIN) || biome.is(Tags.Biomes.IS_MOUNTAIN)) {
            return MOUNTAIN;
        }
        if (biome.is(Tags.Biomes.IS_SPOOKY) || biome.is(Tags.Biomes.IS_DEAD) || biome.is(Tags.Biomes.IS_WASTELAND)) {
            return GLOOM;
        }
        if (biome.is(Tags.Biomes.IS_MAGICAL)) {
            return MAGIC;
        }
        if (biome.is(BiomeTags.IS_JUNGLE) || biome.is(Tags.Biomes.IS_JUNGLE)) {
            return JUNGLE;
        }
        if (biome.is(Tags.Biomes.IS_SWAMP)) {
            return SWAMP;
        }
        if (biome.is(BiomeTags.IS_SAVANNA) || biome.is(Tags.Biomes.IS_SAVANNA)) {
            return SAVANNA;
        }
        if (biome.is(BiomeTags.IS_TAIGA) || biome.is(Tags.Biomes.IS_TAIGA)) {
            return TAIGA;
        }
        if (biome.is(Tags.Biomes.IS_DARK_FOREST)) {
            return DARK_FOREST;
        }
        if (biome.is(BiomeTags.IS_FOREST) || biome.is(Tags.Biomes.IS_FOREST)) {
            return FOREST;
        }
        if (biome.is(Tags.Biomes.IS_PLAINS)) {
            return PLAINS;
        }
        // ohne Schlagwort: nach Wärme und Regen
        Biome value = biome.value();
        float temperature = value.getBaseTemperature();
        if (temperature < 0.15f) {
            return SNOW;
        }
        if (temperature > 1.5f && !value.hasPrecipitation()) {
            return DESERT;
        }
        if (temperature < 0.35f) {
            return TAIGA;
        }
        return temperature > 0.95f ? SAVANNA : PLAINS;
    }
}
