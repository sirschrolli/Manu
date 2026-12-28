package io.github.sirschrolli.kingdomsatwar.group;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.KillCredit;
import io.github.sirschrolli.kingdomsatwar.network.GroupActionPayload;
import io.github.sirschrolli.kingdomsatwar.network.GroupPayload;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Was in einer Gruppe ({@link Groups}) von selbst geschieht (seit 1.0 Beta 17): Mitglieder und ihr Gefolge verletzen einander nicht, wer
 * dabeisteht, bekommt die Hälfte der Heldenerfahrung ab und zählt bei gemeinsamen Jagdaufträgen mit, und zweimal in der Sekunde erfährt
 * jedes Spiel, wie es den anderen geht.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class GroupEvents {
    /** So nah muss man sein, um etwas von einem Sieg abzubekommen (Blöcke). */
    public static final double SHARE_RANGE = 64.0;
    /** Dieser Teil der Heldenerfahrung geht zusätzlich an jeden Freund in der Nähe. */
    public static final float SHARE = 0.5f;
    private static final int SYNC_TICKS = 10;
    /** Wessen Spiel gerade eine Gruppe oder eine Einladung zeigt – es muss auch erfahren, wenn beides vorbei ist. */
    private static final Set<UUID> SHOWN = new HashSet<>();

    private GroupEvents() {}

    // =====================================================================================
    // Anzeige
    // =====================================================================================

    /** Schickt dem Spieler den Stand seiner Gruppe. */
    public static void send(ServerPlayer player) {
        GroupPayload view = Groups.view(player);
        if (view.members().isEmpty() && view.invitations().isEmpty()) {
            SHOWN.remove(player.getUUID());
        } else {
            SHOWN.add(player.getUUID());
        }
        Groups.send(player, view);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % SYNC_TICKS != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (Groups.partyOf(player) != null || Groups.invited(player) || SHOWN.contains(player.getUUID())) {
                send(player);
            }
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Groups.rename(player);
            send(player);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SHOWN.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        Groups.of(event.getServer()).index();
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        Groups.forget();
        SHOWN.clear();
        SharedQuests.forget();
        Combos.forget();
    }

    @SubscribeEvent
    static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Groups.chatCommand());
    }

    /** Ein Knopf im Gruppenfenster. */
    public static void act(ServerPlayer player, GroupActionPayload payload) {
        ServerPlayer target = player.level().getServer().getPlayerList().getPlayer(payload.target());
        Groups.Result result = switch (payload.action()) {
            case INVITE -> target == null ? Groups.Result.no("gone") : Groups.invite(player, target);
            case ACCEPT -> Groups.accept(player, payload.target());
            case DECLINE -> Groups.decline(player, payload.target());
            case LEAVE -> Groups.leave(player);
            case KICK -> Groups.kick(player, payload.target());
            case LEAD -> Groups.lead(player, payload.target());
            case LEND -> TroopLoans.lend(player, payload.target(), payload.counts());
            case RECALL -> TroopLoans.recall(player, payload.target());
            case CHAT -> {
                boolean on = !Groups.chatsToGroup(player);
                if (Groups.partyOf(player) == null) {
                    yield Groups.Result.no("alone");
                }
                Groups.chatToGroup(player, on);
                yield Groups.Result.ok(on ? "chat_on" : "chat_off");
            }
        };
        Groups.answer(player, result);
    }

    // =====================================================================================
    // Miteinander
    // =====================================================================================

    /** Freunde und ihr Gefolge verletzen einander nicht – auch nicht mit Pfeilen, Zaubern und Belagerungswaffen. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDamage(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker != null && attacker != event.getEntity() && Groups.together(attacker, event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /**
     * Ein gemeinsamer Sieg: Wer in der Nähe steht, bekommt die Hälfte der Heldenerfahrung, und gemeinsame Jagden zählen weiter. Wer den Gegner
     * selbst getroffen hat, hat schon die ganze ({@link KillCredit}, seit 1.1.2).
     */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        Entity killer = event.getSource().getEntity();
        if (victim.level().isClientSide()) {
            return;
        }
        List<ServerPlayer> victors = KillCredit.victors(event);
        Set<ServerPlayer> heads = new LinkedHashSet<>(victors);
        UUID lord = killer == null ? null : PlayerRealms.lordOf(killer);
        ServerPlayer master = lord == null ? null : victim.level().getServer().getPlayerList().getPlayer(lord);
        if (master != null) {
            heads.add(master);
        }
        heads.removeIf(head -> head == victim);
        if (heads.isEmpty()) {
            return;
        }
        // bei Bossen bekommt schon jeder Mitstreiter seine volle Erfahrung (BossParty)
        boolean experience = HeroLevel.givesKillExperience(victim) && !io.github.sirschrolli.kingdomsatwar.entity.boss.BossParty.isBoss(victim);
        Set<ServerPlayer> rewarded = new HashSet<>();
        Set<ServerPlayer> hunted = new HashSet<>();
        for (ServerPlayer head : heads) {
            for (ServerPlayer mate : Groups.matesNear(head, SHARE_RANGE)) {
                if (mate == victim || victors.contains(mate)) {
                    continue;
                }
                if (experience && rewarded.add(mate)) {
                    HeroLevel.award(mate, Math.max(1, Math.round(HeroLevel.killExperience(victim) * SHARE)));
                }
                if (victors.contains(head) && hunted.add(mate)) {
                    SharedQuests.hunted(mate, victim);
                }
            }
        }
    }

    /** Wer umgeschaltet hat, spricht nur zu seiner Gruppe. */
    @SubscribeEvent
    static void onChat(ServerChatEvent event) {
        if (Groups.chatsToGroup(event.getPlayer())) {
            event.setCanceled(true);
            Groups.chat(event.getPlayer(), event.getRawText());
        }
    }
}
