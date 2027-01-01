package io.github.sirschrolli.kingdomsatwar.urmeer.feature;

import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.registry.DeepBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * Turmhohe Tiefenkristalle (seit 2.0, in den Kristallklüften): eine schräge, sechskantige Säule bis achtundzwanzig Blöcke, oben schief zugespitzt, um sie
 * kleinere, die vom selben Fuß nach außen stehen – wie eine Druse, in der man schwimmen kann.
 */
public record CrystalSpireFeature() implements Feature {
    public static final MapCodec<CrystalSpireFeature> CODEC = MapCodec.unit(CrystalSpireFeature::new);

    @Override
    public MapCodec<CrystalSpireFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        int floor = DeepKit.floor(level, origin.getX(), origin.getZ());
        if (!DeepKit.ground(level.getBlockState(new BlockPos(origin.getX(), floor - 1, origin.getZ()))) || !DeepKit.firm(level, origin, floor)) {
            return false;
        }
        boolean big = random.nextInt(3) != 0;
        double length = big ? 14 + random.nextInt(15) : 6 + random.nextInt(6);
        double radius = big ? 1.7 + length * 0.045 : 1.0 + random.nextDouble() * 0.5;
        double turn = random.nextDouble() * Mth.TWO_PI;
        double lean = 0.08 + random.nextDouble() * 0.28;
        double x = origin.getX() + 0.5;
        double z = origin.getZ() + 0.5;
        this.foot(level, random, origin, floor, big ? 5 : 3);
        this.prism(level, random, x, floor - 2.0, z, turn, lean, length + 2.0, radius);
        int more = big ? 4 + random.nextInt(4) : 1 + random.nextInt(3);
        for (int i = 0; i < more; i++) {
            double a = turn + Mth.PI + Mth.TWO_PI * i / more + (random.nextDouble() - 0.5) * 0.7;
            double share = 0.28 + random.nextDouble() * 0.34;
            double off = radius * 0.8 + random.nextDouble() * 1.4;
            // (höchstens sechzehn Blöcke zur Seite: weiter darf ein Landschaftsteil nicht hinausreichen)
            this.prism(level, random, x + Math.cos(a) * off, floor - 2.0, z + Math.sin(a) * off, a, 0.35 + random.nextDouble() * 0.40,
                    Math.min(11.0, length * share) + 2.0, Math.max(0.75, radius * (0.42 + random.nextDouble() * 0.2)));
        }
        return true;
    }

    /** Ein Sockel aus Druckstein, aus dem die Kristalle brechen; auf ihm und ringsum kleine Drusen. */
    private void foot(WorldGenLevel level, RandomSource random, BlockPos origin, int floor, int radius) {
        BlockState stone = DeepBlocks.PRESSURE_STONE.base().get().defaultBlockState();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz) / radius;
                if (d > 1.0) {
                    continue;
                }
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                int ground = DeepKit.floor(level, x, z);
                if (Math.abs(ground - floor) > 4) {
                    continue;
                }
                int up = (int) Math.round((1.0 - d) * 1.9 + random.nextDouble() * 0.6 - 0.4);
                for (int y = -1; y < up; y++) {
                    at.set(x, ground + y, z);
                    if (y < 0 ? DeepKit.ground(level.getBlockState(at)) : DeepKit.open(level.getBlockState(at))) {
                        level.setBlock(at, stone, 2);
                    }
                }
            }
        }
    }

    /** Ein Kristall: sechskantig, vom Fuß in Richtung {@code turn} geneigt, im letzten Fünftel schief abgeschnitten. */
    private void prism(WorldGenLevel level, RandomSource random, double x0, double y0, double z0, double turn, double lean, double length, double radius) {
        double ax = Math.cos(turn) * Math.sin(lean);
        double ay = Math.cos(lean);
        double az = Math.sin(turn) * Math.sin(lean);
        // zwei Achsen quer dazu
        double ux = Math.cos(turn) * Math.cos(lean);
        double uy = -Math.sin(lean);
        double uz = Math.sin(turn) * Math.cos(lean);
        double vx = -Math.sin(turn);
        double vz = Math.cos(turn);
        double twist = random.nextDouble() * Mth.PI;
        double cut = random.nextDouble() * Mth.TWO_PI;
        BlockState crystal = DeepBlocks.DEEP_CRYSTAL.get().defaultBlockState();
        double ex = x0 + ax * length;
        double ey = y0 + ay * length;
        double ez = z0 + az * length;
        int reach = Mth.ceil(radius) + 1;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(Math.min(x0, ex)) - reach; x <= Mth.floor(Math.max(x0, ex)) + reach; x++) {
            for (int z = Mth.floor(Math.min(z0, ez)) - reach; z <= Mth.floor(Math.max(z0, ez)) + reach; z++) {
                for (int y = Mth.floor(y0); y <= Mth.floor(ey) + reach; y++) {
                    double px = x + 0.5 - x0;
                    double py = y + 0.5 - y0;
                    double pz = z + 0.5 - z0;
                    double along = px * ax + py * ay + pz * az;
                    double u = px * ux + py * uy + pz * uz;
                    double v = px * vx + pz * vz;
                    double d = Math.sqrt(u * u + v * v);
                    double angle = Math.atan2(v, u) + twist;
                    // sechseckig: der Abstand zur nächsten Kante
                    double sector = angle - Math.floor(angle / (Mth.PI / 3.0)) * (Mth.PI / 3.0) - Mth.PI / 6.0;
                    double hex = d * Math.cos(sector);
                    double end = length - Math.max(0.0, 0.5 + u * Math.cos(cut) + v * Math.sin(cut)) * 1.15 - hex * 0.55;
                    if (along < 0.0 || along > end || hex > radius * Math.min(1.0, 0.82 + along * 0.05)) {
                        continue;
                    }
                    BlockState old = level.getBlockState(at.set(x, y, z));
                    if (DeepKit.open(old) || along < 4.0 && DeepKit.ground(old)) {
                        level.setBlock(at, crystal, 2);
                    }
                }
            }
        }
        // Drusen an den Flanken
        int tufts = (int) (length * radius * 0.22);
        for (int i = 0; i < tufts; i++) {
            double s = 2.0 + random.nextDouble() * (length - 4.0);
            Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            at.set(Mth.floor(x0 + ax * s), Mth.floor(y0 + ay * s), Mth.floor(z0 + az * s));
            for (int step = 0; step <= reach + 1; step++) {
                at.move(side);
                if (DeepKit.open(level.getBlockState(at))) {
                    if (level.getBlockState(at.relative(side.getOpposite())).is(DeepBlocks.DEEP_CRYSTAL.get())) {
                        level.setBlock(at, DeepKit.crystals(side), 2);
                    }
                    break;
                }
            }
        }
    }
}
