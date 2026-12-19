package io.github.sirschrolli.kingdomsatwar.client.pigeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.CarrierPigeonGeometry;
import io.github.sirschrolli.kingdomsatwar.client.renderer.biome.CompanionBirdRenderer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.biome.PigeonModel;
import io.github.sirschrolli.kingdomsatwar.network.OpenPigeonPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Die Brieftaube im Client (seit 3.4.9): ihr Modell, ihr Renderer (drei Färbungen) und das Fenster der Taubenpost. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class PigeonClient {
    private PigeonClient() {}

    @SubscribeEvent
    static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ModModelLayers.CARRIER_PIGEON, CarrierPigeonGeometry::createLayer);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Legends.CARRIER_PIGEON.get(), context -> new CompanionBirdRenderer<>(context,
                new PigeonModel(context.bakeLayer(ModModelLayers.CARRIER_PIGEON)), 0.25f,
                KingdomsAtWar.id("textures/entity/carrier_pigeon/blaugrau.png"), KingdomsAtWar.id("textures/entity/carrier_pigeon/weiss.png"),
                KingdomsAtWar.id("textures/entity/carrier_pigeon/braun.png")));
    }

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(OpenPigeonPayload.TYPE, (payload, context) -> Minecraft.getInstance().gui.setScreen(new PigeonScreen(payload)));
    }
}
