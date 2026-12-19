package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import io.github.sirschrolli.kingdomsatwar.shadow.ShadowTerrain;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Schwebende Einsiedelei (seit 2.0): hoch zwischen den schwebenden Inseln der Schattenwelt ein eigener kleiner Fels,
 * auf dem ein Sterndeuter haust – eine runde Klause mit Kegeldach, ein Beet, eine Sitzbank am Abgrund und auf einer
 * Plattform das Fernrohr, das zum Himmel zeigt. Von der Unterseite hängen Wurzeln, Glimmerranken und an Ketten Laternen,
 * eine zerbrochene Hängebrücke ragt ins Leere. Glimmerfalter umschwirren den Fels.
 *
 * <p>Eigene Koordinaten: y = 0 ist die Oberfläche des Felsens (Fußboden y = -1).
 */
final class SkyHermitage {
    static final BlockPos CHEST = new BlockPos(-1, 0, -4);
    static final double ROCK = 9.5;

    private SkyHermitage() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.SKY_HERMITAGE, "schwebende_einsiedelei", "Sky Hermitage", "Schwebende Einsiedelei", 3, Wonders.Ground.AIR,
                false, SkyHermitage::plan, SkyHermitage::build, origin -> piece(origin, Rotation.NONE, 0x5A61L),
                new double[][] {Wonders.view(-17, 9, 16, 0, -2, 0), Wonders.view(15, -12, -13, 0, -6, 0), Wonders.view(-0.5, 1.6, -0.8, -1, 0.6, -4),
                        Wonders.view(9, 3.6, -3, 5, 3.5, -6), Wonders.view(-4, 2, 13, 4, 1, 4)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.sky(context, terrain, seed, ShadowTerrain.ISLAND_BOTTOM + 10, ShadowTerrain.ISLAND_TOP - 20, 11, 3);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.SKY_HERMITAGE, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -18, -24, -18, 18, 14, 18));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Hermitage(b).build();
    }

    private static final class Hermitage {
        private final VillageBuilder b;
        private final Kit.Wood shadow = Kit.Wood.mod("shadow", Kit.darkOak());

        Hermitage(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            // Platz schaffen und den Fels setzen
            for (int x = -12; x <= 12; x++) {
                for (int z = -12; z <= 12; z++) {
                    for (int y = -18; y <= 12; y++) {
                        if (!this.b.get(x, y, z).isAir()) {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
            Kit.floatingRock(this.b, 0, 0, ROCK, 15, Kit.s(ShadowBlocks.SHADOW_GRASS.get()), Kit.s(ShadowBlocks.SHADOW_SOIL.get()),
                    Kit.s(ShadowBlocks.SHADOW_STONE.base().get()), Kit.s(ShadowBlocks.NIGHT_CRYSTAL.get()), 0.03f);
            this.underside();
            this.cell();
            this.observatory();
            this.garden();
            this.bridge();
            Kit.mob(this.b, ModEntities.UMBRER.get(), 5, 2, -6, Direction.NORTH);
            Kit.mob(this.b, ModEntities.GLIMMER_MOTH.get(), -6, 2, 5, Direction.EAST);
            Kit.mob(this.b, ModEntities.GLIMMER_MOTH.get(), 3, -6, 9, Direction.WEST);
        }

        /** Die Unterseite: hängende Wurzeln, Glimmerranken und zwei Laternen an langen Ketten. */
        private void underside() {
            for (int x = -9; x <= 9; x++) {
                for (int z = -9; z <= 9; z++) {
                    int bottom = Integer.MIN_VALUE;
                    for (int y = -2; y >= -17; y--) {
                        if (!this.b.get(x, y, z).isAir() && this.b.get(x, y - 1, z).isAir()) {
                            bottom = y;
                            break;
                        }
                    }
                    if (bottom == Integer.MIN_VALUE || !this.b.get(x, bottom, z).is(ShadowBlocks.SHADOW_STONE.base().get())) {
                        continue;
                    }
                    if (this.b.chance(x, 21, z, 0.12f)) {
                        this.b.set(x, bottom - 1, z, Kit.s(Blocks.HANGING_ROOTS));
                    } else if (this.b.chance(x, 22, z, 0.07f)) {
                        int len = 2 + (int) (this.b.noise(x, 23, z) * 5);
                        for (int i = 1; i <= len; i++) {
                            this.b.set(x, bottom - i, z, i == len ? Kit.s(ShadowBlocks.GLIMMER_VINES.get()) : Kit.s(ShadowBlocks.GLIMMER_VINES_PLANT.get()));
                        }
                    }
                }
            }
            for (int[] c : new int[][] {{3, 2}, {-3, -4}}) {
                int bottom = -2;
                while (bottom > -17 && !this.b.get(c[0], bottom - 1, c[1]).isAir()) {
                    bottom--;
                }
                for (int y = bottom - 1; y >= bottom - 6; y--) {
                    this.b.set(c[0], y, c[1], Kit.s(Blocks.IRON_CHAIN));
                }
                this.b.set(c[0], bottom - 7, c[1], ShadowBlocks.MOON_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }

        /** Die Klause: ein Rundbau aus Schattensteinziegeln mit Kegeldach aus Schieferziegeln; Bett, Bücher, Truhe, ein Ofen. */
        private void cell() {
            int cx = -1;
            int cz = -2;
            Kit.disc(this.b, cx, cz, 3.5, -1, Kit.s(ShadowBlocks.SHADOW_PLANKS.base().get()));
            Kit.roundWall(this.b, cx, cz, 3.2, 0, 3, Kit.s(ShadowBlocks.SHADOW_STONE_BRICKS.base().get()));
            Kit.roundWall(this.b, cx, cz, 3.2, 0, 0, Kit.s(ShadowBlocks.POLISHED_SHADOW_STONE.base().get()));
            for (int x = cx - 2; x <= cx + 2; x++) {
                for (int z = cz - 2; z <= cz + 2; z++) {
                    if ((x - cx) * (x - cx) + (z - cz) * (z - cz) <= 5) {
                        for (int y = 0; y <= 3; y++) {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
            Kit.cone(this.b, cx, cz, 4.6, 4, 5, Kit.s(Blocks.DEEPSLATE_TILES), ShadowBlocks.MOON_LANTERN.get().defaultBlockState());
            // Tür nach Süden, Fenster
            this.b.door(cx, 0, cz + 3, this.shadow.door(), Direction.NORTH);
            BlockState glass = Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.PURPLE));
            Kit.window(this.b, cx + 3, 1, cz, 2, glass);
            Kit.window(this.b, cx - 3, 1, cz, 2, glass);
            Kit.window(this.b, cx, 1, cz - 3, 2, glass);
            // drinnen
            this.b.bed(cx - 2, 0, cz, Blocks.BED.pick(DyeColor.BLUE), Direction.NORTH);
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("sky_hermitage"));
            this.b.set(cx + 1, 0, cz - 2, Kit.s(Blocks.BOOKSHELF));
            this.b.set(cx + 2, 0, cz - 1, Kit.s(Blocks.BOOKSHELF));
            Kit.facing(this.b, cx + 2, 0, cz + 1, Blocks.LECTERN, Direction.WEST);
            Kit.candles(this.b, cx + 1, 1, cz - 2, Blocks.DYED_CANDLE.pick(DyeColor.BLUE), 2, true);
            this.b.hangingLantern(cx, 3, cz, ShadowBlocks.MOON_LANTERN.get());
            // ein Ofenrohr durchs Dach
            for (int y = 0; y <= 9; y++) {
                this.b.set(cx - 2, y, cz - 2, y == 0 ? Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING,
                        Direction.EAST) : Kit.s(ShadowBlocks.COBBLED_SHADOW_STONE.base().get()));
            }
            Kit.campfire(this.b, cx - 2, 10, cz - 2, Blocks.SOUL_CAMPFIRE, true);
        }

        /** Die Sternwarte: eine Plattform am Ostrand, drei Stufen hinauf, darauf das Fernrohr und eine Sternkarte. */
        private void observatory() {
            int cx = 5;
            int cz = -5;
            for (int x = cx - 2; x <= cx + 2; x++) {
                for (int z = cz - 2; z <= cz + 2; z++) {
                    for (int y = 0; y <= 1; y++) {
                        this.b.set(x, y, z, Kit.s(ShadowBlocks.POLISHED_SHADOW_STONE.base().get()));
                    }
                    boolean rim = Math.abs(x - cx) == 2 || Math.abs(z - cz) == 2;
                    if (rim) {
                        this.b.set(x, 2, z, this.shadow.fence().defaultBlockState());
                    }
                }
            }
            this.b.set(cx - 2, 2, cz + 2, Kit.s(Blocks.AIR));
            this.b.set(cx - 2, 1, cz + 3, VillageBuilder.stairs(ShadowBlocks.POLISHED_SHADOW_STONE.stairs().get(), Direction.NORTH, Half.BOTTOM));
            this.b.set(cx - 2, 0, cz + 4, VillageBuilder.stairs(ShadowBlocks.POLISHED_SHADOW_STONE.stairs().get(), Direction.NORTH, Half.BOTTOM));
            // das Fernrohr: ein Dreibein, ein Rohr aus Holz, das Okular aus Kupfer
            this.b.set(cx, 2, cz, this.shadow.fence().defaultBlockState());
            this.b.set(cx, 3, cz, this.shadow.fence().defaultBlockState());
            this.b.set(cx, 4, cz, ShadowBlocks.STRIPPED_SHADOW_LOG.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            this.b.set(cx, 4, cz - 1, Blocks.LIGHTNING_ROD.waxed().unaffected().defaultBlockState().setValue(LightningRodBlock.FACING, Direction.NORTH));
            this.b.set(cx, 4, cz + 1, Blocks.LIGHTNING_ROD.waxed().unaffected().defaultBlockState().setValue(LightningRodBlock.FACING, Direction.SOUTH));
            this.b.set(cx + 1, 2, cz + 1, Kit.s(Blocks.CARTOGRAPHY_TABLE));
            this.b.set(cx - 1, 2, cz - 1, VillageBuilder.slab(ShadowBlocks.POLISHED_SHADOW_STONE.slab().get(), SlabType.BOTTOM));
            this.b.set(cx + 1, 3, cz + 1, ShadowBlocks.MOON_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, false));
        }

        /** Ein kleines Beet und eine Bank am Abgrund mit Blick hinab. */
        private void garden() {
            for (int x = 1; x <= 6; x++) {
                for (int z = 1; z <= 5; z++) {
                    boolean rim = x == 1 || x == 6 || z == 1 || z == 5;
                    if (rim) {
                        this.b.set(x, 0, z, VillageBuilder.slab(ShadowBlocks.SHADOW_PLANKS.slab().get(), SlabType.BOTTOM));
                    } else {
                        this.b.set(x, -1, z, Kit.s(ShadowBlocks.SHADOW_FARMLAND.get()));
                        this.b.set(x, 0, z, ((CropBlock) ShadowBlocks.DUSKGRAIN.get()).getStateForAge(5 + (x & 1) * 2));
                    }
                }
            }
            this.b.set(3, -1, 3, Kit.s(Blocks.WATER));
            this.b.set(3, 0, 3, Kit.s(Blocks.AIR));
            for (int[] f : new int[][] {{-5, 3}, {-6, 1}, {0, 5}, {6, 0}, {-4, -6}, {1, 6}}) {
                Kit.plant(this.b, f[0], 0, f[1], (f[0] + f[1] & 1) == 0 ? Kit.s(ShadowBlocks.STAR_BLOSSOM.get()) : Kit.s(ShadowBlocks.GHOSTCAP.get()));
            }
            // die Bank am Rand
            Kit.chair(this.b, -5, 0, 5, this.shadow, Direction.SOUTH);
            Kit.chair(this.b, -4, 0, 5, this.shadow, Direction.SOUTH);
            this.b.set(-6, 0, 5, ShadowBlocks.MOON_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, false));
        }

        /** Die zerbrochene Hängebrücke: vom Westrand ein paar Bohlen zwischen Pfosten und Ketten, dann nichts mehr. */
        private void bridge() {
            int x0 = -9;
            for (int i = 0; i <= 6; i++) {
                int x = x0 - i;
                int sag = i >= 4 ? 1 : 0;
                if (i == 5 || i == 6 && this.b.chance(x, 31, 0, 0.5f)) {
                    continue;
                }
                this.b.set(x, -1 - sag, 0, VillageBuilder.slab(ShadowBlocks.SHADOW_PLANKS.slab().get(), SlabType.TOP));
                if (i % 3 == 0) {
                    for (int z : new int[] {-1, 1}) {
                        this.b.set(x, -sag, z, this.shadow.fence().defaultBlockState());
                        this.b.set(x, 1 - sag, z, this.shadow.fence().defaultBlockState());
                    }
                }
            }
            for (int z : new int[] {-1, 1}) {
                this.b.set(x0 + 1, 0, z, this.shadow.fence().defaultBlockState());
                this.b.set(x0 + 1, 1, z, this.shadow.fence().defaultBlockState());
                this.b.set(x0 + 1, 2, z, ShadowBlocks.MOON_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, false));
            }
        }
    }
}
