package io.github.sirschrolli.kingdomsatwar.entity.hunt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Was die Wesen der Wilden Jagd (3.5.2) gemeinsam haben: Sie sind Geister und reiten durch die Luft – durch Laub und Fels hindurch,
 * ohne Schwere. Hier liegen das Lenken (sanft auf eine Geschwindigkeit zu), das Ausrichten nach der Bewegung, die Höhe über dem
 * Gelände und das Vergehen.
 */
public final class Spectral {
    private Spectral() {}

    /**
     * Lenkt das Wesen auf einen Punkt zu: die Geschwindigkeit nähert sich {@code speed} Blöcken je Tick in Richtung des Punkts
     * ({@code grip} 0..1: wie schnell es umlenkt); nah am Ziel wird es langsamer.
     */
    public static void steer(Mob mob, Vec3 to, double speed, double grip) {
        Vec3 delta = to.subtract(mob.position());
        double dist = delta.length();
        Vec3 want = dist < 1.0e-3 ? Vec3.ZERO : delta.scale(Math.min(speed, dist * 0.35) / dist);
        mob.setDeltaMovement(mob.getDeltaMovement().lerp(want, grip));
    }

    /** Dreht das Wesen in seine Flugrichtung (wenn es sich merklich bewegt). */
    public static void faceMotion(Mob mob) {
        Vec3 v = mob.getDeltaMovement();
        if (v.horizontalDistanceSqr() > 0.0004) {
            float yaw = (float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90.0f;
            faceYaw(mob, Mth.approachDegrees(mob.getYRot(), yaw, 12.0f));
        }
    }

    /** Dreht das Wesen (Leib und Kopf) zu einem Ziel hin. */
    public static void faceTowards(Mob mob, Vec3 to, float step) {
        double dx = to.x - mob.getX();
        double dz = to.z - mob.getZ();
        if (dx * dx + dz * dz > 1.0e-4) {
            float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
            faceYaw(mob, Mth.approachDegrees(mob.getYRot(), yaw, step));
        }
    }

    public static void faceYaw(Mob mob, float yaw) {
        mob.setYRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
    }

    /** Die Höhe des Geländes (Oberkante dessen, was Bewegung aufhält, Laub eingeschlossen) an dieser Stelle. */
    public static int ground(Level level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
    }

    /** Hebt einen Punkt mindestens {@code clearance} Blöcke über das Gelände. */
    public static Vec3 above(Level level, Vec3 at, double clearance) {
        double min = ground(level, at.x, at.z) + clearance;
        return at.y < min ? new Vec3(at.x, min, at.z) : at;
    }

    /** Steht dieses Wesen unter freiem Himmel (nichts Festes über dem Kopf)? */
    public static boolean underSky(LivingEntity e) {
        return e.level().canSeeSky(BlockPos.containing(e.getX(), e.getEyeY(), e.getZ()));
    }

    /** Hockt es geduckt (nur Spieler; wer sich duckt, den übersieht die Jagd beim Vorbeiritt)? */
    public static boolean lyingLow(LivingEntity e) {
        return e.isCrouching() || e.isSwimming() || e.isVisuallySwimming();
    }

    /** Ein Geist vergeht: ein Wirbel aus Seelenlicht und Nebel, dann ist er fort. */
    public static void vanish(ServerLevel level, Entity e) {
        level.sendParticles(ParticleTypes.SOUL, e.getX(), e.getY(0.5), e.getZ(), 14, e.getBbWidth() * 0.4, e.getBbHeight() * 0.35,
                e.getBbWidth() * 0.4, 0.04);
        level.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY(0.5), e.getZ(), 10, e.getBbWidth() * 0.4, e.getBbHeight() * 0.3,
                e.getBbWidth() * 0.4, 0.02);
        e.discard();
    }

    /** Ein Hauch Geisterlicht hinter dem Reiter (nur gelegentlich, damit es nicht zu viel wird). */
    public static void trail(Level level, Entity e, double spread) {
        if (level.getRandom().nextInt(3) != 0) {
            return;
        }
        Vec3 back = e.position().subtract(e.getDeltaMovement().scale(2.0));
        int roll = level.getRandom().nextInt(6);
        level.addParticle(roll == 0 ? ParticleTypes.SOUL_FIRE_FLAME : roll == 1 ? ParticleTypes.END_ROD : ParticleTypes.WHITE_ASH,
                back.x + (level.getRandom().nextDouble() - 0.5) * spread, back.y + level.getRandom().nextDouble() * e.getBbHeight() * 0.6,
                back.z + (level.getRandom().nextDouble() - 0.5) * spread, 0.0, 0.01, 0.0);
    }
}
