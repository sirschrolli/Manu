package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Leuchtfeuer (seit 2.0): ein Leuchtturm am Rand eines Bruchstücks, der den Reisenden durch die Leere den Weg weist –
 * ein runder Turm aus Astralmarmor mit dunklen Bändern, innen eine Wendeltreppe um eine Säule, oben die Galerie und die
 * gläserne Laternenstube mit dem Licht aus Leerenkristall und Meereslaternen, darüber ein spitzes Dach. Am Fuß das Haus des
 * Wärters, vorn eine Plattform hinaus über den Abgrund mit einem Signalfeuer. Sternrochen ziehen um den Turm; auf der
 * Plattform wacht der verzerrte Wärter (ein Mini-Boss, seit 2.0).
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden (Fußboden y = -1); +z zeigt hinaus in die Leere, das Haus steht hinten.
 */
final class VoidBeacon {
    /** Die Galerie (Fußboden) oben am Turm. */
    static final int TOP = 24;
    /** Hier wacht der verzerrte Wärter: auf der Plattform vor dem Turm, den Blick zum Turm. */
    static final BlockPos KEEPER = new BlockPos(0, 0, 9);
    static final BlockPos CHEST = new BlockPos(3, 0, -10);
    private static final int[][] RING = {{1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}, {1, 0}};
    private static final Direction[] UP = {Direction.WEST, Direction.WEST, Direction.NORTH, Direction.NORTH, Direction.EAST, Direction.EAST,
            Direction.SOUTH, Direction.SOUTH};

    private VoidBeacon() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.VOID_BEACON, "leuchtfeuer", "Void Beacon", "Leuchtfeuer", 3, Wonders.Ground.EDGE, false,
                VoidBeacon::plan, VoidBeacon::build, origin -> piece(origin, Rotation.NONE, 0x6A11L),
                new double[][] {Wonders.view(-17, 14, 18, 0, 13, 0), Wonders.view(13, TOP + 9, 19, 0, TOP, 0), Wonders.view(2.5, TOP + 2.6, -1.5, 0, TOP + 2, 1),
                        Wonders.view(-1.5, 1.7, -8, 2.5, 0.6, -10.5), Wonders.view(9, -6, 15, 0, 4, 6)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        Kit.Edge edge = Kit.voidEdge(context, terrain, seed, 5, 3, 10);
        return edge == null ? Optional.empty() : Kit.stub(piece(edge.origin(), edge.rotation(), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.VOID_BEACON, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -10, -20, -15, 10, TOP + 12, 18));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Beacon(b).build();
    }

    private static final class Beacon {
        private final VillageBuilder b;

        Beacon(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            BlockState ground = Zier.boden(this.b, 24);
            BlockState surface = ground.isAir() ? Kit.s(VoidBlocks.VOID_MOSS.get()) : ground;
            Kit.rect(this.b, -6, -13, 6, 3, surface, Kit.s(VoidBlocks.VOID_STONE.base().get()), 10);
            this.tower();
            this.stair();
            this.lanternRoom();
            this.cottage();
            this.terrace();
            Kit.mob(this.b, ModEntities.STAR_RAY.get(), 6, 14, 6, Direction.WEST);
            Kit.mob(this.b, ModEntities.STAR_RAY.get(), -7, 20, 3, Direction.EAST);
            Kit.mob(this.b, ModEntities.DISTORTLING.get(), -5, 0, -4, Direction.EAST);
            DeepLair.boss(this.b, ModEntities.VOID_KEEPER.get(), KEEPER.getX(), KEEPER.getY(), KEEPER.getZ(), 0.0, Direction.NORTH);
        }

        private BlockState marble() {
            return Kit.s(VoidBlocks.ASTRAL_MARBLE_BRICKS.base().get());
        }

        private BlockState dark() {
            return Kit.s(VoidBlocks.VOID_STONE_BRICKS.base().get());
        }

        private BlockState pillar() {
            return VoidBlocks.ASTRAL_PILLAR.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        }

        private static double d(int x, int z) {
            return Math.sqrt(x * x + z * z);
        }

        /** Der Turm: rund, unten dunkler Sockel, darüber Marmor mit dunklen Bändern; das Fundament reicht bis auf den Fels. */
        private void tower() {
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    double d = d(x, z);
                    if (d > 4.0) {
                        continue;
                    }
                    this.b.column(x, z, this.dark(), 0);
                    this.b.set(x, -1, z, d > 3.0 ? this.dark() : Kit.s(VoidBlocks.POLISHED_VOID_STONE.base().get()));
                    boolean wall = d > 3.0;
                    for (int y = 0; y < TOP; y++) {
                        BlockState state = Kit.s(Blocks.AIR);
                        if (wall) {
                            state = y <= 2 ? this.dark() : y % 7 == 0 ? this.dark() : this.marble();
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            // die Tür zum Haus, kleine Fenster längs der Treppe
            this.b.door(0, 0, -4, Blocks.DARK_OAK_DOOR, Direction.SOUTH);
            BlockState glass = Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_BLUE));
            for (int y = 4; y < TOP - 2; y += 5) {
                int k = (y / 5) % 4;
                int[][] spots = {{4, 0}, {0, 4}, {-4, 0}, {0, -4}};
                Kit.window(this.b, spots[k][0], y, spots[k][1], 2, glass);
            }
            // Konsolen unter der Galerie
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    double d = d(x, z);
                    if (d > 4.0 && d <= 5.0) {
                        this.b.set(x, TOP - 1, z, VillageBuilder.stairs(VoidBlocks.ASTRAL_MARBLE_BRICKS.stairs().get(), inward(x, z), Half.TOP));
                    }
                }
            }
        }

        private static Direction inward(int x, int z) {
            if (Math.abs(x) >= Math.abs(z)) {
                return x > 0 ? Direction.WEST : Direction.EAST;
            }
            return z > 0 ? Direction.NORTH : Direction.SOUTH;
        }

        /** Die Wendeltreppe um eine Säule aus Astralmarmor, acht Stufen je Umlauf; Laternen an der Wand. */
        private void stair() {
            for (int y = 0; y <= TOP; y++) {
                if (y < TOP) {
                    this.b.set(0, y, 0, this.pillar());
                }
                int i = y % 8;
                // die letzte Stufe (im Boden oben) führt geradeaus hinaus, wie die beiden davor
                Direction up = y == TOP ? UP[(TOP - 1) % 8] : UP[i];
                this.b.set(RING[i][0], y, RING[i][1], VillageBuilder.stairs(VoidBlocks.ASTRAL_MARBLE_BRICKS.stairs().get(), up, Half.BOTTOM));
            }
            for (int y = 3; y < TOP; y += 6) {
                boolean east = y % 12 < 6;
                this.b.set(east ? 2 : -2, y, east ? -2 : 2, Blocks.SOUL_WALL_TORCH.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, east ? Direction.WEST : Direction.EAST));
            }
        }

        /** Oben: die Galerie mit Geländer, die gläserne Laternenstube mit dem Licht, ein spitzes Dach. */
        private void lanternRoom() {
            // über den drei letzten Stufen bleibt der Boden offen (Kopffreiheit auch beim Schritt auf die nächste)
            int below = (TOP - 1) % 8;
            int below2 = (TOP - 2) % 8;
            int below3 = (TOP - 3) % 8;
            int exit = TOP % 8;
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    double d = d(x, z);
                    if (d > 5.0) {
                        continue;
                    }
                    boolean hole = x == RING[below][0] && z == RING[below][1] || x == RING[below2][0] && z == RING[below2][1]
                            || x == RING[below3][0] && z == RING[below3][1];
                    boolean step = x == RING[exit][0] && z == RING[exit][1];
                    if (hole) {
                        this.b.set(x, TOP, z, Kit.s(Blocks.AIR));
                    } else if (!step) {
                        this.b.set(x, TOP, z, d > 4.0 ? VillageBuilder.slab(VoidBlocks.ASTRAL_MARBLE_BRICKS.slab().get(), SlabType.TOP) : this.dark());
                    }
                    for (int y = TOP + 1; y <= TOP + 9; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                    if (d > 4.0) {
                        this.b.set(x, TOP + 1, z, Kit.s(Blocks.IRON_BARS));
                    }
                }
            }
            // die Laternenstube: Glas zwischen vier Säulen, das Licht in der Mitte
            BlockState glass = Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_BLUE));
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    double d = d(x, z);
                    if (d > 2.5 && d <= 3.5) {
                        boolean post = Math.abs(x) == Math.abs(z) || Math.abs(x) + Math.abs(z) == 3 && (x == 0 || z == 0);
                        for (int y = TOP + 1; y <= TOP + 4; y++) {
                            this.b.set(x, y, z, post && (Math.abs(x) == 2 && Math.abs(z) == 2) ? this.pillar() : glass);
                        }
                    }
                }
            }
            // der Zugang von der Treppe: eine Glastür nach Osten offen
            for (int y = TOP + 1; y <= TOP + 2; y++) {
                this.b.set(3, y, 0, Kit.s(Blocks.AIR));
                this.b.set(3, y, 1, Kit.s(Blocks.AIR));
            }
            this.b.set(0, TOP + 1, 0, Kit.s(VoidBlocks.CHISELED_ASTRAL_MARBLE.get()));
            this.b.set(0, TOP + 2, 0, Kit.s(Blocks.SEA_LANTERN));
            this.b.set(0, TOP + 3, 0, Kit.s(VoidBlocks.VOID_CRYSTAL.get()));
            this.b.set(0, TOP + 4, 0, Kit.s(Blocks.SEA_LANTERN));
            // Strahlen aus dem Kristall nach allen Seiten (Drusen fänden dort keinen Boden)
            for (Direction side : Direction.Plane.HORIZONTAL) {
                this.b.set(side.getStepX(), TOP + 3, side.getStepZ(), Kit.s(Blocks.END_ROD).setValue(net.minecraft.world.level.block.EndRodBlock.FACING, side));
            }
            // die Decke der Stube und das spitze Dach
            Kit.disc(this.b, 0, 0, 3.5, TOP + 5, this.marble());
            Kit.cone(this.b, 0, 0, 3.6, TOP + 6, 5, Kit.s(VoidBlocks.VOID_STONE_BRICKS.base().get()), Kit.s(Blocks.LIGHTNING_ROD.waxed().unaffected()));
        }

        /** Das Haus des Wärters hinter dem Turm: dunkle Mauern, ein Dach aus Marmor; drinnen Bett, Herd, Kartentisch und die Truhe. */
        private void cottage() {
            int x0 = -4, x1 = 4, z0 = -12, z1 = -7;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edgeX = x == x0 || x == x1;
                    boolean edgeZ = z == z0 || z == z1;
                    this.b.set(x, -1, z, edgeX || edgeZ ? this.dark() : Kit.s(Blocks.DARK_OAK_PLANKS));
                    for (int y = 0; y <= 3; y++) {
                        BlockState state = Kit.s(Blocks.AIR);
                        if (edgeX && edgeZ) {
                            state = this.pillar();
                        } else if (edgeX || edgeZ) {
                            state = y == 3 ? Kit.s(VoidBlocks.POLISHED_VOID_STONE.base().get()) : this.dark();
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            this.b.gableAlongX(x0, x1, z0, z1, 3, VoidBlocks.ASTRAL_MARBLE_BRICKS.stairs().get(), this.marble(),
                    VillageBuilder.slab(VoidBlocks.ASTRAL_MARBLE_BRICKS.slab().get(), SlabType.BOTTOM), this.dark());
            this.b.door(0, 0, z1, Blocks.DARK_OAK_DOOR, Direction.NORTH);
            BlockState glass = Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_BLUE));
            Kit.window(this.b, -2, 1, z1, 2, glass);
            Kit.window(this.b, 2, 1, z1, 2, glass);
            Kit.window(this.b, x0, 1, -10, 2, glass);
            Kit.window(this.b, x1, 1, -10, 1, glass);
            // drinnen
            this.b.bed(-3, 0, -9, Blocks.BED.pick(DyeColor.LIGHT_BLUE), Direction.NORTH);
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.WEST, Kit.loot("void_beacon"));
            Kit.lootBarrel(this.b, 3, 0, -11, Kit.loot("void_beacon_oil"));
            Kit.barrel(this.b, 2, 0, -11, Direction.UP);
            this.b.set(-1, 0, -11, Kit.s(Blocks.CARTOGRAPHY_TABLE));
            Kit.facing(this.b, 0, 0, -11, Blocks.FURNACE, Direction.SOUTH);
            Kit.table(this.b, 1, 0, -9, Kit.darkOak());
            Kit.chair(this.b, 1, 0, -8, Kit.darkOak(), Direction.NORTH);
            this.b.hangingLantern(0, 3, -9, Blocks.SOUL_LANTERN);
            for (int y = 0; y <= 7; y++) {
                this.b.set(0, y, z0 - 1, this.dark());
            }
            Kit.campfire(this.b, 0, 8, z0 - 1, Blocks.SOUL_CAMPFIRE, true);
        }

        /** Die Plattform vorn hinaus über die Leere: Bohlen, Geländer, Laternen, am Ende das Signalfeuer. */
        private void terrace() {
            int z0 = 5;
            int z1 = 14;
            for (int z = z0; z <= z1; z++) {
                for (int x = -2; x <= 2; x++) {
                    this.b.set(x, -1, z, (x + z & 1) == 0 ? this.dark() : Kit.s(VoidBlocks.POLISHED_VOID_STONE.base().get()));
                    for (int y = 0; y <= 4; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                }
                for (int x : new int[] {-3, 3}) {
                    this.b.set(x, -1, z, this.marble());
                    this.b.set(x, 0, z, z % 3 == 0 ? this.pillar() : Kit.s(Blocks.IRON_BARS));
                    if (z % 3 == 0) {
                        this.b.set(x, 1, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
                    }
                }
                // Streben unter der Plattform
                if (z % 3 == 0) {
                    for (int x = -3; x <= 3; x++) {
                        this.b.set(x, -2, z, this.dark());
                    }
                    for (int x : new int[] {-3, 3}) {
                        for (int y = -3; y >= -6; y--) {
                            if (VillageBuilder.isSolidGround(this.b.get(x, y, z))) {
                                break;
                            }
                            this.b.set(x, y, z, this.dark());
                        }
                    }
                }
            }
            for (int x = -3; x <= 3; x++) {
                this.b.set(x, -1, z1 + 1, this.marble());
                this.b.set(x, 0, z1 + 1, Math.abs(x) == 3 ? this.pillar() : Kit.s(Blocks.IRON_BARS));
            }
            // das Signalfeuer auf einem Sockel
            this.b.set(0, 0, z1 - 1, Kit.s(VoidBlocks.CHISELED_ASTRAL_MARBLE.get()));
            Kit.campfire(this.b, 0, 1, z1 - 1, Blocks.SOUL_CAMPFIRE, true);
        }
    }
}
