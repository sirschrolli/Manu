package io.github.sirschrolli.kingdomsatwar.rules;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Der Todeszähler (seit 1.0 Beta 11, beim Testen gewünscht): Jeder Tod jedes Spielers zählt. In der Spielerliste (Tab) steht
 * hinter jedem Namen, wie oft er schon gestorben ist („☠ 3“), und bei jedem Tod meldet der Chat allen „☠ Name – Tod Nr. 3“.
 * Gezählt wird mit der Statistik von Minecraft ({@code minecraft:deaths}) – sie gehört zur Welt und kennt auch die Tode von
 * vor dem Zähler.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DeathCounter {
    /** Die Farbe des Zählers: ein helles, rötliches Grau. */
    public static final int COLOR = 0xC8A8A0;

    private DeathCounter() {}

    /** Wie oft der Spieler in dieser Welt schon gestorben ist. */
    public static int deaths(ServerPlayer player) {
        return player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
    }

    /** Was hinter dem Namen in der Spielerliste steht: „☠ 3“. */
    public static MutableComponent badge(int deaths) {
        return Component.literal("☠ " + deaths).withColor(COLOR);
    }

    /** Die Meldung im Chat: „☠ Name – Tod Nr. 3“. */
    public static MutableComponent message(ServerPlayer player, int count) {
        return Component.translatable("message.kingdomsatwar.death_counter", player.getDisplayName(), count).withStyle(ChatFormatting.GRAY);
    }

    /**
     * Nach allen anderen (die Statistik zählt den Tod erst danach – darum +1): allen die Meldung, und gleich darauf die Spielerliste
     * neu, wenn die Statistik den Tod gezählt hat. Ein Tod, den jemand verhindert (ein Totem, eine Rettung), zählt nicht.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        player.level().getServer().getPlayerList().broadcastSystemMessage(message(player, deaths(player) + 1), false);
        // im Server-Thread liefe server.execute sofort – also im nächsten Tick, wenn die Statistik den Tod gezählt hat
        PENDING.add(player.getUUID());
    }

    /** Wessen Eintrag in der Spielerliste im nächsten Tick neu gebildet wird (nur im Server-Thread). */
    private static final java.util.Set<java.util.UUID> PENDING = new java.util.HashSet<>();

    @SubscribeEvent
    static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        for (java.util.UUID id : PENDING) {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(id);
            if (player != null) {
                player.refreshTabListName();
            }
        }
        PENDING.clear();
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.refreshTabListName();
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.refreshTabListName();
        }
    }

    /** Hinter dem Namen (die Heldenstufe davor setzt {@code HeroFame}): „[47] Dev  ☠ 3“. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onTabListNameFormat(PlayerEvent.TabListNameFormat event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Component name = event.getDisplayName() != null ? event.getDisplayName() : player.getName();
            event.setDisplayName(Component.empty().append(name).append(Component.literal("  ")).append(badge(deaths(player))));
        }
    }
}
