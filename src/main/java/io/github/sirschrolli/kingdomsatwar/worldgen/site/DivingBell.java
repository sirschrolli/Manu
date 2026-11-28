package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.SeaWoods;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Taucherglocke (seit 2.0): eine große Glocke aus grün angelaufenem Kupfer auf vier Gitterbeinen über dem Grund des
 * Urmeers. Unten ist sie offen – wie bei einer echten Taucherglocke hält sich darin eine Luftblase, denn Wasser steigt
 * nicht nach oben. Wer von unten hineintaucht, klettert die Leiter durch die Luke in eine kleine Station mit Koje,
 * Seekarten, Braustand und der Kiste des Tauchers; Bullaugen schauen aufs Meer. Eine Kette führt von der Glocke hinauf zu
 * einem Floß an der Oberfläche – daran findet man sie von oben. Um die Beine liegen Kisten mit Vorräten.
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste Wasserblock über dem Grund (Sand y = -1).
 */
final class DivingBell {
    /** Der untere Rand der Glocke und der Boden der Station darüber. */
    static final int RIM = 3;
    static final int FLOOR = 4;
    /** Die Außenradien der Glocke von RIM an aufwärts; darüber schließt ein Deckel (Radius {@link #CAP_R}). */
    static final double[] RADIUS = {5.0, 4.6, 4.6, 4.6, 4.6, 4.5, 4.3, 3.9, 3.2};
    static final double CAP_R = 2.3;
    static final int CAP = RIM + RADIUS.length;
    static final BlockPos CHEST = new BlockPos(-3, FLOOR + 1, 0);

    private DivingBell() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.DIVING_BELL, "taucherglocke", "Diving Bell", "Taucherglocke", 3, Wonders.Ground.SEABED, false,
                DivingBell::plan, DivingBell::build, origin -> piece(origin, Rotation.NONE, 0x8A31L),
                new double[][] {Wonders.view(-13, 7, 11, 0, 7, 0), Wonders.view(2.3, FLOOR + 2.6, 2.3, -2, FLOOR + 1.5, -1),
                        Wonders.view(2.5, 1.2, -4.5, 0, 4, 0), Wonders.view(8, CAP + 3, 9, 0, CAP - 3, 0), Wonders.view(8, 3, 8, 0, 1, 0)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.seabed(context, terrain, 8, 3, 16);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.DIVING_BELL, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -10, -3, -10, 10, 70, 10));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Bell(b).build();
    }

    private static final class Bell {
        private final VillageBuilder b;

        Bell(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.clearSea(this.b, 11, 0, CAP + 12);
            this.pad();
            this.shell();
            this.legs();
            this.station();
            this.chain();
            this.seabed();
            Kit.mob(this.b, ModEntities.ANGLERFISH.get(), -7, 2, -6, Direction.EAST);
            Kit.mob(this.b, ModEntities.GLOW_JELLYFISH.get(), 5, CAP, 4, Direction.WEST);
        }

        private BlockState water() {
            return Kit.s(Blocks.WATER);
        }

        /** Kupfer der Glocke: angelaufen, an vielen Stellen schon grün. */
        private BlockState copper(int x, int y, int z) {
            float n = (float) Kit.smooth(this.b, x * 2 + y, z * 2 - y, 3.0, 31);
            return Kit.s(n < 0.45f ? Blocks.COPPER_BLOCK.waxed().weathered() : Blocks.COPPER_BLOCK.waxed().oxidized());
        }

        /** Ein Landeplatz aus Gezeitenziegeln unter der Glocke, in der Mitte ein leuchtender gemeißelter Stein. */
        private void pad() {
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    double d = Math.sqrt(x * x + z * z) + (this.b.noise(x, 3, z) - 0.5) * 0.9;
                    if (d > 6.6) {
                        continue;
                    }
                    BlockState stone = x == 0 && z == 0 ? Kit.s(SeaBlocks.CHISELED_TIDE_STONE.get())
                            : this.b.chance(x, 4, z, 0.22f) ? Kit.s(SeaBlocks.TIDE_STONE.base().get()) : Kit.s(SeaBlocks.TIDE_STONE_BRICKS.base().get());
                    this.b.set(x, -1, z, stone);
                    this.b.set(x, -2, z, Kit.s(SeaBlocks.TIDE_STONE.base().get()));
                    for (int y = 0; y <= RIM; y++) {
                        this.b.set(x, y, z, this.water());
                    }
                }
            }
        }

        /**
         * Die Glocke: Ringe aus Kupfer, die nach oben enger werden, innen Luft (der unterste Ring bleibt innen Wasser – dort
         * ist die Glocke offen). Jede Luftzelle hat über sich Luft oder Kupfer, und keine grenzt seitlich ans Meer.
         */
        private void shell() {
            for (int i = 0; i < RADIUS.length; i++) {
                int y = RIM + i;
                double r = RADIUS[i];
                int R = (int) Math.ceil(r);
                for (int x = -R; x <= R; x++) {
                    for (int z = -R; z <= R; z++) {
                        double d = Math.sqrt(x * x + z * z);
                        if (d > r) {
                            continue;
                        }
                        boolean wall = d > r - 1.0;
                        if (wall) {
                            BlockState state = y == RIM ? Kit.s(Blocks.CUT_COPPER.waxed().oxidized())
                                    : y == FLOOR || y == RIM + 5 ? Kit.s(Blocks.CUT_COPPER.waxed().weathered()) : this.copper(x, y, z);
                            this.b.set(x, y, z, state);
                        } else if (y == RIM) {
                            this.b.set(x, y, z, this.water());
                        } else if (y == FLOOR) {
                            this.b.set(x, y, z, Kit.s(Blocks.DARK_OAK_PLANKS));
                        } else {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
            int R = (int) Math.ceil(CAP_R);
            for (int x = -R; x <= R; x++) {
                for (int z = -R; z <= R; z++) {
                    if (x * x + z * z <= CAP_R * CAP_R) {
                        this.b.set(x, CAP, z, x == 0 && z == 0 ? Kit.s(Blocks.CHISELED_COPPER.waxed().weathered()) : this.copper(x, CAP, z));
                    }
                }
            }
            // Bullaugen: vier hohe an den Seiten, vier kleine dazwischen (volles Glas – das hält dicht)
            for (int[] p : new int[][] {{4, 0}, {-4, 0}, {0, 4}, {0, -4}}) {
                this.b.set(p[0], FLOOR + 1, p[1], Kit.s(Blocks.GLASS));
                this.b.set(p[0], FLOOR + 2, p[1], Kit.s(Blocks.GLASS));
            }
            for (int[] p : new int[][] {{3, 3}, {-3, 3}, {3, -3}, {-3, -3}}) {
                this.b.set(p[0], FLOOR + 2, p[1], Kit.s(Blocks.GLASS));
            }
            // die Öse oben
            this.b.set(0, CAP + 1, 0, Kit.wet(Blocks.LIGHTNING_ROD.waxed().oxidized().defaultBlockState()));
        }

        /** Vier Beine aus Kupfergitter unter dem Rand. */
        private void legs() {
            for (int[] p : new int[][] {{3, 3}, {-3, 3}, {3, -3}, {-3, -3}}) {
                for (int y = 0; y < RIM; y++) {
                    this.b.set(p[0], y, p[1], Kit.wet(Blocks.COPPER_GRATE.waxed().oxidized().defaultBlockState()));
                }
                this.b.set(p[0], -1, p[1], Kit.s(SeaBlocks.CHISELED_TIDE_STONE.get()));
            }
        }

        /** Die Station in der Luftblase: Luke mit Leiter, Koje, Kiste, Seekarten, Braustand, Lampen. */
        private void station() {
            // die Leiter an einer Kupfersäule, durch die Luke im Boden
            for (int y = 0; y < FLOOR; y++) {
                this.b.set(0, y, 0, Kit.s(Blocks.COPPER_BLOCK.waxed().oxidized()));
            }
            for (int y = 0; y <= FLOOR; y++) {
                BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
                this.b.set(0, y, -1, y < FLOOR ? Kit.wet(ladder) : ladder);
            }
            int y = FLOOR + 1;
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.EAST, Kit.loot("diving_bell"));
            Kit.lootBarrel(this.b, -3, y, 1, Kit.loot("diving_bell_gear"));
            this.b.bed(1, y, 2, Blocks.BED.pick(DyeColor.YELLOW), Direction.EAST);
            Kit.facing(this.b, 3, y, 0, Blocks.CARTOGRAPHY_TABLE, Direction.WEST);
            this.b.set(3, y, -1, Kit.s(Blocks.BREWING_STAND));
            this.b.set(-1, y, -3, Kit.s(Blocks.CRAFTING_TABLE));
            for (int[] p : new int[][] {{2, -2}, {-2, 2}}) {
                this.b.set(p[0], y, p[1], Blocks.COPPER_BULB.waxed().unaffected().defaultBlockState().setValue(BlockStateProperties.LIT, true));
            }
            this.b.set(-2, y, -2, Kit.s(Blocks.BARREL));
            this.b.hangingLantern(0, FLOOR + 5, 0, Blocks.LANTERN);
        }

        /**
         * Die Kette von der Öse bis zur Oberfläche (durch Wasser und Tang), oben ein kleines Floß mit Winde und Laternen. Liegt
         * die Oberfläche zu hoch oder etwas anderes im Weg, endet die Kette einfach.
         */
        private void chain() {
            BlockState chain = Blocks.COPPER_CHAIN.waxed().oxidized().defaultBlockState();
            int y = CAP + 2;
            while (y < 66 && this.b.get(0, y, 0).getFluidState().is(FluidTags.WATER)) {
                this.b.set(0, y, 0, Kit.wet(chain));
                y++;
            }
            if (y >= 66 || !this.b.get(0, y, 0).isAir()) {
                return;
            }
            int s = y;
            Kit.Wood kelp = Kit.Wood.sea(SeaWoods.KELP, Kit.spruce());
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.abs(x) == 2 && Math.abs(z) == 2 || x == 0 && z == 0) {
                        continue;
                    }
                    this.b.set(x, s - 1, z, Math.abs(x) == 2 || Math.abs(z) == 2 ? kelp.log(Math.abs(x) == 2 ? Direction.Axis.Z : Direction.Axis.X)
                            : kelp.planks().defaultBlockState());
                }
            }
            for (int x : new int[] {-1, 1}) {
                this.b.set(x, s, 0, kelp.fence().defaultBlockState());
                this.b.set(x, s + 1, 0, kelp.fence().defaultBlockState());
                this.b.set(x, s + 2, 0, kelp.log(Direction.Axis.X));
            }
            this.b.set(0, s + 2, 0, kelp.log(Direction.Axis.X));
            this.b.set(0, s - 1, 0, Kit.wet(chain));
            this.b.set(0, s, 0, chain);
            this.b.set(0, s + 1, 0, chain);
            this.b.set(2, s, 1, kelp.fence().defaultBlockState());
            this.b.set(2, s + 1, 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            this.b.set(-2, s, -1, kelp.fence().defaultBlockState());
            this.b.set(-2, s + 1, -1, kelp.fence().defaultBlockState());
            this.b.set(-2, s + 2, -1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            Kit.barrel(this.b, -1, s, 2, Direction.UP);
        }

        /** Rings um die Glocke: Kisten mit Vorräten, eine Rolle Schlauch (Kette), Korallen, Seegras, Muscheln und Tang. */
        private void seabed() {
            Kit.lootBarrel(this.b, 5, 0, -2, Kit.loot("diving_bell_crate"));
            this.b.set(5, 0, -3, Kit.s(Blocks.BARREL));
            this.b.set(5, 1, -3, Kit.s(Blocks.BARREL));
            this.b.set(-5, 0, 3, Kit.s(Blocks.BARREL));
            for (int i = -1; i <= 1; i++) {
                this.b.set(-5 + i, 0, -4, Kit.wet(Blocks.COPPER_CHAIN.waxed().oxidized().defaultBlockState()
                        .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X)));
            }
            Block[] shells = {SeaBlocks.COCKLE_SHELLS.get(), SeaBlocks.SCALLOP_SHELLS.get(), SeaBlocks.WHELK_SHELLS.get()};
            for (int x = -9; x <= 9; x++) {
                for (int z = -9; z <= 9; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d < 5.5 || d > 9.5 || !this.b.get(x, 0, z).is(Blocks.WATER) || !VillageBuilder.isSolidGround(this.b.get(x, -1, z))) {
                        continue;
                    }
                    if (!this.b.chance(x, 40, z, 0.16f)) {
                        continue;
                    }
                    float n = this.b.noise(x, 41, z);
                    BlockState plant = n < 0.35f ? Kit.s(Blocks.SEAGRASS) : n < 0.5f ? Kit.wet(shells[Math.floorMod(x * 7 + z, 3)].defaultBlockState())
                            : n < 0.65f ? Kit.s(SeaBlocks.TUBE_WORMS.get()) : n < 0.8f ? Kit.s(Blocks.TUBE_CORAL) : Kit.s(Blocks.HORN_CORAL_FAN);
                    this.b.set(x, 0, z, Kit.wet(plant));
                }
            }
            for (int[] k : new int[][] {{-8, 5}, {7, -7}, {8, 6}}) {
                int h = 9 + Math.floorMod(k[0] * 5 + k[1], 7);
                for (int y = 0; y < h; y++) {
                    this.b.set(k[0], y, k[1], y == h - 1 ? Kit.s(SeaBlocks.GIANT_KELP.get()) : Kit.s(SeaBlocks.GIANT_KELP_PLANT.get()));
                }
            }
        }
    }
}
