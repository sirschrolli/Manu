package io.github.sirschrolli.kingdomsatwar.urmeer.feature;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * Felsen im Tiefseegraben (seit 2.0): mal ein Bogen, den die Strömung aus dem Fels gewaschen hat, mal eine Gruppe schlanker Nadeln, die sich aneinanderlehnen. Auf
 * ihren Simsen wachsen Leuchtalgen und Farne, daran erkennt man sie im Dunkeln.
 */
public record SeaArchFeature(BlockState rock, BlockState band) implements Feature {
    public static final MapCodec<SeaArchFeature> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BlockState.CODEC.fieldOf("rock").forGetter(SeaArchFeature::rock),
            BlockState.CODEC.fieldOf("band").forGetter(SeaArchFeature::band)).apply(i, SeaArchFeature::new));

    @Override
    public MapCodec<SeaArchFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        int floor = DeepKit.floor(level, origin.getX(), origin.getZ());
        if (!DeepKit.ground(level.getBlockState(new BlockPos(origin.getX(), floor - 1, origin.getZ())))
                || !DeepKit.open(level.getBlockState(new BlockPos(origin.getX(), floor + 22, origin.getZ())))) {
            return false;
        }
        int reach = random.nextInt(5) < 3 ? this.arch(level, random, origin) : this.needles(level, random, origin);
        if (reach <= 0) {
            return false;
        }
        // auf den Simsen: Leuchtalgen, hier und da ein Farn oder eine Glocke
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                BlockState below = level.getBlockState(new BlockPos(x, DeepKit.floor(level, x, z) - 1, z));
                if (!below.is(this.rock.getBlock()) && !below.is(this.band.getBlock())) {
                    continue;
                }
                float r = random.nextFloat();
                if (r < 0.34f) {
                    DeepKit.plant(level, x, z, SeaBlocks.GLOW_ALGAE.get().defaultBlockState());
                } else if (r < 0.46f) {
                    DeepKit.plant(level, x, z, (r < 0.42f ? DeepBlocks.SPIRAL_FERN : DeepBlocks.GLOW_BELL).get().defaultBlockState());
                }
            }
        }
        return true;
    }

    /** Ein Bogen zwischen zwei breiten Füßen; gibt zurück, wie weit er reicht. */
    private int arch(WorldGenLevel level, RandomSource random, BlockPos origin) {
        double yaw = random.nextDouble() * Mth.PI;
        double dx = Math.cos(yaw);
        double dz = Math.sin(yaw);
        double half = 6.0 + random.nextDouble() * 4.0;
        double high = 7.0 + random.nextDouble() * 6.0;
        double thick = 1.35 + random.nextDouble() * 0.8;
        double lean = (random.nextDouble() - 0.5) * 3.0;
        double phase = random.nextDouble() * 6.0;
        double fa = DeepKit.floor(level, Mth.floor(origin.getX() - dx * half), Mth.floor(origin.getZ() - dz * half));
        double fb = DeepKit.floor(level, Mth.floor(origin.getX() + dx * half), Mth.floor(origin.getZ() + dz * half));
        if (Math.abs(fa - fb) > 6.0) {
            return 0;
        }
        for (double t = 0.0; t <= 1.0; t += 0.028) {
            double a = t * Mth.PI;
            double s = -Math.cos(a) * half;
            double up = Math.pow(Math.sin(a), 0.72) * high;
            double side = Math.sin(a) * lean + Math.sin(t * 7.0 + phase) * 0.6;
            double r = thick * (1.0 + 0.55 * Math.pow(Math.abs(Math.cos(a)), 3.0) + 0.18 * Math.sin(t * 11.0 + phase));
            this.ball(level, random, origin.getX() + 0.5 + dx * s - dz * side, Mth.lerp(t, fa, fb) - 0.8 + up, origin.getZ() + 0.5 + dz * s + dx * side, r);
        }
        return Mth.ceil(half + thick + 2.0);
    }

    /** Ein paar schlanke Nadeln, die höchste in der Mitte. */
    private int needles(WorldGenLevel level, RandomSource random, BlockPos origin) {
        int count = 2 + random.nextInt(4);
        for (int i = 0; i < count; i++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double far = i == 0 ? 0.0 : 2.4 + random.nextDouble() * 4.6;
            double x = origin.getX() + 0.5 + Math.cos(a) * far;
            double z = origin.getZ() + 0.5 + Math.sin(a) * far;
            double floor = DeepKit.floor(level, Mth.floor(x), Mth.floor(z));
            double high = (i == 0 ? 11.0 + random.nextDouble() * 9.0 : 4.0 + random.nextDouble() * 8.0);
            double foot = 1.3 + high * 0.085;
            // (die kleinen neigen sich nach außen)
            double lx = (random.nextDouble() - 0.5) * 0.16 + Math.cos(a) * far * 0.02;
            double lz = (random.nextDouble() - 0.5) * 0.16 + Math.sin(a) * far * 0.02;
            for (double y = -1.0; y <= high; y += 0.6) {
                double k = Math.max(0.0, y / high);
                double r = Mth.lerp(Math.pow(k, 0.8), foot, 0.42) * (1.0 + 0.14 * Math.sin(y * 1.1 + a));
                this.ball(level, random, x + lx * y, floor + y, z + lz * y, r);
            }
        }
        return 10;
    }

    private void ball(WorldGenLevel level, RandomSource random, double x, double y, double z, double r) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = Mth.floor(x - r); i <= Mth.floor(x + r); i++) {
            for (int j = Mth.floor(y - r); j <= Mth.floor(y + r); j++) {
                for (int k = Mth.floor(z - r); k <= Mth.floor(z + r); k++) {
                    double d = Math.sqrt(Mth.square(i + 0.5 - x) + Mth.square(j + 0.5 - y) + Mth.square(k + 0.5 - z));
                    if (d <= r + 0.12) {
                        // (waagerechte Bänder wie in geschichtetem Fels)
                        DeepKit.fill(level, at.set(i, j, k), Math.floorMod(j, 5) == 0 || random.nextInt(14) == 0 ? this.band : this.rock);
                    }
                }
            }
        }
    }
}
