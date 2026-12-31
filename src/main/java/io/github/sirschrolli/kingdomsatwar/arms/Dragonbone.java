package io.github.sirschrolli.kingdomsatwar.arms;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.item.armory.ArmoryCombat;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Was in den Waffen aus Drachenknochen steckt – je Art eine Kraft, für Klingen und Pfeile dieselbe:
 * <ul>
 *   <li><b>Feuer:</b> setzt in Brand; wer schon brennt, nimmt ein Viertel mehr Schaden.</li>
 *   <li><b>Eis:</b> verlangsamt; der dritte Treffer in Folge friert ein.</li>
 *   <li><b>Blitz:</b> jeder dritte Treffer springt auf bis zu zwei Gegner daneben über.</li>
 *   <li><b>Natur:</b> vergiftet und gibt dir ein wenig Leben zurück.</li>
 *   <li><b>Erde:</b> verbeult die Rüstung und stößt kräftig zurück.</li>
 *   <li><b>Wasser:</b> stößt fort und löscht; im Regen und im Wasser trifft es ein Viertel härter, Wesen aus Feuer anderthalbfach.</li>
 * </ul>
 */
public final class Dragonbone {
    /** So viel mehr nimmt, wer schon brennt (Feuer) oder nass ist (Wasser). */
    public static final float EDGE = 0.25f;
    public static final float AGAINST_FIRE = 0.5f;
    /** So lange (Ticks) zählt ein Treffer für den nächsten mit. */
    public static final int CHAIN_TICKS = 100;
    public static final int FREEZE_TICKS = 30;
    public static final double LEAP = 4.5;
    public static final float LEAP_DAMAGE = 4.0f;

    /** Wie oft ein Wesen kurz hintereinander getroffen wurde: von wem, wie oft, wann zuletzt. */
    private record Count(UUID by, int hits, long at) {}

    private static final Map<LivingEntity, Count> HITS = new WeakHashMap<>();

    private Dragonbone() {}

    /** Was der Treffer gegen dieses Ziel mehr anrichtet. */
    public static float bonus(DragonType type, Entity victim, float damage) {
        return switch (type) {
            case FIRE -> victim.isOnFire() ? damage * EDGE : 0.0f;
            case WATER -> victim.fireImmune() ? damage * AGAINST_FIRE : victim.isInWaterOrRain() ? damage * EDGE : 0.0f;
            default -> 0.0f;
        };
    }

    /** Ein Treffer sitzt: Die Kraft des Drachen wirkt. {@code from}: woher er kam. */
    public static void strike(ServerLevel level, DragonType type, LivingEntity target, LivingEntity attacker, Vec3 from) {
        Vec3 c = target.getBoundingBox().getCenter();
        Vec3 away = target.position().subtract(from).multiply(1.0, 0.0, 1.0);
        Vec3 dir = away.lengthSqr() < 1.0e-4 ? attacker.getLookAngle().multiply(1.0, 0.0, 1.0).normalize() : away.normalize();
        switch (type) {
            case FIRE -> {
                if (!target.fireImmune()) {
                    target.igniteForSeconds(4.0f);
                }
                spark(level, c, ParticleTypes.FLAME, 12, 0.05);
                spark(level, c, ParticleTypes.LAVA, 2, 0.0);
                sound(level, c, SoundEvents.FIRECHARGE_USE, 0.35f, 1.5f);
            }
            case ICE -> {
                int hits = count(level, target, attacker);
                if (hits % 3 == 0) {
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, FREEZE_TICKS, 6), attacker);
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, FREEZE_TICKS, 1), attacker);
                    target.setTicksFrozen(Math.max(target.getTicksFrozen(), target.getTicksRequiredToFreeze() + FREEZE_TICKS * 2));
                    spark(level, c, ParticleTypes.SNOWFLAKE, 36, 0.12);
                    sound(level, c, SoundEvents.GLASS_BREAK, 0.8f, 1.3f);
                } else {
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), attacker);
                    spark(level, c, ParticleTypes.SNOWFLAKE, 10, 0.05);
                    sound(level, c, SoundEvents.PLAYER_HURT_FREEZE, 0.4f, 1.4f);
                }
            }
            case LIGHTNING -> {
                int hits = count(level, target, attacker);
                spark(level, c, ParticleTypes.ELECTRIC_SPARK, 12, 0.25);
                if (hits % 3 == 0) {
                    leap(level, target, attacker);
                }
            }
            case NATURE -> {
                if (target.is(EntityTypeTags.UNDEAD)) {
                    // Untote spüren kein Gift: Ranken halten sie fest
                    target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 2), attacker);
                } else {
                    target.addEffect(new MobEffectInstance(MobEffects.POISON, 70, 0), attacker);
                }
                attacker.heal(1.0f);
                spark(level, c, ParticleTypes.SPORE_BLOSSOM_AIR, 10, 0.05);
                spark(level, c, ParticleTypes.HAPPY_VILLAGER, 5, 0.05);
                sound(level, c, SoundEvents.AZALEA_LEAVES_HIT, 0.7f, 0.8f);
            }
            case EARTH -> {
                MobEffectInstance dent = target.getEffect(ModEffects.DENTED_ARMOR);
                target.addEffect(new MobEffectInstance(ModEffects.DENTED_ARMOR, 120, dent == null ? 0 : 1), attacker);
                target.push(dir.x * 0.42, 0.10, dir.z * 0.42);
                spark(level, c, ParticleTypes.DUST_PLUME, 10, 0.05);
                spark(level, c, ParticleTypes.CRIT, 8, 0.2);
                sound(level, c, SoundEvents.DEEPSLATE_BREAK, 0.8f, 0.7f);
            }
            case WATER -> {
                target.clearFire();
                target.push(dir.x * 0.55, 0.16, dir.z * 0.55);
                spark(level, c, ParticleTypes.SPLASH, 24, 0.2);
                spark(level, c, ParticleTypes.BUBBLE_POP, 6, 0.05);
                sound(level, c, SoundEvents.PLAYER_SPLASH, 0.35f, 1.5f);
            }
        }
    }

    /** Der wievielte Treffer kurz hintereinander? */
    private static int count(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        Count last = HITS.get(target);
        long now = level.getGameTime();
        int hits = last != null && last.by.equals(attacker.getUUID()) && now - last.at <= CHAIN_TICKS ? last.hits + 1 : 1;
        HITS.put(target, new Count(attacker.getUUID(), hits, now));
        return hits;
    }

    /** Der Blitz springt über: auf die nächsten Gegner neben dem Ziel. */
    private static void leap(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(LEAP), e -> e != target && ArmoryCombat.isEnemy(attacker, e));
        near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(target)));
        Vec3 from = target.getBoundingBox().getCenter();
        for (LivingEntity next : near.subList(0, Math.min(2, near.size()))) {
            Vec3 to = next.getBoundingBox().getCenter();
            for (int i = 1; i < 14; i++) {
                Vec3 p = from.lerp(to, i / 14.0);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 2, 0.08, 0.08, 0.08, 0.02);
                level.sendParticles(new DustParticleOptions(0xFFE86A, 0.8f), p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
            }
            next.hurtServer(level, level.damageSources().indirectMagic(attacker, attacker), LEAP_DAMAGE);
            from = to;
        }
        sound(level, target.getBoundingBox().getCenter(), SoundEvents.TRIDENT_THUNDER.value(), 0.35f, 1.8f);
    }

    /** Die Farbe, in der eine Waffe dieser Art leuchtet. */
    public static int glow(DragonType type) {
        return switch (type) {
            case FIRE -> 0xFF8A2A;
            case ICE -> 0x9CE4FF;
            case LIGHTNING -> 0xFFE25A;
            case NATURE -> 0x8CF05A;
            case EARTH -> 0xF0B45A;
            case WATER -> 0x5AE4EA;
        };
    }

    /** Was seine Pfeile hinter sich lassen. */
    public static ParticleOptions trail(DragonType type) {
        return switch (type) {
            case FIRE -> ParticleTypes.SMALL_FLAME;
            case ICE -> ParticleTypes.SNOWFLAKE;
            case LIGHTNING -> ParticleTypes.ELECTRIC_SPARK;
            case NATURE -> new DustParticleOptions(0x7FE05A, 0.9f);
            case EARTH -> new DustParticleOptions(0xC8A070, 1.0f);
            case WATER -> ParticleTypes.SPLASH;
        };
    }

    private static void spark(ServerLevel level, Vec3 at, ParticleOptions what, int count, double speed) {
        level.sendParticles(what, at.x, at.y, at.z, count, 0.25, 0.35, 0.25, speed);
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }
}
