package io.github.sirschrolli.kingdomsatwar.client.riddle;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.OpenRiddlePayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Die Rätselkarte auf dem eigenen Bildschirm (seit 2.6.0). */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class RiddleClient {
    private RiddleClient() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(OpenRiddlePayload.TYPE, (payload, context) -> Minecraft.getInstance().gui.setScreen(
                new RiddleScreen(payload.hunt(), payload.found())));
    }
}
