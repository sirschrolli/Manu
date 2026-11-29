package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Lebkuchenhaus (seit 2.0): mitten im Glimmerwald ein Häuschen aus Lebkuchen – Wände aus Terrakotta, mit Zuckerguss
 * gesäumt und mit bunten Gummibonbons besetzt, ein Dach aus Schokolade mit weißem First, Fenster aus Kandiszucker und
 * Zuckerstangen an den Ecken und neben der roten Tür. Ein Zaun aus Zuckerstangen umgibt den Garten mit riesigen Lutschern,
 * ein Weg aus Keksen führt zur Tür. Drinnen haust die Hexe: der große Ofen mit Kamin, ein Kessel, Tränke, ihr Bett – und
 * ein Käfig, in dem die Truhe steht.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden (Fußboden y = -1); die Tür liegt im Süden.
 */
final class GingerbreadHouse {
    static final int X0 = -4, X1 = 4, Z0 = -3, Z1 = 5, TOP = 4;
    static final BlockPos CHEST = new BlockPos(2, 0, 2);
    static final double PAD = 12.0;

    private GingerbreadHouse() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.GINGERBREAD_HOUSE, "lebkuchenhaus", "Gingerbread House", "Lebkuchenhaus", 3, Wonders.Ground.LAND, false,
                GingerbreadHouse::plan, GingerbreadHouse::build, origin -> piece(origin, Rotation.NONE, 0x9A31L),
                new double[][] {Wonders.view(-12, 7, 15, 0, 3, 1), Wonders.view(10, 3.5, 14, 0, 2.5, 4), Wonders.view(-2.5, 1.6, 3.5, 1, 0.8, -1.5),
                        Wonders.view(2.5, 1.6, 4, -2, 0.6, -1.5), Wonders.view(-9, 12, -12, 0, 5, 1)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 9, 3);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        return new SitePiece(SiteKind.GINGERBREAD_HOUSE, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, -6, -r, r, 16, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new House(b).build();
    }

    private static final class House {
        private final VillageBuilder b;

        House(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.pad(this.b, PAD, Kit.s(FaeBlocks.FAE_GRASS.get()), Kit.s(FaeBlocks.FAE_SOIL.get()), 14);
            this.walls();
            this.roof();
            this.chimney();
            this.inside();
            this.garden();
            Kit.mob(this.b, io.github.sirschrolli.kingdomsatwar.registry.ModEntities.WITCH.get(), -1, 0, 1, Direction.SOUTH);
        }

        private static BlockState concrete(DyeColor color) {
            return Kit.s(Blocks.CONCRETE.pick(color));
        }

        /** Zuckerstange: rot und weiß im Wechsel. */
        private static BlockState cane(int y) {
            return concrete(Math.floorMod(y, 2) == 0 ? DyeColor.RED : DyeColor.WHITE);
        }

        /** Die Wände: Lebkuchen mit Zuckergussband oben, Tropfen darunter, Gummibonbons; Zuckerstangen an den Ecken. */
        private void walls() {
            DyeColor[] drops = {DyeColor.LIME, DyeColor.PINK, DyeColor.LIGHT_BLUE, DyeColor.YELLOW, DyeColor.ORANGE};
            for (int x = X0; x <= X1; x++) {
                for (int z = Z0; z <= Z1; z++) {
                    boolean edgeX = x == X0 || x == X1;
                    boolean edgeZ = z == Z0 || z == Z1;
                    this.b.set(x, -1, z, concrete((x + z & 1) == 0 ? DyeColor.PINK : DyeColor.WHITE));
                    for (int y = 0; y <= TOP; y++) {
                        BlockState state = Kit.s(Blocks.AIR);
                        if (edgeX && edgeZ) {
                            state = cane(y);
                        } else if (edgeX || edgeZ) {
                            if (y == TOP) {
                                state = concrete(DyeColor.WHITE);
                            } else if (y == TOP - 1 && this.b.chance(x, 7, z, 0.45f)) {
                                state = concrete(DyeColor.WHITE);
                            } else if (y >= 1 && this.b.chance(x, y + 9, z, 0.12f)) {
                                state = concrete(drops[Math.floorMod(x * 3 + y * 5 + z * 7, drops.length)]);
                            } else {
                                state = Kit.s(Blocks.TERRACOTTA);
                            }
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            // die Tür im Süden, darüber ein Bogen aus Zuckerguss
            this.b.door(0, 0, Z1, Blocks.MANGROVE_DOOR, Direction.NORTH);
            this.b.set(0, 2, Z1, concrete(DyeColor.WHITE));
            // Fenster aus Kandiszucker, mit Zuckerguss gerahmt
            for (int x : new int[] {-2, 2}) {
                this.window(x, Z1, DyeColor.ORANGE);
            }
            this.window(X0, 1, DyeColor.YELLOW);
            this.window(X1, 1, DyeColor.YELLOW);
            // zwei große Zuckerstangen am Weg vor der Tür, die Haken nach außen
            for (int s = -1; s <= 1; s += 2) {
                for (int y = 0; y <= 4; y++) {
                    this.b.set(s, y, Z1 + 2, cane(y + 1));
                }
                this.b.set(s * 2, 4, Z1 + 2, cane(6));
                this.b.set(s * 2, 3, Z1 + 2, cane(7));
            }
        }

        private void window(int x, int z, DyeColor color) {
            for (int y = 1; y <= 2; y++) {
                this.b.set(x, y, z, Kit.s(Blocks.STAINED_GLASS_PANE.pick(color)));
            }
        }

        /** Das Dach: Schokolade mit Zuckergussrand und einem weißen First. */
        private void roof() {
            Block chocolate = Blocks.CONCRETE_STAIRS.pick(DyeColor.BROWN);
            Block icing = Blocks.CONCRETE_STAIRS.pick(DyeColor.WHITE);
            this.b.gableAlongX(X0, X1, Z0, Z1, TOP, chocolate, concrete(DyeColor.WHITE),
                    VillageBuilder.slab(Blocks.CONCRETE_SLAB.pick(DyeColor.WHITE), SlabType.BOTTOM), Kit.s(Blocks.TERRACOTTA));
            // Zuckerguss an der Traufe und an den Giebelkanten
            for (int x = X0 - 1; x <= X1 + 1; x++) {
                this.b.set(x, TOP, Z0 - 1, VillageBuilder.stairs(icing, Direction.SOUTH, Half.BOTTOM));
                this.b.set(x, TOP, Z1 + 1, VillageBuilder.stairs(icing, Direction.NORTH, Half.BOTTOM));
            }
            for (int i = 1; ; i++) {
                int front = Z0 - 1 + i;
                int back = Z1 + 1 - i;
                if (front >= back) {
                    break;
                }
                for (int x : new int[] {X0 - 1, X1 + 1}) {
                    this.b.set(x, TOP + i, front, VillageBuilder.stairs(icing, Direction.SOUTH, Half.BOTTOM));
                    this.b.set(x, TOP + i, back, VillageBuilder.stairs(icing, Direction.NORTH, Half.BOTTOM));
                }
            }
            // ein paar Bonbons auf dem Dach
            for (int[] p : new int[][] {{-2, 6, -1}, {3, 7, 0}, {1, 6, 4}}) {
                this.b.set(p[0], p[1], p[2], concrete(p[0] > 0 ? DyeColor.PINK : DyeColor.LIME));
            }
        }

        /** Der Kamin über dem Ofen an der Rückwand, oben raucht es. */
        private void chimney() {
            for (int y = 0; y <= 10; y++) {
                this.b.set(0, y, Z0, Kit.s(Blocks.BRICKS));
            }
            this.b.set(0, 11, Z0, Kit.s(Blocks.CAMPFIRE));
        }

        /** Drinnen: der Ofen, Kessel und Braustand, Bett, Regal mit Kuchen, eine Laterne und der Käfig mit der Truhe. */
        private void inside() {
            this.b.set(0, 0, Z0 + 1, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.SOUTH).setValue(FurnaceBlock.LIT, true));
            for (int x : new int[] {-1, 1}) {
                this.b.set(x, 0, Z0 + 1, Kit.s(Blocks.BRICKS));
                this.b.set(x, 1, Z0 + 1, VillageBuilder.slab(Blocks.BRICK_SLAB, SlabType.BOTTOM));
            }
            this.b.set(0, 1, Z0 + 1, Kit.s(Blocks.BRICKS));
            this.b.set(0, 2, Z0 + 1, VillageBuilder.slab(Blocks.BRICK_SLAB, SlabType.BOTTOM));
            this.b.set(-2, 0, -1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            this.b.set(-3, 0, -2, Kit.s(Blocks.BREWING_STAND));
            this.b.set(-3, 0, 0, Kit.s(Blocks.SPRUCE_PLANKS));
            this.b.set(-3, 1, 0, Kit.s(Blocks.CAKE));
            Kit.lootBarrel(this.b, -3, 0, 1, Kit.loot("gingerbread_house_pantry"));
            this.b.bed(-3, 0, 4, Blocks.BED.pick(DyeColor.PURPLE), Direction.NORTH);
            Kit.facing(this.b, 3, 0, -2, Blocks.LECTERN, Direction.WEST);
            this.b.set(3, 0, -1, Kit.s(Blocks.BOOKSHELF));
            // der Käfig: Eisenstäbe um die Truhe
            for (int x = 1; x <= 3; x++) {
                for (int z = 1; z <= 3; z++) {
                    boolean inner = x == 2 && z == 2;
                    for (int y = 0; y <= 2; y++) {
                        if (!inner) {
                            this.b.set(x, y, z, Kit.s(Blocks.IRON_BARS));
                        }
                    }
                    this.b.set(x, 3, z, Kit.s(Blocks.IRON_BARS));
                }
            }
            // vorn eine eiserne Käfigtür; davor auf dem Boden der Hebel, der sie öffnet
            this.b.door(2, 0, 3, Blocks.IRON_DOOR, Direction.NORTH);
            this.b.set(2, 0, 4, Blocks.LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE,
                    net.minecraft.world.level.block.state.properties.AttachFace.FLOOR).setValue(net.minecraft.world.level.block.LeverBlock.FACING, Direction.SOUTH));
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("gingerbread_house"));
            this.b.set(2, 1, 2, Kit.s(Blocks.COBWEB));
            this.b.hangingLantern(-1, 3, 2, Blocks.LANTERN);
        }

        /** Der Garten: ein Zaun aus Zuckerstangen, riesige Lutscher, Gummibonbon-Büsche und ein Weg aus Keksen. */
        private void garden() {
            for (int x = -7; x <= 7; x++) {
                for (int z = -5; z <= 9; z++) {
                    boolean edge = x == -7 || x == 7 || z == -5 || z == 9;
                    if (!edge) {
                        continue;
                    }
                    if (z == 9 && x == 0) {
                        this.b.set(x, 0, z, Blocks.MANGROVE_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.SOUTH));
                        continue;
                    }
                    this.b.set(x, 0, z, Kit.s(Math.floorMod(x + z, 2) == 0 ? Blocks.MANGROVE_FENCE : Blocks.BIRCH_FENCE));
                }
            }
            for (int z = Z1 + 1; z <= 9; z++) {
                this.b.set(0, -1, z, Kit.s(Math.floorMod(z, 2) == 0 ? Blocks.MUD_BRICKS : Blocks.PACKED_MUD));
                if (z >= Z1 + 2) {
                    this.b.set(-1, -1, z, Kit.s(Blocks.PACKED_MUD));
                    this.b.set(1, -1, z, Kit.s(Blocks.PACKED_MUD));
                }
            }
            this.lollipop(-6, 7, DyeColor.PINK, DyeColor.WHITE);
            this.lollipop(6, 8, DyeColor.LIGHT_BLUE, DyeColor.WHITE);
            this.lollipop(-6, -4, DyeColor.LIME, DyeColor.YELLOW);
            DyeColor[] gum = {DyeColor.RED, DyeColor.LIME, DyeColor.YELLOW, DyeColor.PURPLE, DyeColor.ORANGE, DyeColor.PINK};
            int[][] drops = {{-6, 2}, {6, 3}, {5, -4}, {-3, 8}, {3, 8}, {7, 0}};
            for (int i = 0; i < drops.length; i++) {
                this.b.set(drops[i][0], 0, drops[i][1], concrete(gum[i]));
                this.b.set(drops[i][0], 1, drops[i][1], VillageBuilder.slab(Blocks.CONCRETE_SLAB.pick(gum[i]), SlabType.BOTTOM));
            }
            for (int x = -6; x <= 6; x++) {
                for (int z = -4; z <= 8; z++) {
                    if (x >= X0 - 1 && x <= X1 + 1 && z >= Z0 - 1 && z <= Z1 + 2 || Math.abs(x) <= 1 || !this.b.chance(x, 70, z, 0.1f)) {
                        continue;
                    }
                    Kit.plant(this.b, x, 0, z, Kit.s(this.b.chance(x, 71, z, 0.5f) ? FaeBlocks.FAE_ROSE.get() : FaeBlocks.MOONBELL.get()));
                }
            }
        }

        /** Ein riesiger Lutscher: ein weißer Stiel, oben eine runde Scheibe mit Spirale (zwei Farben). */
        private void lollipop(int cx, int cz, DyeColor a, DyeColor c) {
            for (int y = 0; y <= 2; y++) {
                this.b.set(cx, y, cz, Kit.s(Blocks.BIRCH_FENCE));
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    boolean ring = Math.abs(dx) + Math.abs(dy) == 1;
                    this.b.set(cx + dx, 4 + dy, cz, concrete(dx == 0 && dy == 0 ? a : ring ? c : a));
                }
            }
        }
    }
}
