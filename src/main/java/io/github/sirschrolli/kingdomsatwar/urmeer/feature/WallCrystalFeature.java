package io.github.sirschrolli.kingdomsatwar.urmeer.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/** Kristalldrusen an Wänden und Decken der Tiefe (seit 2.0): Sie weisen den Weg durch die Grotten. Beginnt irgendwo im Wasser und sucht den nächsten Fels. */
public record WallCrystalFeature(int reach) implements Feature {
    public static final MapCodec<WallCrystalFeature> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, 14).fieldOf("reach").forGetter(WallCrystalFeature::reach)).apply(i, WallCrystalFeature::new));

    @Override
    public MapCodec<WallCrystalFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if (!DeepKit.open(level.getBlockState(origin))) {
            return false;
        }
        Direction to = Direction.getRandom(random);
        BlockPos.MutableBlockPos at = origin.mutable();
        for (int i = 0; i < this.reach; i++) {
            at.move(to);
            BlockState state = level.getBlockState(at);
            if (DeepKit.open(state)) {
                continue;
            }
            if (!DeepKit.ground(state) || !state.isFaceSturdy(level, at, to.getOpposite())) {
                return false;
            }
            // der Fels dahinter ist ein Stück weit selbst Kristall
            level.setBlock(at, DeepBlocks.DEEP_CRYSTAL.get().defaultBlockState(), 2);
            BlockPos root = at.immutable();
            level.setBlock(root.relative(to.getOpposite()), DeepKit.crystals(to.getOpposite()), 2);
            for (Direction side : Direction.values()) {
                BlockPos next = root.relative(side);
                if (side.getAxis() != to.getAxis() && random.nextInt(3) != 0 && DeepKit.ground(level.getBlockState(next))) {
                    BlockPos front = next.relative(to.getOpposite());
                    if (random.nextBoolean()) {
                        level.setBlock(next, DeepBlocks.DEEP_CRYSTAL.get().defaultBlockState(), 2);
                    }
                    if (random.nextBoolean() && DeepKit.open(level.getBlockState(front))) {
                        level.setBlock(front, DeepKit.crystals(to.getOpposite()), 2);
                    }
                }
            }
            return true;
        }
        return false;
    }
}
