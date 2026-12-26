package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks;
import io.github.sirschrolli.kingdomsatwar.voidrealm.VoidTerrain;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Sternenfloß (seit 2.0): ein Floß aus Schwarzeichenstämmen, das zwischen den Bruchstücken durch die Leere treibt –
 * ein Mast mit gestreiftem Segel, vorn ein spitzer Bug, hinten eine kleine Kajüte mit dem Ruder, Fässer und Laternen an
 * Deck. Unter dem Floß hängen Sternranken und an zwei Ketten Ankersteine aus Leerenkristall. Sternrochen begleiten es.
 *
 * <p>Eigene Koordinaten: y = 0 ist das Deck (Bohlen y = -1); der Bug zeigt nach vorn (+z).
 */
final class StarRaft {
    static final BlockPos CHEST = new BlockPos(1, 0, -6);

    private StarRaft() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.STAR_RAFT, "sternenfloss", "Star Raft", "Sternenfloß", 3, Wonders.Ground.AIR, false,
                StarRaft::plan, StarRaft::build, origin -> piece(origin, Rotation.NONE, 0x6A31L),
                new double[][] {Wonders.view(-14, 8, 13, 0, 3, 0), Wonders.view(11, -7, -12, 0, -2, 0), Wonders.view(-2.5, 1.7, 5.5, 2, 0.5, -1),
                        Wonders.view(-1.5, 1.6, -3.5, 1, 0.5, -6), Wonders.view(9, 3, 15, 0, 4, 3)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.sky(context, terrain, seed, VoidTerrain.CENTER - 25, VoidTerrain.CENTER + 45, 9, 1);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.STAR_RAFT, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -10, -14, -12, 10, 13, 13));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Raft(b).build();
    }

    private static final class Raft {
        private final VillageBuilder b;
        private final Kit.Wood dark = Kit.darkOak();

        Raft(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            for (int x = -8; x <= 8; x++) {
                for (int z = -10; z <= 11; z++) {
                    for (int y = -12; y <= 12; y++) {
                        if (!this.b.get(x, y, z).isAir()) {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
            this.hull();
            this.mast();
            this.cabin();
            this.deck();
            this.below();
            Kit.mob(this.b, ModEntities.STAR_RAY.get(), 6, 2, 4, Direction.NORTH);
            Kit.mob(this.b, ModEntities.STAR_RAY.get(), -6, -3, -3, Direction.SOUTH);
        }

        /** Gehört (x, z) zum Floß? Ein Rechteck aus Stämmen mit spitzem Bug vorn. */
        private static boolean raft(int x, int z) {
            if (z >= -7 && z <= 6) {
                return Math.abs(x) <= 3;
            }
            return z > 6 && z <= 9 && Math.abs(x) <= 9 - z;
        }

        /** Der Rumpf: Stämme längs, darunter Querbalken, ringsum ein niedriger Rand. */
        private void hull() {
            for (int x = -3; x <= 3; x++) {
                for (int z = -7; z <= 9; z++) {
                    if (!raft(x, z)) {
                        continue;
                    }
                    this.b.set(x, -1, z, this.dark.log(Direction.Axis.Z));
                    boolean edge = !raft(x + 1, z) || !raft(x - 1, z) || !raft(x, z + 1) || !raft(x, z - 1);
                    if (edge && z > -3) {
                        this.b.set(x, 0, z, this.dark.fence().defaultBlockState());
                    }
                }
            }
            for (int z : new int[] {-6, -1, 4}) {
                for (int x = -4; x <= 4; x++) {
                    this.b.set(x, -2, z, this.dark.log(Direction.Axis.X));
                }
            }
            // die Bugspitze
            this.b.set(0, 0, 10, this.dark.log(Direction.Axis.Z));
            this.b.set(0, 1, 10, this.dark.fence().defaultBlockState());
            this.b.set(0, 2, 10, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        }

        /** Der Mast mit Rah und gestreiftem, leicht geblähtem Segel, oben ein Ausguck mit Laterne. */
        private void mast() {
            for (int y = 0; y <= 10; y++) {
                this.b.set(0, y, 1, this.dark.logY());
            }
            for (int x = -3; x <= 3; x++) {
                this.b.set(x, 8, 1, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            }
            for (int x = -3; x <= 3; x++) {
                for (int y = 3; y <= 7; y++) {
                    int z = Math.abs(x) <= 1 && y >= 4 && y <= 6 ? 3 : 2;
                    DyeColor color = y % 2 == 0 ? DyeColor.LIGHT_BLUE : DyeColor.WHITE;
                    this.b.set(x, y, z, Kit.s(Blocks.WOOL.pick(color)));
                }
            }
            this.b.set(0, 11, 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        }

        /** Die Kajüte am Heck: Wände aus Brettern, ein Dach aus Stufen; drinnen die Koje, die Truhe, ein Fass. */
        private void cabin() {
            int x0 = -2, x1 = 2, z0 = -7, z1 = -3;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                    for (int y = 0; y <= 2; y++) {
                        this.b.set(x, y, z, edge ? ((x == x0 || x == x1) && (z == z0 || z == z1) ? this.dark.logY() : Kit.s(Blocks.DARK_OAK_PLANKS))
                                : Kit.s(Blocks.AIR));
                    }
                    this.b.set(x, 3, z, VillageBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
                }
            }
            this.b.door(0, 0, z1, Blocks.DARK_OAK_DOOR, Direction.NORTH);
            Kit.window(this.b, x0, 1, -5, 1, Kit.s(Blocks.GLASS_PANE));
            Kit.window(this.b, x1, 1, -5, 1, Kit.s(Blocks.GLASS_PANE));
            this.b.bed(-1, 0, -4, Blocks.BED.pick(DyeColor.LIGHT_BLUE), Direction.NORTH);
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("star_raft"));
            this.b.set(1, 0, -4, Kit.s(Blocks.CARTOGRAPHY_TABLE));
            this.b.hangingLantern(0, 2, -5, Blocks.LANTERN);
            // das Ruder hinten
            this.b.set(0, -1, -8, this.dark.log(Direction.Axis.Z));
            this.b.set(0, 0, -8, this.dark.fence().defaultBlockState());
            this.b.set(0, -1, -9, this.dark.trapdoor().defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.SOUTH).setValue(TrapDoorBlock.OPEN, true));
            this.b.set(0, -2, -9, this.dark.trapdoor().defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.SOUTH).setValue(TrapDoorBlock.OPEN, true));
        }

        /** An Deck: Fässer, eine Kiste, Laternenpfosten, eine Angel-Ecke. */
        private void deck() {
            for (int[] c : new int[][] {{2, 0}, {2, -1}, {-2, 3}}) {
                Kit.barrel(this.b, c[0], 0, c[1], Direction.UP);
            }
            Kit.lootBarrel(this.b, -2, 0, -1, Kit.loot("star_raft_cargo"));
            Kit.barrel(this.b, 2, 1, 0, Direction.UP);
            for (int[] p : new int[][] {{3, 5}, {-3, 5}, {3, -2}, {-3, -2}}) {
                this.b.set(p[0], 0, p[1], this.dark.fence().defaultBlockState());
                this.b.set(p[0], 1, p[1], this.dark.fence().defaultBlockState());
                this.b.set(p[0], 2, p[1], Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            }
            Kit.chair(this.b, -1, 0, 6, this.dark, Direction.SOUTH);
            Kit.chair(this.b, 1, 0, 6, this.dark, Direction.SOUTH);
        }

        /** Unter dem Floß: Sternranken und zwei Ankersteine an Ketten. */
        private void below() {
            for (int x = -3; x <= 3; x++) {
                for (int z = -7; z <= 8; z++) {
                    if (!raft(x, z) || !this.b.chance(x, 41, z, 0.14f)) {
                        continue;
                    }
                    int len = 2 + (int) (this.b.noise(x, 42, z) * 4);
                    int top = this.b.get(x, -2, z).isAir() ? -2 : -3;
                    for (int i = 0; i < len; i++) {
                        this.b.set(x, top - i, z, i == len - 1 ? Kit.s(VoidBlocks.STAR_VINES.get()) : Kit.s(VoidBlocks.STAR_VINES_PLANT.get()));
                    }
                }
            }
            for (int[] a : new int[][] {{-4, 4}, {4, -6}}) {
                for (int y = -2; y >= -8; y--) {
                    this.b.set(a[0], y, a[1], y == -2 ? this.dark.log(Direction.Axis.X) : Kit.s(Blocks.IRON_CHAIN));
                }
                this.b.set(a[0], -9, a[1], Kit.s(VoidBlocks.VOID_CRYSTAL.get()));
                this.b.set(a[0], -10, a[1], Kit.s(VoidBlocks.POLISHED_VOID_STONE.base().get()));
            }
        }
    }
}
