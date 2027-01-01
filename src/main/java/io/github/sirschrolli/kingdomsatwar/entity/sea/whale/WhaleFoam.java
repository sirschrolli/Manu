package io.github.sirschrolli.kingdomsatwar.entity.sea.whale;

import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Blas, Gischt und Spritzer der Wale (nur auf dem Bildschirm; der Server sagt bloß, wann). Man sieht sie von weit her. */
final class WhaleFoam {
    private WhaleFoam() {}

    private static void add(Level level, ParticleOptions kind, double x, double y, double z, double dx, double dy, double dz) {
        level.addAlwaysVisibleParticle(kind, true, x, y, z, dx, dy, dz);
    }

    /** Der Blas: eine Säule aus Nebel, beim Pottwal schräg nach vorn links. */
    static void blow(WhaleEntity whale) {
        Level level = whale.level();
        RandomSource random = whale.getRandom();
        WhaleKind.Spout s = whale.kind.spout;
        Vec3 at = whale.point(s.ahead(), s.up());
        Vec3 f = Vec3.directionFromRotation(0.0f, whale.getYRot());
        double high = s.height() * whale.getScale();
        int puffs = (int) (30 + high * 12);
        for (int i = 0; i < puffs; i++) {
            double up = high / 14.0 * (0.25 + 0.85 * random.nextDouble());
            double wide = 0.010 + up * 0.10;
            add(level, ParticleTypes.CLOUD, at.x + random.nextGaussian() * 0.10, at.y + random.nextDouble() * 0.3, at.z + random.nextGaussian() * 0.10,
                    (f.x * s.lean() + f.z * s.left()) * up + random.nextGaussian() * wide, up, (f.z * s.lean() - f.x * s.left()) * up + random.nextGaussian() * wide);
        }
        for (int i = 0; i < 26; i++) {
            add(level, ParticleTypes.SPLASH, at.x + random.nextGaussian() * 0.35, at.y + random.nextDouble() * high * 0.5, at.z + random.nextGaussian() * 0.35, 0.0, 0.1, 0.0);
        }
    }

    /** Er bricht durch die Oberfläche: Schaum ringsum. */
    static void leap(WhaleEntity whale) {
        ring(whale, whale.point(whale.kind.length * 0.2, 0.0), whale.kind.length * whale.getScale(), 0.5);
    }

    /** Etwas Großes schlägt aufs Wasser: eine Krone aus Gischt, Tropfen hoch in der Luft, Blasen darunter. {@code size}: wie lang, was da aufschlägt (Blöcke). */
    static void crash(WhaleEntity whale, Vec3 at, double size) {
        ring(whale, at, size, 1.0);
    }

    private static void ring(WhaleEntity whale, Vec3 at, double size, double strength) {
        Level level = whale.level();
        RandomSource random = whale.getRandom();
        double y = surface(whale, at);
        double wide = size * 0.24;
        Vec3 f = Vec3.directionFromRotation(0.0f, whale.getYRot());
        int puffs = (int) (size * 15 * strength) + 10;
        for (int i = 0; i < puffs; i++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = wide * (0.5 + 0.7 * random.nextDouble());
            double along = (random.nextDouble() - 0.5) * size * 0.55;                          // (der Leib ist lang: die Krone auch)
            double up = (0.10 + random.nextDouble() * 0.045 * size) * (0.6 + 0.4 * strength);
            double out = 0.04 + 0.016 * size * random.nextDouble();
            add(level, ParticleTypes.CLOUD, at.x + Mth.cos((float) a) * r + f.x * along, y + random.nextDouble() * 0.4, at.z + Mth.sin((float) a) * r + f.z * along,
                    Mth.cos((float) a) * out, up, Mth.sin((float) a) * out);
        }
        int drops = (int) (size * 11 * strength) + 8;
        for (int i = 0; i < drops; i++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = wide * (0.4 + 0.9 * random.nextDouble());
            double along = (random.nextDouble() - 0.5) * size * 0.5;
            double out = 0.06 + 0.02 * size * random.nextDouble();
            add(level, ModParticles.BOSS_WATER.get(), at.x + Mth.cos((float) a) * r + f.x * along, y + 0.2, at.z + Mth.sin((float) a) * r + f.z * along,
                    Mth.cos((float) a) * out, 0.20 + random.nextDouble() * 0.05 * size, Mth.sin((float) a) * out);
        }
        for (int i = 0; i < drops * 2; i++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = wide * (0.6 + 1.8 * random.nextDouble());
            add(level, i % 3 == 0 ? ParticleTypes.FISHING : ParticleTypes.SPLASH, at.x + Mth.cos((float) a) * r, y + 0.1, at.z + Mth.sin((float) a) * r,
                    Mth.cos((float) a) * 0.12, 0.02, Mth.sin((float) a) * 0.12);
            if (i % 2 == 0) {
                add(level, ParticleTypes.BUBBLE, at.x + Mth.cos((float) a) * r * 0.7, y - 0.4 - random.nextDouble() * 2.0, at.z + Mth.sin((float) a) * r * 0.7,
                        Mth.cos((float) a) * 0.05, 0.04, Mth.sin((float) a) * 0.05);
            }
        }
    }

    /** Wo hier die Oberfläche liegt (sonst die Höhe des Aufschlags). */
    private static double surface(WhaleEntity whale, Vec3 at) {
        net.minecraft.core.BlockPos.MutableBlockPos p = net.minecraft.core.BlockPos.containing(at).mutable().move(0, 5, 0);
        for (int i = 0; i < 12; i++) {
            if (!whale.level().getFluidState(p).isEmpty()) {
                return p.getY() + 0.9;
            }
            p.move(0, -1, 0);
        }
        return at.y;
    }
}
