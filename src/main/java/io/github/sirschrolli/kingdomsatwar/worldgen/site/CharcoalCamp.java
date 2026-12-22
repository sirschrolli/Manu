package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Köhlerei: Auf einer Lichtung im Wald haben Köhler ihren Meiler errichtet – einen rauchenden Hügel aus Erde und Rasen über
 * geschichtetem Holz, mit einem Steigbaum zur Esse –, daneben steht ein zweiter, erst halb aufgeschichteter; dazu eine offene Hütte mit
 * Satteldach, ein Holzstoß unter einem Schutzdach, ein Karren, Fässer, Baumstümpfe (seit 1.0 Beta 18 neu gebaut). Die Köhler sind fort; in
 * ihrer Truhe liegen noch Vorräte und Karten. Wer in der Hütte unter dem Heu gräbt, findet ihr Versteck.
 *
 * <p>Eigene Koordinaten: Mitte der Lichtung bei (0, 0, 0), y = 0 ist die Höhe direkt über dem Boden.
 */
final class CharcoalCamp {
    /** Die Hölzer nach der Gegend (Reihenfolge wie in den gespeicherten Daten). */
    private static final String[] WOODS = {"oak", "spruce", "birch", "dark_oak", "jungle", "acacia", "cherry", "mangrove"};
    /** Womit die Dächer geflickt sind. */
    private static final String[] PATCHES = {"spruce", "dark_oak", "oak", "spruce", "oak", "oak", "spruce", "spruce"};

    private CharcoalCamp() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        int[] span = terrain.span(x, z, 8, 4);
        if (terrain.water(x, z) || span[1] - span[0] > 3) {
            return Optional.empty();
        }
        int ground = terrain.ground(x, z);
        var biome = terrain.biome(x, ground, z);
        int wood = biome.is(BiomeTags.IS_TAIGA) || biome.is(Biomes.OLD_GROWTH_PINE_TAIGA) || biome.is(Biomes.WINDSWEPT_FOREST) ? 1
                : biome.is(Biomes.BIRCH_FOREST) || biome.is(Biomes.OLD_GROWTH_BIRCH_FOREST) ? 2
                : biome.is(Biomes.DARK_FOREST) || biome.is(Biomes.PALE_GARDEN) ? 3
                : biome.is(BiomeTags.IS_JUNGLE) ? 4
                : biome.is(BiomeTags.IS_SAVANNA) || biome.is(BiomeTags.IS_BADLANDS) ? 5
                : biome.is(Biomes.CHERRY_GROVE) ? 6
                : biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP) ? 7 : 0;
        Rotation rotation = Rotation.values()[Math.floorMod((int) (seed >>> 7), 4)];
        BlockPos origin = new BlockPos(x, ground + 1, z);
        BoundingBox box = new BoundingBox(x - 11, ground - 4, z - 11, x + 11, ground + 14, z + 11);
        return Optional.of(new Structure.GenerationStub(origin,
                builder -> builder.addPiece(new SitePiece(SiteKind.CHARCOAL_CAMP, 0, origin, rotation, seed, new int[] {wood}, box))));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        int wood = Math.clamp(piece.data(0), 0, WOODS.length - 1);
        new Camp(b, Kit.Wood.vanilla(WOODS[wood], false), Kit.Wood.vanilla(PATCHES[wood], false)).build();
    }

    private static final class Camp {
        private final VillageBuilder b;
        private final Kit.Wood wood;
        private final Zier.Dach roof;

        Camp(VillageBuilder b, Kit.Wood wood, Kit.Wood patch) {
            this.b = b;
            this.wood = wood;
            this.roof = Zier.Dach.holz(patch, wood, 0.3f, wood);
        }

        void build() {
            this.clearing();
            this.kiln(-3, -2);
            this.stack(5, -5);
            Lager.holzstoss(this.b, -6, 0, 5, Direction.EAST, 4, this.wood, true);
            this.shelter();
            this.cart();
            for (int[] p : new int[][] {{8, 0}, {-8, 2}, {1, -8}, {-5, -7}, {8, -2}, {6, 7}, {-9, -1}}) {
                Lager.stumpf(this.b, p[0], p[1], this.wood);
            }
            Zier.weg(this.b, 1.8, Zier.trampelpfad(), 3, 1, 1, 3, 1, 10);
            Zier.weg(this.b, 1.6, Zier.trampelpfad(), 1, 2, -2, 4, -5, 4);
            Zier.kraut(this.b, 6.0, 11.0, 0.34f, 21, (x, z) -> x >= 1 && x <= 7 && z >= 0 && z <= 7 || x >= -7 && x <= -1 && z >= 3 && z <= 8,
                    Blocks.SHORT_GRASS, Blocks.FERN, Blocks.LEAF_LITTER, Blocks.SHORT_GRASS, Blocks.BUSH, Blocks.BROWN_MUSHROOM);
        }

        /** Die Lichtung: Bäume und Büsche fort, der Boden festgetreten (Gras, Nadelstreu, um den Meiler Erde, Asche und Kohlenstaub). */
        void clearing() {
            for (int x = -10; x <= 10; x++) {
                for (int z = -10; z <= 10; z++) {
                    double r = Math.sqrt(x * x + z * z);
                    if (r > 9.5 || !this.b.here(x, 0, z)) {
                        continue;
                    }
                    for (int y = 0; y <= 13; y++) {
                        BlockState s = this.b.get(x, y, z);
                        if (!s.isAir() && !s.is(net.minecraft.tags.BlockTags.SNOW)) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                    }
                    for (int y = -1; y >= -4; y--) {
                        if (this.b.get(x, y, z).isSolidRender() && y < -1) {
                            break;
                        }
                        this.b.set(x, y, z, Blocks.DIRT.defaultBlockState());
                    }
                    double kiln = Math.sqrt((x + 3) * (x + 3) + (z + 2) * (z + 2));
                    float f = Zier.fleck(this.b, x, 0, z, 2.8, 23);
                    this.b.set(x, -1, z, Kit.s(kiln < 5.6 ? f < 0.3f ? Blocks.TUFF : f < 0.6f ? Blocks.COARSE_DIRT : Blocks.PACKED_MUD
                            : r < 6.5 && f < 0.34f ? Blocks.COARSE_DIRT : f < 0.5f ? Blocks.PODZOL : Blocks.GRASS_BLOCK));
                }
            }
        }

        /**
         * Der Meiler: eine Kuppel aus Erde und Rasen über Scheiten, am Fuß ein Kranz aus Steinen und vier Luftlöcher, in denen man die Scheite
         * sieht; oben die Esse mit dem Rauchfeuer, von Süden ein Steigbaum hinauf.
         */
        void kiln(int cx, int cz) {
            double[] radius = {4.4, 3.8, 2.9, 1.8};
            Zier.Stoff skin = Zier.mischung(25, Blocks.COARSE_DIRT, Zier.teil(Blocks.PACKED_MUD, 0.28f), Zier.teil(Blocks.PODZOL, 0.22f),
                    Zier.teil(Blocks.ROOTED_DIRT, 0.2f));
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    double d = Math.sqrt(x * x + z * z) + (this.b.noise(cx + x, 26, cz + z) - 0.5) * 0.5;
                    for (int y = 0; y <= 3; y++) {
                        if (d <= radius[y]) {
                            this.b.set(cx + x, y, cz + z, d > radius[y] - 1.3 || y == 3 ? skin.at(this.b, cx + x, y, cz + z) : this.wood.logY());
                        }
                    }
                    if (d > 4.4 && d <= 5.2 && this.b.chance(cx + x, 27, cz + z, 0.6f)) {
                        this.b.set(cx + x, 0, cz + z, VillageBuilder.slab(this.b.chance(cx + x, 28, cz + z, 0.4f) ? Blocks.MOSSY_COBBLESTONE_SLAB
                                : Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM));
                    }
                }
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int k = 3; k <= 4; k++) {
                    this.b.set(cx + d.getStepX() * k, 0, cz + d.getStepZ() * k, this.wood.log(d.getAxis()));
                }
            }
            for (int k = 0; k <= 2; k++) {
                this.b.set(cx, k, cz + 5 - k, this.wood.stair(Direction.NORTH, Half.BOTTOM));
            }
            this.b.set(cx, 3, cz, Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.SIGNAL_FIRE, true));
            this.b.set(cx, 2, cz, Blocks.HAY_BLOCK);
        }

        /** Der nächste Meiler: die Scheite stehen schon im Kegel um den Quandelpfahl, die Erde fehlt noch. */
        void stack(int cx, int cz) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    int h = d < 0.5 ? 4 : d < 1.5 ? 3 : d < 2.1 ? 2 : d < 2.6 ? 1 : 0;
                    if (h == 2 && x > 0) {
                        h = 1;      // hier fehlen noch Scheite
                    }
                    for (int y = 0; y < h; y++) {
                        this.b.set(cx + x, y, cz + z, this.wood.logY());
                    }
                }
            }
            this.b.set(cx, 4, cz, this.wood.fence());
            for (int[] p : new int[][] {{3, 1}, {3, 2}, {-3, 2}}) {
                this.b.set(cx + p[0], 0, cz + p[1], this.wood.log(p[1] == 1 ? Direction.Axis.X : Direction.Axis.Z));
            }
        }

        /** Die Hütte: vier Pfosten, ein Satteldach mit Überstand, hinten und seitlich halbhohe Bretterwände; Heulager, Fass, Truhe – darunter das Versteck. */
        void shelter() {
            int x0 = 2;
            int z0 = 2;
            int x1 = x0 + 4;
            int z1 = z0 + 3;
            for (int[] c : new int[][] {{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}}) {
                for (int y = 0; y <= 2; y++) {
                    this.b.set(c[0], y, c[1], this.wood.logY());
                }
            }
            for (int x = x0; x <= x1; x++) {
                this.b.set(x, 3, z0, this.wood.log(Direction.Axis.X));
                this.b.set(x, 3, z1, this.wood.log(Direction.Axis.X));
            }
            Zier.sattel(this.b, false, z0, z1, x0, x1, 4, this.roof, 1, Zier.rein(this.wood.planks()));
            for (int x = x0 + 1; x < x1; x++) {
                this.b.set(x, 0, z0, this.wood.planks());
                this.b.set(x, 1, z0, x == x0 + 3 ? Kit.s(Blocks.AIR) : this.wood.slab(SlabType.BOTTOM));
            }
            for (int z = z0 + 1; z < z1; z++) {
                this.b.set(x1, 0, z, this.wood.planks());
                this.b.set(x1, 1, z, this.wood.slab(SlabType.BOTTOM));
            }
            // Kopfbänder an der offenen Seite
            this.b.set(x0 + 1, 2, z1, this.wood.stair(Direction.WEST, Half.TOP));
            this.b.set(x1 - 1, 2, z1, this.wood.stair(Direction.EAST, Half.TOP));
            this.b.set(x0 + 1, 0, z0 + 1, Blocks.HAY_BLOCK);
            this.b.set(x0 + 2, 0, z0 + 1, Blocks.HAY_BLOCK);
            this.b.set(x0 + 3, 0, z0, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            this.b.set(x0 + 3, 1, z0, Blocks.LANTERN.defaultBlockState());
            this.b.chest(x0 + 1, 0, z0 + 2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH),
                    ModLootTables.SITE_CHARCOAL_CAMP);
            this.b.set(x0 + 3, 0, z0 + 1, Blocks.COAL_BLOCK);
            // das Versteck: eine Truhe zwei Blöcke unter dem Heulager
            this.b.chest(x0 + 2, -3, z0 + 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH),
                    ModLootTables.SITE_CHARCOAL_CAMP_SECRET);
            this.b.set(x0 + 2, -2, z0 + 1, Blocks.COARSE_DIRT.defaultBlockState());
        }

        /** Der Karren am Weg, beladen mit Kohle und einem Fass; daneben ein Sack (Heu) und liegende Stämme. */
        void cart() {
            Lager.karren(this.b, -1, 0, 8, Direction.WEST, this.wood);
            this.b.set(-1, 2, 7, Blocks.COAL_BLOCK);
            this.b.set(0, 2, 7, Blocks.COAL_BLOCK);
            this.b.set(0, 2, 8, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            for (int x = 3; x <= 6; x++) {
                this.b.set(x, 0, -1, this.wood.log(Direction.Axis.X));
            }
            this.b.set(4, 1, -1, this.wood.log(Direction.Axis.X));
            this.b.set(5, 1, -1, this.wood.log(Direction.Axis.X).setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        }
    }
}
