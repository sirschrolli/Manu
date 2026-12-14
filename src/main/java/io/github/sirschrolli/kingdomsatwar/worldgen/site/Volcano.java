package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Vulkan (seit 3.7.1): ein einzelner Kegelberg aus Vulkangestein in den Aschefeldern, auf den Tafelbergen, in der Savanne und auf
 * ihren Hochebenen –
 * gut 30 Blöcke hoch und unten 65 Blöcke breit, oben ein Krater mit einem Lavasee, aus dessen Rand Schlote rauchen. An den Flanken Asche, Gestein und Basalt,
 * drei erkaltete Lavaströme mit glühenden Rissen, Felsbrocken; am Fuß verbrannte Erde unter einer Ascheschicht und verkohlte Bäume. Ab und
 * zu bricht er aus ({@link io.github.sirschrolli.kingdomsatwar.volcano.Volcanoes}).
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste freie Block über dem Boden in der Mitte, (0, 0) die Mitte des Kraters.
 */
public final class Volcano {
    /** Halbmesser des Bergs am Fuß. */
    static final int R = 32;
    /** Höhe des Kraterrands. */
    static final int H = 30;
    /** Halbmesser des Kraterrands (des Grats). */
    public static final int RIM = 9;
    /** Halbmesser des Lavasees im Krater. */
    static final int LAKE = 5;
    /** Die Höhe des Kraterbodens (des Lavasees). */
    public static final int FLOOR = H - 7;
    /** So weit um den Fuß liegt verbrannte Erde unter Asche. */
    static final int SKIRT = 8;

    private Volcano() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 24, 12);
        if (origin == null) {
            return Optional.empty();
        }
        return Kit.stub(piece(origin, seed));
    }

    public static SitePiece piece(BlockPos origin, long seed) {
        return new SitePiece(SiteKind.VOLCANO, 0, origin, Kit.rotation(seed), seed, new int[0],
                SitePiece.box(origin, Kit.rotation(seed), -R - SKIRT - 2, -12, -R - SKIRT - 2, R + SKIRT + 2, H + 10, R + SKIRT + 2));
    }

    /** Die Mitte des Kraterbodens (des Lavasees) in der Welt – von hier bricht er aus. */
    public static BlockPos crater(SitePiece piece) {
        return piece.origin().above(FLOOR);
    }

    /** Was der Berg einnimmt (Weltkoordinaten). */
    public static BoundingBox area(SitePiece piece) {
        return SitePiece.box(piece.origin(), piece.rotation(), -R, -2, -R, R, H + 3, R);
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    static void build(VillageBuilder b, SitePiece piece) {
        new Builder(b, piece.seed()).build();
    }

    private static final class Builder {
        private final VillageBuilder b;
        /** Die Richtungen der drei Lavaströme (Bogenmaß). */
        private final double[] flows = new double[3];
        private final BlockState rock = ModBlocks.VOLCANIC_ROCK.base().get().defaultBlockState();
        private final BlockState cobbled = ModBlocks.COBBLED_VOLCANIC_ROCK.base().get().defaultBlockState();
        private final BlockState glowing = ModBlocks.GLOWING_VOLCANIC_ROCK.get().defaultBlockState();
        private final BlockState ash = ModBlocks.ASH_BLOCK.get().defaultBlockState();
        private final BlockState cinder = ModBlocks.CINDER_SOIL.get().defaultBlockState();

        Builder(VillageBuilder b, long seed) {
            this.b = b;
            double base = Math.floorMod(seed, 360L) * Mth.DEG_TO_RAD;
            for (int k = 0; k < this.flows.length; k++) {
                this.flows[k] = base + k * Math.PI * 2.0 / 3.0 + (b.noise(k, 7, 31) - 0.5) * 0.9;
            }
        }

        /** Weiches Rauschen (0..1) – zwischen Gitterpunkten im Abstand {@code cell} verblendet. */
        private float smooth(int x, int z, int cell, int salt) {
            int x0 = Math.floorDiv(x, cell) * cell;
            int z0 = Math.floorDiv(z, cell) * cell;
            float tx = (x - x0) / (float) cell;
            float tz = (z - z0) / (float) cell;
            tx = tx * tx * (3 - 2 * tx);
            tz = tz * tz * (3 - 2 * tz);
            float a = this.b.noise(x0, salt, z0);
            float c = this.b.noise(x0 + cell, salt, z0);
            float d = this.b.noise(x0, salt, z0 + cell);
            float e = this.b.noise(x0 + cell, salt, z0 + cell);
            return Mth.lerp(tz, Mth.lerp(tx, a, c), Mth.lerp(tx, d, e));
        }

        /** Die Höhe der Oberfläche bei Abstand {@code d} von der Mitte (−1: kein Berg mehr). */
        private static double height(double d) {
            if (d <= LAKE) {
                return FLOOR;
            }
            if (d < RIM) {
                double t = (d - LAKE) / (RIM - LAKE);
                return FLOOR + (H - FLOOR) * t * t * (3 - 2 * t);
            }
            if (d < R) {
                // hohl wie ein Schichtvulkan: oben steil, unten flach auslaufend
                return H * Math.pow((R - d) / (R - RIM), 1.6);
            }
            return -1.0;
        }

        /** Wie nah die Säule an einem Lavastrom liegt: 0 genau darauf, 1 an seinem Rand, darüber daneben. */
        private double flow(int x, int z, double d) {
            if (d < RIM - 1 || d > R * 0.9) {
                return 2.0;
            }
            double angle = Math.atan2(z, x);
            double best = 2.0;
            for (double f : this.flows) {
                // der Strom schlängelt sich ein wenig
                double wiggle = Math.sin(d * 0.35 + f * 3.0) * 0.12;
                double delta = Math.abs(Mth.wrapDegrees((angle - f - wiggle) * Mth.RAD_TO_DEG)) * Mth.DEG_TO_RAD;
                double width = 1.3 + d * 0.07;
                best = Math.min(best, delta * d / width);
            }
            return best;
        }

        void build() {
            for (int x = -R - SKIRT; x <= R + SKIRT; x++) {
                for (int z = -R - SKIRT; z <= R + SKIRT; z++) {
                    if (!this.b.here(x, 0, z)) {
                        continue;
                    }
                    double d = Math.sqrt(x * x + z * z) + (this.smooth(x, z, 6, 11) - 0.5) * 4.0;
                    if (d < R) {
                        this.cone(x, z, d);
                    } else if (d < R + SKIRT) {
                        this.foot(x, z, d);
                    }
                }
            }
            this.vents();
            this.trees();
        }

        /** Eine Säule des Bergs. */
        private void cone(int x, int z, double d) {
            int ground = Kit.groundAt(this.b, x, z, 20);
            if (ground == Integer.MIN_VALUE) {
                ground = 0;
            }
            double h = height(d);
            // der Grat hat Zacken (ein paar Blöcke breit, keine Nadeln), die Flanken sind wellig
            if (d >= RIM - 0.6 && d < RIM + 1.6) {
                float crag = this.smooth(x, z, 3, 29);
                h += (crag > 0.58f ? 1 : 0) + (crag > 0.78f ? 1 : 0);
            } else if (d >= RIM) {
                h += (this.smooth(x, z, 4, 23) - 0.5) * 2.2;
            }
            int top = (int) Math.round(h);
            if (d >= RIM && top < ground - 1) {
                // hier ist das Land schon höher als der Berg
                return;
            }
            int from = Math.min(ground - 1, 0) - 2;
            double flow = this.flow(x, z, d);
            for (int y = from; y <= top; y++) {
                this.b.set(x, y, z, this.inside(x, y, z));
            }
            // darüber frei (Bäume, Gras, Gestein des Hangs)
            for (int y = top + 1; y <= H + 8; y++) {
                if (!this.b.get(x, y, z).isAir()) {
                    this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                }
            }
            if (d <= LAKE + 0.4) {
                // der Lavasee
                this.b.set(x, top, z, Blocks.LAVA.defaultBlockState());
                this.b.set(x, top - 1, z, Blocks.MAGMA_BLOCK.defaultBlockState());
                return;
            }
            if (d < RIM) {
                // die Kraterwand: dunkles Gestein, nah am See glühend
                this.b.set(x, top, z, d < LAKE + 1.6 || this.b.chance(x, top, z, 0.12f) ? this.glowing
                        : this.b.chance(x, top, z, 0.5f) ? Blocks.BLACKSTONE.defaultBlockState() : this.cobbled);
                return;
            }
            if (flow < 1.0) {
                // ein erkalteter Lavastrom: oben glüht er noch, weiter unten Basalt mit glühenden Rissen
                boolean upper = d < R * 0.55;
                BlockState surface = flow < 0.45
                        ? (upper || this.b.chance(x, top, z, 0.25f) ? this.glowing : Blocks.BASALT.defaultBlockState())
                        : (upper ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState());
                this.b.set(x, top, z, surface);
                return;
            }
            // die Flanke: Asche, Gestein, Basalt – fleckig
            float n = this.smooth(x, z, 5, 37);
            BlockState surface = n < 0.42f ? this.ash : n < 0.75f ? this.rock : n < 0.9f ? this.cobbled : Blocks.BASALT.defaultBlockState();
            this.b.set(x, top, z, surface);
            if (surface == this.ash && this.b.chance(x, top + 1, z, 0.35f)) {
                this.b.set(x, top + 1, z, ModBlocks.ASH_LAYER.get().defaultBlockState().setValue(SnowLayerBlock.LAYERS,
                        1 + (this.b.chance(x, 7, z, 0.3f) ? 1 : 0)));
            } else if (d > RIM + 3 && this.b.chance(x, top + 1, z, 0.012f)) {
                // ein Felsbrocken
                this.b.set(x, top + 1, z, this.b.chance(x, 9, z, 0.5f) ? this.cobbled : Blocks.BASALT.defaultBlockState());
            }
        }

        /** Was im Berg steckt: Vulkangestein mit Basalt und Schwarzstein. */
        private BlockState inside(int x, int y, int z) {
            float n = this.b.noise(x, y, z);
            return n < 0.7f ? this.rock : n < 0.85f ? Blocks.BASALT.defaultBlockState() : n < 0.95f ? Blocks.BLACKSTONE.defaultBlockState()
                    : this.cobbled;
        }

        /** Der Fuß: verbrannte Erde unter einer Ascheschicht, Pflanzen verdorrt. */
        private void foot(int x, int z, double d) {
            int ground = Kit.groundAt(this.b, x, z, 20);
            if (ground == Integer.MIN_VALUE) {
                return;
            }
            BlockState old = this.b.get(x, ground - 1, z);
            if (!(old.is(BlockTags.SUBSTRATE_OVERWORLD) || old.is(BlockTags.SAND) || old.is(Blocks.GRAVEL) || old.is(BlockTags.TERRACOTTA))) {
                return;
            }
            double fade = (d - R) / SKIRT;
            if (!this.b.chance(x, 1, z, (float) (0.9 - fade * 0.7))) {
                return;
            }
            this.b.set(x, ground - 1, z, this.b.chance(x, 2, z, 0.65f) ? this.cinder
                    : this.b.chance(x, 5, z, 0.5f) ? Blocks.COARSE_DIRT.defaultBlockState() : this.ash);
            BlockState above = this.b.get(x, ground, z);
            if (above.canBeReplaced() || above.is(BlockTags.FLOWERS)) {
                this.b.set(x, ground, z, this.b.chance(x, 6, z, 0.45f)
                        ? ModBlocks.ASH_LAYER.get().defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
        }

        /**
         * Schlote am Rand des Lavasees: aus ihnen raucht es immer. Jeder sitzt im obersten Block der Kraterwand (vom See aus nach außen
         * der erste, der keine Lava ist) – nicht schwebend und nicht vergraben.
         */
        private void vents() {
            for (int k = 0; k < 3; k++) {
                double angle = this.flows[k] + Math.PI / 3.0;
                for (double r = LAKE + 1.0; r < RIM; r += 0.5) {
                    int x = (int) Math.round(Math.cos(angle) * r);
                    int z = (int) Math.round(Math.sin(angle) * r);
                    if (!this.b.here(x, 0, z)) {
                        break;
                    }
                    int y = H + 4;
                    while (y > FLOOR - 3 && this.b.get(x, y, z).isAir()) {
                        y--;
                    }
                    BlockState top = this.b.get(x, y, z);
                    if (y <= FLOOR - 3 || !top.getFluidState().isEmpty()) {
                        continue;
                    }
                    this.b.set(x, y, z, ModBlocks.EMBER_VENT.get().defaultBlockState());
                    break;
                }
            }
        }

        /** Verkohlte Bäume am Fuß: ein Stamm, manchmal ein Ast. */
        private void trees() {
            for (int k = 0; k < 9; k++) {
                double angle = k * Math.PI * 2.0 / 9.0 + this.b.noise(k, 11, 3) * 0.6;
                double r = R - 3 + this.b.noise(k, 12, 3) * (SKIRT + 3);
                int x = (int) Math.round(Math.cos(angle) * r);
                int z = (int) Math.round(Math.sin(angle) * r);
                if (!this.b.here(x, 0, z)) {
                    continue;
                }
                int ground = Kit.groundAt(this.b, x, z, 24);
                if (ground == Integer.MIN_VALUE || !VillageBuilder.isSolidGround(this.b.get(x, ground - 1, z))) {
                    continue;
                }
                int height = 3 + (int) (this.b.noise(k, 13, 3) * 3);
                BlockState log = ModBlocks.CHARRED_LOG.get().defaultBlockState();
                for (int y = 0; y < height; y++) {
                    this.b.set(x, ground + y, z, log);
                }
                if (this.b.noise(k, 14, 3) < 0.7f) {
                    Direction side = Direction.from2DDataValue((int) (this.b.noise(k, 15, 3) * 4));
                    int by = ground + height - 1 - (int) (this.b.noise(k, 16, 3) * 2);
                    BlockState branch = log.setValue(RotatedPillarBlock.AXIS, side.getAxis());
                    this.b.set(x + side.getStepX(), by, z + side.getStepZ(), branch);
                    if (this.b.noise(k, 17, 3) < 0.5f) {
                        this.b.set(x + side.getStepX() * 2, by + 1, z + side.getStepZ() * 2, branch);
                    }
                }
            }
        }
    }
}
