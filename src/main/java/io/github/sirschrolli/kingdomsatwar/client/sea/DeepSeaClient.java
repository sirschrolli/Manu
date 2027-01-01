package io.github.sirschrolli.kingdomsatwar.client.sea;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.sea.deep.Paralysis;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Was man selbst vom tiefen Urmeer spürt (seit 2.0): Trifft einen der Strom des Blitzaals, zuckt es kurz hell am Rand des Bildes, die Arme werden schwer, und der
 * Blick folgt der Maus nur noch mühsam – bis die Lähmung nachlässt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class DeepSeaClient {
    public static final Identifier LAYER = KingdomsAtWar.id("paralysis");

    private DeepSeaClient() {}

    /** Wie gelähmt man gerade ist (1 frisch getroffen, 0 gar nicht). */
    private static float numb(LocalPlayer player) {
        MobEffectInstance effect = player.getEffect(ModEffects.PARALYZED);
        return effect == null ? 0.0f : Mth.clamp(effect.getDuration() / 14.0f, 0.25f, 1.0f);
    }

    /** Der eigene Spieler bewegt sich auf dem Bildschirm selbst: Also wird er auch hier gebremst. */
    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.hasEffect(ModEffects.PARALYZED) && !player.isPassenger() && !player.getAbilities().flying) {
            player.setDeltaMovement(player.getDeltaMovement().multiply(Paralysis.DRAG, player.isInWater() ? Paralysis.DRAG : 1.0, Paralysis.DRAG));
        }
    }

    @SubscribeEvent
    static void onTurn(CalculatePlayerTurnEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        float numb = player == null ? 0.0f : numb(player);
        if (numb > 0.0f) {
            double factor = event.getMouseSensitivity() * 0.6 + 0.2;
            event.setMouseSensitivity((factor * (1.0 - numb * 0.55) - 0.2) / 0.6);
        }
    }

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, LAYER, DeepSeaClient::render);
    }

    /** Ein blauer Schein kriecht vom Rand herein und zuckt; nie greller als ein Viertel. */
    static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        LocalPlayer player = Minecraft.getInstance().player;
        float numb = player == null ? 0.0f : numb(player);
        if (numb <= 0.0f) {
            return;
        }
        float time = player.tickCount + delta.getGameTimeDeltaPartialTick(false);
        float flicker = 0.62f + 0.38f * Mth.sin(time * 1.9f) * Mth.sin(time * 0.7f + 1.0f);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int rim = Math.max(8, height / 5);
        int edge = ARGB.color(Math.round(96.0f * numb * flicker), 120, 220, 255);
        int clear = ARGB.color(0, 120, 220, 255);
        graphics.fillGradient(0, 0, width, rim, edge, clear);
        graphics.fillGradient(0, height - rim, width, height, clear, edge);
    }
}
