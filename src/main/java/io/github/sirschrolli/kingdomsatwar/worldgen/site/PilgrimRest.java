package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.abyss.AbyssTerrain;
import io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Pilgerrast (seit 2.0): eine Herberge für die, die den Abgrund durchqueren – ein Fachwerkhaus auf einem treibenden
 * Brocken Wiese, mit Betten für Pilger, einem Herd, einer gedeckten Tafel und dem Wirt. Davor eine Bank, ein Brunnen, ein
 * kleiner Schrein mit Kerzen und ein Wegweiser, dessen Arme in alle Richtungen ins Nichts zeigen; im Osten das Ende einer
 * Brücke, über die einst die Pilger kamen.
 *
 * <p>Eigene Koordinaten: y = 0 ist die Wiese (Fußboden y = -1); die Tür des Hauses liegt im Süden (+z).
 */
final class PilgrimRest {
    static final BlockPos CHEST = new BlockPos(-3, 0, -2);

    private PilgrimRest() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.PILGRIM_REST, "pilgerrast", "Pilgrim's Rest", "Pilgerrast", 3, Wonders.Ground.AIR, false,
                PilgrimRest::plan, PilgrimRest::build, origin -> piece(origin, Rotation.NONE, 0x7B31L),
                new double[][] {Wonders.view(-13, 7, 13, 0, 1, 0), Wonders.view(14, -6, -11, 0, -2, 0), Wonders.view(1.5, 1.6, 1.5, -2, 0.5, -2),
                        Wonders.view(4, 1.7, 9, 0, 1, 5), Wonders.view(13, 3, 2, 7, 0, 0)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.sky(context, terrain, seed, AbyssTerrain.BOTTOM + 40, AbyssTerrain.TOP - 30, 11, 3);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.PILGRIM_REST, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -15, -20, -15, 18, 14, 15));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Inn(b).build();
    }

    private static final class Inn {
        private final VillageBuilder b;
        private final Kit.Wood dark = Kit.darkOak();

        Inn(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            for (int x = -13; x <= 16; x++) {
                for (int z = -13; z <= 13; z++) {
                    for (int y = -18; y <= 12; y++) {
                        if (!this.b.get(x, y, z).isAir()) {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
            Kit.floatingRock(this.b, 0, 0, 10.5, 13, Kit.s(Blocks.GRASS_BLOCK), Kit.s(Blocks.DIRT), Kit.s(AbyssBlocks.CHAOS_STONE.base().get()),
                    Kit.s(AbyssBlocks.WORLD_SEAM.get()), 0.03f);
            this.house();
            this.inside();
            this.yard();
            this.bridge();
            Kit.mob(this.b, ModEntities.UMBRER.get(), -1, 0, 0, Direction.SOUTH);
        }

        /** Das Fachwerkhaus: ein Sockel aus Bruchstein, Balken aus Schwarzeiche, weiße Gefache, ein steiles Dach, ein Kamin. */
        private void house() {
            int x0 = -5, x1 = 5, z0 = -4, z1 = 3;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edgeX = x == x0 || x == x1;
                    boolean edgeZ = z == z0 || z == z1;
                    this.b.set(x, -1, z, edgeX || edgeZ ? Kit.s(Blocks.COBBLESTONE) : Kit.s(Blocks.SPRUCE_PLANKS));
                    for (int y = 0; y <= 4; y++) {
                        BlockState state = Kit.s(Blocks.AIR);
                        if (edgeX || edgeZ) {
                            boolean post = edgeX && edgeZ || (edgeZ && Math.floorMod(x, 3) == 2) || (edgeX && Math.floorMod(z, 3) == 2);
                            if (y == 0) {
                                state = Kit.s(Blocks.COBBLESTONE);
                            } else if (y == 4) {
                                state = this.dark.log(edgeZ ? Direction.Axis.X : Direction.Axis.Z);
                            } else if (post) {
                                state = this.dark.logY();
                            } else {
                                state = Kit.s(Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.WHITE));
                            }
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            this.b.gableAlongX(x0, x1, z0, z1, 4, Blocks.DARK_OAK_STAIRS, Kit.s(Blocks.DARK_OAK_PLANKS), VillageBuilder.slab(Blocks.DARK_OAK_SLAB,
                    SlabType.BOTTOM), Kit.s(Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.WHITE)));
            this.b.door(0, 0, z1, Blocks.DARK_OAK_DOOR, Direction.NORTH);
            BlockState glass = Kit.s(Blocks.GLASS_PANE);
            for (int x : new int[] {-3, 3}) {
                Kit.window(this.b, x, 1, z1, 2, glass);
                Kit.shutter(this.b, x - 1, 1, z1 + 1, Blocks.DARK_OAK_TRAPDOOR, Direction.SOUTH);
                Kit.window(this.b, x, 1, z0, 2, glass);
            }
            Kit.window(this.b, x0, 1, 0, 2, glass);
            Kit.window(this.b, x1, 1, -1, 2, glass);
            // der Kamin an der Westseite
            for (int y = 0; y <= 9; y++) {
                this.b.set(x0 - 1, y, -2, Kit.s(Blocks.COBBLESTONE));
            }
            Kit.campfire(this.b, x0 - 1, 10, -2, Blocks.CAMPFIRE, true);
            // ein Schild aus einem Banner über der Tür
            this.b.set(0, 3, z1 + 1, Blocks.WALL_BANNER.pick(DyeColor.BLUE).defaultBlockState()
                    .setValue(net.minecraft.world.level.block.WallBannerBlock.FACING, Direction.SOUTH));
        }

        /** Drinnen: drei Betten für Pilger, der Herd, eine gedeckte Tafel mit Kuchen, Fässer, die Truhe. */
        private void inside() {
            for (int x : new int[] {2, 4}) {
                this.b.bed(x, 0, -2, Blocks.BED.pick(DyeColor.BROWN), Direction.NORTH);
            }
            this.b.bed(0, 0, -2, Blocks.BED.pick(DyeColor.BLUE), Direction.NORTH);
            // der Herd an der Westwand
            this.b.set(-4, 0, -2, Kit.s(Blocks.COBBLESTONE));
            Kit.campfire(this.b, -4, 0, -1, Blocks.CAMPFIRE, true);
            this.b.set(-4, 1, -1, Kit.s(Blocks.COBBLESTONE_WALL));
            this.b.set(-4, 0, 0, Kit.s(Blocks.COBBLESTONE));
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("pilgrim_rest"));
            Kit.lootBarrel(this.b, -4, 0, 2, Kit.loot("pilgrim_rest_pantry"));
            Kit.barrel(this.b, -3, 0, 2, Direction.UP);
            // die Tafel
            for (int x = 1; x <= 3; x++) {
                Kit.table(this.b, x, 0, 0, this.dark);
            }
            this.b.set(1, 1, 0, Kit.s(Blocks.CAKE));
            Kit.candles(this.b, 3, 1, 0, Blocks.CANDLE, 2, true);
            Kit.chair(this.b, 1, 0, 1, this.dark, Direction.NORTH);
            Kit.chair(this.b, 3, 0, 1, this.dark, Direction.NORTH);
            Kit.chair(this.b, 4, 0, 0, this.dark, Direction.WEST);
            this.b.hangingLantern(0, 4, 0, Blocks.LANTERN);
            this.b.hangingLantern(3, 4, -1, Blocks.LANTERN);
        }

        /** Vor dem Haus: Bank, Brunnen, Schrein, Wegweiser, Laternen, Blumen. */
        private void yard() {
            // die Bank an der Hauswand
            Kit.chair(this.b, -2, 0, 4, this.dark, Direction.SOUTH);
            Kit.chair(this.b, 2, 0, 4, this.dark, Direction.SOUTH);
            for (int x : new int[] {-1, 1}) {
                this.b.set(x, 0, 5, this.dark.fence().defaultBlockState());
                this.b.set(x, 1, 5, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            }
            // der Brunnen
            int wx = -5, wz = 7;
            for (int x = wx - 1; x <= wx + 1; x++) {
                for (int z = wz - 1; z <= wz + 1; z++) {
                    boolean center = x == wx && z == wz;
                    this.b.set(x, -1, z, center ? Kit.s(Blocks.WATER) : Kit.s(Blocks.COBBLESTONE));
                    this.b.set(x, -2, z, center ? Kit.s(Blocks.WATER) : Kit.s(Blocks.COBBLESTONE));
                    this.b.set(x, -3, z, Kit.s(Blocks.COBBLESTONE));
                    if (!center) {
                        this.b.set(x, 0, z, Math.abs(x - wx) + Math.abs(z - wz) == 2 ? this.dark.fence().defaultBlockState()
                                : VillageBuilder.slab(Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM));
                    }
                }
            }
            for (int[] p : new int[][] {{wx - 1, wz - 1}, {wx + 1, wz - 1}, {wx - 1, wz + 1}, {wx + 1, wz + 1}}) {
                this.b.set(p[0], 1, p[1], this.dark.fence().defaultBlockState());
            }
            for (int x = wx - 1; x <= wx + 1; x++) {
                for (int z = wz - 1; z <= wz + 1; z++) {
                    this.b.set(x, 2, z, VillageBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
                }
            }
            // der Schrein: ein Pfeiler mit einer Laterne, Kerzen, Blumen
            int sx = 5, sz = 7;
            this.b.set(sx, 0, sz, Kit.s(Blocks.CHISELED_STONE_BRICKS));
            this.b.set(sx, 1, sz, Kit.s(Blocks.STONE_BRICK_WALL));
            this.b.set(sx, 2, sz, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            Kit.candles(this.b, sx - 1, 0, sz, Blocks.DYED_CANDLE.pick(DyeColor.WHITE), 3, true);
            Kit.candles(this.b, sx + 1, 0, sz, Blocks.DYED_CANDLE.pick(DyeColor.WHITE), 2, true);
            Kit.plant(this.b, sx, 0, sz + 1, Kit.s(Blocks.LILY_OF_THE_VALLEY));
            Kit.plant(this.b, sx - 1, 0, sz + 1, Kit.s(Blocks.POPPY));
            // der Wegweiser: Arme aus Falltüren in alle Richtungen
            int px = 0, pz = 8;
            for (int y = 0; y <= 3; y++) {
                this.b.set(px, y, pz, this.dark.fence().defaultBlockState());
            }
            for (Direction d : new Direction[] {Direction.EAST, Direction.WEST, Direction.NORTH}) {
                int y = d == Direction.NORTH ? 3 : d == Direction.EAST ? 2 : 1;
                this.b.set(px + d.getStepX(), y, pz + d.getStepZ(), Blocks.DARK_OAK_TRAPDOOR.defaultBlockState()
                        .setValue(TrapDoorBlock.FACING, d).setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.HALF, Half.TOP));
            }
            // Blumen auf der Wiese
            for (int x = -9; x <= 9; x++) {
                for (int z = -9; z <= 9; z++) {
                    if (this.b.get(x, -1, z).is(Blocks.GRASS_BLOCK) && this.b.get(x, 0, z).isAir() && this.b.chance(x, 15, z, 0.12f)) {
                        this.b.set(x, 0, z, Math.floorMod(x + z, 3) == 0 ? Kit.s(Blocks.CORNFLOWER) : Kit.s(Blocks.SHORT_GRASS));
                    }
                }
            }
        }

        /** Im Osten das Ende einer Brücke: Bohlen auf Balken, ein Geländer aus Ketten, abgerissen über dem Nichts. */
        private void bridge() {
            for (int x = 8; x <= 15; x++) {
                if (x == 13 || x == 15 && this.b.chance(x, 1, 0, 0.5f)) {
                    continue;
                }
                this.b.set(x, -1, 0, VillageBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
                this.b.set(x, -1, 1, VillageBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.TOP));
                if (x % 3 == 2) {
                    for (int z : new int[] {-1, 2}) {
                        this.b.set(x, 0, z, Kit.s(Blocks.SPRUCE_FENCE));
                        this.b.set(x, -1, z, Kit.s(Blocks.SPRUCE_FENCE));
                    }
                }
            }
            this.b.set(8, 0, -1, Kit.s(Blocks.SPRUCE_FENCE));
            this.b.set(8, 1, -1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        }
    }
}
