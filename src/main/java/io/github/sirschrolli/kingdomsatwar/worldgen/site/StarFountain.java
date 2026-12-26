package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Sternbrunnen (seit 2.0): ein runder Platz aus Marmor und poliertem Leerenstein, in der Mitte ein Brunnen in drei
 * Schalen, auf dessen Spitze ein Leerenkristall wie ein Stern leuchtet. Ringsum ein Kranz aus Astralsäulen, manche
 * gestürzt, zwei noch mit ihrem Gebälk, von dem Sternranken hängen; Bänke, Beete mit Leerenblüten. Auf dem Grund der
 * untersten Schale liegt eine Truhe voller Münzen – ein Wunschbrunnen. Zerrlinge streifen umher.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Platz (Fußboden y = -1); der Brunnen steht bei (0, 0, 0).
 */
final class StarFountain {
    static final BlockPos CHEST = new BlockPos(3, -1, 0);
    static final double PAD = 13.5;
    /** Der Kranz der Säulen. */
    static final double RING = 9.0;

    private StarFountain() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.STAR_FOUNTAIN, "sternbrunnen", "Star Fountain", "Sternbrunnen", 3, Wonders.Ground.LAND, false,
                StarFountain::plan, StarFountain::build, origin -> piece(origin, Rotation.NONE, 0x6A51L),
                new double[][] {Wonders.view(-14, 9, 14, 0, 2, 0), Wonders.view(6, 2.5, 6, 0, 3, 0), Wonders.view(3.5, 1.6, 3.5, 3, -0.5, 0),
                        Wonders.view(-11, 2, -2, -8, 4, -5), Wonders.view(13, 5, -10, 0, 1, 0)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 11, 4);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        return new SitePiece(SiteKind.STAR_FOUNTAIN, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, -6, -r, r, 12, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Fountain(b).build();
    }

    private static final class Fountain {
        private final VillageBuilder b;

        Fountain(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            BlockState ground = Zier.boden(this.b, 24);
            BlockState surface = ground.isAir() ? Kit.s(VoidBlocks.VOID_MOSS.get()) : ground;
            Kit.pad(this.b, PAD, surface, Kit.s(VoidBlocks.VOID_STONE.base().get()), 10);
            this.plaza();
            this.fountain();
            this.colonnade();
            this.benches();
            Kit.mob(this.b, ModEntities.DISTORTLING.get(), -6, 0, 6, Direction.EAST);
            Kit.mob(this.b, ModEntities.DISTORTLING.get(), 7, 0, -5, Direction.WEST);
            Kit.mob(this.b, ModEntities.STAR_RAY.get(), 0, 9, 5, Direction.SOUTH);
        }

        private BlockState marble() {
            return Kit.s(VoidBlocks.ASTRAL_MARBLE_BRICKS.base().get());
        }

        private BlockState pillar() {
            return VoidBlocks.ASTRAL_PILLAR.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        }

        /** Der Platz: Ringe aus Marmor und poliertem Leerenstein, zum Rand hin von Moos und Sternenstaub überwachsen. */
        private void plaza() {
            for (int x = -12; x <= 12; x++) {
                for (int z = -12; z <= 12; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > 11.5) {
                        continue;
                    }
                    int ring = (int) Math.floor(d);
                    BlockState state = ring % 3 == 0 ? this.marble() : Kit.s(VoidBlocks.POLISHED_VOID_STONE.base().get());
                    if (d > 7 && Kit.smooth(this.b, x, z, 2.5, 51) > 0.6 + (11.5 - d) * 0.05) {
                        continue;
                    }
                    this.b.set(x, -1, z, state);
                }
            }
        }

        /** Der Brunnen: drei Schalen übereinander, Säulen dazwischen, oben der Stern aus Leerenkristall, unten die Truhe. */
        private void fountain() {
            this.basin(0, 4.5);
            for (int y = 0; y <= 2; y++) {
                this.b.set(0, y, 0, this.pillar());
            }
            this.bowl(3, 2.3);
            for (int y = 3; y <= 5; y++) {
                this.b.set(0, y, 0, this.pillar());
            }
            this.bowl(6, 1.2);
            this.b.set(0, 6, 0, Kit.s(VoidBlocks.CHISELED_ASTRAL_MARBLE.get()));
            this.b.set(0, 7, 0, Kit.s(VoidBlocks.VOID_CRYSTAL.get()));
            this.b.set(0, 8, 0, Kit.s(VoidBlocks.VOID_CRYSTAL_CLUSTER.get()));
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                // die Drusen stehen auf vollen Steinen des Schalenrands (auf einer halben Stufe hielten sie nicht)
                this.b.set(d[0], 6, d[1], VillageBuilder.slab(VoidBlocks.ASTRAL_MARBLE_BRICKS.slab().get(), SlabType.DOUBLE));
                this.b.set(d[0], 7, d[1], Kit.s(VoidBlocks.VOID_CRYSTAL_CLUSTER.get()));
            }
            // der Wunschbrunnen: die Truhe im Grund der untersten Schale
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.WEST, Kit.loot("star_fountain"));
        }

        /** Eine runde Schale: ein Rand aus Marmor auf Höhe y, innen Wasser, der Boden darunter. */
        private void basin(int y, double r) {
            int R = (int) Math.ceil(r) + 1;
            for (int x = -R; x <= R; x++) {
                for (int z = -R; z <= R; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > r + 0.5) {
                        continue;
                    }
                    this.b.set(x, y - 1, z, y == 0 ? Kit.s(VoidBlocks.POLISHED_VOID_STONE.base().get()) : this.marble());
                    if (d > r - 0.5) {
                        this.b.set(x, y, z, this.marble());
                    } else {
                        this.b.set(x, y, z, Kit.s(Blocks.WATER));
                    }
                }
            }
            if (y > 0) {
                // die Unterseite der Schale verjüngt sich zur Säule hin
                for (int x = -R; x <= R; x++) {
                    for (int z = -R; z <= R; z++) {
                        double d = Math.sqrt(x * x + z * z);
                        if (d <= r - 0.8 && d > 0.5) {
                            this.b.set(x, y - 2, z, VillageBuilder.slab(VoidBlocks.ASTRAL_MARBLE_BRICKS.slab().get(), SlabType.TOP));
                        }
                    }
                }
            }
        }

        /**
         * Eine obere Schale: ein flacher Boden auf der Säule, unten zur Säule hin verjüngt, ein niedriger Rand aus Stufen –
         * das Wasser steht über den Rand, als liefe es gleich über.
         */
        private void bowl(int y, double r) {
            int R = (int) Math.ceil(r) + 1;
            for (int x = -R; x <= R; x++) {
                for (int z = -R; z <= R; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > r + 0.5) {
                        continue;
                    }
                    this.b.set(x, y - 1, z, d > r - 0.5 ? VillageBuilder.slab(VoidBlocks.ASTRAL_MARBLE_BRICKS.slab().get(), SlabType.TOP) : this.marble());
                    this.b.set(x, y, z, d > r - 0.5 ? VillageBuilder.slab(VoidBlocks.ASTRAL_MARBLE_BRICKS.slab().get(), SlabType.BOTTOM) : Kit.s(Blocks.WATER));
                    if (d <= r - 0.5 && d > 0.5 && d <= r - 1.2) {
                        this.b.set(x, y - 2, z, VillageBuilder.stairs(VoidBlocks.ASTRAL_MARBLE_BRICKS.stairs().get(), outward(x, z), Half.TOP));
                    }
                }
            }
        }

        private static Direction outward(int x, int z) {
            if (Math.abs(x) >= Math.abs(z)) {
                return x >= 0 ? Direction.WEST : Direction.EAST;
            }
            return z >= 0 ? Direction.NORTH : Direction.SOUTH;
        }

        /** Der Säulenkranz: zwölf Säulen, einige gestürzt; zwei Paare tragen noch ein Gebälk, von dem Sternranken hängen. */
        private void colonnade() {
            for (int i = 0; i < 12; i++) {
                double a = Math.toRadians(i * 30.0 + 15.0);
                int x = (int) Math.round(RING * Math.sin(a));
                int z = (int) Math.round(RING * Math.cos(a));
                int height = i % 4 == 3 ? 1 + i % 3 : 6;
                this.b.set(x, -1, z, Kit.s(VoidBlocks.CHISELED_ASTRAL_MARBLE.get()));
                for (int y = 0; y < height; y++) {
                    this.b.set(x, y, z, y == 0 ? Kit.s(VoidBlocks.CHISELED_ASTRAL_MARBLE.get()) : this.pillar());
                }
                if (height < 6) {
                    // die gestürzte Säule liegt daneben
                    int dx = Integer.signum(x);
                    int dz = Integer.signum(z);
                    for (int k = 1; k <= 3; k++) {
                        this.b.set(x + dx * k, 0, z + dz * (k > 1 ? 1 : 0), VoidBlocks.ASTRAL_PILLAR.get().defaultBlockState()
                                .setValue(RotatedPillarBlock.AXIS, Math.abs(dx) >= Math.abs(dz) ? Direction.Axis.X : Direction.Axis.Z));
                    }
                } else {
                    this.b.set(x, height, z, Kit.s(VoidBlocks.CHISELED_ASTRAL_MARBLE.get()));
                }
            }
            // zwei Gebälke über benachbarten Säulen
            for (int pair : new int[] {0, 5}) {
                double a0 = Math.toRadians(pair * 30.0 + 15.0);
                double a1 = Math.toRadians((pair + 1) * 30.0 + 15.0);
                int x0 = (int) Math.round(RING * Math.sin(a0));
                int z0 = (int) Math.round(RING * Math.cos(a0));
                int x1 = (int) Math.round(RING * Math.sin(a1));
                int z1 = (int) Math.round(RING * Math.cos(a1));
                int n = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0));
                for (int k = 0; k <= n; k++) {
                    int x = x0 + (int) Math.round((x1 - x0) * (double) k / n);
                    int z = z0 + (int) Math.round((z1 - z0) * (double) k / n);
                    this.b.set(x, 7, z, this.marble());
                    if (k > 0 && k < n) {
                        int len = 2 + k % 3;
                        for (int j = 1; j <= len; j++) {
                            this.b.set(x, 7 - j, z, j == len ? Kit.s(VoidBlocks.STAR_VINES.get()) : Kit.s(VoidBlocks.STAR_VINES_PLANT.get()));
                        }
                    }
                }
            }
        }

        /** Bänke um den Brunnen, Beete mit Leerenblüten, Laternen auf Sockeln. */
        private void benches() {
            for (int[] s : new int[][] {{6, 0}, {-6, 0}, {0, 6}, {0, -6}}) {
                int dx = Integer.signum(s[0]);
                int dz = Integer.signum(s[1]);
                Direction face = dx > 0 ? Direction.WEST : dx < 0 ? Direction.EAST : dz > 0 ? Direction.NORTH : Direction.SOUTH;
                for (int k = -1; k <= 1; k++) {
                    int x = s[0] + (dx == 0 ? k : 0);
                    int z = s[1] + (dz == 0 ? k : 0);
                    this.b.set(x, 0, z, VillageBuilder.stairs(VoidBlocks.ASTRAL_MARBLE_BRICKS.stairs().get(), face.getOpposite(), Half.BOTTOM));
                }
            }
            for (int[] p : new int[][] {{5, 5}, {-5, 5}, {5, -5}, {-5, -5}}) {
                this.b.set(p[0], 0, p[1], Kit.s(VoidBlocks.CHISELED_ASTRAL_MARBLE.get()));
                this.b.set(p[0], 1, p[1], Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
                for (int[] d : new int[][] {{1, 0}, {0, 1}, {-1, 0}, {0, -1}}) {
                    int x = p[0] + d[0];
                    int z = p[1] + d[1];
                    if (Math.abs(x) + Math.abs(z) > 10) {
                        continue;
                    }
                    this.b.set(x, -1, z, Kit.s(VoidBlocks.VOID_MOSS.get()));
                    Kit.plant(this.b, x, 0, z, Kit.s(VoidBlocks.VOID_BLOOM.get()));
                }
            }
        }
    }
}
