package io.github.sirschrolli.kingdomsatwar.client.sea;

import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleEntity;
import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleKind;
import io.github.sirschrolli.kingdomsatwar.entity.sea.whale.WhaleShow;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Blas, Gischt, Schaum und Tropfen der Wale (seit 2.0): Man sieht sie von weit her. */
public final class WhaleSpray implements WhaleShow {
    /** So schnell fällt Gischt (Blöcke je Tick, mehr je Tick). */
    private static final double FALL = 0.04 * 0.85;

    private static @Nullable SeaParticle add(Supplier<SimpleParticleType> type, double x, double y, double z, double xd, double yd, double zd) {
        return Minecraft.getInstance().particleEngine.createParticle(type.get(), x, y, z, xd, yd, zd) instanceof SeaParticle made ? made : null;
    }

    private static void spray(double x, double y, double z, double xd, double yd, double zd, double start, double end, double life, int wait, double sea) {
        SeaParticle made = add(ModParticles.SEA_SPRAY, x, y, z, xd, yd, zd);
        if (made != null) {
            made.shape(start, end, life).after(wait).over(sea);
        }
    }

    private static void mist(double x, double y, double z, double xd, double yd, double zd, double start, double end, double life, int wait) {
        SeaParticle made = add(ModParticles.SEA_MIST, x, y, z, xd, yd, zd);
        if (made != null) {
            made.shape(start, end, life).after(wait);
        }
    }

    private static void foam(double x, double sea, double z, double xd, double zd, double start, double end, double life, int wait) {
        SeaParticle made = add(ModParticles.SEA_FOAM, x, sea + 0.03 + Math.random() * 0.03, z, xd, 0.0, zd);
        if (made != null) {
            made.shape(start, end, life).after(wait);
        }
    }

    private static void drop(double x, double y, double z, double xd, double yd, double zd, double size, int wait, double sea) {
        SeaParticle made = add(ModParticles.SEA_DROP, x, y, z, xd, yd, zd);
        if (made != null) {
            made.shape(size, size * 0.8, 60.0).after(wait).over(sea);
        }
    }

    /**
     * Wo ein Wasserfall aufschlägt (die Hängenden Gärten): Schaum, der auf dem Becken auseinanderläuft, feine Tropfen und ein Hauch von Nebel. {@code x/y/z}: mitten im Strahl auf dem Wasser,
     * {@code ox/oz}: wohin das Wasser läuft. Einmal je Tick aufgerufen.
     */
    public static void fall(RandomSource random, double x, double y, double z, double ox, double oz, double wide) {
        ParticleStatus status = Minecraft.getInstance().options.particles().get();
        if (status == ParticleStatus.MINIMAL || status == ParticleStatus.DECREASED && random.nextBoolean()) {
            return;
        }
        double side = (random.nextDouble() - 0.5) * 2.0 * wide;
        double px = x - oz * side;
        double pz = z + ox * side;
        if (random.nextInt(3) == 0) {
            foam(px + ox * 0.35, y, pz + oz * 0.35, ox * 0.018 + random.nextGaussian() * 0.004, oz * 0.018 + random.nextGaussian() * 0.004, 0.10, 0.34, 30.0, 0);
        }
        if (random.nextInt(2) == 0) {
            spray(px + ox * 0.3, y + 0.05, pz + oz * 0.3, ox * 0.03 + random.nextGaussian() * 0.02, 0.07 + random.nextDouble() * 0.06, oz * 0.03 + random.nextGaussian() * 0.02, 0.05, 0.11, 14.0, 0, y);
        }
        if (random.nextInt(7) == 0) {
            mist(px + ox * 0.3, y + 0.15, pz + oz * 0.3, ox * 0.012, 0.012, oz * 0.012, 0.12, 0.42, 34.0, 0);
        }
    }

    /** Weniger, wenn der Spieler es so eingestellt hat oder der Wal weit weg ist. */
    private static int count(WhaleEntity whale, double wish) {
        ParticleStatus status = Minecraft.getInstance().options.particles().get();
        double far = Minecraft.getInstance().gameRenderer.mainCamera().position().distanceTo(whale.position());
        return (int) Math.ceil(wish * (status == ParticleStatus.ALL ? 1.0 : status == ParticleStatus.DECREASED ? 0.55 : 0.25) * Mth.clamp(1.35 - far / 130.0, 0.4, 1.0));
    }

    /** Der Blas: eine Säule aus Nebel und feinen Tropfen, beim Pottwal schräg nach vorn links. */
    @Override
    public void blow(WhaleEntity whale) {
        RandomSource random = whale.getRandom();
        WhaleKind.Spout s = whale.kind.spout;
        Vec3 at = whale.point(s.ahead(), s.up());
        Vec3 f = Vec3.directionFromRotation(0.0f, whale.getYRot());
        double high = s.height() * whale.getScale();
        double leanX = f.x * s.lean() + f.z * s.left();
        double leanZ = f.z * s.lean() - f.x * s.left();
        int puffs = count(whale, 34 + high * 15);
        for (int i = 0; i < puffs; i++) {
            double k = (i + random.nextDouble()) / puffs;                                       // 0 unten … 1 oben
            double up = high * (0.10 + 0.90 * k) * 0.104;
            double wide = 0.006 + 0.020 * k * Math.sqrt(high);
            mist(at.x + random.nextGaussian() * 0.07, at.y + 0.1, at.z + random.nextGaussian() * 0.07, leanX * up + random.nextGaussian() * wide, up, leanZ * up + random.nextGaussian() * wide,
                    0.12 + 0.034 * k * high, 0.20 + high * (0.048 + 0.062 * k), (17 + high * 2.2) * (0.6 + 0.8 * k), random.nextInt(8));
        }
        int jets = count(whale, 10 + high * 3);
        for (int i = 0; i < jets; i++) {
            double up = Math.sqrt(2.0 * FALL * high * (0.25 + 0.6 * random.nextDouble()));
            spray(at.x, at.y, at.z, leanX * up + random.nextGaussian() * 0.03, up, leanZ * up + random.nextGaussian() * 0.03, 0.13, 0.42, 20 + high * 2, random.nextInt(6), at.y - 1.0);
        }
    }

    /** Er bricht durch die Oberfläche: Ein Wall aus Wasser steht ringsum auf und fällt in sich zusammen. */
    @Override
    public void leap(WhaleEntity whale) {
        double size = whale.kind.length * whale.getScale();
        Vec3 at = whale.point(whale.kind.length * 0.16, 0.0);
        crown(whale, at, size * 0.62, 0.62);
    }

    @Override
    public void crash(WhaleEntity whale, Vec3 at, double size) {
        crown(whale, at, size, 1.0);
    }

    /**
     * Die Krone: Ringsum schießen Finger aus Wasser auf, jeder eine Reihe von Ballen, die auseinandergezogen wird und zurückfällt; in der Mitte schlägt das Loch im Wasser zu, und ein
     * Strahl steigt hinterher. Danach hängt Nebel über der Stelle, und auf dem Wasser breitet sich Schaum aus.
     */
    private static void crown(WhaleEntity whale, Vec3 at, double size, double strength) {
        RandomSource random = whale.getRandom();
        double sea = surface(whale, at);
        Vec3 f = Vec3.directionFromRotation(0.0f, whale.getYRot());
        Vec3 s = new Vec3(-f.z, 0.0, f.x);
        double high = (1.0 + size * 0.42) * strength;
        int fingers = count(whale, 9 + size * 2.6);
        for (int i = 0; i < fingers; i++) {
            double a = (i + random.nextDouble()) / fingers * Mth.TWO_PI;
            double c = Math.cos(a);
            double n = Math.sin(a);
            double x = at.x + f.x * c * size * 0.34 + s.x * n * size * 0.17;
            double z = at.z + f.z * c * size * 0.34 + s.z * n * size * 0.17;
            double ox = f.x * c * 0.7 + s.x * n;
            double oz = f.z * c * 0.7 + s.z * n;
            double up = Math.sqrt(2.0 * FALL * high * (0.28 + 0.95 * Math.pow(random.nextDouble(), 1.6)));
            double out = up * (0.16 + 0.26 * random.nextDouble());
            int wait = random.nextInt(3);
            int balls = 5 + random.nextInt(3);
            for (int b = 0; b < balls; b++) {
                double q = 0.34 + 0.66 * (b + random.nextDouble() * 0.7) / balls;
                double big = (0.16 + size * 0.040) * (1.25 - 0.55 * q);
                spray(x, sea + 0.1, z, ox * out * q + random.nextGaussian() * 0.012, up * q, oz * out * q + random.nextGaussian() * 0.012, big, big * 2.1, Mth.clamp(2.05 * up * q / FALL, 12.0, 64.0), wait, sea);
            }
        }
        // der Strahl aus der Mitte, einen Augenblick später
        int jet = count(whale, 5 + size * 1.3);
        for (int i = 0; i < jet; i++) {
            double up = Math.sqrt(2.0 * FALL * high * (0.25 + 0.95 * random.nextDouble()));
            double big = 0.14 + size * 0.036;
            spray(at.x + random.nextGaussian() * size * 0.05, sea, at.z + random.nextGaussian() * size * 0.05, random.nextGaussian() * 0.022, up, random.nextGaussian() * 0.022, big, big * 1.9,
                    Mth.clamp(2.05 * up / FALL, 14.0, 64.0), 8 + random.nextInt(6), sea);
        }
        int puffs = count(whale, 3 + size * 1.1 * strength);
        for (int i = 0; i < puffs; i++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = Math.sqrt(random.nextDouble());
            double x = at.x + (f.x * Math.cos(a) * 0.42 + s.x * Math.sin(a) * 0.26) * size * r;
            double z = at.z + (f.z * Math.cos(a) * 0.42 + s.z * Math.sin(a) * 0.26) * size * r;
            mist(x, sea + 0.3, z, Math.cos(a) * 0.05, 0.05 + 0.030 * high * random.nextDouble(), Math.sin(a) * 0.05, 0.16 + size * 0.016, 0.34 + size * 0.036, 20 + size * 0.8, 4 + random.nextInt(10));
        }
        int patches = count(whale, 10 + size * 4.6);
        for (int i = 0; i < patches; i++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = Math.sqrt(random.nextDouble()) * 1.25;
            double x = at.x + (f.x * Math.cos(a) * 0.46 + s.x * Math.sin(a) * 0.30) * size * r;
            double z = at.z + (f.z * Math.cos(a) * 0.46 + s.z * Math.sin(a) * 0.30) * size * r;
            foam(x, sea, z, Math.cos(a) * 0.022, Math.sin(a) * 0.022, 0.25 + size * 0.02, 0.55 + size * 0.075, 90 + size * 6, 2 + (int) (r * 9) + random.nextInt(8));
        }
        int drops = count(whale, 14 + size * 8 * strength);
        for (int i = 0; i < drops; i++) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double up = Math.sqrt(2.0 * FALL * high * (0.3 + 1.25 * random.nextDouble()));
            double out = up * (0.15 + 0.55 * random.nextDouble());
            double r = size * 0.16;
            drop(at.x + Math.cos(a) * r, sea + 0.1, at.z + Math.sin(a) * r, Math.cos(a) * out, up, Math.sin(a) * out, 0.05 + 0.05 * random.nextDouble(), random.nextInt(4), sea);
        }
        for (int i = count(whale, 20 + size * 3); i > 0; i--) {
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = size * 0.3 * random.nextDouble();
            whale.level().addParticle(ParticleTypes.BUBBLE, at.x + Math.cos(a) * r, sea - 0.5 - random.nextDouble() * 2.5, at.z + Math.sin(a) * r, 0.0, 0.05, 0.0);
        }
    }

    @Override
    public void follow(WhaleEntity whale) {
        if (whale.isRemoved() || !whale.level().tickRateManager().runsNormally()) {
            return;
        }
        RandomSource random = whale.getRandom();
        double length = whale.kind.length;
        Vec3 center = whale.center();
        double sea = surface(whale, center);
        double above = center.y - sea;
        double thick = whale.getBbHeight() * 0.5;
        if (above > thick * 0.55 && above < 40.0 && !whale.onGround()) {
            // er ist in der Luft: Das Wasser strömt an ihm herab
            for (int i = count(whale, 3 + length * 0.45); i > 0; i--) {
                Vec3 p = whale.point((random.nextDouble() - 0.55) * length * 0.8, -thick * 0.7 / whale.getScale()).add(random.nextGaussian() * thick * 0.35, 0.0, random.nextGaussian() * thick * 0.35);
                if (random.nextInt(3) == 0) {
                    spray(p.x, p.y, p.z, random.nextGaussian() * 0.02, 0.02, random.nextGaussian() * 0.02, 0.14, 0.42, 22, 0, sea);
                } else {
                    drop(p.x, p.y, p.z, random.nextGaussian() * 0.04, 0.03, random.nextGaussian() * 0.04, 0.04 + 0.05 * random.nextDouble(), 0, sea);
                }
            }
            return;
        }
        // mit dem Rücken über Wasser: Schaum an den Flanken und hinter der Fluke
        double speed = whale.position().subtract(whale.xo, whale.yo, whale.zo).horizontalDistance();
        if (Math.abs(above + thick * 0.35) < thick * 0.75 && speed > 0.02 && whale.tickCount % 3 == 0) {
            Vec3 f = Vec3.directionFromRotation(0.0f, whale.getYRot());
            Vec3 s = new Vec3(-f.z, 0.0, f.x);
            double side = random.nextBoolean() ? 1.0 : -1.0;
            double along = (random.nextDouble() * 0.85 - 0.5) * length * whale.getScale();
            double wide = thick * (0.55 + 0.35 * random.nextDouble());
            foam(center.x + f.x * along + s.x * side * wide, sea, center.z + f.z * along + s.z * side * wide, s.x * side * 0.012, s.z * side * 0.012, 0.22, 0.5 + length * 0.02, 70, 0);
            Vec3 tail = whale.point(-length * 0.5, 0.0);
            foam(tail.x + random.nextGaussian() * 0.5, sea, tail.z + random.nextGaussian() * 0.5, 0.0, 0.0, 0.3, 0.6 + length * 0.04, 110, 0);
        }
    }

    /** Wo hier die Oberfläche liegt (sonst die Höhe des Aufschlags). */
    private static double surface(WhaleEntity whale, Vec3 at) {
        BlockPos.MutableBlockPos p = BlockPos.containing(at).mutable().move(0, 5, 0);
        for (int i = 0; i < 16; i++) {
            if (!whale.level().getFluidState(p).isEmpty()) {
                return p.getY() + 0.89;
            }
            p.move(0, -1, 0);
        }
        return at.y;
    }
}
