package io.github.sirschrolli.kingdomsatwar.worldgen.overworld.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.worldgen.GenChunks;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Seit 3.3.7: Treibsand in freier Natur – eine unregelmäßige Fläche aus Treibsand (in der Wüste) oder Morast (im Sumpf), bündig mit dem
 * Gelände, in der Mitte drei Blöcke tief, zum Rand hin zwei und einen. Darunter liegt fester Grund ({@code floor}), damit niemand in eine
 * Höhle hindurchsinkt. Am Rand wächst, was dort wächst ({@code rim}: verdorrte Büsche, Farn), und manchmal liegt dort ein Schädel – wer
 * genau hinsieht, ist gewarnt. Nur auf ebenem, festem Boden, nie im Wasser und nie an einem Bauwerk.
 */
public record QuicksandFeature(BlockState sink, BlockState rim, BlockState floor, float skullChance) implements Feature {
    public static final MapCodec<QuicksandFeature> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BlockState.CODEC.fieldOf("sink").forGetter(QuicksandFeature::sink),
            BlockState.CODEC.fieldOf("rim").forGetter(QuicksandFeature::rim),
            BlockState.CODEC.fieldOf("floor").forGetter(QuicksandFeature::floor),
            Codec.floatRange(0.0f, 1.0f).fieldOf("skull_chance").forGetter(QuicksandFeature::skullChance)
    ).apply(i, QuicksandFeature::new));

    /** Wie weit die Fläche höchstens von ihrer Mitte reicht (Blöcke). */
    public static final int REACH = 6;
    /** Wie tief sie in der Mitte ist. */
    public static final int DEPTH = 3;
    /** So viel Abstand hält sie zu jedem Bauwerk (Blöcke). */
    public static final int STRUCTURE_MARGIN = 8;

    @Override
    public MapCodec<QuicksandFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if (!Kit.dryGround(level, origin)) {
            return false;
        }
        int top = origin.getY() - 1;
        // die Form: eine, zwei oder drei ineinanderliegende Ellipsen
        int blobs = 1 + random.nextInt(3);
        double[][] circles = new double[blobs][];
        for (int b = 0; b < blobs; b++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double off = b == 0 ? 0.0 : 1.4 + random.nextDouble() * 1.4;
            double r = b == 0 ? 2.2 + random.nextDouble() * 1.2 : 1.6 + random.nextDouble() * 1.0;
            circles[b] = new double[] {Math.cos(a) * off, Math.sin(a) * off, r, r * (0.75 + random.nextDouble() * 0.4)};
        }
        Map<BlockPos, Integer> depth = new HashMap<>();
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                double best = 2.0;
                for (double[] c : circles) {
                    double ex = (dx - c[0]) / c[2];
                    double ez = (dz - c[1]) / c[3];
                    best = Math.min(best, ex * ex + ez * ez);
                }
                if (best <= 1.0 - 0.12 * random.nextDouble()) {
                    depth.put(new BlockPos(origin.getX() + dx, top, origin.getZ() + dz), best < 0.3 ? DEPTH : best < 0.65 ? 2 : 1);
                }
            }
        }
        if (depth.size() < 5) {
            return false;
        }
        // nur auf ebenem, festem Boden (eine Stufe höher wird abgetragen), nie im Wasser
        List<BlockPos> raised = new ArrayList<>();
        for (BlockPos cell : depth.keySet()) {
            int surface = Kit.surface(level, cell.getX(), cell.getZ()) - 1;
            if (surface < top || surface > top + 1 || !Kit.ground(level.getBlockState(cell))) {
                return false;
            }
            if (surface == top + 1) {
                if (!Kit.ground(level.getBlockState(cell.above()))) {
                    return false;
                }
                raised.add(cell.above());
            }
            if (!level.getFluidState(cell.above()).isEmpty() || !level.getFluidState(cell).isEmpty()) {
                return false;
            }
        }
        if (raised.size() * 3 > depth.size() || nearStructure(level, origin, REACH + STRUCTURE_MARGIN)) {
            return false;
        }
        // abtragen, was darüber steht (Gras, Büsche, die eine Stufe)
        for (BlockPos cell : depth.keySet()) {
            for (int k = 1; k <= 2; k++) {
                BlockPos above = cell.above(k);
                BlockState there = level.getBlockState(above);
                if (!there.isAir() && (Kit.open(there) || raised.contains(above))) {
                    level.setBlock(above, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        // der Treibsand, darunter fester Grund
        for (Map.Entry<BlockPos, Integer> entry : depth.entrySet()) {
            BlockPos cell = entry.getKey();
            int d = entry.getValue();
            for (int k = 0; k < d; k++) {
                level.setBlock(cell.below(k), this.sink, 2);
            }
            BlockPos bottom = cell.below(d);
            if (!Kit.ground(level.getBlockState(bottom)) || level.getBlockState(bottom).is(this.sink.getBlock())) {
                level.setBlock(bottom, this.floor, 2);
            }
        }
        // am Rand: Büsche oder Farn, manchmal ein Schädel
        List<BlockPos> rims = new ArrayList<>();
        for (BlockPos cell : depth.keySet()) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos side = cell.offset(dx, 1, dz);
                    if (!depth.containsKey(side.below()) && !rims.contains(side) && level.getBlockState(side).isAir()
                            && Kit.ground(level.getBlockState(side.below())) && !level.getBlockState(side.below()).is(this.sink.getBlock())) {
                        rims.add(side);
                    }
                }
            }
        }
        for (BlockPos spot : rims) {
            if (random.nextFloat() < 0.16f && this.rim.canSurvive(level, spot)) {
                level.setBlock(spot, this.rim, 2);
            }
        }
        if (!rims.isEmpty() && random.nextFloat() < this.skullChance) {
            BlockPos spot = rims.get(random.nextInt(rims.size()));
            if (level.getBlockState(spot).isAir()) {
                level.setBlock(spot, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, random.nextInt(16)), 2);
            }
        }
        return true;
    }

    /** Liegt ein Bauteil irgendeines Bauwerks höchstens {@code margin} Blöcke neben dem Punkt? (Nur Chunks, die ohnehin bereitstehen.) */
    static boolean nearStructure(WorldGenLevel level, BlockPos pos, int margin) {
        LongSet starts = new LongOpenHashSet();
        Map<Long, List<net.minecraft.world.level.levelgen.structure.Structure>> which = new HashMap<>();
        for (int cx = (pos.getX() - margin) >> 4; cx <= (pos.getX() + margin) >> 4; cx++) {
            for (int cz = (pos.getZ() - margin) >> 4; cz <= (pos.getZ() + margin) >> 4; cz++) {
                ChunkAccess chunk = GenChunks.readable(level, cx, cz, ChunkStatus.STRUCTURE_REFERENCES);
                if (chunk == null) {
                    continue;
                }
                for (var entry : chunk.getAllReferences().entrySet()) {
                    for (long key : entry.getValue()) {
                        starts.add(key);
                        which.computeIfAbsent(key, k -> new ArrayList<>()).add(entry.getKey());
                    }
                }
            }
        }
        for (long key : starts) {
            ChunkPos start = ChunkPos.unpack(key);
            ChunkAccess chunk = GenChunks.readable(level, start.x(), start.z(), ChunkStatus.STRUCTURE_STARTS);
            if (chunk == null) {
                continue;
            }
            for (var structure : which.get(key)) {
                StructureStart found = chunk.getStartForStructure(structure);
                if (found == null || !found.isValid()) {
                    continue;
                }
                for (StructurePiece piece : found.getPieces()) {
                    BoundingBox box = piece.getBoundingBox();
                    if (pos.getX() >= box.minX() - margin && pos.getX() <= box.maxX() + margin && pos.getZ() >= box.minZ() - margin
                            && pos.getZ() <= box.maxZ() + margin) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
