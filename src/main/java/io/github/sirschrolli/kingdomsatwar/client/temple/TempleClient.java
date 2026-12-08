package io.github.sirschrolli.kingdomsatwar.client.temple;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.TempleGear;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Der Fallentempel auf dem eigenen Bildschirm (seit 3.3.0): das schwingende Pendelbeil und der rollende Felsen. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class TempleClient {
    private TempleClient() {}

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(TempleGear.PENDULUM_ENTITY.get(), PendulumRenderer::new);
        event.registerEntityRenderer(TempleGear.ROLLING_BOULDER.get(), RollingBoulderRenderer::new);
    }
}
