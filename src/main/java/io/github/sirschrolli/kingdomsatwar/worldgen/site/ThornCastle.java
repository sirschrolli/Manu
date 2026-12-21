package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Dornenschloss (seit 2.0): in der Dornenwildnis ein verwunschenes Schloss aus Feenstein, von Dornen überwuchert. Eine
 * Ringmauer mit runden Ecktürmen und einem Torhaus umschließt den verwilderten Rosengarten mit einem schwarzen Dornbaum.
 * Im Norden der Palast mit drei Geschossen: unten der Rittersaal mit der langen Tafel und dem Kamin, darüber die Kammern
 * mit Betten und Büchern, ganz oben der Thronsaal, in dem die Dornenkönigin (ein Mini-Boss, seit 2.0) vor ihrem Thron aus Dornen wacht. Laternen,
 * Leuchtranken und violettes Glas, Dornengeister streifen umher.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Hof (Fußboden y = -1); das Tor liegt im Süden.
 */
final class ThornCastle {
    /** Die Geschossböden des Palasts und die Oberkante seiner Mauern. */
    static final int[] FLOORS = {-1, 5, 10};
    static final int EAVES = 15;
    /** Der Palast: x -8 … 8, z -12 … -3 (die Nordmauer ist seine Rückwand). */
    static final int PX = 8, PZ0 = -12, PZ1 = -3;
    /** Der Thron aus Dornen (auf dem Podest). */
    static final BlockPos THRONE = new BlockPos(0, FLOORS[2] + 1, -10);
    /** Hier wacht die Dornenkönigin: auf dem Teppich vor dem Podest ihres Throns, den Blick zur Tür. */
    static final BlockPos QUEEN = new BlockPos(0, FLOORS[2] + 1, -8);
    static final BlockPos CHEST = new BlockPos(-6, FLOORS[1] + 1, -10);
    static final double PAD = 16.5;

    private ThornCastle() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.THORN_CASTLE, "dornenschloss", "Thorn Castle", "Dornenschloss", 3, Wonders.Ground.LAND, false,
                ThornCastle::plan, ThornCastle::build, origin -> piece(origin, Rotation.NONE, 0x9A61L),
                // (seit 1.0 Beta 12 sind Türme und Dächer höher: die Ansichten von außen stehen weiter weg)
                new double[][] {Wonders.view(-30, 17, 32, 0, 10, -3), Wonders.view(0.5, 2.5, 18, 0, 4, 6), Wonders.view(7, 3, 6, -3, 1.5, 1),
                        Wonders.view(0.5, FLOORS[2] + 2.6, -4, 0, FLOORS[2] + 2, -10), Wonders.view(28, 15, -30, 0, 12, -6)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 14, 4);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        return new SitePiece(SiteKind.THORN_CASTLE, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, -8, -r, r, 28, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Castle(b).build();
    }

    private static final class Castle {
        private final VillageBuilder b;
        private final Kit.Wood dark = Kit.darkOak();

        Castle(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.pad(this.b, PAD, Kit.s(FaeBlocks.FAE_GRASS.get()), Kit.s(FaeBlocks.FAE_SOIL.get()), 24);
            this.wall();
            this.towers();
            this.gatehouse();
            this.palace();
            this.hall();
            this.chambers();
            this.throneRoom();
            this.garden();
            this.overgrowth();
            Kit.mob(this.b, ModEntities.THORN_WIGHT.get(), -6, 0, 4, Direction.EAST);
            Kit.mob(this.b, ModEntities.THORN_WIGHT.get(), 6, 0, 0, Direction.WEST);
            Kit.mob(this.b, ModEntities.THORN_WIGHT.get(), 2, FLOORS[1] + 1, -6, Direction.SOUTH);
            DeepLair.boss(this.b, ModEntities.THORN_QUEEN.get(), QUEEN.getX(), QUEEN.getY(), QUEEN.getZ(), 0.0, Direction.SOUTH);
        }

        /** Mauerwerk aus Feenstein: seit 1.0 Beta 12 in Flecken (Moos unten öfter) statt bunt gemischt. */
        private BlockState bricks(int x, int y, int z) {
            float n = this.b.noise(x, y + 11, z);
            float patch = this.b.noise(Math.floorDiv(x, 3) + 977, Math.floorDiv(y, 3) - 431, Math.floorDiv(z, 3) + 613);
            if (patch < (y < 4 ? 0.4f : 0.2f) && n < 0.7f || n < 0.05f) {
                return Kit.s(FaeBlocks.MOSSY_FAESTONE_BRICKS.get());
            }
            if (patch > 0.78f && n > 0.4f || n > 0.96f) {
                return Kit.s(FaeBlocks.FAESTONE.base().get());
            }
            return Kit.s(FaeBlocks.FAESTONE_BRICKS.base().get());
        }

        /** Die Dächer: Schieferschindeln (seit 1.0 Beta 12 statt Klötzen aus Tiefenschieferfliesen). */
        private static BlockState slate() {
            return Kit.s(ModBlocks.DARK_SLATE_SHINGLES.base().get());
        }

        private static Block slateStairs() {
            return ModBlocks.DARK_SLATE_SHINGLES.stairs().get();
        }

        /** Eine leuchtende Spitze auf einem Helm: Mondstein, darauf ein Endstab. */
        private void finial(int x, int y, int z) {
            this.b.set(x, y, z, Kit.s(FaeBlocks.CHISELED_MOONSTONE.get()));
            this.b.set(x, y + 1, z, Kit.s(Blocks.END_ROD));
        }

        private BlockState trim() {
            return Kit.s(FaeBlocks.MOONSTONE_BRICKS.base().get());
        }

        private BlockState glass() {
            return Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.PURPLE));
        }

        /** Die Ringmauer (x -12 … 12, z -12 … 10) mit Zinnen, innen ein Wehrgang aus Stufen. */
        private void wall() {
            for (int x = -12; x <= 12; x++) {
                for (int z = -12; z <= 10; z++) {
                    boolean edge = x == -12 || x == 12 || z == -12 || z == 10;
                    if (!edge) {
                        continue;
                    }
                    for (int y = 0; y <= 6; y++) {
                        this.b.set(x, y, z, y == 6 ? this.trim() : this.bricks(x, y, z));
                    }
                    if ((x + z & 1) == 0) {
                        this.b.set(x, 7, z, this.bricks(x, 7, z));
                    }
                }
            }
            // der Wehrgang: Stufen innen an der Mauer
            for (int x = -11; x <= 11; x++) {
                for (int z = -11; z <= 9; z++) {
                    boolean inner = x == -11 || x == 11 || z == -11 || z == 9;
                    if (inner && !(z <= PZ1 + 1 && Math.abs(x) <= PX + 1)) {
                        this.b.set(x, 6, z, VillageBuilder.slab(FaeBlocks.FAESTONE_BRICKS.slab().get(), net.minecraft.world.level.block.state.properties.SlabType.BOTTOM));
                    }
                }
            }
        }

        /**
         * Vier runde Ecktürme: seit 1.0 Beta 12 höher, mit einer Dachkammer, einem Kranz aus Mondstein-Kragsteinen und schlanken
         * Spitzhelmen aus Schieferschindeln, obenauf eine leuchtende Spitze.
         */
        private void towers() {
            int top = 16;
            for (int[] t : new int[][] {{-12, -12}, {12, -12}, {-12, 10}, {12, 10}}) {
                Kit.disc(this.b, t[0], t[1], 2.5, -1, this.trim());
                for (int y = 0; y <= top; y++) {
                    for (int x = -3; x <= 3; x++) {
                        for (int z = -3; z <= 3; z++) {
                            double d = Math.sqrt(x * x + z * z);
                            if (d <= 3.0 && d > 2.0) {
                                this.b.set(t[0] + x, y, t[1] + z, y == 6 || y >= top - 1 ? this.trim() : this.bricks(t[0] + x, y, t[1] + z));
                            } else if (d <= 2.0) {
                                this.b.set(t[0] + x, y, t[1] + z, y == 6 || y == 12 ? Kit.s(Blocks.DARK_OAK_PLANKS) : Kit.s(Blocks.AIR));
                            }
                        }
                    }
                }
                for (int[] w : new int[][] {{3, 0}, {-3, 0}, {0, 3}, {0, -3}}) {
                    Kit.window(this.b, t[0] + w[0], 8, t[1] + w[1], 2, this.glass());
                    Kit.window(this.b, t[0] + w[0], 13, t[1] + w[1], 2, this.glass());
                }
                // der Kranz aus Kragsteinen unter dem Helm (an drei Stellen volle Steine: dort hängen Leuchtranken)
                for (int x = -4; x <= 4; x++) {
                    for (int z = -4; z <= 4; z++) {
                        double d = Math.sqrt(x * x + z * z);
                        if (d > 3.0 && d <= 3.9) {
                            boolean vine = x == 3 && z == 1 || x == -1 && z == 3 || x == -3 && z == -2;
                            this.b.set(t[0] + x, top, t[1] + z, vine ? this.trim()
                                    : VillageBuilder.ringStair(FaeBlocks.MOONSTONE_BRICKS.stairs().get(), Half.TOP, x, z, 3.9));
                        }
                    }
                }
                int peak = this.b.cone(t[0], t[1], top + 1, 3.9, slate(), slateStairs());
                this.finial(t[0], peak + 1, t[1]);
                this.b.hangingLantern(t[0], 11, t[1], Blocks.SOUL_LANTERN);
                this.b.set(t[0], 13, t[1], Kit.s(Blocks.SOUL_LANTERN));
                // Durchgänge vom Wehrgang in den Turm
                for (int x = -3; x <= 3; x++) {
                    for (int z = -3; z <= 3; z++) {
                        double d = Math.sqrt(x * x + z * z);
                        int ax = t[0] + x, az = t[1] + z;
                        boolean walk = (Math.abs(ax) == 11 && az >= -11 && az <= 9) || ((az == -11 || az == 9) && Math.abs(ax) <= 11);
                        if (d > 2.0 && d <= 3.0 && walk) {
                            this.b.set(ax, 6, az, VillageBuilder.slab(FaeBlocks.FAESTONE_BRICKS.slab().get(),
                                    net.minecraft.world.level.block.state.properties.SlabType.BOTTOM));
                            this.b.set(ax, 7, az, Kit.s(Blocks.AIR));
                            this.b.set(ax, 8, az, Kit.s(Blocks.AIR));
                        }
                    }
                }
                // Leuchtranken unter dem Kranz
                for (int[] v : new int[][] {{3, 1}, {-1, 3}, {-3, -2}}) {
                    this.vines(t[0] + v[0], top - 1, t[1] + v[1], 2 + Math.floorMod(v[0] + v[1], 3));
                }
            }
            // eine Treppe im Hof hinauf auf den Wehrgang (an der Ostmauer)
            for (int k = 0; k <= 5; k++) {
                this.b.set(11, k, 8 - k, VillageBuilder.stairs(FaeBlocks.FAESTONE_BRICKS.stairs().get(), Direction.NORTH, Half.BOTTOM));
                this.b.set(11, k + 1, 8 - k, Kit.s(Blocks.AIR));
                this.b.set(11, k + 2, 8 - k, Kit.s(Blocks.AIR));
            }
        }

        /** Das Torhaus im Süden: ein spitzer Bogen zwischen zwei schlanken Türmen, Leuchtranken hängen im Tor. */
        private void gatehouse() {
            for (int y = 0; y <= 4; y++) {
                for (int x = -1; x <= 1; x++) {
                    this.b.set(x, y, 10, Kit.s(Blocks.AIR));
                }
            }
            this.b.set(-1, 4, 10, VillageBuilder.stairs(FaeBlocks.MOONSTONE_BRICKS.stairs().get(), Direction.EAST, Half.TOP));
            this.b.set(1, 4, 10, VillageBuilder.stairs(FaeBlocks.MOONSTONE_BRICKS.stairs().get(), Direction.WEST, Half.TOP));
            this.b.set(0, 5, 10, Kit.s(FaeBlocks.CHISELED_MOONSTONE.get()));
            // (seit 1.0 Beta 12 zwei Blöcke höher, mit schlanken Spitzhelmen und leuchtenden Spitzen)
            for (int s = -1; s <= 1; s += 2) {
                int cx = s * 4;
                for (int y = 0; y <= 12; y++) {
                    for (int x = -2; x <= 2; x++) {
                        for (int z = -2; z <= 2; z++) {
                            double d = Math.sqrt(x * x + z * z);
                            if (d <= 2.2 && d > 1.2) {
                                this.b.set(cx + x, y, 10 + z, y == 6 || y == 12 ? this.trim() : this.bricks(cx + x, y, 10 + z));
                            } else if (d <= 1.2) {
                                this.b.set(cx + x, y, 10 + z, Kit.s(Blocks.AIR));
                            }
                        }
                    }
                }
                int peak = this.b.cone(cx, 10, 13, 2.9, slate(), slateStairs());
                this.finial(cx, peak + 1, 10);
                this.b.set(cx, 0, 10, Kit.s(Blocks.SOUL_LANTERN));
                Kit.window(this.b, cx, 6, 12, 2, this.glass());
                Kit.window(this.b, cx, 9, 12, 2, this.glass());
            }
            this.vines(0, 4, 10, 2);
        }

        /** Leuchtranken von (x, y, z) abwärts. */
        private void vines(int x, int y, int z, int length) {
            for (int i = 0; i < length; i++) {
                if (!this.b.get(x, y - i, z).isAir()) {
                    return;
                }
                this.b.set(x, y - i, z, i == length - 1 ? Kit.s(FaeBlocks.GLOW_VINES.get()) : Kit.s(FaeBlocks.GLOW_VINES_PLANT.get()));
            }
        }

        /** Der Palast: Mauern mit Ecksteinen und Gesimsen aus Mondstein, Spitzbogenfenster, die Tür, das Walmdach. */
        private void palace() {
            for (int x = -PX; x <= PX; x++) {
                for (int z = PZ0; z <= PZ1; z++) {
                    boolean edgeX = x == -PX || x == PX;
                    boolean edgeZ = z == PZ0 || z == PZ1;
                    for (int y = -1; y <= EAVES - 1; y++) {
                        BlockState state;
                        if (edgeX || edgeZ) {
                            state = edgeX && edgeZ || y == 4 || y == 9 || y == EAVES - 1 ? this.trim() : this.bricks(x, y, z);
                        } else if (y == FLOORS[0] || y == FLOORS[1] || y == FLOORS[2]) {
                            state = y == FLOORS[0] ? Kit.s(FaeBlocks.FAESTONE_BRICKS.base().get()) : Kit.s(Blocks.DARK_OAK_PLANKS);
                        } else {
                            state = Kit.s(Blocks.AIR);
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            // Fenster nach Süden (in den Hof) und an den Seiten, oben im Thronsaal höher
            for (int x : new int[] {-6, -3, 3, 6}) {
                Kit.window(this.b, x, 1, PZ1, 2, this.glass());
                Kit.window(this.b, x, FLOORS[1] + 2, PZ1, 2, this.glass());
                Kit.window(this.b, x, FLOORS[2] + 1, PZ1, 3, this.glass());
            }
            for (int z : new int[] {-9, -6}) {
                for (int x : new int[] {-PX, PX}) {
                    Kit.window(this.b, x, 1, z, 2, this.glass());
                    Kit.window(this.b, x, FLOORS[1] + 2, z, 2, this.glass());
                    Kit.window(this.b, x, FLOORS[2] + 1, z, 3, this.glass());
                }
            }
            // die Tür mit Bogen und Stufen
            this.b.door(0, 0, PZ1, Blocks.DARK_OAK_DOOR, Direction.NORTH);
            this.b.set(-1, 2, PZ1 + 1, VillageBuilder.stairs(FaeBlocks.MOONSTONE_BRICKS.stairs().get(), Direction.EAST, Half.TOP));
            this.b.set(1, 2, PZ1 + 1, VillageBuilder.stairs(FaeBlocks.MOONSTONE_BRICKS.stairs().get(), Direction.WEST, Half.TOP));
            this.b.set(0, 2, PZ1 + 1, VillageBuilder.slab(FaeBlocks.MOONSTONE_BRICKS.slab().get(), net.minecraft.world.level.block.state.properties.SlabType.TOP));
            for (int x : new int[] {-1, 1}) {
                for (int y = 0; y <= 1; y++) {
                    this.b.set(x, y, PZ1 + 1, FaeBlocks.MOONSTONE_BRICKS.wall() != null ? Kit.s(FaeBlocks.MOONSTONE_BRICKS.wall().get()) : this.trim());
                }
            }
            // seit 1.0 Beta 12 ein steiles Walmdach aus Schieferschindeln (doppelt so steil wie vorher), auf den Enden des Firsts
            // und an den vier Ecken der Traufe leuchtende Spitzen
            int ridge = this.b.spire(-PX - 1, PZ0 - 1, PX + 1, PZ1 + 1, EAVES, slate(), slateStairs());
            for (int x : new int[] {-4, 4}) {
                this.dormer(x, PZ1, -1);
                this.dormer(x, PZ0, 1);
            }
            // (der First beginnt so weit innen, wie das Dach halb tief ist)
            int rx = PX + 1 - ((PZ1 - PZ0 + 3) / 2 - 1);
            for (int x : new int[] {-rx, rx}) {
                this.finial(x, ridge + 1, (PZ0 + PZ1) / 2);
            }
            for (int x : new int[] {-PX - 1, PX + 1}) {
                for (int z : new int[] {PZ0 - 1, PZ1 + 1}) {
                    this.b.set(x, EAVES + 2, z, Kit.s(Blocks.END_ROD));
                }
            }
        }

        /**
         * Eine Gaube im Dach des Palasts (seit 1.0 Beta 12): drei Blöcke breit über der Mauerflucht {@code zf}, ein Fenster aus
         * violettem Glas unter einem Sturz aus Mondstein, darüber ein kleines Satteldach, das vorn einen Block übersteht.
         * {@code s}: der Schritt ins Dach hinein (−1 an der Südseite, +1 an der Nordseite).
         */
        private void dormer(int c, int zf, int s) {
            for (int z = zf; z != zf + 2 * s; z += s) {
                for (int x = c - 1; x <= c + 1; x++) {
                    for (int y = EAVES + 2; y <= EAVES + 4; y++) {
                        BlockState state;
                        if (z == zf && y == EAVES + 4) {
                            state = this.trim();
                        } else if (x != c) {
                            state = this.bricks(x, y, z);
                        } else {
                            state = z == zf ? this.glass() : Kit.s(Blocks.AIR);
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            for (int z = zf - s; z != zf + 2 * s; z += s) {
                this.b.set(c - 1, EAVES + 5, z, VillageBuilder.stairs(slateStairs(), Direction.EAST, Half.BOTTOM));
                this.b.set(c + 1, EAVES + 5, z, VillageBuilder.stairs(slateStairs(), Direction.WEST, Half.BOTTOM));
                this.b.set(c, EAVES + 5, z, slate());
                this.b.set(c, EAVES + 6, z, VillageBuilder.slab(ModBlocks.DARK_SLATE_SHINGLES.slab().get(),
                        net.minecraft.world.level.block.state.properties.SlabType.BOTTOM));
            }
        }

        /**
         * Treppen an der Ost- und Westwand von Geschoss zu Geschoss (zwei breit, nach Norden hinauf): eine Stufe je Block
         * Höhe, die letzte liegt bündig im Boden oben. Darüber drei Blöcke Luft – so bleibt der Boden oben über den letzten
         * Stufen offen (Kopffreiheit auch beim Schritt auf die nächste Stufe); um das Loch ein Geländer.
         */
        private void stairs(int x0, int floor, int next, int zStart) {
            int rise = next - floor;
            for (int k = 0; k < rise; k++) {
                int z = zStart - k;
                for (int dx = 0; dx <= 1; dx++) {
                    this.b.set(x0 + dx, floor + 1 + k, z, VillageBuilder.stairs(this.dark.stairs(), Direction.NORTH, Half.BOTTOM));
                    for (int y = floor + 2 + k; y <= floor + 4 + k; y++) {
                        this.b.set(x0 + dx, y, z, Kit.s(Blocks.AIR));
                    }
                }
            }
            // das Geländer oben: an der Innenseite des Lochs und vorn (die Ankunft hinten bleibt frei)
            int inner = x0 < 0 ? x0 + 2 : x0 - 1;
            int front = zStart - (rise - 4);
            for (int z = front - 2; z <= front; z++) {
                this.b.set(inner, next + 1, z, this.dark.fence().defaultBlockState());
            }
            for (int x = x0; x <= x0 + 1; x++) {
                this.b.set(x, next + 1, front + 1, this.dark.fence().defaultBlockState());
            }
        }

        /** Der Rittersaal: die lange Tafel, Stühle, der Kamin an der Westwand, Leuchter, Banner; die Treppe nach oben. */
        private void hall() {
            for (int z = -10; z <= -5; z++) {
                Kit.table(this.b, 0, 0, z, this.dark);
                Kit.chair(this.b, -1, 0, z, this.dark, Direction.EAST);
                Kit.chair(this.b, 1, 0, z, this.dark, Direction.WEST);
            }
            // der Kamin
            for (int z = -9; z <= -6; z++) {
                for (int y = 0; y <= 3; y++) {
                    boolean mouth = z >= -8 && z <= -7 && y <= 1;
                    this.b.set(-PX + 1, y, z, mouth ? Kit.s(Blocks.AIR) : Kit.s(Blocks.DEEPSLATE_BRICKS));
                }
            }
            Kit.campfire(this.b, -PX + 1, 0, -8, Blocks.SOUL_CAMPFIRE, true);
            Kit.campfire(this.b, -PX + 1, 0, -7, Blocks.SOUL_CAMPFIRE, true);
            for (int[] p : new int[][] {{-3, -7}, {3, -7}, {0, -11}}) {
                this.b.hangingLantern(p[0], 3, p[1], Blocks.SOUL_LANTERN);
            }
            for (int x : new int[] {-4, 4}) {
                this.b.set(x, 2, PZ0 + 1, Blocks.WALL_BANNER.pick(DyeColor.PURPLE).defaultBlockState().setValue(WallBannerBlock.FACING, Direction.SOUTH));
            }
            Kit.lootBarrel(this.b, 6, 0, -11, Kit.loot("thorn_castle_cellar"));
            this.stairs(PX - 2, FLOORS[0], FLOORS[1], -5);
        }

        /** Die Kammern im ersten Stock: zwei Betten, Bücher, die Truhe; die Treppe weiter nach oben an der Westwand. */
        private void chambers() {
            int y = FLOORS[1] + 1;
            this.b.bed(6, y, -5, Blocks.BED.pick(DyeColor.PURPLE), Direction.SOUTH);
            this.b.bed(7, y, -5, Blocks.BED.pick(DyeColor.MAGENTA), Direction.SOUTH);
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.EAST, Kit.loot("thorn_castle"));
            for (int x = 1; x <= 4; x++) {
                for (int yy = y; yy <= y + 2; yy++) {
                    this.b.set(x, yy, PZ0 + 1, Kit.s(Blocks.BOOKSHELF));
                }
            }
            Kit.facing(this.b, 2, y, -9, Blocks.LECTERN, Direction.NORTH);
            this.b.set(-1, y, -5, Blocks.DYED_CANDLE.pick(DyeColor.PURPLE).defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
            this.b.hangingLantern(-3, y + 2, -6, Blocks.SOUL_LANTERN);
            this.b.hangingLantern(3, y + 2, -6, Blocks.SOUL_LANTERN);
            this.stairs(-PX + 1, FLOORS[1], FLOORS[2], -5);
        }

        /** Der Thronsaal: ein Teppich zum Thron aus Dornen, Banner, Kerzenständer, die Schatztruhe der Königin. */
        private void throneRoom() {
            int y = FLOORS[2] + 1;
            for (int z = -9; z <= -4; z++) {
                this.b.set(0, y, z, Kit.s(Blocks.CARPET.pick(DyeColor.PURPLE)));
                this.b.set(-1, y, z, Kit.s(Blocks.CARPET.pick(DyeColor.MAGENTA)));
                this.b.set(1, y, z, Kit.s(Blocks.CARPET.pick(DyeColor.MAGENTA)));
            }
            // das Podest und der Thron
            for (int x = -2; x <= 2; x++) {
                this.b.set(x, y, -10, VillageBuilder.slab(FaeBlocks.MOONSTONE_BRICKS.slab().get(), net.minecraft.world.level.block.state.properties.SlabType.BOTTOM));
                this.b.set(x, y, -11, this.trim());
            }
            this.b.set(THRONE.getX(), THRONE.getY() + 1, THRONE.getZ() - 1, VillageBuilder.stairs(this.dark.stairs(), Direction.NORTH, Half.BOTTOM));
            this.b.set(-1, y + 1, -11, VillageBuilder.stairs(this.dark.stairs(), Direction.EAST, Half.BOTTOM));
            this.b.set(1, y + 1, -11, VillageBuilder.stairs(this.dark.stairs(), Direction.WEST, Half.BOTTOM));
            for (int yy = y + 2; yy <= y + 3; yy++) {
                for (int x = -1; x <= 1; x++) {
                    this.b.set(x, yy, -11, Kit.s(FaeBlocks.THORN_HEDGE.get()));
                }
            }
            this.b.set(0, y + 4, -11, Kit.s(FaeBlocks.CHISELED_MOONSTONE.get()));
            this.b.set(-1, y + 4, -11, Kit.s(FaeBlocks.THORN_HEDGE.get()));
            this.b.set(1, y + 4, -11, Kit.s(FaeBlocks.THORN_HEDGE.get()));
            for (int x : new int[] {-4, 4}) {
                this.b.set(x, y + 1, PZ0 + 1, Blocks.WALL_BANNER.pick(DyeColor.PURPLE).defaultBlockState().setValue(WallBannerBlock.FACING, Direction.SOUTH));
                this.b.set(x, y, -9, this.dark.fence().defaultBlockState());
                this.b.set(x, y + 1, -9, Blocks.DYED_CANDLE.pick(DyeColor.WHITE).defaultBlockState().setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, true));
            }
            Kit.chest(this.b, 3, y, -11, Direction.SOUTH, Kit.loot("thorn_castle_treasury"));
            this.b.hangingLantern(0, y + 2, -6, Blocks.SOUL_LANTERN);
            this.b.hangingLantern(-4, y + 2, -6, Blocks.SOUL_LANTERN);
            this.b.hangingLantern(4, y + 2, -6, Blocks.SOUL_LANTERN);
        }

        /** Der verwilderte Rosengarten: Wege, Hecken aus Dornen, Rosen und Dornbüsche, in der Mitte ein schwarzer Dornbaum. */
        private void garden() {
            for (int z = PZ1 + 1; z <= 10; z++) {
                for (int x = -1; x <= 1; x++) {
                    this.b.set(x, -1, z, this.b.chance(x, 5, z, 0.3f) ? Kit.s(FaeBlocks.MOSSY_FAESTONE_BRICKS.get()) : Kit.s(FaeBlocks.FAESTONE_BRICKS.base().get()));
                }
            }
            for (int[] h : new int[][] {{-9, -1, -3, -1}, {3, -1, 9, -1}, {-9, 7, -4, 7}, {4, 7, 9, 7}, {-9, 0, -9, 4}, {9, 0, 9, 4}}) {
                for (int x = h[0]; x <= h[2]; x++) {
                    for (int z = h[1]; z <= h[3]; z++) {
                        boolean gap = (x + z & 3) == 0;
                        if (!gap) {
                            this.b.set(x, 0, z, Kit.s(FaeBlocks.THORN_HEDGE.get()));
                            if (this.b.chance(x, 6, z, 0.5f)) {
                                this.b.set(x, 1, z, Kit.s(FaeBlocks.THORN_HEDGE.get()));
                            }
                        }
                    }
                }
            }
            for (int x = -10; x <= 10; x++) {
                for (int z = PZ1 + 2; z <= 8; z++) {
                    if (Math.abs(x) <= 2 || !this.b.get(x, 0, z).isAir() || !this.b.chance(x, 8, z, 0.3f)) {
                        continue;
                    }
                    float n = this.b.noise(x, 9, z);
                    Kit.plant(this.b, x, 0, z, Kit.s(n < 0.5f ? FaeBlocks.FAE_ROSE.get() : n < 0.8f ? FaeBlocks.THORNBRIAR.get() : FaeBlocks.FAE_SPROUTS.get()));
                }
            }
            this.thornTree(-6, 3);
            // ein trockener Brunnen
            for (int x = 4; x <= 7; x++) {
                for (int z = 2; z <= 5; z++) {
                    boolean rim = x == 4 || x == 7 || z == 2 || z == 5;
                    this.b.set(x, 0, z, rim ? this.trim() : Kit.s(Blocks.AIR));
                    if (!rim) {
                        this.b.set(x, -1, z, Kit.s(Blocks.COARSE_DIRT));
                    }
                }
            }
            this.b.set(5, 0, 3, Kit.s(FaeBlocks.THORNBRIAR.get()));
        }

        /** Ein schwarzer Dornbaum: gebogener Stamm aus Schwarzeiche, Äste, eine Krone aus Dornenhecke. */
        private void thornTree(int cx, int cz) {
            for (int y = 0; y <= 6; y++) {
                this.b.set(cx + (y >= 4 ? 1 : 0), y, cz, Kit.s(Blocks.DARK_OAK_LOG));
            }
            this.b.set(cx - 1, 4, cz, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            this.b.set(cx - 2, 5, cz, Kit.s(Blocks.DARK_OAK_LOG));
            this.b.set(cx + 2, 6, cz + 1, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            for (int x = -3; x <= 4; x++) {
                for (int y = 5; y <= 8; y++) {
                    for (int z = -2; z <= 3; z++) {
                        double d = Math.sqrt((x - 0.5) * (x - 0.5) + (y - 6.5) * (y - 6.5) * 2.2 + (z - 0.5) * (z - 0.5));
                        if (d <= 3.0 && this.b.get(cx + x, y, cz + z).isAir() && this.b.chance(cx + x, y + 20, cz + z, 0.7f)) {
                            this.b.set(cx + x, y, cz + z, Kit.s(FaeBlocks.THORN_HEDGE.get()));
                        }
                    }
                }
            }
        }

        /** Dornen kriechen außen an den Mauern hoch, Leuchtranken hängen von den Zinnen. */
        private void overgrowth() {
            for (int x = -13; x <= 13; x++) {
                for (int z = -13; z <= 11; z++) {
                    boolean outside = x == -13 || x == 13 || z == -13 || z == 11;
                    if (!outside || z == 11 && Math.abs(x) <= 2) {
                        continue;
                    }
                    double patch = Kit.smooth(this.b, x, z, 4.0, 13);
                    if (patch < 0.55) {
                        continue;
                    }
                    int h = (int) Math.round((patch - 0.55) * 14);
                    for (int y = 0; y <= h; y++) {
                        if (this.b.get(x, y, z).isAir()) {
                            this.b.set(x, y, z, Kit.s(FaeBlocks.THORN_HEDGE.get()));
                        }
                    }
                }
            }
        }
    }
}
