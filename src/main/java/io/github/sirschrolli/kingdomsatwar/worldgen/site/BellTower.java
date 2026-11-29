package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.abyss.AbyssTerrain;
import io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Glockenstuhl (seit 2.0): auf einem treibenden Felsen ein hohes Gerüst aus Schwarzeichenbalken, in dem drei Glocken
 * übereinander hängen – ihr Klang soll die Verirrten im Abgrund zurückrufen. Leitern führen zu den Böden bei den Glocken,
 * oben ein spitzes Dach mit Wetterstange. Daneben die Hütte des Glöckners, und unter dem Felsen hängen an Ketten zwei
 * kleinere Glocken. Plagegeister, vom Klang angelockt, umschwirren den Stuhl.
 *
 * <p>Eigene Koordinaten: y = 0 ist die Oberfläche des Felsens (Fußboden y = -1); das Gerüst steht um (0, 0, 0).
 */
final class BellTower {
    /** Die Böden im Gerüst (je eine Glocke darunter hängt am Balken). */
    static final int[] LEVELS = {5, 10, 15};
    /** Der Kranz unter dem Dach, an dessen Mittelbalken die große Glocke hängt. */
    static final int CROWN = LEVELS[2] + 7;
    static final BlockPos CHEST = new BlockPos(6, 0, -2);

    private BellTower() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.BELL_TOWER, "glockenstuhl", "Bell Tower", "Glockenstuhl", 3, Wonders.Ground.AIR, false,
                BellTower::plan, BellTower::build, origin -> piece(origin, Rotation.NONE, 0x7B41L),
                new double[][] {Wonders.view(-17, 15, 16, 0, 12, 0), Wonders.view(11, -9, -10, 0, -3, 0), Wonders.view(-7.5, 20.5, 8.5, 0, 19, 0),
                        Wonders.view(6.5, 1.6, 0.5, 7.5, 0.6, -2.5), Wonders.view(10, 5, -8, 1, 8, 0)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.sky(context, terrain, seed, AbyssTerrain.BOTTOM + 40, AbyssTerrain.TOP - 40, 9, 3);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.BELL_TOWER, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -12, -22, -12, 12, 34, 12));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Frame(b).build();
    }

    private static final class Frame {
        private final VillageBuilder b;
        private final Kit.Wood dark = Kit.darkOak();

        Frame(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            for (int x = -11; x <= 11; x++) {
                for (int z = -11; z <= 11; z++) {
                    for (int y = -20; y <= 32; y++) {
                        if (!this.b.get(x, y, z).isAir()) {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
            Kit.floatingRock(this.b, 0, 0, 8.5, 12, Kit.s(Blocks.MOSS_BLOCK), Kit.s(AbyssBlocks.CHAOS_STONE.base().get()),
                    Kit.s(AbyssBlocks.CHAOS_STONE.base().get()), Kit.s(AbyssBlocks.WORLD_SEAM.get()), 0.04f);
            this.frame();
            this.bells();
            this.roof();
            this.hut();
            this.under();
            Kit.mob(this.b, ModEntities.VEX.get(), 4, 9, 4, Direction.WEST);
            Kit.mob(this.b, ModEntities.VEX.get(), -5, 13, -3, Direction.EAST);
        }

        private BlockState beam(Direction.Axis axis) {
            return Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, axis);
        }

        /** Das Gerüst: vier Eckpfosten, Streben, auf jeder Ebene ein Kranz aus Balken und ein Boden aus Brettern mit Luke. */
        private void frame() {
            for (int[] p : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
                for (int y = -1; y <= LEVELS[2]; y++) {
                    this.b.set(p[0], y, p[1], this.dark.logY());
                }
            }
            for (int level : LEVELS) {
                for (int i = -3; i <= 3; i++) {
                    this.b.set(i, level, -3, this.beam(Direction.Axis.X));
                    this.b.set(i, level, 3, this.beam(Direction.Axis.X));
                    this.b.set(-3, level, i, this.beam(Direction.Axis.Z));
                    this.b.set(3, level, i, this.beam(Direction.Axis.Z));
                }
                // der Boden: Bretter mit einer Luke für die Leiter, in der Mitte ein Balken, an dem die Glocke darunter hängt
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) {
                        boolean hatch = x == 2 && z == 2;
                        boolean bell = Math.abs(x) <= 1 && Math.abs(z) <= 1;
                        if (!hatch && !bell) {
                            this.b.set(x, level, z, Kit.s(Blocks.DARK_OAK_PLANKS));
                        }
                    }
                }
                for (int x = -2; x <= 2; x++) {
                    this.b.set(x, level, 0, this.beam(Direction.Axis.X));
                }
                // Streben: Treppen unter den Balken an den Pfosten
                for (int[] p : new int[][] {{-2, -3, 1}, {2, -3, 0}, {-2, 3, 1}, {2, 3, 0}}) {
                    this.b.set(p[0], level - 1, p[1], VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, p[2] == 1 ? Direction.WEST : Direction.EAST,
                            net.minecraft.world.level.block.state.properties.Half.TOP));
                }
                // ein Geländer an den offenen Seiten
                for (int i = -2; i <= 2; i++) {
                    this.b.set(i, level + 1, -3, this.dark.fence().defaultBlockState());
                    this.b.set(-3, level + 1, i, this.dark.fence().defaultBlockState());
                    this.b.set(3, level + 1, i, this.dark.fence().defaultBlockState());
                    if (i != 2) {
                        this.b.set(i, level + 1, 3, this.dark.fence().defaultBlockState());
                    }
                }
            }
            // die Leiter an der Südostecke innen
            this.b.ladder(2, 0, LEVELS[2] + 1, 2, Direction.NORTH);
            for (int y = 0; y <= LEVELS[2] + 1; y++) {
                // hinter der Leiter ein voller Balken (auch dort, wo sonst Geländer oder eine Strebe stünde – an deren Seite hielte sie nicht)
                if (!this.b.get(2, y, 3).isSolidRender()) {
                    this.b.set(2, y, 3, this.beam(Direction.Axis.Y));
                }
            }
        }

        /** Drei Glocken übereinander, jede am Mittelbalken eines Bodens; darüber Laternen. */
        private void bells() {
            for (int level : LEVELS) {
                this.b.set(0, level - 1, 0, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
                        .setValue(BellBlock.FACING, Direction.SOUTH));
                this.b.set(-2, level - 1, -2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
            this.b.set(0, 0, 0, Kit.s(Blocks.COBBLESTONE_WALL));
            this.b.set(0, 1, 0, Kit.s(Blocks.IRON_CHAIN));
            this.b.set(0, 2, 0, Kit.s(Blocks.IRON_CHAIN));
            this.b.set(0, 3, 0, Kit.s(Blocks.IRON_CHAIN));
        }

        /**
         * Die Glockenstube über dem obersten Boden: die Pfosten laufen bis zum Kranz unter dem Dach weiter, an dessen
         * Mittelbalken die große Glocke aus Kupfer hängt – oben eine Krone, darunter ein Leib, unten der ausgestellte Rand
         * und als Klöppel eine echte Glocke, die man läuten kann. Darüber das spitze Dach mit Wetterstange.
         */
        private void roof() {
            for (int[] p : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
                for (int y = LEVELS[2] + 1; y <= CROWN; y++) {
                    this.b.set(p[0], y, p[1], this.dark.logY());
                }
            }
            for (int i = -3; i <= 3; i++) {
                this.b.set(i, CROWN, -3, this.beam(Direction.Axis.X));
                this.b.set(i, CROWN, 3, this.beam(Direction.Axis.X));
                this.b.set(-3, CROWN, i, this.beam(Direction.Axis.Z));
                this.b.set(3, CROWN, i, this.beam(Direction.Axis.Z));
            }
            for (int x = -2; x <= 2; x++) {
                this.b.set(x, CROWN, 0, this.beam(Direction.Axis.X));
            }
            for (int[] p : new int[][] {{-2, -3, 1}, {2, -3, 0}, {-2, 3, 1}, {2, 3, 0}}) {
                this.b.set(p[0], CROWN - 1, p[1], VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, p[2] == 1 ? Direction.WEST : Direction.EAST,
                        net.minecraft.world.level.block.state.properties.Half.TOP));
            }
            this.bigBell();
            int top = this.b.hipRoof(-4, -4, 4, 4, CROWN + 1, Blocks.DARK_OAK_STAIRS, Kit.s(Blocks.DARK_OAK_PLANKS));
            this.b.set(0, top + 1, 0, this.dark.fence().defaultBlockState());
            this.b.set(0, top + 2, 0, this.dark.fence().defaultBlockState());
            this.b.set(0, top + 3, 0, Blocks.LIGHTNING_ROD.waxed().exposed().defaultBlockState());
        }

        /** Die große Glocke: Kupfer, an manchen Stellen schon grün angelaufen, fünf breit am Rand. */
        private void bigBell() {
            int y = CROWN - 1;
            this.b.set(0, y, 0, this.bronze(0, y, 0, Blocks.COPPER_BLOCK.waxed().exposed(), Blocks.COPPER_BLOCK.waxed().weathered()).defaultBlockState());
            for (Direction d : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                this.b.set(d.getStepX(), y, d.getStepZ(), VillageBuilder.stairs(this.bronze(d.getStepX(), y, d.getStepZ(),
                        Blocks.CUT_COPPER_STAIRS.waxed().exposed(), Blocks.CUT_COPPER_STAIRS.waxed().weathered()), d.getOpposite(),
                        net.minecraft.world.level.block.state.properties.Half.BOTTOM));
            }
            for (int dy = 1; dy <= 3; dy++) {
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        this.b.set(x, y - dy, z, this.bronze(x, y - dy, z, Blocks.CUT_COPPER.waxed().exposed(), Blocks.CUT_COPPER.waxed().weathered())
                                .defaultBlockState());
                    }
                }
            }
            int lip = y - 3;
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != 2 || Math.abs(x) + Math.abs(z) == 4) {
                        continue;
                    }
                    Direction in = Math.abs(x) == 2 ? (x > 0 ? Direction.WEST : Direction.EAST) : (z > 0 ? Direction.NORTH : Direction.SOUTH);
                    this.b.set(x, lip, z, VillageBuilder.stairs(this.bronze(x, lip, z, Blocks.CUT_COPPER_STAIRS.waxed().exposed(),
                            Blocks.CUT_COPPER_STAIRS.waxed().weathered()), in, net.minecraft.world.level.block.state.properties.Half.BOTTOM));
                }
            }
            this.b.set(0, lip - 1, 0, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING)
                    .setValue(BellBlock.FACING, Direction.SOUTH));
            this.b.set(2, CROWN - 1, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            this.b.set(-2, CROWN - 1, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }

        /** Kupfer der Glocke: meist angelaufen, an einzelnen Stellen schon grün. */
        private net.minecraft.world.level.block.Block bronze(int x, int y, int z, net.minecraft.world.level.block.Block base,
                net.minecraft.world.level.block.Block green) {
            return this.b.chance(x, y + 300, z, 0.3f) ? green : base;
        }

        /** Die Hütte des Glöckners: klein, aus Bruchstein und Holz, mit Truhe, Lesepult und Bett. */
        private void hut() {
            int x0 = 5, x1 = 8, z0 = -3, z1 = 1;
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                    this.b.set(x, -1, z, Kit.s(Blocks.SPRUCE_PLANKS));
                    for (int y = 0; y <= 2; y++) {
                        this.b.set(x, y, z, edge ? (y == 0 ? Kit.s(Blocks.COBBLESTONE) : Kit.s(Blocks.SPRUCE_PLANKS)) : Kit.s(Blocks.AIR));
                    }
                    this.b.set(x, 3, z, VillageBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
                }
            }
            this.b.door(x0, 0, -1, Blocks.SPRUCE_DOOR, Direction.EAST);
            Kit.window(this.b, x1, 1, -1, 1, Kit.s(Blocks.GLASS_PANE));
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.EAST, Kit.loot("bell_tower"));
            this.b.bed(7, 0, 0, net.minecraft.world.level.block.Blocks.BED.pick(net.minecraft.world.item.DyeColor.GRAY), Direction.NORTH);
            Kit.facing(this.b, 7, 0, -2, Blocks.LECTERN, Direction.SOUTH);
            this.b.hangingLantern(6, 2, -1, Blocks.LANTERN);
        }

        /** Unter dem Felsen: zwei kleine Glocken an langen Ketten. */
        private void under() {
            for (int[] c : new int[][] {{4, -4, 7}, {-4, 3, 5}}) {
                int bottom = -2;
                while (bottom > -14 && !this.b.get(c[0], bottom - 1, c[1]).isAir()) {
                    bottom--;
                }
                for (int y = bottom - 1; y >= bottom - c[2]; y--) {
                    this.b.set(c[0], y, c[1], Kit.s(Blocks.IRON_CHAIN));
                }
                this.b.set(c[0], bottom - c[2] - 1, c[1], Kit.s(Blocks.DARK_OAK_PLANKS));
                this.b.set(c[0], bottom - c[2] - 2, c[1], Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING));
            }
        }
    }
}
