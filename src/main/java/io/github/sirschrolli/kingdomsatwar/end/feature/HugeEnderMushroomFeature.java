package io.github.sirschrolli.kingdomsatwar.end.feature;

import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.block.end.EndPlantBlock;
import io.github.sirschrolli.kingdomsatwar.registry.EndBlocks;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.HugeMushroomBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * Ein Riesen-Enderpilz (seit 2.0, im Enderpilzwald): ein schlanker, leicht geschwungener Stiel von sechs bis zwölf Blöcken,
 * oben ein flacher, weit ausladender Hut (Radius drei bis fünf) mit herabhängendem Rand; manche tragen einen zweiten, kleineren
 * Hut als Seitentrieb. Die Seiten der Pilzblöcke zeigen, wo Hut auf Hut liegt, ihr Inneres (wie bei den Pilzen von Minecraft).
 */
public record HugeEnderMushroomFeature() implements Feature {
    public static final MapCodec<HugeEnderMushroomFeature> CODEC = MapCodec.unit(HugeEnderMushroomFeature::new);

    @Override
    public MapCodec<HugeEnderMushroomFeature> codec() {
        return CODEC;
    }

    private static boolean open(BlockState state) {
        return state.isAir() || state.canBeReplaced() || state.getBlock() instanceof EndPlantBlock;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if (!EndPlantBlock.soil(level.getBlockState(origin.below())) || !open(level.getBlockState(origin))) {
            return false;
        }
        int height = 6 + random.nextInt(7);
        for (int y = 0; y <= height + 1; y++) {
            if (!open(level.getBlockState(origin.above(y)))) {
                return false;
            }
        }
        Map<BlockPos, Boolean> stem = new LinkedHashMap<>();
        Map<BlockPos, Boolean> cap = new LinkedHashMap<>();
        // der Stiel: einmal ein sanfter Schwung zur Seite
        Direction sway = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        int swayAt = height / 2 + random.nextInt(2);
        BlockPos.MutableBlockPos at = origin.mutable();
        for (int y = 0; y < height; y++) {
            if (y == swayAt && random.nextBoolean()) {
                stem.put(at.immutable(), true);
                at.move(sway);
            }
            stem.put(at.immutable(), true);
            at.move(Direction.UP);
        }
        BlockPos top = at.immutable();
        this.cap(cap, top, 3.2 + random.nextDouble() * 1.6, random);
        // ein Seitentrieb mit kleinem Hut
        if (height >= 9 && random.nextInt(3) == 0) {
            Direction side = sway.getOpposite();
            BlockPos branch = origin.above(height / 2 - 1).relative(side);
            stem.put(branch, true);
            BlockPos up = branch.relative(side);
            for (int y = 0; y < 3; y++) {
                stem.put(up.above(y), true);
            }
            this.cap(cap, up.above(3), 1.8 + random.nextDouble() * 0.6, random);
        }
        for (BlockPos pos : stem.keySet()) {
            if (open(level.getBlockState(pos))) {
                // oben und unten die Schnittfläche (wie die Stiele von Minecraft)
                level.setBlock(pos, EndBlocks.ENDER_MUSHROOM_STEM.get().defaultBlockState().setValue(HugeMushroomBlock.UP, false)
                        .setValue(HugeMushroomBlock.DOWN, false), 2);
            }
        }
        for (BlockPos pos : cap.keySet()) {
            if (stem.containsKey(pos) || !open(level.getBlockState(pos))) {
                continue;
            }
            // unten zeigt der Hut seine Lamellen (das Innere)
            BlockState state = EndBlocks.ENDER_MUSHROOM_CAP.get().defaultBlockState().setValue(HugeMushroomBlock.DOWN, false);
            // die Seiten, an denen ein anderer Hutblock liegt, zeigen das Innere
            for (Direction dir : Direction.values()) {
                if (cap.containsKey(pos.relative(dir)) || stem.containsKey(pos.relative(dir))) {
                    state = state.setValue(face(dir), false);
                }
            }
            level.setBlock(pos, state, 2);
        }
        return true;
    }

    private static net.minecraft.world.level.block.state.properties.BooleanProperty face(Direction dir) {
        return switch (dir) {
            case NORTH -> HugeMushroomBlock.NORTH;
            case SOUTH -> HugeMushroomBlock.SOUTH;
            case EAST -> HugeMushroomBlock.EAST;
            case WEST -> HugeMushroomBlock.WEST;
            case UP -> HugeMushroomBlock.UP;
            case DOWN -> HugeMushroomBlock.DOWN;
        };
    }

    /** Ein flacher Hut: eine Scheibe, darüber eine kleinere, am Rand hängt er einen Block herab. */
    private void cap(Map<BlockPos, Boolean> cap, BlockPos top, double radius, RandomSource random) {
        int r = (int) Math.ceil(radius);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > radius) {
                    continue;
                }
                cap.put(top.offset(dx, 0, dz), true);
                if (d <= radius - 1.6) {
                    cap.put(top.offset(dx, 1, dz), true);
                }
                if (d > radius - 1.0 && random.nextInt(4) > 0) {
                    cap.put(top.offset(dx, -1, dz), true);
                }
            }
        }
    }
}
