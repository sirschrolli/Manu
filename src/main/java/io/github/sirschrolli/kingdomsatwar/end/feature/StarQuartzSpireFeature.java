package io.github.sirschrolli.kingdomsatwar.end.feature;

import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.registry.EndBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * Eine Spitze aus Sternquarz (seit 2.0, in den Sternquarzklüften): ein Kristall von drei bis elf Blöcken, unten bis zu drei
 * breit, nach oben spitz zulaufend und ein wenig geneigt; auf der Spitze und an den Flanken sitzen Drusen, am Fuß liegen
 * Splitter auf dem Endstein. Steht nur auf Endstein (oder Moos des Endes) mit freiem Himmel darüber.
 */
public record StarQuartzSpireFeature() implements Feature {
    public static final MapCodec<StarQuartzSpireFeature> CODEC = MapCodec.unit(StarQuartzSpireFeature::new);

    @Override
    public MapCodec<StarQuartzSpireFeature> codec() {
        return CODEC;
    }

    private static boolean ground(BlockState state) {
        return state.is(Blocks.END_STONE) || state.getBlock() instanceof io.github.sirschrolli.kingdomsatwar.block.end.EndMossBlock
                || state.is(EndBlocks.STAR_QUARTZ.get());
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if (!ground(level.getBlockState(origin.below())) || !level.getBlockState(origin).isAir()) {
            return false;
        }
        BlockState quartz = EndBlocks.STAR_QUARTZ.get().defaultBlockState();
        boolean big = random.nextInt(3) == 0;
        int height = big ? 7 + random.nextInt(5) : 3 + random.nextInt(4);
        double radius = big ? 1.6 + random.nextDouble() * 0.5 : 0.6 + random.nextDouble() * 0.6;
        // die Neigung: je Block nach oben so weit zur Seite (in Zehnteln)
        double leanX = (random.nextDouble() - 0.5) * 0.5;
        double leanZ = (random.nextDouble() - 0.5) * 0.5;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        BlockPos top = origin;
        // ein Fundament bis in den Boden, damit die Spitze nicht schwebt
        for (int dy = -1; dy >= -3; dy--) {
            at.set(origin.getX(), origin.getY() + dy, origin.getZ());
            if (level.getBlockState(at).isAir()) {
                level.setBlock(at, quartz, 2);
            }
        }
        for (int y = 0; y < height; y++) {
            double k = 1.0 - (double) y / height;
            double r = radius * k + 0.35;
            double cx = origin.getX() + 0.5 + leanX * y;
            double cz = origin.getZ() + 0.5 + leanZ * y;
            int reach = (int) Math.ceil(r);
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    double px = Math.floor(cx) + dx + 0.5 - cx;
                    double pz = Math.floor(cz) + dz + 0.5 - cz;
                    if (px * px + pz * pz > r * r) {
                        continue;
                    }
                    at.set((int) Math.floor(cx) + dx, origin.getY() + y, (int) Math.floor(cz) + dz);
                    BlockState old = level.getBlockState(at);
                    if (old.isAir() || old.canBeReplaced()) {
                        level.setBlock(at, quartz, 2);
                        if (dx == 0 && dz == 0) {
                            top = at.immutable();
                        }
                    }
                }
            }
        }
        // die Druse obenauf
        BlockPos crown = top.above();
        if (level.getBlockState(crown).isAir()) {
            level.setBlock(crown, cluster(Direction.UP), 2);
        }
        // Drusen an den Flanken und Splitter am Fuß
        for (int i = 0; i < (big ? 6 : 3); i++) {
            int y = random.nextInt(Math.max(1, height - 1));
            Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            at.set(origin.getX() + (int) Math.round(leanX * y), origin.getY() + y, origin.getZ() + (int) Math.round(leanZ * y));
            for (int step = 0; step < 4; step++) {
                at.move(side);
                if (level.getBlockState(at).isAir()) {
                    BlockPos behind = at.relative(side.getOpposite());
                    if (level.getBlockState(behind).is(EndBlocks.STAR_QUARTZ.get())) {
                        level.setBlock(at, cluster(side), 2);
                    }
                    break;
                }
            }
        }
        for (int i = 0; i < (big ? 5 : 2); i++) {
            at.set(origin.getX() + random.nextInt(7) - 3, origin.getY(), origin.getZ() + random.nextInt(7) - 3);
            for (int dy = 2; dy >= -2; dy--) {
                BlockPos p = at.offset(0, dy, 0);
                if (level.getBlockState(p).isAir() && ground(level.getBlockState(p.below()))) {
                    level.setBlock(p, cluster(Direction.UP), 2);
                    break;
                }
            }
        }
        return true;
    }

    private static BlockState cluster(Direction facing) {
        return EndBlocks.STAR_QUARTZ_CLUSTER.get().defaultBlockState().setValue(AmethystClusterBlock.FACING, facing);
    }
}
