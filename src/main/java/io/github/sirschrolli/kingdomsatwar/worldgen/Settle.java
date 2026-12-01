package io.github.sirschrolli.kingdomsatwar.worldgen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.BaseCoralPlantTypeBlock;
import net.minecraft.world.level.block.BaseCoralWallFanBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.ChorusPlantBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.GrowingPlantBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * Das Aufräumen nach dem Bauen (seit 2.0), für alle Bauwerke, die Chunk für Chunk entstehen: Was das Bauwerk haltlos
 * gemacht hat, verschwindet – Gras und Blumen über Luft oder auf Stein, Tang, dessen Fuß weggeräumt wurde (samt dem ganzen
 * Strang darüber), Ranken und Flechten ohne Wand (nur die Seiten, die keinen Halt mehr haben), Kakteen an einer neuen Mauer,
 * Schnee über Luft, Pilze, die jetzt in der Sonne oder am Feuer stehen, und Chorus, der nirgends mehr auf Endstein wurzelt.
 * <p>
 * Geprüft wird der Chunk und ein Block rings um ihn: Was ein Nachbar (oder dessen Bewuchs) an Blöcke dieses Chunks
 * gehängt hat, verliert hier seinen Halt. Was dagegen am Chunkrand an Blöcken des Nachbarn hängt, bleibt – der steht
 * vielleicht erst, wenn der Nachbar baut (und räumt dann selbst auf).
 */
public final class Settle {
    private Settle() {}

    /** Höchstens so viele Blöcke räumt ein Chunk weg (gegen Endlosschleifen bei seltsamem Gelände). */
    private static final int LIMIT = 16384;
    /** Größe eines Chorusgewächses, ab der es als verwurzelt gilt (so groß wird keins, das nur schwebt). */
    private static final int CHORUS_LIMIT = 600;

    private enum Zone { INNER, EDGE, MARGIN, OUTSIDE }

    /** Was ohne Halt nicht bleiben kann (und darum verschwindet, wenn das Bauwerk ihm den Halt genommen hat). */
    public static boolean loose(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof MushroomBlock) {
            return true;        // eigens geprüft (siehe bright): Licht gibt es beim Bauen noch nicht
        }
        if (block instanceof CropBlock || block instanceof StemBlock) {
            return false;       // hängen am Licht – das gibt es beim Bauen noch nicht (und Felder legt das Bauwerk selbst an)
        }
        return block instanceof VegetationBlock || block instanceof GrowingPlantBlock || block instanceof VineBlock
                || block instanceof MultifaceBlock || block instanceof SnowLayerBlock || block instanceof CarpetBlock
                || block instanceof SeaPickleBlock || block instanceof BaseCoralPlantTypeBlock || block instanceof CactusBlock
                || block instanceof SugarCaneBlock || block instanceof LanternBlock || block instanceof CandleBlock
                || block instanceof AmethystClusterBlock || block instanceof CocoaBlock || block instanceof LadderBlock
                || block instanceof io.github.sirschrolli.kingdomsatwar.block.CrystalClusterBlock
                || block instanceof io.github.sirschrolli.kingdomsatwar.block.sea.SeaAnemoneBlock;
    }

    /** Woran der Block seitlich hängt (Drusen, Leitern, Kakao), sonst {@code null}. */
    private static @Nullable BlockPos hook(BlockState state, BlockPos pos) {
        Block block = state.getBlock();
        if (block instanceof AmethystClusterBlock) {
            return pos.relative(state.getValue(AmethystClusterBlock.FACING).getOpposite());
        }
        if (block instanceof LadderBlock) {
            return pos.relative(state.getValue(LadderBlock.FACING).getOpposite());
        }
        if (block instanceof CocoaBlock) {
            return pos.relative(state.getValue(CocoaBlock.FACING));
        }
        return null;
    }

    private static boolean chorus(BlockState state) {
        return state.getBlock() instanceof ChorusPlantBlock || state.getBlock() instanceof ChorusFlowerBlock;
    }

    /**
     * Räumt im Chunk {@code box} zwischen {@code y0} und {@code y1} (einen Block darüber und darunter mitgezählt) auf.
     * {@code own} sind Stellen, an denen das Bauwerk selbst Chorus gepflanzt hat: Gewächse, zu denen sie gehören, bleiben
     * (ihr Fuß steht vielleicht erst, wenn der Nachbarchunk gebaut wird); ohne {@code own} bleibt aller Chorus, wie er ist.
     */
    public static void run(WorldGenLevel level, BoundingBox box, int y0, int y1, @Nullable Set<BlockPos> own) {
        int lo = Math.max(level.getMinY() + 1, y0 - 1);
        int hi = Math.min(level.getMaxY() - 1, Math.min(y1, box.maxY()) + 1);
        lo = Math.max(lo, box.minY() - 1);
        if (lo > hi) {
            return;
        }
        ArrayDeque<BlockPos> work = new ArrayDeque<>();
        List<BlockPos> chorus = new ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = box.minX() - 1; x <= box.maxX() + 1; x++) {
            for (int z = box.minZ() - 1; z <= box.maxZ() + 1; z++) {
                Zone zone = zone(box, x, z);
                if (zone == Zone.OUTSIDE || !writable(level, p.set(x, lo, z))) {
                    continue;
                }
                for (int y = lo; y <= hi; y++) {
                    BlockState state = level.getBlockState(p.set(x, y, z));
                    if (loose(state)) {
                        work.add(p.immutable());
                    } else if (own != null && chorus(state)) {
                        // auch am Rand des Nachbarn: ein Ast, dessen Stamm hier stand, hängt jetzt dort in der Luft
                        chorus.add(p.immutable());
                    }
                }
            }
        }
        int removed = 0;
        while (!work.isEmpty() && removed < LIMIT) {
            BlockPos pos = work.poll();
            Zone zone = zone(box, pos.getX(), pos.getZ());
            // (der Strang darf über den geprüften Bereich hinausreichen: Tang, dessen Fuß fehlt, verschwindet ganz)
            if (zone == Zone.OUTSIDE || pos.getY() <= level.getMinY() || pos.getY() >= level.getMaxY() || !writable(level, pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!loose(state)) {
                continue;
            }
            BlockState next = judge(level, box, pos, state, zone);
            if (next == state) {
                continue;
            }
            level.setBlock(pos, next, Block.UPDATE_CLIENTS);
            removed++;
            for (Direction dir : Direction.values()) {
                work.add(pos.relative(dir));      // der Strang darüber, die obere Hälfte, die Ranke darunter …
            }
        }
        if (own != null) {
            uprootChorus(level, chorus, own);
        }
    }

    /** Was aus {@code state} bei {@code pos} wird: es bleibt (derselbe Zustand), verliert Seiten oder verschwindet. */
    private static BlockState judge(WorldGenLevel level, BoundingBox box, BlockPos pos, BlockState state, Zone zone) {
        Block block = state.getBlock();
        BlockState gone = state.getFluidState().createLegacyBlock();
        if (block instanceof MultifaceBlock) {
            // Flechten, Sculkadern: jede Seite für sich – geprüft werden nur Seiten an Blöcken dieses Chunks
            BlockState result = state;
            for (Direction dir : Direction.values()) {
                if (!MultifaceBlock.hasFace(result, dir)) {
                    continue;
                }
                BlockPos at = pos.relative(dir);
                if (zone(box, at.getX(), at.getZ()) != Zone.MARGIN && zone(box, at.getX(), at.getZ()) != Zone.OUTSIDE
                        && !MultifaceBlock.canAttachTo(level, pos, dir)) {
                    result = result.setValue(MultifaceBlock.getFaceProperty(dir), false);
                }
            }
            return MultifaceBlock.availableFaces(result).isEmpty() ? gone : result;
        }
        if (block instanceof VineBlock) {
            return vine(level, box, pos, state, gone);
        }
        BlockPos hook = hook(state, pos);
        if (hook != null) {
            Zone at = zone(box, hook.getX(), hook.getZ());
            if (at == Zone.MARGIN || at == Zone.OUTSIDE || state.canSurvive(level, pos)) {
                return state;       // hängt am Nachbarn (der vielleicht erst noch baut) – oder hält
            }
            // einer Leiter fehlt die Wand: lieber die Wand ergänzen als die Leiter unterbrechen
            return block instanceof LadderBlock && prop(level, hook) ? state : gone;
        }
        if (zone == Zone.MARGIN) {
            // beim Nachbarn: nur, was an diesem Chunk hing – Kakteen, die jetzt an einer Mauer stehen
            return block instanceof CactusBlock && !state.canSurvive(level, pos) ? gone : state;
        }
        if (block instanceof MushroomBlock) {
            return mushroomStays(level, pos) ? state : gone;
        }
        if (zone == Zone.EDGE && block instanceof BaseCoralWallFanBlock) {
            return state;       // hängt vielleicht am Nachbarn, der noch nicht gebaut ist
        }
        return state.canSurvive(level, pos) ? state : gone;
    }

    /**
     * Ranken wie im Spiel, Seite für Seite: eine Seite hält an einem festen Block oder an der Ranke darüber (mit derselben
     * Seite). Geprüft werden nur Seiten an Blöcken dieses Chunks – auch bei Ranken des Nachbarn, die an einer Mauer dieses
     * Chunks hingen, die das Bauwerk fortgeräumt hat; was am Nachbarn hängt, bleibt (der baut vielleicht erst).
     */
    private static BlockState vine(WorldGenLevel level, BoundingBox box, BlockPos pos, BlockState state, BlockState gone) {
        BlockState result = state;
        BlockState above = level.getBlockState(pos.above());
        for (Direction dir : Direction.values()) {
            if (dir == Direction.DOWN || !result.getValue(VineBlock.getPropertyForFace(dir))) {
                continue;
            }
            BlockPos at = pos.relative(dir);
            Zone there = zone(box, at.getX(), at.getZ());
            if (there == Zone.MARGIN || there == Zone.OUTSIDE) {
                continue;
            }
            boolean held = VineBlock.isAcceptableNeighbour(level, at, dir)
                    || dir != Direction.UP && above.getBlock() instanceof VineBlock && above.getValue(VineBlock.getPropertyForFace(dir));
            if (!held) {
                result = result.setValue(VineBlock.getPropertyForFace(dir), false);
            }
        }
        for (Direction dir : Direction.values()) {
            if (dir != Direction.DOWN && result.getValue(VineBlock.getPropertyForFace(dir))) {
                return result;
            }
        }
        return gone;
    }

    /**
     * Darf ein Pilz bei {@code pos} bleiben? Auf Myzel und Podsol immer; sonst nur auf natürlichem Grund (nicht auf Dielen,
     * Fässern, Mauern, wohin die Pilzflecken der Biome nach dem Bauen auch streuen) und im Dunkeln – steht er in der Sonne,
     * weil das Bauwerk die Bäume über ihm fortgeräumt hat, oder neben einer Laterne, verschwindet er.
     */
    public static boolean mushroomStays(WorldGenLevel level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        if (below.is(BlockTags.OVERRIDES_MUSHROOM_LIGHT_REQUIREMENT)) {
            return true;
        }
        return below.isSolidRender() && below.is(io.github.sirschrolli.kingdomsatwar.registry.ModTags.Blocks.ARCHITECT_TERRAIN) && !bright(level, pos);
    }

    /**
     * Setzt an {@code support} (hinter einer Leiter) einen festen Block aus dem Stoff der Wand darüber oder darunter – nicht
     * dort, wo eine Tür, ein Bett oder eine Truhe steht.
     */
    private static boolean prop(WorldGenLevel level, BlockPos support) {
        BlockState current = level.getBlockState(support);
        if (current.hasBlockEntity() || current.getBlock() instanceof DoorBlock || current.getBlock() instanceof BedBlock) {
            return false;
        }
        for (int d = 1; d <= 4; d++) {
            for (BlockPos q : new BlockPos[] {support.below(d), support.above(d)}) {
                BlockState material = level.getBlockState(q);
                if (material.isSolidRender() && !material.hasBlockEntity() && !(material.getBlock() instanceof FallingBlock)) {
                    level.setBlock(support, material, Block.UPDATE_CLIENTS);
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Ist es bei {@code pos} so hell, dass ein Pilz eingeht (Helligkeit 13 und mehr)? Geschätzt ohne Lichtberechnung, die es
     * beim Erzeugen noch nicht gibt: Himmelslicht von Stellen bis zwei Schritte entfernt, über denen (fast) nichts das Licht
     * dämpft, und Licht leuchtender Blöcke ebenso nah.
     */
    public static boolean bright(WorldGenLevel level, BlockPos pos) {
        boolean sky = level.dimensionType().hasSkyLight();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int dist = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                    if (dist > 2) {
                        continue;
                    }
                    q.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                    if (!readable(level, q)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(q);
                    if (state.getLightEmission() - dist >= 13) {
                        return true;
                    }
                    if (sky && dist > 0 && state.canOcclude()) {
                        continue;
                    }
                    if (sky && state.getLightDampening() + dampeningAbove(level, q, 2 - dist) <= 2 - dist) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Wie sehr die Blöcke über {@code pos} das Himmelslicht dämpfen (gezählt nur bis knapp über {@code max}). */
    private static int dampeningAbove(WorldGenLevel level, BlockPos pos, int max) {
        int sum = 0;
        BlockPos.MutableBlockPos p = pos.mutable();
        while (sum <= max) {
            p.move(Direction.UP);
            if (p.getY() >= level.getMaxY()) {
                break;
            }
            sum += level.getBlockState(p).getLightDampening();
        }
        return sum;
    }

    /**
     * Chorus, den das Bauwerk entwurzelt hat: Ein Gewächs (alle zusammenhängenden Chorusblöcke), von dem kein Block mehr auf
     * Endstein steht, schwebt – und verschwindet ganz. Wurzelt es noch, fallen die Glieder, die nach den Regeln des Spiels
     * keinen Halt mehr haben (ein Ast, dem das Bauwerk die Stütze genommen hat), wie beim nächsten Anstoß im Spiel. Gewächse,
     * die das Bauwerk selbst gepflanzt hat, bleiben, wie sie sind.
     */
    private static void uprootChorus(WorldGenLevel level, List<BlockPos> seeds, Set<BlockPos> own) {
        Set<BlockPos> seen = new HashSet<>();
        for (BlockPos seed : seeds) {
            if (!seen.add(seed)) {
                continue;
            }
            List<BlockPos> plant = new ArrayList<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            queue.add(seed);
            boolean rooted = false;
            boolean keep = false;       // gepflanzt, zu groß oder über die Schreibzone hinaus: unangetastet lassen
            while (!queue.isEmpty()) {
                BlockPos pos = queue.poll();
                plant.add(pos);
                if (own.contains(pos) || plant.size() > CHORUS_LIMIT) {
                    keep = true;
                }
                if (level.getBlockState(pos.below()).is(BlockTags.SUPPORTS_CHORUS_PLANT)) {
                    rooted = true;
                }
                for (Direction dir : Direction.values()) {
                    BlockPos next = pos.relative(dir);
                    if (seen.contains(next)) {
                        continue;
                    }
                    if (!writable(level, next)) {
                        keep = true;
                        continue;
                    }
                    if (chorus(level.getBlockState(next))) {
                        seen.add(next);
                        queue.add(next);
                    }
                }
                if (plant.size() > CHORUS_LIMIT) {
                    break;
                }
            }
            if (keep) {
                continue;
            }
            if (!rooted) {
                for (BlockPos pos : plant) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                continue;
            }
            // es wurzelt: nur, was nach den Regeln des Spiels keinen Halt hat, fällt (und was daran hing)
            ArrayDeque<BlockPos> work = new ArrayDeque<>(plant);
            int removed = 0;
            while (!work.isEmpty() && removed < CHORUS_LIMIT) {
                BlockPos pos = work.poll();
                BlockState state = level.getBlockState(pos);
                if (!chorus(state) || state.canSurvive(level, pos)) {
                    continue;
                }
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                removed++;
                for (Direction dir : Direction.values()) {
                    BlockPos next = pos.relative(dir);
                    if (writable(level, next) && chorus(level.getBlockState(next))) {
                        work.add(next);
                    }
                }
            }
        }
    }

    private static Zone zone(BoundingBox box, int x, int z) {
        boolean inX = x >= box.minX() && x <= box.maxX();
        boolean inZ = z >= box.minZ() && z <= box.maxZ();
        if (inX && inZ) {
            return x == box.minX() || x == box.maxX() || z == box.minZ() || z == box.maxZ() ? Zone.EDGE : Zone.INNER;
        }
        boolean nearX = x >= box.minX() - 1 && x <= box.maxX() + 1;
        boolean nearZ = z >= box.minZ() - 1 && z <= box.maxZ() + 1;
        // ein Block neben dem Chunk, aber nicht schräg an der Ecke (dort hängt nichts an diesem Chunk)
        return nearX && nearZ && (inX || inZ) ? Zone.MARGIN : Zone.OUTSIDE;
    }

    /** Darf hier beim Erzeugen geschrieben werden (der Chunk und seine direkten Nachbarn)? */
    private static boolean writable(WorldGenLevel level, BlockPos pos) {
        return !(level instanceof WorldGenRegion region) || region.isWithinWriteZone(pos);
    }

    private static boolean readable(WorldGenLevel level, BlockPos pos) {
        return !(level instanceof WorldGenRegion region) || region.hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }
}
