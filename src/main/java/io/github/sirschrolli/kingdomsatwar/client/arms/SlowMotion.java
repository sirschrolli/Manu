package io.github.sirschrolli.kingdomsatwar.client.arms;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.network.FinalBlowPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;

import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Zeitlupe beim Todesstoß (seit 2.0): Fällt ein Boss, läuft die Uhr des eigenen Bildschirms (nicht die des Servers) einen Augenblick lang nur noch ein Fünftel so
 * schnell. Schwarze Balken schieben sich ins Bild, der Blick rückt näher, ein Herzschlag ist zu hören. Danach holt die Uhr das Versäumte unmerklich wieder auf.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class SlowMotion {
    private static final Identifier LAYER = KingdomsAtWar.id("final_blow");
    /** So langsam wird es, und so schnell holt sie wieder auf. */
    private static final float SLOWEST = 0.20f;
    private static final float CATCHING_UP = 1.20f;
    private static final float FALLS = 90.0f;
    private static final float RISES = 520.0f;
    private static final float BARS = 0.105f;
    private static final float ZOOM = 0.10f;

    private static long began = Long.MIN_VALUE;
    private static int millis;
    /** Für Filme: So stark wirkt sie gerade (sonst NaN: nach der Uhr). */
    public static float dev = Float.NaN;
    /** So viele Millisekunden hängt der Bildschirm der Welt hinterher. */
    private static float behind;
    private static long last;

    private SlowMotion() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(FinalBlowPayload.TYPE, SlowMotion::onFinalBlow);
    }

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, LAYER, SlowMotion::render);
    }

    private static void onFinalBlow(FinalBlowPayload payload, IPayloadContext context) {
        if (ModClientConfig.SLOW_MOTION.get()) {
            start(payload.millis());
        }
    }

    /** Beginnt eine Zeitlupe von {@code length} Millisekunden (auch für Vorführungen). */
    public static void start(int length) {
        long now = Util.getMillis();
        if (began != Long.MIN_VALUE && now - began < millis || !Float.isNaN(dev)) {
            return;                                                                     // zwei Bosse zugleich: eine Zeitlupe genügt
        }
        began = now;
        millis = Math.clamp(length, 200, 4000);
        last = now;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.FINAL_BLOW.get(), 1.0f, 0.9f));
    }

    /** Wie stark sie gerade wirkt (0: gar nicht, 1: ganz). */
    private static float strength(long now) {
        float t = now - began;
        if (t < 0.0f || t >= millis) {
            return 0.0f;
        }
        float in = Mth.clamp(t / FALLS, 0.0f, 1.0f);
        float out = Mth.clamp((millis - t) / Math.min(RISES, millis * 0.5f), 0.0f, 1.0f);
        float k = Math.min(in, out);
        return k * k * (3.0f - 2.0f * k);
    }

    /** Wie schnell die Uhr des Bildschirms gerade geht (1: wie immer); aufgerufen einmal je Bild von MinecraftMixin. */
    public static float pace() {
        if (began == Long.MIN_VALUE) {
            return 1.0f;
        }
        long now = Util.getMillis();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.isPaused()) {
            last = now;
            return 1.0f;
        }
        float k = strength(now);
        float passed = Math.min(250.0f, now - last);
        last = now;
        if (k > 0.0f) {
            float pace = Mth.lerp(k, 1.0f, SLOWEST);
            behind += passed * (1.0f - pace);
            return pace;
        }
        if (behind > 0.0f) {
            behind -= passed * (CATCHING_UP - 1.0f);
            return CATCHING_UP;
        }
        began = Long.MIN_VALUE;
        behind = 0.0f;
        return 1.0f;
    }

    /** Was davon zu sehen ist: Balken und naher Blick. */
    private static float shown() {
        return !Float.isNaN(dev) ? dev : began == Long.MIN_VALUE ? 0.0f : strength(Util.getMillis());
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        float k = shown();
        if (k <= 0.0f) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int bar = Math.round(height * BARS * k);
        graphics.fill(0, 0, width, bar, 0xFF000000);
        graphics.fill(0, height - bar, width, height, 0xFF000000);
    }

    @SubscribeEvent
    static void onFov(ViewportEvent.ComputeFov event) {
        float k = shown();
        if (k > 0.0f) {
            event.setFOV(event.getFOV() * (1.0f - ZOOM * k));
        }
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        began = Long.MIN_VALUE;
        behind = 0.0f;
    }
}
