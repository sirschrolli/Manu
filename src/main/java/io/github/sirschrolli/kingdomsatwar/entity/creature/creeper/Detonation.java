package io.github.sirschrolli.kingdomsatwar.entity.creature.creeper;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Eine Explosion, die nur Lebewesen trifft (seit 2.0): Kein Block bricht, kein Bild fällt von der Wand, keine Beute verbrennt. Wer ganz nah steht, bekommt den
 * vollen Schaden, zum Rand hin wird es weniger; hinter einer Mauer ist man sicher, und ein erhobener Schild hilft wie bei jeder Explosion.
 */
public final class Detonation {
    /** Bis zu diesem Abstand (Blöcke) trifft sie mit voller Wucht. */
    private static final double CORE = 1.1;
    /** Andere Monster kommen mit weniger davon. */
    private static final float KIN = 0.4f;

    private final ServerLevel level;
    private final Entity source;
    private final Vec3 at;
    private final double reach;
    private final float damage;
    private @Nullable LivingEntity owner;
    private double knock = 0.8;
    private boolean quiet;

    private Detonation(ServerLevel level, Entity source, Vec3 at, double reach, float damage) {
        this.level = level;
        this.source = source;
        this.at = at;
        this.reach = reach;
        this.damage = damage;
        this.owner = source instanceof LivingEntity living ? living : null;
    }

    public static Detonation of(ServerLevel level, Entity source, Vec3 at, double reach, float damage) {
        return new Detonation(level, source, at, reach, damage);
    }

    public Detonation owner(@Nullable LivingEntity owner) {
        this.owner = owner;
        return this;
    }

    public Detonation knock(double knock) {
        this.knock = knock;
        return this;
    }

    /** Ohne Knall und Blitz (das macht dann jemand anderes). */
    public Detonation quiet() {
        this.quiet = true;
        return this;
    }

    /** Der Schaden in diesem Abstand (Blöcke), bei freier Sicht. */
    public static float damage(float full, double far, double reach) {
        if (far > reach) {
            return 0.0f;
        }
        double k = 1.0 - Mth.clamp((far - CORE) / Math.max(0.1, reach - CORE), 0.0, 1.0);
        return (float) (full * (0.1 + 0.9 * Math.pow(k, 1.25)));
    }

    /** Sie geht los. Zurück: wie viele sie getroffen hat. */
    public int go() {
        if (!this.quiet) {
            this.level.playSound(null, this.at.x, this.at.y, this.at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.4f + (float) this.reach * 0.35f,
                    0.95f + (this.level.getRandom().nextFloat() - this.level.getRandom().nextFloat()) * 0.12f);
            this.level.sendParticles(this.reach > 3.6 ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, this.at.x, this.at.y, this.at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        this.level.gameEvent(this.source, GameEvent.EXPLODE, this.at);
        DamageSource blast = this.level.damageSources().explosion(this.source, this.owner);
        int hits = 0;
        for (LivingEntity victim : this.level.getEntitiesOfClass(LivingEntity.class, new AABB(this.at, this.at).inflate(this.reach + 1.0),
                e -> e != this.source && e != this.owner && e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand))) {
            AABB box = victim.getBoundingBox();
            double dx = Math.max(0.0, Math.max(box.minX - this.at.x, this.at.x - box.maxX));
            double dy = Math.max(0.0, Math.max(box.minY - this.at.y, this.at.y - box.maxY));
            double dz = Math.max(0.0, Math.max(box.minZ - this.at.z, this.at.z - box.maxZ));
            double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
            float amount = damage(this.damage, far, this.reach);
            if (amount <= 0.0f) {
                continue;
            }
            float seen = ServerExplosion.getSeenPercent(this.at, victim);
            if (seen <= 0.05f) {
                continue;
            }
            amount *= 0.25f + 0.75f * seen;
            if (victim instanceof Enemy) {
                amount *= KIN;
            }
            boolean hurt = victim.hurtServer(this.level, blast, amount);
            hits += hurt ? 1 : 0;
            if (Fight.valid(victim) != null && this.knock > 0.0) {
                Vec3 away = victim.position().add(0.0, victim.getBbHeight() * 0.5, 0.0).subtract(this.at);
                Vec3 push = new Vec3(away.x, 0.0, away.z).normalize().scale(this.knock * (1.0 - far / (this.reach + 0.5)) * seen);
                double hold = 1.0 - Mth.clamp(victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0, 1.0);
                victim.push(push.x * hold, (0.18 + 0.22 * push.length()) * hold, push.z * hold);
                victim.needsSync = true;
            }
        }
        return hits;
    }
}
