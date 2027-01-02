package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteTerrain;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jspecify.annotations.Nullable;

/**
 * Die Höhen des Geländes, immer gleich für einen ganzen Chunk (seit 1.0 Beta 17). Bisher fragte der Planer den Generator Säule für Säule –
 * über tausendmal je Dorf, und jede Säule kostet fast so viel wie der Chunk, in dem sie steht, denn der Generator rechnet in Zellen und füllt
 * sie auf. Chunk für Chunk ist das Planen viel schneller, und der Planer darf sich das Land so genau ansehen, wie er will: Hänge, Ufer und
 * die Wege dazwischen. Die Höhen sind dieselben wie beim Erzeugen der Welt (Spieltest {@code village_relief}).
 */
public final class VillageRelief {
    /** So tief unter und so hoch über dem Meeresspiegel wird gerechnet; was darüber hinausragt, ist für ein Dorf ohnehin zu hoch. */
    private static final int BELOW = 40;
    private static final int ABOVE = 176;

    /** Nur zum Messen: wie früher jede Säule einzeln rechnen ({@code -Dkingdomsatwar.relief.columns=true}). */
    private static final boolean COLUMNS_ONLY = Boolean.getBoolean("kingdomsatwar.relief.columns");

    private final Structure.GenerationContext context;
    /** {@code null}: ein fremder Generator – dann doch Säule für Säule. */
    private final @Nullable NoiseGeneratorSettings settings;
    private final Aquifer.FluidPicker sea;
    private final int minY;
    private final int height;
    /** Je Chunk 256 Paare: erste Höhe über dem festen Grund, erste Höhe über Grund und Wasser. */
    private final Long2ObjectOpenHashMap<int[]> chunks = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<int[]> columns = new Long2ObjectOpenHashMap<>();
    private long lastKey;
    private int @Nullable [] last;

    public VillageRelief(Structure.GenerationContext context) {
        this.context = context;
        NoiseGeneratorSettings found = !COLUMNS_ONLY && context.chunkGenerator().getClass() == NoiseBasedChunkGenerator.class
                ? ((NoiseBasedChunkGenerator) context.chunkGenerator()).generatorSettings().value() : null;
        int from = 0;
        int to = 0;
        if (found != null) {
            NoiseSettings range = found.noiseSettings().clampToHeightAccessor(context.heightAccessor());
            from = Math.max(range.minY(), Math.floorDiv(found.seaLevel() - BELOW, 16) * 16);
            to = Math.min(range.minY() + range.height(), Math.floorDiv(found.seaLevel() + ABOVE, 16) * 16);
        }
        this.settings = to - from >= 32 ? found : null;
        this.minY = from;
        this.height = to - from;
        Aquifer.FluidStatus water = this.settings == null ? null : new Aquifer.FluidStatus(this.settings.seaLevel(), this.settings.defaultFluid());
        this.sea = (x, y, z) -> water;
    }

    /** Erste Höhe über dem festen Grund (der oberste feste Block + 1). */
    public int floor(int x, int z) {
        return this.settings == null ? this.column(x, z)[0] : this.chunk(x >> 4, z >> 4, this.settings)[index(x, z)];
    }

    /** Erste freie Höhe: über Wasser die Wasseroberfläche + 1, sonst wie {@link #floor}. */
    public int surface(int x, int z) {
        return this.settings == null ? this.column(x, z)[1] : this.chunk(x >> 4, z >> 4, this.settings)[index(x, z) + 1];
    }

    /** Ragt das Land hier über das hinaus, was gerechnet wird (hohes Gebirge)? */
    public boolean beyond(int x, int z) {
        return this.settings != null && this.floor(x, z) >= this.minY + this.height;
    }

    /** Wie viele Chunks (bei einem fremden Generator: Säulen) bisher gerechnet wurden. */
    public int computed() {
        return this.settings == null ? this.columns.size() : this.chunks.size();
    }

    private static int index(int x, int z) {
        return ((z & 15) * 16 + (x & 15)) * 2;
    }

    private int[] column(int x, int z) {
        long key = ChunkPos.pack(x, z);
        int[] column = this.columns.get(key);
        if (column == null) {
            column = SiteTerrain.heights(this.context.chunkGenerator(), x, z, this.context.heightAccessor(), this.context.randomState());
            this.columns.put(key, column);
        }
        return column;
    }

    private int[] chunk(int chunkX, int chunkZ, NoiseGeneratorSettings settings) {
        long key = ChunkPos.pack(chunkX, chunkZ);
        int[] heights = this.last;
        if (heights == null || key != this.lastKey) {
            heights = this.chunks.get(key);
            if (heights == null) {
                heights = this.compute(chunkX, chunkZ, settings);
                this.chunks.put(key, heights);
            }
            this.last = heights;
            this.lastKey = key;
        }
        return heights;
    }

    /** Rechnet einen Chunk: von oben nach unten bis zum ersten festen Block; was auf dem Weg dorthin nicht Luft ist, ist Wasser. */
    private int[] compute(int chunkX, int chunkZ, NoiseGeneratorSettings settings) {
        int[] out = new int[512];
        DensityVolume volume = new DensityVolume(16, this.height, 16, chunkX << 4, this.minY, chunkZ << 4);
        try (NoiseChunk chunk = new NoiseChunk(this.context.randomState(), null, settings, this.sea, Blender.empty(), volume)) {
            Aquifer water = chunk.aquifer();
            DensitySampler.Bound density = chunk.cachingSamplers().get(settings.noiseRouter().finalDensity());
            try (ScopedDensityBuffer values = density.sampleVolume(volume)) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        int floor = this.minY;
                        int surface = this.minY;
                        for (int i = this.height - 1; i >= 0 && floor == this.minY; i--) {
                            int y = this.minY + i;
                            BlockState state = water.computeSubstance(volume.blockX(x), y, volume.blockZ(z), values.get(volume.indexUnchecked(x, i, z)));
                            if (surface == this.minY && (state == null || !state.isAir())) {
                                surface = y + 1;
                            }
                            if (state == null) {
                                floor = y + 1;
                            }
                        }
                        int at = index(x, z);
                        out[at] = floor;
                        out[at + 1] = surface;
                    }
                }
            }
        }
        return out;
    }
}
