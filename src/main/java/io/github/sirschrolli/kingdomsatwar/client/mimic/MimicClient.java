package io.github.sirschrolli.kingdomsatwar.client.mimic;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.MimicGeometry;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.MimicRenderer;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Die Mimik im Client (seit 3.4.1): ihr Modell und ihr Renderer. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class MimicClient {
    private MimicClient() {}

    @SubscribeEvent
    static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ModModelLayers.MIMIC, MimicGeometry::createLayer);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Legends.MIMIC.get(), MimicRenderer::new);
    }
}
