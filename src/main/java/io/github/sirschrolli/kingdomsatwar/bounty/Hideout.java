package io.github.sirschrolli.kingdomsatwar.bounty;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * Das Versteck einer gesuchten Bande (seit 2.3.2): ein kleines Lager im Freien – ein Feuer mit zwei Sitzstämmen, zwei niedrige
 * Zelte aus Wolle (darin Schlafdecken), eine Kiste mit dem, was die Bande zusammengetragen hat, ein Fass und eine Laterne an einem
 * Pfosten. Es entsteht erst, wenn jemand in die Nähe kommt (dann ist der Boden geladen), und nur auf ebenem, natürlichem Boden –
 * stehen dort Bäume, Wasser oder Gebautes, sucht sich die Bande in der Nähe eine Lichtung; gibt es keine, fällt sie die wenigsten
 * Bäume (ganz). Geht es nirgends, lagert sie ohne Zelte.
 */
public final class Hideout {
    /** So weit (Blöcke um die Mitte) reicht das Lager. */
    static final int SIZE = 4;
    /** So viele Blöcke höher (abgetragen) oder tiefer (aufgefüllt) darf der Boden im Lager liegen – er wird eingeebnet. */
    static final int STEP = 3;
    static final int FILL = 2;

    private Hideout() {}

    /**
     * Wo das Lager auf dem Boden liegt (die Mitte, auf der Oberfläche): unter Bäumen, Laub und Pflanzen hindurch bis auf den Boden.
     */
    public static BlockPos ground(ServerLevel level, BlockPos camp) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, camp.getX(), camp.getZ());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(camp.getX(), y - 1, camp.getZ());
        while (pos.getY() > level.getMinY() + 1 && over(level.getBlockState(pos))) {
            pos.move(Direction.DOWN);
        }
        return pos.above().immutable();
    }

    /** Liegt das noch über dem Boden (Luft, Pflanzen, Schnee, Laub, Stämme)? */
    private static boolean over(BlockState state) {
        return state.isAir() || state.canBeReplaced() || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS);
    }

    /** Ist das natürlicher Boden (Erde, Gras, Sand, Kies, Stein, Lehm, Moos, Schlamm, Terrakotta)? */
    static boolean soil(BlockState state) {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.CLAY) || state.is(BlockTags.TERRACOTTA) || state.is(Blocks.SANDSTONE) || state.is(Blocks.RED_SANDSTONE)
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.MUD) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW);
    }

    /**
     * Was über dem Boden weichen darf: Luft und alles, durch das man hindurchgeht (Gras, Blumen, Pilze, Laubstreu, Schnee), dazu
     * Kürbisse und Melonen – kein Laub, keine Stämme (das wären Bäume), kein Wasser.
     */
    static boolean clearable(BlockState state) {
        return state.isAir() || !state.is(BlockTags.BLOCKS_MOTION_IN_HEIGHTMAP) && state.getFluidState().isEmpty() && !state.is(BlockTags.LEAVES)
                || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.SNOW)
                || state.is(Blocks.PUMPKIN) || state.is(Blocks.MELON);
    }

    /**
     * Die Höhe des Bodens in der Spalte ({@code x}, {@code z}) nahe {@code near}: über dem obersten Erdblock (Bäume, Pflanzen und Schnee
     * zählen nicht). {@link Integer#MIN_VALUE}, wenn dort Wasser oder etwas Gebautes ist.
     */
    private static int surface(ServerLevel level, int x, int z, int near) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, near + STEP + 2, z);
        for (int i = 0; i < 2 * STEP + 8; i++) {
            BlockState state = level.getBlockState(pos);
            if (soil(state)) {
                return pos.getY() + 1;
            }
            if (!clearable(state) && !tree(state)) {
                return Integer.MIN_VALUE;
            }
            pos.move(Direction.DOWN);
        }
        return Integer.MIN_VALUE;
    }

    /**
     * Wie viel steht dem Lager um die Mitte im Weg? −1: Hier geht es nicht (Wasser, Gebautes, zu steil – bis {@link #STEP} Blöcke höher
     * wird abgetragen, bis {@link #FILL} tiefer aufgefüllt), sonst wie viele Blöcke Bäume (Stämme, Laub) gefällt werden müssten; 0: frei.
     */
    public static int obstacles(ServerLevel level, BlockPos center) {
        int trees = 0;
        for (int dx = -SIZE; dx <= SIZE; dx++) {
            for (int dz = -SIZE; dz <= SIZE; dz++) {
                int x = center.getX() + dx;
                int z = center.getZ() + dz;
                int h = surface(level, x, z, center.getY());
                if (h == Integer.MIN_VALUE || h - center.getY() > STEP || center.getY() - h > FILL) {
                    return -1;
                }
                for (int y = Math.min(h, center.getY()); y <= center.getY() + 3; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (level.getBlockEntity(p) != null) {
                        return -1;
                    }
                    if (y < h) {
                        continue;   // Erde, die abgetragen wird
                    }
                    BlockState state = level.getBlockState(p);
                    if (tree(state)) {
                        trees++;
                    } else if (!clearable(state)) {
                        return -1;
                    }
                }
            }
        }
        return trees;
    }

    /** Ein Stück Baum (Stamm oder Laub, das von selbst gewachsen ist)? */
    private static boolean tree(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) && !state.getOptionalValue(LeavesBlock.PERSISTENT).orElse(false);
    }

    /** Ist rund um die Mitte Platz für das Lager, ohne dass ein Baum fallen muss? */
    public static boolean free(ServerLevel level, BlockPos center) {
        return obstacles(level, center) == 0;
    }

    /**
     * Ein Platz für das Lager nahe {@code camp} (zuerst dort, dann in Ringen bis 40 Blöcke weit, nur in geladenem Land): der erste
     * freie – oder, wenn keiner frei ist, der, wo am wenigsten Bäume fallen müssen. {@code null}, wenn es nirgends geht (Wasser,
     * steiles Land, Gebautes).
     */
    public static @Nullable BlockPos find(ServerLevel level, BlockPos camp) {
        BlockPos best = null;
        int fewest = Integer.MAX_VALUE;
        for (int ring = 0; ring <= 10; ring++) {
            for (int ix = -ring; ix <= ring; ix++) {
                for (int iz = -ring; iz <= ring; iz++) {
                    if (Math.max(Math.abs(ix), Math.abs(iz)) != ring) {
                        continue;
                    }
                    BlockPos at = camp.offset(ix * 4, 0, iz * 4);
                    if (!level.isLoaded(at.offset(-SIZE - 6, 0, -SIZE - 6)) || !level.isLoaded(at.offset(SIZE + 6, 0, SIZE + 6))) {
                        continue;
                    }
                    BlockPos center = ground(level, at);
                    int trees = obstacles(level, center);
                    if (trees == 0) {
                        return center;
                    }
                    if (trees > 0 && trees < fewest) {
                        best = center;
                        fewest = trees;
                    }
                }
            }
        }
        if (best == null) {
            debug(level, camp);
        }
        return best;
    }

    /** Warum um {@code camp} kein Platz ist (ins Protokoll; zum Nachsehen). */
    private static void debug(ServerLevel level, BlockPos camp) {
        java.util.Map<String, Integer> reasons = new java.util.TreeMap<>();
        for (int ix = -2; ix <= 2; ix++) {
            for (int iz = -2; iz <= 2; iz++) {
                BlockPos center = ground(level, camp.offset(ix * 4, 0, iz * 4));
                String reason = "frei";
                outer:
                for (int dx = -SIZE; dx <= SIZE; dx++) {
                    for (int dz = -SIZE; dz <= SIZE; dz++) {
                        int h = surface(level, center.getX() + dx, center.getZ() + dz, center.getY());
                        if (h == Integer.MIN_VALUE) {
                            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(center.getX() + dx, center.getY() + STEP + 2, center.getZ() + dz);
                            String what = "?";
                            for (int i = 0; i < 2 * STEP + 8; i++) {
                                BlockState state = level.getBlockState(pos);
                                if (!soil(state) && !clearable(state) && !tree(state)) {
                                    what = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
                                    break;
                                }
                                pos.move(Direction.DOWN);
                            }
                            reason = "Boden " + what;
                            break outer;
                        }
                        if (h - center.getY() > STEP || center.getY() - h > FILL) {
                            reason = "steil " + (h - center.getY());
                            break outer;
                        }
                    }
                }
                reasons.merge(reason, 1, Integer::sum);
            }
        }
        io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Kopfgeld] Kein Platz für das Lager bei {}: {}", camp, reasons);
    }

    /**
     * Fällt die Bäume, die ins Lager ragen – ganz: alle Stämme, die mit einem Stamm im Lager zusammenhängen, und das Laub um sie; Laub
     * über dem Lager auch, wenn sein Baum draußen steht.
     */
    public static void fell(ServerLevel level, BlockPos center) {
        java.util.Set<BlockPos> logs = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        for (int dx = -SIZE; dx <= SIZE; dx++) {
            for (int dz = -SIZE; dz <= SIZE; dz++) {
                for (int dy = -1; dy <= 10; dy++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    if (level.getBlockState(p).is(BlockTags.LOGS) && logs.add(p)) {
                        queue.add(p);
                    }
                }
            }
        }
        // die ganzen Bäume: zusammenhängende Stämme (auch schräg), höchstens 600
        while (!queue.isEmpty() && logs.size() < 600) {
            BlockPos p = queue.poll();
            for (int x = -1; x <= 1; x++) {
                for (int y = -1; y <= 1; y++) {
                    for (int z = -1; z <= 1; z++) {
                        BlockPos n = p.offset(x, y, z);
                        if (n.getY() >= center.getY() - 1 && !logs.contains(n) && level.getBlockState(n).is(BlockTags.LOGS)) {
                            logs.add(n);
                            queue.add(n);
                        }
                    }
                }
            }
        }
        java.util.Set<BlockPos> leaves = new java.util.HashSet<>();
        for (BlockPos log : logs) {
            for (BlockPos p : BlockPos.betweenClosed(log.offset(-3, -2, -3), log.offset(3, 3, 3))) {
                if (tree(level.getBlockState(p)) && level.getBlockState(p).is(BlockTags.LEAVES)) {
                    leaves.add(p.immutable());
                }
            }
        }
        for (int dx = -SIZE; dx <= SIZE; dx++) {
            for (int dz = -SIZE; dz <= SIZE; dz++) {
                for (int dy = 0; dy <= 6; dy++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    if (tree(level.getBlockState(p))) {
                        leaves.add(p);
                    }
                }
            }
        }
        for (BlockPos p : leaves) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (BlockPos p : logs) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            // wo ein Stamm im Boden stand, wächst Erde nach
            if (p.getY() == center.getY() - 1) {
                level.setBlock(p, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * Baut das Versteck (wenn der Platz frei ist) und gibt die Mitte auf dem Boden zurück – dort steht das Feuer, um das die Bande
     * lagert.
     */
    public static BlockPos build(ServerLevel level, BlockPos camp, long seed) {
        BlockPos center = find(level, camp);
        if (center == null) {
            return ground(level, camp);
        }
        if (!free(level, center)) {
            fell(level, center);
        }
        clear(level, center, seed);
        // das Feuer und zwei Sitzstämme
        level.setBlock(center, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), Block.UPDATE_ALL);
        level.setBlock(center.offset(-2, 0, 0), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z),
                Block.UPDATE_ALL);
        level.setBlock(center.offset(0, 0, 2), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X),
                Block.UPDATE_ALL);
        // zwei Zelte: eins längs (Norden), eins quer (Osten); innen Schlafdecken
        tentAlongX(level, center.offset(-2, 0, -3), DyeColor.BROWN, DyeColor.RED);
        tentAlongZ(level, center.offset(3, 0, -1), DyeColor.LIGHT_GRAY, DyeColor.GREEN);
        // die Kiste mit der Beute, ein Fass, eine Laterne am Pfosten
        BlockPos chest = center.offset(-3, 0, 2);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
        if (level.getBlockEntity(chest) instanceof ChestBlockEntity box) {
            box.setLootTable(ModLootTables.BOUNTY_HIDEOUT, seed);
        }
        level.setBlock(center.offset(-3, 0, 3), Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(center.offset(3, 0, 3), Blocks.SPRUCE_FENCE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(center.offset(3, 1, 3), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), Block.UPDATE_ALL);
        return center;
    }

    /**
     * Schafft rund um {@code center} Platz (bis {@link #SIZE} Blöcke weit, seit 3.1.0 auch für die Spur einer überfallenen Karawane):
     * Pflanzen und Schnee fort, den Boden einebnen (Buckel ab, Mulden aufgefüllt, oben wieder Gras oder Sand), um die Mitte zertretene
     * Erde.
     */
    public static void clear(ServerLevel level, BlockPos center, long seed) {
        int cy = center.getY();
        for (int dx = -SIZE; dx <= SIZE; dx++) {
            for (int dz = -SIZE; dz <= SIZE; dz++) {
                int x = center.getX() + dx;
                int z = center.getZ() + dz;
                int h = surface(level, x, z, cy);
                BlockState top = h == Integer.MIN_VALUE ? Blocks.GRASS_BLOCK.defaultBlockState() : level.getBlockState(new BlockPos(x, h - 1, z));
                if (!top.is(Blocks.GRASS_BLOCK) && !top.is(Blocks.PODZOL) && !top.is(Blocks.MYCELIUM) && !top.is(BlockTags.SAND)
                        && !top.is(Blocks.SNOW_BLOCK) && !top.is(Blocks.COARSE_DIRT) && !top.is(Blocks.MOSS_BLOCK)) {
                    top = null;
                } else if (top.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY)) {
                    top = top.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY, false);
                }
                for (int y = cy + STEP; y >= cy; y--) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!level.getBlockState(p).isAir()) {
                        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                // Mulden auffüllen
                BlockState fill = top != null && top.is(BlockTags.SAND) ? top : Blocks.DIRT.defaultBlockState();
                for (int y = Math.max(h == Integer.MIN_VALUE ? cy - 1 : h, cy - FILL - 1); y < cy - 1; y++) {
                    level.setBlock(new BlockPos(x, y, z), fill, Block.UPDATE_CLIENTS);
                }
                BlockPos below = new BlockPos(x, cy - 1, z);
                BlockState floor = level.getBlockState(below);
                if (top != null) {
                    level.setBlock(below, top, Block.UPDATE_CLIENTS);
                    floor = top;
                } else if (!soil(floor)) {
                    level.setBlock(below, fill, Block.UPDATE_CLIENTS);
                    floor = fill;
                }
                int ring = Math.max(Math.abs(dx), Math.abs(dz));
                long r = (seed ^ (dx * 73856093L) ^ (dz * 19349663L)) & 7;
                if (ring <= 2 && r < 5 && (floor.is(Blocks.GRASS_BLOCK) || floor.is(Blocks.DIRT) || floor.is(Blocks.PODZOL))) {
                    level.setBlock(below, (r & 1) == 0 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.DIRT_PATH.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Ein niedriges Zelt, drei Blöcke lang in Richtung Ost-West (Mitte bei {@code mid}): zwei Dachreihen, oben der First. */
    private static void tentAlongX(ServerLevel level, BlockPos mid, DyeColor cloth, DyeColor blanket) {
        BlockState stair = Blocks.WOOL_STAIRS.pick(cloth).defaultBlockState();
        BlockState slab = Blocks.WOOL_SLAB.pick(cloth).defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        for (int dx = -1; dx <= 1; dx++) {
            level.setBlock(mid.offset(dx, 0, -1), stair.setValue(StairBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
            level.setBlock(mid.offset(dx, 0, 1), stair.setValue(StairBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
            level.setBlock(mid.offset(dx, 1, 0), slab, Block.UPDATE_ALL);
        }
        level.setBlock(mid, Blocks.CARPET.pick(blanket).defaultBlockState(), Block.UPDATE_ALL);
    }

    /** Ein niedriges Zelt, drei Blöcke lang in Richtung Nord-Süd. */
    private static void tentAlongZ(ServerLevel level, BlockPos mid, DyeColor cloth, DyeColor blanket) {
        BlockState stair = Blocks.WOOL_STAIRS.pick(cloth).defaultBlockState();
        BlockState slab = Blocks.WOOL_SLAB.pick(cloth).defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        for (int dz = -1; dz <= 1; dz++) {
            level.setBlock(mid.offset(-1, 0, dz), stair.setValue(StairBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
            level.setBlock(mid.offset(1, 0, dz), stair.setValue(StairBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
            level.setBlock(mid.offset(0, 1, dz), slab, Block.UPDATE_ALL);
        }
        level.setBlock(mid, Blocks.CARPET.pick(blanket).defaultBlockState(), Block.UPDATE_ALL);
    }
}
