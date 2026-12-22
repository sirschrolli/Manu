package io.github.sirschrolli.kingdomsatwar.group;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.magic.Spell;
import io.github.sirschrolli.kingdomsatwar.network.ComboPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Kombo-Schläge (seit 1.0 Beta 18): Treffen zwei Spieler abwechselnd denselben Gegner, wächst eine Kombo – jeder Wechsel macht den Hieb um
 * {@value #STEP_PERCENT} % stärker. Der achte entlädt sie: ein wuchtiger Schlag, der auch die Umstehenden trifft, dann beginnt sie von
 * vorn. Schlägt nur einer weiter, bleibt sie stehen und verfällt nach zweieinhalb Sekunden.
 *
 * <p>Dabei gilt noch etwas, das in Minecraft fehlt: Nach einem Treffer ist ein Wesen einen Augenblick unverwundbar – der Hieb des
 * Freundes ging dann ins Leere. Jetzt zählen die Hiebe verschiedener Spieler immer beide.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Combos {
    /** So lange (Ticks) wartet die Kombo auf den Hieb eines anderen. */
    public static final int WINDOW = 50;
    /** Schneller als so (Ticks) wächst sie nicht – sonst triebe ein Zauber mit vielen kleinen Treffern sie in einem Augenblick hoch. */
    private static final int MIN_GAP = 4;
    static final int STEP_PERCENT = 6;
    /** Mit dem wievielten Hieb sie sich entlädt. */
    public static final int BURST = 8;
    private static final float BURST_BONUS = 0.75f;
    private static final float SPLASH = 0.35f;

    private static final class Chain {
        final Set<UUID> fighters = new LinkedHashSet<>();
        UUID last;
        int count = 1;
        int at;

        Chain(UUID first, int now) {
            this.last = first;
            this.at = now;
            this.fighters.add(first);
        }
    }

    private static final Map<UUID, Chain> CHAINS = new HashMap<>();
    /** Der Rundumschlag einer Entladung ist selbst kein Hieb der Kombo. */
    private static boolean splashing;

    private Combos() {}

    static void forget() {
        CHAINS.clear();
    }

    /** Wie viele Hiebe die Kombo gegen dieses Wesen hat (0: keine). */
    public static int count(LivingEntity victim) {
        Chain chain = CHAINS.get(victim.getUUID());
        return chain == null || victim.level().getServer().getTickCount() - chain.at > WINDOW ? 0 : chain.count;
    }

    // Nach allem, was einen Treffer verhindert (HIGHEST/HIGH), vor dem, was ihn nur noch abschwächt
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (splashing || !(event.getSource().getEntity() instanceof ServerPlayer player) || victim instanceof Player || victim instanceof ArmorStand
                || !(victim.level() instanceof ServerLevel level) || !victim.isAlive() || event.getAmount() <= 0.0f || Spell.isAlly(player, victim)) {
            return;
        }
        int now = level.getServer().getTickCount();
        Chain chain = CHAINS.get(victim.getUUID());
        if (chain == null || now - chain.at > WINDOW) {
            if (CHAINS.size() > 256) {
                CHAINS.values().removeIf(old -> now - old.at > WINDOW);
            }
            CHAINS.put(victim.getUUID(), new Chain(player.getUUID(), now));
            return;
        }
        if (chain.last.equals(player.getUUID()) || now - chain.at < MIN_GAP
                || PlayerRealms.enemies(level.getServer(), chain.last, player.getUUID())) {
            return;
        }
        chain.last = player.getUUID();
        chain.at = now;
        chain.count++;
        chain.fighters.add(player.getUUID());
        // der Hieb des anderen zählt, auch wenn das Wesen eben erst getroffen wurde
        victim.damageCooldownTime = 0;
        boolean burst = chain.count >= BURST;
        float base = event.getAmount();
        event.setAmount(base * (burst ? 1.0f + BURST_BONUS : 1.0f + (chain.count - 1) * STEP_PERCENT / 100.0f));
        level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.4f,
                0.6f + 0.14f * chain.count);
        if (burst) {
            burst(level, player, victim, base * SPLASH);
        }
        for (UUID id : chain.fighters) {
            ServerPlayer fighter = level.getServer().getPlayerList().getPlayer(id);
            if (fighter != null && fighter.level() == level) {
                ModNetwork.send(fighter, new ComboPayload(victim.getId(), chain.count, burst));
                if (burst) {
                    io.github.sirschrolli.kingdomsatwar.advancement.Tally.add(fighter, "group/combo");
                }
            }
        }
        if (burst) {
            CHAINS.remove(victim.getUUID());
        }
    }

    private static void burst(ServerLevel level, ServerPlayer player, LivingEntity victim, float splash) {
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, victim.getX(), victim.getY(0.5), victim.getZ(), 5, 0.8, 0.3, 0.8, 0.0);
        level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.6), victim.getZ(), 40, 0.6, 0.6, 0.6, 0.6);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, victim.getX(), victim.getY(0.6), victim.getZ(), 24, 0.5, 0.5, 0.5, 0.4);
        level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.2f, 0.7f);
        level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 0.9f, 1.1f);
        splashing = true;
        try {
            for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(3.5, 1.5, 3.5),
                    other -> other != victim && other != player && other.isAlive() && !(other instanceof Player) && !(other instanceof ArmorStand)
                            && other instanceof net.minecraft.world.entity.monster.Enemy && !Spell.isAlly(player, other))) {
                var source = level.damageSources().playerAttack(player);
                if (other.hurtServer(level, source, splash)) {
                    other.knockback(0.6, victim.getX() - other.getX(), victim.getZ() - other.getZ(), source, splash);
                }
            }
        } finally {
            splashing = false;
        }
    }
}
