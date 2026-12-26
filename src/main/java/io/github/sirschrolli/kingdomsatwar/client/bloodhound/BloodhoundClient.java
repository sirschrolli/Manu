package io.github.sirschrolli.kingdomsatwar.client.bloodhound;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.BloodhoundGeometry;
import io.github.sirschrolli.kingdomsatwar.client.renderer.creature.BloodhoundRenderer;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Der Bluthund im Client (seit 3.4.8): sein Modell und sein Renderer. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class BloodhoundClient {
    private BloodhoundClient() {}

    @SubscribeEvent
    static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ModModelLayers.BLOODHOUND, BloodhoundGeometry::createLayer);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Legends.BLOODHOUND.get(), BloodhoundRenderer::new);
    }
}
