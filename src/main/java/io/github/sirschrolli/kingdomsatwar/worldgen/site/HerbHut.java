package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.block.SoulBerryBushBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Kräuterhütte (seit 2.0): das Haus einer Kräuterkundigen im Seelenmoor, auf Stelzen über dem feuchten Grund. Unter dem
 * moosigen Dach hängen leuchtende Glimmerranken, drinnen brodeln Kessel, auf dem Braustand stehen Flaschen, in den Regalen
 * liegen Kräuter. Vor der Veranda führt eine Treppe hinab in den eingezäunten Garten mit Seelenbeeren, Dämmerkorn,
 * Schattenknollen, Geisterkappen und Sternblüten; daneben ein Tümpel voller Seelenschilf. Seelenlichter schweben darüber.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden (Fußboden y = -1); die Hütte steht auf Stelzen, ihr Boden liegt bei y = 2.
 */
final class HerbHut {
    /** Der Boden der Hütte (Block), man steht auf y = FLOOR + 1. */
    static final int FLOOR = 2;
    static final BlockPos CHEST = new BlockPos(1, FLOOR + 1, -3);
    static final double PAD = 11.5;

    private HerbHut() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.HERB_HUT, "kraeuterhuette", "Herb Hut", "Kräuterhütte", 3, Wonders.Ground.LAND, false,
                HerbHut::plan, HerbHut::build, origin -> piece(origin, Rotation.NONE, 0x5A41L),
                new double[][] {Wonders.view(-9, 7, 13, 0, 3, -1), Wonders.view(13, 5, 9, 4, 2, -1), Wonders.view(-1.5, FLOOR + 2.6, 0.3, 1.5, FLOOR + 1.5, -3),
                        Wonders.view(8, 2.6, 6, 7, 0.5, -1), Wonders.view(-13, 3, -6, -7, 0.5, 0)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 9, 3);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        return new SitePiece(SiteKind.HERB_HUT, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, -6, -r, r, 25, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Hut(b).build();
    }

    private static final class Hut {
        private final VillageBuilder b;
        private final Kit.Wood shadow = Kit.Wood.mod("shadow", Kit.darkOak());

        Hut(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.pad(this.b, PAD, Kit.s(ShadowBlocks.SHADOW_GRASS.get()), Kit.s(ShadowBlocks.SHADOW_SOIL.get()), 12);
            this.pond();
            this.stilts();
            this.hut();
            this.inside();
            this.veranda();
            this.garden();
            this.wood();
            Kit.mob(this.b, ModEntities.GLIMMER_MOTH.get(), -7, 2, 1, Direction.EAST);
            Kit.mob(this.b, ModEntities.GLIMMER_MOTH.get(), 7, 2, -6, Direction.WEST);
            Kit.mob(this.b, ModEntities.UMBRER.get(), 1, FLOOR + 1, 3, Direction.SOUTH);
        }

        private BlockState planks() {
            return Kit.s(ShadowBlocks.SHADOW_PLANKS.base().get());
        }

        private BlockState fence() {
            return this.shadow.fence().defaultBlockState();
        }

        /** Der Tümpel im Westen: zwei Blöcke tief, am Ufer Seelenschilf und Seerosen. */
        private void pond() {
            for (int x = -11; x <= -5; x++) {
                for (int z = -4; z <= 5; z++) {
                    double d = Math.sqrt((x + 8) * (x + 8) / 9.0 + (z - 0.5) * (z - 0.5) / 20.0) + (this.b.noise(x, 11, z) - 0.5) * 0.25;
                    if (d > 1.0) {
                        continue;
                    }
                    int depth = d < 0.55 ? 2 : 1;
                    for (int y = -1; y >= -depth; y--) {
                        this.b.set(x, y, z, Kit.s(Blocks.WATER));
                    }
                    this.b.set(x, -depth - 1, z, Kit.s(Blocks.MUD));
                    if (depth == 2 && this.b.chance(x, 12, z, 0.12f)) {
                        this.b.set(x, 0, z, Kit.s(Blocks.LILY_PAD));
                    }
                }
            }
            // Seelenschilf am Ufer, wo Wasser angrenzt
            for (int x = -12; x <= -4; x++) {
                for (int z = -5; z <= 6; z++) {
                    if (this.b.get(x, -1, z).is(Blocks.WATER) || !this.b.chance(x, 13, z, 0.45f)) {
                        continue;
                    }
                    boolean shore = false;
                    for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        shore |= this.b.get(x + d[0], -1, z + d[1]).is(Blocks.WATER);
                    }
                    if (shore && this.b.get(x, 0, z).isAir()) {
                        int h = 1 + (int) (this.b.noise(x, 14, z) * 3);
                        for (int y = 0; y < h; y++) {
                            this.b.set(x, y, z, Kit.s(ShadowBlocks.SOUL_REEDS.get()));
                        }
                    }
                }
            }
        }

        /** Die Stelzen: Stämme aus Schattenholz von den Ecken bis in den Grund, dazwischen Streben. */
        private void stilts() {
            for (int[] p : new int[][] {{-3, -4}, {3, -4}, {-3, 1}, {3, 1}, {-3, 4}, {3, 4}, {0, -4}}) {
                for (int y = FLOOR - 1; y >= -1; y--) {
                    this.b.set(p[0], y, p[1], this.shadow.logY());
                }
                this.b.column(p[0], p[1], this.shadow.logY(), 0);
            }
            for (int z : new int[] {-4, 1}) {
                for (int x = -2; x <= 2; x++) {
                    if (x != 0) {
                        this.b.set(x, FLOOR - 1, z, this.shadow.log(Direction.Axis.X));
                    }
                }
            }
        }

        /** Die Hütte: ein Rahmen aus geschältem Schattenholz, Wände aus Brettern, ein steiles Dach, violette Fenster. */
        private void hut() {
            int x0 = -3, x1 = 3, z0 = -4, z1 = 1;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    this.b.set(x, FLOOR, z, this.planks());
                    boolean edgeX = x == x0 || x == x1;
                    boolean edgeZ = z == z0 || z == z1;
                    for (int y = FLOOR + 1; y <= FLOOR + 4; y++) {
                        BlockState state = Kit.s(Blocks.AIR);
                        if (edgeX && edgeZ) {
                            state = Kit.s(ShadowBlocks.STRIPPED_SHADOW_LOG.get());
                        } else if (edgeX || edgeZ) {
                            state = y == FLOOR + 4 ? Kit.s(ShadowBlocks.STRIPPED_SHADOW_LOG.get()).setValue(
                                    net.minecraft.world.level.block.RotatedPillarBlock.AXIS, edgeZ ? Direction.Axis.X : Direction.Axis.Z) : this.planks();
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            // das Dach: seit 1.0 Beta 18 steil wie ein Hexenhut, in Flecken bemoost, mit einer Gaube über der Veranda
            Zier.Dach dach = new Zier.Dach(this.shadow.stairs(), this.shadow.slab(), this.shadow.planks(), Blocks.MOSSY_COBBLESTONE_STAIRS,
                    Blocks.MOSSY_COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE, 0.3f, ShadowBlocks.POLISHED_SHADOW_STONE.stairs().get(),
                    ShadowBlocks.POLISHED_SHADOW_STONE.slab().get(), ShadowBlocks.POLISHED_SHADOW_STONE.base().get());
            Zier.steildach(this.b, false, z0, z1, x0, x1, FLOOR + 5, dach, 1, (bb, x, y, z) -> (y & 1) == 0 ? this.planks() : Kit.s(ShadowBlocks.STRIPPED_SHADOW_WOOD.get()));
            for (int x : new int[] {x0, x1}) {
                for (int z = -2; z <= -1; z++) {
                    this.b.set(x, FLOOR + 7, z, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.PURPLE)));
                    this.b.set(x, FLOOR + 8, z, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.MAGENTA)));
                }
            }
            this.b.door(0, FLOOR + 1, z1, this.shadow.door(), Direction.NORTH);
            BlockState glass = Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.PURPLE));
            Kit.window(this.b, -2, FLOOR + 2, z1, 1, glass);
            Kit.window(this.b, 2, FLOOR + 2, z1, 1, glass);
            Kit.window(this.b, x0, FLOOR + 2, -2, 1, glass);
            Kit.window(this.b, x1, FLOOR + 2, -2, 1, glass);
            Kit.shutter(this.b, -3, FLOOR + 2, z1 + 1, this.shadow.trapdoor(), Direction.SOUTH);
            Kit.shutter(this.b, 3, FLOOR + 2, z1 + 1, this.shadow.trapdoor(), Direction.SOUTH);
            // ein Ofenrohr aus Stein hinten, unten breiter; es reicht bis über den First
            for (int y = 0; y <= FLOOR + 12; y++) {
                this.b.set(2, y, z0 - 1, Kit.s(ShadowBlocks.COBBLED_SHADOW_STONE.base().get()));
                if (y <= FLOOR + 3) {
                    this.b.set(1, y, z0 - 1, Kit.s(ShadowBlocks.COBBLED_SHADOW_STONE.base().get()));
                }
            }
            this.b.set(1, FLOOR + 4, z0 - 1, VillageBuilder.stairs(ShadowBlocks.COBBLED_SHADOW_STONE.stairs().get(), Direction.EAST, Half.BOTTOM));
            Zier.fuss(this.b, 1, -1, z0 - 1, 6, Zier.rein(ShadowBlocks.COBBLED_SHADOW_STONE.base().get()));
            Zier.fuss(this.b, 2, -1, z0 - 1, 6, Zier.rein(ShadowBlocks.COBBLED_SHADOW_STONE.base().get()));
            Kit.campfire(this.b, 2, FLOOR + 13, z0 - 1, Blocks.SOUL_CAMPFIRE, true);
            // Glimmerranken unter der Traufe
            for (int x = x0 - 1; x <= x1 + 1; x += 2) {
                if (x != 0) {
                    this.vine(x, FLOOR + 3, z1 + 1, 2);
                }
                this.vine(x, FLOOR + 3, z0 - 1, 2);
            }
        }

        /** Eine Glimmerranke, die bei y beginnt und {@code length} Blöcke hinabhängt (unten die leuchtende Spitze). */
        private void vine(int x, int top, int z, int length) {
            for (int i = 0; i < length; i++) {
                int y = top - i;
                if (!this.b.get(x, y, z).isAir()) {
                    return;
                }
                this.b.set(x, y, z, i == length - 1 ? Kit.s(ShadowBlocks.GLIMMER_VINES.get()) : Kit.s(ShadowBlocks.GLIMMER_VINES_PLANT.get()));
            }
        }

        /** Drinnen: Kessel, Braustand, Regale, das Bett, die Truhe, Kräuter unter der Decke. */
        private void inside() {
            int y = FLOOR + 1;
            this.b.set(-2, y, -3, Kit.s(Blocks.WATER_CAULDRON));
            this.b.set(-1, y, -3, Kit.s(Blocks.CAULDRON));
            this.b.set(2, y, -3, Kit.s(Blocks.BARREL));
            this.b.set(2, y + 1, -3, Kit.s(Blocks.BREWING_STAND));
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("herb_hut"));
            this.b.bed(-2, y, -1, Blocks.BED.pick(DyeColor.GREEN), Direction.NORTH);
            Kit.lootBarrel(this.b, 2, y, -1, Kit.loot("herb_hut_shelf"));
            Kit.facing(this.b, 2, y, 0, Blocks.LECTERN, Direction.WEST);
            this.b.set(0, y, -3, Kit.s(Blocks.CRAFTING_TABLE));
            Kit.candles(this.b, 0, y + 1, -3, Blocks.DYED_CANDLE.pick(DyeColor.GREEN), 2, true);
            // zwei Balken unter dem Dach, an ihnen hängen Kräuter und die Laterne
            for (int z : new int[] {-2, 0}) {
                for (int x = -2; x <= 2; x++) {
                    this.b.set(x, FLOOR + 4, z, Kit.s(ShadowBlocks.STRIPPED_SHADOW_LOG.get()).setValue(
                            net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X));
                }
            }
            this.vine(-2, FLOOR + 3, -2, 1);
            this.vine(1, FLOOR + 3, -2, 2);
            this.vine(-1, FLOOR + 3, 0, 1);
            this.b.hangingLantern(0, FLOOR + 3, -2, ShadowBlocks.MOON_LANTERN.get());
        }

        /** Die Veranda vor der Hütte: ein Geländer mit Blumentöpfen, eine Treppe hinab in den Garten. */
        private void veranda() {
            for (int x = -3; x <= 3; x++) {
                for (int z = 2; z <= 4; z++) {
                    this.b.set(x, FLOOR, z, this.planks());
                    for (int y = FLOOR + 1; y <= FLOOR + 3; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                    boolean rail = (Math.abs(x) == 3 || z == 4) && x != 0;
                    if (rail) {
                        this.b.set(x, FLOOR + 1, z, this.fence());
                    }
                }
            }
            for (int[] p : new int[][] {{-3, 4, 0}, {3, 4, 1}, {-1, 4, 2}}) {
                BlockState pot = p[2] == 0 ? Kit.s(Blocks.POTTED_FERN) : p[2] == 1 ? Kit.s(Blocks.POTTED_RED_MUSHROOM)
                        : Kit.s(ShadowBlocks.POTTED_SHADOW_SAPLING.get());
                this.b.set(p[0], FLOOR + 2, p[1], pot);
            }
            this.b.set(-2, FLOOR + 1, 3, Kit.s(Blocks.WATER_CAULDRON));
            Kit.chair(this.b, 2, FLOOR + 1, 2, this.shadow, Direction.SOUTH);
            // die Treppe hinab (drei Stufen nach Süden)
            for (int i = 0; i <= FLOOR; i++) {
                this.b.set(0, FLOOR - i, 5 + i, VillageBuilder.stairs(this.shadow.stairs(), Direction.NORTH, Half.BOTTOM));
                for (int y = FLOOR - i + 1; y <= FLOOR + 3; y++) {
                    this.b.set(0, y, 5 + i, Kit.s(Blocks.AIR));
                }
            }
        }

        /**
         * Der alte Schattenbaum hinter der Hütte (seit 1.0 Beta 18, das Wahrzeichen): Seine Krone breitet sich über das Dach, von den Ästen hängen
         * Glimmerranken bis über die Veranda. Ringsum leuchtende Pilze, Moos und ein Pfad zur Treppe.
         */
        private void wood() {
            Zier.riesenbaum(this.b, -5, 0, -8, 15, 2.3, 6.4, Zier.rein(ShadowBlocks.SHADOW_WOOD.get()), Zier.rein(Zier.laub(ShadowBlocks.SHADOW_LEAVES.get())), null, 301);
            for (int x = -15; x <= 8; x++) {
                for (int z = -16; z <= 5; z++) {
                    if (!this.b.here(x, 0, z) || this.b.noise(x, 303, z) > 0.1f) {
                        continue;
                    }
                    for (int y = 11; y <= 24; y++) {
                        if (this.b.get(x, y, z).is(ShadowBlocks.SHADOW_LEAVES.get()) && this.b.get(x, y - 1, z).isAir()) {
                            this.vine(x, y - 1, z, 2 + (int) (this.b.noise(x, 305, z) * 4));
                            break;
                        }
                    }
                }
            }
            Zier.riesenpilz(this.b, -13, 0, 3, 5, 2.4, Direction.WEST, Blocks.WARPED_WART_BLOCK, Blocks.SHROOMLIGHT);
            Zier.riesenpilz(this.b, -12, 0, -4, 3, 1.6, Direction.SOUTH, Blocks.WARPED_WART_BLOCK, Blocks.SHROOMLIGHT);
            Zier.riesenpilz(this.b, 12, 0, -7, 6, 2.6, Direction.EAST, Blocks.WARPED_WART_BLOCK, Blocks.SHROOMLIGHT);
            Zier.weg(this.b, 2.0, Zier.rein(ShadowBlocks.SHADOW_PATH.get()), 0, 8, 0, 11, 1, 16);
            Zier.weg(this.b, 1.6, Zier.rein(ShadowBlocks.SHADOW_PATH.get()), 0, 9, 3, 4, 4, 1);
            Zier.flecken(this.b, 6.0, 16.0, 0.3f, 307, (x, z) -> x >= 5 && x <= 9 && z >= -5 && z <= 4 || Math.abs(x) <= 1 && z > 0, Zier.rein(ShadowBlocks.GLIMMER_MOSS.get()));
            for (int x = -16; x <= 16; x++) {
                for (int z = -16; z <= 16; z++) {
                    if (!this.b.here(x, 0, z) || !this.b.chance(x, 309, z, 0.24f) || Math.abs(x) <= 1 && z > 0 || x >= 5 && x <= 9 && z >= -5 && z <= 4) {
                        continue;
                    }
                    int y = Kit.groundAt(this.b, x, z, 6);
                    if (y == Integer.MIN_VALUE || !this.b.get(x, y, z).isAir()) {
                        continue;
                    }
                    float p = Zier.fleck(this.b, x, 0, z, 3.4, 311);
                    BlockState plant = Kit.s(p < 0.2f ? ShadowBlocks.STAR_BLOSSOM.get() : p < 0.4f ? ShadowBlocks.GHOSTCAP.get() : p < 0.6f ? ShadowBlocks.PALE_GRASS.get()
                            : ShadowBlocks.SHADOW_SPROUTS.get());
                    if (plant.canSurvive(this.b.level, this.b.world(x, y, z))) {
                        this.b.set(x, y, z, plant);
                    }
                }
            }
        }

        /** Der Garten im Osten: ein Zaun mit Tor, Beete mit Seelenbeeren, Dämmerkorn, Schattenknollen, Geisterkappen und Sternblüten. */
        private void garden() {
            int x0 = 5, x1 = 9, z0 = -5, z1 = 4;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                    if (edge) {
                        this.b.set(x, 0, z, this.fence());
                        continue;
                    }
                    this.b.set(x, 1, z, Kit.s(Blocks.AIR));
                    int row = z - z0;
                    if (x == 7) {
                        this.b.set(x, -1, z, Kit.s(ShadowBlocks.SHADOW_PATH.get()));
                        continue;
                    }
                    if (row <= 3) {
                        if ((x + z) % 2 == 0) {
                            this.b.set(x, 0, z, ShadowBlocks.SOUL_BERRY_BUSH.get().defaultBlockState().setValue(SoulBerryBushBlock.AGE, 2 + (z & 1)));
                        }
                    } else if (row <= 6) {
                        this.b.set(x, -1, z, Kit.s(ShadowBlocks.SHADOW_FARMLAND.get()));
                        this.b.set(x, 0, z, x < 7 ? ((CropBlock) ShadowBlocks.DUSKGRAIN.get()).getStateForAge(7) : Cuisine.SHADOW_TUBERS.get().getStateForAge(7));
                    } else {
                        this.b.set(x, 0, z, (x + z) % 3 == 0 ? Kit.s(ShadowBlocks.STAR_BLOSSOM.get()) : Kit.s(ShadowBlocks.GHOSTCAP.get()));
                    }
                }
            }
            this.b.set(x0, 0, 1, this.shadow.gate().defaultBlockState().setValue(FenceGateBlock.FACING, Direction.EAST));
            // eine Vogelscheuche aus Zaun, Heu und einer Kürbislaterne
            this.b.set(8, 0, 3, this.fence());
            this.b.set(8, 1, 3, Kit.s(Blocks.HAY_BLOCK));
            this.b.set(8, 2, 3, Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(net.minecraft.world.level.block.CarvedPumpkinBlock.FACING, Direction.WEST));
        }
    }
}
