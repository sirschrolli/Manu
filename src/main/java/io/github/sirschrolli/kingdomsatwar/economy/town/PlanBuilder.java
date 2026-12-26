package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import org.jspecify.annotations.Nullable;

/**
 * Werkzeug zum Zeichnen eines Bauplans: merkt sich Blöcke in lokalen Koordinaten (x rechts, y oben, z hinten; vorn ist
 * −z) und erzeugt daraus einen {@link Blueprint}. Spätere Blöcke ersetzen frühere an derselben Stelle.
 */
final class PlanBuilder {
    private final Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
    private final List<BlockPos> footprint = new ArrayList<>();
    private final List<BlockPos> yard = new ArrayList<>();
    private final List<BlockPos> beds = new ArrayList<>();
    private final List<BlockPos> marks = new ArrayList<>();
    private final Map<String, BlockPos> anchors = new LinkedHashMap<>();
    private final List<RoofPart> roofParts = new ArrayList<>();
    private final Map<Long, Integer> roofTops = new HashMap<>();
    /** Was erst kommt, wenn die Dächer stehen (die Fenster der Gauben). */
    private final List<Runnable> afterRoofs = new ArrayList<>();
    private BlockState foundation = Blocks.COBBLESTONE.defaultBlockState();
    private @Nullable BlockPos chest;
    private @Nullable BlockPos work;
    private BlockPos entrance = new BlockPos(0, 0, -1);

    // ---------------------------------------------------------------- Grundlagen

    PlanBuilder set(int x, int y, int z, BlockState state) {
        this.plan.put(new BlockPos(x, y, z), state);
        return this;
    }

    PlanBuilder set(int x, int y, int z, Block block) {
        return this.set(x, y, z, block.defaultBlockState());
    }

    @Nullable BlockState get(int x, int y, int z) {
        return this.plan.get(new BlockPos(x, y, z));
    }

    PlanBuilder fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
                    this.set(x, y, z, state);
                }
            }
        }
        return this;
    }

    PlanBuilder fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        return this.fill(x0, y0, z0, x1, y1, z1, block.defaultBlockState());
    }

    /** Ausdrücklich Luft (z. B. ein Schacht unter der Erde). */
    PlanBuilder air(int x0, int y0, int z0, int x1, int y1, int z1) {
        return this.fill(x0, y0, z0, x1, y1, z1, Blocks.AIR.defaultBlockState());
    }

    /** Nur der Rand eines Rechtecks (Wände). */
    PlanBuilder ring(int x0, int z0, int x1, int z1, int y0, int y1, BlockState state) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                this.set(x, y, z0, state);
                this.set(x, y, z1, state);
            }
            for (int z = z0; z <= z1; z++) {
                this.set(x0, y, z, state);
                this.set(x1, y, z, state);
            }
        }
        return this;
    }

    // ---------------------------------------------------------------- Gelände und Marken

    /** Grundfläche, unter der ein Fundament bis zum Gelände aufgefüllt wird (aus {@code material}). */
    PlanBuilder foundation(int x0, int z0, int x1, int z1, BlockState material) {
        this.foundation = material;
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                BlockPos p = new BlockPos(x, 0, z);
                if (!this.footprint.contains(p)) {
                    this.footprint.add(p);
                }
            }
        }
        return this;
    }

    /** Garten oder Hof (seit 1.0 Beta 17): Rasen, unter dem mit Erde bis zum Gelände aufgefüllt wird. */
    PlanBuilder yard(int x0, int z0, int x1, int z1) {
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                this.earth(x, z);
                this.set(x, -1, z, Blocks.GRASS_BLOCK);
            }
        }
        return this;
    }

    private void earth(int x, int z) {
        BlockPos p = new BlockPos(x, 0, z);
        if (!this.yard.contains(p)) {
            this.yard.add(p);
        }
    }

    /** Fundament nur unter den Außenmauern (seit 1.0 Beta 17); darinnen liegt der Fußboden auf aufgeschütteter Erde. */
    PlanBuilder footing(int x0, int z0, int x1, int z1, BlockState material) {
        this.foundation(x0, z0, x1, z0, material).foundation(x0, z1, x1, z1, material);
        this.foundation(x0, z0, x0, z1, material).foundation(x1, z0, x1, z1, material);
        for (int z = z0 + 1; z < z1; z++) {
            for (int x = x0 + 1; x < x1; x++) {
                this.earth(x, z);
            }
        }
        return this;
    }

    PlanBuilder chestAt(int x, int y, int z, Direction facing) {
        this.set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
        this.chest = new BlockPos(x, y, z);
        return this;
    }

    /** Merkt eine schon gesetzte Truhe als die Truhe des Gebäudes. */
    PlanBuilder chest(int x, int y, int z) {
        this.chest = new BlockPos(x, y, z);
        return this;
    }

    PlanBuilder workAt(int x, int y, int z) {
        this.work = new BlockPos(x, y, z);
        return this;
    }

    PlanBuilder entranceAt(int x, int y, int z) {
        this.entrance = new BlockPos(x, y, z);
        return this;
    }

    PlanBuilder mark(int x, int y, int z) {
        this.marks.add(new BlockPos(x, y, z));
        return this;
    }

    /** Eine benannte Stelle, die ein Beruf braucht (z. B. der Schacht der Mine oder der Amboss der Schmiede). */
    PlanBuilder anchor(String name, int x, int y, int z) {
        this.anchors.put(name, new BlockPos(x, y, z));
        return this;
    }

    // ---------------------------------------------------------------- Bauteile

    static BlockState stairs(Block block, Direction facing, Half half) {
        return block.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half);
    }

    static BlockState stairs(Block block, Direction facing, Half half, StairsShape shape) {
        return stairs(block, facing, half).setValue(StairBlock.SHAPE, shape);
    }

    static BlockState slab(Block block, SlabType type) {
        return block.defaultBlockState().setValue(SlabBlock.TYPE, type);
    }

    static BlockState log(Block block, Direction.Axis axis) {
        return block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    /** Tür (unten bei y, oben bei y + 1); {@code facing}: Blickrichtung beim Hineingehen. */
    PlanBuilder door(int x, int y, int z, Block door, Direction facing) {
        BlockState state = door.defaultBlockState().setValue(DoorBlock.FACING, facing);
        this.set(x, y, z, state.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        this.set(x, y + 1, z, state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        return this;
    }

    /** Bett: Fußende bei (x, y, z), Kopfende einen Block weiter in Richtung {@code facing}. */
    PlanBuilder bed(int x, int y, int z, Block bed, Direction facing) {
        BlockState state = bed.defaultBlockState().setValue(BedBlock.FACING, facing);
        this.set(x, y, z, state.setValue(BedBlock.PART, BedPart.FOOT));
        this.set(x + facing.getStepX(), y, z + facing.getStepZ(), state.setValue(BedBlock.PART, BedPart.HEAD));
        this.beds.add(new BlockPos(x + facing.getStepX(), y, z + facing.getStepZ()));
        return this;
    }

    /** Fensterladen neben einem Fenster: aufgeklappt an der Wand (zeigt nach {@code facing}). */
    PlanBuilder shutter(int x, int y, int z, Block shutter, Direction facing, Half half) {
        return this.set(x, y, z, shutter.defaultBlockState().setValue(TrapDoorBlock.FACING, facing).setValue(TrapDoorBlock.OPEN, true)
                .setValue(TrapDoorBlock.HALF, half));
    }

    PlanBuilder hangingLantern(int x, int y, int z, Block lantern) {
        return this.set(x, y, z, lantern.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    PlanBuilder standingLantern(int x, int y, int z, Block lantern) {
        return this.set(x, y, z, lantern.defaultBlockState().setValue(LanternBlock.HANGING, false));
    }

    /**
     * Satteldach mit First entlang z (Giebel vorn bei z0 und hinten bei z1), Wände bei x0 und x1, Traufe auf Höhe y.
     * Das Dach steht vorn und hinten einen Block über; die Giebeldreiecke füllt {@code gable}, den First {@code ridge}.
     * Gibt die Höhe des Firsts zurück.
     */
    int gableAlongZ(int x0, int x1, int z0, int z1, int y, Block stairs, BlockState ridge, BlockState gable) {
        for (int i = 0; ; i++) {
            int left = x0 - 1 + i;
            int right = x1 + 1 - i;
            int h = y + i;
            if (left > right) {
                return h - 1;
            }
            if (left == right) {
                for (int z = z0 - 1; z <= z1 + 1; z++) {
                    this.set(left, h, z, ridge);
                }
                return h;
            }
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                this.set(left, h, z, stairs(stairs, Direction.EAST, Half.BOTTOM));
                this.set(right, h, z, stairs(stairs, Direction.WEST, Half.BOTTOM));
            }
            // Giebeldreiecke; in der untersten Reihe auch die Traufseiten (sonst bliebe unter dem Überstand eine Lücke)
            for (int x = left + 1; x < right; x++) {
                this.set(x, h, z0, gable);
                this.set(x, h, z1, gable);
            }
            if (i == 0) {
                for (int z = z0; z <= z1; z++) {
                    this.set(x0, h, z, gable);
                    this.set(x1, h, z, gable);
                }
            }
        }
    }

    /** Satteldach mit First entlang x (Traufen vorn bei z0 und hinten bei z1, Giebel links bei x0 und rechts bei x1). */
    int gableAlongX(int x0, int x1, int z0, int z1, int y, Block stairs, BlockState ridge, BlockState gable) {
        for (int i = 0; ; i++) {
            int front = z0 - 1 + i;
            int back = z1 + 1 - i;
            int h = y + i;
            if (front > back) {
                return h - 1;
            }
            if (front == back) {
                for (int x = x0 - 1; x <= x1 + 1; x++) {
                    this.set(x, h, front, ridge);
                }
                return h;
            }
            for (int x = x0 - 1; x <= x1 + 1; x++) {
                this.set(x, h, front, stairs(stairs, Direction.SOUTH, Half.BOTTOM));
                this.set(x, h, back, stairs(stairs, Direction.NORTH, Half.BOTTOM));
            }
            for (int z = front + 1; z < back; z++) {
                this.set(x0, h, z, gable);
                this.set(x1, h, z, gable);
            }
            if (i == 0) {
                for (int x = x0; x <= x1; x++) {
                    this.set(x, h, z0, gable);
                    this.set(x, h, z1, gable);
                }
            }
        }
    }

    /** Walm- bzw. Zeltdach über dem Rechteck (x0..x1, z0..z1) ab Höhe y; gibt die Höhe der Spitze zurück. */
    int hipRoof(int x0, int z0, int x1, int z1, int y, Block stairs, BlockState top) {
        this.sealHip(x0, z0, x1, z1, y);
        for (int k = 0; ; k++) {
            int xa = x0 + k;
            int xb = x1 - k;
            int za = z0 + k;
            int zb = z1 - k;
            int h = y + k;
            if (xa > xb || za > zb) {
                return h - 1;
            }
            if (xa == xb || za == zb) {
                this.fill(xa, h, za, xb, h, zb, top);
                return h;
            }
            for (int x = xa + 1; x < xb; x++) {
                this.set(x, h, za, stairs(stairs, Direction.SOUTH, Half.BOTTOM));
                this.set(x, h, zb, stairs(stairs, Direction.NORTH, Half.BOTTOM));
            }
            for (int z = za + 1; z < zb; z++) {
                this.set(xa, h, z, stairs(stairs, Direction.EAST, Half.BOTTOM));
                this.set(xb, h, z, stairs(stairs, Direction.WEST, Half.BOTTOM));
            }
            this.set(xa, h, za, stairs(stairs, Direction.SOUTH, Half.BOTTOM, StairsShape.OUTER_LEFT));
            this.set(xb, h, za, stairs(stairs, Direction.SOUTH, Half.BOTTOM, StairsShape.OUTER_RIGHT));
            this.set(xa, h, zb, stairs(stairs, Direction.NORTH, Half.BOTTOM, StairsShape.OUTER_RIGHT));
            this.set(xb, h, zb, stairs(stairs, Direction.NORTH, Half.BOTTOM, StairsShape.OUTER_LEFT));
        }
    }

    /**
     * Seit 1.0 Beta 11 (beim Testen gefunden): Steht der unterste Ring eines Walmdachs über – unter ihm ist nichts –, sitzt der
     * nächste Ring einen Block höher auf der Mauer. Endet die Mauer einen Block unter der Traufe, bliebe ringsum ein Schlitz
     * zwischen Mauer und Dach; dort wächst sie aus demselben Block mit.
     */
    private void sealHip(int x0, int z0, int x1, int z1, int y) {
        if (x1 - x0 < 2 || z1 - z0 < 2) {
            return;
        }
        int open = 0;
        int closed = 0;
        for (int x = x0 + 1; x < x1; x++) {
            for (int z : new int[] {z0, z1}) {
                if (full(this.get(x, y - 1, z))) {
                    closed++;
                } else {
                    open++;
                }
            }
        }
        for (int z = z0 + 1; z < z1; z++) {
            for (int x : new int[] {x0, x1}) {
                if (full(this.get(x, y - 1, z))) {
                    closed++;
                } else {
                    open++;
                }
            }
        }
        if (open < closed) {
            return;             // das Dach sitzt schon mit dem untersten Ring auf der Mauer
        }
        for (int x = x0 + 1; x <= x1 - 1; x++) {
            this.sealEave(x, y, z0 + 1);
            this.sealEave(x, y, z1 - 1);
        }
        for (int z = z0 + 2; z <= z1 - 2; z++) {
            this.sealEave(x0 + 1, y, z);
            this.sealEave(x1 - 1, y, z);
        }
    }

    /** Ist an (x, y, z) nichts und darunter ein voller Mauerblock (ohne Inhalt, kein Laub), kommt derselbe Block darauf. */
    private void sealEave(int x, int y, int z) {
        BlockState here = this.get(x, y, z);
        if (here != null && !here.isAir()) {
            return;
        }
        BlockState wall = this.get(x, y - 1, z);
        if (!full(wall) || wall.hasBlockEntity() || wall.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock) {
            return;
        }
        this.set(x, y, z, wall);
    }

    /** Ein voller Block (Mauer), keine Stufe, Platte, Zaun oder Luft. */
    private static boolean full(@Nullable BlockState state) {
        return state != null && state.isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    // ---------------------------------------------------------------- Dächer aus mehreren Dachkörpern

    /** Form eines Dachkörpers. Z: First entlang z (Giebel vorn und hinten), X: First entlang x (Giebel links und rechts). */
    enum RoofShape { GABLE_Z, GABLE_X, HIP, HALF_HIP_Z, HALF_HIP_X }

    /**
     * Ein Dachkörper über den Wänden (x0..x1, z0..z1): Traufe auf Höhe {@code y}, ein Block Überstand ringsum, je Block
     * Abstand zur Traufe {@code pitch} Blöcke höher. {@code gable} füllt Giebeldreiecke und den Kranz über den Wänden
     * ({@code null}: offenes Dach auf Pfosten). Beim Krüppelwalm steigt der Giebel {@code hipAt} Blöcke, dann ist er
     * abgewalmt.
     */
    record RoofPart(RoofShape shape, int x0, int z0, int x1, int z1, int y, int pitch, int hipAt, Block stairs, BlockState ridge,
            @Nullable BlockState gable, @Nullable Trim trim, @Nullable Direction dormer) {
        /** Liegen links und rechts Traufen (sonst Giebel)? */
        private boolean eavesX() {
            return this.shape != RoofShape.GABLE_X && this.shape != RoofShape.HALF_HIP_X;
        }

        /** Liegen vorn und hinten Traufen (sonst Giebel)? */
        private boolean eavesZ() {
            return this.shape != RoofShape.GABLE_Z && this.shape != RoofShape.HALF_HIP_Z;
        }

        /** Wie weit das Dach auf dieser Seite übersteht (eine Gaube hinten, im großen Dach, gar nicht). */
        private int over(boolean eaves, Direction side) {
            return this.dormer == side.getOpposite() ? 0
                    : this.trim == null ? 1 : eaves ? this.trim.kick() != null ? 2 : 1 : this.trim.over();
        }

        int minX() {
            return this.x0 - this.over(this.eavesX(), Direction.WEST);
        }

        int maxX() {
            return this.x1 + this.over(this.eavesX(), Direction.EAST);
        }

        int minZ() {
            return this.z0 - this.over(this.eavesZ(), Direction.NORTH);
        }

        int maxZ() {
            return this.z1 + this.over(this.eavesZ(), Direction.SOUTH);
        }

        /** Der Ortgang: die äußerste Reihe über einem Giebel. */
        boolean edge(int x, int z) {
            return !this.eavesZ() && (z == this.minZ() && this.dormer != Direction.SOUTH || z == this.maxZ() && this.dormer != Direction.NORTH)
                    || !this.eavesX() && (x == this.minX() && this.dormer != Direction.EAST || x == this.maxX() && this.dormer != Direction.WEST);
        }

        boolean inside(int x, int z) {
            return x >= this.x0 && x <= this.x1 && z >= this.z0 && z <= this.z1;
        }

        boolean onWall(int x, int z) {
            return x >= this.x0 && x <= this.x1 && z >= this.z0 && z <= this.z1
                    && (x == this.x0 || x == this.x1 || z == this.z0 || z == this.z1);
        }

        /** Abstand zur Traufe (in Blöcken) und die Richtung, in die die Dachtreppe dort ansteigt ({@code null}: First). */
        Slope slope(int x, int z) {
            int w = x - (this.x0 - 1);
            int e = this.x1 + 1 - x;
            int n = z - (this.z0 - 1);
            int s = this.z1 + 1 - z;
            int k = this.hipAt;
            int[] d = switch (this.shape) {
                case GABLE_Z -> new int[] {w, e, Integer.MAX_VALUE, Integer.MAX_VALUE};
                case GABLE_X -> new int[] {Integer.MAX_VALUE, Integer.MAX_VALUE, n, s};
                case HIP -> new int[] {w, e, n, s};
                case HALF_HIP_Z -> new int[] {w, e, n + k, s + k};
                case HALF_HIP_X -> new int[] {w + k, e + k, n, s};
            };
            int min = Math.min(Math.min(d[0], d[1]), Math.min(d[2], d[3]));
            boolean west = d[0] == min;
            boolean east = d[1] == min;
            boolean north = d[2] == min;
            boolean south = d[3] == min;
            Direction up;
            if (west && east || north && south) {
                up = null;
            } else if (west) {
                up = Direction.EAST;
            } else if (east) {
                up = Direction.WEST;
            } else if (north) {
                up = Direction.SOUTH;
            } else {
                up = Direction.NORTH;
            }
            return new Slope(min, up);
        }

        int height(int x, int z) {
            int distance = this.slope(x, z).distance();
            return distance < 0 ? this.y - 1 : this.y + this.pitch * distance;
        }
    }

    record Slope(int distance, @Nullable Direction up) {}

    /**
     * Schmuck eines Dachs (seit 1.0 Beta 17): Ortgang und First aus einem anderen Stoff ({@code stairs}, {@code ridge}) mit einer zweiten
     * Lage darunter, an der Traufe eine flache Reihe Platten ({@code kick}; {@code null}: ohne), mit der das Dach sanft ausläuft, und wie
     * weit es an den Giebeln übersteht ({@code over}).
     */
    record Trim(Block stairs, BlockState ridge, @Nullable Block kick, int over) {}

    /** Ein Dachkörper (Material aus einem Dachziegel-Satz), noch nicht gesetzt – siehe {@link #roofs()}. */
    PlanBuilder roof(RoofShape shape, int x0, int z0, int x1, int z1, int y, BuildingSet set, @Nullable BlockState gable) {
        return this.roof(shape, x0, z0, x1, z1, y, 1, 2, set, gable);
    }

    PlanBuilder roof(RoofShape shape, int x0, int z0, int x1, int z1, int y, int pitch, int hipAt, BuildingSet set, @Nullable BlockState gable) {
        return this.roof(shape, x0, z0, x1, z1, y, pitch, hipAt, set, gable, null);
    }

    /** Ein Dachkörper mit Ortgang, sanft auslaufender Traufe und Überstand (siehe {@link Trim}). */
    PlanBuilder roof(RoofShape shape, int x0, int z0, int x1, int z1, int y, BuildingSet set, @Nullable BlockState gable, @Nullable Trim trim) {
        return this.roof(shape, x0, z0, x1, z1, y, 1, 2, set, gable, trim);
    }

    PlanBuilder roof(RoofShape shape, int x0, int z0, int x1, int z1, int y, int pitch, int hipAt, BuildingSet set, @Nullable BlockState gable,
            @Nullable Trim trim) {
        this.roofParts.add(new RoofPart(shape, Math.min(x0, x1), Math.min(z0, z1), Math.max(x0, x1), Math.max(z0, z1), y, pitch, hipAt,
                set.stairs().get(), set.base().get().defaultBlockState(), gable, trim, null));
        return this;
    }

    /**
     * Eine Gaube (seit 1.0 Beta 17): ein kleiner Giebel, der aus der Dachfläche steigt. Sie schaut nach {@code out}, ihre Vorderwand steht
     * bei {@code plane} (x oder z), ihre Mitte bei {@code center}, sie ist 2 · {@code half} + 1 breit und reicht {@code depth} Blöcke tief
     * in das Dach; ihre Traufe liegt auf Höhe {@code y}. Wände und Giebel sind aus {@code wall}, vorn sitzt unter dem Giebel ein Fenster.
     */
    PlanBuilder dormer(Direction out, int center, int half, int plane, int depth, int y, BuildingSet set, BlockState wall, BlockState glass,
            @Nullable Trim trim) {
        boolean alongZ = out.getAxis() == Direction.Axis.Z;
        int far = plane - (alongZ ? out.getStepZ() : out.getStepX()) * depth;
        int x0 = alongZ ? center - half : Math.min(plane, far);
        int x1 = alongZ ? center + half : Math.max(plane, far);
        int z0 = alongZ ? Math.min(plane, far) : center - half;
        int z1 = alongZ ? Math.max(plane, far) : center + half;
        this.roofParts.add(new RoofPart(alongZ ? RoofShape.GABLE_Z : RoofShape.GABLE_X, x0, z0, x1, z1, y, 1, 2, set.stairs().get(),
                set.base().get().defaultBlockState(), wall, trim, out));
        this.afterRoofs.add(() -> this.set(alongZ ? center : plane, y - 1, alongZ ? plane : center, glass));
        return this;
    }

    /**
     * Setzt alle angemeldeten Dachkörper zusammen: an jeder Stelle gilt das höchste Dach (so entstehen Kehlen, wo zwei
     * Dächer zusammenstoßen, und die Treppen bilden beim Bauen ihre Ecken). Unter dem Dach werden Giebel und der Kranz
     * über den Wänden gefüllt. Gibt die Höhe des höchsten Firsts zurück.
     */
    int roofs() {
        Map<Long, RoofPart> owner = new HashMap<>();
        Map<Long, Integer> top = new HashMap<>();
        Map<Long, RoofPart> dormers = new HashMap<>();
        for (RoofPart part : this.roofParts) {
            if (part.dormer == null) {
                this.claim(part, owner, top);
            }
        }
        Map<Long, Integer> dormerTop = new HashMap<>(top);
        for (RoofPart part : this.roofParts) {
            if (part.dormer != null) {
                this.claim(part, dormers, dormerTop);
            }
        }
        int max = Integer.MIN_VALUE;
        for (Map.Entry<Long, RoofPart> e : owner.entrySet()) {
            int x = BlockPos.getX(e.getKey());
            int z = BlockPos.getZ(e.getKey());
            RoofPart above = dormers.get(e.getKey());
            if (above != null && above.inside(x, z)) {
                // hier ist die Dachfläche für die Gaube offen; der Kranz über der Wand bleibt
                RoofPart below = e.getValue();
                if (below.gable != null && below.onWall(x, z)) {
                    for (int y = below.y; y < top.get(e.getKey()); y++) {
                        this.set(x, y, z, below.gable);
                    }
                }
                continue;
            }
            this.roofCell(e.getValue(), x, z);
            this.roofTops.put(e.getKey(), top.get(e.getKey()));
            max = Math.max(max, top.get(e.getKey()));
        }
        for (Map.Entry<Long, RoofPart> e : dormers.entrySet()) {
            int x = BlockPos.getX(e.getKey());
            int z = BlockPos.getZ(e.getKey());
            RoofPart part = e.getValue();
            this.roofCell(part, x, z);
            Integer base = top.get(e.getKey());
            if (base != null && part.onWall(x, z)) {
                for (int y = base; y < part.y; y++) {
                    this.set(x, y, z, part.gable);
                }
            }
            this.roofTops.put(e.getKey(), dormerTop.get(e.getKey()));
            max = Math.max(max, dormerTop.get(e.getKey()));
        }
        this.roofParts.clear();
        this.afterRoofs.forEach(Runnable::run);
        this.afterRoofs.clear();
        return max;
    }

    /** Beansprucht für einen Dachkörper alle Spalten, in denen er höher ist als die bisherigen. */
    private void claim(RoofPart part, Map<Long, RoofPart> owner, Map<Long, Integer> top) {
        for (int x = part.minX(); x <= part.maxX(); x++) {
            for (int z = part.minZ(); z <= part.maxZ(); z++) {
                long key = BlockPos.asLong(x, 0, z);
                int h = part.height(x, z);
                Integer old = top.get(key);
                if (old == null || h > old) {
                    top.put(key, h);
                    owner.put(key, part);
                }
            }
        }
    }

    /** Eine Spalte eines Dachkörpers: Dachstufe oder First, bei steilen Dächern die Füllung darunter, Giebel und Kranz über der Wand. */
    private void roofCell(RoofPart part, int x, int z) {
        int h = part.height(x, z);
        Slope slope = part.slope(x, z);
        if (slope.distance() < 0) {
            this.set(x, h, z, slab(part.trim.kick(), SlabType.TOP));
            return;
        }
        boolean edge = part.trim != null && part.edge(x, z);
        BlockState ridge = edge ? part.trim.ridge() : part.ridge;
        int fillTo = h - 1;
        if (slope.up() == null) {
            this.set(x, h, z, ridge);
        } else {
            this.set(x, h, z, stairs(edge ? part.trim.stairs() : part.stairs, slope.up(), Half.BOTTOM));
        }
        if (part.pitch > 1 && slope.distance() > 0) {
            for (int y = h - part.pitch + 1; y < h; y++) {
                this.set(x, y, z, ridge);
            }
            fillTo = h - part.pitch;
        } else if (edge && slope.distance() > 0 && this.get(x, h - 1, z) == null) {
            // die zweite Lage unter dem Ortgang: umgedrehte Stufen, die mit dem Dach ansteigen
            this.set(x, h - 1, z, slope.up() == null ? ridge : stairs(part.trim.stairs(), slope.up().getOpposite(), Half.TOP));
        }
        if (part.gable != null && part.onWall(x, z)) {
            for (int y = part.y; y <= fillTo; y++) {
                this.set(x, y, z, part.gable);
            }
        }
    }

    /** Füllt Spalten von y0 bis unter das Dach (nach {@link #roofs()}): Trennwände und die Wand hinter einer Laube. */
    PlanBuilder upToRoof(int x0, int z0, int x1, int z1, int y0, BlockState state) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                for (int y = y0; y < this.roofTop(x, z); y++) {
                    if (this.get(x, y, z) == null) {
                        this.set(x, y, z, state);
                    }
                }
            }
        }
        return this;
    }

    /** Eine Treppe aus {@code steps} Stufen ab (x, y, z) in Richtung {@code up}, darüber drei Blöcke Luft. */
    PlanBuilder flight(int x, int y, int z, Direction up, int steps, Block stairs) {
        for (int i = 0; i < steps; i++) {
            int px = x + up.getStepX() * i;
            int pz = z + up.getStepZ() * i;
            this.air(px, y + i + 1, pz, px, y + i + 3, pz);
            this.set(px, y + i, pz, stairs(stairs, up, Half.BOTTOM));
        }
        return this;
    }

    /** Höhe des Dachs über einer Spalte (nach {@link #roofs()}), sonst {@link Integer#MIN_VALUE}. */
    int roofTop(int x, int z) {
        return this.roofTops.getOrDefault(BlockPos.asLong(x, 0, z), Integer.MIN_VALUE);
    }

    private final List<Paint> paints = new ArrayList<>();
    private boolean mirrored;

    /** Ein anderer Anstrich für den fertigen Plan (siehe {@link Paint}); ein zweiter kommt über den ersten. */
    PlanBuilder paint(Paint paint) {
        this.paints.add(paint);
        return this;
    }

    /** Spiegelt den fertigen Plan: Was links war, liegt rechts – samt Betten, Truhe, Arbeitsplatz und Eingang. Zweimal hebt sich auf. */
    PlanBuilder mirrored() {
        this.mirrored = !this.mirrored;
        return this;
    }

    private static BlockPos flip(BlockPos p) {
        return new BlockPos(-p.getX(), p.getY(), p.getZ());
    }

    private static @Nullable BlockPos flipNullable(@Nullable BlockPos p) {
        return p == null ? null : flip(p);
    }

    /** Ein Block im Spiegel (x wird −x). Treppen und Doppeltruhen von Hand: Dort tauschen auch links und rechts. */
    private static BlockState flip(BlockState state) {
        net.minecraft.world.level.block.Mirror mirror = net.minecraft.world.level.block.Mirror.FRONT_BACK;
        if (state.getBlock() instanceof StairBlock) {
            StairsShape shape = switch (state.getValue(StairBlock.SHAPE)) {
                case INNER_LEFT -> StairsShape.INNER_RIGHT;
                case INNER_RIGHT -> StairsShape.INNER_LEFT;
                case OUTER_LEFT -> StairsShape.OUTER_RIGHT;
                case OUTER_RIGHT -> StairsShape.OUTER_LEFT;
                case STRAIGHT -> StairsShape.STRAIGHT;
            };
            return state.setValue(StairBlock.FACING, mirror.mirror(state.getValue(StairBlock.FACING))).setValue(StairBlock.SHAPE, shape);
        }
        if (state.getBlock() instanceof ChestBlock) {
            return state.setValue(ChestBlock.FACING, mirror.mirror(state.getValue(ChestBlock.FACING)))
                    .setValue(ChestBlock.TYPE, state.getValue(ChestBlock.TYPE).getOpposite());
        }
        return state.mirror(mirror);
    }

    private void applyMirror() {
        Map<BlockPos, BlockState> flipped = new LinkedHashMap<>();
        this.plan.forEach((pos, state) -> flipped.put(flip(pos), flip(state)));
        this.plan.clear();
        this.plan.putAll(flipped);
        for (List<BlockPos> list : List.of(this.footprint, this.yard, this.beds, this.marks)) {
            list.replaceAll(PlanBuilder::flip);
        }
        this.anchors.replaceAll((name, pos) -> flip(pos));
        this.chest = flipNullable(this.chest);
        this.work = flipNullable(this.work);
        this.entrance = flip(this.entrance);
    }

    Blueprint build() {
        if (!this.roofParts.isEmpty()) {
            this.roofs();
        }
        for (Paint paint : this.paints) {
            this.plan.replaceAll((pos, state) -> paint.apply(state));
            this.foundation = paint.apply(this.foundation);
        }
        if (this.mirrored) {
            this.applyMirror();
        }
        this.yard.removeAll(this.footprint);
        // ein festgetretener Weg hält nicht unter einem festen Block (er würde zu Erde): dort liegt grobe Erde
        for (Map.Entry<BlockPos, BlockState> e : this.plan.entrySet()) {
            BlockState above = e.getValue().is(Blocks.DIRT_PATH) ? this.plan.get(e.getKey().above()) : null;
            if (above != null && above.isSolid() && !(above.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock)) {
                e.setValue(Blocks.COARSE_DIRT.defaultBlockState());
            }
        }
        return new Blueprint(this.plan, this.footprint, this.yard, this.foundation, this.beds, this.chest, this.work, this.entrance, this.marks,
                this.anchors);
    }
}
