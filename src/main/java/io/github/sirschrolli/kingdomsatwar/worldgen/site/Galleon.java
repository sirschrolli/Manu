package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Galeone (seit 2.0): ein großes Kriegsschiff, gesunken und auf die Seite gekippt im Sand des Urmeers. Ein hohes Heck
 * mit der Kajüte des Kapitäns, ein Vorderkastell, Stückpforten mit Kanonen an beiden Seiten, zwei Decks, im Bauch die
 * Ladung. Der Großmast ist gebrochen und liegt neben dem Rumpf, am Fockmast hängen noch Fetzen der Segel. Korallen und
 * Tang überwuchern das Holz, Gold liegt verstreut im Laderaum. In der Kajüte wartet der Geisterkapitän (ein Mini-Boss, seit 2.0); Ertrunkene
 * treiben über dem Deck, ein Hai zieht seine Kreise.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Meeresgrund (Sand y = -1); der Bug zeigt nach vorn (+z).
 */
final class Galleon {
    static final int LEN = 17;
    static final int DECK = 6;
    /** Hier wartet Kapitän Schwarzflut, der Geisterkapitän: in seiner Kajüte im Heck, den Blick zum Bug. */
    static final BlockPos CAPTAIN = new BlockPos(0, DECK + 1, -12);
    static final BlockPos CHEST = new BlockPos(0, DECK + 1, -15);
    /** Wie stark das Schiff zur Seite gekippt liegt (Blöcke Höhe je Block Breite). */
    static final double ROLL = 0.38;

    private Galleon() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.GALLEON, "galeone", "Galleon", "Galeone", 3, Wonders.Ground.SEABED, false,
                Galleon::plan, Galleon::build, origin -> piece(origin, Rotation.NONE, 0x8A11L),
                new double[][] {Wonders.view(-20, 15, 20, 0, 5, 0), Wonders.view(18, 10, -16, 0, 6, -4), Wonders.view(2.5, DECK + 2.6, -10, 0, DECK + 1.5, -15),
                        Wonders.view(-2, 3, 3, 1, 2, -5), Wonders.view(11, 3, 15, 0, 5, 8)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.seabed(context, terrain, 14, 4, 22);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.GALLEON, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -16, -6, -24, 16, 24, 24));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Ship(b).build();
    }

    private static final class Ship {
        private final VillageBuilder b;

        Ship(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.bed();
            this.hull();
            this.castles();
            this.cabin();
            this.hold();
            this.masts();
            this.growth();
            Kit.mob(this.b, ModEntities.DROWNED.get(), -2, DECK + 2, 4, Direction.SOUTH);
            Kit.mob(this.b, ModEntities.DROWNED.get(), 1, DECK + 2, -4, Direction.NORTH);
            Kit.mob(this.b, ModEntities.SHARK.get(), 10, 9, -6, Direction.NORTH);
            Kit.mob(this.b, ModEntities.ANGLERFISH.get(), 1, 2, -4, Direction.SOUTH);
            DeepLair.boss(this.b, ModEntities.GHOST_CAPTAIN.get(), CAPTAIN.getX(), CAPTAIN.getY() + (int) Math.round(CAPTAIN.getX() * ROLL),
                    CAPTAIN.getZ(), 0.0, Direction.SOUTH);
        }

        private BlockState water() {
            return Kit.s(Blocks.WATER);
        }

        /** Setzt im Schiff (vor dem Kippen gedacht) – jede Spalte rutscht je nach Seite höher oder tiefer. */
        private void put(int x, int y, int z, BlockState state) {
            this.b.set(x, y + (int) Math.round(x * ROLL), z, Kit.wet(state));
        }

        private BlockState get(int x, int y, int z) {
            return this.b.get(x, y + (int) Math.round(x * ROLL), z);
        }

        /** Halbe Breite des Rumpfs bei z: vorn spitz, hinten breit und gerade abgeschnitten. */
        private static double width(int z) {
            if (z < -LEN + 3) {
                return 3.6;
            }
            double t = (z + 3.0) / (LEN + 2.0);
            return Math.max(0.6, 4.4 * Math.sqrt(Math.max(0.0, 1.0 - Math.max(0, t) * Math.max(0, t))));
        }

        /** Der Graben im Sand, in dem der Rumpf liegt. */
        private void bed() {
            for (int x = -7; x <= 7; x++) {
                for (int z = -LEN - 3; z <= LEN + 3; z++) {
                    if (Math.abs(x) <= width(z) + 1.5 && this.b.chance(x, 1, z, 0.85f)) {
                        this.b.set(x, -1, z, Kit.s(Blocks.SAND));
                        this.b.set(x, -2, z, Kit.s(Blocks.SAND));
                    }
                }
            }
        }

        /** Der Rumpf: Planken aus Schwarzeiche über Spanten, unten der Kiel, oben das Deck und die Reling; einige Löcher. */
        private void hull() {
            for (int z = -LEN; z <= LEN; z++) {
                double w = width(z);
                for (int x = -5; x <= 5; x++) {
                    if (Math.abs(x) > w + 0.4) {
                        continue;
                    }
                    int bottom = (int) Math.floor(Math.abs(x) * 0.8) - 1;
                    boolean side = Math.abs(x) >= w - 0.6;
                    for (int y = bottom; y <= DECK; y++) {
                        boolean hole = side && this.b.chance(x, y + 50, z, 0.08f) && y > bottom;
                        BlockState state;
                        if (hole) {
                            state = this.water();
                        } else if (y == DECK) {
                            state = this.b.chance(x, y, z, 0.07f) ? this.water() : Kit.s(Blocks.SPRUCE_PLANKS);
                        } else if (y == 3 && !side) {
                            // das Zwischendeck
                            state = Math.floorMod(z, 6) == 0 ? this.water() : Kit.s(Blocks.SPRUCE_PLANKS);
                        } else if (y == bottom || side) {
                            state = y == 1 || y == 4 ? Kit.s(Blocks.STRIPPED_DARK_OAK_WOOD) : Kit.s(Blocks.DARK_OAK_PLANKS);
                        } else {
                            state = Math.floorMod(z, 4) == 0 && y < 3 ? Kit.s(Blocks.STRIPPED_DARK_OAK_LOG) : this.water();
                        }
                        this.put(x, y, z, state);
                    }
                    if (side) {
                        this.put(x, DECK + 1, z, this.b.chance(x, 9, z, 0.85f) ? Kit.s(Blocks.DARK_OAK_FENCE) : this.water());
                    }
                }
                this.put(0, -2, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            }
            // Stückpforten mit Kanonen auf beiden Seiten
            for (int z = -6; z <= 9; z += 5) {
                for (int s = -1; s <= 1; s += 2) {
                    int x = (int) Math.round(s * width(z));
                    this.put(x, 4, z, Blocks.POLISHED_BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                    this.put(x - s, 4, z, Blocks.POLISHED_BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                    this.put(x, 5, z, Blocks.DARK_OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, s > 0 ? Direction.EAST : Direction.WEST)
                            .setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.HALF, Half.TOP));
                }
            }
            // der Bugspriet
            for (int i = 1; i <= 5; i++) {
                this.put(0, DECK + i / 2, LEN + i, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            }
        }

        /** Das hohe Heck und das Vorderkastell mit ihren Relings und Laternen. */
        private void castles() {
            for (int z = -LEN; z <= -LEN + 7; z++) {
                double w = width(z);
                for (int x = -4; x <= 4; x++) {
                    if (Math.abs(x) > w + 0.4) {
                        continue;
                    }
                    boolean edge = Math.abs(x) >= w - 0.6 || z == -LEN || z == -LEN + 7;
                    for (int y = DECK + 1; y <= DECK + 3; y++) {
                        this.put(x, y, z, edge ? Kit.s(Blocks.DARK_OAK_PLANKS) : this.water());
                    }
                    this.put(x, DECK + 4, z, Kit.s(Blocks.SPRUCE_PLANKS));
                    if (edge) {
                        this.put(x, DECK + 5, z, Kit.s(Blocks.DARK_OAK_FENCE));
                    }
                }
            }
            // die Heckfenster
            for (int x = -2; x <= 2; x += 2) {
                this.put(x, DECK + 2, -LEN, Kit.s(Blocks.GLASS_PANE));
            }
            this.put(0, DECK + 1, -LEN + 7, this.water());
            this.put(0, DECK + 2, -LEN + 7, this.water());
            this.put(-2, DECK + 5, -LEN, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            this.put(2, DECK + 5, -LEN, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            for (int z = LEN - 5; z <= LEN - 1; z++) {
                double w = width(z);
                for (int x = -3; x <= 3; x++) {
                    if (Math.abs(x) > w + 0.4) {
                        continue;
                    }
                    this.put(x, DECK + 2, z, Kit.s(Blocks.SPRUCE_PLANKS));
                    if (Math.abs(x) >= w - 0.6 || z == LEN - 5) {
                        this.put(x, DECK + 1, z, Kit.s(Blocks.DARK_OAK_PLANKS));
                        this.put(x, DECK + 3, z, Kit.s(Blocks.DARK_OAK_FENCE));
                    }
                }
            }
        }

        /** Die Kajüte des Kapitäns im Heck: Kartentisch, Laterne, die Truhe mit dem Schatz. */
        private void cabin() {
            this.b.chest(CHEST.getX(), CHEST.getY() + (int) Math.round(CHEST.getX() * ROLL), CHEST.getZ(),
                    Kit.wet(Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH)), Kit.loot("galleon"));
            this.put(-2, DECK + 1, -15, Kit.s(Blocks.CARTOGRAPHY_TABLE));
            this.put(2, DECK + 1, -15, Kit.s(Blocks.BOOKSHELF));
            this.put(2, DECK + 2, -15, Kit.s(Blocks.BOOKSHELF));
            this.put(0, DECK + 3, -13, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            this.put(-1, DECK + 1, -12, Kit.s(Blocks.GOLD_BLOCK));
            this.put(1, DECK + 1, -14, Blocks.SKELETON_SKULL.defaultBlockState());
        }

        /** Der Laderaum: Fässer, verstreutes Gold, eine Kiste mit Ladung, Meeresgurken – alles auf dem Boden des Rumpfs. */
        private void hold() {
            for (int[] c : new int[][] {{-2, 2}, {-1, 2}, {2, -2}, {2, 5}, {-2, -6}, {1, 8}}) {
                this.put(c[0], floorOf(c[0]), c[1], Blocks.BARREL.defaultBlockState());
            }
            this.b.chest(-1, floorOf(-1) + (int) Math.round(-1 * ROLL), 6, Kit.wet(Blocks.BARREL.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.UP)), Kit.loot("galleon_cargo"));
            for (int[] g : new int[][] {{0, -3}, {1, 0}, {-1, 4}}) {
                this.put(g[0], floorOf(g[0]), g[1], Kit.s(Blocks.RAW_GOLD_BLOCK));
            }
            for (int[] p : new int[][] {{0, 1}, {-1, -4}, {1, 6}}) {
                this.put(p[0], floorOf(p[0]), p[1], Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 3));
            }
        }

        /** Die erste Höhe über dem Boden des Rumpfs in der Spalte x (vor dem Kippen). */
        private static int floorOf(int x) {
            return (int) Math.floor(Math.abs(x) * 0.8);
        }

        /** Der Fockmast steht noch mit Segelfetzen und Mastkorb, der Großmast liegt gebrochen neben dem Rumpf. */
        private void masts() {
            for (int y = DECK + 1; y <= DECK + 14; y++) {
                this.put(0, y, 9, Kit.s(Blocks.STRIPPED_DARK_OAK_LOG));
            }
            for (int x = -3; x <= 3; x++) {
                this.put(x, DECK + 10, 9, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                if (x != 0 && this.b.chance(x, 7, 9, 0.7f)) {
                    for (int y = DECK + 7; y <= DECK + 9; y++) {
                        if (this.b.chance(x, y, 10, 0.75f)) {
                            this.put(x, y, 10, Kit.s(Blocks.WOOL.pick(y == DECK + 9 ? DyeColor.LIGHT_GRAY : DyeColor.WHITE)));
                        }
                    }
                }
            }
            for (int x = -1; x <= 1; x++) {
                for (int z = 8; z <= 10; z++) {
                    if (x != 0 || z != 9) {
                        this.put(x, DECK + 13, z, Kit.s(Blocks.DARK_OAK_SLAB));
                    }
                }
            }
            // der Stumpf des Großmasts und der umgestürzte Mast im Sand
            for (int y = DECK + 1; y <= DECK + 4; y++) {
                this.put(0, y, 0, Kit.s(Blocks.STRIPPED_DARK_OAK_LOG));
            }
            for (int i = 0; i <= 9; i++) {
                int x = 6 + i;
                int z = -2 + i / 3;
                this.b.set(x, i < 3 ? 1 : 0, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            }
            this.b.set(12, 1, 0, Kit.s(Blocks.WOOL.pick(DyeColor.WHITE)));
            this.b.set(13, 1, 0, Kit.s(Blocks.WOOL.pick(DyeColor.WHITE)));
        }

        /** Was im Wasser auf dem Wrack wächst: Korallen, Korallenfächer, Seegras und Riesentang neben dem Rumpf. */
        private void growth() {
            for (int x = -9; x <= 9; x++) {
                for (int z = -LEN - 4; z <= LEN + 6; z++) {
                    for (int y = -1; y <= DECK + 8; y++) {
                        BlockState here = this.b.get(x, y, z);
                        BlockState above = this.b.get(x, y + 1, z);
                        if (!above.is(Blocks.WATER) || here.is(Blocks.WATER) || here.isAir() || !VillageBuilder.isSolidGround(here)) {
                            continue;
                        }
                        if (!this.b.chance(x, y + 70, z, 0.06f)) {
                            continue;
                        }
                        float n = this.b.noise(x, y + 71, z);
                        BlockState growth = n < 0.3f ? Kit.s(Blocks.BRAIN_CORAL) : n < 0.55f ? Kit.s(Blocks.TUBE_CORAL_FAN) : n < 0.8f ? Kit.s(Blocks.SEAGRASS)
                                : Kit.s(Blocks.FIRE_CORAL);
                        this.b.set(x, y + 1, z, growth);
                    }
                }
            }
            for (int[] k : new int[][] {{-8, 5}, {8, -9}, {-7, -12}, {9, 12}}) {
                int h = 8 + Math.floorMod(k[0] * 3 + k[1], 6);
                for (int y = 0; y < h; y++) {
                    this.b.set(k[0], y, k[1], y == h - 1 ? Kit.s(SeaBlocks.GIANT_KELP.get()) : Kit.s(SeaBlocks.GIANT_KELP_PLANT.get()));
                }
            }
        }
    }
}
