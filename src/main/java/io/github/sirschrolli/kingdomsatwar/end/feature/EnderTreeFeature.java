package io.github.sirschrolli.kingdomsatwar.end.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.block.end.EndPlantBlock;
import io.github.sirschrolli.kingdomsatwar.registry.EndBlocks;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * Die Enderholzbäume (2.0):
 * <ul>
 *     <li><b>Schirmbaum</b> ({@code large}) – ein hoher, leicht geneigter Stamm mit Wurzeln, oben strahlen vier, fünf Äste aus,
 *     darauf liegt eine flache Schirmkrone aus Enderlaub, von deren Rand das Laub in Fransen herabhängt;</li>
 *     <li><b>junger Baum</b> ({@code small}) – ein kurzer Stamm mit einer runden Krone.</li>
 * </ul>
 * Das Laub bekommt seine Entfernung zum Holz gleich beim Setzen (es verwelkt nicht, solange der Baum steht).
 */
public record EnderTreeFeature(Kind kind) implements Feature {
    public static final MapCodec<EnderTreeFeature> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Kind.CODEC.fieldOf("kind").forGetter(EnderTreeFeature::kind)
    ).apply(i, EnderTreeFeature::new));

    public enum Kind implements StringRepresentable {
        LARGE("large"),
        SMALL("small");

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        private final String name;

        Kind(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    @Override
    public MapCodec<EnderTreeFeature> codec() {
        return CODEC;
    }

    /** Darf hier Holz oder Laub hin? (Luft, Pflanzen, Laub) */
    private static boolean open(BlockState state) {
        return state.isAir() || state.canBeReplaced() || state.is(BlockTags.LEAVES) || state.is(BlockTags.SAPLINGS);
    }

    /** Ein Baum in Arbeit: erst alles sammeln, dann auf einmal setzen. */
    private static final class Tree {
        final Map<BlockPos, BlockState> logs = new LinkedHashMap<>();
        final Map<BlockPos, BlockState> leaves = new LinkedHashMap<>();

        void log(BlockPos pos, Direction.Axis axis) {
            // waagerechtes Holz (Wurzeln, Äste) rundum mit Rinde: keine hellen Schnittflächen
            BlockState state = (axis == Direction.Axis.Y ? EndBlocks.ENDERWOOD_LOG : EndBlocks.ENDERWOOD_WOOD).get().defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, axis);
            this.logs.put(pos.immutable(), state);
            this.leaves.remove(pos);
        }

        void leaf(BlockPos pos) {
            if (!this.logs.containsKey(pos)) {
                this.leaves.putIfAbsent(pos.immutable(), EndBlocks.ENDERWOOD_LEAVES.get().defaultBlockState());
            }
        }

        boolean place(WorldGenLevel level, BlockPos origin, int clearTrunk) {
            for (int y = 0; y < clearTrunk; y++) {
                if (!open(level.getBlockState(origin.above(y)))) {
                    return false;
                }
            }
            Map<BlockPos, Integer> distance = new HashMap<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            for (BlockPos log : this.logs.keySet()) {
                distance.put(log, 0);
                queue.add(log);
            }
            while (!queue.isEmpty()) {
                BlockPos pos = queue.poll();
                int d = distance.get(pos);
                if (d >= 6) {
                    continue;
                }
                for (Direction dir : Direction.values()) {
                    BlockPos next = pos.relative(dir);
                    if (this.leaves.containsKey(next) && !distance.containsKey(next)) {
                        distance.put(next, d + 1);
                        queue.add(next);
                    }
                }
            }
            for (Map.Entry<BlockPos, BlockState> entry : this.logs.entrySet()) {
                BlockState old = level.getBlockState(entry.getKey());
                boolean root = entry.getValue().getValue(RotatedPillarBlock.AXIS) != Direction.Axis.Y && EndPlantBlock.soil(old);
                if (open(old) || root) {
                    level.setBlock(entry.getKey(), entry.getValue(), 2);
                }
            }
            for (Map.Entry<BlockPos, BlockState> entry : this.leaves.entrySet()) {
                Integer d = distance.get(entry.getKey());
                if (d == null || d < 1 || d > 6) {
                    continue;
                }
                BlockState old = level.getBlockState(entry.getKey());
                if (open(old) && !old.is(BlockTags.LEAVES)) {
                    level.setBlock(entry.getKey(), entry.getValue().setValue(LeavesBlock.DISTANCE, d), 2);
                }
            }
            return true;
        }
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if (!EndPlantBlock.soil(level.getBlockState(origin.below())) || !open(level.getBlockState(origin))) {
            return false;
        }
        Tree tree = new Tree();
        return this.kind == Kind.LARGE ? large(level, random, origin, tree) : small(level, random, origin, tree);
    }

    /** Der Schirmbaum. */
    private static boolean large(WorldGenLevel level, RandomSource random, BlockPos origin, Tree tree) {
        int height = 8 + random.nextInt(5);
        Direction lean = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        int leanAt = height / 2 + random.nextInt(2);
        BlockPos.MutableBlockPos at = origin.mutable();
        for (int y = 0; y < height; y++) {
            if (y == leanAt && random.nextInt(3) > 0) {
                // ein Knick: erst seitlich, dann weiter hinauf
                tree.log(at, Direction.Axis.Y);
                at.move(lean);
            }
            tree.log(at, Direction.Axis.Y);
            at.move(Direction.UP);
        }
        BlockPos top = at.below();
        // Wurzeln: zwei bis vier, je ein, zwei Blöcke hinaus, am Ende in den Boden
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (random.nextInt(4) == 0) {
                continue;
            }
            BlockPos root = origin.relative(dir);
            tree.log(root, dir.getAxis());
            if (random.nextBoolean()) {
                BlockPos further = root.relative(dir).below();
                tree.log(further, Direction.Axis.Y);
            }
        }
        // Äste unter der Krone: vier bis fünf, je zwei Blöcke hinaus (Achsen und Diagonalen gemischt)
        int branches = 4 + random.nextInt(2);
        double turn = random.nextDouble() * Math.PI * 2.0;
        for (int b = 0; b < branches; b++) {
            double angle = turn + b * Math.PI * 2.0 / branches;
            int dx = (int) Math.round(Math.cos(angle) * 2.2);
            int dz = (int) Math.round(Math.sin(angle) * 2.2);
            BlockPos mid = top.offset((int) Math.round(dx / 2.0), 0, (int) Math.round(dz / 2.0));
            BlockPos tip = top.offset(dx, 1, dz);
            tree.log(mid, Math.abs(dx) >= Math.abs(dz) ? Direction.Axis.X : Direction.Axis.Z);
            tree.log(tip, Math.abs(dx) >= Math.abs(dz) ? Direction.Axis.X : Direction.Axis.Z);
        }
        // die Schirmkrone: unten breit (Radius 3,5), darüber 2,3, obenauf eine kleine Kuppe
        int base = top.getY() + 1;
        double radius = 3.3 + random.nextDouble() * 0.6;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d <= radius) {
                    tree.leaf(new BlockPos(top.getX() + dx, base, top.getZ() + dz));
                    // vom Rand hängen Fransen herab (ein bis drei Blöcke)
                    if (d > radius - 1.1 && random.nextInt(3) > 0) {
                        int hang = 1 + random.nextInt(3);
                        for (int h = 1; h <= hang; h++) {
                            tree.leaf(new BlockPos(top.getX() + dx, base - h, top.getZ() + dz));
                        }
                    }
                }
                if (d <= radius - 1.2) {
                    tree.leaf(new BlockPos(top.getX() + dx, base + 1, top.getZ() + dz));
                }
                if (d <= 1.1) {
                    tree.leaf(new BlockPos(top.getX() + dx, base + 2, top.getZ() + dz));
                }
            }
        }
        tree.log(top.above(), Direction.Axis.Y);
        return tree.place(level, origin, 3);
    }

    /** Der junge Baum. */
    private static boolean small(WorldGenLevel level, RandomSource random, BlockPos origin, Tree tree) {
        int height = 4 + random.nextInt(3);
        for (int y = 0; y < height; y++) {
            tree.log(origin.above(y), Direction.Axis.Y);
        }
        BlockPos top = origin.above(height - 1);
        for (int dy = -1; dy <= 1; dy++) {
            double r = dy == 1 ? 1.2 : 2.3;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.sqrt(dx * dx + dz * dz) <= r && !(Math.abs(dx) == 2 && Math.abs(dz) == 2 && random.nextBoolean())) {
                        tree.leaf(top.offset(dx, dy, dz));
                    }
                }
            }
        }
        tree.leaf(top.above(2));
        // zwei, drei Fransen
        for (int i = 0; i < 3; i++) {
            Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            tree.leaf(top.relative(dir, 2).below(2));
        }
        return tree.place(level, origin, 2);
    }
}
