package io.github.sirschrolli.kingdomsatwar.client.intro;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.group.LobbyClient;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.network.StartIntroPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Startet das Erzähl-Intro, sobald der Server es verlangt und kein anderes Fenster offen ist. Beim gemeinsamen Start (seit 1.0 Beta 18)
 * beginnt seine Uhr in dem Augenblick, in dem die Nachricht eintrifft – die schickt der Server allen im selben Tick.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class IntroController {
    /** So viel Vorlauf bekommt die Musik beim gemeinsamen Start: Sie beginnt ein, zwei Ticks nach dem Öffnen des Fensters. */
    private static final long LEAD_NANOS = 100_000_000L;
    private static boolean pending;
    /** Gemeinsamer Start: wann die Uhr des Intros beginnt ({@link System#nanoTime}; nur gültig, wenn {@link #together}). */
    private static long startNanos;
    private static boolean together;

    private IntroController() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(StartIntroPayload.TYPE, IntroController::onStartIntro);
    }

    private static void onStartIntro(StartIntroPayload payload, IPayloadContext context) {
        // Bei automatischen Screenshots (Entwicklung) nur auf ausdrücklichen Wunsch
        boolean showcase = System.getProperty("kingdomsatwar.showcase") != null;
        if (!payload.forced() && (!ModClientConfig.SHOW_INTRO.get() || showcase && !payload.together())) {
            if (payload.together()) {
                LobbyClient.watched();   // er will kein Intro sehen: Er spielt schon los
            }
            return;
        }
        pending = true;
        together = payload.together();
        if (together) {
            startNanos = System.nanoTime() + LEAD_NANOS;
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && minecraft.level != null && !minecraft.player.isDeadOrDying()
                    && !(minecraft.gui.screen() instanceof LevelLoadingScreen)) {
                open(minecraft);   // sofort, was auch gerade offen ist: Alle sehen dasselbe (wer noch lädt, kommt mitten hinein)
            }
        }
    }

    /** Intro sofort beim nächsten Tick öffnen (z. B. für die Screenshot-Automatik). */
    public static void request() {
        pending = true;
        together = false;
    }

    /** Während des Intros ist der Spieler selbst nicht zu sehen – die Kamera gehört dem Drachenflug. */
    @SubscribeEvent
    static void onRenderPlayer(RenderPlayerEvent.Pre<?> event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() instanceof IntroScreen && minecraft.player != null
                && event.getRenderState().id == minecraft.player.getId()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!pending || minecraft.player == null || minecraft.level == null) {
            return;
        }
        // die beantwortete Frage beim Start (seit 1.0 Beta 18) macht dem Intro ohne Lücke Platz
        Screen screen = minecraft.gui.screen();
        if (screen == null || LobbyClient.finished(screen)) {
            open(minecraft);
        }
    }

    private static void open(Minecraft minecraft) {
        pending = false;
        IntroScript script = IntroScript.load(minecraft.getResourceManager());
        if (script == null) {
            if (together) {
                LobbyClient.watched();
            }
            return;
        }
        IntroScreen screen = new IntroScreen(script, minecraft.getLanguageManager().getSelected());
        if (together) {
            screen.startAt(startNanos);
            if (screen.elapsed() > script.titleCardStart()) {
                LobbyClient.watched();   // er lag so lange am Boden, dass die anderen schon fertig sind
                return;
            }
            LobbyClient.watching();
        }
        minecraft.gui.setScreen(screen);
    }

    /** Wer die Welt verlässt, bevor es losging, bekommt es nicht in der nächsten zu sehen. */
    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        pending = false;
    }
}
