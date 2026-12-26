package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.VoidBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Himmelstreppe (seit 2.0): vom Rand eines Bruchstücks windet sich eine Treppe aus schwebenden Marmorstufen in weitem
 * Bogen über den Abgrund hinauf – keine Stufe berührt die andere, unter manchen hängen Sternranken, auf anderen stehen
 * Laternen. Oben, hoch über der Leere, eine runde Plattform mit einem Pavillon aus Astralsäulen und Kuppel, darin die
 * Truhe auf einem Sockel. Ein Splitterwächter hält dort Wacht, Sternrochen kreisen um die Treppe.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden am Rand (Fußboden y = -1); +z zeigt hinaus in die Leere.
 */
final class SkyStairs {
    /** Die Achse der Wendel (über der Leere), ihr Halbmesser, die Zahl der Stufen. */
    static final int AX = 0;
    static final int AZ = 13;
    static final double RADIUS = 7.0;
    static final int STEPS = 22;
    /** Der Fußboden der Plattform oben: einen Block über der letzten Stufe. */
    static final int TOP = STEPS - 1;
    static final BlockPos CHEST = new BlockPos(AX, TOP + 1, AZ - 1);

    private SkyStairs() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.SKY_STAIRS, "himmelstreppe", "Sky Stairs", "Himmelstreppe", 3, Wonders.Ground.EDGE, false,
                SkyStairs::plan, SkyStairs::build, origin -> piece(origin, Rotation.NONE, 0x6A41L),
                new double[][] {Wonders.view(-20, 16, 2, 0, 11, 12), Wonders.view(16, 4, 30, 0, 13, 13), Wonders.view(0.5, 1.6, 0.5, 3, 5, 10),
                        Wonders.view(3.5, TOP + 2.6, AZ + 3.5, 0, TOP + 1.5, AZ - 1), Wonders.view(10, -6, 20, 0, 6, 13)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        Kit.Edge edge = Kit.voidEdge(context, terrain, seed, 5, 3, 8);
        return edge == null ? Optional.empty() : Kit.stub(piece(edge.origin(), edge.rotation(), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.SKY_STAIRS, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -12, -12, -6, 12, TOP + 12, AZ + 12));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Stairs(b).build();
    }

    private static final class Stairs {
        private final VillageBuilder b;

        Stairs(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.landing();
            this.steps();
            this.platform();
            this.pavilion();
            Kit.mob(this.b, ModEntities.SHARD_WARDEN.get(), AX + 2, TOP + 1, AZ + 2, Direction.NORTH);
            Kit.mob(this.b, ModEntities.STAR_RAY.get(), 9, 8, 10, Direction.WEST);
            Kit.mob(this.b, ModEntities.STAR_RAY.get(), -8, 14, 16, Direction.EAST);
        }

        private BlockState marble() {
            return Kit.s(VoidBlocks.ASTRAL_MARBLE_BRICKS.base().get());
        }

        private BlockState pillar() {
            return VoidBlocks.ASTRAL_PILLAR.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        }

        /** Wo die i-te Stufe liegt: auf dem Kreis um die Achse, beginnend an der Seite zum Bruchstück hin. */
        private static int[] step(int i) {
            double a = Math.toRadians(i * 24.0);
            return new int[] {AX + (int) Math.round(RADIUS * Math.sin(a)), AZ - (int) Math.round(RADIUS * Math.cos(a))};
        }

        /** Am Rand: ein Absatz aus Marmor mit zwei Pfeilern und Laternen, der Weg zur ersten Stufe. */
        private void landing() {
            Kit.rect(this.b, -3, -3, 3, 3, Kit.s(VoidBlocks.POLISHED_VOID_STONE.base().get()), Kit.s(VoidBlocks.VOID_STONE.base().get()), 6);
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    if (Math.abs(x) == 3 || Math.abs(z) == 3) {
                        this.b.set(x, -1, z, this.marble());
                    }
                }
            }
            for (int x : new int[] {-2, 2}) {
                for (int y = 0; y <= 4; y++) {
                    this.b.set(x, y, 3, y == 4 ? Kit.s(VoidBlocks.CHISELED_ASTRAL_MARBLE.get()) : this.pillar());
                }
                this.b.set(x, 5, 3, Kit.s(VoidBlocks.VOID_CRYSTAL_CLUSTER.get()));
            }
            int[] first = step(0);
            for (int z = 4; z < first[1] - 1; z++) {
                for (int x = -1; x <= 1; x++) {
                    this.b.set(x, -1, z, this.marble());
                    for (int y = 0; y <= 3; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                }
            }
        }

        /** Die Stufen: kleine schwebende Plattformen, jede einen Block höher, unten spitz zulaufend. */
        private void steps() {
            for (int i = 0; i < STEPS; i++) {
                int[] p = step(i);
                int y = i - 1;
                // je drei mal drei, die Ecken aus Stufenplatten (fehlten sie, lägen manche Stufen nur über Eck beieinander –
                // dorthin spränge man nur schräg über den Abgrund)
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        boolean corner = Math.abs(dx) + Math.abs(dz) == 2;
                        this.b.set(p[0] + dx, y, p[1] + dz, corner ? VillageBuilder.slab(VoidBlocks.ASTRAL_MARBLE_BRICKS.slab().get(), SlabType.TOP)
                                : this.marble());
                        for (int yy = y + 1; yy <= y + 3; yy++) {
                            if (!this.b.get(p[0] + dx, yy, p[1] + dz).is(VoidBlocks.ASTRAL_MARBLE_BRICKS.base().get())) {
                                this.b.set(p[0] + dx, yy, p[1] + dz, Kit.s(Blocks.AIR));
                            }
                        }
                    }
                }
                // die Unterseite: ein Zapfen aus Leerenstein, manchmal mit Sternranken
                this.b.set(p[0], y - 1, p[1], Kit.s(VoidBlocks.VOID_STONE_BRICKS.base().get()));
                this.b.set(p[0], y - 2, p[1], Kit.s(VoidBlocks.POLISHED_VOID_STONE.base().get()));
                if (i % 3 == 1) {
                    int len = 2 + i % 4;
                    for (int k = 1; k <= len; k++) {
                        this.b.set(p[0], y - 2 - k, p[1], k == len ? Kit.s(VoidBlocks.STAR_VINES.get()) : Kit.s(VoidBlocks.STAR_VINES_PLANT.get()));
                    }
                }
                if (i % 4 == 2) {
                    int[] q = step(i);
                    int ox = Integer.signum(q[0] - AX);
                    int oz = Integer.signum(q[1] - AZ);
                    this.b.set(p[0] + ox, y + 1, p[1] + oz, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
                }
            }
        }

        /** Oben: eine runde Plattform um die Achse, ein Rand aus Marmor, ein Steg von der letzten Stufe herüber. */
        private void platform() {
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > 4.6) {
                        continue;
                    }
                    int depth = d < 1.5 ? 6 : d < 3 ? 4 : 2;
                    this.b.set(AX + x, TOP, AZ + z, d > 3.6 ? this.marble() : (x + z & 1) == 0 ? Kit.s(VoidBlocks.POLISHED_VOID_STONE.base().get())
                            : Kit.s(VoidBlocks.ASTRAL_MARBLE.base().get()));
                    for (int k = 1; k < depth; k++) {
                        this.b.set(AX + x, TOP - k, AZ + z, Kit.s(VoidBlocks.VOID_STONE.base().get()));
                    }
                    for (int y = TOP + 1; y <= TOP + 8; y++) {
                        this.b.set(AX + x, y, AZ + z, Kit.s(Blocks.AIR));
                    }
                }
            }
            // der Steg von der letzten Stufe zur Plattform: ein Band von drei Blöcken Breite längs der Verbindung
            int[] last = step(STEPS - 1);
            double vx = AX - last[0];
            double vz = AZ - last[1];
            double len2 = vx * vx + vz * vz;
            for (int x = Math.min(last[0], AX) - 2; x <= Math.max(last[0], AX) + 2; x++) {
                for (int z = Math.min(last[1], AZ) - 2; z <= Math.max(last[1], AZ) + 2; z++) {
                    double t = Math.max(0, Math.min(1, ((x - last[0]) * vx + (z - last[1]) * vz) / len2));
                    double dx = x - (last[0] + t * vx);
                    double dz = z - (last[1] + t * vz);
                    // nicht über der letzten Stufe (ihr ganzes Viereck: sonst stieße man sich dort den Kopf und käme nicht hinauf)
                    boolean onStep = Math.abs(x - last[0]) <= 1 && Math.abs(z - last[1]) <= 1;
                    if (dx * dx + dz * dz <= 1.6 && !onStep && this.b.get(x, TOP, z).isAir()) {
                        this.b.set(x, TOP, z, this.marble());
                    }
                }
            }
        }

        /** Der Pavillon: vier Säulen, eine gestufte Kuppel, in der Mitte der Sockel mit der Truhe und ein Kristall darüber. */
        private void pavilion() {
            for (int[] c : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
                for (int y = TOP + 1; y <= TOP + 4; y++) {
                    this.b.set(AX + c[0], y, AZ + c[1], y == TOP + 4 ? Kit.s(VoidBlocks.CHISELED_ASTRAL_MARBLE.get()) : this.pillar());
                }
            }
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    int m = Math.max(Math.abs(x), Math.abs(z));
                    if (m == 4) {
                        this.b.set(AX + x, TOP + 5, AZ + z, VillageBuilder.slab(VoidBlocks.ASTRAL_MARBLE_BRICKS.slab().get(), SlabType.BOTTOM));
                    } else if (m == 3) {
                        this.b.set(AX + x, TOP + 5, AZ + z, this.marble());
                    } else if (m == 2) {
                        this.b.set(AX + x, TOP + 6, AZ + z, this.marble());
                    } else if (m == 1) {
                        this.b.set(AX + x, TOP + 7, AZ + z, Kit.s(Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE)));
                    }
                }
            }
            this.b.set(AX, TOP + 7, AZ, Kit.s(VoidBlocks.VOID_CRYSTAL.get()));
            this.b.set(AX, TOP + 8, AZ, Kit.s(VoidBlocks.VOID_CRYSTAL_CLUSTER.get()));
            this.b.set(AX, TOP + 6, AZ, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            // der Sockel mit der Truhe
            this.b.set(AX, TOP + 1, AZ, Kit.s(VoidBlocks.CHISELED_ASTRAL_MARBLE.get()));
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("sky_stairs"));
            Kit.candles(this.b, AX, TOP + 2, AZ, Blocks.DYED_CANDLE.pick(DyeColor.LIGHT_BLUE), 3, true);
        }
    }
}
