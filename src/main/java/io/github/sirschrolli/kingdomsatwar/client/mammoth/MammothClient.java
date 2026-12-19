package io.github.sirschrolli.kingdomsatwar.client.mammoth;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.MammothGeometry;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.MammothRenderer;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Das Mammut im Client (seit 3.4.4): sein Modell und sein Renderer. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class MammothClient {
    private MammothClient() {}

    @SubscribeEvent
    static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ModModelLayers.MAMMOTH, MammothGeometry::createLayer);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Legends.MAMMOTH.get(), MammothRenderer::new);
    }
}
