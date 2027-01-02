package io.github.sirschrolli.kingdomsatwar.client.basilisk;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.BasiliskGeometry;
import io.github.sirschrolli.kingdomsatwar.client.renderer.StatueRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.BasiliskRenderer;
import io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk.StoneGaze;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Der Basilisk im Client (seit 3.4.0): sein Modell und das der Steinbilder – und was man selbst vom Stein spürt. Je weiter der Blick
 * einen versteinert, desto näher kriecht vom Rand des Bildschirms eine Schicht grauer Stein heran, und der Blick wird schwerfällig
 * (man dreht sich langsamer um, bis zu drei Fünftel); ganz zu Stein deckt sie fast alles zu, ein grauer Schleier liegt über der Welt,
 * und man kann sich nicht mehr umsehen. Bröckelt der Stein, weicht die Schicht wieder zurück.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class BasiliskClient {
    public static final Identifier LAYER = KingdomsAtWar.id("stone_gaze");
    private static final Identifier TEXTURE = KingdomsAtWar.id("textures/misc/stone_gaze.png");

    /** Wie weit die Steinschicht gerade steht (0..1, weich nachgeführt). */
    private static float shown;
    private static float lastShown;

    private BasiliskClient() {}

    @SubscribeEvent
    static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ModModelLayers.BASILISK, BasiliskGeometry::createLayer);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Legends.BASILISK.get(), BasiliskRenderer::new);
        event.registerEntityRenderer(Legends.STONE_STATUE.get(), StatueRenderer::new);
    }

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, LAYER, BasiliskClient::render);
    }

    /** Wie viel Stein auf dem eigenen Spieler liegt (0..1; ganz versteinert 1). */
    public static float stone(LocalPlayer player) {
        if (player.hasEffect(ModEffects.PETRIFIED)) {
            return 1.0f;
        }
        int stone = player.hasData(ModAttachments.STONE_GAZE) ? player.getData(ModAttachments.STONE_GAZE) : 0;
        return Mth.clamp(stone / (float) StoneGaze.FULL, 0.0f, 1.0f) * 0.9f;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        lastShown = shown;
        float target = player == null ? 0.0f : stone(player);
        shown = Mth.approach(shown, target, target > shown ? 0.09f : 0.035f);
    }

    static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        float s = Mth.lerp(delta.getGameTimeDeltaPartialTick(false), lastShown, shown);
        if (s <= 0.004f) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        // die Schicht kriecht vom Rand heran: zu Beginn größer als der Bildschirm (nur die Ecken sichtbar), dann immer enger
        float scale = 1.0f + (1.0f - s) * 0.95f;
        int w = Math.round(width * scale);
        int h = Math.round(height * scale);
        float alpha = Math.min(1.0f, 0.3f + s * 0.8f);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, (width - w) / 2, (height - h) / 2, 0.0f, 0.0f, w, h, w, h, ARGB.white(alpha));
        if (s > 0.92f) {
            // ganz zu Stein: ein grauer Schleier über allem
            int a = Math.round(Mth.clamp((s - 0.92f) / 0.08f, 0.0f, 1.0f) * 80.0f);
            graphics.fill(0, 0, width, height, ARGB.color(a, 128, 126, 118));
        }
    }

    /** Der Stein macht den Blick schwerfällig; ganz zu Stein dreht man sich gar nicht mehr. */
    @SubscribeEvent
    static void onTurn(CalculatePlayerTurnEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        float slow = player.hasEffect(ModEffects.PETRIFIED) ? 1.0f : stone(player) * 0.66f;
        if (slow <= 0.0f) {
            return;
        }
        double factor = event.getMouseSensitivity() * 0.6 + 0.2;
        event.setMouseSensitivity((factor * (1.0 - slow) - 0.2) / 0.6);
    }
}
