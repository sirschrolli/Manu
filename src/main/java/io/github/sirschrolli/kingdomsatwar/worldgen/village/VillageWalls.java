package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import io.github.sirschrolli.kingdomsatwar.block.BattlementBlock;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Die Mauer eines Marktfleckens (seit 1.0 Beta 17): vier Seiten, an den Ecken Türme, wo eine Straße hinausführt ein Torhaus. Sie steigt und
 * fällt mit dem Gelände, innen läuft ein Wehrgang, zu dem Leitern hinaufführen. Im Fachwerkland ist sie aus Stein mit Zinnen und Türmen unter
 * Ziegeln, im Norden eine Palisade aus angespitzten Stämmen, im Süden dick verputzter Lehm, im Vampirdorf dunkler Stein mit spitzen Helmen.
 */
final class VillageWalls {
    private VillageWalls() {}

    /** Wie die Mauer gebaut ist. */
    private enum Make { STONE, PALISADE, CLAY }

    /** Bauhelfer entlang der Mauer: {@code t} Schritte vom Anfang, {@code o} Blöcke nach außen (negativ: ins Städtchen), Höhe in der Welt. */
    private record Line(VillageBuilder b, VillagePalette p, KingdomVillagePiece piece, Direction dir, Direction out, Make make) {
        BlockPos at(int t, int o, int y) {
            BlockPos start = this.piece.origin();
            return new BlockPos(start.getX() + this.dir.getStepX() * t + this.out.getStepX() * o, y,
                    start.getZ() + this.dir.getStepZ() * t + this.out.getStepZ() * o);
        }

        void set(int t, int o, int y, BlockState state) {
            this.b.setWorld(this.at(t, o, y), state);
        }

        boolean here(int t, int o) {
            BlockPos p = this.at(t, o, this.b.chunkBox.minY());
            return this.b.chunkBox.isInside(p);
        }

        /** Der Baustoff der Mauer an einer Stelle; {@code corner}: Kanten, Sockel und Stürze. */
        BlockState wall(int t, int o, int y, boolean corner) {
            BlockPos at = this.at(t, o, y);
            float n = VillageRoads.noise(this.b, at.getX() * 13 + y * 7, at.getZ() * 11 - y * 5);
            return switch (this.make) {
                case STONE -> corner ? this.p.stone() : n < 0.22f ? this.p.stoneAlt() : n < 0.32f && !this.p.night ? Blocks.COBBLESTONE.defaultBlockState()
                        : n < 0.38f && !this.p.night ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : this.p.stone();
                case PALISADE -> corner ? this.p.stone() : this.p.post(Direction.Axis.Y);
                case CLAY -> corner || y <= this.piece.heights()[Math.clamp(t, 0, this.piece.heights().length - 1)] + 1 ? this.p.stone()
                        : (this.piece.variant() == 1 ? ModBlocks.WHITE_PLASTER : ModBlocks.CLAY_PLASTER).base().get().defaultBlockState();
            };
        }

        /** Von {@code y} abwärts bis auf den Fels. */
        void down(int t, int o, int y, boolean corner) {
            int ground = this.piece.heights()[Math.clamp(t, 0, this.piece.heights().length - 1)];
            for (int k = y; k > ground - 12; k--) {
                BlockPos at = this.at(t, o, k);
                if (!this.b.inside(at)) {
                    return;
                }
                if (k < ground - 1 && VillageBuilder.isSolidGround(this.b.level.getBlockState(at))) {
                    return;
                }
                this.b.setWorld(at, k < ground && this.make == Make.PALISADE ? this.p.stoneAlt() : this.wall(t, o, k, corner));
            }
        }

        BlockState battlement(Direction facing) {
            Block block = this.p.night ? ModBlocks.DARK_STONE_BRICK_BATTLEMENT.get() : ModBlocks.MEDIEVAL_STONE_BATTLEMENT.get();
            return block.defaultBlockState().setValue(BattlementBlock.FACING, facing);
        }

        BlockState deck() {
            return this.make == Make.CLAY ? this.p.stone() : this.p.planks();
        }
    }

    static void build(VillageBuilder b, VillagePalette p, KingdomVillagePiece piece) {
        Make make = p.night || p.style == VillageStyle.TIMBER ? Make.STONE : p.style == VillageStyle.NORDIC ? Make.PALISADE : Make.CLAY;
        Line l = new Line(b, p, piece, piece.direction(), piece.direction().getCounterClockWise(), make);
        int length = piece.heights().length - 1;
        int half = length / 2;
        boolean gate = (piece.flags()[half] & KingdomVillagePiece.GATE) != 0;
        int[] walk = walk(piece.heights(), gate, half);
        for (int t = 2; t <= length - 2; t++) {
            if (gate && Math.abs(t - half) <= 3) {
                continue;
            }
            section(l, t, walk, length);
        }
        // Leitern hinauf auf den Wehrgang, nahe bei den Türmen
        for (int t : new int[] {5, length - 5}) {
            ladder(l, t, walk[t]);
        }
        if (gate) {
            gatehouse(l, half, piece.heights()[half]);
        }
        tower(l, walk[0]);
    }

    /** Höhe des Wehrgangs je Schritt: vier Blöcke über dem höchsten Land ringsum, zum Nachbarn höchstens eine Stufe; neben dem Tor eben. */
    private static int[] walk(int[] ground, boolean gate, int half) {
        int[] walk = new int[ground.length];
        for (int t = 0; t < ground.length; t++) {
            int most = Integer.MIN_VALUE;
            for (int k = Math.max(0, t - 3); k <= Math.min(ground.length - 1, t + 3); k++) {
                most = Math.max(most, ground[k]);
            }
            walk[t] = most + 4;
        }
        if (gate) {
            for (int t = half - 4; t <= half + 4; t++) {
                walk[t] = Math.max(walk[t], ground[half] + 5);
            }
        }
        for (int t = 1; t < walk.length; t++) {
            walk[t] = Math.max(walk[t], walk[t - 1] - 1);
        }
        for (int t = walk.length - 2; t >= 0; t--) {
            walk[t] = Math.max(walk[t], walk[t + 1] - 1);
        }
        return walk;
    }

    private static void section(Line l, int t, int[] walk, int length) {
        int y = walk[t];
        VillagePalette p = l.p();
        if (!l.here(t, 0) && !l.here(t, 1) && !l.here(t, -1) && !l.here(t, -2)) {
            return;
        }
        // eine Stufe des Wehrgangs: der höhere Block bekommt eine Treppe zum niedrigeren hin
        Direction stairs = t > 0 && walk[t - 1] == y - 1 ? l.dir() : t < length && walk[t + 1] == y - 1 ? l.dir().getOpposite() : null;
        BlockState deck = stairs != null ? l.make() == Make.CLAY ? VillageRoads.stoneStairs(p, stairs) : VillageRoads.woodStairs(p, stairs) : l.deck();
        switch (l.make()) {
            case STONE -> {
                l.down(t, 0, y + 1, false);
                l.set(t, 0, y + 2, l.battlement(l.out()));
                l.set(t, -1, y, deck);
                l.set(t, -2, y, deck);
                if (t % 5 == 0) {
                    l.down(t, -1, y - 1, true);
                    post(l, t, -2, y - 1);
                } else {
                    l.set(t, -1, y - 1, Arch.stairs(p.stoneStairs(), l.out(), Half.TOP));
                }
                if (t % 7 == 0) {
                    // Strebepfeiler
                    l.down(t, 1, y - 2, true);
                    l.set(t, 1, y - 1, Arch.stairs(p.stoneStairs(), l.out().getOpposite(), Half.BOTTOM));
                }
            }
            case PALISADE -> {
                l.down(t, 0, y + 1, false);
                l.set(t, 0, y + 2, (t & 1) == 0 ? p.post(Direction.Axis.Y) : p.fence());
                if ((t & 1) == 0) {
                    l.set(t, 0, y + 3, p.fence());
                }
                l.set(t, -1, y, deck);
                l.set(t, -2, y, deck);
                l.set(t, -1, y - 1, p.post(l.dir().getAxis()));
                if (t % 5 == 0) {
                    post(l, t, -2, y - 1);
                }
            }
            case CLAY -> {
                l.down(t, 0, y + 1, false);
                l.down(t, -1, y - 1, false);
                l.set(t, -1, y, deck);
                l.set(t, 0, y + 2, (t & 1) == 0 ? l.wall(t, 0, y + 2, false)
                        : Arch.slab(p.stoneSlab(), SlabType.BOTTOM));
                l.set(t, -2, y, Arch.slab(p.wood.slab(), SlabType.TOP));
                if (t % 3 == 0) {
                    l.set(t, 1, y - 1, p.beam(l.out().getAxis()));
                }
                if (t % 6 == 0) {
                    post(l, t, -2, y - 1);
                }
            }
        }
        // Platz zum Gehen
        for (int o = -2; o <= -1; o++) {
            for (int k = 1; k <= 3; k++) {
                BlockPos at = l.at(t, o, y + k);
                if (l.b().inside(at) && !l.b().level.getBlockState(at).isAir()) {
                    l.b().setWorld(at, Blocks.AIR.defaultBlockState());
                }
            }
        }
        if (t % 11 == 6) {
            l.set(t, -2, y + 1, p.fence());
            l.set(t, -2, y + 2, p.lantern.defaultBlockState());
        }
    }

    /** Ein Holzpfosten bis auf den Boden. */
    private static void post(Line l, int t, int o, int y) {
        BlockPos at = l.at(t, o, y);
        for (int k = 0; k < 16; k++) {
            BlockPos pos = at.below(k);
            if (!l.b().inside(pos) || VillageBuilder.isSolidGround(l.b().level.getBlockState(pos))) {
                return;
            }
            l.b().setWorld(pos, l.p().post(Direction.Axis.Y));
        }
    }

    /** Eine Leiter vom Boden durch eine Luke im Wehrgang, an der Innenseite der Mauer. */
    private static void ladder(Line l, int t, int y) {
        int ground = l.piece().heights()[t];
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, l.out().getOpposite());
        int o = l.make() == Make.CLAY ? -2 : -1;
        for (int k = y; k > ground - 4; k--) {
            BlockPos at = l.at(t, o, k);
            if (!l.b().inside(at) || k <= ground && VillageBuilder.isSolidGround(l.b().level.getBlockState(at))) {
                break;
            }
            // hinter der Leiter steht die Mauer
            if (l.make() == Make.CLAY) {
                l.set(t, -1, k, l.wall(t, -1, k, true));
            }
            l.b().setWorld(at, ladder);
        }
    }

    // =====================================================================================
    // Turm
    // =====================================================================================

    /**
     * Der Eckturm am Anfang der Mauer: massiv bis auf die Höhe des Wehrgangs, darüber eine Wachstube, durch die man von einer Mauer auf die
     * andere kommt, und oben eine Plattform mit Zinnen, auf der ein Bogenschütze steht.
     */
    private static void tower(Line l, int walk) {
        VillagePalette p = l.p();
        int floor = walk;
        int top = floor + 5;
        for (int t = -2; t <= 2; t++) {
            for (int o = -2; o <= 2; o++) {
                boolean rim = Math.abs(t) == 2 || Math.abs(o) == 2;
                boolean corner = Math.abs(t) == 2 && Math.abs(o) == 2;
                l.down(t, o, floor, corner);
                for (int y = floor + 1; y < top; y++) {
                    BlockState state = !rim ? Blocks.AIR.defaultBlockState() : l.make() == Make.PALISADE && !corner ? p.planks() : l.wall(t, o, y, corner);
                    l.set(t, o, y, state);
                }
                l.set(t, o, top, rim ? l.wall(t, o, top, true) : l.deck());
            }
        }
        // die Zugänge vom Wehrgang: zur eigenen Mauer hin und zur Nachbarmauer (die kommt von innen)
        for (int y = floor + 1; y <= floor + 2; y++) {
            l.set(2, -1, y, Blocks.AIR.defaultBlockState());
            l.set(1, -2, y, Blocks.AIR.defaultBlockState());
        }
        // Schießscharten nach außen
        for (int y = floor + 2; y <= floor + 3; y++) {
            l.set(0, 2, y, Blocks.IRON_BARS.defaultBlockState());
            l.set(-2, 0, y, Blocks.IRON_BARS.defaultBlockState());
        }
        // Leiter in der äußeren Ecke zur Plattform
        for (int y = floor + 1; y <= top; y++) {
            l.set(-1, 1, y, Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, l.dir()));
        }
        l.set(0, 0, top - 1, p.lantern.defaultBlockState().setValue(LanternBlock.HANGING, true));
        l.set(1, 1, floor + 1, Blocks.BARREL.defaultBlockState());
        // Brüstung (die Ecken stehen höher)
        for (int k = -2; k <= 2; k++) {
            boolean corner = Math.abs(k) == 2;
            crenel(l, k, 2, top + 1, l.out(), corner);
            crenel(l, k, -2, top + 1, l.out().getOpposite(), corner);
            if (!corner) {
                crenel(l, 2, k, top + 1, l.dir(), false);
                crenel(l, -2, k, top + 1, l.dir().getOpposite(), false);
            }
        }
        BlockPos low = l.at(-3, 3, 0);
        BlockPos high = l.at(3, -3, 0);
        BlockPos start = l.piece().origin();
        int x0 = Math.min(low.getX(), high.getX()) - start.getX();
        int x1 = Math.max(low.getX(), high.getX()) - start.getX();
        int z0 = Math.min(low.getZ(), high.getZ()) - start.getZ();
        int z1 = Math.max(low.getZ(), high.getZ()) - start.getZ();
        int base = start.getY();
        if (l.make() == Make.CLAY) {
            // ein Sonnensegel auf vier Stangen
            for (int s = -2; s <= 2; s += 4) {
                for (int o = -2; o <= 2; o += 4) {
                    l.set(s, o, top + 2, p.fence());
                    l.set(s, o, top + 3, p.fence());
                }
            }
            for (int t = -2; t <= 2; t++) {
                for (int o = -2; o <= 2; o++) {
                    l.set(t, o, top + 4, Arch.slab((t & 1) == 0 ? Blocks.WOOL_SLAB.orange() : Blocks.WOOL_SLAB.white(), SlabType.BOTTOM));
                }
            }
        } else {
            for (int s = -2; s <= 2; s += 4) {
                for (int o = -2; o <= 2; o += 4) {
                    for (int y = top + 1; y <= top + 3; y++) {
                        l.set(s, o, y, p.post(Direction.Axis.Y));
                    }
                }
            }
            int spire = p.night ? l.b().spire(x0, z0, x1, z1, top + 4 - base, p.roofBlock(p.roof), p.roof.stairs().get())
                    : l.b().hipRoof(x0, z0, x1, z1, top + 4 - base, p.roof.stairs().get(), p.roofBlock(p.roof));
            l.b().set((x0 + x1) / 2, spire + 1, (z0 + z1) / 2, Blocks.LIGHTNING_ROD.waxed().unaffected());
        }
        BlockPos guard = l.at(1, -1, top + 1).subtract(start);
        l.piece().guard(l.b(), guard.getX(), guard.getY(), guard.getZ(), true);
    }

    private static void crenel(Line l, int t, int o, int y, Direction facing, boolean corner) {
        l.set(t, o, y, switch (l.make()) {
            case STONE -> corner ? l.p().stone() : l.battlement(facing);
            case PALISADE -> corner ? l.p().post(Direction.Axis.Y) : l.p().fence();
            case CLAY -> corner ? l.wall(t, o, y, false) : Arch.slab(l.p().stoneSlab(), SlabType.BOTTOM);
        });
    }

    // =====================================================================================
    // Torhaus
    // =====================================================================================

    /**
     * Das Torhaus: zwei Pfeiler, dazwischen der Durchgang für die Straße mit einem hochgezogenen Fallgitter, darüber eine Wachstube, durch die
     * der Wehrgang führt, unter eigenem Dach. Über dem Bogen steht der Name des Orts; zwei Wachen stehen davor.
     */
    private static void gatehouse(Line l, int half, int road) {
        VillagePalette p = l.p();
        int floor = road + 5;
        int eaves = floor + 4;
        for (int a = -3; a <= 3; a++) {
            for (int o = -2; o <= 2; o++) {
                boolean passage = Math.abs(a) <= 1;
                boolean rim = Math.abs(a) == 3 || Math.abs(o) == 2;
                boolean corner = Math.abs(a) == 3 && Math.abs(o) == 2;
                if (!passage) {
                    l.down(half + a, o, floor, Math.abs(a) == 3 && Math.abs(o) == 2 || Math.abs(a) == 2 && Math.abs(o) == 2);
                }
                l.set(half + a, o, floor, rim ? l.wall(half + a, o, floor, true) : l.deck());
                for (int y = floor + 1; y < eaves; y++) {
                    l.set(half + a, o, y, !rim ? Blocks.AIR.defaultBlockState()
                            : l.make() == Make.STONE && !p.night && !corner ? ModBlocks.TIMBER_FRAME.get().defaultBlockState()
                            : l.make() == Make.PALISADE && !corner ? p.planks() : l.wall(half + a, o, y, corner));
                }
                if (rim) {
                    l.set(half + a, o, eaves, l.make() == Make.CLAY ? l.wall(half + a, o, eaves, true)
                            : p.beam(Math.abs(o) == 2 ? l.dir().getAxis() : l.out().getAxis()));
                }
            }
        }
        // der Bogen: Knaggen in den Ecken und das hochgezogene Gitter
        for (int o : new int[] {-2, 2}) {
            for (int s = -1; s <= 1; s += 2) {
                Direction in = s < 0 ? l.dir() : l.dir().getOpposite();
                l.set(half + s, o, road + 4, Arch.stairs(p.stoneStairs(), in.getOpposite(), Half.TOP));
            }
        }
        for (int a = -1; a <= 1; a++) {
            l.set(half + a, 1, road + 4, Blocks.IRON_BARS.defaultBlockState());
        }
        l.set(half, -1, road + 4, p.lantern.defaultBlockState().setValue(LanternBlock.HANGING, true));
        // Türen zum Wehrgang, Fenster nach beiden Seiten
        for (int y = floor + 1; y <= floor + 2; y++) {
            l.set(half - 3, -1, y, Blocks.AIR.defaultBlockState());
            l.set(half + 3, -1, y, Blocks.AIR.defaultBlockState());
        }
        for (int a : new int[] {-1, 1}) {
            l.set(half + a, 2, floor + 2, p.pane.defaultBlockState());
            l.set(half + a, -2, floor + 2, p.pane.defaultBlockState());
        }
        l.set(half, 0, eaves, p.beam(l.out().getAxis()));
        l.set(half, 1, eaves, p.beam(l.out().getAxis()));
        l.set(half, -1, eaves, p.beam(l.out().getAxis()));
        l.set(half, 0, eaves - 1, p.lantern.defaultBlockState().setValue(LanternBlock.HANGING, true));
        l.set(half + 2, 1, floor + 1, Blocks.BARREL.defaultBlockState());
        l.set(half - 2, 1, floor + 1, Blocks.CRAFTING_TABLE.defaultBlockState());
        // Banner und der Name
        Block cloth = p.night ? Blocks.WALL_BANNER.red() : switch (l.make()) {
            case STONE -> Blocks.WALL_BANNER.blue();
            case PALISADE -> Blocks.WALL_BANNER.red();
            case CLAY -> Blocks.WALL_BANNER.orange();
        };
        for (int s = -2; s <= 2; s += 4) {
            l.set(half + s, 3, floor, cloth.defaultBlockState().setValue(net.minecraft.world.level.block.WallBannerBlock.FACING, l.out()));
            l.set(half + s, 3, road + 3, Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, l.out()));
        }
        VillageGates.sign(l.b(), p, l.piece().villageName(), l.at(half, 3, floor), l.out());
        VillageGates.sign(l.b(), p, l.piece().villageName(), l.at(half, -3, floor), l.out().getOpposite());
        // das Dach
        BlockPos start = l.piece().origin();
        BlockPos low = l.at(half - 4, 3, 0);
        BlockPos high = l.at(half + 4, -3, 0);
        int x0 = Math.min(low.getX(), high.getX()) - start.getX();
        int x1 = Math.max(low.getX(), high.getX()) - start.getX();
        int z0 = Math.min(low.getZ(), high.getZ()) - start.getZ();
        int z1 = Math.max(low.getZ(), high.getZ()) - start.getZ();
        if (l.make() == Make.CLAY) {
            for (int a = -3; a <= 3; a++) {
                for (int o = -2; o <= 2; o++) {
                    boolean rim = Math.abs(a) == 3 || Math.abs(o) == 2;
                    l.set(half + a, o, eaves + 1, rim ? l.wall(half + a, o, eaves + 1, false) : l.wall(half + a, o, eaves + 1, true));
                    if (rim && (a + o & 1) == 0) {
                        l.set(half + a, o, eaves + 2, l.wall(half + a, o, eaves + 2, false));
                    }
                }
            }
        } else {
            l.b().hipRoof(x0, z0, x1, z1, eaves + 1 - start.getY(), p.roof.stairs().get(), p.roofBlock(p.roof));
        }
        for (int s = -2; s <= 2; s += 4) {
            BlockPos guard = l.at(half + s, 4, road + 1).subtract(start);
            l.piece().guard(l.b(), guard.getX(), guard.getY(), guard.getZ(), false);
        }
    }
}
