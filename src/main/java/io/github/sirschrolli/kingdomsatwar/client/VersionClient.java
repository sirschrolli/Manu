package io.github.sirschrolli.kingdomsatwar.client;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.event.Versions;
import io.github.sirschrolli.kingdomsatwar.network.ServerVersionPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/** Sagt kurz nach dem Betreten eines Servers, wenn dort eine andere Fassung der Mod läuft als hier (seit 1.1.7, siehe {@link Versions}). */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class VersionClient {
    /** So lange (Ticks) nach dem Betreten: Dann ist der erste Schwung Meldungen durch. */
    private static final int WAIT = 120;

    private static int wait;
    private static @Nullable String server;

    private VersionClient() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(ServerVersionPayload.TYPE, (payload, context) -> server = payload.version());
    }

    @SubscribeEvent
    static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        server = null;
        wait = Minecraft.getInstance().getSingleplayerServer() == null ? WAIT : 0;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        var player = Minecraft.getInstance().player;
        if (wait <= 0 || player == null || --wait > 0) {
            return;
        }
        Component text = text(server, Versions.own());
        if (text != null) {
            player.sendSystemMessage(text);
        }
    }

    /** Was zu sagen ist ({@code null}: nichts, dieselbe Fassung). {@code server}: die Fassung des Servers; nannte er keine, ist er älter als 1.1.7. */
    public static @Nullable Component text(@Nullable String server, String own) {
        if (own.equals(server)) {
            return null;
        }
        String key = "message.kingdomsatwar.version.";
        return (server == null ? Component.translatable(key + "server_old", own) : Component.translatable(key + "differs", server, own)).withStyle(ChatFormatting.GOLD);
    }
}
