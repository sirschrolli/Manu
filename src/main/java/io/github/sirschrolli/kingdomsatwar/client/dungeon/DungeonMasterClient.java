package io.github.sirschrolli.kingdomsatwar.client.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.OpenDungeonMasterPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** Manuels Spieltisch auf dem eigenen Bildschirm (seit 3.2.8). */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class DungeonMasterClient {
    private DungeonMasterClient() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(OpenDungeonMasterPayload.TYPE, (payload, context) -> Minecraft.getInstance().gui.setScreen(
                new DungeonMasterScreen(payload.entity(), payload.stage(), payload.theme())));
    }
}
