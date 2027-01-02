package io.github.sirschrolli.kingdomsatwar.client.yeti;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.YetiGeometry;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.IceChunkRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.YetiRenderer;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Der Yeti im Client (seit 3.4.3): sein Modell, sein Renderer und der Eisbrocken. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class YetiClient {
    private YetiClient() {}

    @SubscribeEvent
    static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ModModelLayers.YETI, YetiGeometry::createLayer);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Legends.YETI.get(), YetiRenderer::new);
        event.registerEntityRenderer(Legends.ICE_CHUNK.get(), IceChunkRenderer::new);
    }
}
