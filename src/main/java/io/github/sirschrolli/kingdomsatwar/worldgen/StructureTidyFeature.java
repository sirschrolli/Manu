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
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Räumt nach dem Bewuchs in den eigenen Bauwerken auf (seit 2.0): Dörfer und die älteren Bauwerke entstehen vor Bäumen und
 * Blumen. Danach streuen die Pilzflecken der Biome auch auf Dielen, Fässer, Mauern und sonnige Wege (Licht gibt es beim
 * Erzeugen noch nicht – im Spiel fielen sie beim nächsten Anstoß ab), und manches Gewächs landet, wo es keinen Halt hat.
 * Läuft als letztes Feature eines Chunks über den Raum der eigenen Bauwerke, die ihn berühren – in ihm und in den Streifen
 * der Nachbarn, in die der Bewuchs dieses Chunks reicht: Pilze bleiben nur auf natürlichem Grund im Schatten, Pflanzen nur, wo sie stehen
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
        // nur die Bauwerke, die dieser Chunk kennt (wie beim Bauen: deren Anfänge sind beim Erzeugen sicher erreichbar – die
        // Verweise der Nachbarn zeigen womöglich auf Chunks, die die Weltgenerierung hier nicht hergibt). Aufgeräumt wird ihr
        // ganzer Raum, nicht nur der ihrer Teile: auch zwischen den Häusern eines Dorfs, auf den Hängen über ihnen und in
        // Chunks, die nur der Rand des Dorfs streift, stünden sonst Pilze in der Sonne.
        for (StructureStart start : structures.startsForStructure(chunk.x(), chunk.z(), StructureTidyFeature::ours)) {
            BoundingBox box = start.getBoundingBox();
            if (!seen.add(start) || !box.intersects(area)) {
                continue;
            }
            parts.add(box);
            if (box.intersects(own)) {
                low = Math.min(low, box.minY());
                high = Math.max(high, box.maxY());
            }
        }
        if (parts.isEmpty()) {
            return false;
        }
        // im Chunk selbst: alles, was haltlos ist (wie nach dem Bauen; Chorus bleibt, wie er ist)
        if (low <= high) {
            Settle.run(level, own, low, high, null);
        }
        // in den Streifen der Nachbarn: was der Bewuchs dieses Chunks dorthin gestreut hat – jede Säule nur einmal, von der
        // tiefsten bis zur höchsten Stelle der Bauwerke über ihr (manche überlappen sich)
        int size = area.getXSpan();
        int[] lows = new int[size * size];
        int[] highs = new int[size * size];
        java.util.Arrays.fill(lows, Integer.MAX_VALUE);
        java.util.Arrays.fill(highs, Integer.MIN_VALUE);
        for (BoundingBox box : parts) {
            for (int x = Math.max(box.minX(), area.minX()); x <= Math.min(box.maxX(), area.maxX()); x++) {
                for (int z = Math.max(box.minZ(), area.minZ()); z <= Math.min(box.maxZ(), area.maxZ()); z++) {
                    if (own.isInside(x, own.minY(), z)) {
                        continue;
                    }
                    int i = (x - area.minX()) * size + (z - area.minZ());
                    lows[i] = Math.min(lows[i], Math.max(box.minY() - 1, area.minY()));
                    highs[i] = Math.max(highs[i], Math.min(box.maxY() + 1, area.maxY()));
                }
            }
        }
        tidy(region, area, size, lows, highs);
        return true;
    }

    /** Eins der eigenen Bauwerke (Dörfer, Wunder, Nester …)? */
    private static boolean ours(Structure structure) {
        Identifier type = BuiltInRegistries.STRUCTURE_TYPE.getKey(structure.type());
        return type != null && type.getNamespace().equals(KingdomsAtWar.MODID);
    }

    /** Räumt die Säulen des Streifens auf, über denen Teile stehen (Pflanzen, die am selben Fleck Halt brauchen). */
    private static void tidy(WorldGenRegion level, BoundingBox area, int size, int[] lows, int[] highs) {
        ArrayDeque<BlockPos> work = new ArrayDeque<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < lows.length; i++) {
            if (lows[i] > highs[i]) {
                continue;
            }
            int x = area.minX() + i / size;
            int z = area.minZ() + i % size;
            if (!level.isWithinWriteZone(p.set(x, lows[i], z))) {
                continue;
            }
            for (int y = lows[i]; y <= highs[i]; y++) {
                if (plant(level.getBlockState(p.set(x, y, z)))) {
                    work.add(p.immutable());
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

    /**
     * Was der Bewuchs gesetzt haben kann und an derselben Stelle Halt braucht (Felder legt das Bauwerk selbst an) – und
     * Moosteppiche, die auf einer solchen Pflanze lagen.
     */
    private static boolean plant(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof CropBlock || block instanceof StemBlock) {
            return false;
        }
        return block instanceof VegetationBlock || block instanceof GrowingPlantBlock || block instanceof SnowLayerBlock
                || block instanceof net.minecraft.world.level.block.CarpetBlock;
    }

    private static boolean keep(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof MushroomBlock) {
            return Settle.mushroomStays(level, pos);
        }
        return state.canSurvive(level, pos);
    }
}
