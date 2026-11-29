package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.abyss.AbyssTerrain;
import io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Verkehrte Haus (seit 2.0): unter einem treibenden Erdbrocken hängt ein Haus kopfüber – das Dach zeigt nach unten,
 * Truhe, Regale, Ofen und Werkbank kleben an der Decke, die Laternen stehen auf dem Kopf. Oben auf dem Brocken wächst
 * Gras mit Blumen und einem Brunnen, durch dessen Schacht eine Leiter hinab ins Haus führt. Wer hinuntersteigt, landet im
 * Dachstuhl. Plagegeister umschwirren den Brocken.
 *
 * <p>Eigene Koordinaten: y = 0 ist die Oberfläche des Brockens (Fußboden y = -1); das Haus hängt darunter.
 */
final class InvertedHouse {
    /** Die Unterseite des Brockens (dort hängt der Boden des Hauses). */
    static final int CEIL = -4;
    static final BlockPos CHEST = new BlockPos(2, CEIL - 1, -2);

    private InvertedHouse() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.INVERTED_HOUSE, "verkehrtes_haus", "Inverted House", "Verkehrtes Haus", 3, Wonders.Ground.AIR, false,
                InvertedHouse::plan, InvertedHouse::build, origin -> piece(origin, Rotation.NONE, 0x7B11L),
                new double[][] {Wonders.view(-14, -9, 13, 0, -7, 0), Wonders.view(12, 7, -11, 0, -1, 0), Wonders.view(0.5, -9.5, 0.5, 1, -5, -2),
                        Wonders.view(-11, -16, -9, 0, -9, 0), Wonders.view(4, 2, 6, 0, 0, 0)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.sky(context, terrain, seed, AbyssTerrain.BOTTOM + 40, AbyssTerrain.TOP - 30, 10, 3);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.INVERTED_HOUSE, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -14, -22, -14, 14, 10, 14));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new House(b).build();
    }

    private static final class House {
        private final VillageBuilder b;
        private final Kit.Wood spruce = Kit.spruce();

        House(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            for (int x = -12; x <= 12; x++) {
                for (int z = -12; z <= 12; z++) {
                    for (int y = -20; y <= 8; y++) {
                        if (!this.b.get(x, y, z).isAir()) {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
            this.clod();
            this.house();
            this.inside();
            this.top();
            Kit.mob(this.b, ModEntities.VEX.get(), 7, -6, 6, Direction.WEST);
            Kit.mob(this.b, ModEntities.VEX.get(), -6, 3, -5, Direction.EAST);
        }

        /** Der Brocken: oben Gras, darunter Erde und Chaosgestein, unten flach, wo das Haus hängt, sonst zerklüftet. */
        private void clod() {
            double r = 8.5;
            for (int x = -10; x <= 10; x++) {
                for (int z = -10; z <= 10; z++) {
                    double d = Math.sqrt(x * x + z * z) + (this.b.noise(x, 3, z) - 0.5) * 1.6;
                    if (d > r) {
                        continue;
                    }
                    boolean underHouse = Math.abs(x) <= 5 && Math.abs(z) <= 4;
                    int bottom = underHouse ? CEIL : CEIL - (int) Math.round((1.0 - d / r) * 4 + this.b.noise(x, 4, z) * 2);
                    for (int y = -1; y >= bottom; y--) {
                        BlockState state = y == -1 ? Kit.s(Blocks.GRASS_BLOCK) : y >= -3 ? Kit.s(Blocks.DIRT)
                                : Kit.s(AbyssBlocks.CHAOS_STONE.base().get());
                        this.b.set(x, y, z, state);
                    }
                    // Wurzeln hängen unten heraus
                    if (!underHouse && this.b.chance(x, 5, z, 0.15f)) {
                        this.b.set(x, bottom - 1, z, Kit.s(Blocks.HANGING_ROOTS));
                    }
                }
            }
        }

        /**
         * Das Haus kopfüber: Wände aus Brettern in einem Rahmen aus Stämmen, Fenster, und das Dach als umgekehrter Giebel
         * nach unten (Treppen mit der Oberseite nach unten).
         */
        private void house() {
            int x0 = -5, x1 = 5, z0 = -4, z1 = 4;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edgeX = x == x0 || x == x1;
                    boolean edgeZ = z == z0 || z == z1;
                    this.b.set(x, CEIL, z, Kit.s(Blocks.SPRUCE_PLANKS));
                    for (int h = 1; h <= 4; h++) {
                        int y = CEIL - h;
                        BlockState state = Kit.s(Blocks.AIR);
                        if (edgeX && edgeZ) {
                            state = this.spruce.logY();
                        } else if (h == 4 && (edgeX || edgeZ)) {
                            state = this.spruce.log(edgeZ ? Direction.Axis.X : Direction.Axis.Z);
                        } else if (edgeX || edgeZ) {
                            state = Kit.s(Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.WHITE));
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            // das umgekehrte Dach: Reihe um Reihe nach unten und nach innen, der First ganz unten
            for (int i = 0; ; i++) {
                int front = z0 - 1 + i;
                int back = z1 + 1 - i;
                int y = CEIL - 5 - i;
                if (front > back) {
                    break;
                }
                for (int x = x0 - 1; x <= x1 + 1; x++) {
                    if (front == back) {
                        this.b.set(x, y, front, Kit.s(Blocks.DARK_OAK_PLANKS));
                        continue;
                    }
                    this.b.set(x, y, front, VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, Half.TOP));
                    this.b.set(x, y, back, VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, Direction.NORTH, Half.TOP));
                }
                if (i >= 1) {
                    for (int z = front + 1; z < back; z++) {
                        this.b.set(x0, y, z, Kit.s(Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.WHITE)));
                        this.b.set(x1, y, z, Kit.s(Blocks.DYED_TERRACOTTA.pick(net.minecraft.world.item.DyeColor.WHITE)));
                    }
                }
            }
            // Fenster und eine offene Tür (die Tür selbst ist längst herausgefallen)
            BlockState glass = Kit.s(Blocks.GLASS_PANE);
            for (int x : new int[] {-3, 3}) {
                Kit.window(this.b, x, CEIL - 3, z1, 2, glass);
                Kit.window(this.b, x, CEIL - 3, z0, 2, glass);
            }
            Kit.window(this.b, x0, CEIL - 3, 0, 2, glass);
            Kit.window(this.b, x1, CEIL - 3, 0, 2, glass);
            this.b.set(0, CEIL - 1, z1, Kit.s(Blocks.AIR));
            this.b.set(0, CEIL - 2, z1, Kit.s(Blocks.AIR));
            // ein Schornstein, der nach unten zeigt
            for (int y = CEIL - 8; y >= CEIL - 11; y--) {
                this.b.set(3, y, -2, Kit.s(Blocks.BRICKS));
            }
            this.b.set(3, CEIL - 12, -2, Kit.s(Blocks.CAMPFIRE).setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
        }

        /** Drinnen kleben die Möbel an der Decke: Truhe, Regale, Ofen, Werkbank, ein Fass; die Laternen stehen kopf. */
        private void inside() {
            int y = CEIL - 1;
            // die Truhe klebt kopfüber am Boden – ein Truhendeckel ginge so nicht auf, darum eine Kiste (ein Fass), die sich öffnen lässt
            Kit.lootBarrel(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Kit.loot("inverted_house"));
            for (int x = -4; x <= -2; x++) {
                this.b.set(x, y, -3, Kit.s(Blocks.BOOKSHELF));
                this.b.set(x, y - 1, -3, Kit.s(Blocks.BOOKSHELF));
            }
            Kit.facing(this.b, 4, y, -3, Blocks.FURNACE, Direction.SOUTH);
            this.b.set(4, y, 3, Kit.s(Blocks.CRAFTING_TABLE));
            Kit.barrel(this.b, -4, y, 3, Direction.DOWN);
            Kit.lootBarrel(this.b, -4, y - 1, 3, Kit.loot("inverted_house_pantry"));
            this.b.set(0, y, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            this.b.set(-2, y, 2, VillageBuilder.stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH, Half.TOP));
            this.b.set(-1, y, 2, Kit.s(Blocks.SPRUCE_FENCE));
            this.b.set(-1, y - 1, 2, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(net.minecraft.world.level.block.TrapDoorBlock.HALF, Half.TOP));
            this.b.set(2, y, 1, Blocks.POTTED_RED_TULIP.defaultBlockState());
            // der Schacht vom Brunnen hinab durch Brocken und Hausboden, eine Leiter an einem Pfosten bis in den Dachstuhl
            for (int yy = -1; yy >= CEIL; yy--) {
                this.b.set(0, yy, -1, Kit.s(Blocks.AIR));
            }
            for (int yy = CEIL - 1; yy >= CEIL - 7; yy--) {
                this.b.set(0, yy, -2, Kit.s(Blocks.SPRUCE_PLANKS));
            }
            this.b.ladder(0, CEIL - 7, -1, -1, Direction.SOUTH);
        }

        /** Oben auf dem Brocken: Blumen, ein Brunnenrand aus Bruchstein mit Dach – der Schacht führt hinab. */
        private void top() {
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    if (this.b.get(x, -1, z).is(Blocks.GRASS_BLOCK) && this.b.get(x, 0, z).isAir() && this.b.chance(x, 6, z, 0.18f)) {
                        BlockState flower = switch (Math.floorMod(x * 7 + z * 3, 5)) {
                            case 0 -> Kit.s(Blocks.POPPY);
                            case 1 -> Kit.s(Blocks.DANDELION);
                            case 2 -> Kit.s(Blocks.CORNFLOWER);
                            case 3 -> Kit.s(Blocks.SHORT_GRASS);
                            default -> Kit.s(Blocks.OXEYE_DAISY);
                        };
                        this.b.set(x, 0, z, flower);
                    }
                }
            }
            // der Brunnenrand, vorn offen: dort steigt man in den Schacht (über den Rand käme man nicht)
            for (int[] d : new int[][] {{1, -1}, {-1, -1}, {0, -2}, {1, 0}, {-1, 0}, {1, -2}, {-1, -2}}) {
                this.b.set(d[0], 0, d[1], Kit.s(Blocks.COBBLESTONE_WALL));
            }
            this.b.set(0, 0, -1, Kit.s(Blocks.AIR));
            this.b.set(0, 0, 0, Kit.s(Blocks.AIR));
            for (int[] p : new int[][] {{1, 0}, {-1, 0}, {1, -2}, {-1, -2}}) {
                this.b.set(p[0], 1, p[1], Kit.s(Blocks.SPRUCE_FENCE));
            }
            for (int x = -1; x <= 1; x++) {
                for (int z = -2; z <= 0; z++) {
                    this.b.set(x, 2, z, Kit.s(Blocks.SPRUCE_SLAB));
                }
            }
            // die Laterne auf dem Rand (über dem Schacht hinge sie im Weg)
            this.b.set(1, 1, -1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            // ein kleiner Baum am Rand
            for (int y = 0; y <= 3; y++) {
                this.b.set(-5, y, 3, Kit.s(Blocks.OAK_LOG));
            }
            for (int x = -7; x <= -3; x++) {
                for (int z = 1; z <= 5; z++) {
                    for (int y = 3; y <= 5; y++) {
                        double d = Math.sqrt((x + 5) * (x + 5) + (z - 3) * (z - 3) + (y - 4) * (y - 4) * 1.5);
                        if (d <= 2.3 && this.b.get(x, y, z).isAir()) {
                            this.b.set(x, y, z, Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
                        }
                    }
                }
            }
        }
    }
}
