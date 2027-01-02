package io.github.sirschrolli.kingdomsatwar.war.ruin;

import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Volcanic;
import io.github.sirschrolli.kingdomsatwar.registry.Wildfire;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Wie ein Haus nach dem Brand aussieht: Das Dach ist fort, die Mauern stehen noch mannshoch mit zackigem Rand (an den Ecken höher), der steinerne Kamin ragt allein in den Himmel, das Holz ist
 * verkohlt, drinnen liegen gestürzte Balken, Asche und Schutt, ringsum ist die Erde verbrannt. Was hängt, fällt: Nichts schwebt. Truhen und alles andere mit Inhalt bleibt stehen.
 */
final class Arson {
    /** So weit (Blöcke) um das Haus brennt die Erde, und so weit ragt ein Dach über die Mauer. */
    private static final int AROUND = 2;
    /** So weit zur Seite trägt ein Balken, der nirgends aufliegt. */
    private static final int SPAN = 3;
    private static final int FAR = 1_000_000;

    private final ServerLevel level;
    private final BoundingBox box;
    private final RandomSource random;
    private final int floor;
    private final int x0;
    private final int y0;
    private final int z0;
    private final int w;
    private final int h;
    private final int d;
    private final BlockState[] old;
    private final BlockState[] now;

    private Arson(ServerLevel level, BoundingBox house, long seed) {
        this.level = level;
        this.box = house;
        this.random = RandomSource.create(seed);
        // (der Kasten eines Hauses beginnt zwei Blöcke unter seinem Fußboden)
        this.floor = house.minY() + 2;
        this.x0 = house.minX() - AROUND;
        this.z0 = house.minZ() - AROUND;
        this.y0 = this.floor - 1;
        this.w = house.getXSpan() + 2 * AROUND;
        this.d = house.getZSpan() + 2 * AROUND;
        this.h = house.maxY() - this.y0 + 1;
        this.old = new BlockState[this.w * this.h * this.d];
        for (int cell = 0; cell < this.old.length; cell++) {
            this.old[cell] = level.getBlockState(this.pos(cell));
        }
        this.now = this.old.clone();
    }

    /**
     * Brennt {@code house} nieder und merkt sich darin, was vorher dort stand.
     *
     * @param others die Kästen der Nachbarhäuser: Ihnen geschieht nichts
     */
    static void burn(ServerLevel level, Ruin.House house, List<BoundingBox> others, long seed) {
        Arson fire = new Arson(level, house.box, seed);
        fire.walls(others);
        fire.fall();
        fire.rubble();
        fire.scorch(others);
        fire.apply(house);
    }

    private int at(int x, int y, int z) {
        return (y * this.d + z) * this.w + x;
    }

    private BlockPos pos(int cell) {
        return new BlockPos(this.x0 + cell % this.w, this.y0 + cell / (this.w * this.d), this.z0 + cell / this.w % this.d);
    }

    private boolean inside(int x, int z) {
        return x >= AROUND && z >= AROUND && x < this.w - AROUND && z < this.d - AROUND;
    }

    private static boolean elsewhere(List<BoundingBox> others, int x, int z) {
        for (BoundingBox other : others) {
            if (x >= other.minX() && x <= other.maxX() && z >= other.minZ() && z <= other.maxZ()) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Was brennt
    // =====================================================================================

    private static boolean wooden(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS) || state.is(BlockTags.WOODEN_STAIRS) || state.is(BlockTags.WOODEN_SLABS);
    }

    /** Brennt ab, ohne dass etwas davon bleibt (Türen, Betten, Zäune, Stoffe, Stroh, Pflanzen). */
    private static boolean tinder(BlockState state) {
        return state.is(BlockTags.WOODEN_DOORS) || state.is(BlockTags.WOODEN_TRAPDOORS) || state.is(BlockTags.WOODEN_FENCES) || state.is(BlockTags.FENCE_GATES) || state.is(BlockTags.BEDS)
                || state.is(BlockTags.WOOL) || state.is(BlockTags.WOOL_CARPETS) || state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.WOODEN_PRESSURE_PLATES)
                || state.getBlock() instanceof IronBarsBlock || state.is(BlockTags.WOODEN_BUTTONS) || state.is(Blocks.HAY_BLOCK) || state.is(Blocks.BOOKSHELF) || state.is(Blocks.LADDER) || state.ignitedByLava();
    }

    /** Der Boden der Landschaft: Ihm tut das Feuer nichts. */
    private static boolean land(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.GRAVEL) || state.is(Blocks.DIRT_PATH) || state.is(Blocks.FARMLAND)
                || !state.getFluidState().isEmpty();
    }

    private static boolean solid(BlockState state) {
        return state.isSolid() && !state.is(BlockTags.LEAVES);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static BlockState like(BlockState from, BlockState to) {
        for (Property property : from.getProperties()) {
            if (to.hasProperty(property)) {
                to = to.setValue(property, from.getValue(property));
            }
        }
        return to;
    }

    /** Dasselbe Stück, verkohlt. */
    private static BlockState charred(BlockState state) {
        if (state.is(BlockTags.LOGS)) {
            return like(state, ModBlocks.CHARRED_LOG.get().defaultBlockState());
        }
        if (state.getBlock() instanceof StairBlock) {
            return like(state, ModBlocks.CHARRED_PLANKS.stairs().get().defaultBlockState());
        }
        if (state.getBlock() instanceof SlabBlock) {
            return like(state, ModBlocks.CHARRED_PLANKS.slab().get().defaultBlockState());
        }
        return ModBlocks.CHARRED_PLANKS.base().get().defaultBlockState();
    }

    /** Ein weicher Verlauf zwischen 0 und 1 (damit der Mauerrand in Zacken läuft und nicht flimmert). */
    private double wave(double x, double z, double phase) {
        return 0.5 + 0.25 * (Math.sin(x * 0.83 + phase) + Math.sin(z * 0.71 + phase * 1.7)) * 0.9 + 0.12 * Math.sin((x + z) * 1.9 + phase * 2.3);
    }

    // =====================================================================================
    // Dach und Mauern
    // =====================================================================================

    private void walls(List<BoundingBox> others) {
        double phase = this.random.nextDouble() * 20.0;
        // der Kamin: wo Stein vom Fußboden bis ganz nach oben reicht (ganze Mauern aus Stein sind keiner)
        int[] stone = new int[this.w * this.d];
        int highest = 0;
        for (int x = AROUND; x < this.w - AROUND; x++) {
            for (int z = AROUND; z < this.d - AROUND; z++) {
                int y = 1;
                while (y + 1 < this.h && solid(this.old[this.at(x, y + 1, z)]) && !wooden(this.old[this.at(x, y + 1, z)]) && !tinder(this.old[this.at(x, y + 1, z)])) {
                    y++;
                }
                stone[z * this.w + x] = y;
                highest = Math.max(highest, y);
            }
        }
        int tall = Math.max(8, highest - 1);
        boolean one = Arrays.stream(stone).filter(y -> y >= tall).count() <= 9;
        for (int x = 0; x < this.w; x++) {
            for (int z = 0; z < this.d; z++) {
                if (!this.inside(x, z) && elsewhere(others, this.x0 + x, this.z0 + z)) {
                    continue;
                }
                boolean chimney = one && stone[z * this.w + x] >= tall;
                int edge = Math.min(Math.min(x - AROUND, this.w - 1 - AROUND - x), Math.min(z - AROUND, this.d - 1 - AROUND - z));
                boolean corner = Math.min(x - AROUND, this.w - 1 - AROUND - x) <= 1 && Math.min(z - AROUND, this.d - 1 - AROUND - z) <= 1;
                double stands = 1.3 + 3.7 * Mth.clamp(this.wave(this.x0 + x, this.z0 + z, phase), 0.0, 1.0) + (corner ? 1.6 : 0.0) + this.random.nextDouble() * 0.9 - (edge > 1 ? 1.6 : 0.0);
                for (int y = 1; y < this.h; y++) {
                    int cell = this.at(x, y, z);
                    BlockState state = this.old[cell];
                    if (state.isAir() || state.hasBlockEntity() && !state.is(BlockTags.ALL_SIGNS) && !state.is(BlockTags.BANNERS)) {
                        continue;
                    }
                    int over = y - 1;                                                          // Blöcke über dem Fußboden (0: er selbst)
                    if (!this.inside(x, z) && (over < 3 || land(state))) {
                        continue;                                                              // ringsum nur der Dachüberstand
                    }
                    if (chimney && y <= stone[z * this.w + x]) {
                        continue;
                    }
                    if (over == 0) {
                        if (wooden(state) && this.random.nextInt(100) < 64) {
                            this.now[cell] = charred(state);
                        }
                        continue;
                    }
                    if (land(state)) {
                        continue;
                    }
                    if (over >= 3 && !wooden(state) && this.tile(x, y, z)) {
                        this.now[cell] = Blocks.AIR.defaultBlockState();                       // ein Ziegeldach stürzt ein, auch wo die Balken darunter noch stehen
                        continue;
                    }
                    if (over > stands) {
                        // nur einzelne Balken stehen noch
                        boolean beam = state.is(BlockTags.LOGS) && over < stands + 3.0 && this.random.nextInt(100) < 38;
                        this.now[cell] = beam ? charred(state) : Blocks.AIR.defaultBlockState();
                    } else if (wooden(state)) {
                        this.now[cell] = charred(state);
                    } else if (tinder(state) || !solid(state) && this.random.nextInt(100) < 80) {
                        this.now[cell] = Blocks.AIR.defaultBlockState();
                    }
                }
            }
        }
    }

    /** Ein Stück Ziegel- oder Steindach: eine Treppe oder Stufe, oder ein ganzer Block, über dem nichts mehr kommt und der an eine grenzt. */
    private boolean tile(int x, int y, int z) {
        BlockState state = this.old[this.at(x, y, z)];
        if (state.getBlock() instanceof StairBlock || state.getBlock() instanceof SlabBlock) {
            return true;
        }
        if (!solid(state) || y + 1 < this.h && solid(this.old[this.at(x, y + 1, z)])) {
            return false;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            for (int dy = -1; dy <= 1; dy++) {
                int nx = x + side.getStepX();
                int nz = z + side.getStepZ();
                if (nx >= 0 && nz >= 0 && nx < this.w && nz < this.d && y + dy >= 1 && y + dy < this.h) {
                    BlockState beside = this.old[this.at(nx, y + dy, nz)];
                    if (!wooden(beside) && (beside.getBlock() instanceof StairBlock || beside.getBlock() instanceof SlabBlock)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Was keinen Halt mehr hat, fällt: Senkrecht trägt alles, zur Seite nur {@value #SPAN} Blöcke weit. */
    private void fall() {
        int[] cost = new int[this.now.length];
        Arrays.fill(cost, FAR);
        ArrayDeque<Integer> open = new ArrayDeque<>();
        for (int x = 0; x < this.w; x++) {
            for (int z = 0; z < this.d; z++) {
                for (int y = 0; y <= 1; y++) {
                    int cell = this.at(x, y, z);
                    if (solid(this.now[cell])) {
                        cost[cell] = 0;
                        open.add(cell);
                    }
                }
            }
        }
        while (!open.isEmpty()) {
            int cell = open.pollFirst();
            int x = cell % this.w;
            int z = cell / this.w % this.d;
            int y = cell / (this.w * this.d);
            for (Direction side : Direction.values()) {
                int nx = x + side.getStepX();
                int ny = y + side.getStepY();
                int nz = z + side.getStepZ();
                if (nx < 0 || ny < 0 || nz < 0 || nx >= this.w || ny >= this.h || nz >= this.d) {
                    continue;
                }
                int next = this.at(nx, ny, nz);
                int more = side == Direction.UP ? 0 : 1;
                if (solid(this.now[next]) && cost[next] > cost[cell] + more) {
                    cost[next] = cost[cell] + more;
                    if (more == 0) {
                        open.addFirst(next);
                    } else {
                        open.addLast(next);
                    }
                }
            }
        }
        for (int cell = this.w * this.d * 2; cell < this.now.length; cell++) {
            if (solid(this.now[cell]) && cost[cell] > SPAN && !this.now[cell].hasBlockEntity()) {
                this.now[cell] = Blocks.AIR.defaultBlockState();
            }
        }
    }

    // =====================================================================================
    // Was am Boden liegt
    // =====================================================================================

    private void rubble() {
        for (int x = AROUND; x < this.w - AROUND; x++) {
            for (int z = AROUND; z < this.d - AROUND; z++) {
                int cell = this.at(x, 2, z);
                BlockState below = this.now[this.at(x, 1, z)];
                if (!this.now[cell].isAir() || !below.isFaceSturdy(this.level, this.pos(this.at(x, 1, z)), Direction.UP)) {
                    continue;
                }
                int roll = this.random.nextInt(100);
                if (roll < 13) {
                    this.now[cell] = ModBlocks.CHARRED_PLANKS.slab().get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
                } else if (roll < 21) {
                    // ein gestürzter Balken, wenn Platz ist, zwei Blöcke lang
                    Direction.Axis axis = this.random.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z;
                    BlockState log = ModBlocks.CHARRED_LOG.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
                    this.now[cell] = log;
                    int nx = x + (axis == Direction.Axis.X ? 1 : 0);
                    int nz = z + (axis == Direction.Axis.Z ? 1 : 0);
                    if (this.inside(nx, nz) && this.now[this.at(nx, 2, nz)].isAir()) {
                        this.now[this.at(nx, 2, nz)] = log;
                    }
                } else if (roll < 27) {
                    this.now[cell] = Blocks.COBBLESTONE_SLAB.defaultBlockState();
                } else if (roll < 74) {
                    this.now[cell] = Volcanic.FRESH_ASH.get().defaultBlockState();
                }
            }
        }
    }

    /** Ringsum ist das Gras verbrannt und die Asche verweht. */
    private void scorch(List<BoundingBox> others) {
        for (int x = 0; x < this.w; x++) {
            for (int z = 0; z < this.d; z++) {
                if (this.inside(x, z) || elsewhere(others, this.x0 + x, this.z0 + z)) {
                    continue;
                }
                double off = Math.hypot(Math.max(0, Math.max(AROUND - x, x - (this.w - 1 - AROUND))), Math.max(0, Math.max(AROUND - z, z - (this.d - 1 - AROUND))));
                if (this.random.nextDouble() > 0.95 - 0.28 * off) {
                    continue;
                }
                for (int y = 3; y >= 0; y--) {
                    int cell = this.at(x, y, z);
                    BlockState state = this.now[cell];
                    if (state.isAir() || !solid(state)) {
                        continue;
                    }
                    int up = this.at(x, y + 1, z);
                    if (state.is(Blocks.GRASS_BLOCK)) {
                        this.now[cell] = Wildfire.BURNT_SOIL.get().defaultBlockState();
                        if (!this.now[up].hasBlockEntity() && !solid(this.now[up]) && this.now[up].getFluidState().isEmpty()) {
                            this.now[up] = this.random.nextInt(5) < 2 ? Volcanic.FRESH_ASH.get().defaultBlockState() : Blocks.AIR.defaultBlockState();
                        }
                    } else if (state.isFaceSturdy(this.level, this.pos(cell), Direction.UP) && this.now[up].isAir() && this.random.nextInt(3) == 0) {
                        this.now[up] = Volcanic.FRESH_ASH.get().defaultBlockState();
                    }
                    break;
                }
            }
        }
    }

    // =====================================================================================
    // In die Welt
    // =====================================================================================

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private void apply(Ruin.House house) {
        // (ganze Türen und Betten: Eine Hälfte allein gibt es nicht)
        for (int cell = 0; cell < this.now.length; cell++) {
            BlockState state = this.old[cell];
            if (this.now[cell] == state || !(state.getBlock() instanceof DoorBlock) && !(state.getBlock() instanceof BedBlock)) {
                continue;
            }
            BlockPos at = this.pos(cell);
            BlockPos other = state.getBlock() instanceof DoorBlock
                    ? state.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER ? at.above() : at.below()
                    : at.relative(BedBlock.getConnectedDirection(state));
            int there = this.cell(other);
            if (there >= 0 && this.old[there].is(state.getBlock())) {
                this.now[there] = Blocks.AIR.defaultBlockState();
            }
        }
        List<Integer> changed = new ArrayList<>();
        for (int cell = 0; cell < this.now.length; cell++) {
            if (this.now[cell] != this.old[cell]) {
                changed.add(cell);
            }
        }
        // von oben nach unten: So fällt beim Setzen nichts von selbst ab
        for (int i = changed.size() - 1; i >= 0; i--) {
            this.level.setBlock(this.pos(changed.get(i)), this.now[changed.get(i)], QUIET);
        }
        // was jetzt an nichts mehr hängt (Fackeln, Ranken, Laternen), ist auch fort
        for (int round = 0; round < 3; round++) {
            boolean any = false;
            for (int cell = this.now.length - 1; cell >= 0; cell--) {
                BlockPos at = this.pos(cell);
                BlockState state = this.now[cell];
                if (!state.isAir() && !solid(state) && !state.hasBlockEntity() && state.getFluidState().isEmpty() && !state.canSurvive(this.level, at)) {
                    this.now[cell] = Blocks.AIR.defaultBlockState();
                    this.level.setBlock(at, this.now[cell], QUIET);
                    any = true;
                }
            }
            if (!any) {
                break;
            }
        }
        house.was.clear();
        for (int cell = 0; cell < this.now.length; cell++) {
            if (this.now[cell] != this.old[cell]) {
                house.was.put(this.pos(cell).asLong(), this.old[cell]);
            }
        }
        house.burnt = true;
        house.back = 0;
    }

    private int cell(BlockPos pos) {
        int x = pos.getX() - this.x0;
        int y = pos.getY() - this.y0;
        int z = pos.getZ() - this.z0;
        return x < 0 || y < 0 || z < 0 || x >= this.w || y >= this.h || z >= this.d ? -1 : this.at(x, y, z);
    }
}
