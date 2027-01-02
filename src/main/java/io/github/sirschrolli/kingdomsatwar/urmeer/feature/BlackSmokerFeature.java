package io.github.sirschrolli.kingdomsatwar.urmeer.feature;

import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * Schwarze Raucher (seit 2.0, in den Schlotfeldern): ein krummer Turm aus Schlotgestein, bis sechsundzwanzig Blöcke hoch, mit Simsen aus Schwefel, auf denen
 * sich das heiße Wasser staut; darum kleinere Schlote. Über der höchsten Öffnung steigt ein Strom aus Blasen bis zur Oberfläche – wer ihn findet, kann darin
 * atmen und kommt schnell nach oben. Am Fuß leben Riesenröhrenwürmer.
 */
public record BlackSmokerFeature() implements Feature {
    public static final MapCodec<BlackSmokerFeature> CODEC = MapCodec.unit(BlackSmokerFeature::new);

    @Override
    public MapCodec<BlackSmokerFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        int floor = DeepKit.floor(level, origin.getX(), origin.getZ());
        if (!DeepKit.ground(level.getBlockState(new BlockPos(origin.getX(), floor - 1, origin.getZ()))) || !DeepKit.firm(level, origin, floor)) {
            return false;
        }
        this.bed(level, random, origin, 9 + random.nextInt(3));
        int height = 12 + random.nextInt(15);
        if (!this.chimney(level, random, origin.getX(), origin.getZ(), height, 2.4 + height * 0.085, true)) {
            return false;
        }
        int more = 2 + random.nextInt(3);
        double turn = random.nextDouble() * Mth.TWO_PI;
        for (int i = 0; i < more; i++) {
            double a = turn + Mth.TWO_PI * i / more + random.nextDouble() * 0.6;
            double d = 5.5 + random.nextDouble() * 3.5;
            this.chimney(level, random, origin.getX() + Mth.floor(Math.cos(a) * d), origin.getZ() + Mth.floor(Math.sin(a) * d), 3 + random.nextInt(8),
                    1.1 + random.nextDouble() * 0.7, false);
        }
        BlockState worms = DeepBlocks.GIANT_TUBE_WORMS.get().defaultBlockState();
        int tufts = 3 + random.nextInt(3);
        for (int t = 0; t < tufts; t++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double d = 3.5 + random.nextDouble() * 5.5;
            int cx = origin.getX() + Mth.floor(Math.cos(a) * d);
            int cz = origin.getZ() + Mth.floor(Math.sin(a) * d);
            for (int i = 0; i < 9; i++) {
                DeepKit.plant(level, cx + random.nextInt(3) - random.nextInt(3), cz + random.nextInt(3) - random.nextInt(3), worms);
            }
        }
        return true;
    }

    /** Der Grund ringsum: Schlotgestein, Kruste und Basalt in einem ausgefransten Fleck. */
    private void bed(WorldGenLevel level, RandomSource random, BlockPos origin, int radius) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) / radius;
                if (d > 1.0 || random.nextFloat() < d * d) {
                    continue;
                }
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                pos.set(x, DeepKit.floor(level, x, z) - 1, z);
                if (DeepKit.ground(level.getBlockState(pos))) {
                    float r = random.nextFloat();
                    level.setBlock(pos, (r < 0.56f ? SeaBlocks.VENT_ROCK.get() : r < 0.78f ? SeaBlocks.SULFUR_CRUST.get() : Blocks.SMOOTH_BASALT).defaultBlockState(), 2);
                }
            }
        }
    }

    /** Ein Schlot: unten breit, nach oben schlank und ein wenig krumm, mit Simsen; oben glüht die Öffnung. */
    private boolean chimney(WorldGenLevel level, RandomSource random, int x0, int z0, int height, double foot, boolean main) {
        int y0 = DeepKit.floor(level, x0, z0);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = 0; y < height + 4; y++) {
            if (!DeepKit.open(level.getBlockState(at.set(x0, y0 + y, z0)))) {
                return false;
            }
        }
        BlockState rock = SeaBlocks.VENT_ROCK.get().defaultBlockState();
        BlockState crust = SeaBlocks.SULFUR_CRUST.get().defaultBlockState();
        double cx = x0 + 0.5;
        double cz = z0 + 0.5;
        double wayX = (random.nextDouble() - 0.5) * 0.3;
        double wayZ = (random.nextDouble() - 0.5) * 0.3;
        int ledge = 3 + random.nextInt(3);
        for (int y = -2; y < height; y++) {
            double k = Math.max(0.0, 1.0 - (double) Math.max(0, y) / height);
            double r = foot * Math.pow(k, 1.45) + (main ? 0.95 : 0.55);
            boolean sill = main && y == ledge && y < height - 3;
            if (sill) {
                ledge += 4 + random.nextInt(4);
            }
            if (y > 0) {
                wayX = Mth.clamp(wayX + (random.nextDouble() - 0.5) * 0.16, -0.32, 0.32);
                wayZ = Mth.clamp(wayZ + (random.nextDouble() - 0.5) * 0.16, -0.32, 0.32);
                cx += wayX;
                cz += wayZ;
            }
            double side = random.nextDouble() * Mth.TWO_PI;
            int reach = Mth.ceil(r + (sill ? 2.2 : 0.0));
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    int x = Mth.floor(cx) + dx;
                    int z = Mth.floor(cz) + dz;
                    double px = x + 0.5 - cx;
                    double pz = z + 0.5 - cz;
                    double d = Math.sqrt(px * px + pz * pz);
                    // der Sims steht nur auf einer Seite vor
                    double out = sill ? 2.1 * Math.max(0.0, Math.cos(Math.atan2(pz, px) - side)) : 0.0;
                    if (d > r + out + (random.nextDouble() - 0.5) * 0.5) {
                        continue;
                    }
                    at.set(x, y0 + y, z);
                    BlockState old = level.getBlockState(at);
                    if (DeepKit.open(old) || y < 0 && DeepKit.ground(old)) {
                        level.setBlock(at, sill && d > r - 0.3 || random.nextFloat() < 0.10f ? crust : rock, 2);
                    }
                }
            }
            if (!main && y > 1 && random.nextInt(5) == 0) {
                Direction d = Direction.Plane.HORIZONTAL.getRandomDirection(random);
                DeepKit.fill(level, at.set(Mth.floor(cx) + d.getStepX(), y0 + y, Mth.floor(cz) + d.getStepZ()), crust);
            }
        }
        BlockPos mouth = new BlockPos(Mth.floor(cx), y0 + height, Mth.floor(cz));
        level.setBlock(mouth, SeaBlocks.HYDROTHERMAL_VENT.get().defaultBlockState(), 2);
        if (main) {
            // die Öffnung ist von einem Kranz eingefasst; nach dem Laden steigt von hier der Blasenstrom auf
            for (Direction d : Direction.Plane.HORIZONTAL) {
                DeepKit.fill(level, mouth.relative(d), random.nextFloat() < 0.35f ? crust : rock);
            }
            level.scheduleTick(mouth, SeaBlocks.HYDROTHERMAL_VENT.get(), 20 + random.nextInt(40));
        }
        return true;
    }
}
