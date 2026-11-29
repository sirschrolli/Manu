package io.github.sirschrolli.kingdomsatwar.worldgen;

import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.GrowingPlantBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Räumt nach dem Bewuchs in den eigenen Bauwerken auf (seit 2.0): Dörfer und die älteren Bauwerke entstehen vor Bäumen und
 * Blumen. Danach streuen die Pilzflecken der Biome auch auf Dielen, Fässer, Mauern und sonnige Wege (Licht gibt es beim
 * Erzeugen noch nicht – im Spiel fielen sie beim nächsten Anstoß ab), und manches Gewächs landet, wo es keinen Halt hat.
 * Läuft als letztes Feature eines Chunks über die Teile der eigenen Bauwerke in ihm und in den Streifen der Nachbarn, in
 * die der Bewuchs dieses Chunks reicht: Pilze bleiben nur auf natürlichem Grund im Schatten, Pflanzen nur, wo sie stehen
 * können.
 */
public record StructureTidyFeature() implements Feature {
    public static final MapCodec<StructureTidyFeature> CODEC = MapCodec.unit(StructureTidyFeature::new);
    /** So weit streut der Bewuchs eines Chunks in die Nachbarn (Blumen- und Pilzflecken bis sieben Blöcke). */
    private static final int REACH = 8;

    @Override
    public MapCodec<StructureTidyFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if (!(level instanceof WorldGenRegion region)) {
            return false;
        }
        ChunkPos chunk = ChunkPos.containing(origin);
        StructureManager structures = region.getLevel().structureManager().forWorldGenRegion(region);
        BoundingBox area = new BoundingBox(chunk.getMinBlockX() - REACH, level.getMinY() + 1, chunk.getMinBlockZ() - REACH,
                chunk.getMaxBlockX() + REACH, level.getMaxY() - 1, chunk.getMaxBlockZ() + REACH);
        BoundingBox own = new BoundingBox(chunk.getMinBlockX(), level.getMinY() + 1, chunk.getMinBlockZ(), chunk.getMaxBlockX(),
                level.getMaxY() - 1, chunk.getMaxBlockZ());
        Set<StructureStart> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        java.util.List<BoundingBox> parts = new java.util.ArrayList<>();
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!region.hasChunk(chunk.x() + dx, chunk.z() + dz)) {
                    continue;
                }
                for (StructureStart start : structures.startsForStructure(chunk.x() + dx, chunk.z() + dz, StructureTidyFeature::ours)) {
                    if (!seen.add(start) || !start.getBoundingBox().intersects(area)) {
                        continue;
                    }
                    for (StructurePiece piece : start.getPieces()) {
                        BoundingBox box = piece.getBoundingBox();
                        if (box.intersects(area)) {
                            parts.add(box);
                        }
                        if (box.intersects(own)) {
                            low = Math.min(low, box.minY());
                            high = Math.max(high, box.maxY());
                        }
                    }
                }
            }
        }
        if (parts.isEmpty()) {
            return false;
        }
        // im Chunk selbst: alles, was haltlos ist (wie nach dem Bauen; Chorus bleibt, wie er ist)
        if (low <= high) {
            Settle.run(level, own, low, high, null);
        }
        // in den Streifen der Nachbarn: was der Bewuchs dieses Chunks dorthin gestreut hat
        for (BoundingBox box : parts) {
            tidy(region, own, Math.max(box.minX(), area.minX()), Math.max(box.minY() - 1, area.minY()), Math.max(box.minZ(), area.minZ()),
                    Math.min(box.maxX(), area.maxX()), Math.min(box.maxY() + 1, area.maxY()), Math.min(box.maxZ(), area.maxZ()));
        }
        return true;
    }

    /** Eins der eigenen Bauwerke (Dörfer, Wunder, Nester …)? */
    private static boolean ours(Structure structure) {
        Identifier type = BuiltInRegistries.STRUCTURE_TYPE.getKey(structure.type());
        return type != null && type.getNamespace().equals(KingdomsAtWar.MODID);
    }

    /** Räumt die Säulen von x0..x1 × z0..z1 außerhalb des Chunks {@code own} auf (Pflanzen, die am selben Fleck Halt brauchen). */
    private static void tidy(WorldGenRegion level, BoundingBox own, int x0, int y0, int z0, int x1, int y1, int z1) {
        ArrayDeque<BlockPos> work = new ArrayDeque<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (own.isInside(x, own.minY(), z) || !level.isWithinWriteZone(p.set(x, y0, z))) {
                    continue;
                }
                for (int y = y0; y <= y1; y++) {
                    if (plant(level.getBlockState(p.set(x, y, z)))) {
                        work.add(p.immutable());
                    }
                }
            }
        }
        int removed = 0;
        while (!work.isEmpty() && removed < 4096) {
            BlockPos pos = work.poll();
            if (pos.getY() <= level.getMinY() || pos.getY() >= level.getMaxY()) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!plant(state) || keep(level, pos, state)) {
                continue;
            }
            level.setBlock(pos, state.getFluidState().createLegacyBlock(), Block.UPDATE_CLIENTS);
            removed++;
            // die andere Hälfte, der Strang darüber oder darunter
            work.add(pos.above());
            work.add(pos.below());
        }
    }

    /** Was der Bewuchs gesetzt haben kann und an derselben Stelle Halt braucht (Felder legt das Bauwerk selbst an). */
    private static boolean plant(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof CropBlock || block instanceof StemBlock) {
            return false;
        }
        return block instanceof VegetationBlock || block instanceof GrowingPlantBlock || block instanceof SnowLayerBlock;
    }

    private static boolean keep(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof MushroomBlock) {
            return Settle.mushroomStays(level, pos);
        }
        return state.canSurvive(level, pos);
    }
}
