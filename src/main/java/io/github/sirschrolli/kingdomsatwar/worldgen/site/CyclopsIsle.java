package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.entity.miniboss.CyclopsEntity;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Foes;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Zyklopeninsel (seit 3.5.1): eine einsame Insel im offenen Meer. Ein Saum aus Sand und Kies, dahinter eine Wiese mit zwei
 * knorrigen Olivenbäumen, Felsbrocken überall (auch draußen im Wasser – er hat sie nach Schiffen geworfen), im Norden ein hoher
 * Felshügel. Im Hügel öffnet sich nach Süden die Höhle des Zyklopen: ein weiter, gewölbter Raum mit einem Rauchloch in der Decke, unter
 * dem das Feuer brennt (mit einem Bratspieß darüber); rechts der Pferch mit seinen Schafen, links sein Strohlager, Fässer und ein Kessel
 * voll Milch, hinten die Truhe mit dem, was von den Seefahrern übrig blieb, und ihre Gebeine. Hinter dem Feuer, an einen Berg aus
 * Schaffellen gelehnt, sitzt Polyphem ({@link CyclopsEntity}) und schläft. Neben dem Eingang liegt der große Stein, mit dem er seine
 * Höhle verschließt; am Strand ein gekentertes Boot und ein Schild, das Fremde warnt.
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste Block über dem Wasser (der Wasserspiegel liegt bei y = −1); die Insel liegt um (0, 0),
 * der Hügel im Norden (−z), die Höhle öffnet sich nach Süden (+z), der Strand mit dem Boot liegt im Süden. Der Höhlenboden ist der
 * erste freie Block bei y = 2.
 */
public final class CyclopsIsle {
    /** Halbachsen der Insel (bis zum Strand), dahinter ein Saum aus seichtem Wasser. */
    static final double RX = 17.0;
    static final double RZ = 15.0;
    static final double SHALLOWS = 1.5;
    /** Der Felshügel: Mitte, Halbachsen und Höhe der Kuppe. */
    static final int HILL_X = 0;
    static final int HILL_Z = -5;
    static final double HRX = 11.0;
    static final double HRZ = 9.5;
    static final int HILL_TOP = 15;
    /** Die zweite, kleinere Felskuppe im Nordosten. */
    static final int KNOB_X = 9;
    static final int KNOB_Z = -9;
    /** Die Höhle: ein halbes Ellipsoid über dem Boden (y = 2), der Eingang ein Bogen nach Süden. */
    static final int FLOOR = 2;
    static final double CAVE_Z = -5.5;
    static final double CAVE_RX = 7.5;
    static final double CAVE_RY = 7.5;
    static final double CAVE_RZ = 6.5;
    static final double MOUTH_HALF = 3.8;
    static final double MOUTH_HIGH = 5.5;
    /** Wo Polyphem sitzt (seine Füße), die Feuerstelle und die Truhe. */
    public static final BlockPos SEAT = new BlockPos(0, FLOOR, -9);
    public static final BlockPos FIRE = new BlockPos(0, FLOOR, -4);
    public static final BlockPos CHEST = new BlockPos(-4, FLOOR, -10);
    /** Der Pferch (innen): von – bis. */
    static final int PEN_X0 = 3;
    static final int PEN_X1 = 6;
    static final int PEN_Z0 = -8;
    static final int PEN_Z1 = -3;

    private CyclopsIsle() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos water = Kit.openWater(context, terrain, 24, 5);
        return water == null ? Optional.empty() : Kit.stub(piece(water, seed));
    }

    public static SitePiece piece(BlockPos origin, long seed) {
        Rotation rotation = Kit.rotation(seed);
        return new SitePiece(SiteKind.CYCLOPS_ISLE, 0, origin, rotation, seed, new int[0],
                SitePiece.box(origin, rotation, -30, -50, -28, 30, HILL_TOP + 8, 28));
    }

    /** Ein Punkt in eigenen Koordinaten, in der Welt (gedreht wie beim Bauen). */
    public static BlockPos local(SitePiece piece, int x, int y, int z) {
        return piece.origin().offset(new BlockPos(x, y, z).rotate(piece.rotation()));
    }

    /** Was die Insel einnimmt (Weltkoordinaten). */
    public static BoundingBox area(SitePiece piece) {
        return SitePiece.box(piece.origin(), piece.rotation(), -27, -6, -24, 27, HILL_TOP + 4, 24);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Builder(b).build();
    }

    // =====================================================================================
    // Gelände
    // =====================================================================================

    /** Wie weit (0 Mitte, 1 Strand) eine Stelle von der Mitte der Insel entfernt ist – der Rand unregelmäßig. */
    static double reach(VillageBuilder b, int x, int z) {
        double d = Math.sqrt((x / RX) * (x / RX) + (z / RZ) * (z / RZ));
        return d * (0.9 + 0.2 * Kit.smooth(b, x, z, 5.0, 931));
    }

    /** Wie weit (0 Kuppe, 1 Fuß) eine Stelle von der Mitte des Felshügels entfernt ist. */
    static double hill(VillageBuilder b, int x, int z) {
        double dx = (x - HILL_X) / HRX;
        double dz = (z - HILL_Z) / HRZ;
        return Math.sqrt(dx * dx + dz * dz) * (0.92 + 0.16 * Kit.smooth(b, x, z, 4.0, 933));
    }

    /** Der flache Hof vor der Höhle (bis zum Weg zum Strand). */
    static boolean yard(int x, int z) {
        return Math.abs(x) <= 7 && z >= 3 && z <= 9;
    }

    /** Wie weit (0 Kuppe, 1 Fuß) eine Stelle von der Mitte der zweiten, kleineren Felskuppe im Nordosten entfernt ist. */
    static double knob(VillageBuilder b, int x, int z) {
        double dx = (x - KNOB_X) / 5.5;
        double dz = (z - KNOB_Z) / 5.0;
        return Math.sqrt(dx * dx + dz * dz) * (0.9 + 0.2 * Kit.smooth(b, x, z, 3.0, 939));
    }

    /** Der oberste feste Block bei (x, z): Meeresgrund, Strand, Wiese, Hof oder Felshügel (zerklüftet, mit einer zweiten Kuppe). */
    static int surface(VillageBuilder b, int x, int z) {
        double d = reach(b, x, z);
        int top;
        if (d >= 1.0) {
            top = -2 - (int) Math.round((d - 1.0) * 22.0);
        } else {
            top = -1 + (int) Math.round(2.7 * (1.0 - d * d) + (Kit.smooth(b, x, z, 6.0, 935) - 0.5) * 0.9);
        }
        double h = hill(b, x, z);
        double k = knob(b, x, z);
        if (yard(x, z) && h >= 1.0 && k >= 1.0) {
            return 1;
        }
        double crag = Kit.smooth(b, x, z, 3.5, 937) - 0.5;
        if (h < 1.0) {
            top = Math.max(top, 1 + (int) Math.round((HILL_TOP - 1) * Math.pow(1.0 - h * h, 0.6) + crag * 4.2 * (1.0 - h)));
        }
        if (k < 1.0) {
            top = Math.max(top, 1 + (int) Math.round(8.0 * Math.pow(1.0 - k * k, 0.6) + crag * 2.0 * (1.0 - k)));
        }
        return top;
    }

    /** Liegt (x, y, z) in der Höhle (das Gewölbe; die Wand ein wenig unregelmäßig)? */
    static boolean inCave(VillageBuilder b, int x, int y, int z) {
        if (y < FLOOR) {
            return false;
        }
        double ex = x / CAVE_RX;
        double ey = (y - FLOOR) / CAVE_RY;
        double ez = (z - CAVE_Z) / CAVE_RZ;
        double wob = 0.95 + 0.15 * Kit.smooth(b, x + y * 13, z - y * 7, 3.0, 941);
        return ex * ex + ey * ey + ez * ez < wob * wob;
    }

    /** Liegt (x, y, z) im Eingang (ein Bogen, der nach Süden aus dem Hügel führt)? */
    static boolean inMouth(int x, int y, int z) {
        if (y < FLOOR || z < -2 || Math.abs(x) > MOUTH_HALF) {
            return false;
        }
        double k = x / MOUTH_HALF;
        return y <= FLOOR + MOUTH_HIGH * Math.sqrt(1.0 - k * k);
    }

    /** Das Rauchloch über dem Feuer. */
    static boolean inShaft(int x, int y, int z) {
        return y >= FLOOR + 5 && (x == FIRE.getX() || x == FIRE.getX() + 1) && (z == FIRE.getZ() || z == FIRE.getZ() - 1);
    }

    private static final class Builder {
        private final VillageBuilder b;

        Builder(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.land();
            this.cave();
            this.yardAndPath();
            this.doorStone();
            this.rocks();
            this.olive(-10, 5, Direction.WEST);
            this.olive(11, 6, Direction.EAST);
            this.wreck();
            this.signpost();
            this.plants();
            this.bushes();
            this.fire();
            this.pen();
            this.bed();
            this.stores();
            this.bones();
            this.flock();
            this.boss();
        }

        private static BlockState s(net.minecraft.world.level.block.Block block) {
            return block.defaultBlockState();
        }

        /** Fels: meist Stein, Flecken aus Andesit, hier und da Bruchstein und Moos. */
        private BlockState rock(int x, int y, int z) {
            double n = Kit.smooth(this.b, x + y * 5, z - y * 3, 4.0, 951);
            float r = this.b.noise(x, y, z);
            if (n < 0.3) {
                return s(Blocks.ANDESITE);
            }
            if (r < 0.1) {
                return s(Blocks.COBBLESTONE);
            }
            if (r < 0.16) {
                return s(Blocks.MOSSY_COBBLESTONE);
            }
            return n > 0.78 ? s(Blocks.TUFF) : s(Blocks.STONE);
        }

        /** Der natürliche Meeresgrund bei (x, z): der oberste feste Block unter dem Wasser (oder ganz tief unten). */
        private int seabed(int x, int z) {
            for (int y = -1; y > -60; y--) {
                BlockState s = this.b.get(x, y, z);
                if (!s.is(Blocks.WATER) && VillageBuilder.isSolidGround(s)) {
                    return y;
                }
            }
            return -60;
        }

        /** Wie steil es bei (x, z) ist: der größte Höhenunterschied zu den vier Nachbarn. */
        private int slope(int x, int z, int top) {
            int m = 0;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                m = Math.max(m, Math.abs(surface(this.b, x + d.getStepX(), z + d.getStepZ()) - top));
            }
            return m;
        }

        /** Die Insel: Fels, Erde und Sand vom Meeresgrund bis zur Oberfläche; darüber Wasser bis zum Spiegel, dann Luft. */
        private void land() {
            int rx = (int) Math.ceil(RX * SHALLOWS) + 1;
            int rz = (int) Math.ceil(RZ * SHALLOWS) + 1;
            for (int x = -rx; x <= rx; x++) {
                for (int z = -rz; z <= rz; z++) {
                    if (!this.b.here(x, 0, z)) {
                        continue;
                    }
                    double d = reach(this.b, x, z);
                    if (d > SHALLOWS) {
                        continue;
                    }
                    int top = surface(this.b, x, z);
                    if (top < -1 && this.seabed(x, z) >= top) {
                        continue;                       // der Meeresgrund liegt hier schon so hoch: er bleibt, wie er ist
                    }
                    boolean rocky = (hill(this.b, x, z) < 1.0 || knob(this.b, x, z) < 1.0) && top > 1;
                    int slope = this.slope(x, z, top);
                    for (int y = top; y > top - 48; y--) {
                        BlockState old = this.b.get(x, y, z);
                        if (y < top - 1 && y < -2 && VillageBuilder.isSolidGround(old) && !old.is(Blocks.WATER)) {
                            break;
                        }
                        this.b.set(x, y, z, this.ground(x, y, z, top, d, rocky, slope));
                    }
                    int clear = top < -1 ? -1 : HILL_TOP + 6;
                    for (int y = top + 1; y <= clear; y++) {
                        this.b.set(x, y, z, y <= -1 ? s(Blocks.WATER) : Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }

        private BlockState ground(int x, int y, int z, int top, double d, boolean rocky, int slope) {
            int depth = top - y;
            if (top < -1) {
                // der Grund im seichten Wasser: Sand mit Kies- und Tonflecken
                if (depth == 0) {
                    double n = Kit.smooth(this.b, x, z, 4.0, 953);
                    return n < 0.25 ? s(Blocks.GRAVEL) : n > 0.85 ? s(Blocks.CLAY) : s(Blocks.SAND);
                }
                return depth < 3 ? s(Blocks.SAND) : depth < 6 ? s(Blocks.SANDSTONE) : this.rock(x, y, z);
            }
            if (rocky) {
                if (depth == 0) {
                    if (slope <= 1 && top > 3) {
                        return s(Blocks.GRASS_BLOCK);
                    }
                    double n = Kit.smooth(this.b, x + y, z - y, 3.0, 961);
                    if (slope <= 2 && top > 5 && n > 0.55) {
                        return s(Blocks.GRASS_BLOCK);                  // Grasflecken auch am Hang
                    }
                    if (slope <= 2 && n < 0.25) {
                        return s(Blocks.MOSS_BLOCK);                   // Moos in den flacheren Mulden
                    }
                    return this.rock(x, y, z);
                }
                if (depth == 1 && slope <= 1 && top > 3) {
                    return s(Blocks.DIRT);
                }
                return this.rock(x, y, z);
            }
            if (d > 0.84 || top <= -1) {
                // der Strand: Sand, im Westen und Osten mehr Kies
                if (depth < 3) {
                    double n = Kit.smooth(this.b, x, z, 5.0, 955);
                    return depth == 0 && n < 0.33 ? s(Blocks.GRAVEL) : s(Blocks.SAND);
                }
                return depth < 5 ? s(Blocks.SANDSTONE) : this.rock(x, y, z);
            }
            if (depth == 0) {
                return s(Blocks.GRASS_BLOCK);
            }
            return depth < 3 ? s(Blocks.DIRT) : this.rock(x, y, z);
        }

        /** Die Höhle: das Gewölbe, der Bogen nach Süden und das Rauchloch; der Boden aus festgetretener Erde, Kies und Stein. */
        private void cave() {
            for (int x = -10; x <= 10; x++) {
                for (int z = -14; z <= 8; z++) {
                    if (!this.b.here(x, 0, z)) {
                        continue;
                    }
                    int top = surface(this.b, x, z);
                    boolean floor = false;
                    for (int y = FLOOR; y <= HILL_TOP + 1; y++) {
                        boolean open = inCave(this.b, x, y, z) || inMouth(x, y, z) || inShaft(x, y, z);
                        if (!open || y > top) {
                            continue;
                        }
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        floor |= y == FLOOR;
                    }
                    if (floor) {
                        double n = Kit.smooth(this.b, x, z, 3.0, 957);
                        float r = this.b.noise(x, 959, z);
                        this.b.set(x, FLOOR - 1, z, n < 0.3 ? s(Blocks.GRAVEL) : r < 0.15 ? this.rock(x, FLOOR - 1, z)
                                : n > 0.75 ? s(Blocks.DIRT) : s(Blocks.COARSE_DIRT));
                        this.b.set(x, FLOOR - 2, z, this.rock(x, FLOOR - 2, z));
                    }
                }
            }
        }

        /** Der Hof vor der Höhle (zertretenes Gras, Erde) und der Pfad hinab zum Strand. */
        private void yardAndPath() {
            for (int x = -7; x <= 7; x++) {
                for (int z = 3; z <= 9; z++) {
                    if (!this.b.here(x, 0, z) || surface(this.b, x, z) != 1 || !this.b.get(x, 2, z).isAir()) {
                        continue;
                    }
                    double n = Kit.smooth(this.b, x, z, 2.5, 961);
                    if (n < 0.45) {
                        this.b.set(x, 1, z, s(Blocks.COARSE_DIRT));
                    }
                }
            }
            for (int z = 4; z <= 14; z++) {
                int cx = z > 9 ? (z - 9) / 3 : 0;
                for (int x = cx - 1; x <= cx + 1; x++) {
                    int top = surface(this.b, x, z);
                    if (top < 0 || !this.b.get(x, top + 1, z).isAir()) {
                        continue;
                    }
                    BlockState here = this.b.get(x, top, z);
                    if (here.is(Blocks.GRASS_BLOCK) || here.is(Blocks.COARSE_DIRT) || here.is(Blocks.DIRT)) {
                        this.b.set(x, top, z, this.b.chance(x, 963, z, 0.75f) ? s(Blocks.DIRT_PATH) : s(Blocks.COARSE_DIRT));
                    }
                }
            }
        }

        /** Der große Stein neben dem Eingang, mit dem er die Höhle verschließt: eine runde, bemooste Felskugel. */
        private void doorStone() {
            double cx = 6.4;
            double cy = 3.4;
            double cz = 5.0;
            double r = 2.3;
            for (int x = 3; x <= 10; x++) {
                for (int z = 2; z <= 8; z++) {
                    for (int y = 1; y <= 6; y++) {
                        double dx = x - cx;
                        double dy = (y - cy) * 1.1;
                        double dz = z - cz;
                        if (dx * dx + dy * dy + dz * dz > r * r) {
                            continue;
                        }
                        boolean top = (x - cx) * (x - cx) + (y + 1 - cy) * (y + 1 - cy) * 1.21 + dz * dz > r * r;
                        this.b.set(x, y, z, top && this.b.chance(x, y, z, 0.6f) ? s(Blocks.MOSSY_COBBLESTONE) : this.rock(x, y, z));
                    }
                }
            }
        }

        /** Felsbrocken auf der Wiese und draußen im Wasser (er hat sie nach Schiffen geworfen). */
        private void rocks() {
            for (int[] r : new int[][] {{-12, 1, 2}, {10, 2, 1}, {-8, 10, 1}, {12, -6, 2}, {-14, -4, 1}, {6, 12, 1}}) {
                this.boulder(r[0], r[1], r[2], false);
            }
            for (int[] r : new int[][] {{-20, 6, 2}, {18, 9, 2}, {-6, 20, 1}, {9, 19, 2}, {21, -6, 1}}) {
                this.boulder(r[0], r[1], r[2], true);
            }
        }

        /** Ein Brocken: auf dem Boden ein Klumpen aus ein paar Blöcken; im Wasser vom Grund bis über den Spiegel. */
        private void boulder(int cx, int cz, int size, boolean sea) {
            for (int x = cx - size; x <= cx + size; x++) {
                for (int z = cz - size; z <= cz + size; z++) {
                    int dx = x - cx;
                    int dz = z - cz;
                    if (dx * dx + dz * dz > size * size + (this.b.chance(x, 965, z, 0.5f) ? 1 : 0)) {
                        continue;
                    }
                    int top = surface(this.b, x, z);
                    int height = sea ? Math.max(0, -top) + (size > 1 && dx * dx + dz * dz <= 1 ? 2 : 1) : (dx == 0 && dz == 0 ? size + 1 : 1);
                    for (int y = top + 1; y <= top + height; y++) {
                        boolean last = y == top + height;
                        this.b.set(x, y, z, last && y >= 0 && this.b.chance(x, y, z, 0.5f) ? s(Blocks.MOSSY_COBBLESTONE) : this.rock(x, y, z));
                    }
                }
            }
        }

        /** Ein Olivenbaum: ein kurzer, knorriger Stamm, der sich zur Seite {@code lean} windet, darüber eine flache, silbrige Krone. */
        private void olive(int cx, int cz, Direction lean) {
            int y0 = surface(this.b, cx, cz) + 1;
            BlockState log = s(Blocks.OAK_LOG);
            BlockState side = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, lean.getAxis());
            this.b.set(cx, y0, cz, log);
            this.b.set(cx, y0 + 1, cz, log);
            int tx = cx + lean.getStepX();
            int tz = cz + lean.getStepZ();
            this.b.set(tx, y0 + 1, tz, side);
            this.b.set(tx, y0 + 2, tz, log);
            this.b.set(tx, y0 + 3, tz, log);
            Direction back = lean.getOpposite();
            this.b.set(cx, y0 + 2, cz, log);
            this.b.set(cx + back.getStepX(), y0 + 3, cz + back.getStepZ(), Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,
                    back.getAxis()));
            BlockState leaves = Blocks.PALE_OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            double mx = (tx + cx) / 2.0;
            double mz = (tz + cz) / 2.0;
            for (int x = (int) mx - 4; x <= (int) mx + 4; x++) {
                for (int z = (int) mz - 4; z <= (int) mz + 4; z++) {
                    for (int y = y0 + 3; y <= y0 + 5; y++) {
                        double dx = x - mx;
                        double dz = z - mz;
                        double dy = (y - (y0 + 4)) * 1.6;
                        double rr = 3.2 - (y == y0 + 5 ? 1.0 : 0.0);
                        if (dx * dx + dz * dz + dy * dy > rr * rr || this.b.chance(x, y, z, 0.12f) || !this.b.get(x, y, z).isAir()) {
                            continue;
                        }
                        this.b.set(x, y, z, leaves);
                    }
                }
            }
        }

        /** Am Strand das gekenterte Boot der Seefahrer (kieloben), ein Ruder im Sand und ihre Gebeine. */
        private void wreck() {
            int bx = -9;
            int bz = 11;
            int y = Math.max(Math.max(surface(this.b, bx, bz), surface(this.b, bx + 1, bz)), Math.max(surface(this.b, bx, bz + 3),
                    surface(this.b, bx + 1, bz + 3))) + 1;
            for (int dz = 0; dz <= 3; dz++) {
                Direction away = dz < 2 ? Direction.SOUTH : Direction.NORTH;
                this.b.set(bx, y, bz + dz, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.EAST, Half.TOP));
                this.b.set(bx + 1, y, bz + dz, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.WEST, Half.TOP));
                if (dz == 0 || dz == 3) {
                    this.b.set(bx, y, bz + dz, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, away.getOpposite(), Half.TOP));
                    this.b.set(bx + 1, y, bz + dz, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, away.getOpposite(), Half.TOP));
                }
            }
            this.b.set(bx + 3, surface(this.b, bx + 3, bz + 2) + 1, bz + 2, s(Blocks.SPRUCE_FENCE));
            int gx = bx + 3;
            int gz = bz - 1;
            int gy = surface(this.b, gx, gz) + 1;
            this.b.set(gx, gy, gz, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 5));
            this.b.set(gx + 1, gy - 1, gz, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        }

        /** Ein Schild am Strand, das frühere Seefahrer aufgestellt haben: Kehr um! */
        private void signpost() {
            int x = 3;
            int z = 12;
            int y = surface(this.b, x, z) + 1;
            this.b.set(x, y, z, s(Blocks.SPRUCE_FENCE));
            BlockPos pos = this.b.world(x, y + 1, z);
            if (!this.b.inside(pos)) {
                return;
            }
            this.b.set(x, y + 1, z, Blocks.SPRUCE_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0));
            if (this.b.level.getBlockEntity(pos) instanceof SignBlockEntity sign && sign.getLevel() != null) {
                var front = net.minecraft.world.level.block.entity.SignTextSlot.FRONT;
                sign.setText(sign.getText(front).asMutable().setLine(0, Component.translatable("sign.kingdomsatwar.cyclops_isle.1"))
                        .setLine(1, Component.translatable("sign.kingdomsatwar.cyclops_isle.2"))
                        .setLine(2, Component.translatable("sign.kingdomsatwar.cyclops_isle.3")).asImmutable(), front);
            }
        }

        /** Gras und Farn auf der Wiese, hier und da Mohn; auf dem Hügel ein wenig Gras zwischen den Felsen. */
        private void plants() {
            for (int x = -18; x <= 18; x++) {
                for (int z = -16; z <= 16; z++) {
                    if (!this.b.here(x, 0, z) || yard(x, z)) {
                        continue;
                    }
                    int y = surface(this.b, x, z);
                    if (y < 0 || !this.b.get(x, y, z).is(Blocks.GRASS_BLOCK) || !this.b.get(x, y + 1, z).isAir()) {
                        continue;
                    }
                    float n = this.b.noise(x * 3, 967, z * 5);
                    if (n < 0.3f) {
                        this.b.set(x, y + 1, z, s(Blocks.SHORT_GRASS));
                    } else if (n < 0.34f) {
                        this.b.set(x, y + 1, z, s(Blocks.FERN));
                    } else if (n < 0.355f) {
                        this.b.set(x, y + 1, z, s(Blocks.POPPY));
                    }
                }
            }
        }

        /** Ein paar Büsche oben auf dem Hügel, wo Gras wächst (ein, zwei Blöcke Laub). */
        private void bushes() {
            BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            BlockState azalea = Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            for (int[] p : new int[][] {{-5, -9}, {3, -12}, {-8, -4}, {-2, -13}, {10, -10}, {6, -4}}) {
                int y = surface(this.b, p[0], p[1]);
                if (y < 4 || !this.b.get(p[0], y, p[1]).is(Blocks.GRASS_BLOCK) || !this.b.get(p[0], y + 1, p[1]).isAir()) {
                    continue;
                }
                BlockState kind = this.b.chance(p[0], 975, p[1], 0.5f) ? leaves : azalea;
                this.b.set(p[0], y + 1, p[1], kind);
                if (this.b.chance(p[0], 977, p[1], 0.6f)) {
                    Direction d = Direction.from2DDataValue((int) (this.b.noise(p[0], 979, p[1]) * 4.0f) & 3);
                    if (surface(this.b, p[0] + d.getStepX(), p[1] + d.getStepZ()) == y) {
                        this.b.set(p[0] + d.getStepX(), y + 1, p[1] + d.getStepZ(), kind);
                    }
                }
            }
        }

        /** Die Feuerstelle unter dem Rauchloch: ein Lagerfeuer im Steinring, darüber auf zwei Pfosten der Bratspieß. */
        private void fire() {
            int fx = FIRE.getX();
            int fz = FIRE.getZ();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx != 0 || dz != 0) {
                        this.b.set(fx + dx, FLOOR, fz + dz, VillageBuilder.slab(Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM));
                    }
                }
            }
            this.b.set(fx, FLOOR - 1, fz, s(Blocks.STONE));
            this.b.set(fx, FLOOR, fz, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
            // die Pfosten zu beiden Seiten, dazwischen der Spieß (eine eiserne Stange, die den Blick nicht verstellt)
            for (int x : new int[] {fx - 2, fx + 2}) {
                this.b.set(x, FLOOR, fz, s(Blocks.SPRUCE_FENCE));
                this.b.set(x, FLOOR + 1, fz, s(Blocks.SPRUCE_FENCE));
            }
            for (int x = fx - 1; x <= fx + 1; x++) {
                this.b.set(x, FLOOR + 1, fz, Blocks.IRON_CHAIN.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            }
        }

        /** Der Pferch für seine Schafe (rechts, wenn man hereinkommt), mit Tor und Heu. */
        private void pen() {
            for (int x = PEN_X0; x <= PEN_X1; x++) {
                for (int z = PEN_Z0; z <= PEN_Z1; z++) {
                    boolean edge = x == PEN_X0 || x == PEN_X1 || z == PEN_Z0 || z == PEN_Z1;
                    if (!edge) {
                        this.b.set(x, FLOOR - 1, z, this.b.chance(x, 969, z, 0.5f) ? s(Blocks.COARSE_DIRT) : s(Blocks.DIRT));
                        continue;
                    }
                    if (x == PEN_X0 && z == -5) {
                        this.b.set(x, FLOOR, z, Blocks.SPRUCE_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.EAST));
                    } else {
                        this.b.set(x, FLOOR, z, s(Blocks.SPRUCE_FENCE));
                    }
                }
            }
            this.b.set(PEN_X1 - 1, FLOOR, PEN_Z0 + 1, s(Blocks.HAY_BLOCK));
            this.b.set(PEN_X1 - 1, FLOOR, PEN_Z0 + 2, Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        }

        /** Sein Strohlager (links): Heuballen, darauf Schaffelle; hinter seinem Sitz ein Berg aus Fellen, an den er sich lehnt. */
        private void bed() {
            for (int x = -6; x <= -4; x++) {
                for (int z = -8; z <= -5; z++) {
                    this.b.set(x, FLOOR, z, Blocks.HAY_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                    if (this.b.chance(x, 971, z, 0.45f)) {
                        this.b.set(x, FLOOR + 1, z, s(Blocks.CARPET.pick(this.b.chance(x, 973, z, 0.3f) ? DyeColor.BROWN : DyeColor.WHITE)));
                    }
                }
            }
            for (int x = SEAT.getX() - 1; x <= SEAT.getX() + 1; x++) {
                this.b.set(x, FLOOR, SEAT.getZ() - 2, s(Blocks.WOOL.pick(DyeColor.WHITE)));
            }
            this.b.set(SEAT.getX(), FLOOR + 1, SEAT.getZ() - 2, s(Blocks.WOOL.pick(DyeColor.WHITE)));
            this.b.set(SEAT.getX() - 1, FLOOR + 1, SEAT.getZ() - 2, s(Blocks.CARPET.pick(DyeColor.WHITE)));
            this.b.set(SEAT.getX() + 1, FLOOR + 1, SEAT.getZ() - 2, s(Blocks.CARPET.pick(DyeColor.BROWN)));
        }

        /** Fässer, ein Kessel voll Milch und hinten die Truhe mit dem, was von den Seefahrern blieb. */
        private void stores() {
            Kit.barrel(this.b, -6, FLOOR, -3, Direction.UP);
            Kit.barrel(this.b, -6, FLOOR + 1, -3, Direction.UP);
            Kit.barrel(this.b, -5, FLOOR, -2, Direction.UP);
            this.b.set(-3, FLOOR, -2, Blocks.POWDER_SNOW_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.EAST, ModLootTables.SITE_CYCLOPS_CAVE);
        }

        /** Die Gebeine früherer Gäste, hinten in der Höhle, und ein zerbrochenes Ruder. */
        private void bones() {
            this.b.set(-2, FLOOR, -11, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 7));
            this.b.set(3, FLOOR, -10, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 10));
            this.b.set(2, FLOOR, -11, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            this.b.set(-3, FLOOR, -9, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            this.b.set(-2, FLOOR, -10, s(Blocks.SPRUCE_FENCE));
        }

        /** Seine Schafe: drei im Pferch (eines schwarz), zwei grasen auf der Wiese. */
        private void flock() {
            this.sheep(4, -6, DyeColor.WHITE);
            this.sheep(5, -4, DyeColor.WHITE);
            this.sheep(4, -4, DyeColor.BLACK);
            this.sheep(-5, 7, DyeColor.WHITE);
            this.sheep(4, 10, DyeColor.WHITE);
        }

        private void sheep(int x, int z, DyeColor color) {
            int y = z < 0 ? FLOOR : surface(this.b, x, z) + 1;
            if (Kit.mob(this.b, EntityTypes.SHEEP, x, y, z, Direction.SOUTH) instanceof Sheep sheep) {
                sheep.setColor(color);
            }
        }

        /** Polyphem, hinter dem Feuer an die Felle gelehnt, den Blick zum Eingang. */
        private void boss() {
            BlockPos pos = this.b.world(SEAT.getX(), SEAT.getY(), SEAT.getZ());
            if (!this.b.inside(pos)) {
                return;
            }
            CyclopsEntity cyclops = Foes.CYCLOPS.get().create(this.b.level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (cyclops == null) {
                return;
            }
            float yaw = this.b.worldDirection(Direction.SOUTH).toYRot();
            cyclops.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0f);
            cyclops.setYHeadRot(yaw);
            cyclops.setYBodyRot(yaw);
            cyclops.finalizeSpawn(this.b.level, this.b.level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
            cyclops.setPersistenceRequired();
            cyclops.miniBoss().setHome(pos);
            this.b.spawn(cyclops);
        }
    }
}
