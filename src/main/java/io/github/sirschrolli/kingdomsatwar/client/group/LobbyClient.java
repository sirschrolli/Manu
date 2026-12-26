package io.github.sirschrolli.kingdomsatwar.client.group;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.intro.IntroScreen;
import io.github.sirschrolli.kingdomsatwar.network.LobbyActionPayload;
import io.github.sirschrolli.kingdomsatwar.network.LobbyActionPayload.Action;
import io.github.sirschrolli.kingdomsatwar.network.LobbyPayload;
import io.github.sirschrolli.kingdomsatwar.network.LobbyPayload.Phase;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jspecify.annotations.Nullable;

/**
 * Was das eigene Spiel über den Start der Welt weiß (seit 1.0 Beta 17): ob die Frage „allein oder gemeinsam“ offen ist oder der Warteraum,
 * wer darin ist und wie weit der Countdown ist. Solange etwas davon ansteht, gehört der Bildschirm dem passenden Fenster – nach dem Chat
 * oder dem Pausenmenü kehrt es von selbst zurück –, und man bleibt stehen, wo man steht.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class LobbyClient {
    private static final LobbyPayload NOTHING = LobbyPayload.none(false, "");
    /** So viele Nachrichten merkt sich das Fenster. */
    private static final int LINES = 60;
    private static LobbyPayload lobby = NOTHING;
    /** Wann der letzte Stand kam (Millisekunden); dazwischen zählt das eigene Spiel weiter. */
    private static long heard;
    /** Was im Chat stand, seit man da ist (die neueste Nachricht zuletzt). */
    private static final Deque<Component> CHAT = new ArrayDeque<>();
    private static int chatVersion;
    /** Man sieht gerade das gemeinsame Intro; der Server wartet auf die Nachricht, dass es vorbei ist. */
    private static boolean watching;
    /** Wo man (oder sein Reittier) zu Beginn des Ticks stand. */
    private static @Nullable Vec3 stand;

    private LobbyClient() {}

    // =====================================================================================
    // Zustand
    // =====================================================================================

    public static LobbyPayload lobby() {
        return lobby;
    }

    /** Führt man den Warteraum? */
    public static boolean hosts() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && lobby.phase() == Phase.ROOM && lobby.host().equals(player.getUUID());
    }

    /** Ist man selbst bereit? */
    public static boolean ready() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && lobby.players().stream().anyMatch(entry -> entry.id().equals(player.getUUID()) && entry.ready());
    }

    /** Sekunden bis zum Start mit Bruchteilen (−1: noch nicht gedrückt). */
    public static float countdown() {
        return lobby.countdown() < 0 ? -1.0f : Math.max(0.0f, lobby.countdown() / 20.0f - (Util.getMillis() - heard) / 1000.0f);
    }

    /** Ist dieses Fenster die beantwortete Frage oder der verlassene Warteraum (es kann also weg)? */
    public static boolean finished(@Nullable Screen screen) {
        return lobby.phase() == Phase.NONE && (screen instanceof StartChoiceScreen || screen instanceof LobbyScreen);
    }

    /** Der Name der Welt; auf einem eigenen Server der aus der Serverliste. */
    public static String world() {
        if (!lobby.world().isEmpty()) {
            return lobby.world();
        }
        ServerData server = Minecraft.getInstance().getCurrentServer();
        return server == null || server.name.isBlank() ? "Kingdoms at War" : server.name;
    }

    static List<Component> chat() {
        return new ArrayList<>(CHAT);
    }

    static int chatVersion() {
        return chatVersion;
    }

    public static void send(Action action, boolean on) {
        ClientPacketDistributor.sendToServer(new LobbyActionPayload(action, on));
    }

    /** Das gemeinsame Intro ist im Bild. */
    public static void watching() {
        watching = true;
    }

    /** Es ist vorbei (oder gar nicht erst gewünscht): Ab jetzt ist man wieder verwundbar. */
    public static void watched() {
        watching = false;
        send(Action.WATCHED, false);
    }

    // =====================================================================================
    // Nachrichten
    // =====================================================================================

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(LobbyPayload.TYPE, LobbyClient::onLobby);
    }

    private static void onLobby(LobbyPayload payload, IPayloadContext context) {
        Minecraft minecraft = Minecraft.getInstance();
        LobbyPayload before = lobby;
        lobby = payload;
        heard = Util.getMillis();
        if (payload.phase().asks() && !System.getProperty("kingdomsatwar.mpcheck", "").isBlank()) {
            send(Action.ALONE, false);   // die Mehrspieler-Prüfung will gleich spielen
            return;
        }
        if (payload.phase() == Phase.ROOM) {
            if (before.phase() == Phase.ROOM) {
                if (payload.players().size() > before.players().size()) {
                    play(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0f, 0.8f);
                } else if (readyCount(payload) > readyCount(before)) {
                    play(SoundEvents.ARMOR_EQUIP_IRON.value(), 1.3f, 1.0f);
                }
            }
            if (payload.countdown() >= 0) {
                if (before.countdown() < 0) {
                    // Stille vor dem Start: Die Musik des Intros beginnt dann bei allen sofort, statt erst eine andere abzulösen
                    minecraft.getMusicManager().stopPlaying();
                    Screen screen = minecraft.gui.screen();
                    if (!(screen instanceof LobbyScreen || screen instanceof LevelLoadingScreen) && minecraft.player != null
                            && !minecraft.player.isDeadOrDying()) {
                        minecraft.gui.setScreen(new LobbyScreen());   // wer gerade im Chat oder im Menü ist, soll es nicht verpassen
                    }
                }
                int number = Mth.ceil(payload.countdown() / 20.0f);
                if (number > 0 && number != Mth.ceil(before.countdown() / 20.0f)) {
                    play(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.7f, 1.0f);
                    play(SoundEvents.NOTE_BLOCK_BELL.value(), 0.6f + 0.15f * (3 - number), 0.8f);
                }
            }
            if (payload.port() != before.port() && minecraft.getSingleplayerServer() != null) {
                minecraft.updateTitle();
                minecraft.getPlayerSocialManager().getPresenceHandler().tryUpdatePresence();
            }
        } else if (before.countdown() >= 0 && !(minecraft.gui.screen() instanceof IntroScreen)) {
            play(SoundEvents.GOAT_HORN_SOUND_VARIANTS.getFirst().value(), 1.0f, 0.6f);   // ohne Intro ruft das Horn zum Aufbruch
        }
        if (minecraft.gui.screen() instanceof LobbyScreen open) {
            open.changed();
        } else if (minecraft.gui.screen() instanceof GroupScreen group) {
            group.changed();   // dort steht, was sich die Welt gemerkt hat
        }
    }

    private static long readyCount(LobbyPayload payload) {
        return payload.players().stream().filter(LobbyPayload.Entry::ready).count();
    }

    private static void play(SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    /** Was im Chat steht, zeigt auch das Fenster (es verdeckt den Chat des Spiels). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onChat(ClientChatReceivedEvent event) {
        if (event instanceof ClientChatReceivedEvent.System system && system.isOverlay()) {
            return;
        }
        CHAT.addLast(event.getMessage());
        while (CHAT.size() > LINES) {
            CHAT.removeFirst();
        }
        chatVersion++;
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        lobby = NOTHING;
        watching = false;
        stand = null;
        CHAT.clear();
        chatVersion++;
    }

    // =====================================================================================
    // Das richtige Fenster
    // =====================================================================================

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }
        Screen screen = minecraft.gui.screen();
        if (watching && !(screen instanceof IntroScreen)) {
            watched();
        }
        Phase phase = lobby.phase();
        if (phase == Phase.NONE) {
            if (finished(screen)) {
                minecraft.gui.setScreen(null);
            }
        } else if (screen == null && !minecraft.player.isDeadOrDying() || phase == Phase.ROOM && screen instanceof StartChoiceScreen
                || phase.asks() && screen instanceof LobbyScreen) {
            minecraft.gui.setScreen(phase == Phase.ROOM ? new LobbyScreen() : new StartChoiceScreen());
        }
    }

    // =====================================================================================
    // Stehen bleiben
    // =====================================================================================

    /** Gilt das gerade für mich oder worauf ich sitze? (Auch der Server im selben Programm meldet seine Wesen hier – die gehen uns nichts an.) */
    private static boolean held(Entity entity) {
        if (lobby.phase() == Phase.NONE || !entity.level().isClientSide()) {
            return false;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && entity == player.getRootVehicle();
    }

    /** Kein Fall, keine Strömung, kein Schubs: Nach jedem Tick steht man wieder, wo man zu seinem Beginn stand (versetzt einen der Server, gilt das). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void beforeTick(EntityTickEvent.Pre event) {
        if (held(event.getEntity())) {
            stand = event.getEntity().position();
            event.getEntity().setDeltaMovement(Vec3.ZERO);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void afterTick(EntityTickEvent.Post event) {
        if (lobby.phase() != Phase.NONE && held(event.getEntity()) && stand != null) {
            event.getEntity().setPos(stand);
            event.getEntity().setDeltaMovement(Vec3.ZERO);
            stand = null;
        }
    }
}
