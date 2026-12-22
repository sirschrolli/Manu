package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Drachengrab (seit 2.0): das Gerippe eines riesigen Drachen, über vierzig Blöcke lang, auf einer Ebene aus Endstein
 * gestürzt. Seit 1.0 Beta 18 mit dem Knochenbaukasten {@link Gerippe} gebaut: Die Wirbelsäule windet sich vom Schwanz über den Brustkorb
 * zum Hals, unter den weiten Rippenbögen kann man hindurchgehen; der rechte Flügel ragt noch auf, fünfzehn Blöcke hoch, und zwischen seinen
 * Fingern hängen Fetzen der Flughaut (das Wahrzeichen), der linke liegt zerbrochen am Boden. Der hohle Schädel trägt vier
 * zurückgebogene Hörner, in den Augenhöhlen glimmt weinender Obsidian, die Zähne sind Endstäbe. Ringsum stecken Splitter aus
 * Obsidian im Boden; neben dem Schädel ein kleiner Schrein mit der Truhe. Leermilben kriechen über die Knochen.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden (Fußboden y = -1); der Kopf liegt vorn (+z), der Schwanz hinten.
 */
final class DragonGrave {
    static final BlockPos CHEST = new BlockPos(10, 1, 12);
    static final double PAD = 21.5;

    private DragonGrave() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.DRAGON_GRAVE, "drachengrab", "Dragon Grave", "Drachengrab", 2, Wonders.Ground.LAND, false,
                DragonGrave::plan, DragonGrave::build, origin -> piece(origin, Rotation.NONE, 0x7A41L),
                new double[][] {Wonders.view(-24, 14, 25, 0, 4, 0), Wonders.view(5, 4, 27, 0, 3, 14), Wonders.view(27, 12, -16, 4, 5, -2),
                        Wonders.view(0.5, 1.6, -1, 0, 4, 6), Wonders.view(14, 2.6, 16, 10, 1, 12)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 16, 6);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        return new SitePiece(SiteKind.DRAGON_GRAVE, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, -6, -r, r, 22, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Skeleton(b).build();
    }

    private static final class Skeleton {
        private final VillageBuilder b;
        private final Gerippe g;

        Skeleton(VillageBuilder b) {
            this.b = b;
            this.g = new Gerippe(b, 80);
        }

        void build() {
            Kit.pad(this.b, PAD, Kit.s(Blocks.END_STONE), Kit.s(Blocks.END_STONE), 14);
            this.scorch();
            this.body();
            this.wings();
            this.shards();
            this.shrine();
            this.scatter();
            Kit.mob(this.b, ModEntities.ENDERMITE.get(), 0, 0, -2, Direction.SOUTH);
            Kit.mob(this.b, ModEntities.ENDERMITE.get(), -4, 0, -17, Direction.EAST);
            Kit.mob(this.b, ModEntities.ENDERMITE.get(), 7, 0, 17, Direction.WEST);
            Kit.mob(this.b, ModEntities.ENDERMAN.get(), -13, 0, 9, Direction.EAST);
            Kit.mob(this.b, ModEntities.RIFT_HOUND.get(), 13, 0, 8, Direction.WEST);
        }

        private static double[] p(double x, double y, double z) {
            return new double[] {x, y, z};
        }

        /** Schädel, Wirbelsäule, Rippen und Beine. */
        private void body() {
            // zuerst der Schädel: Seine Höhlen bleiben frei
            this.g.schaedel(-0.5, 0, 9, Direction.SOUTH, 1.0, 1.4, Kit.s(Blocks.CRYING_OBSIDIAN),
                    Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.DOWN),
                    Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP), 2);
            double[][] kurve = Gerippe.kurve(5, p(-8, 0, -22), p(-10, 0.2, -18), p(-8, 0.8, -14.5), p(-3.5, 4, -11.5), p(0, 7.6, -8), p(0, 9.2, -4), p(0, 9, 0),
                    p(0.6, 9.2, 3.5), p(0.6, 8.2, 6.4), p(-0.4, 5.6, 8.8));
            this.g.wirbel(kurve, 2.7, new double[] {0.45, 0.75, 1.25, 1.3, 1.1, 0.95}, new int[] {0, 3, 1});
            // der Brustkorb: fünf Paare, links ist die dritte Rippe, rechts die letzte gebrochen
            this.g.rippen(0, 7.8, -7, 4.8, 7.8, 0.5, 0.75, 1.0, 1.0);
            this.g.rippen(0, 9.0, -4, 5.8, 9.0, 0.5, 0.8, 1.0, 1.0);
            this.g.rippen(0, 9.0, -1, 6.3, 9.0, 0.5, 0.8, 0.42, 1.0);
            this.g.rippen(0.3, 9.0, 2, 5.9, 9.0, 0.5, 0.8, 1.0, 1.0);
            this.g.rippen(0.5, 8.8, 5, 4.6, 8.2, 0.4, 0.75, 1.0, 0.5);
            // die abgebrochenen Enden liegen am Boden
            this.g.kette(0.6, 0.45, 0, p(-6.5, 0, 0), p(-8.5, 0.4, 1.4), p(-10.6, 0, 1.2));
            this.g.kette(0.6, 0.45, 0, p(5.6, 0, 6.4), p(7.4, 0.3, 5.0), p(9.4, 0, 5.2));
            // die Beine: vorn abgestützt, hinten angewinkelt
            for (int s = -1; s <= 1; s += 2) {
                this.g.bein(p(s * 2.2, 7, 4.4), p(s * 7.4, 4.2, 6.2), p(s * 6.6, 0.8, 8.6), 0.9, 1, 3.2);
                this.g.bein(p(s * 2.0 - 1.5, 5.4, -10), p(s * 7.0 - 1.5, 4.8, -7.4), p(s * 6.6 - 1.5, 0.8, -11.6), 0.95, -1, 3.0);
            }
            // das Becken
            this.g.kette(0.8, 0.8, 0, p(-5, 4.6, -11.2), p(-1.6, 6.4, -9.6), p(2, 4.6, -11.2));
        }

        /** Unter dem Gerippe ist der Boden verglast: Obsidian und weinender Obsidian, zum Rand hin wieder Endstein. */
        private void scorch() {
            for (int x = -16; x <= 16; x++) {
                for (int z = -24; z <= 24; z++) {
                    double d = sq(x / 12.5) + sq((z - 1.0) / 22.0) + (Kit.smooth(this.b, x, z, 4.0, 80) - 0.5) * 0.6;
                    if (d > 1.0) {
                        continue;
                    }
                    double n = Kit.smooth(this.b, x, z, 2.6, 81);
                    if (n < 0.78 - d * 0.45) {
                        this.b.set(x, -1, z, n < 0.2 && this.b.chance(x, 82, z, 0.35f) ? Kit.s(Blocks.CRYING_OBSIDIAN) : Kit.s(Blocks.OBSIDIAN));
                    }
                }
            }
        }

        /** Die Flügel: rechts aufgerichtet mit vier Fingern bis zum Boden, links gebrochen und flach auf der Ebene. */
        private void wings() {
            double[] hand = p(14, 16, -1);
            double[][] spitzen = {{23, 1, 3}, {24, 0, -7}, {20, 0, -15}, {12, 0, -18}, {5.5, 0, -14.5}};
            this.g.schwinge(p(2, 9, 2), p(8, 13.4, 1.4), hand, spitzen, 0.95, 2.4, 0.46f, DyeColor.PURPLE, DyeColor.BLACK, DyeColor.BLACK, DyeColor.GRAY);
            // zwischen dem letzten Finger und dem Leib
            this.g.haut(Gerippe.kurve(8, p(8, 13.4, 1.4), p(7, 8, -7), p(5.5, 0.6, -14)), Gerippe.kurve(8, p(3, 9.4, 1.4), p(3, 8, -5), p(2.4, 5, -11)), 0.36f,
                    DyeColor.PURPLE, DyeColor.BLACK, DyeColor.GRAY);
            this.g.schwinge(p(-2, 9, 2), p(-8.4, 5.4, 4.4), p(-14, 0.8, 1), new double[][] {{-24, 0, 4}, {-24, 0, -6}, {-20, 0, -13}, {-13.5, 0, -15.5}}, 0.95, 0.3, 0.4f,
                    DyeColor.PURPLE, DyeColor.BLACK, DyeColor.GRAY);
        }

        private static double sq(double v) {
            return v * v;
        }

        /** Splitter aus Obsidian, schräg im Boden, an den Spitzen weinend. */
        private void shards() {
            int[][] spikes = {{-14, 15, 8, 1, -1}, {15, -20, 9, -1, 1}, {-19, -17, 7, 1, 0}, {3, -22, 8, 0, 1}, {-3, -25, 5, 1, 1}, {19, 10, 7, -1, 0}, {-9, 22, 5, 1, 0}};
            for (int[] s : spikes) {
                int h = s[2];
                for (int y = -2; y <= h; y++) {
                    double t = Math.max(0, y) / (double) h;
                    double r = 1.5 * (1 - t) + 0.35;
                    double cx = s[0] + s[3] * 2.2 * t;
                    double cz = s[1] + s[4] * 2.2 * t;
                    for (int x = (int) Math.floor(cx - r); x <= (int) Math.ceil(cx + r); x++) {
                        for (int z = (int) Math.floor(cz - r); z <= (int) Math.ceil(cz + r); z++) {
                            if (sq(x - cx) + sq(z - cz) <= r * r) {
                                this.b.set(x, y, z, t > 0.7 && this.b.chance(x, y, z, 0.6f) ? Kit.s(Blocks.CRYING_OBSIDIAN) : Kit.s(Blocks.OBSIDIAN));
                            }
                        }
                    }
                }
            }
        }

        /** Der Schrein neben dem Schädel: ein Podest aus Endsteinziegeln, Purpursäulen mit Endstäben, Kerzen, die Truhe. */
        private void shrine() {
            int cx = CHEST.getX();
            int cz = CHEST.getZ();
            for (int x = cx - 2; x <= cx + 2; x++) {
                for (int z = cz - 2; z <= cz + 2; z++) {
                    this.b.set(x, -1, z, Kit.s(Blocks.END_STONE_BRICKS));
                    boolean edge = Math.abs(x - cx) == 2 || Math.abs(z - cz) == 2;
                    if (!edge) {
                        this.b.set(x, 0, z, Kit.s(Blocks.PURPUR_BLOCK));
                    }
                }
            }
            for (int[] d : new int[][] {{-2, 0, 1, 0}, {2, 0, -1, 0}, {0, -2, 0, 1}, {0, 2, 0, -1}}) {
                // Stufen hinauf zum Podest (an den Seitenmitten und daneben)
                Direction up = d[2] > 0 ? Direction.EAST : d[2] < 0 ? Direction.WEST : d[3] > 0 ? Direction.SOUTH : Direction.NORTH;
                for (int k = -1; k <= 1; k++) {
                    this.b.set(cx + d[0] + (d[0] == 0 ? k : 0), 0, cz + d[1] + (d[1] == 0 ? k : 0), VillageBuilder.stairs(Blocks.PURPUR_STAIRS, up, Half.BOTTOM));
                }
            }
            for (int[] c : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
                for (int y = 0; y <= 2; y++) {
                    this.b.set(cx + c[0], y, cz + c[1], Blocks.PURPUR_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
                }
                this.b.set(cx + c[0], 3, cz + c[1], Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP));
            }
            Kit.chest(this.b, cx, CHEST.getY(), cz, Direction.WEST, Kit.loot("dragon_grave"));
            Kit.candles(this.b, cx - 1, 1, cz - 1, Blocks.DYED_CANDLE.pick(DyeColor.PURPLE), 3, true);
            Kit.candles(this.b, cx - 1, 1, cz + 1, Blocks.DYED_CANDLE.pick(DyeColor.MAGENTA), 2, true);
            Kit.candles(this.b, cx + 1, 1, cz + 1, Blocks.DYED_CANDLE.pick(DyeColor.PURPLE), 1, true);
            this.b.set(cx + 1, 1, cz - 1, Kit.s(Blocks.SKELETON_SKULL));
        }

        /** Verstreute Knochen auf der Ebene, dazu Brocken von Endstein und ein paar Chorusranken. */
        private void scatter() {
            int[][] spots = {{-11, 14}, {6, -20}, {-17, 9}, {15, 4}, {-4, -20}, {5, 23}, {-17, -21}, {18, -4}};
            for (int[] s : spots) {
                if (this.b.get(s[0], 0, s[1]).isAir()) {
                    Direction.Axis axis = this.b.chance(s[0], 70, s[1], 0.5f) ? Direction.Axis.X : Direction.Axis.Z;
                    this.g.put(s[0], 0, s[1], axis);
                    if (this.b.chance(s[0], 71, s[1], 0.5f)) {
                        this.g.put(s[0] + (axis == Direction.Axis.X ? 1 : 0), 0, s[1] + (axis == Direction.Axis.Z ? 1 : 0), axis);
                    }
                }
            }
            Zier.Stoff brocken = Zier.mischung(203, Blocks.END_STONE, Zier.teil(Blocks.OBSIDIAN, 0.2f));
            Zier.geroell(this.b, -17, 14, 2.6, 1.8, brocken, Blocks.END_STONE_BRICK_STAIRS, Blocks.END_STONE_BRICK_SLAB);
            Zier.geroell(this.b, 17, 17, 2.8, 2.0, brocken, Blocks.END_STONE_BRICK_STAIRS, Blocks.END_STONE_BRICK_SLAB);
            Zier.chorus(this.b, 20, 6, 31);
            Zier.chorus(this.b, -21, 11, 32);
            Zier.chorus(this.b, 11, 23, 33);
        }
    }
}
