package io.github.sirschrolli.kingdomsatwar.client.dragon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import io.github.sirschrolli.kingdomsatwar.entity.RiderInput;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonFlight;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStunt;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.jspecify.annotations.Nullable;

/**
 * Der Blick aus dem Sattel (seit 2.0): Bei Rolle, Looping und Kehre dreht sich in der Ich-Sicht die Welt mit (wer „Verzerrungseffekte“ in den Bedienungshilfen
 * abschaltet, behält den Horizont gerade), nach der Kehre schaut man in die neue Richtung. Unter dem Fadenkreuz steht, wie viel Puste der Drache noch hat – nur, wenn sie fehlt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class DragonSeatView {
    public static final Identifier LAYER = KingdomsAtWar.id("dragon_breath");
    private static final int WIDE = 58;

    /** Wie weit er den Blick in dieser Kehre schon mitgedreht hat (Grad). */
    private static float turned;
    private static boolean turning;
    private static float shown;

    private DragonSeatView() {}

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        RiderInput.screen = player -> player instanceof LocalPlayer local ? local.input.keyPresses : Input.EMPTY;
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, LAYER, DragonSeatView::render);
    }

    /** Der Drache, den der Spieler an diesem Bildschirm gerade lenkt. */
    private static @Nullable DragonEntity steered() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.getVehicle() instanceof DragonEntity dragon && dragon.getControllingPassenger() == player ? dragon : null;
    }

    private static boolean rolls(Minecraft minecraft) {
        return minecraft.options.getCameraType().isFirstPerson() && minecraft.options.screenEffectScale().get() > 0.3;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        DragonEntity dragon = steered();
        LocalPlayer player = Minecraft.getInstance().player;
        if (dragon == null || player == null) {
            turning = false;
            return;
        }
        boolean first = Minecraft.getInstance().options.getCameraType().isFirstPerson();
        if (dragon.flight().stunt() == DragonStunt.TURN) {
            if (!turning) {
                turning = true;
                turned = 0.0f;
            }
            if (!first) {
                // von außen schwenkt der Blick in einem Zug um den Drachen herum
                float step = 180.0f / DragonStunt.TURN.ticks();
                player.setYRot(player.getYRot() + step);
                turned += step;
            }
        } else if (turning) {
            turning = false;
            boolean done = Math.abs(Mth.wrapDegrees(dragon.getYRot() - (player.getYRot() - turned))) > 90.0f;
            float rest = done ? 180.0f - turned : -turned;
            player.setYRot(player.getYRot() + rest);
            player.yRotO += rest;
            player.yHeadRot = player.getYRot();
            player.yHeadRotO = player.yHeadRot;
            if (done && rolls(Minecraft.getInstance())) {
                player.setXRot(-player.getXRot());
                player.xRotO = player.getXRot();
            }
        }
    }

    @SubscribeEvent
    static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!rolls(minecraft) || !(minecraft.getCameraEntity() instanceof LocalPlayer player) || !(player.getVehicle() instanceof DragonEntity dragon) || dragon.flight().stunt() == null) {
            return;
        }
        float partial = (float) event.getPartialTick();
        event.setRoll(event.getRoll() + dragon.flight().spin(partial) * Mth.RAD_TO_DEG);
        event.setPitch(event.getPitch() - dragon.flight().over(partial) * Mth.RAD_TO_DEG);
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        DragonEntity dragon = steered();
        if (dragon == null || minecraft.gui.hud.isHidden()) {
            shown = 0.0f;
            return;
        }
        float breath = dragon.flight().breath() / DragonFlight.FULL;
        shown = Mth.clamp(shown + (breath < 0.995f ? 0.12f : -0.05f) * delta.getRealtimeDeltaTicks(), 0.0f, 1.0f);
        if (shown < 0.35f) {
            return;
        }
        int x = (g.guiWidth() - WIDE) / 2;
        int y = g.guiHeight() / 2 + 13;
        HeroGui.bar(g, x, y, WIDE, 6, Math.max(0.0f, breath), Math.max(0.0f, breath), 0.0f, breath <= 0.0f ? 0xFFC2412D : breath < 0.25f ? 0xFFE08A2C : 0xFF8CC8E8);
    }
}
