package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Seepavillon (seit 2.0): auf einer gemauerten Insel mitten in einem Mondsee ein offener Pavillon – acht schlanke Säulen
 * aus Mondsteinziegeln tragen ein Dach aus blühendem Glimmerlaub, unter dem ein Leuchter hängt. In der Mitte ein kleines
 * Becken mit Mondlilien, ringsum Bänke; hier treffen sich die Feen bei Mondschein. Ein Steg führt zu einem Boot, auf dem
 * See schwimmen Mondlilien.
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste Block über dem Wasser (der Spiegel liegt auf y = -1); der Steg zeigt nach Süden.
 */
final class LakePavilion {
    static final double ISLE = 6.5;
    static final BlockPos CHEST = new BlockPos(-2, 0, -3);

    private LakePavilion() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.LAKE_PAVILION, "seepavillon", "Lake Pavilion", "Seepavillon", 3, Wonders.Ground.WATER, false,
                LakePavilion::plan, LakePavilion::build, origin -> piece(origin, Rotation.NONE, 0x9A21L),
                new double[][] {Wonders.view(-13, 7, 12, 0, 3, 0), Wonders.view(11, 3, -11, 0, 2, 0), Wonders.view(1.5, 1.6, 2.5, -2, 0.5, -3),
                        Wonders.view(0.5, 1.6, 16, 0, 2.5, 0), Wonders.view(8, 15, 9, 0, 6, 0)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos water = Kit.openWater(context, terrain, 9, 2);
        return water == null ? Optional.empty() : Kit.stub(piece(water, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.LAKE_PAVILION, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -15, -32, -15, 15, 14, 19));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Pavilion(b).build();
    }

    private static final class Pavilion {
        private final VillageBuilder b;
        private final Kit.Wood glimmer = Kit.Wood.mod("glimmerwood", Kit.oak());

        Pavilion(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.isle();
            this.pillars();
            this.roof();
            this.inside();
            this.pier();
            this.lilies();
            Kit.mob(this.b, ModEntities.FAIRY.get(), 2, 0, 1, Direction.WEST);
            Kit.mob(this.b, ModEntities.FAIRY.get(), -4, 2, 6, Direction.NORTH);
        }

        /** Füllt eine Säule von y = top abwärts bis auf den Grund des Sees mit Feenstein. */
        private void foundation(int x, int z, int top) {
            for (int y = top; y >= -30; y--) {
                if (y < top && VillageBuilder.isSolidGround(this.b.get(x, y, z))) {
                    break;
                }
                this.b.set(x, y, z, Kit.s(FaeBlocks.FAESTONE.base().get()));
            }
        }

        /** Die Insel: ein Rund aus Feensteinziegeln mit einem Rand aus Mondstein, gegründet bis auf den Seegrund. */
        private void isle() {
            int R = (int) Math.ceil(ISLE);
            for (int x = -R; x <= R; x++) {
                for (int z = -R; z <= R; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > ISLE) {
                        continue;
                    }
                    this.foundation(x, z, -2);
                    BlockState top = d > ISLE - 1.2 ? Kit.s(FaeBlocks.MOONSTONE_BRICKS.base().get())
                            : this.b.chance(x, 3, z, 0.2f) ? Kit.s(FaeBlocks.MOSSY_FAESTONE_BRICKS.get()) : Kit.s(FaeBlocks.FAESTONE_BRICKS.base().get());
                    this.b.set(x, -1, z, top);
                    for (int y = 0; y <= 12; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                }
            }
            // das Becken in der Mitte
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    this.b.set(x, -1, z, Kit.s(Blocks.WATER));
                }
            }
            this.b.set(1, 0, 0, Kit.s(FaeBlocks.MOON_LILY.get()));
            this.b.set(-1, 0, -1, Kit.s(FaeBlocks.MOON_LILY.get()));
        }

        /** Acht schlanke Säulen aus Mondsteinmauer mit gemeißelten Kapitellen. */
        private void pillars() {
            for (int i = 0; i < 8; i++) {
                double a = Math.PI / 4 * i + Math.PI / 8;
                int x = (int) Math.round(Math.cos(a) * 4.6);
                int z = (int) Math.round(Math.sin(a) * 4.6);
                BlockState wall = FaeBlocks.MOONSTONE_BRICKS.wall() != null ? Kit.s(FaeBlocks.MOONSTONE_BRICKS.wall().get())
                        : Kit.s(FaeBlocks.MOONSTONE_BRICKS.base().get());
                for (int y = 0; y <= 3; y++) {
                    this.b.set(x, y, z, y == 0 ? Kit.s(FaeBlocks.MOONSTONE_BRICKS.base().get()) : wall);
                }
                this.b.set(x, 4, z, Kit.s(FaeBlocks.CHISELED_MOONSTONE.get()));
            }
        }

        /** Das Dach: ein Kegel aus Rosenglimmerlaub mit einem Rand aus Stufen, oben eine Spitze mit Laterne; innen ein Leuchter. */
        private void roof() {
            BlockState leaves = FaeBlocks.ROSE_GLIMMER_LEAVES.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            Kit.cone(this.b, 0, 0, 6.0, 5, 5, leaves, Kit.s(FaeBlocks.CHISELED_MOONSTONE.get()));
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > 4.0 && d <= 5.2) {
                        this.b.set(x, 5, z, VillageBuilder.slab(this.glimmer.slab(), SlabType.BOTTOM));
                    }
                }
            }
            this.b.set(0, 11, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            this.b.hangingLantern(0, 5, 0, Blocks.SOUL_LANTERN);
            for (int[] p : new int[][] {{3, 0}, {-3, 0}, {0, 3}, {0, -3}}) {
                this.b.hangingLantern(p[0], 3, p[1], Blocks.LANTERN);      // an einer kurzen Kette aus dem Laubdach
            }
        }

        /** Bänke im Rund, die Truhe der Feen, ein Lesepult, Blumen in Töpfen. */
        private void inside() {
            Kit.chair(this.b, 3, 0, 1, this.glimmer, Direction.WEST);
            Kit.chair(this.b, 3, 0, -1, this.glimmer, Direction.WEST);
            Kit.chair(this.b, -3, 0, 1, this.glimmer, Direction.EAST);
            Kit.chair(this.b, -3, 0, -1, this.glimmer, Direction.EAST);
            Kit.chair(this.b, 1, 0, -3, this.glimmer, Direction.SOUTH);
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("lake_pavilion"));
            Kit.facing(this.b, 2, 0, -3, Blocks.LECTERN, Direction.SOUTH);
            this.b.set(-2, 0, 3, Kit.s(Blocks.POTTED_ALLIUM));
            this.b.set(2, 0, 3, Kit.s(FaeBlocks.POTTED_GLIMMERWOOD_SAPLING.get()));
        }

        /** Der Steg nach Süden mit Laternenpfosten, am Ende ein Boot. */
        private void pier() {
            for (int z = 6; z <= 17; z++) {
                for (int x = -1; x <= 1; x++) {
                    if (Math.sqrt(x * x + z * z) <= ISLE - 0.5) {
                        continue;
                    }
                    this.b.set(x, -1, z, VillageBuilder.slab(this.glimmer.slab(), SlabType.TOP));
                }
                if (z % 4 == 1 && z >= 9) {
                    for (int x : new int[] {-2, 2}) {
                        this.foundation(x, z, -1);
                        this.b.set(x, 0, z, this.glimmer.fence().defaultBlockState());
                        this.b.set(x, 1, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
                    }
                }
            }
            for (int z = 13; z <= 17; z++) {
                int half = z == 13 || z == 17 ? 0 : 1;
                for (int x = 4 - half; x <= 4 + half; x++) {
                    this.b.set(x, -2, z, this.glimmer.planks().defaultBlockState());
                    this.b.set(x, -1, z, half == 0 || Math.abs(x - 4) == half ? VillageBuilder.slab(this.glimmer.slab(), SlabType.BOTTOM) : Kit.s(Blocks.AIR));
                }
            }
            this.b.set(4, -1, 15, Kit.s(Blocks.LANTERN));
        }

        /** Mondlilien auf dem See rings um die Insel. */
        private void lilies() {
            for (int x = -14; x <= 14; x++) {
                for (int z = -14; z <= 18; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d < ISLE + 1 || Math.abs(x) <= 5 && z >= 6 || !this.b.chance(x, 60, z, 0.07f)) {
                        continue;
                    }
                    if (this.b.get(x, -1, z).is(Blocks.WATER) && this.b.get(x, 0, z).isAir()) {
                        this.b.set(x, 0, z, Kit.s(FaeBlocks.MOON_LILY.get()));
                    }
                }
            }
        }
    }
}
