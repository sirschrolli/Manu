package io.github.sirschrolli.kingdomsatwar.client.bounty;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.OpenWantedPayload;
import io.github.sirschrolli.kingdomsatwar.network.WantedBoardPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Gesuchte Banditen auf dem eigenen Bildschirm (seit 2.3.2): der Hauptmann, die Steckbrieftafel und der Steckbrief in der Hand. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class BountyClient {
    private BountyClient() {}

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Bounty.BANDIT_CAPTAIN.get(), io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.RogueRenderer::new);
    }

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(WantedBoardPayload.TYPE, (payload, context) -> WantedBoardScreen.show(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.JailLedgerPayload.TYPE, (payload, context) -> JailLedgerScreen.show(payload));
        event.register(OpenWantedPayload.TYPE, (payload, context) -> Minecraft.getInstance().gui.setScreen(
                new WantedPosterScreen(payload.wanted(), payload.state())));
    }
}
