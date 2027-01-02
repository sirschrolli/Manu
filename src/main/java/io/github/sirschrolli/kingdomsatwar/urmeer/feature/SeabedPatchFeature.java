package io.github.sirschrolli.kingdomsatwar.urmeer.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/** Ein lockerer Fleck Pflanzen am Meeresgrund (seit 2.0): zur Mitte hin dichter, gemischt aus {@code plants}. */
public record SeabedPatchFeature(List<BlockState> plants, int tries, int spread) implements Feature {
    public static final MapCodec<SeabedPatchFeature> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BlockState.CODEC.listOf(1, 16).fieldOf("plants").forGetter(SeabedPatchFeature::plants),
            Codec.intRange(1, 128).fieldOf("tries").forGetter(SeabedPatchFeature::tries),
            Codec.intRange(1, 14).fieldOf("spread").forGetter(SeabedPatchFeature::spread)).apply(i, SeabedPatchFeature::new));

    @Override
    public MapCodec<SeabedPatchFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        int placed = 0;
        for (int i = 0; i < this.tries; i++) {
            int x = origin.getX() + random.nextInt(this.spread + 1) - random.nextInt(this.spread + 1);
            int z = origin.getZ() + random.nextInt(this.spread + 1) - random.nextInt(this.spread + 1);
            // (nicht an der nächsten Felswand hinauf)
            if (Math.abs(DeepKit.floor(level, x, z) - origin.getY()) <= 6
                    && DeepKit.plant(level, x, z, this.plants.get(random.nextInt(this.plants.size())))) {
                placed++;
            }
        }
        return placed > 0;
    }
}
