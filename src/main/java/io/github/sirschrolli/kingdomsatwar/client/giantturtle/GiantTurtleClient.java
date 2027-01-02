package io.github.sirschrolli.kingdomsatwar.client.giantturtle;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.GiantTurtleGeometry;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.GiantTurtleRenderer;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Die Riesenschildkröte im Client (seit 3.4.5): ihr Modell und ihr Renderer. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class GiantTurtleClient {
    private GiantTurtleClient() {}

    @SubscribeEvent
    static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ModModelLayers.GIANT_TURTLE, GiantTurtleGeometry::createLayer);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Legends.GIANT_TURTLE.get(), GiantTurtleRenderer::new);
    }
}
