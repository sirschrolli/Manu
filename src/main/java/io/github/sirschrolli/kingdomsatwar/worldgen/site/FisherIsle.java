package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.block.crop.SeaGrapeBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.SeaWoods;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Fischerinsel (seit 2.0): eine kleine Sandinsel mitten im Urmeer mit zwei Palmen, der Hütte eines Fischers auf
 * Pfählen am Ufer – Wände aus Tangholz, ein Dach aus getrocknetem Seetang – und einem Steg, an dem ein Boot liegt. Netze
 * trocknen auf Gestellen, im Räucherofen hängt der Fang. Vor der Insel liegt unter Wasser das Meertraubenfeld des
 * Fischers, eine Sandterrasse mit Reihen von Meertrauben, an den Ecken Bojen. Eine Meerjungfrau kommt an den Steg.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Strand (Fußboden y = -1); das Wasser steht bis y = -2.
 */
final class FisherIsle {
    static final BlockPos CHEST = new BlockPos(6, 1, 8);
    /** Das Meertraubenfeld: eine Sandterrasse unter Wasser westlich der Insel. */
    static final int FIELD_X0 = -17, FIELD_X1 = -12, FIELD_Z0 = -7, FIELD_Z1 = -2, FIELD_Y = -7;

    private FisherIsle() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.FISHER_ISLE, "fischerinsel", "Fisher Isle", "Fischerinsel", 3, Wonders.Ground.WATER, false,
                FisherIsle::plan, FisherIsle::build, origin -> piece(origin.above(1), Rotation.NONE, 0x8A21L),
                new double[][] {Wonders.view(-19, 10, 18, 0, 0, 2), Wonders.view(16, 7, -14, 0, 0, 1), Wonders.view(2.5, 2.6, 5.5, 6, 1, 8),
                        Wonders.view(-10.5, -3.5, -9.5, -14.5, -6.5, -4.5), Wonders.view(-1, 1.6, 21, 2, 1, 3)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos water = Kit.openWater(context, terrain, 16, 6);
        return water == null ? Optional.empty() : Kit.stub(piece(water.above(1), Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.FISHER_ISLE, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -18, -62, -18, 18, 14, 24));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Isle(b).build();
    }

    private static final class Isle {
        private final VillageBuilder b;
        private final Kit.Wood kelp = Kit.Wood.sea(SeaWoods.KELP, Kit.spruce());

        Isle(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.island();
            this.palm(-5, -3, 1);
            this.palm(4, -5, -1);
            this.hut();
            this.pier();
            this.nets();
            this.field();
            Kit.mob(this.b, ModEntities.MERMAID.get(), 3, -4, 21, Direction.NORTH);
            Kit.mob(this.b, ModEntities.GIANT_CRAB.get(), -3, 0, -6, Direction.EAST);
        }

        /** Füllt eine Säule von {@code top} abwärts bis auf den Grund mit Sand (oben) und Sandstein. */
        private void column(int x, int z, int top) {
            for (int y = top; y >= -60; y--) {
                if (y < top - 1 && VillageBuilder.isSolidGround(this.b.get(x, y, z))) {
                    break;
                }
                this.b.set(x, y, z, y >= top - 2 ? Kit.s(Blocks.SAND) : Kit.s(Blocks.SANDSTONE));
            }
        }

        /** Die Insel: Sand über Sandstein bis zum Grund, der Rand flach ins Wasser auslaufend, etwas Gras in der Mitte. */
        private void island() {
            for (int x = -12; x <= 12; x++) {
                for (int z = -14; z <= 10; z++) {
                    double d = Math.sqrt(x * x + (z + 2) * (z + 2) * 1.15) + (Kit.smooth(this.b, x, z, 3.0, 5) - 0.5) * 1.6;
                    if (d > 10.5) {
                        continue;
                    }
                    int top = d <= 7.0 ? -1 : -1 - (int) Math.round((d - 7.0) / 3.5 * 3);
                    this.column(x, z, top);
                    for (int y = top + 1; y <= 12; y++) {
                        this.b.set(x, y, z, y <= -2 ? Kit.s(Blocks.WATER) : Kit.s(Blocks.AIR));
                    }
                    if (d < 4.5 && this.b.chance(x, 6, z, 0.55f)) {
                        this.b.set(x, -1, z, Kit.s(Blocks.GRASS_BLOCK));
                        if (this.b.chance(x, 7, z, 0.4f)) {
                            this.b.set(x, 0, z, Kit.s(Blocks.SHORT_GRASS));
                        }
                    }
                }
            }
        }

        /** Eine Palme: ein gebogener Stamm, oben ein Stern aus Wedeln, die an den Spitzen hängen, und Kakaofrüchte. */
        private void palm(int cx, int cz, int lean) {
            int x = cx;
            int top = 7;
            for (int y = 0; y <= top; y++) {
                if (y == 3 || y == 6) {
                    this.b.set(x, y, cz, Blocks.JUNGLE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                    x += lean;
                }
                this.b.set(x, y, cz, Kit.s(Blocks.JUNGLE_LOG));
            }
            BlockState leaves = Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            this.b.set(x, top + 1, cz, leaves);
            for (Direction d : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                for (int i = 1; i <= 3; i++) {
                    int y = top + 1 - (i == 3 ? 1 : 0);
                    this.b.set(x + d.getStepX() * i, y, cz + d.getStepZ() * i, leaves);
                }
                this.b.set(x + d.getStepX() * 3, top - 1, cz + d.getStepZ() * 3, leaves);
                Direction c = d.getClockWise();
                this.b.set(x + d.getStepX() + c.getStepX(), top + 1, cz + d.getStepZ() + c.getStepZ(), leaves);
                this.b.set(x + (d.getStepX() + c.getStepX()) * 2, top, cz + (d.getStepZ() + c.getStepZ()) * 2, leaves);
            }
            this.b.set(x + 1, top - 1, cz, Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, Direction.WEST).setValue(CocoaBlock.AGE, 2));
            this.b.set(x - 1, top - 1, cz, Blocks.COCOA.defaultBlockState().setValue(CocoaBlock.FACING, Direction.EAST).setValue(CocoaBlock.AGE, 2));
        }

        /** Die Hütte auf Pfählen am Südufer: Tangholz, ein Dach mit First aus getrocknetem Seetang, drinnen Bett, Räucherofen, Truhe. */
        private void hut() {
            int x0 = 1, x1 = 7, z0 = 4, z1 = 9;
            BlockState planks = this.kelp.planks().defaultBlockState();
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edgeX = x == x0 || x == x1;
                    boolean edgeZ = z == z0 || z == z1;
                    this.b.set(x, 0, z, planks);
                    for (int y = 1; y <= 4; y++) {
                        BlockState state = Kit.s(Blocks.AIR);
                        if (edgeX && edgeZ) {
                            state = this.kelp.logY();
                        } else if (edgeX || edgeZ) {
                            state = y == 4 ? this.kelp.log(edgeZ ? Direction.Axis.X : Direction.Axis.Z) : planks;
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            // Pfähle bis auf den Grund
            for (int[] p : new int[][] {{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}, {4, z1}, {x1, 6}}) {
                for (int y = -1; y >= -60; y--) {
                    if (y < -2 && VillageBuilder.isSolidGround(this.b.get(p[0], y, p[1]))) {
                        break;
                    }
                    this.b.set(p[0], y, p[1], this.kelp.logY());
                }
            }
            this.b.gableAlongX(x0, x1, z0, z1, 4, this.kelp.stairs(), Kit.s(Blocks.DRIED_KELP_BLOCK), Kit.s(Blocks.DRIED_KELP_BLOCK), planks);
            this.b.door(x0, 1, 6, this.kelp.door(), Direction.EAST);
            this.b.set(x0 - 1, 0, 6, VillageBuilder.stairs(this.kelp.stairs(), Direction.EAST, Half.BOTTOM));
            Kit.window(this.b, 4, 2, z0, 1, Kit.s(Blocks.GLASS_PANE));
            Kit.window(this.b, x1, 2, 7, 1, Kit.s(Blocks.GLASS_PANE));
            Kit.window(this.b, 4, 2, z1, 1, Kit.s(Blocks.GLASS_PANE));
            this.b.bed(6, 1, 6, Blocks.BED.pick(DyeColor.CYAN), Direction.NORTH);
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.WEST, Kit.loot("fisher_isle"));
            Kit.facing(this.b, 2, 1, 8, Blocks.SMOKER, Direction.NORTH);
            Kit.lootBarrel(this.b, 3, 1, 8, Kit.loot("fisher_isle_catch"));
            this.b.set(2, 1, 5, Kit.s(Blocks.CRAFTING_TABLE));
            this.b.hangingLantern(4, 3, 6, Blocks.LANTERN);
        }

        /** Der Steg nach Süden an der Hütte vorbei, Laternen auf den Pfosten, an seinem Ende ein kleines Boot. */
        private void pier() {
            for (int z = 4; z <= 21; z++) {
                for (int x = -2; x <= 0; x++) {
                    this.b.set(x, -1, z, this.kelp.slab(SlabType.TOP));
                    if (!this.b.get(x, 0, z).is(this.kelp.stairs())) {
                        this.b.set(x, 0, z, Kit.s(Blocks.AIR));
                    }
                }
                if (z % 4 == 1 && z >= 9) {
                    for (int x : z > 9 ? new int[] {-3, 1} : new int[] {-3}) {
                        for (int y = -1; y >= -60; y--) {
                            if (y < -2 && VillageBuilder.isSolidGround(this.b.get(x, y, z))) {
                                break;
                            }
                            this.b.set(x, y, z, this.kelp.logY());
                        }
                        this.b.set(x, 0, z, this.kelp.fence().defaultBlockState());
                        this.b.set(x, 1, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
                    }
                }
            }
            // ein kleines Boot neben dem Steg, an einem Pfosten vertäut
            for (int z = 14; z <= 18; z++) {
                int half = z == 14 || z == 18 ? 0 : 1;
                for (int x = 3 - half; x <= 3 + half; x++) {
                    this.b.set(x, -2, z, Kit.s(Blocks.DARK_OAK_PLANKS));
                    this.b.set(x, -1, z, half == 0 || Math.abs(x - 3) == half ? VillageBuilder.slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM) : Kit.s(Blocks.AIR));
                }
            }
            this.b.set(3, -1, 16, Kit.s(Blocks.DARK_OAK_FENCE));
            this.b.set(3, 0, 16, Kit.s(Blocks.DARK_OAK_FENCE));
        }

        /** Netze trocknen auf Gestellen am Strand, daneben Fässer, getrockneter Tang und eine Feuerstelle. */
        private void nets() {
            for (int[] r : new int[][] {{-6, 1}, {5, -1}}) {
                for (int dx = 0; dx <= 2; dx++) {
                    BlockState rack = dx == 1 ? Kit.s(Blocks.COBWEB) : this.kelp.fence().defaultBlockState();
                    this.b.set(r[0] + dx, 0, r[1], rack);
                    this.b.set(r[0] + dx, 1, r[1], rack);
                }
            }
            Kit.barrel(this.b, 4, 0, 2, Direction.UP);
            Kit.barrel(this.b, 5, 0, 2, Direction.UP);
            Kit.barrel(this.b, 4, 1, 2, Direction.NORTH);
            this.b.set(-3, 0, 2, Kit.s(Blocks.CAULDRON));
            this.b.set(-1, 0, -1, Kit.s(Blocks.DRIED_KELP_BLOCK));
            Kit.campfire(this.b, 1, 0, 0, Blocks.CAMPFIRE, true);
            Kit.chair(this.b, -1, 0, 0, Kit.spruce(), Direction.EAST);
            Kit.chair(this.b, 3, 0, 0, Kit.spruce(), Direction.WEST);
        }

        /**
         * Das Meertraubenfeld: eine Sandterrasse ein paar Blöcke unter dem Spiegel, Reihen reifer und halbreifer Meertrauben,
         * an den Ecken Pfähle, die aus dem Wasser ragen und Laternen tragen – Bojen, damit der Fischer sein Feld wiederfindet.
         */
        private void field() {
            for (int x = FIELD_X0; x <= FIELD_X1; x++) {
                for (int z = FIELD_Z0; z <= FIELD_Z1; z++) {
                    this.column(x, z, FIELD_Y);
                    for (int y = FIELD_Y + 1; y <= -2; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.WATER));
                    }
                    boolean corner = (x == FIELD_X0 || x == FIELD_X1) && (z == FIELD_Z0 || z == FIELD_Z1);
                    if (corner) {
                        for (int y = FIELD_Y + 1; y <= 0; y++) {
                            this.b.set(x, y, z, y <= -2 ? Kit.wet(this.kelp.fence().defaultBlockState()) : this.kelp.fence().defaultBlockState());
                        }
                        this.b.set(x, 1, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
                    } else if ((z - FIELD_Z0) % 2 == 0 || x == FIELD_X0 || x == FIELD_X1) {
                        this.b.set(x, FIELD_Y + 1, z, Cuisine.SEA_GRAPE_PLANT.get().defaultBlockState()
                                .setValue(SeaGrapeBlock.AGE, this.b.chance(x, 9, z, 0.6f) ? 3 : 2));
                    } else if (this.b.chance(x, 10, z, 0.5f)) {
                        this.b.set(x, FIELD_Y + 1, z, Kit.s(Blocks.SEAGRASS));
                    }
                }
            }
        }
    }
}
