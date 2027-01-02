package io.github.sirschrolli.kingdomsatwar.client.gardens;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.HerbariumPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Die Hängenden Gärten auf dem Bildschirm (seit 2.0): das Herbarium. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class GardenClient {
    private GardenClient() {}

    @SubscribeEvent
    static void handlers(RegisterClientPayloadHandlersEvent event) {
        event.register(HerbariumPayload.TYPE, (payload, context) -> HerbariumScreen.open(payload));
    }
}
