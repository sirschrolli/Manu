package io.github.sirschrolli.kingdomsatwar.iridia;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Iridias Flügel (Beute, 2.0): Sie gleiten wie Elytren, und ein Druck auf Springen im Gleitflug ist ein Flügelschlag, der einen gut zehn Blöcke in die Höhe trägt. Drei Schläge, dann müssen sie ruhen:
 * Wer wieder Boden unter den Füßen hat, hat auch wieder drei. Der Schlag geschieht im Spiel sofort und wird dem Server gemeldet; der zählt mit.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class IridiaWings {
    /** So viele Schläge zwischen zwei Landungen. */
    public static final int BEATS = 3;
    /** So lange (Ticks) dauert einer. */
    public static final int BEAT_TICKS = 14;

    /** Wer wie viele Schläge schon verbraucht hat. */
    private static final Map<UUID, Integer> USED = new HashMap<>();

    private IridiaWings() {}

    /** Trägt er sie, und sind sie heil? */
    public static boolean wearing(LivingEntity entity) {
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        return chest.is(Iridia.WINGS.get()) && !chest.nextDamageWillBreak();
    }

    /** Wie schnell er nach einem Schlag ist: hinauf, und ein wenig dorthin, wohin er sieht. */
    public static Vec3 beat(Vec3 motion, Vec3 look) {
        return new Vec3(motion.x * 0.72 + look.x * 0.28, Math.max(0.0, motion.y) * 0.35 + 0.80, motion.z * 0.72 + look.z * 0.28);
    }

    /** Auf dem Server: Der Schlag zählt (Haltbarkeit, Klang und Glitzern für alle anderen). Gibt zurück, ob er noch einen hatte. */
    public static boolean beat(ServerPlayer player) {
        int used = USED.getOrDefault(player.getUUID(), 0);
        if (!player.isFallFlying() || !wearing(player) || used >= BEATS) {
            return false;
        }
        USED.put(player.getUUID(), used + 1);
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        player.getCooldowns().addCooldown(chest, BEAT_TICKS);
        chest.hurtAndBreak(1, player, EquipmentSlot.CHEST);
        player.resetFallDistance();
        ServerLevel level = player.level();
        level.playSound(player, player.getX(), player.getY(), player.getZ(), Iridia.WINGS_BEAT.get(), SoundSource.PLAYERS, 1.0f, 1.0f + 0.08f * used);
        level.sendParticles(ModParticles.FAE_SPARK.get(), player.getX(), player.getY(0.5), player.getZ(), 30, 1.1, 0.3, 1.1, 0.06);
        return true;
    }

    public static int used(Player player) {
        return USED.getOrDefault(player.getUUID(), 0);
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!USED.isEmpty() && event.getEntity() instanceof ServerPlayer player && rests(player)) {
            USED.remove(player.getUUID());
        }
    }

    /** Hat er wieder Halt (am Boden, im Wasser, auf einem Reittier, an einer Leiter)? */
    public static boolean rests(Player player) {
        return player.onGround() || player.isInWater() || player.isPassenger() || player.onClimbable();
    }

    @SubscribeEvent
    static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        USED.remove(event.getEntity().getUUID());
    }

    /** Prallt er im Flug gegen eine Wand, fangen sie den Stoß ab. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DamageTypes.FLY_INTO_WALL) && wearing(event.getEntity())) {
            event.setCanceled(true);
        }
    }
}
