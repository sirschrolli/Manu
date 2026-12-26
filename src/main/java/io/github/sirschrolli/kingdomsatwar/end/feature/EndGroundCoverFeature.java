package io.github.sirschrolli.kingdomsatwar.end.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * Moos auf dem Endstein (2.0): einmal je Chunk über alle 16 x 16 Säulen – der oberste Endstein (mit Luft oder einer Pflanze des Endes
 * darüber; unter Chorus und Bäumen bleibt er) wird zu Moos,
 * in weichen Flecken nach einem Rauschen über die ganze Welt (so passen die Flecken über Chunkgrenzen hinweg zusammen).
 * {@code coverage} ist der Anteil, der bedeckt wird.
 */
public record EndGroundCoverFeature(BlockState moss, float coverage) implements Feature {
    public static final MapCodec<EndGroundCoverFeature> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BlockState.CODEC.fieldOf("moss").forGetter(EndGroundCoverFeature::moss),
            Codec.floatRange(0.0f, 1.0f).fieldOf("coverage").forGetter(EndGroundCoverFeature::coverage)
    ).apply(i, EndGroundCoverFeature::new));

    @Override
    public MapCodec<EndGroundCoverFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        int x0 = origin.getX() & ~15;
        int z0 = origin.getZ() & ~15;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        boolean any = false;
        float threshold = 1.0f - 2.0f * this.coverage;  // Rauschen -1..1: Anteil über der Schwelle = coverage
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = x0 + dx;
                int z = z0 + dz;
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                at.set(x, y, z);
                if (level.getBlockState(at).getBlock() instanceof io.github.sirschrolli.kingdomsatwar.block.end.EndPlantBlock) {
                    at.move(net.minecraft.core.Direction.DOWN);  // unter einen Farn oder eine Glocke
                }
                BlockState above = level.getBlockState(at.above());
                if (!level.getBlockState(at).is(Blocks.END_STONE)
                        || !(above.isAir() || above.getBlock() instanceof io.github.sirschrolli.kingdomsatwar.block.end.EndPlantBlock)) {
                    continue;
                }
                if (noise(x, z) > threshold) {
                    level.setBlock(at, this.moss, 2);
                    any = true;
                }
            }
        }
        return any;
    }

    /** Weiches Rauschen (-1..1) aus zwei Lagen Wertrauschen, fest an die Weltkoordinaten gebunden. */
    static float noise(int x, int z) {
        return 0.7f * value(x / 9.0f, z / 9.0f, 0x2F1E7A) + 0.3f * value(x / 3.5f, z / 3.5f, 0x51C3D1);
    }

    private static float value(float x, float z, int seed) {
        int ix = Mth.floor(x);
        int iz = Mth.floor(z);
        float fx = x - ix;
        float fz = z - iz;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        float a = hash(ix, iz, seed);
        float b = hash(ix + 1, iz, seed);
        float c = hash(ix, iz + 1, seed);
        float d = hash(ix + 1, iz + 1, seed);
        return Mth.lerp(fz, Mth.lerp(fx, a, b), Mth.lerp(fx, c, d));
    }

    private static float hash(int x, int z, int seed) {
        int h = x * 374761393 + z * 668265263 + seed * 982451653;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFF) / 32767.5f - 1.0f;
    }
}
