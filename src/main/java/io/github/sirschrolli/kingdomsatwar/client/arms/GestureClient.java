package io.github.sirschrolli.kingdomsatwar.client.arms;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.arms.Gestures;
import io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves;
import io.github.sirschrolli.kingdomsatwar.network.HeroGesturePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Parade, Blasrohr und Rückstoß auf dem Bildschirm (seit 2.0): die Bewegung der Figur und, beim eigenen Schuss, ein Ruck durch den Blick. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class GestureClient {
    private static final float KICK = 5.5f;
    private static final float KICK_TICKS = 9.0f;
    /** Wann der eigene Schuss war (Ticks des Spielers). */
    private static float shot = -999.0f;

    private GestureClient() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        Gestures.screen = GestureClient::play;
        event.register(HeroGesturePayload.TYPE, GestureClient::onGesture);
    }

    private static void onGesture(HeroGesturePayload payload, IPayloadContext context) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.level.getEntity(payload.entity()) instanceof LivingEntity who) {
            play(who, payload.gesture());
        }
    }

    private static void play(LivingEntity who, int gesture) {
        switch (gesture) {
            case Gestures.PARRY -> HeroMoves.gesture(who, "rapier_parade");
            case Gestures.BLOW -> HeroMoves.gesture(who, "rohr_los");
            case Gestures.DASH -> HeroMoves.gesture(who, "himmel_stoss");
            case Gestures.HURL -> HeroMoves.gesture(who, "wurf_los");
            case Gestures.SICKLE -> HeroMoves.gesture(who, "licht_sichel");
            case Gestures.WORLD_BLADE -> HeroMoves.gesture(who, "licht_welt");
            case Gestures.RECOIL -> {
                HeroMoves.gesture(who, "buechse_los");
                if (who == Minecraft.getInstance().player) {
                    shot = who.tickCount;
                }
            }
            default -> { }
        }
    }

    /** Der Rückstoß reißt den Blick kurz hoch und lässt ihn zurücksinken (das Ziel verrutscht dabei nicht). */
    @SubscribeEvent
    static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        float t = minecraft.player.tickCount + (float) event.getPartialTick() - shot;
        if (t < 0.0f || t >= KICK_TICKS) {
            return;
        }
        float k = t < 1.0f ? t : 1.0f - (t - 1.0f) / (KICK_TICKS - 1.0f);
        event.setPitch(event.getPitch() - KICK * k * k);
    }
}
