package io.github.sirschrolli.kingdomsatwar.arms;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBoss;
import io.github.sirschrolli.kingdomsatwar.hero.KillCredit;
import io.github.sirschrolli.kingdomsatwar.network.FinalBlowPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Der Todesstoß (seit 2.0): Fällt ein Boss durch die Hand eines Spielers, vergeht die Zeit für alle, die dabei sind, einen Augenblick lang langsamer – nur auf ihrem
 * Bildschirm, der Server läuft weiter. Solange kann ihnen nichts passieren.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class FinalBlow {
    public static final double NEAR = 40.0;
    /** So lange (Millisekunden) bei einem Boss und bei einem Mini-Boss. */
    public static final int LONG = 1700;
    public static final int SHORT = 1000;

    private static final Map<UUID, Long> SAFE = new HashMap<>();

    private FinalBlow() {}

    /** Ist er gerade geschützt, weil vor seinen Augen ein Boss fällt? */
    public static boolean safe(Player player) {
        return player.level().getGameTime() <= SAFE.getOrDefault(player.getUUID(), Long.MIN_VALUE);
    }

    /** Für die Spieltests: ab sofort wieder verwundbar. */
    public static void devForget(Player player) {
        SAFE.remove(player.getUUID());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        LivingEntity boss = event.getEntity();
        if (!(boss.level() instanceof ServerLevel level) || !Hardness.isBoss(boss)) {
            return;
        }
        boss.extinguishFire();                                                          // (sonst steht über dem Gefallenen eine Säule aus Feuer)
        List<ServerPlayer> victors = KillCredit.victors(event);
        if (!victors.isEmpty()) {
            slow(level, boss, victors);
        }
    }

    /** Für alle, die den Boss besiegt haben oder dicht dabei stehen. Gibt zurück, für wie viele. */
    public static int slow(ServerLevel level, LivingEntity boss, List<ServerPlayer> victors) {
        int millis = boss instanceof MiniBoss ? SHORT : LONG;
        long until = level.getGameTime() + millis / 50 + 8;
        int count = 0;
        for (ServerPlayer player : level.players()) {
            // (wer nur zusieht, ist geschützt, wenn sein Bildschirm die Zeitlupe auch zeigt)
            FinalBlowPayload payload = new FinalBlowPayload(boss.getId(), millis);
            double far = player.distanceToSqr(boss);
            if (player.isAlive() && far < NEAR * NEAR && (victors.contains(player) || far < NEAR * NEAR / 4.0 && player.connection.hasChannel(payload))) {
                SAFE.put(player.getUUID(), until);
                ModNetwork.send(player, payload);
                count++;
            }
        }
        return count;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && safe(player) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }
}
