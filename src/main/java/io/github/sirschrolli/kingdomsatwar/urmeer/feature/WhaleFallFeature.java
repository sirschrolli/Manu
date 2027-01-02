package io.github.sirschrolli.kingdomsatwar.urmeer.feature;

import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * Das Gerippe eines Wals, der vor Urzeiten hinabsank (seit 2.0, in den Knochengründen): Schädel mit Augenhöhlen und langen Kieferbögen, der Brustkorb als
 * Bogengang, durch den man schwimmen kann, und die Wirbel, die nach hinten im bleichen Sand verschwinden. Auf den Knochen sitzen Korallen.
 */
public record WhaleFallFeature() implements Feature {
    public static final MapCodec<WhaleFallFeature> CODEC = MapCodec.unit(WhaleFallFeature::new);

    @Override
    public MapCodec<WhaleFallFeature> codec() {
        return CODEC;
    }

    /** Die Lage des Gerippes: Mitte, Richtung des Kopfes und wie sich der Grund unter ihm neigt. */
    private static final class Frame {
        final WorldGenLevel level;
        final RandomSource random;
        final double x;
        final double z;
        final double dx;
        final double dz;
        final double half;
        final double tail;
        final double mid;
        final double head;
        final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

        Frame(WorldGenLevel level, RandomSource random, BlockPos origin, double yaw, double half) {
            this.level = level;
            this.random = random;
            this.x = origin.getX() + 0.5;
            this.z = origin.getZ() + 0.5;
            this.dx = Math.cos(yaw);
            this.dz = Math.sin(yaw);
            this.half = half;
            this.mid = this.ground(0.0);
            this.tail = Mth.clamp(this.ground(-half * 0.8), this.mid - 5.0, this.mid + 3.0);
            this.head = Mth.clamp(this.ground(half * 0.8), this.mid - 5.0, this.mid + 3.0);
        }

        double ground(double s) {
            return DeepKit.floor(this.level, Mth.floor(this.x + this.dx * s), Mth.floor(this.z + this.dz * s));
        }

        /** So hoch liegt der Grund unter dem Gerippe an dieser Stelle der Länge (gerade Linien zwischen Schwanz, Mitte und Kopf). */
        double base(double s) {
            double k = s / (this.half * 0.8);
            return k < 0.0 ? Mth.lerp(-k, this.mid, this.tail) : Mth.lerp(k, this.mid, this.head);
        }

        /** Ein Knochenblock: so weit vorn ({@code s}), zur Seite ({@code w}) und über dem Grund ({@code h}). */
        void bone(double s, double w, double h, Direction.Axis axis) {
            this.at.set(Mth.floor(this.x + this.dx * s - this.dz * w), Mth.floor(this.base(s) + h), Mth.floor(this.z + this.dz * s + this.dx * w));
            BlockState old = this.level.getBlockState(this.at);
            if (DeepKit.open(old) || DeepKit.ground(old)) {
                this.level.setBlock(this.at, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis), 2);
            }
        }

        Direction.Axis along() {
            return Math.abs(this.dx) > Math.abs(this.dz) ? Direction.Axis.X : Direction.Axis.Z;
        }

        Direction.Axis across() {
            return Math.abs(this.dx) > Math.abs(this.dz) ? Direction.Axis.Z : Direction.Axis.X;
        }
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        int floor = DeepKit.floor(level, origin.getX(), origin.getZ());
        if (!DeepKit.ground(level.getBlockState(new BlockPos(origin.getX(), floor - 1, origin.getZ())))) {
            return false;
        }
        double length = 24.0 + random.nextInt(7);                   // (länger geht nicht: Weiter als fünfzehn Blöcke darf ein Landschaftsteil nicht hinausreichen)
        double half = length * 0.5;
        Frame f = new Frame(level, random, origin, random.nextDouble() * Mth.TWO_PI, half);
        // nicht an einer Felswand: der Grund darf unter dem Gerippe nicht zu stark springen
        for (double s = -half * 0.9; s <= half * 0.9; s += half * 0.45) {
            if (Math.abs(f.ground(s) - f.base(s)) > 5.0) {
                return false;
            }
        }
        this.sand(f);
        double high = length * 0.225;
        double neck = half - length * 0.29;
        this.skull(f, neck, half, high);
        this.spine(f, neck, high, length);
        this.ribs(f, neck, high, length);
        this.corals(f);
        return true;
    }

    /** Der bleiche Sand, in dem alles liegt. */
    private void sand(Frame f) {
        BlockState sand = DeepBlocks.BONE_SAND.get().defaultBlockState();
        for (int s = -(int) f.half; s <= f.half; s++) {
            for (int w = -7; w <= 7; w++) {
                double d = Math.sqrt(Mth.square(s / f.half) + Mth.square(w / 7.0));
                if (d > 1.0 || f.random.nextDouble() < d * d * 0.8) {
                    continue;
                }
                int x = Mth.floor(f.x + f.dx * s - f.dz * w);
                int z = Mth.floor(f.z + f.dz * s + f.dx * w);
                f.at.set(x, DeepKit.floor(f.level, x, z) - 1, z);
                if (DeepKit.ground(f.level.getBlockState(f.at)) && !f.level.getBlockState(f.at).is(Blocks.BONE_BLOCK)) {
                    f.level.setBlock(f.at, sand, 2);
                }
            }
        }
    }

    /** Der Schädel: hinten die hohe Hirnschale mit den Augenhöhlen, vorn der schmale Oberkiefer, darunter die beiden ausladenden Kieferbögen. */
    private void skull(Frame f, double neck, double tip, double high) {
        double length = tip - neck;
        double back = length * 0.42;
        double wide = 2.1 + high * 0.24;
        double tall = 2.0 + high * 0.34;
        for (double s = 0.0; s <= back; s += 0.5) {
            double k = s / back;
            double r = Math.sin((0.18 + 0.72 * k) * Mth.PI) * 0.35 + 0.68;
            for (double a = -0.10; a <= 1.10; a += 0.045) {
                double w = Math.cos(a * Mth.PI) * wide * r;
                double h = Math.max(-0.6, Math.sin(a * Mth.PI) * tall * r) + 0.4;
                // die Augenhöhle
                if (k > 0.38 && k < 0.80 && h > 1.0 && h < 2.7 && Math.abs(w) > wide * 0.55) {
                    continue;
                }
                f.bone(neck + s, w, h, f.along());
            }
        }
        // die Rückwand mit dem Ansatz der Wirbel
        for (double w = -wide * 0.6; w <= wide * 0.6; w += 0.6) {
            for (double h = 0.6; h < tall * 0.85; h += 0.7) {
                f.bone(neck, w, h, f.along());
            }
        }
        for (double s = back; s <= length; s += 0.5) {
            double k = (s - back) / (length - back);
            double w = Mth.lerp(k, wide * 0.72, 0.45);
            double h = Mth.lerp(k, tall * 0.80, 0.9) + Math.sin(k * Mth.PI) * 0.5;
            for (double q = -w; q <= w; q += 0.6) {
                f.bone(neck + s, q, h, f.along());
            }
            f.bone(neck + s, w, h - 1.0, f.along());
            f.bone(neck + s, -w, h - 1.0, f.along());
        }
        for (double s = back * 0.35; s <= length + 0.6; s += 0.5) {
            double k = (s - back * 0.35) / (length + 0.6 - back * 0.35);
            double w = wide + 0.5 + Math.sin(Math.min(1.0, k * 1.08) * Mth.PI) * 1.9 - k * k * (wide + 0.2);
            f.bone(neck + s, w, 0.0, f.along());
            f.bone(neck + s, -w, 0.0, f.along());
        }
    }

    /** Die Wirbel: Sie kommen hoch aus dem Nacken, sinken zum Schwanz hin in den Sand und tragen oben Dornen, an den Lenden Querfortsätze. */
    private void spine(Frame f, double neck, double high, double length) {
        double end = neck + f.half;
        int nr = 0;
        for (double s = 0.0; s <= end; s += 0.5) {
            double t = s / end;
            double h = this.height(t, high);
            f.bone(neck - s, 0.0, h, f.along());
            if (s == Math.floor(s) && ++nr % 2 == 0) {
                if (t < 0.72 && f.random.nextInt(9) != 0) {
                    f.bone(neck - s, 0.0, h + 1.0, Direction.Axis.Y);
                    if (t < 0.45 && length > 22.0) {
                        f.bone(neck - s, 0.0, h + 2.0, Direction.Axis.Y);
                    }
                }
                if (t > 0.44 && t < 0.80) {
                    f.bone(neck - s, 1.0, h, f.across());
                    f.bone(neck - s, -1.0, h, f.across());
                }
            }
        }
    }

    private double height(double t, double high) {
        return high * (1.0 - Math.pow(t, 1.5)) + 0.35 + Math.sin(t * Mth.PI) * high * 0.22;
    }

    /** Die Rippen: paarweise Bögen von den Wirbeln bis in den Sand; manche sind abgebrochen. Davor liegen die Knochen der Flossen. */
    private void ribs(Frame f, double neck, double high, double length) {
        double end = neck + f.half;
        for (double s = 1.0; s < end * 0.50; s += 2.6) {
            double t = s / end;
            double h = this.height(t, high);
            double wide = (1.9 + length * 0.105) * (0.62 + 0.38 * Math.sin(Math.min(1.0, t / 0.34) * Mth.PI * 0.5)) * (t > 0.34 ? 1.0 - (t - 0.34) * 1.6 : 1.0);
            for (int side = -1; side <= 1; side += 2) {
                double broken = f.random.nextInt(5) == 0 ? 0.42 + f.random.nextDouble() * 0.3 : 1.0;
                for (double a = 0.04; a <= broken; a += 0.035) {
                    double angle = a * 0.62 * Mth.PI;
                    double w = Math.sin(angle) * wide / 0.99;
                    double y = h - (h + 1.2) * (1.0 - Math.cos(angle)) / 1.368;
                    f.bone(neck - s - a * 1.1, side * w, y, a < 0.28 ? f.across() : Direction.Axis.Y);
                }
            }
        }
        // die Flossen: Oberarm, Unterarm und ein paar Finger, flach im Sand
        for (int side = -1; side <= 1; side += 2) {
            double w0 = 2.6 + length * 0.105;
            for (double a = 0.0; a <= 1.0; a += 0.08) {
                f.bone(neck - 2.0 - a * 3.6, side * (w0 + a * 2.4), 0.0, f.along());
                if (a > 0.55) {
                    f.bone(neck - 2.0 - a * 3.9, side * (w0 + a * 2.4 - 1.2), 0.0, f.along());
                }
            }
        }
    }

    /** Auf den Knochen und im Sand ringsum: Knochenkorallen. */
    private void corals(Frame f) {
        BlockState coral = DeepKit.wet(DeepBlocks.BONE_CORAL.get().defaultBlockState());
        for (int i = 0; i < 26; i++) {
            double s = (f.random.nextDouble() * 2.0 - 1.0) * f.half;
            double w = (f.random.nextDouble() - f.random.nextDouble()) * 6.0;
            int x = Mth.floor(f.x + f.dx * s - f.dz * w);
            int z = Mth.floor(f.z + f.dz * s + f.dx * w);
            DeepKit.plant(f.level, x, z, coral);
        }
    }
}
