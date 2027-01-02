package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.OpenEnvoyPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Das Fenster des Gesandten auf dem eigenen Bildschirm (seit 3.0.2). */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class EnvoyClient {
    private EnvoyClient() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(OpenEnvoyPayload.TYPE, (payload, context) -> EnvoyScreen.open(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.OpenVerdictPayload.TYPE, (payload, context) -> VerdictScreen.open(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.OpenCaptainPayload.TYPE, (payload, context) -> CaptainOfferScreen.open(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.CaptainListPayload.TYPE, (payload, context) -> CaptainsScreen.open(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.OpenFeudPayload.TYPE, (payload, context) -> FeudOfferScreen.open(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.RealmChartPayload.TYPE, (payload, context) -> RealmChartScreen.open(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.LeaguerViewPayload.TYPE, (payload, context) -> LeaguerScreen.open(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.HoldingViewPayload.TYPE, (payload, context) -> HoldingScreen.open(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.FallenBookPayload.TYPE, (payload, context) -> FallenScreen.open(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.RefugeeViewPayload.TYPE, (payload, context) -> RefugeeScreen.open(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.RuinViewPayload.TYPE, (payload, context) -> RuinScreen.open(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.CourtViewPayload.TYPE, (payload, context) -> CourtScreen.open(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.NobleViewPayload.TYPE, (payload, context) -> NobleScreen.open(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.TalkPayload.TYPE, (payload, context) -> TalkScreen.open(payload));
        event.register(io.github.sirschrolli.kingdomsatwar.network.OpenTermsPayload.TYPE, (payload, context) -> TermsScreen.open(payload));
    }
}
