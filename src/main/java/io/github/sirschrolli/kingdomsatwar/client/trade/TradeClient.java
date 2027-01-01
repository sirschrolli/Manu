package io.github.sirschrolli.kingdomsatwar.client.trade;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.MapTablePayload;
import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/**
 * Der Handel auf dem eigenen Bildschirm (seit 2.3): das Fenster des Marktstands und die Waren auf seiner Theke; seit 2.3.1 der
 * Kartentisch (Fenster und Landkarte) und der Karawanenführer.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class TradeClient {
    private TradeClient() {}

    @SubscribeEvent
    static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(Trade.MARKET_STALL_MENU.get(), MarketStallScreen::new);
        event.register(Trade.MAP_TABLE_MENU.get(), MapTableScreen::new);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Trade.MARKET_STALL_ENTITY.get(), MarketStallRenderer::new);
        event.registerEntityRenderer(Trade.CARAVAN_LEADER.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.CivilRenderer::new);
    }

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(MapTablePayload.TYPE, (payload, context) -> MapTableScreen.receive(payload));
    }
}
