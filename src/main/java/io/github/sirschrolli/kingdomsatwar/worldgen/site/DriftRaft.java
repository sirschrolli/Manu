package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.SeaWoods;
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
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Treibgutfloß (seit 2.0): ein Floß aus zusammengebundenen Stämmen, das auf dem offenen Urmeer treibt – das Lager eines
 * Schiffbrüchigen. Ein Mast mit geflicktem Segel, ein kleines Zelt mit Schlafplatz, eine Feuerstelle auf Steinen, Fässer
 * und eine Truhe mit allem, was er retten konnte. Rundherum schwimmt Treibgut: Stämme, Fässer, eine Kiste. Haie kreisen.
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste Block über dem Wasser (der Wasserspiegel liegt auf y = -1).
 */
final class DriftRaft {
    static final BlockPos CHEST = new BlockPos(2, 0, -1);

    private DriftRaft() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.DRIFT_RAFT, "treibgutfloss", "Drift Raft", "Treibgutfloß", 3, Wonders.Ground.WATER, false,
                DriftRaft::plan, DriftRaft::build, origin -> piece(origin, Rotation.NONE, 0x8A61L),
                new double[][] {Wonders.view(-11, 6, 10, 0, 0, 0), Wonders.view(7, 3, -9, 0, 1, 0), Wonders.view(4.5, 1.8, -0.5, -2, 0.5, -3),
                        Wonders.view(4, -6, 7, 0, -1, 0), Wonders.view(0.5, 8, -13, 0, 1, 1)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos water = Kit.openWater(context, terrain, 12, 8);
        return water == null ? Optional.empty() : Kit.stub(piece(water, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.DRIFT_RAFT, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -13, -12, -13, 13, 10, 13));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Raft(b).build();
    }

    private static final class Raft {
        private final VillageBuilder b;
        private final Kit.Wood drift = Kit.Wood.sea(SeaWoods.KELP, Kit.spruce());

        Raft(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.deck();
            this.mast();
            this.tent();
            this.camp();
            this.flotsam();
            Kit.mob(this.b, ModEntities.SHARK.get(), 8, -4, -3, Direction.SOUTH);
            Kit.mob(this.b, ModEntities.SHARK.get(), -7, -5, 5, Direction.NORTH);
        }

        private BlockState log(Direction.Axis axis, int x, int z) {
            BlockState state = this.b.chance(x, 3, z, 0.35f) ? Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState() : Blocks.SPRUCE_LOG.defaultBlockState();
            return state.setValue(RotatedPillarBlock.AXIS, axis);
        }

        /** Das Floß: Stämme längs, an den Enden quer gebunden; an den Rändern fehlt hier und da einer. */
        private void deck() {
            for (int x = -3; x <= 3; x++) {
                for (int z = -4; z <= 4; z++) {
                    boolean ragged = (Math.abs(x) == 3 && (z == 4 || z == -4 || this.b.chance(x, 4, z, 0.15f)));
                    if (!ragged) {
                        this.b.set(x, -1, z, this.log(Direction.Axis.Z, x, z));
                    }
                }
            }
            for (int z : new int[] {-5, 5}) {
                for (int x = -3; x <= 3; x++) {
                    if (!(z == 5 && x == 3)) {
                        this.b.set(x, -1, z, this.log(Direction.Axis.X, x, z));
                    }
                }
            }
            // Taue: Zaunstücke als Bündel an den Ecken
            this.b.set(-3, 0, -5, this.drift.fence().defaultBlockState());
            this.b.set(3, 0, -5, this.drift.fence().defaultBlockState());
            this.b.set(-3, 0, 5, this.drift.fence().defaultBlockState());
        }

        /** Der Mast mit Rah und einem geflickten Segel, oben ein Wimpel. */
        private void mast() {
            for (int y = 0; y <= 6; y++) {
                this.b.set(0, y, 1, Kit.s(Blocks.SPRUCE_FENCE));
            }
            for (int x = -2; x <= 2; x++) {
                this.b.set(x, 5, 2, Kit.s(Blocks.SPRUCE_FENCE));
            }
            this.b.set(0, 5, 1, Kit.s(Blocks.SPRUCE_LOG));
            for (int x = -2; x <= 2; x++) {
                for (int y = 2; y <= 4; y++) {
                    boolean patch = x == 1 && y == 3 || x == -2 && y == 4;
                    boolean torn = x == 2 && y == 2;
                    if (!torn) {
                        this.b.set(x, y, 2, Kit.s(Blocks.WOOL.pick(patch ? DyeColor.LIGHT_GRAY : DyeColor.WHITE)));
                    }
                }
            }
            this.b.set(0, 7, 1, Kit.s(Blocks.WOOL.pick(DyeColor.RED)));
        }

        /** Das Zelt im Heck: zwei Wände aus Wolle, ein First darüber, hinten zu, drinnen ein Schlafplatz (mit Luft über dem Bett). */
        private void tent() {
            for (int z = -4; z <= -2; z++) {
                for (int y = 0; y <= 1; y++) {
                    this.b.set(-3, y, z, Kit.s(Blocks.WOOL.pick(DyeColor.BROWN)));
                    this.b.set(-1, y, z, Kit.s(Blocks.WOOL.pick(DyeColor.BROWN)));
                }
                this.b.set(-2, 2, z, Kit.s(Blocks.WOOL.pick(DyeColor.BROWN)));
                this.b.set(-3, 2, z, Kit.s(Blocks.CARPET.pick(DyeColor.BROWN)));
                this.b.set(-1, 2, z, Kit.s(Blocks.CARPET.pick(DyeColor.BROWN)));
            }
            this.b.set(-2, 0, -5, Kit.s(Blocks.WOOL.pick(DyeColor.BROWN)));
            this.b.set(-2, 1, -5, Kit.s(Blocks.WOOL.pick(DyeColor.BROWN)));
            this.b.bed(-2, 0, -3, Blocks.BED.pick(DyeColor.BROWN), Direction.NORTH);
            this.b.set(-2, 0, -2, Kit.s(Blocks.CARPET.pick(DyeColor.WHITE)));
        }

        /** Die Feuerstelle auf Steinen, Fässer, die Truhe, ein Laternenpfosten am Bug. */
        private void camp() {
            this.b.set(2, -1, -3, Kit.s(Blocks.COBBLESTONE));
            Kit.campfire(this.b, 2, 0, -3, Blocks.CAMPFIRE, true);
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.WEST, Kit.loot("drift_raft"));
            Kit.barrel(this.b, 2, 0, -4, Direction.UP);
            Kit.barrel(this.b, 2, 0, 3, Direction.UP);
            Kit.barrel(this.b, 2, 1, 3, Direction.NORTH);
            this.b.set(-2, 0, 4, this.drift.fence().defaultBlockState());
            this.b.set(-2, 1, 4, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            this.b.set(1, 0, -4, Kit.s(Blocks.COMPOSTER));
        }

        /** Treibgut ringsum: Stämme, Fässer, eine Kiste mit Beute. */
        private void flotsam() {
            int[][] logs = {{-7, 0, 1}, {-8, 1, 1}, {6, 6, 0}, {7, 6, 0}, {5, -8, 1}};
            for (int[] l : logs) {
                this.b.set(l[0], -1, l[1], this.log(l[2] == 1 ? Direction.Axis.Z : Direction.Axis.X, l[0], l[1]));
            }
            this.b.set(-6, -1, -6, Kit.s(Blocks.BARREL));
            this.b.set(9, -1, 2, Kit.s(Blocks.BARREL));
            Kit.lootBarrel(this.b, -9, -1, -2, Kit.loot("drift_raft_crate"));
        }
    }
}
