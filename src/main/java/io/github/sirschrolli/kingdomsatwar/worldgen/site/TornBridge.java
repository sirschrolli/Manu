package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.abyss.AbyssTerrain;
import io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Zerrissene Brücke (seit 2.0): eine steinerne Brücke zwischen zwei treibenden Felsen mit Torhäusern, vom Chaos
 * zerrissen – ihre Abschnitte schweben auseinander, jeder ein wenig höher oder tiefer, als wären sie im Augenblick des
 * Bruchs erstarrt, in der Mitte klafft eine Lücke, um die Trümmer kreisen. Unter den Bögen hängen Ketten und Ranken, auf
 * den Brüstungen brennen noch Laternen. Skelette bewachen die Tore.
 *
 * <p>Eigene Koordinaten: y = 0 ist die Fahrbahn an den Toren (Fußboden y = -1); die Brücke läuft längs x.
 */
final class TornBridge {
    /** Wo die Felsen der Tore liegen (x), wie lang ein Abschnitt ist und wie weit jeder Abschnitt versetzt schwebt. */
    static final int PYLON = 22;
    static final int SEG = 5;
    static final int[] DY = {0, 1, 3, 99, -2, -1};
    static final int[] DZ = {0, 0, 1, 0, -1, 0};
    static final BlockPos CHEST = new BlockPos(-PYLON - 1, 0, -1);

    private TornBridge() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.TORN_BRIDGE, "zerrissene_bruecke", "Torn Bridge", "Zerrissene Brücke", 3, Wonders.Ground.AIR, false,
                TornBridge::plan, TornBridge::build, origin -> piece(origin, Rotation.NONE, 0x7B51L),
                new double[][] {Wonders.view(-6, 12, 30, 0, 0, 0), Wonders.view(30, -6, -14, 0, -2, 0), Wonders.view(-13, 1.6, 0.5, 0, 2, 0),
                        Wonders.view(-PYLON + 1.5, 1.6, 1.5, -PYLON - 1, 0.5, -1), Wonders.view(10, -9, 12, 0, -4, 0)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.sky(context, terrain, seed, AbyssTerrain.BOTTOM + 40, AbyssTerrain.TOP - 30, 14, 4);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.TORN_BRIDGE, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -PYLON - 9, -20, -10,
                PYLON + 9, 16, 10));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Bridge(b).build();
    }

    private static final class Bridge {
        private final VillageBuilder b;

        Bridge(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            for (int x = -PYLON - 8; x <= PYLON + 8; x++) {
                for (int z = -9; z <= 9; z++) {
                    for (int y = -18; y <= 14; y++) {
                        if (!this.b.get(x, y, z).isAir()) {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
            for (int side = -1; side <= 1; side += 2) {
                this.pylon(side);
            }
            for (int k = 0; k < DY.length; k++) {
                if (DY[k] != 99) {
                    this.segment(k);
                }
            }
            this.debris();
            Kit.mob(this.b, ModEntities.SKELETON.get(), -PYLON + 2, 0, 2, Direction.EAST);
            Kit.mob(this.b, ModEntities.SKELETON.get(), PYLON - 2, 0, -2, Direction.WEST);
            Kit.mob(this.b, ModEntities.PHANTOM.get(), 0, 9, 4, Direction.SOUTH);
        }

        private BlockState bricks(int x, int y, int z) {
            return this.b.chance(x, y, z, 0.18f) ? Kit.s(AbyssBlocks.CRACKED_CHAOS_STONE_BRICKS.get()) : Kit.s(AbyssBlocks.CHAOS_STONE_BRICKS.base().get());
        }

        /** Ein Fels mit Torhaus an einem Ende: ein kleiner Turm mit Torbogen zur Brücke hin, Zinnen und Laterne. */
        private void pylon(int side) {
            int cx = side * PYLON;
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    double d = Math.sqrt(x * x + z * z) + (this.b.noise(cx + x, 5, z) - 0.5) * 1.4;
                    if (d > 6.0) {
                        continue;
                    }
                    int depth = 2 + (int) Math.round((1.0 - d / 6.0) * 11 + this.b.noise(cx + x, 6, z) * 2);
                    for (int y = -1; y >= -depth; y--) {
                        this.b.set(cx + x, y, z, y == -1 ? Kit.s(AbyssBlocks.POLISHED_CHAOS_STONE.base().get())
                                : this.b.chance(cx + x, y, z, 0.05f) ? Kit.s(AbyssBlocks.WORLD_SEAM.get()) : Kit.s(AbyssBlocks.CHAOS_STONE.base().get()));
                    }
                }
            }
            // das Torhaus: 5 × 5, acht hoch, ein Bogen zur Brücke hin (−side) und einer nach außen
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    boolean edge = Math.abs(x) == 2 || Math.abs(z) == 2;
                    for (int y = 0; y <= 7; y++) {
                        this.b.set(cx + x, y, z, edge ? this.bricks(cx + x, y, z) : Kit.s(Blocks.AIR));
                    }
                    this.b.set(cx + x, 4, z, Kit.s(AbyssBlocks.POLISHED_CHAOS_STONE.base().get()));
                    this.b.set(cx + x, 8, z, (x + z & 1) == 0 && edge ? this.bricks(cx + x, 8, z) : Kit.s(Blocks.AIR));
                }
            }
            for (int s = -1; s <= 1; s += 2) {
                for (int z = -1; z <= 1; z++) {
                    for (int y = 0; y <= 2; y++) {
                        this.b.set(cx + s * 2, y, z, Kit.s(Blocks.AIR));
                    }
                    this.b.set(cx + s * 2, 3, z, z == 0 ? Kit.s(AbyssBlocks.CHISELED_CHAOS_STONE.get())
                            : VillageBuilder.stairs(AbyssBlocks.CHAOS_STONE_BRICKS.stairs().get(), z < 0 ? Direction.NORTH : Direction.SOUTH, Half.TOP));
                }
            }
            this.b.hangingLantern(cx, 3, 0, Blocks.SOUL_LANTERN);
            // die Truhe im westlichen Torhaus
            if (side < 0) {
                Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("torn_bridge"));
                Kit.lootBarrel(this.b, cx + 1, 0, -1, Kit.loot("torn_bridge_toll"));
            }
            // das Brückenende auf dem Fels: ein Stück Fahrbahn bis zum ersten Abschnitt
            for (int x = 3; x <= 6; x++) {
                int bx = cx - side * x;
                for (int z = -1; z <= 1; z++) {
                    this.b.set(bx, -1, z, this.bricks(bx, -1, z));
                }
                this.b.set(bx, 0, -2, Kit.s(AbyssBlocks.CHAOS_STONE_BRICKS.wall() != null ? AbyssBlocks.CHAOS_STONE_BRICKS.wall().get() : Blocks.STONE_BRICK_WALL));
                this.b.set(bx, 0, 2, Kit.s(AbyssBlocks.CHAOS_STONE_BRICKS.wall() != null ? AbyssBlocks.CHAOS_STONE_BRICKS.wall().get() : Blocks.STONE_BRICK_WALL));
            }
        }

        /** Ein Abschnitt der Brücke: Fahrbahn, Brüstungen mit Laterne, darunter ein Bogen mit Schlussstein, Ketten und Ranken. */
        private void segment(int k) {
            int x0 = -PYLON + 7 + k * SEG;
            int dy = DY[k];
            int dz = DZ[k];
            BlockState wall = Kit.s(AbyssBlocks.CHAOS_STONE_BRICKS.wall() != null ? AbyssBlocks.CHAOS_STONE_BRICKS.wall().get() : Blocks.STONE_BRICK_WALL);
            for (int i = 0; i < SEG; i++) {
                int x = x0 + i;
                for (int z = -1; z <= 1; z++) {
                    this.b.set(x, dy - 1, z + dz, this.bricks(x, dy - 1, z));
                    this.b.set(x, dy - 2, z + dz, i == 0 || i == SEG - 1 ? this.bricks(x, dy - 2, z)
                            : VillageBuilder.slab(AbyssBlocks.CHAOS_STONE_BRICKS.slab().get(), SlabType.TOP));
                }
                this.b.set(x, dy, -2 + dz, wall);
                this.b.set(x, dy, 2 + dz, wall);
                this.b.set(x, dy - 1, -2 + dz, this.bricks(x, dy - 1, -2));
                this.b.set(x, dy - 1, 2 + dz, this.bricks(x, dy - 1, 2));
            }
            // der Bogen unter der Fahrbahn: Pfeilerstümpfe an den Enden, ein Schlussstein in der Mitte
            for (int z = -1; z <= 1; z++) {
                for (int y = dy - 3; y >= dy - 5; y--) {
                    this.b.set(x0, y, z + dz, this.bricks(x0, y, z));
                    this.b.set(x0 + SEG - 1, y, z + dz, this.bricks(x0 + SEG - 1, y, z));
                }
                this.b.set(x0 + 1, dy - 3, z + dz, VillageBuilder.stairs(AbyssBlocks.CHAOS_STONE_BRICKS.stairs().get(), Direction.WEST, Half.TOP));
                this.b.set(x0 + SEG - 2, dy - 3, z + dz, VillageBuilder.stairs(AbyssBlocks.CHAOS_STONE_BRICKS.stairs().get(), Direction.EAST, Half.TOP));
            }
            this.b.set(x0 + 2, dy - 3, dz, Kit.s(AbyssBlocks.CHISELED_CHAOS_STONE.get()));
            // eine Laterne auf der Brüstung, Ketten und Ranken unter dem Bogen
            this.b.set(x0 + 2, dy + 1, (k % 2 == 0 ? 2 : -2) + dz, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            int len = 3 + k % 3;
            for (int y = dy - 4; y > dy - 4 - len; y--) {
                this.b.set(x0 + 2, y, dz, Kit.s(Blocks.IRON_CHAIN));
            }
            this.b.set(x0 + 2, dy - 4 - len, dz, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            for (int z : new int[] {-1, 1}) {
                int vines = 2 + (k + z + 2) % 3;
                for (int j = 1; j <= vines; j++) {
                    BlockState vine = j == vines ? Blocks.CAVE_VINES.defaultBlockState().setValue(net.minecraft.world.level.block.CaveVines.BERRIES, (k + j & 1) == 0)
                            : Blocks.CAVE_VINES_PLANT.defaultBlockState().setValue(net.minecraft.world.level.block.CaveVines.BERRIES, j == 1);
                    this.b.set(z > 0 ? x0 + SEG - 1 : x0, dy - 5 - j, z + dz, vine);
                }
            }
        }

        /** Trümmer in der Lücke: einzelne Brocken der Brücke treiben im Kreis. */
        private void debris() {
            int gap = -PYLON + 7 + 3 * SEG;
            int[][] chunks = {{gap, 4, 3}, {gap + 2, -2, -3}, {gap + 4, 2, 1}, {gap + 1, 6, -1}, {gap + 3, -4, 2}};
            for (int[] c : chunks) {
                this.b.set(c[0], c[1], c[2], this.bricks(c[0], c[1], c[2]));
                if (this.b.chance(c[0], c[1], c[2], 0.5f)) {
                    this.b.set(c[0] + 1, c[1], c[2], VillageBuilder.slab(AbyssBlocks.CHAOS_STONE_BRICKS.slab().get(), SlabType.BOTTOM));
                }
            }
        }
    }
}
