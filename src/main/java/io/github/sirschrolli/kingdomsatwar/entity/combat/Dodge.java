package io.github.sirschrolli.kingdomsatwar.entity.combat;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Vor einem Geschoss zur Seite springen – die Lauernden können es von Natur aus, die anderen lernen es im Kampf (seit 2.0, siehe {@code Habits}). */
public final class Dodge {
    private Dodge() {}

    /** Zu welcher Seite es springen müsste ({@code null}: Es kommt kein Geschoss, das es träfe). */
    public static @Nullable Vec3 side(ServerLevel level, Mob mob, double range) {
        Vec3 me = mob.position().add(0.0, mob.getBbHeight() * 0.5, 0.0);
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, mob.getBoundingBox().inflate(range))) {
            Entity owner = shot.getOwner();
            if (owner == mob || owner instanceof Enemy || shot.onGround()) {
                continue;
            }
            Vec3 v = shot.getDeltaMovement();
            double speed = v.length();
            if (speed < 0.4) {
                continue;
            }
            Vec3 rel = me.subtract(shot.position());
            double along = rel.dot(v) / speed;
            if (along <= 0.0 || along > range) {
                continue;
            }
            Vec3 closest = shot.position().add(v.scale(along / speed));
            if (closest.distanceTo(me) > Math.max(1.3, mob.getBbWidth())) {
                continue;
            }
            Vec3 side = new Vec3(-v.z, 0.0, v.x);
            if (side.lengthSqr() < 1.0e-4) {
                return null;
            }
            side = side.normalize();
            return mob.getRandom().nextBoolean() ? side.scale(-1.0) : side;
        }
        return null;
    }

    /** Ein kurzer Satz in diese Richtung. */
    public static void jump(ServerLevel level, Mob mob, Vec3 way, double power, double lift) {
        mob.setDeltaMovement(way.x * power, lift, way.z * power);
        mob.needsSync = true;
        level.sendParticles(ParticleTypes.CLOUD, mob.getX(), mob.getY() + 0.1, mob.getZ(), 6, 0.25, 0.05, 0.25, 0.02);
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.BREEZE_JUMP, SoundSource.HOSTILE, 0.5f, 1.4f);
    }
}
