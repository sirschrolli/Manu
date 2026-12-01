package io.github.sirschrolli.kingdomsatwar.client.quest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.QuestBoardPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Die Aufträge im Spiel (seit 2.0): die Auftragstafel öffnen oder auffrischen, wenn der Server sie schickt. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class QuestClient {
    private QuestClient() {}

    @SubscribeEvent
    static void registerHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(QuestBoardPayload.TYPE, QuestClient::onBoard);
    }

    private static void onBoard(QuestBoardPayload payload, IPayloadContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof QuestScreen screen && screen.entityId() == payload.entity()) {
            screen.update(payload);
        } else {
            mc.gui.setScreen(new QuestScreen(payload));
        }
    }
}
