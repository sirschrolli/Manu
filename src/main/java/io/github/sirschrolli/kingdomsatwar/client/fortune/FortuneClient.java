package io.github.sirschrolli.kingdomsatwar.client.fortune;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.geom.FortuneTellerGeometry;
import io.github.sirschrolli.kingdomsatwar.fortune.TarotCard;
import io.github.sirschrolli.kingdomsatwar.network.OpenTarotPayload;
import io.github.sirschrolli.kingdomsatwar.network.TarotResultPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Fortune;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Die Wahrsagerin im Client (seit 3.6.1): ihr Modell und Renderer, das Tuch mit den drei Karten und das Aufdecken. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class FortuneClient {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(KingdomsAtWar.id("fortune_teller"), "main");

    private FortuneClient() {}

    @SubscribeEvent
    static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, FortuneTellerGeometry::createLayer);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Fortune.FORTUNE_TELLER.get(), FortuneTellerRenderer::new);
    }

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(OpenTarotPayload.TYPE, (payload, context) -> Minecraft.getInstance().gui.setScreen(new TarotScreen(payload)));
        event.register(TarotResultPayload.TYPE, (payload, context) -> {
            TarotCard[] cards = TarotCard.values();
            if (payload.card() >= 0 && payload.card() < cards.length && Minecraft.getInstance().gui.screen() instanceof TarotScreen screen) {
                screen.reveal(payload.slot(), cards[payload.card()]);
            }
        });
    }
}
