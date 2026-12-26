package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SpeleothemThickness;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Kristallgrotte (seit 2.0): eine weite Höhle tief im Fels, deren Wände ein Geode gleichen – außen dunkler Basalt, darin
 * Calcit, innen Amethyst, aus dem überall Kristalle wachsen. Von der Decke hängen Tropfsteine, Leuchtflechten glimmen, unten
 * liegt ein klarer See. Am Ufer das verlassene Lager einer Forschergruppe – Schlafsäcke, eine Laterne, Kisten und ihre Truhe;
 * einer von ihnen geht noch immer um. In einer Nische wächst ein Kristall des Lebens oder der Magie.
 *
 * <p>Eigene Koordinaten: Mitte des Höhlenbodens bei (0, 0, 0); man steht auf y = 1. Natürliche Gänge, die die Grotte
 * schneiden, bleiben offen; Wasser und Lava ringsum werden abgedichtet.
 */
final class CrystalGrotto {
    /** Die Höhle: ein liegendes Ellipsoid mit den Halbachsen RX, RY, RZ, die Mitte MID über dem Boden. */
    static final int RX = 14;
    static final int RY = 8;
    static final int RZ = 11;
    static final int MID = 6;
    /** Die Truhe der Forscher und der Kristall in der Nische. */
    static final BlockPos CHEST = new BlockPos(8, 1, -3);
    static final BlockPos CRYSTAL = new BlockPos(-10, 1, -5);

    private CrystalGrotto() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.CRYSTAL_GROTTO, "kristallgrotte", "Crystal Grotto", "Kristallgrotte", 3, Wonders.Ground.ROCK, true,
                CrystalGrotto::plan, CrystalGrotto::build, origin -> piece(origin, Rotation.NONE, 0xC7A1L),
                new double[][] {Wonders.view(-11, 7, 7, 3, 2, -2), Wonders.view(10, 3, 5, 6, 1, -3), Wonders.view(-2, 3, 6, -9, 1.5, -5),
                        Wonders.view(4, 9, -6, -4, 0, 4)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = DeepLair.origin(context, terrain, seed, -40, 52, RX + 2, 2 * RY + 14);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.CRYSTAL_GROTTO, 0, origin, rotation, seed, new int[0],
                SitePiece.box(origin, rotation, -RX - 4, -4, -RZ - 4, RX + 4, MID + RY + 4, RZ + 4));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Grotto(b).build();
    }

    private static final class Grotto {
        private final VillageBuilder b;

        Grotto(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.carve();
            this.lake();
            this.crystals();
            this.dripstones();
            this.camp();
            this.niche();
            this.dwellers();
        }

        /** Wie weit ein Punkt (eigene Koordinaten) von der Höhlenwand weg ist: unter 1 innen, darüber außen (mit Rauschen). */
        private double shape(int x, int y, int z) {
            double dx = x / (double) RX;
            double dy = (y - MID) / (double) RY;
            double dz = z / (double) RZ;
            return dx * dx + dy * dy + dz * dz + (this.b.noise(x / 3, y / 3, z / 3) - 0.5) * 0.22;
        }

        private boolean inside(int x, int y, int z) {
            return y >= 1 && this.shape(x, y, z) < 1.0;
        }

        /** Hohl und rundum die Schalen der Geode; was schon Gang ist, bleibt offen, Wasser und Lava werden zu Fels. */
        private void carve() {
            for (int x = -RX - 3; x <= RX + 3; x++) {
                for (int z = -RZ - 3; z <= RZ + 3; z++) {
                    for (int y = -3; y <= MID + RY + 3; y++) {
                        double d = this.shape(x, y, z);
                        if (this.inside(x, y, z)) {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                            continue;
                        }
                        // der Boden unter der Höhle ist flach: Calcit und Tuff
                        boolean floor = y <= 0 && this.shape(x, 1, z) < 1.0;
                        if (!floor && d >= 1.45) {
                            continue;
                        }
                        BlockState old = this.b.get(x, y, z);
                        if (old.isAir() && !floor) {
                            continue;                      // ein natürlicher Gang: bleibt offen
                        }
                        BlockState shell;
                        if (floor) {
                            shell = y == 0 ? (this.b.chance(x, 31, z, 0.25f) ? Kit.s(Blocks.TUFF) : Kit.s(Blocks.CALCITE)) : Kit.s(Blocks.TUFF);
                        } else if (d < 1.12) {
                            shell = this.b.chance(x, y, z, 0.7f) ? Kit.s(Blocks.AMETHYST_BLOCK) : Kit.s(Blocks.CALCITE);
                        } else if (d < 1.3) {
                            shell = Kit.s(Blocks.CALCITE);
                        } else {
                            shell = Kit.s(Blocks.SMOOTH_BASALT);
                        }
                        this.b.set(x, y, z, shell);
                    }
                }
            }
        }

        /** Ein klarer See im Westen: Becken bis zwei tief, Tonboden, Leuchtbeeren hängen darüber. */
        private void lake() {
            int cx = -6;
            int cz = 3;
            for (int x = cx - 5; x <= cx + 5; x++) {
                for (int z = cz - 5; z <= cz + 5; z++) {
                    double d = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz) * 1.3) + (this.b.noise(x, 7, z) - 0.5) * 1.2;
                    if (d > 4.6 || !this.inside(x, 1, z)) {
                        continue;
                    }
                    int depth = d < 2.5 ? 2 : 1;
                    for (int y = 0; y > -depth; y--) {
                        this.b.set(x, y, z, Kit.s(Blocks.WATER));
                    }
                    this.b.set(x, -depth, z, Kit.s(Blocks.CLAY));
                }
            }
        }

        /** Kristalle wachsen aus allen Amethystflächen (zur Luft hin), dazu Leuchtflechten auf dem Calcit. */
        private void crystals() {
            for (int x = -RX; x <= RX; x++) {
                for (int z = -RZ; z <= RZ; z++) {
                    for (int y = 1; y <= MID + RY; y++) {
                        if (!this.inside(x, y, z) || !this.b.get(x, y, z).isAir()) {
                            continue;
                        }
                        for (Direction dir : Direction.values()) {
                            BlockState wall = this.b.get(x + dir.getStepX(), y + dir.getStepY(), z + dir.getStepZ());
                            float roll = this.b.noise(x * 3 + dir.ordinal(), y * 5, z * 7);
                            if (wall.is(Blocks.AMETHYST_BLOCK) && roll < 0.16f) {
                                Block cluster = roll < 0.05f ? Blocks.AMETHYST_CLUSTER : roll < 0.1f ? Blocks.LARGE_AMETHYST_BUD
                                        : Blocks.MEDIUM_AMETHYST_BUD;
                                this.b.set(x, y, z, cluster.defaultBlockState().setValue(AmethystClusterBlock.FACING, dir.getOpposite()));
                                break;
                            }
                            if (wall.is(Blocks.CALCITE) && dir != Direction.DOWN && roll > 0.93f) {
                                this.b.set(x, y, z, Blocks.GLOW_LICHEN.defaultBlockState().setValue(MultifaceBlock.getFaceProperty(dir), true));
                                break;
                            }
                        }
                    }
                }
            }
        }

        /** Tropfsteine hängen von der Decke (zwei, drei Blöcke), unter manchen wächst einer vom Boden entgegen. */
        private void dripstones() {
            int[][] spots = {{-3, -6}, {2, 5}, {7, 2}, {-8, -2}, {4, -7}, {-1, 1}, {10, -1}};
            for (int[] s : spots) {
                int x = s[0];
                int z = s[1];
                int ceiling = -1;
                for (int y = MID + RY; y >= 2; y--) {
                    if (this.inside(x, y, z) && !this.inside(x, y + 1, z)) {
                        ceiling = y;
                        break;
                    }
                }
                if (ceiling < 4 || !this.b.get(x, ceiling, z).isAir()) {
                    continue;
                }
                this.b.set(x, ceiling + 1, z, Kit.s(Blocks.DRIPSTONE_BLOCK));
                int length = 2 + (int) (this.b.noise(x, 3, z) * 2.0f);
                SpeleothemThickness[] down = length == 3
                        ? new SpeleothemThickness[] {SpeleothemThickness.BASE, SpeleothemThickness.FRUSTUM, SpeleothemThickness.TIP}
                        : new SpeleothemThickness[] {SpeleothemThickness.FRUSTUM, SpeleothemThickness.TIP};
                for (int i = 0; i < down.length; i++) {
                    if (!this.b.get(x, ceiling - i, z).isAir()) {
                        break;
                    }
                    this.b.set(x, ceiling - i, z, Blocks.POINTED_DRIPSTONE.defaultBlockState()
                            .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN).setValue(PointedDripstoneBlock.THICKNESS, down[i]));
                }
                if (this.b.noise(x, 9, z) < 0.5f && this.b.get(x, 1, z).isAir() && this.b.get(x, 0, z).is(Blocks.CALCITE)) {
                    this.b.set(x, 1, z, Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.UP)
                            .setValue(PointedDripstoneBlock.THICKNESS, SpeleothemThickness.TIP));
                }
            }
        }

        /** Das Lager der Forscher am Ostufer: Schlafsäcke, Laterne, Kisten, Truhe, eine Werkbank und ein vergessener Rucksack. */
        private void camp() {
            for (int x = 5; x <= 10; x++) {
                for (int z = -5; z <= 2; z++) {
                    if (this.inside(x, 1, z)) {
                        this.b.set(x, 1, z, Kit.s(Blocks.AIR));
                        if (this.b.get(x, 0, z).isAir() || this.b.get(x, 0, z).is(Blocks.WATER)) {
                            this.b.set(x, 0, z, Kit.s(Blocks.CALCITE));
                        }
                    }
                }
            }
            // zwei Schlafsäcke aus Teppich
            for (int z = -1; z <= 0; z++) {
                this.b.set(6, 1, z, Kit.s(Blocks.CARPET.pick(DyeColor.RED)));
                this.b.set(7, 1, z, Kit.s(Blocks.CARPET.pick(DyeColor.BROWN)));
            }
            this.b.set(6, 1, 1, Kit.s(Blocks.CARPET.pick(DyeColor.WHITE)));
            this.b.set(7, 1, 1, Kit.s(Blocks.CARPET.pick(DyeColor.WHITE)));
            // die Feuerstelle (längst aus)
            Kit.campfire(this.b, 9, 1, 0, Blocks.CAMPFIRE, false);
            // Laterne auf einem Pfahl, Kisten, Truhe, Werkbank
            this.b.set(5, 1, -3, Kit.s(Blocks.OAK_FENCE));
            this.b.set(5, 2, -3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.WEST, Kit.loot("crystal_grotto"));
            Kit.barrel(this.b, 9, 1, -3, Direction.UP);
            Kit.lootBarrel(this.b, 9, 2, -3, Kit.loot("crystal_grotto_supplies"));
            this.b.set(7, 1, -4, Kit.s(Blocks.CRAFTING_TABLE));
            Kit.facing(this.b, 6, 1, -4, Blocks.FLETCHING_TABLE, Direction.SOUTH);
            // die Gebeine eines, der nicht mehr hinausfand
            this.b.set(10, 1, 2, Kit.s(Blocks.BONE_BLOCK));
            this.b.set(10, 2, 2, Blocks.SKELETON_SKULL.defaultBlockState().setValue(net.minecraft.world.level.block.SkullBlock.ROTATION, 6));
        }

        /** In einer Nische im Westen wächst ein Kristall – meist einer der Magie, manchmal einer des Lebens. */
        private void niche() {
            int x = CRYSTAL.getX();
            int z = CRYSTAL.getZ();
            if (!this.inside(x, 1, z)) {
                return;
            }
            this.b.set(x, 0, z, Kit.s(Blocks.AMETHYST_BLOCK));
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (this.b.get(x + dir.getStepX(), 1, z + dir.getStepZ()).isAir()) {
                    this.b.set(x + dir.getStepX(), 1, z + dir.getStepZ(), Blocks.SMALL_AMETHYST_BUD.defaultBlockState()
                            .setValue(AmethystClusterBlock.FACING, Direction.UP));
                }
            }
            Block crystal = this.b.noise(x, 77, z) < 0.35f ? ModBlocks.HEART_CRYSTAL_FORMATION.get() : ModBlocks.MANA_CRYSTAL_FORMATION.get();
            this.b.set(x, 1, z, crystal.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
        }

        /** Ein Forscher geht noch um (mit seiner Spitzhacke); Fledermäuse hängen in der Kuppel. */
        private void dwellers() {
            Mob lost = Kit.mob(this.b, ModEntities.ZOMBIE.get(), 4, 1, -1, Direction.WEST);
            if (lost != null) {
                lost.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_PICKAXE));
                lost.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
                lost.setDropChance(EquipmentSlot.MAINHAND, 0.25f);
            }
            Kit.mob(this.b, ModEntities.BAT.get(), -2, MID + 3, 0, Direction.NORTH);
            Kit.mob(this.b, ModEntities.BAT.get(), 3, MID + 2, -4, Direction.SOUTH);
        }
    }
}
