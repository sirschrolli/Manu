package io.github.sirschrolli.kingdomsatwar.client.sky;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import io.github.sirschrolli.kingdomsatwar.network.OpenStarChartPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Starlore;
import io.github.sirschrolli.kingdomsatwar.sky.Constellation;
import io.github.sirschrolli.kingdomsatwar.sky.Stargazing;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/**
 * Im Fernrohr (seit 3.6.4): Schaut man ein Sternbild an, steht oben sein Name in seiner Farbe, darunter sein Segen und ein Faden, der sich
 * füllt, bis es gefunden ist; ein schon gefundenes trägt einen kleinen Stern. Dazu öffnet sich hier die Sternkarte.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class StargazeHud {
    public static final Identifier LAYER = KingdomsAtWar.id("stargaze");

    private StargazeHud() {}

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, LAYER, StargazeHud::render);
    }

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(OpenStarChartPayload.TYPE, (payload, context) -> Minecraft.getInstance().gui.setScreen(new StarChartScreen()));
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        Constellation aimed = ConstellationSky.aimed();
        if (aimed == null || minecraft.player == null || minecraft.gui.hud.isHidden()) {
            return;
        }
        int w = g.guiWidth();
        float progress = ConstellationSky.progress();
        boolean known = minecraft.player.getData(Starlore.STARGAZER).has(aimed);
        float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 3.0f);
        int y = 26;
        // ein weicher Schein hinter dem Namen, der Name in der Farbe des Sternbilds
        HeroGui.light(g, HeroGui.GLOW, w / 2.0f, y + 6, 120.0f, 0.0f, aimed.color(), 0.18f + 0.12f * progress);
        Component name = known ? Component.literal("✦ ").append(aimed.displayName()).append(" ✦") : aimed.displayName();
        HeroGui.centered(g, minecraft.font, name, w / 2.0f, y, ARGB.color(255, aimed.color()), 1.6f);
        Component blessing = Component.translatable("gui.kingdomsatwar.constellation.blessing",
                Component.translatable(aimed.blessing().value().getDescriptionId()));
        HeroGui.centered(g, minecraft.font, blessing, w / 2.0f, y + 18, HeroGui.MUTED, 0.85f);
        // der Faden: füllt sich, solange man hinschaut; voll leuchtet er auf
        int bw = 90;
        int bx = w / 2 - bw / 2;
        int by = y + 30;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 3, 0x8010101A);
        int filled = Math.round(bw * progress);
        int color = progress >= 1.0f ? ARGB.srgbLerp(pulse * 0.5f, aimed.color(), 0xFFFFFFFF) : aimed.color();
        g.fill(bx, by, bx + filled, by + 2, ARGB.color(255, color));
        if (progress >= 1.0f) {
            HeroGui.light(g, HeroGui.GLOW, w / 2.0f, by + 1, 70.0f, 0.0f, aimed.color(), 0.25f + 0.2f * pulse);
        }
        if (progress < 1.0f) {
            // der Hinweis: wacht es heute Nacht schon über ihn, hat ihn schon ein anderes gesegnet, kennt er es schon – oder: hinschauen
            Constellation tonight = minecraft.player.getData(Starlore.STARGAZER).blessedBy(Stargazing.night(minecraft.player.level()));
            String hint = tonight == aimed ? "gui.kingdomsatwar.constellation.tonight"
                    : tonight != null ? "gui.kingdomsatwar.constellation.blessed"
                    : known ? "gui.kingdomsatwar.constellation.known" : "gui.kingdomsatwar.constellation.watch";
            HeroGui.centered(g, minecraft.font, Component.translatable(hint), w / 2.0f, by + 7, HeroGui.MUTED, 0.75f);
        }
    }
}
