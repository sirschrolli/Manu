package io.github.sirschrolli.kingdomsatwar.arms;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.item.armory.ArmoryShields;
import io.github.sirschrolli.kingdomsatwar.registry.HeroArms;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Parade und Gegenstoß (seit 2.0). Eine Parade mit dem Rapier fängt Hiebe von vorn ganz ab, die eines Bosses zu drei Vierteln; der Angreifer stolpert, und wer pariert
 * hat, trifft mit dem nächsten Stich binnen {@link #OPEN} Ticks doppelt. Auch der wirbelnde Kampfstab hält Hiebe von vorn zur Hälfte ab ({@link BattleStaffItem}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Riposte {
    /** So lange (Ticks) hat man für den Gegenstoß Zeit. */
    public static final int OPEN = 50;
    /** So viel kommt vom Hieb eines Bosses trotz Parade durch. */
    public static final float BOSS_SHARE = 0.25f;

    /** Bis wann die Klinge oben ist, und bis wann der Gegenstoß bereitliegt (Spielzeit). */
    private static final Map<UUID, Long> RAISED = new HashMap<>();
    private static final Map<UUID, Long> READY = new HashMap<>();

    private Riposte() {}

    static void raise(ServerPlayer player) {
        RAISED.put(player.getUUID(), player.level().getGameTime() + RapierItem.PARRY);
    }

    /** Fängt er gerade Hiebe ab? */
    public static boolean parrying(Player player) {
        return player.level().getGameTime() <= RAISED.getOrDefault(player.getUUID(), Long.MIN_VALUE) && player.getMainHandItem().is(HeroArms.STEEL_RAPIER.get());
    }

    /** Liegt ein Gegenstoß bereit? */
    public static boolean ready(Player player) {
        return player.level().getGameTime() <= READY.getOrDefault(player.getUUID(), Long.MIN_VALUE);
    }

    static boolean take(Player player) {
        boolean ready = ready(player);
        READY.remove(player.getUUID());
        return ready;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (!(victim.level() instanceof ServerLevel level) || !(source.getEntity() instanceof LivingEntity attacker) || source.getDirectEntity() != attacker
                || attacker == victim || event.getAmount() <= 0.0f) {
            return;                                                                     // nur Hiebe (keine Geschosse, keine Zauber)
        }
        if (victim instanceof ServerPlayer player && parrying(player) && ArmoryShields.fromFront(player, attacker)) {
            boolean boss = attacker instanceof Mob mob && Hardness.isBoss(mob);
            if (boss) {
                event.setAmount(event.getAmount() * BOSS_SHARE);
            } else {
                event.setCanceled(true);
            }
            parried(level, player, attacker, boss);
        } else if (BattleStaffItem.whirling(victim) && ArmoryShields.fromFront(victim, attacker)) {
            event.setAmount(event.getAmount() * BattleStaffItem.GUARD);
            level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), ModSounds.STAFF_DEFLECT.get(), SoundSource.PLAYERS, 0.8f, 0.85f);
        }
    }

    /** Abgefangen: Funken, ein heller Klang, der Angreifer stolpert zurück. */
    public static void parried(ServerLevel level, ServerPlayer player, LivingEntity attacker, boolean boss) {
        long now = level.getGameTime();
        RAISED.remove(player.getUUID());
        READY.put(player.getUUID(), now + OPEN);
        player.getCooldowns().addCooldown(player.getMainHandItem(), RapierItem.QUICK);
        player.getMainHandItem().hurtAndBreak(1, player, net.minecraft.world.InteractionHand.MAIN_HAND);
        Vec3 away = attacker.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
        Vec3 dir = away.lengthSqr() < 1.0e-4 ? player.getLookAngle().multiply(1.0, 0.0, 1.0).normalize() : away.normalize();
        if (!boss) {
            attacker.push(dir.x * 0.45, 0.12, dir.z * 0.45);
            attacker.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 24, 3), player);
        }
        Vec3 at = player.getEyePosition().add(dir.scale(0.8)).subtract(0.0, 0.3, 0.0);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 18, 0.15, 0.2, 0.15, 0.4);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 10, 0.1, 0.15, 0.1, 0.25);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.RAPIER_PARRY.get(), SoundSource.PLAYERS, 1.0f, 0.97f + level.getRandom().nextFloat() * 0.08f);
        Achievements.grant(player, "kingdoms/riposte");
    }
}
