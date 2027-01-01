package io.github.sirschrolli.kingdomsatwar.urmeer.feature;

import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.block.sea.LanternKelpBlock;
import io.github.sirschrolli.kingdomsatwar.block.sea.LanternKelpPlantBlock;
import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * Ein Hain aus Laternentang (seit 2.0, in den Laternengärten): in der Mitte hohe Ranken bis zweiundzwanzig Blöcke, zum Rand hin niedrigere; an jeder hängen
 * Laternen, nie zwei benachbarte auf gleicher Höhe.
 */
public record LanternForestFeature() implements Feature {
    public static final MapCodec<LanternForestFeature> CODEC = MapCodec.unit(LanternForestFeature::new);

    @Override
    public MapCodec<LanternForestFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        int stalks = 6 + random.nextInt(7);
        int tall = 11 + random.nextInt(12);
        int placed = 0;
        for (int i = 0; i < stalks; i++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double d = i == 0 ? 0.0 : 1.6 + random.nextDouble() * 6.0;
            int x = origin.getX() + Mth.floor(Math.cos(a) * d);
            int z = origin.getZ() + Mth.floor(Math.sin(a) * d);
            int height = Math.max(3, (int) (tall * (1.0 - d / 11.0) * (0.65 + random.nextDouble() * 0.35)));
            if (Math.abs(DeepKit.floor(level, x, z) - origin.getY()) <= 5 && this.stalk(level, random, x, z, height)) {
                placed++;
            }
        }
        return placed > 0;
    }

    private boolean stalk(WorldGenLevel level, RandomSource random, int x, int z, int height) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, DeepKit.floor(level, x, z), z);
        BlockState ground = level.getBlockState(at.below());
        if (!DeepKit.ground(ground) || !ground.isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP)) {
            return false;
        }
        int room = 0;
        while (room <= height && DeepKit.open(level.getBlockState(at))) {
            room++;
            at.move(0, 1, 0);
        }
        height = Math.min(height, room - 1);
        if (height < 2) {
            return false;
        }
        at.move(0, -room, 0);
        int phase = random.nextInt(LanternKelpBlock.EVERY);
        for (int y = 0; y < height; y++) {
            BlockState state = y == height - 1 ? DeepBlocks.LANTERN_KELP.get().defaultBlockState().setValue(KelpBlock.AGE, KelpBlock.MAX_AGE)
                    : DeepBlocks.LANTERN_KELP_PLANT.get().defaultBlockState()
                            .setValue(LanternKelpPlantBlock.LAMP, y > 0 && (y + phase) % LanternKelpBlock.EVERY == 0);
            level.setBlock(at, state, 2);
            at.move(0, 1, 0);
        }
        return true;
    }
}
