package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Gelände, wie es der Generator vor allen Bäumen und Bauten formt – Höhen und Biome werden beim Planen des Dorfs
 * abgefragt (mit Zwischenspeicher), damit alle Teile in jedem Chunk gleich gebaut werden. Die Höhen kommen seit 1.0 Beta 17
 * chunkweise aus dem {@link VillageRelief}.
 */
final class VillageTerrain implements VillageGround {
    private static final byte UNKNOWN = -1;
    /** Fremdes Land, Land des Dorfs, Fluss (nur für Brücken). */
    private static final byte FOREIGN = 0;
    private static final byte OWN = 1;
    private static final byte RIVER = 2;

    private final Structure.GenerationContext context;
    private final VillageRelief relief;
    private final Long2ByteOpenHashMap biomes = new Long2ByteOpenHashMap();

    VillageTerrain(Structure.GenerationContext context) {
        this.context = context;
        this.relief = new VillageRelief(context);
        this.biomes.defaultReturnValue(UNKNOWN);
    }

    /** Oberster fester Block (y). */
    @Override
    public int ground(int x, int z) {
        return this.relief.floor(x, z) - 1;
    }

    /** Erste freie Höhe (über Wasser die Wasseroberfläche + 1). */
    @Override
    public int surface(int x, int z) {
        return this.relief.surface(x, z);
    }

    @Override
    public boolean water(int x, int z) {
        return this.relief.surface(x, z) > this.relief.floor(x, z);
    }

    /** Wassertiefe (0 = trocken). */
    @Override
    public int waterDepth(int x, int z) {
        return Math.max(0, this.relief.surface(x, z) - this.relief.floor(x, z));
    }

    @Override
    public int seaLevel() {
        return this.context.chunkGenerator().getSeaLevel();
    }

    private byte biomeClass(int x, int z) {
        long key = BlockPos.asLong(x >> 2, 0, z >> 2);
        byte known = this.biomes.get(key);
        if (known == UNKNOWN) {
            if (this.relief.beyond(x, z)) {
                known = FOREIGN;        // so hoch im Gebirge baut niemand
            } else {
                Holder<Biome> biome = this.biome(x, z);
                known = this.context.validBiome().test(biome) ? OWN : biome.is(BiomeTags.IS_RIVER) ? RIVER : FOREIGN;
            }
            this.biomes.put(key, known);
        }
        return known;
    }

    private Holder<Biome> biome(int x, int z) {
        int y = Math.max(this.ground(x, z), this.surface(x, z) - 1) + 1;
        return this.context.biomeResolver().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z));
    }

    /** Darf hier ein Weg verlaufen (Biom des Dorfs oder ein Fluss, über den eine Brücke führt)? */
    @Override
    public boolean allowed(int x, int z) {
        return this.biomeClass(x, z) != FOREIGN;
    }

    /** Darf hier ein Gebäude stehen (nur im Biom des Dorfs)? */
    @Override
    public boolean buildable(int x, int z) {
        return this.biomeClass(x, z) == OWN;
    }

    @Override
    public boolean wood(int x, int z) {
        Holder<Biome> biome = this.biome(x, z);
        return biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_TAIGA);
    }
}
