package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.RainAheadPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Hört auf den Server, wenn es gleich regnet (seit 2.0). */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
final class RainAheadClient {
    private RainAheadClient() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(RainAheadPayload.TYPE, (payload, context) -> BiomeAmbience.rainAhead(payload.ticks()));
    }
}
