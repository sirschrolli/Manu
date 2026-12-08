package io.github.sirschrolli.kingdomsatwar.client.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.network.DungeonWatchChoicePayload;
import io.github.sirschrolli.kingdomsatwar.network.DungeonWatchOfferPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/**
 * Zusehen im Dungeon (seit 3.2.13, siehe {@code dungeon.DungeonWatch}) auf dem eigenen Bildschirm: auf dem Todesbildschirm die Wahl
 * (einfach wiederbeleben oder den Gefährten zusehen); beim Zusehen oben, wem man zusieht, darunter seine Herzen, unten, wie man wechselt
 * oder heimgeht. Das Menü der Zuschauer (Zifferntasten, Mausrad) bleibt zu – mit ihm könnte man sich anderswohin versetzen.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class DungeonWatchClient {
    public static final Identifier LAYER = KingdomsAtWar.id("dungeon_watch");
    private static final Identifier HEART_CONTAINER = Identifier.withDefaultNamespace("hud/heart/container");
    private static final Identifier HEART_FULL = Identifier.withDefaultNamespace("hud/heart/full");
    private static final Identifier HEART_HALF = Identifier.withDefaultNamespace("hud/heart/half");

    private DungeonWatchClient() {}

    /** Wem man gerade im Dungeon zusieht – oder {@code null}. */
    static @Nullable Player watched(Minecraft minecraft) {
        if (minecraft.player == null || minecraft.level == null || !minecraft.player.isSpectator() || !DungeonRealm.is(minecraft.level)) {
            return null;
        }
        return minecraft.getCameraEntity() instanceof Player target && target != minecraft.player ? target : null;
    }

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.SPECTATOR_TOOLTIP, LAYER, DungeonWatchClient::render);
    }

    /** Durch wessen Augen man gerade schaut: den Gefährten, dem man zusieht – sonst die eigenen. */
    public static @Nullable Player eyes(Minecraft minecraft) {
        Player watched = watched(minecraft);
        return watched != null ? watched : minecraft.player;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (watched(minecraft) != null && minecraft.gui.hud.getSpectatorGui().isMenuActive()) {
            minecraft.gui.hud.getSpectatorGui().onSpectatorMenuClosed(null);
        }
        WatchedHands.tick(minecraft);
        // der Knopf auf dem Todesbildschirm: wie die anderen erst nach einer Sekunde zu drücken
        if (watchButton != null) {
            if (!(minecraft.gui.screen() instanceof DeathScreen)) {
                watchButton = null;
            } else if (++watchTicks >= 20 && !chosen) {
                watchButton.active = true;
            }
        }
    }

    // =====================================================================================
    // Die Wahl auf dem Todesbildschirm
    // =====================================================================================

    /** Hat der Server angeboten, den anderen zuzusehen (gefallen im Dungeon, andere noch darin)? */
    private static boolean offer;
    private static @Nullable Button watchButton;
    private static int watchTicks;
    private static boolean chosen;

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(DungeonWatchOfferPayload.TYPE, (payload, context) -> offer = payload.available());
    }

    /**
     * Auf dem Todesbildschirm: unter „Wiederbeleben“ der Knopf „Den Gefährten zusehen“ (das Hauptmenü rückt eine Zeile tiefer) – wer ihn
     * drückt, wird wiederbelebt und sieht dann den anderen zu; wer „Wiederbeleben“ drückt, wird einfach wiederbelebt.
     */
    @SubscribeEvent
    static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof DeathScreen screen) || !offer) {
            return;
        }
        int row = screen.height / 4 + 96;
        for (GuiEventListener child : event.getListenersList()) {
            if (child instanceof Button button && button.getY() >= row) {
                button.setY(button.getY() + 24);
            }
        }
        Button watch = Button.builder(Component.translatable("deathScreen.kingdomsatwar.watch"), button -> {
            chooseWatching(Minecraft.getInstance());
            button.active = false;
        }).bounds(screen.width / 2 - 100, row, 200, 20).build();
        watch.active = false;
        event.addListener(watch);
        watchButton = watch;
        watchTicks = 0;
        chosen = false;
    }

    /** Zusehen gewählt: dem Server sagen, dann wiederbeleben (er sieht die Wahl vor dem Wiederbeleben). */
    public static void chooseWatching(Minecraft minecraft) {
        if (minecraft.player == null) {
            return;
        }
        chosen = true;
        offer = false;
        ClientPacketDistributor.sendToServer(DungeonWatchChoicePayload.INSTANCE);
        minecraft.player.respawn();
    }

    /** Nach dem Wiederbeleben (wie auch immer) gilt das Angebot nicht mehr. */
    @SubscribeEvent
    static void onRespawn(ClientPlayerNetworkEvent.Clone event) {
        offer = false;
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        offer = false;
        watchButton = null;
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        Player target = watched(minecraft);
        if (target == null || minecraft.gui.hud.isHidden()) {
            return;
        }
        int center = g.guiWidth() / 2;
        Component title = Component.translatable("hud.kingdomsatwar.dungeon_watch.watching", target.getName());
        int width = minecraft.font.width(title);
        g.fill(center - width / 2 - 6, 6, center + width / 2 + 6, 32, 0x90000000);
        g.text(minecraft.font, title, center - width / 2, 9, 0xFFE8C872, true);
        // seine Herzen: zehn, je ein Zehntel seines Lebens
        float share = Mth.clamp(target.getHealth() / Math.max(1.0f, target.getMaxHealth()), 0.0f, 1.0f);
        int halves = Mth.ceil(share * 20.0f);
        int x0 = center - 10 * 8 / 2 - 1;
        for (int i = 0; i < 10; i++) {
            int x = x0 + i * 8;
            g.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_CONTAINER, x, 20, 9, 9);
            if (halves >= i * 2 + 2) {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_FULL, x, 20, 9, 9);
            } else if (halves == i * 2 + 1) {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_HALF, x, 20, 9, 9);
            }
        }
        Component hint = Component.translatable("hud.kingdomsatwar.dungeon_watch.hint",
                minecraft.options.keyShift.getTranslatedKeyMessage(), minecraft.options.keyJump.getTranslatedKeyMessage());
        int hintWidth = minecraft.font.width(hint);
        g.textWithBackdrop(minecraft.font, hint, center - hintWidth / 2, g.guiHeight() - 30, hintWidth, 0xFFD8D0C0);
    }
}
